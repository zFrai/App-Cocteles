@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.barcraft.app.R
import com.barcraft.app.model.ChatMessage
import com.barcraft.app.model.MessageType
import com.barcraft.app.model.PrivateSettings
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.theme.solidMenuColor

/** Qué se puede hacer desde el menú ⋮ de una conversación. */
enum class ChatMenuAction { PROFILE, SEARCH, NICKNAME, MUTE, RESTRICT, REPORT, BLOCK }

/**
 * Menú ⋮ de una conversación: ver perfil, buscar, apodo, silenciar, restringir, denunciar y bloquear.
 * Los textos cambian según el estado (p. ej. "Quitar silencio" si ya está silenciado).
 */
@Composable
fun ChatOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    canOpenProfile: Boolean,
    hasNickname: Boolean,
    muted: Boolean,
    restricted: Boolean,
    blockedByMe: Boolean,
    onAction: (ChatMenuAction) -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.solidMenuColor) {
        val item: @Composable (String, ImageVector, ChatMenuAction, Boolean) -> Unit = { text, icon, action, danger ->
            ChatMenuItem(text, icon, danger) { onDismiss(); onAction(action) }
        }
        if (canOpenProfile) item(stringResource(R.string.chat_menu_view_profile), Icons.Outlined.Person, ChatMenuAction.PROFILE, false)
        item(stringResource(R.string.chat_menu_search), Icons.Outlined.Search, ChatMenuAction.SEARCH, false)
        item(
            stringResource(if (hasNickname) R.string.chat_menu_edit_nickname else R.string.chat_menu_nickname),
            Icons.Outlined.Edit, ChatMenuAction.NICKNAME, false
        )
        item(
            stringResource(if (muted) R.string.chat_menu_unmute else R.string.chat_menu_mute),
            if (muted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff, ChatMenuAction.MUTE, false
        )
        item(
            stringResource(if (restricted) R.string.chat_menu_unrestrict else R.string.chat_menu_restrict),
            Icons.Outlined.RemoveCircleOutline, ChatMenuAction.RESTRICT, false
        )
        item(stringResource(R.string.chat_menu_report), Icons.Outlined.Flag, ChatMenuAction.REPORT, true)
        item(
            stringResource(if (blockedByMe) R.string.chat_menu_unblock else R.string.chat_menu_block),
            Icons.Outlined.Block, ChatMenuAction.BLOCK, !blockedByMe
        )
    }
}

@Composable
private fun ChatMenuItem(text: String, icon: ImageVector, danger: Boolean, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    DropdownMenuItem(
        text = { FitText(text, color = color) },
        leadingIcon = { Icon(icon, null, tint = if (danger) color else MaterialTheme.colorScheme.onSurfaceVariant) },
        onClick = onClick
    )
}

/** Texto en el que se busca: el del mensaje, el título del GIF/sticker o el nombre de la receta. */
fun ChatMessage.searchableText(): String = when (type) {
    MessageType.TEXT, MessageType.GIF, MessageType.STICKER -> text
    MessageType.RECIPE -> recipe?.name.orEmpty()
    MessageType.IMAGE, MessageType.AUDIO -> ""
}

/** Posiciones (en [messages]) de los mensajes que contienen [query], sin distinguir mayúsculas ni tildes. */
fun searchMatches(messages: List<ChatMessage>, query: String): List<Int> {
    val q = query.trim().normalizedForSearch()
    if (q.isEmpty()) return emptyList()
    return messages.indices.filter { messages[it].searchableText().normalizedForSearch().contains(q) }
}

private fun String.normalizedForSearch(): String =
    java.text.Normalizer.normalize(lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/** Barra de búsqueda que sustituye al título: campo, "2/5" y flechas para saltar entre resultados. */
@Composable
fun ChatSearchField(query: String, onQueryChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.chat_search_hint)) },
        singleLine = true,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        modifier = Modifier.focusRequester(focus)
    )
}

/** Contador y flechas de la búsqueda. [current] es el resultado marcado (0 = el más reciente). */
@Composable
fun ChatSearchActions(total: Int, current: Int, hasQuery: Boolean, onOlder: () -> Unit, onNewer: () -> Unit) {
    if (hasQuery) {
        Text(
            if (total == 0) stringResource(R.string.chat_search_none)
            else stringResource(R.string.chat_search_count, current + 1, total),
            style = MaterialTheme.typography.labelLarge
        )
    }
    // Hacia arriba = mensajes más antiguos, como en la propia conversación.
    IconButton(onClick = onOlder, enabled = total > 0 && current < total - 1) {
        Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.chat_search_previous))
    }
    IconButton(onClick = onNewer, enabled = total > 0 && current > 0) {
        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.chat_search_next))
    }
}

/** Poner, cambiar o quitar el apodo privado de la otra persona. */
@Composable
fun NicknameDialog(realName: String, current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FitText(stringResource(R.string.chat_nickname_title, realName)) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.take(PrivateSettings.NICKNAME_MAX) },
                    label = { Text(stringResource(R.string.chat_nickname_hint)) },
                    singleLine = true,
                    supportingText = { Text("${value.length}/${PrivateSettings.NICKNAME_MAX}") }
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.chat_nickname_info, realName), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }, enabled = value.trim() != current) {
                FitText(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            if (current.isNotEmpty()) TextButton(onClick = { onSave("") }) { FitText(stringResource(R.string.chat_nickname_remove)) }
            else TextButton(onClick = onDismiss) { FitText(stringResource(R.string.action_cancel)) }
        }
    )
}

/** Confirmación antes de restringir o bloquear. */
@Composable
fun ConfirmChatAction(title: String, message: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FitText(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) { FitText(confirm, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { FitText(stringResource(R.string.action_cancel)) } }
    )
}
