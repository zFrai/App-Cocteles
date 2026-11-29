@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.model.ChatMessage
import com.barcraft.app.model.ChatRoom
import com.barcraft.app.model.MessageType
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.model.UserProfile
import com.barcraft.app.repository.OutgoingMessage
import com.barcraft.app.ui.components.CocktailImage
import com.barcraft.app.ui.components.EmptyState
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.ui.social.SharedRecipeDetails
import com.barcraft.app.utils.Txt
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────────────────────────────
//  Compartir una receta por chat (#113)
// ─────────────────────────────────────────────────────────────────────

/**
 * Receta que se va a enviar mientras se elige el chat. Se guarda aquí (no en la ruta) porque
 * lleva ingredientes y pasos y no cabe en una URL de navegación.
 */
object PendingRecipeShare {
    var recipe: SharedRecipe? = null
}

class RecipeChatPickerViewModel(private val container: AppContainer, private val me: UserProfile) : ViewModel() {

    val rooms: StateFlow<List<ChatRoom>?> =
        container.chatRepository.observeRooms(me.uid)
            .map<List<ChatRoom>, List<ChatRoom>?> { list -> list.filter { !it.isBlocked } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    fun send(room: ChatRoom, recipe: SharedRecipe, onSent: (String) -> Unit) {
        if (_sending.value) return
        viewModelScope.launch {
            _sending.value = true
            runCatching {
                container.chatRepository.send(room.id, me, OutgoingMessage(MessageType.RECIPE, recipe = recipe))
            }.onSuccess {
                PendingRecipeShare.recipe = null
                onSent(room.id)
            }.onFailure {
                _errors.emit(Txt.get(R.string.msg_send_failed))
            }
            _sending.value = false
        }
    }
}

/** Elegir a qué chat se manda la receta. Solo salen las conversaciones que ya existen y no están bloqueadas. */
@Composable
fun RecipeChatPickerScreen(onBack: () -> Unit, onSent: (roomId: String) -> Unit, onFindPeople: () -> Unit) {
    val me = LocalAppSession.current.profile ?: return
    val recipe = PendingRecipeShare.recipe
    val vm = appViewModel(key = "recipe_picker_${me.uid}") { RecipeChatPickerViewModel(it, me) }
    val rooms by vm.rooms.collectAsStateWithLifecycle()
    val sending by vm.sending.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.errors.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { FitText(stringResource(R.string.recipe_send_title, recipe?.name.orEmpty())) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (sending) LinearProgressIndicator(Modifier.fillMaxWidth())
            val list = rooms
            when {
                // Si la app se cerró mientras elegías, ya no hay receta que enviar.
                recipe == null -> EmptyState(
                    Icons.Outlined.LocalBar, stringResource(R.string.shared_unavailable_title),
                    stringResource(R.string.recipe_send_nothing)
                )
                list == null -> LoadingBox()
                list.isEmpty() -> EmptyState(
                    Icons.Outlined.Forum, stringResource(R.string.chats_empty_title),
                    stringResource(R.string.recipe_send_no_chats),
                    actionLabel = stringResource(R.string.chats_find_people), onAction = onFindPeople
                )
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                    items(list, key = { it.id }) { room ->
                        val name = room.otherName(me.uid)
                        ListItem(
                            leadingContent = { UserAvatar(name, uid = room.otherId(me.uid)) },
                            headlineContent = { Text(name, style = MaterialTheme.typography.titleMedium) },
                            modifier = Modifier.clickable(enabled = !sending) { vm.send(room, recipe, onSent) }
                        )
                    }
                }
            }
        }
    }
}

/** Tarjeta de receta dentro de una burbuja de chat. */
@Composable
fun RecipeMessageCard(recipe: SharedRecipe) {
    // El toque lo recoge la burbuja (así la pulsación larga para reaccionar sigue funcionando).
    Column(
        Modifier.width(240.dp).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (recipe.imageUrl.isNotBlank()) CocktailImage(
            recipe.imageUrl, recipe.name,
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocalBar, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(recipe.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            stringResource(R.string.recipe_message_by, recipe.authorName),
            style = MaterialTheme.typography.labelMedium
        )
        Text(stringResource(R.string.recipe_message_open), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

class ChatRecipeViewModel(container: AppContainer, roomId: String, messageId: String) : ViewModel() {
    /** null = cargando; Result.failure = el mensaje se ha borrado. */
    val message: StateFlow<Result<ChatMessage>?> =
        container.chatRepository.observeMessage(roomId, messageId)
            .map<ChatMessage?, Result<ChatMessage>?> { m ->
                if (m?.recipe != null) Result.success(m) else Result.failure(NoSuchElementException())
            }
            .onStart { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Receta completa recibida (o enviada) en un chat. */
@Composable
fun ChatRecipeScreen(roomId: String, messageId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = "chat_recipe_${roomId}_$messageId") { ChatRecipeViewModel(it, roomId, messageId) }
    val state by vm.message.collectAsStateWithLifecycle()
    val recipe = state?.getOrNull()?.recipe

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { FitText(recipe?.name ?: stringResource(R.string.shared_recipe_fallback)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
            )
        }
    ) { padding ->
        when {
            state == null -> LoadingBox(Modifier.padding(padding))
            recipe == null -> EmptyState(
                Icons.Outlined.LocalBar, stringResource(R.string.shared_unavailable_title),
                stringResource(R.string.recipe_message_deleted),
                modifier = Modifier.padding(padding)
            )
            else -> SharedRecipeDetails(recipe, Modifier.fillMaxSize().padding(padding))
        }
    }
}
