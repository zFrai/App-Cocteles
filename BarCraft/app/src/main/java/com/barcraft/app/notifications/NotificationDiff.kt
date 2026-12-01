package com.barcraft.app.notifications

import com.barcraft.app.model.ChatRoom
import com.barcraft.app.model.Follow
import com.barcraft.app.model.Post

/**
 * Qué hay de nuevo entre dos lecturas de Firestore (#115). Lógica pura, sin Android, para poder
 * probarla. En la primera lectura ([previous] = null) no se avisa de nada: es lo que ya había.
 */
object NotificationDiff {

    /** Salas con un mensaje nuevo de la otra persona. [openRoomId] es el chat que tengo delante. */
    fun newMessages(
        previous: Map<String, Long>?,
        rooms: List<ChatRoom>,
        myUid: String,
        openRoomId: String?,
        /** Personas silenciadas o restringidas desde el menú del chat: no avisan. */
        silenced: Set<String> = emptySet()
    ): List<ChatRoom> {
        if (previous == null) return emptyList()
        return rooms.filter { r ->
            r.lastSenderId.isNotEmpty() && r.lastSenderId != myUid
                && r.id != openRoomId
                && !r.isBlocked
                && r.otherId(myUid) !in silenced
                && r.updatedAt > (previous[r.id] ?: 0L)
        }
    }

    fun messageMarks(rooms: List<ChatRoom>): Map<String, Long> = rooms.associate { it.id to it.updatedAt }

    /** Solicitudes o seguidores nuevos (seguimientos hacia mí que antes no estaban). */
    fun newFollowers(previous: Set<String>?, follows: List<Follow>, myUid: String): List<Follow> {
        if (previous == null) return emptyList()
        return follows.filter { it.followedId == myUid && it.followerId != myUid && it.id !in previous }
    }

    /** Mis publicaciones con comentarios nuevos y cuántos. */
    fun newComments(previous: Map<String, Int>?, posts: List<Post>): List<Pair<Post, Int>> {
        if (previous == null) return emptyList()
        return posts.mapNotNull { p ->
            val before = previous[p.id] ?: return@mapNotNull null // publicación nueva: aún sin avisos
            val added = p.commentCount - before
            if (added > 0) p to added else null
        }
    }

    fun commentMarks(posts: List<Post>): Map<String, Int> = posts.associate { it.id to it.commentCount }
}
