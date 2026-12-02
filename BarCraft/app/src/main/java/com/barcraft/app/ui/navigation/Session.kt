@file:OptIn(ExperimentalCoroutinesApi::class)

package com.barcraft.app.ui.navigation

import androidx.compose.runtime.compositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.model.Role
import com.barcraft.app.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** En qué situación está la persona que usa la app. */
sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    /** Sin cuenta: solo recetas locales. [firebaseEnabled] = false si falta google-services.json. */
    data class Local(val firebaseEnabled: Boolean) : SessionState
    data class SignedIn(val profile: UserProfile) : SessionState
    data class Banned(val profile: UserProfile) : SessionState
}

/**
 * Qué parte de la app se ve (#123).
 * - BARMAN: empieza en Recetas (Mis cócteles) y se pueden crear y editar recetas.
 * - CLIENTE: sin Recetas; empieza en Comunidad y tiene Favoritos.
 */
enum class AppView { BARMAN, CLIENTE }

/**
 * Vista que toca: Barman y Admin están en la Vista Barman salvo que elijan ver la de Cliente.
 * Comensales e invitados siempre ven la de Cliente. Sin Firebase (modo local, sin roles) se ve la de Barman.
 */
fun viewFor(role: Role?, clientViewChosen: Boolean, firebaseEnabled: Boolean = true): AppView = when {
    !firebaseEnabled -> AppView.BARMAN
    (role == Role.BARMAN || role == Role.ADMIN) && !clientViewChosen -> AppView.BARMAN
    else -> AppView.CLIENTE
}

/**
 * Animaciones decorativas: siempre en la Vista Cliente (comensales, invitados y Barman/Admin
 * mirando como cliente); en la Vista Barman solo con "Perfil dinámico" activado.
 */
fun dynamicEffectsFor(view: AppView, dynamicProfile: Boolean): Boolean =
    view == AppView.CLIENTE || dynamicProfile

/** Datos de sesión que cualquier pantalla puede leer. */
data class AppSession(
    val profile: UserProfile? = null,
    val firebaseEnabled: Boolean = false,
    val view: AppView = viewFor(profile?.role, clientViewChosen = false, firebaseEnabled = firebaseEnabled)
) {
    val isSignedIn: Boolean get() = profile != null
    val isAdmin: Boolean get() = profile?.isAdmin == true
    /** Rol actual. Sin cuenta se trata como comensal. */
    val role: Role get() = profile?.role ?: Role.CLIENTE
    val uid: String? get() = profile?.uid
    /** Crear, editar o guardar recetas propias: solo en la Vista Barman. */
    val canCreateRecipes: Boolean get() = view == AppView.BARMAN
    /** Barman y Admin pueden pasar a la Vista Cliente y volver. */
    val canSwitchView: Boolean get() = firebaseEnabled && (role == Role.BARMAN || role == Role.ADMIN)
}

val LocalAppSession = compositionLocalOf { AppSession() }

class SessionViewModel(private val container: AppContainer) : ViewModel() {

    /** Cuentas a las que ya se ha intentado dar @tag en esta ejecución (para no repetirlo en cada cambio). */
    private val tagRequested = mutableSetOf<String>()

    /** Cuentas cuyo email ya se ha sincronizado en esta ejecución. */
    private val emailSynced = mutableSetOf<String>()

    /** Una vez por ejecución: email a emails/{uid} y, si estaba en el perfil público, se borra de ahí. */
    private fun syncEmail(profile: UserProfile) {
        if (!emailSynced.add(profile.uid)) return
        viewModelScope.launch {
            val email = container.authRepository.currentEmail.ifBlank { profile.email }
            runCatching { container.userRepository.syncPrivateEmail(profile.uid, email, publicCopy = profile.email.isNotBlank()) }
                .onFailure { emailSynced.remove(profile.uid) }
        }
    }

    /** Las cuentas sin @tag (nuevas o de antes de existir) reciben uno al entrar. */
    private fun assignTagIfMissing(profile: UserProfile) {
        if (profile.tag.isNotBlank() || profile.banned || !tagRequested.add(profile.uid)) return
        viewModelScope.launch {
            runCatching { container.userRepository.ensureTag(profile.uid, profile.name) }
                .onFailure { tagRequested.remove(profile.uid) } // se reintenta la próxima vez
        }
    }

    val state: StateFlow<SessionState> =
        if (!container.firebaseEnabled) {
            MutableStateFlow(SessionState.Local(firebaseEnabled = false))
        } else {
            combine(container.authRepository.observeUid(), container.settings.guestMode) { uid, guest -> uid to guest }
                .flatMapLatest { (uid, guest) ->
                    when {
                        uid != null -> container.userRepository.observeUser(uid)
                            .onEach { if (it == null) runCatching { container.authRepository.ensureProfile(uid) } }
                            .onEach { it?.let(::assignTagIfMissing) }
                            .onEach { it?.let(::syncEmail) }
                            // El email propio se toma de Firebase Auth, no del documento público.
                            .map { it?.copy(email = container.authRepository.currentEmail) }
                            .map { profile ->
                                when {
                                    profile == null -> SessionState.Loading
                                    profile.banned -> SessionState.Banned(profile)
                                    else -> SessionState.SignedIn(profile)
                                }
                            }
                        guest -> flowOf(SessionState.Local(firebaseEnabled = true))
                        else -> flowOf(SessionState.SignedOut)
                    }
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionState.Loading)
        }

    fun continueAsGuest() = container.settings.setGuestMode(true)

    /** Barman o Admin viendo la app como Cliente. */
    val clientView: StateFlow<Boolean> = container.settings.clientView

    /** "Perfil dinámico" de Barman y Admin. */
    val dynamicProfile: StateFlow<Boolean> = container.settings.dynamicProfile

    /** Interruptor de Solidez: apagado quita el cóctel líquido. */
    val solidityEnabled: StateFlow<Boolean> = container.settings.solidityEnabled


    /** Sale del modo invitado para ir a la pantalla de inicio de sesión. */
    fun goToLogin() = container.settings.setGuestMode(false)

    fun logout() {
        container.settings.setGuestMode(false)
        if (!container.firebaseEnabled) return
        val uid = container.authRepository.currentUid
        viewModelScope.launch {
            // Este móvil deja de recibir avisos de la cuenta (#115); sin conexión no se espera más de 3 s.
            if (uid != null) withTimeoutOrNull(3_000) { runCatching { container.pushTokenRepository.unregister(uid) } }
            container.authRepository.logout()
        }
    }
}
