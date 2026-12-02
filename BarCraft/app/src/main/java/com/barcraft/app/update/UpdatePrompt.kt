package com.barcraft.app.update

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barcraft.app.BuildConfig
import com.barcraft.app.R
import com.barcraft.app.data.local.SettingsStore
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Comprueba una vez por apertura de la app si hay versión nueva (el ViewModel sobrevive a girar). */
class UpdateViewModel(
    private val settings: SettingsStore,
    checker: UpdateChecker = UpdateChecker(),
    installedVersion: String = BuildConfig.VERSION_NAME
) : ViewModel() {

    private val _update = MutableStateFlow<AvailableUpdate?>(null)
    val update: StateFlow<AvailableUpdate?> = _update.asStateFlow()

    init {
        viewModelScope.launch {
            val found = checker.check(installedVersion) ?: return@launch
            // Si la persona ya descartó esta misma versión no se vuelve a avisar; sí de la siguiente.
            if (found.tag != settings.dismissedUpdateTag) _update.value = found
        }
    }

    /** "Ahora no": no vuelve a avisar de esta versión. */
    fun dismiss() {
        _update.value?.let { settings.setDismissedUpdateTag(it.tag) }
        _update.value = null
    }

    /** "Descargar": se cierra el aviso; si no la instala, se avisará otra vez la próxima apertura. */
    fun close() {
        _update.value = null
    }
}

/** Aviso "Nueva versión disponible" con botón que abre la descarga del APK. */
@Composable
fun UpdatePrompt() {
    val vm = appViewModel { UpdateViewModel(it.settings) }
    val update by vm.update.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val current = update ?: return

    AlertDialog(
        onDismissRequest = vm::close,
        icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
        title = { Text(stringResource(R.string.update_title)) },
        text = {
            Text(
                stringResource(
                    R.string.update_message,
                    AppVersion.parse(current.tag)?.toString() ?: current.tag,
                    BuildConfig.VERSION_NAME
                )
            )
        },
        confirmButton = {
            TextButton(onClick = {
                // Sin navegador instalado no hay nada que abrir: se cierra sin error.
                runCatching { uriHandler.openUri(current.downloadUrl) }
                vm.close()
            }) { Text(stringResource(R.string.update_download)) }
        },
        dismissButton = {
            TextButton(onClick = vm::dismiss) { Text(stringResource(R.string.update_later)) }
        }
    )
}
