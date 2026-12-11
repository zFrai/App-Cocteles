@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.social

import com.barcraft.app.ui.motion.headerShine
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.repository.Favorite
import com.barcraft.app.ui.components.AccountRequiredState
import com.barcraft.app.ui.components.EmptyState
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.utils.Txt
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Lista de Favoritos (null = cargando). */
class FavoritesViewModel(container: AppContainer, uid: String) : ViewModel() {
    val favorites: StateFlow<List<Favorite>?> =
        container.favoritesRepository.observe(uid)
            .map<List<Favorite>, List<Favorite>?> { it }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * Corazón de Favoritos de una receta (Comunidad, chat o la ficha guardada).
 * [uid] null = invitado: no hay favoritos y el botón pide iniciar sesión.
 */
class FavoriteViewModel(
    private val container: AppContainer,
    private val uid: String?,
    private val authorId: String,
    private val recipeId: String
) : ViewModel() {

    private val one: Flow<Favorite?> =
        if (uid == null) flowOf(null)
        else container.favoritesRepository.observeOne(uid, authorId, recipeId).catch { emit(null) }

    /** La copia guardada, si está en Favoritos. */
    val favorite: StateFlow<Favorite?> = one.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    fun toggle(recipe: SharedRecipe) {
        val me = uid ?: return
        launchSafely(_messages, Txt.get(R.string.msg_favorite_failed)) {
            if (favorite.value != null) {
                container.favoritesRepository.remove(me, authorId, recipeId)
                _messages.emit(Txt.get(R.string.msg_favorite_removed))
            } else {
                container.favoritesRepository.add(me, recipe)
                _messages.emit(Txt.get(R.string.msg_favorite_added))
            }
        }
    }
}

/** Botón "Añadir a Favoritos" / "En Favoritos" para el FAB de una receta. */
@Composable
fun FavoriteFab(isFavorite: Boolean, onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = {
            Icon(
                if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, null,
                tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer
            )
        },
        text = { FitText(stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add)) }
    )
}

/** Pestaña Favoritos de la Vista Cliente (#123). */
@Composable
fun FavoritesScreen(onLogin: () -> Unit, onOpen: (SharedRecipe) -> Unit) {
    val session = LocalAppSession.current
    val me = session.profile
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(modifier = Modifier.headerShine(), title = {
                Column {
                    FitText(stringResource(R.string.favorites_title))
                    FitText(
                        stringResource(R.string.favorites_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            })
        }
    ) { padding ->
        if (me == null) {
            Column(Modifier.padding(padding)) {
                AccountRequiredState(session, stringResource(R.string.feature_favorites), onLogin)
            }
            return@Scaffold
        }
        val vm = appViewModel(key = "favorites_${me.uid}") { FavoritesViewModel(it, me.uid) }
        val list by vm.favorites.collectAsStateWithLifecycle()
        val favorites = list
        when {
            favorites == null -> LoadingBox(Modifier.padding(padding))
            favorites.isEmpty() -> EmptyState(
                Icons.Outlined.FavoriteBorder,
                stringResource(R.string.favorites_empty_title),
                stringResource(R.string.favorites_empty_message),
                modifier = Modifier.padding(padding)
            )
            else -> SharedRecipeList(
                favorites.map { it.recipe },
                onOpen = onOpen,
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        }
    }
}

/** Ficha de un Favorito: la copia guardada, con el botón para quitarlo. */
@Composable
fun FavoriteDetailScreen(authorId: String, recipeId: String, onBack: () -> Unit) {
    val me = LocalAppSession.current.profile ?: return
    val vm = appViewModel(key = "favorite_${me.uid}_${authorId}_$recipeId") {
        FavoriteViewModel(it, me.uid, authorId, recipeId)
    }
    val favorite by vm.favorite.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // Se recuerda la última copia para que la ficha no desaparezca al quitarla de Favoritos.
    val last = remember { mutableListOf<SharedRecipe>() }
    favorite?.recipe?.let { last.clear(); last.add(it) }
    val recipe = favorite?.recipe ?: last.firstOrNull()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { FitText(recipe?.name ?: stringResource(R.string.shared_recipe_fallback)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
            )
        },
        floatingActionButton = {
            if (recipe != null) FavoriteFab(isFavorite = favorite != null) { vm.toggle(recipe) }
        }
    ) { padding ->
        if (recipe == null) LoadingBox(Modifier.padding(padding))
        else SharedRecipeDetails(recipe, Modifier.fillMaxSize().padding(padding))
    }
}
