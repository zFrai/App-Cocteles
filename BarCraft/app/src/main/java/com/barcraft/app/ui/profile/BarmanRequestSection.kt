package com.barcraft.app.ui.profile

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.rememberAsyncImagePainter
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.model.BarmanFormError
import com.barcraft.app.model.BarmanRequest
import com.barcraft.app.model.BarmanRequestForm
import com.barcraft.app.model.BarmanRequestRules
import com.barcraft.app.model.BarmanRequestStatus
import com.barcraft.app.model.Role
import com.barcraft.app.model.UserProfile
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.components.SectionCard
import com.barcraft.app.ui.components.rememberPhotoPicker
import com.barcraft.app.utils.DateUtils
import com.barcraft.app.utils.Txt
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Mi solicitud ya cargada ([request] null = nunca la he enviado). */
data class MyBarmanRequest(val request: BarmanRequest?)

class BarmanRequestViewModel(private val container: AppContainer, private val me: UserProfile) : ViewModel() {

    /** null mientras carga. Si las reglas aún no están publicadas, se trata como "sin solicitud". */
    val mine: StateFlow<MyBarmanRequest?> =
        container.barmanRequestRepository.observeMine(me.uid)
            .map { MyBarmanRequest(it) }
            .catch { emit(MyBarmanRequest(null)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    fun submit(form: BarmanRequestForm, titlePhoto: Uri?, onSent: () -> Unit) {
        if (_sending.value) return
        if (BarmanRequestRules.errors(form.copy(hasTitlePhoto = titlePhoto != null), noticesRead = true).isNotEmpty()) return
        _sending.value = true
        viewModelScope.launch {
            runCatching { container.barmanRequestRepository.submit(me, form, titlePhoto) }
                .onSuccess {
                    _messages.emit(Txt.get(R.string.barman_request_sent))
                    onSent()
                }
                .onFailure { _messages.emit(Txt.get(R.string.barman_request_failed)) }
            _sending.value = false
        }
    }
}

/**
 * Bloque "Soy barman" del Perfil (#125): botón para pedirlo y estado de la solicitud.
 * Solo para Comensales con cuenta, y para quien ya fue aceptado (aviso y copiar el local).
 */
@Composable
fun BarmanRequestSection(
    me: UserProfile,
    snackbar: SnackbarHostState,
    onCopyLocal: (BarmanRequest) -> Unit
) {
    if (me.role == Role.ADMIN) return
    val vm = appViewModel(key = "barman_request_${me.uid}") { BarmanRequestViewModel(it, me) }
    val mine by vm.mine.collectAsStateWithLifecycle()
    val sending by vm.sending.collectAsStateWithLifecycle()
    var formOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val loaded = mine ?: return
    val request = loaded.request
    val accepted = request?.status == BarmanRequestStatus.ACCEPTED

    // Un Barman de antes (sin solicitud) no ve nada.
    if (me.role == Role.BARMAN && !accepted) return

    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                me.role == Role.BARMAN -> {
                    StatusLine(Icons.Outlined.CheckCircle, stringResource(R.string.barman_request_accepted))
                    val r = request
                    if (r != null && !r.noLocal && r.local.isNotBlank() && me.links.placeName != r.local) {
                        OutlinedButton(onClick = { onCopyLocal(r) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Place, null)
                            Spacer(Modifier.width(8.dp))
                            FitText(stringResource(R.string.barman_request_copy_local))
                        }
                    }
                }
                request?.status == BarmanRequestStatus.PENDING -> StatusLine(
                    Icons.Outlined.HourglassTop,
                    stringResource(R.string.barman_request_pending, DateUtils.date(request.createdAt))
                )
                else -> {
                    val next = BarmanRequestRules.nextAllowedAt(request)
                    val canSubmit = BarmanRequestRules.canSubmit(me.role, request)
                    if (request?.status == BarmanRequestStatus.REJECTED) {
                        StatusLine(Icons.Outlined.Info, stringResource(R.string.barman_request_rejected))
                        if (request.reason.isNotBlank()) {
                            Text(
                                stringResource(R.string.barman_request_reason, request.reason),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (!canSubmit && next != null) {
                            Text(
                                stringResource(R.string.barman_request_retry_from, DateUtils.date(next)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.barman_request_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(onClick = { formOpen = true }, enabled = canSubmit, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.LocalBar, null)
                        Spacer(Modifier.width(8.dp))
                        FitText(stringResource(R.string.barman_request_button))
                    }
                }
            }
        }
    }

    if (formOpen) {
        BarmanRequestDialog(
            sending = sending,
            onDismiss = { formOpen = false },
            onSubmit = { form, photo -> vm.submit(form, photo) { formOpen = false } }
        )
    }
}

@Composable
private fun StatusLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Formulario "Soy barman" a pantalla completa. */
@Composable
private fun BarmanRequestDialog(
    sending: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (BarmanRequestForm, Uri?) -> Unit
) {
    var local by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var noLocal by rememberSaveable { mutableStateOf(false) }
    var contact by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var links by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var noticesRead by rememberSaveable { mutableStateOf(false) }
    val picker = rememberPhotoPicker { photo = it.toString() }

    val form = BarmanRequestForm(local, address, noLocal, contact, title, links, hasTitlePhoto = photo != null)
    val errors = BarmanRequestRules.errors(form, noticesRead)
    val max = BarmanRequestRules.MAX_FIELD

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
                    Text(stringResource(R.string.barman_request_form_title), style = MaterialTheme.typography.titleLarge)
                }

                // Local (obligatorio salvo "No trabajo en un local")
                Row(
                    Modifier.fillMaxWidth().toggleable(noLocal, role = SemanticsRole.Switch) { noLocal = it },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.barman_request_no_local), Modifier.weight(1f))
                    Switch(checked = noLocal, onCheckedChange = null)
                }
                if (!noLocal) {
                    OutlinedTextField(
                        value = local, onValueChange = { local = it.take(max) },
                        label = { Text(stringResource(R.string.barman_request_local)) },
                        isError = BarmanFormError.LOCAL in errors && local.isNotEmpty(),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address, onValueChange = { address = it.take(max) },
                        label = { Text(stringResource(R.string.barman_request_local_address)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = contact, onValueChange = { contact = it.take(max) },
                    label = { Text(stringResource(R.string.barman_request_contact)) },
                    supportingText = { Text(stringResource(R.string.barman_request_contact_hint)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(max) },
                    label = {
                        Text(stringResource(if (noLocal) R.string.barman_request_title_required else R.string.barman_request_title_optional))
                    },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (noLocal) {
                    Text(stringResource(R.string.barman_request_title_photo), style = MaterialTheme.typography.labelLarge)
                    photo?.let { uri ->
                        Image(
                            rememberAsyncImagePainter(Uri.parse(uri)), null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.medium)
                        )
                    }
                    OutlinedButton(onClick = { picker.choose() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.PhotoCamera, null)
                        Spacer(Modifier.width(8.dp))
                        FitText(stringResource(if (photo == null) R.string.barman_request_add_photo else R.string.barman_request_change_photo))
                    }
                    Text(
                        stringResource(R.string.barman_request_photo_private),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = links, onValueChange = { links = it.take(BarmanRequestRules.MAX_LINKS) },
                    label = { Text(stringResource(R.string.barman_request_links)) },
                    modifier = Modifier.fillMaxWidth()
                )

                // Avisos, siempre visibles antes de enviar.
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.barman_request_notice_human), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(R.string.barman_request_notice_wait),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().toggleable(noticesRead, role = SemanticsRole.Checkbox) { noticesRead = it },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = noticesRead, onCheckedChange = null)
                    Text(stringResource(R.string.barman_request_notices_read))
                }

                val missing = errors.filter { it != BarmanFormError.NOTICES }
                if (missing.isNotEmpty()) {
                    Text(
                        stringResource(R.string.barman_request_missing, missing.joinToString(", ") { Txt.get(it.labelRes) }),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { FitText(stringResource(R.string.action_cancel)) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSubmit(form, photo?.let(Uri::parse)) },
                        enabled = errors.isEmpty() && !sending
                    ) {
                        if (sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else FitText(stringResource(R.string.barman_request_send))
                    }
                }
            }
        }
    }
}

private val BarmanFormError.labelRes: Int
    get() = when (this) {
        BarmanFormError.LOCAL -> R.string.barman_request_missing_local
        BarmanFormError.CONTACT -> R.string.barman_request_missing_contact
        BarmanFormError.TITLE -> R.string.barman_request_missing_title
        BarmanFormError.TITLE_PHOTO -> R.string.barman_request_missing_photo
        BarmanFormError.NOTICES -> R.string.barman_request_notices_read
    }
