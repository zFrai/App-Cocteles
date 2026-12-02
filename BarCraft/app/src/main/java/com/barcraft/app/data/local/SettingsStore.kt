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
        const val KEY_DISMISSED_UPDATE = "dismissed_update_tag"
    }
}
