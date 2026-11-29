package com.barcraft.app.data.local

import android.content.Context
import com.barcraft.app.ui.theme.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Preferencias sencillas del dispositivo: tema visual y modo invitado. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("barcraft_settings", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(readTheme())
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    /**
     * Tema impuesto por el rol (Noche para comensales, #124), o null si la persona elige el suyo.
     * No se guarda: depende de quién tenga la sesión abierta. El tema elegido sigue guardado
     * y vuelve si el rol cambia (por ejemplo, si un Admin le hace Barman).
     */
    private val _roleTheme = MutableStateFlow<AppTheme?>(null)
    val roleTheme: StateFlow<AppTheme?> = _roleTheme.asStateFlow()

    fun setRoleTheme(theme: AppTheme?) {
        _roleTheme.value = theme
    }

    private val _guestMode = MutableStateFlow(prefs.getBoolean(KEY_GUEST, false))
    val guestMode: StateFlow<Boolean> = _guestMode.asStateFlow()

    /** true cuando ya se ha pedido el permiso de notificaciones una vez (#115). */
    val notificationsAsked: Boolean get() = prefs.getBoolean(KEY_NOTIF_ASKED, false)

    fun markNotificationsAsked() {
        prefs.edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
    }

    fun setTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _theme.value = theme
    }

    fun setGuestMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST, enabled).apply()
        _guestMode.value = enabled
    }

    private fun readTheme(): AppTheme {
        val name = prefs.getString(KEY_THEME, null)
        return AppTheme.entries.firstOrNull { it.name == name && it != AppTheme.NOCHE } ?: AppTheme.DELUXE
    }

    private companion object {
        const val KEY_THEME = "app_theme"
        const val KEY_GUEST = "guest_mode"
        const val KEY_NOTIF_ASKED = "notifications_asked"
    }
}
