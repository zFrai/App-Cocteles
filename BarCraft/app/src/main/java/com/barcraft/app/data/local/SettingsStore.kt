package com.barcraft.app.data.local

import android.content.Context
import com.barcraft.app.ui.theme.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Preferencias sencillas del dispositivo: tema visual, modo invitado y avisos ya vistos. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("barcraft_settings", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(readTheme())
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    private val _guestMode = MutableStateFlow(prefs.getBoolean(KEY_GUEST, false))
    val guestMode: StateFlow<Boolean> = _guestMode.asStateFlow()

    /** true cuando ya se ha pedido el permiso de notificaciones una vez (#115). */
    val notificationsAsked: Boolean get() = prefs.getBoolean(KEY_NOTIF_ASKED, false)

    fun markNotificationsAsked() {
        prefs.edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
    }

    /**
     * Posición del control de "Solidez" de los temas: 0 = superficies lo más transparentes,
     * 1 = sólidas (por defecto).
     */
    private val _solidity = MutableStateFlow(prefs.getFloat(KEY_SOLIDITY, 1f).coerceIn(0f, 1f))
    val solidity: StateFlow<Float> = _solidity.asStateFlow()

    /** Cambia la solidez al momento; [persist] = false mientras se arrastra el control. */
    fun setSolidity(value: Float, persist: Boolean = true) {
        val v = value.coerceIn(0f, 1f)
        _solidity.value = v
        if (persist) prefs.edit().putFloat(KEY_SOLIDITY, v).apply()
    }

    /** Interruptor de Solidez: apagado, superficies sólidas y sin cóctel líquido (rendimiento). */
    private val _solidityEnabled = MutableStateFlow(prefs.getBoolean(KEY_SOLIDITY_ON, true))
    val solidityEnabled: StateFlow<Boolean> = _solidityEnabled.asStateFlow()

    fun setSolidityEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOLIDITY_ON, enabled).apply()
        _solidityEnabled.value = enabled
    }

    /**
     * "Perfil dinámico" de Barman y Admin: activa las animaciones decorativas en la Vista Barman.
     * Apagado por defecto. Comensales e invitados las tienen siempre (no lee este valor).
     */
    private val _dynamicProfile = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC_PROFILE, false))
    val dynamicProfile: StateFlow<Boolean> = _dynamicProfile.asStateFlow()

    fun setDynamicProfile(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_PROFILE, enabled).apply()
        _dynamicProfile.value = enabled
    }

    /** Etiqueta de la release ("v1.4.0") cuyo aviso de actualización se descartó con "Ahora no". */
    val dismissedUpdateTag: String? get() = prefs.getString(KEY_DISMISSED_UPDATE, null)

    fun setDismissedUpdateTag(tag: String) {
        prefs.edit().putString(KEY_DISMISSED_UPDATE, tag).apply()
    }

    fun setTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _theme.value = theme
    }

    /**
     * Barman o Admin viendo la app como Cliente (#123). Se guarda en el móvil y no cambia nada
     * de la cuenta: solo qué pestañas se ven.
     */
    private val _clientView = MutableStateFlow(prefs.getBoolean(KEY_CLIENT_VIEW, false))
    val clientView: StateFlow<Boolean> = _clientView.asStateFlow()

    fun setClientView(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLIENT_VIEW, enabled).apply()
        _clientView.value = enabled
    }

    fun setGuestMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST, enabled).apply()
        _guestMode.value = enabled
    }

    private fun readTheme(): AppTheme {
        val name = prefs.getString(KEY_THEME, null)
        return AppTheme.entries.firstOrNull { it.name == name } ?: AppTheme.DELUXE
    }

    private companion object {
        const val KEY_THEME = "app_theme"
        const val KEY_GUEST = "guest_mode"
        const val KEY_NOTIF_ASKED = "notifications_asked"
        const val KEY_CLIENT_VIEW = "client_view"
        const val KEY_SOLIDITY = "surface_solidity"
        const val KEY_SOLIDITY_ON = "surface_solidity_on"
        const val KEY_DYNAMIC_PROFILE = "dynamic_profile"
        const val KEY_DISMISSED_UPDATE = "dismissed_update_tag"
    }
}
