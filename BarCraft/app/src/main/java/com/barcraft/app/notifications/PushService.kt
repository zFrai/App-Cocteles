package com.barcraft.app.notifications

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.barcraft.app.BarCraftApplication
import com.barcraft.app.BuildConfig
import com.barcraft.app.R
import com.barcraft.app.model.PushPayload
import com.barcraft.app.utils.Txt
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Avisos de las Cloud Functions por FCM (#115): llegan aunque la app esté cerrada. Son mensajes solo
 * de datos, así que siempre pasan por aquí y se enseñan con los mismos canales y ajustes que los de
 * [NotificationWatcher] (el servidor ya respeta los ajustes, silenciados y restringidos).
 *
 * Mientras [BuildConfig.SERVER_PUSH] sea false, el token se guarda igualmente pero los avisos los
 * da [NotificationWatcher]; así no salen repetidos si las funciones aún no están desplegadas.
 */
class PushService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val container get() = (application as BarCraftApplication).container

    override fun onNewToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        scope.launch { runCatching { container.pushTokenRepository.register(uid, token) } }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (!BuildConfig.SERVER_PUSH) return
        // Solo para la cuenta con la sesión abierta en este móvil.
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (message.data["recipient"] != uid) return
        val notifier = container.notifier
        val foreground = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        when (val p = PushPayload.parse(message.data)) {
            is PushPayload.Message ->
                if (!(foreground && NotificationRoute.openRoomId == p.roomId)) {
                    notifier.message(p.roomId, p.title.ifBlank { Txt.get(R.string.user_fallback_name) }, p.preview)
                }
            is PushPayload.Follow ->
                notifier.follower(p.followerId, p.name.ifBlank { Txt.get(R.string.user_fallback_name) }, p.pending)
            is PushPayload.Comment ->
                if (!(foreground && NotificationRoute.openPostId == p.postId)) notifier.comments(p.postId, 1, p.preview)
            null -> Unit
        }
    }
}
