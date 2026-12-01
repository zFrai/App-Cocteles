package com.barcraft.app.notifications

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.utils.Txt
import com.barcraft.app.model.NotificationPrefs
import com.barcraft.app.model.PrivateSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Avisos sin servidor (#115): mientras la app está abierta o en segundo plano, escucha en Firestore
 * los chats, los seguidores y los comentarios de mis publicaciones, y enseña una notificación local
 * con lo nuevo. Si Android cierra la app, los avisos no llegan hasta volver a abrirla; para eso haría
 * falta Firebase Cloud Messaging con Cloud Functions (plan Blaze).
 */
class NotificationWatcher(private val container: AppContainer) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val notifier get() = container.notifier

    fun start() {
        notifier.createChannels()
        scope.launch {
            container.authRepository.observeUid().distinctUntilChanged().collectLatest { uid ->
                if (uid == null) return@collectLatest // al cerrar sesión se dejan de escuchar
                coroutineScope {
                    val prefs = container.userRepository.observeNotificationPrefs(uid)
                        .catch { emit(NotificationPrefs()) }
                        .stateIn(this, SharingStarted.Eagerly, NotificationPrefs())
                    // Silenciados, restringidos y apodos (menú ⋮ de cada chat).
                    val settings = container.friendsRepository.observeSettings(uid)
                        .catch { emit(PrivateSettings()) }
                        .stateIn(this, SharingStarted.Eagerly, PrivateSettings())
                    launch { watchMessages(uid, prefs, settings) }
                    launch { watchFollowers(uid, prefs) }
                    launch { watchComments(uid, prefs) }
                }
            }
        }
    }

    private fun inForeground(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private suspend fun watchMessages(
        uid: String,
        prefs: StateFlow<NotificationPrefs>,
        settings: StateFlow<PrivateSettings>
    ) {
        var marks: Map<String, Long>? = null
        container.chatRepository.observeRooms(uid).catch { }.collect { rooms ->
            // Con la app delante no se avisa del chat abierto; en segundo plano, de todos.
            val open = if (inForeground()) NotificationRoute.openRoomId else null
            if (prefs.value.messages) {
                val s = settings.value
                val silenced = (s.muted + s.restricted).toSet()
                NotificationDiff.newMessages(marks, rooms, uid, open, silenced).forEach { room ->
                    notifier.message(room, uid, s.displayName(room.otherId(uid), room.otherName(uid)))
                }
            }
            marks = NotificationDiff.messageMarks(rooms)
        }
    }

    private suspend fun watchFollowers(uid: String, prefs: StateFlow<NotificationPrefs>) {
        var seen: Set<String>? = null
        container.friendsRepository.observeFollowers(uid).catch { }.collect { follows ->
            val fresh = NotificationDiff.newFollowers(seen, follows, uid)
            seen = follows.map { it.id }.toSet()
            if (!prefs.value.followers) return@collect
            fresh.forEach { f ->
                val name = withTimeoutOrNull(NAME_TIMEOUT_MS) {
                    container.userRepository.observeUser(f.followerId).firstOrNull()?.name
                }
                notifier.follower(f.followerId, name ?: Txt.get(R.string.user_fallback_name), pending = !f.accepted)
            }
        }
    }

    private suspend fun watchComments(uid: String, prefs: StateFlow<NotificationPrefs>) {
        var marks: Map<String, Int>? = null
        container.socialRepository.observeByAuthor(uid).catch { }.collect { posts ->
            // Si estoy viendo la publicación (por ejemplo, porque comento yo), no se avisa.
            val open = if (inForeground()) NotificationRoute.openPostId else null
            if (prefs.value.comments) {
                NotificationDiff.newComments(marks, posts)
                    .filter { (post, _) -> post.id != open }
                    .forEach { (post, added) -> notifier.comments(post, added) }
            }
            marks = NotificationDiff.commentMarks(posts)
        }
    }

    private companion object {
        const val NAME_TIMEOUT_MS = 5_000L
    }
}
