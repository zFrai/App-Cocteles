package com.barcraft.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.data.local.BiometricCredentialStore
import com.barcraft.app.repository.AuthException
import com.barcraft.app.repository.AuthInput
import com.barcraft.app.utils.Txt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.crypto.Cipher

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    /** Campo bajo el que se enseña [error] (null: bajo el botón principal del formulario). */
    val errorField: AuthInput? = null,
    val info: String? = null,
    /** Cuenta guardada en este móvil para entrar con huella (null si no hay). */
    val fingerprintEmail: String? = null,
    /** Diálogo "He olvidado mi contraseña". */
    val reset: PasswordResetState = PasswordResetState()
)

/** Estado del diálogo para recuperar la contraseña. */
data class PasswordResetState(
    val sending: Boolean = false,
    val error: String? = null,
    /** El enlace se ha pedido: se muestra siempre el mismo aviso, tenga cuenta o no. */
    val sent: Boolean = false
)

class AuthViewModel(private val container: AppContainer) : ViewModel() {

    private val bioStore = container.biometricLogin

    private val _state = MutableStateFlow(AuthUiState(fingerprintEmail = bioStore.savedEmail))
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    /** Comprueba los campos antes de pedir la huella o llamar a Firebase. */
    fun validateLogin(email: String, password: String): Boolean {
        if (!emailRegex.matches(email.trim())) { fail(Txt.get(R.string.auth_error_invalid_email), AuthInput.EMAIL); return false }
        if (password.isEmpty()) { fail(Txt.get(R.string.auth_error_empty_password), AuthInput.PASSWORD); return false }
        return true
    }

    /**
     * Entra con email y contraseña. Si llega [authorizedCipher] (huella ya puesta), las credenciales
     * se guardan cifradas para poder entrar con huella la próxima vez, pero solo si el login funciona.
     */
    fun login(email: String, password: String, authorizedCipher: Cipher? = null) {
        if (!validateLogin(email, password)) return
        val pending = authorizedCipher?.let { runCatching { bioStore.seal(it, email.trim(), password) }.getOrNull() }
        run {
            container.authRepository.login(email, password).onSuccess {
                if (pending != null) {
                    bioStore.save(pending)
                    _state.update { it.copy(fingerprintEmail = pending.email) }
                }
            }
        }
    }

    fun register(name: String, email: String, password: String, confirm: String) {
        if (name.trim().length < 2) return fail(Txt.get(R.string.auth_error_short_name), AuthInput.NAME)
        if (!emailRegex.matches(email.trim())) return fail(Txt.get(R.string.auth_error_invalid_email), AuthInput.EMAIL)
        if (password.length < 6) return fail(Txt.get(R.string.auth_error_short_password), AuthInput.PASSWORD)
        if (password != confirm) return fail(Txt.get(R.string.auth_error_password_mismatch), AuthInput.CONFIRM)
        run { container.authRepository.register(name, email, password) }
    }

    // ---------- Google ----------

    /** Se está abriendo el selector de cuentas de Google. */
    fun onGoogleStarted() = _state.update { it.copy(loading = true, error = null, errorField = null, info = null) }

    fun onGoogleResult(result: GoogleTokenResult) {
        when (result) {
            is GoogleTokenResult.Success -> run { container.authRepository.signInWithGoogle(result.idToken) }
            is GoogleTokenResult.Error -> fail(result.message)
            GoogleTokenResult.Cancelled -> _state.update { it.copy(loading = false) }
        }
    }

    // ---------- Huella ----------

    /** Cipher para guardar las credenciales (null si este móvil no lo permite). */
    fun cipherToSaveFingerprint(): Cipher? = bioStore.encryptCipher().also {
        if (it == null) fail(Txt.get(R.string.auth_error_fingerprint_unsupported))
    }

    /** Cipher para leer las credenciales guardadas (null si ya no valen; el mensaje lo pone esta función). */
    fun cipherToLoginWithFingerprint(): Cipher? = when (val unlock = bioStore.decryptCipher()) {
        is BiometricCredentialStore.Unlock.Ready -> unlock.cipher
        BiometricCredentialStore.Unlock.Invalidated -> {
            _state.update { it.copy(fingerprintEmail = null) }
            fail(Txt.get(R.string.auth_error_fingerprint_changed))
            null
        }
        BiometricCredentialStore.Unlock.Missing -> {
            _state.update { it.copy(fingerprintEmail = null) }
            null
        }
    }

    /** La huella se ha reconocido: se leen las credenciales y se entra. */
    fun loginWithFingerprint(authorizedCipher: Cipher) {
        val credentials = bioStore.read(authorizedCipher)
        if (credentials == null) {
            forgetFingerprint()
            return fail(Txt.get(R.string.auth_error_fingerprint_unreadable))
        }
        val (email, password) = credentials
        run {
            val result = container.authRepository.login(email, password)
            val error = result.exceptionOrNull()
            if (error is AuthException && error.wrongCredentials) {
                // La contraseña guardada ya no sirve: se olvida para no seguir fallando.
                forgetFingerprint()
                Result.failure(AuthException(Txt.get(R.string.auth_error_password_changed)))
            } else {
                result
            }
        }
    }

    /** Borra el acceso con huella guardado en este móvil. */
    fun forgetFingerprint() {
        bioStore.clear()
        _state.update { it.copy(fingerprintEmail = null) }
    }

    fun showError(message: String) = fail(message)

    // ---------- Contraseña olvidada ----------

    /**
     * Pide a Firebase el correo para elegir otra contraseña. Al entrar después con la nueva,
     * el acceso con huella guardado deja de valer: [loginWithFingerprint] lo borra y lo avisa.
     */
    fun resetPassword(email: String) {
        if (_state.value.reset.sending) return
        if (!emailRegex.matches(email.trim())) {
            _state.update { it.copy(reset = PasswordResetState(error = Txt.get(R.string.auth_error_invalid_email))) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(reset = PasswordResetState(sending = true)) }
            val result = container.authRepository.sendPasswordReset(email)
            _state.update {
                it.copy(
                    reset = PasswordResetState(
                        sent = result.isSuccess,
                        error = result.exceptionOrNull()?.message
                    )
                )
            }
        }
    }

    /** Se cierra el diálogo de recuperar la contraseña. */
    fun clearPasswordReset() = _state.update { it.copy(reset = PasswordResetState()) }

    fun clearMessages() = _state.update { it.copy(error = null, errorField = null, info = null) }

    /** Se ha escrito en [field]: si el aviso era de ese campo, se quita. */
    fun onFieldEdited(field: AuthInput) {
        if (_state.value.errorField == field) clearMessages()
    }

    private fun fail(message: String, field: AuthInput? = null) =
        _state.update { it.copy(loading = false, error = message, errorField = field, info = null) }

    private fun run(block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, errorField = null, info = null) }
            val result = block()
            if (result.isSuccess) {
                container.settings.setGuestMode(false)
                container.appLock.unlock() // acaba de identificarse: no pedimos también el PIN
            }
            val error = result.exceptionOrNull()
            _state.update {
                it.copy(loading = false, error = error?.message, errorField = (error as? AuthException)?.field)
            }
        }
    }
}
