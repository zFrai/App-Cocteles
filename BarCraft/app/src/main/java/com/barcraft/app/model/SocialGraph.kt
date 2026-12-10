package com.barcraft.app.model

import com.barcraft.app.R
import com.barcraft.app.utils.Txt

/**
 * Seguimiento en un solo sentido (`follows/{followerUid_followedUid}`), como en Instagram.
 * Si la cuenta seguida es privada empieza como solicitud ([accepted] = false) hasta que la acepta.
 */
data class Follow(
    val id: String,
    val followerId: String,
    val followedId: String,
    val accepted: Boolean,
    val createdAt: Long
)

/** Estado de un seguimiento visto desde un lado. */
enum class FollowState { NONE, REQUESTED, FOLLOWING }

/**
 * Amistad del sistema anterior (`friendships/{uidA_uidB}`). Ya no se crean: al entrar se convierten
 * en seguimientos (ver FriendsRepository.migrateFriendships).
 */
data class Friendship(
    val id: String,
    val users: List<String>,
    val names: Map<String, String>,
    val requesterId: String,
    val accepted: Boolean,
    val createdAt: Long
) {
    fun otherId(myUid: String): String = users.firstOrNull { it != myUid } ?: myUid
    fun otherName(myUid: String): String = names[otherId(myUid)] ?: Txt.get(R.string.user_fallback_name)
    fun isIncomingFor(myUid: String): Boolean = !accepted && requesterId != myUid
}

/** Ajustes privados de cada usuario (`users/{uid}/private/settings`): solo los ve él. */
data class PrivateSettings(
    val favorites: List<String> = emptyList(),
    val blocked: List<String> = emptyList(),
    /** true cuando las amistades antiguas ya se han convertido en seguimientos. */
    val followsMigrated: Boolean = false,
    val notifications: NotificationPrefs = NotificationPrefs(),
    /** Personas silenciadas: sus mensajes no avisan. */
    val muted: List<String> = emptyList(),
    /**
     * Personas restringidas: sus mensajes no avisan y su conversación pasa a "Restringidos", al
     * final de la lista de chats. La otra persona no se entera.
     */
    val restricted: List<String> = emptyList(),
    /** Apodos que yo pongo a otras personas (uid -> apodo). Solo los veo yo. */
    val nicknames: Map<String, String> = emptyMap()
) {
    /** Sus mensajes no deben avisar (silenciada o restringida). */
    fun isSilenced(uid: String): Boolean = uid in muted || uid in restricted

    /** El apodo que le he puesto, o [name] si no tiene. */
    fun displayName(uid: String, name: String): String = nicknames[uid]?.takeIf { it.isNotBlank() } ?: name

    companion object {
        const val NICKNAME_MAX = 30
    }
}

/**
 * Qué avisos quiere recibir cada uno. Se guardan en `users/{uid}/private/settings` y los usa
 * NotificationWatcher (#115), que avisa mientras la app está viva. Los avisos con la app cerrada
 * necesitarían Cloud Functions (plan Blaze de Firebase).
 */
data class NotificationPrefs(
    val comments: Boolean = true,
    val messages: Boolean = true,
    val followers: Boolean = true
) {
    companion object {
        const val COMMENTS = "notifyComments"
        const val MESSAGES = "notifyMessages"
        const val FOLLOWERS = "notifyFollowers"
    }
}

