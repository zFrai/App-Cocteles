package com.barcraft.app.notifications

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pantalla que abre una notificación al tocarla (#115). MainActivity la deja aquí y la navegación
 * la recoge. También guarda qué chat está abierto, para no avisar de lo que ya se está viendo.
 */
object NotificationRoute {
    const val EXTRA_ROUTE = "com.barcraft.app.NOTIFICATION_ROUTE"

    /** Solo se aceptan estas pantallas: la actividad es pública y cualquier app podría enviar el extra. */
    private val ALLOWED = listOf("chat/", "user/", "post/")

    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    fun offer(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_ROUTE) ?: return
        if (isAllowed(route)) _pending.value = route
        intent.removeExtra(EXTRA_ROUTE) // que no se repita al girar la pantalla
    }

    fun isAllowed(route: String): Boolean =
        ALLOWED.any { route.startsWith(it) } && route.count { it == '/' } == 1 && route.length <= 200

    fun consume(): String? = _pending.value.also { _pending.value = null }

    /** Chat que se está viendo ahora mismo (lo pone ChatScreen), o null. */
    @Volatile var openRoomId: String? = null

    /** Publicación que se está viendo ahora mismo (la pone PostDetailScreen), o null. */
    @Volatile var openPostId: String? = null
}
