package com.barcraft.app.ui.profile

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.model.FavoriteEntry
import com.barcraft.app.model.FavoriteSort
import com.barcraft.app.model.RatingStats
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.model.sortFavorites
import com.barcraft.app.repository.Favorite
import com.barcraft.app.ui.components.SectionTitle
import com.barcraft.app.ui.social.SharedRecipeCard
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Favoritos que se ven en el perfil de otra persona (#119); null mientras cargan. */
class ProfileFavoritesViewModel(
    private val container: AppContainer,
    uid: String,
    private val viewerUid: String
) : ViewModel() {

    private val _sort = MutableStateFlow(FavoriteSort.LATEST)
    val sort: StateFlow<FavoriteSort> = _sort

    /** Media de cada receta (por [Favorite.key]); se pide solo al elegir "Fama". */
    private val fame = MutableStateFlow<Map<String, RatingStats>>(emptyMap())

    private val all = container.favoritesRepository.observe(uid)
        .map<List<Favorite>, List<Favorite>?> { it }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val favorites: StateFlow<List<Favorite>?> =
        combine(all, _sort, fame) { list, sort, fame ->
            list?.let { favs ->
                sortFavorites(favs.map { FavoriteEntry(it, it.recipe.authorId, it.savedAt, it.key) }, sort, viewerUid, fame)
                    .map { it.item }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setSort(sort: FavoriteSort) {
        _sort.value = sort
        if (sort == FavoriteSort.FAME) loadFame()
    }

    private fun loadFame() {
        val list = all.value ?: return
        val missing = list.filter { it.key !in fame.value }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val loaded = missing.map { f ->
                async {
                    // Si no se puede leer (sin conexión...), cuenta como sin valoraciones.
                    f.key to (runCatching {
                        container.recipeRatingRepository.getStats(f.recipe.authorId, f.recipe.id)
                    }.getOrNull() ?: RatingStats())
                }
            }.awaitAll()
            fame.value = fame.value + loaded
        }
    }
}

/**
 * Sección de Favoritos del perfil de otra persona, sin desplegable (#119). Con [canFilter] (barman o
 * Admin) aparecen los filtros Último añadido, Propio y Fama.
 */
fun LazyListScope.profileFavorites(
    favorites: List<Favorite>?,
    sort: FavoriteSort,
    canFilter: Boolean,
    onSort: (FavoriteSort) -> Unit,
    onOpen: (SharedRecipe) -> Unit
) {
    item(key = "fav_title") { SectionTitle(stringResource(R.string.user_profile_favorites)) }
    if (canFilter) item(key = "fav_filters") {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FavoriteSort.entries.forEach { s ->
                FilterChip(
                    selected = sort == s,
                    onClick = { onSort(s) },
                    label = { Text(stringResource(s.label())) }
                )
            }
        }
    }
    when {
        favorites == null -> item(key = "fav_loading") {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        favorites.isEmpty() -> item(key = "fav_empty") {
            Text(
                stringResource(if (sort == FavoriteSort.OWN) R.string.user_profile_favorites_none_own else R.string.user_profile_favorites_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        else -> items(favorites, key = { "fav_" + it.key }) { f ->
            SharedRecipeCard(f.recipe, onOpen = { onOpen(f.recipe) })
        }
    }
}

private fun FavoriteSort.label(): Int = when (this) {
    FavoriteSort.LATEST -> R.string.favorites_sort_latest
    FavoriteSort.OWN -> R.string.favorites_sort_own
    FavoriteSort.FAME -> R.string.favorites_sort_fame
}
