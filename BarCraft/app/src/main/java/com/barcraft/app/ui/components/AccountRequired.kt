package com.barcraft.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.barcraft.app.R
import com.barcraft.app.ui.navigation.AppSession

/** Se muestra en Comunidad y Chats cuando no hay cuenta o falta configurar Firebase. */
@Composable
fun AccountRequiredState(session: AppSession, feature: String, onLogin: () -> Unit) {
    if (!session.firebaseEnabled) {
        EmptyState(
            icon = Icons.Outlined.CloudOff,
            title = stringResource(R.string.account_required_firebase_title),
            message = stringResource(R.string.account_required_firebase_message, feature)
        )
    } else {
        EmptyState(
            icon = Icons.Outlined.Lock,
            title = stringResource(R.string.account_required_login_title),
            message = stringResource(R.string.account_required_login_message, feature),
            actionLabel = stringResource(R.string.account_required_login_action),
            onAction = onLogin
        )
    }
}

/**
 * Aviso "Inicia sesión para…" del invitado (#123): puede mirar, pero cualquier acción pide cuenta.
 * Uso: `val askLogin = rememberLoginPrompt(onLogin)` y luego `askLogin("valorar")`.
 */
@Composable
fun rememberLoginPrompt(onLogin: () -> Unit): (String) -> Unit {
    var action by remember { mutableStateOf<String?>(null) }
    action?.let { what ->
        AlertDialog(
            onDismissRequest = { action = null },
            icon = { Icon(Icons.Outlined.Lock, null) },
            title = { Text(stringResource(R.string.login_prompt_title, what)) },
            text = { Text(stringResource(R.string.login_prompt_message)) },
            confirmButton = {
                TextButton(onClick = { action = null; onLogin() }) { FitText(stringResource(R.string.account_required_login_action)) }
            },
            dismissButton = { TextButton(onClick = { action = null }) { FitText(stringResource(R.string.action_cancel)) } }
        )
    }
    return remember { { what: String -> action = what } }
}
