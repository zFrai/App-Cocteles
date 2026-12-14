@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.auth

import androidx.compose.ui.res.stringResource
import com.barcraft.app.R
import com.barcraft.app.ui.components.FitText
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barcraft.app.model.UserProfile
import com.barcraft.app.repository.AuthInput
import com.barcraft.app.ui.lock.findFragmentActivity
import com.barcraft.app.ui.lock.showCryptoBiometricPrompt
import com.barcraft.app.ui.lock.strongBiometricAvailable
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.launch

/** Login y registro, con opción de seguir sin cuenta (solo recetas). */
@Composable
fun AuthFlow(onContinueAsGuest: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    var registering by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fingerprintAvailable = remember { context.strongBiometricAvailable() }
    val messages = AuthMessages(
        error = state.error,
        errorField = state.errorField,
        info = state.info,
        onEdited = vm::onFieldEdited
    )

    // Google: selector de cuentas del sistema -> token -> Firebase.
    val onGoogle: () -> Unit = {
        vm.onGoogleStarted()
        scope.launch { vm.onGoogleResult(requestGoogleIdToken(context)) }
    }

    // Email + contraseña; si se marca "huella", primero se confirma la huella para cifrar el acceso.
    val onLogin: (String, String, Boolean) -> Unit = login@{ email, password, rememberFingerprint ->
        if (!vm.validateLogin(email, password)) return@login
        val activity = context.findFragmentActivity()
        if (!rememberFingerprint || activity == null) return@login vm.login(email, password)
        val cipher = vm.cipherToSaveFingerprint() ?: return@login
        showCryptoBiometricPrompt(
            activity, cipher,
            title = context.getString(R.string.auth_fingerprint_enable_title),
            subtitle = context.getString(R.string.auth_fingerprint_enable_subtitle),
            onSuccess = { vm.login(email, password, it) },
            onError = { message -> message?.let(vm::showError) }
        )
    }

    // Entrar con huella: la huella desbloquea el acceso guardado y se inicia sesión.
    val onFingerprintLogin: () -> Unit = fingerprint@{
        val activity = context.findFragmentActivity() ?: return@fingerprint
        val cipher = vm.cipherToLoginWithFingerprint() ?: return@fingerprint
        showCryptoBiometricPrompt(
            activity, cipher,
            title = context.getString(R.string.auth_fingerprint_login_title),
            subtitle = state.fingerprintEmail.orEmpty(),
            onSuccess = vm::loginWithFingerprint,
            onError = { message -> message?.let(vm::showError) }
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.background),
                    endY = 1400f
                )
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandHeader()
            Spacer(Modifier.height(32.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(targetState = registering, label = "auth") { isRegister ->
                    Column(Modifier.padding(24.dp)) {
                        if (isRegister) {
                            RegisterForm(
                                loading = state.loading,
                                messages = messages,
                                onRegister = vm::register,
                                onGoogle = onGoogle,
                                onGoLogin = { vm.clearMessages(); registering = false }
                            )
                        } else {
                            LoginForm(
                                loading = state.loading,
                                messages = messages,
                                fingerprintAvailable = fingerprintAvailable,
                                fingerprintEmail = state.fingerprintEmail.takeIf { fingerprintAvailable },
                                onLogin = onLogin,
                                onFingerprintLogin = onFingerprintLogin,
                                onForgetFingerprint = vm::forgetFingerprint,
                                onGoogle = onGoogle,
                                resetState = state.reset,
                                onSendReset = vm::resetPassword,
                                onResetDismiss = vm::clearPasswordReset,
                                onGoRegister = { vm.clearMessages(); registering = true }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onContinueAsGuest) {
                FitText(stringResource(R.string.auth_continue_as_guest))
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(84.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.LocalBar, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(44.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
    Text(
        stringResource(R.string.auth_tagline),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun LoginForm(
    loading: Boolean,
    messages: AuthMessages,
    fingerprintAvailable: Boolean,
    fingerprintEmail: String?,
    onLogin: (String, String, Boolean) -> Unit,
    onFingerprintLogin: () -> Unit,
    onForgetFingerprint: () -> Unit,
    onGoogle: () -> Unit,
    resetState: PasswordResetState,
    onSendReset: (String) -> Unit,
    onResetDismiss: () -> Unit,
    onGoRegister: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var rememberFingerprint by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }

    if (showReset) {
        ForgotPasswordDialog(
            initialEmail = email,
            state = resetState,
            onSend = onSendReset,
            onDismiss = { showReset = false; onResetDismiss() }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.auth_login_title), style = MaterialTheme.typography.headlineSmall)
        if (fingerprintEmail != null) {
            FilledTonalButton(
                onClick = onFingerprintLogin,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Outlined.Fingerprint, null)
                Spacer(Modifier.width(8.dp))
                FitText(stringResource(R.string.auth_login_with_fingerprint))
            }
            Text(
                fingerprintEmail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            OrDivider()
        }
        AuthField(
            email, { email = it; messages.onEdited(AuthInput.EMAIL) },
            stringResource(R.string.auth_email), Icons.Outlined.Email, KeyboardType.Email,
            error = messages.errorFor(AuthInput.EMAIL)
        )
        PasswordField(
            password, { password = it; messages.onEdited(AuthInput.PASSWORD) },
            stringResource(R.string.auth_password), ImeAction.Done,
            error = messages.errorFor(AuthInput.PASSWORD)
        ) {
            onLogin(email, password, rememberFingerprint)
        }
        TextButton(onClick = { onResetDismiss(); showReset = true }, modifier = Modifier.align(Alignment.End)) {
            FitText(stringResource(R.string.auth_forgot_password))
        }
        if (fingerprintAvailable) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rememberFingerprint, onCheckedChange = { rememberFingerprint = it })
                Text(
                    if (fingerprintEmail == null) stringResource(R.string.auth_remember_fingerprint) else stringResource(R.string.auth_use_account_with_fingerprint),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        PrimaryAction(stringResource(R.string.auth_login_button), loading) { onLogin(email, password, rememberFingerprint) }
        FormMessage(messages)
        GoogleButton(loading, onGoogle)
        OutlinedButton(onClick = onGoRegister, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            FitText(stringResource(R.string.auth_go_to_register))
        }
        if (fingerprintEmail != null) {
            TextButton(onClick = onForgetFingerprint, modifier = Modifier.fillMaxWidth()) {
                FitText(stringResource(R.string.auth_forget_fingerprint))
            }
        }
    }
}

/**
 * "He olvidado mi contraseña": pide el email (ya relleno si se escribió) y Firebase envía el enlace.
 * Siempre muestra el mismo aviso, para no revelar qué emails tienen cuenta.
 */
@Composable
private fun ForgotPasswordDialog(
    initialEmail: String,
    state: PasswordResetState,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf(initialEmail.trim()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Lock, null) },
        title = { Text(stringResource(R.string.auth_reset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.sent) {
                    Text(stringResource(R.string.auth_reset_email_sent), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.auth_reset_fingerprint_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(stringResource(R.string.auth_reset_message), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(stringResource(R.string.auth_email)) },
                        leadingIcon = { Icon(Icons.Outlined.Email, null) },
                        singleLine = true,
                        enabled = !state.sending,
                        isError = state.error != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSend(email) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        stringResource(R.string.auth_reset_google_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (state.sent) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.auth_reset_done)) }
            } else {
                TextButton(onClick = { onSend(email) }, enabled = !state.sending) {
                    if (state.sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text(stringResource(R.string.auth_reset_send))
                }
            }
        },
        dismissButton = {
            if (!state.sent) TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun OrDivider() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            stringResource(R.string.auth_or_divider),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(Modifier.weight(1f))
    }
}

@Composable
private fun GoogleButton(loading: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        FitText(stringResource(R.string.auth_continue_with_google))
    }
}

@Composable
private fun RegisterForm(
    loading: Boolean,
    messages: AuthMessages,
    onRegister: (String, String, String, String) -> Unit,
    onGoogle: () -> Unit,
    onGoLogin: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.auth_register_title), style = MaterialTheme.typography.headlineSmall)
        // Toda cuenta nueva es de Comensal; para ser Barman se pide desde Perfil (#125).
        Text(
            stringResource(R.string.auth_register_role_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AuthField(
            name, { name = it; messages.onEdited(AuthInput.NAME) },
            stringResource(R.string.auth_display_name), Icons.Outlined.Person, KeyboardType.Text,
            error = messages.errorFor(AuthInput.NAME)
        )
        AuthField(
            email, { email = it; messages.onEdited(AuthInput.EMAIL) },
            stringResource(R.string.auth_email), Icons.Outlined.Email, KeyboardType.Email,
            error = messages.errorFor(AuthInput.EMAIL)
        )
        PasswordField(
            password, { password = it; messages.onEdited(AuthInput.PASSWORD) },
            stringResource(R.string.auth_password_min), ImeAction.Next,
            error = messages.errorFor(AuthInput.PASSWORD)
        )
        PasswordField(
            confirm, { confirm = it; messages.onEdited(AuthInput.CONFIRM) },
            stringResource(R.string.auth_password_repeat), ImeAction.Done,
            error = messages.errorFor(AuthInput.CONFIRM)
        ) {
            onRegister(name, email, password, confirm)
        }
        PrimaryAction(stringResource(R.string.auth_register_button), loading) { onRegister(name, email, password, confirm) }
        FormMessage(messages)
        OrDivider()
        // Con Google no hace falta nombre ni contraseña: se usan los de la cuenta de Google.
        GoogleButton(loading, onGoogle)
        TextButton(onClick = onGoLogin, modifier = Modifier.fillMaxWidth()) {
            FitText(stringResource(R.string.auth_go_to_login))
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    keyboardType: KeyboardType,
    error: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { FieldError(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PasswordField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    imeAction: ImeAction,
    error: String? = null,
    onDone: () -> Unit = {}
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (visible) stringResource(R.string.auth_hide_password) else stringResource(R.string.auth_show_password)
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { FieldError(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Avisos del formulario: los de un campo van bajo ese campo; el resto, bajo el botón principal (#193). */
private class AuthMessages(
    val error: String?,
    val errorField: AuthInput?,
    val info: String?,
    val onEdited: (AuthInput) -> Unit
) {
    fun errorFor(field: AuthInput): String? = error.takeIf { errorField == field }
    val generalError: String? get() = error.takeIf { errorField == null }
}

/** Aviso bajo un campo. */
@Composable
private fun FieldError(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall)
}

/**
 * Aviso general justo bajo el botón principal. Si aparece fuera de la pantalla (teclado abierto,
 * pantalla pequeña), se desplaza para que se vea.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FormMessage(messages: AuthMessages) {
    val text = messages.generalError ?: messages.info ?: return
    val isError = messages.generalError != null
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(text) { requester.bringIntoView() }
    Text(
        text,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(requester)
    )
}

@Composable
private fun PrimaryAction(label: String, loading: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp)
            )
        } else {
            FitText(label)
        }
    }
}

/** Mientras se carga el perfil del usuario. */
@Composable
fun SessionLoadingScreen(onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.auth_loading), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))
        TextButton(onClick = onLogout) { FitText(stringResource(R.string.auth_logout)) }
    }
}

/** Pantalla para cuentas bloqueadas por un Admin. */
@Composable
fun BannedScreen(profile: UserProfile, onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.Block, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.auth_banned_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.auth_banned_message, profile.name),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onLogout) { FitText(stringResource(R.string.auth_logout)) }
    }
}
