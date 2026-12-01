package com.barcraft.app.notifications

import com.barcraft.app.model.ChatRoom
import com.barcraft.app.model.Follow
import com.barcraft.app.model.Post
import com.barcraft.app.model.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Qué se avisa y qué no (#115). */
class NotificationDiffTest {

    private val yo = "yo"

    private fun room(id: String, sender: String, at: Long, blocked: Boolean = false) = ChatRoom(
        id = id, participants = listOf(yo, "otro"), names = mapOf("otro" to "Otro"),
        lastMessage = "hola", lastSenderId = sender, updatedAt = at,
        blockedBy = if (blocked) listOf("otro") else emptyList()
    )

    private fun follow(from: String, accepted: Boolean = false) =
        Follow(id = "${from}_$yo", followerId = from, followedId = yo, accepted = accepted, createdAt = 0)

    private fun post(id: String, comments: Int) =
        Post(id = id, authorId = yo, authorName = "Yo", authorRole = Role.BARMAN, text = "texto", commentCount = comments)

    @Test fun laPrimeraLecturaNoAvisa() {
        assertTrue(NotificationDiff.newMessages(null, listOf(room("a", "otro", 5)), yo, null).isEmpty())
        assertTrue(NotificationDiff.newFollowers(null, listOf(follow("x")), yo).isEmpty())
        assertTrue(NotificationDiff.newComments(null, listOf(post("p", 3))).isEmpty())
    }

    @Test fun mensajeNuevoDeLaOtraPersona() {
        val marks = mapOf("a" to 5L)
        assertEquals(listOf("a"), NotificationDiff.newMessages(marks, listOf(room("a", "otro", 9)), yo, null).map { it.id })
    }

    @Test fun noAvisaDeMisMensajesNiDelChatAbiertoNiBloqueados() {
        val marks = mapOf("a" to 5L)
        assertTrue(NotificationDiff.newMessages(marks, listOf(room("a", yo, 9)), yo, null).isEmpty())
        assertTrue(NotificationDiff.newMessages(marks, listOf(room("a", "otro", 9)), yo, openRoomId = "a").isEmpty())
        assertTrue(NotificationDiff.newMessages(marks, listOf(room("a", "otro", 9, blocked = true)), yo, null).isEmpty())
        assertTrue(NotificationDiff.newMessages(marks, listOf(room("a", "otro", 5)), yo, null).isEmpty())
    }

    @Test fun noAvisaDeSilenciadosNiRestringidos() {
        val marks = mapOf("a" to 5L)
        assertTrue(NotificationDiff.newMessages(marks, listOf(room("a", "otro", 9)), yo, null, silenced = setOf("otro")).isEmpty())
        assertEquals(1, NotificationDiff.newMessages(marks, listOf(room("a", "otro", 9)), yo, null, silenced = setOf("nadie")).size)
    }

    @Test fun conversacionNuevaAvisa() {
        assertEquals(1, NotificationDiff.newMessages(emptyMap(), listOf(room("b", "otro", 1)), yo, null).size)
    }

    @Test fun seguidoresNuevos() {
        val antes = setOf("x_$yo")
        val ahora = listOf(follow("x", accepted = true), follow("z"))
        assertEquals(listOf("z"), NotificationDiff.newFollowers(antes, ahora, yo).map { it.followerId })
    }

    @Test fun comentariosNuevos() {
        val antes = mapOf("p" to 2, "q" to 1)
        val ahora = listOf(post("p", 4), post("q", 1), post("nueva", 3))
        val r = NotificationDiff.newComments(antes, ahora)
        assertEquals(listOf("p" to 2), r.map { (p, n) -> p.id to n })
    }

    @Test fun soloSeAbrenPantallasPermitidas() {
        assertTrue(NotificationRoute.isAllowed("chat/abc_def"))
        assertTrue(NotificationRoute.isAllowed("user/abc"))
        assertTrue(NotificationRoute.isAllowed("post/abc"))
        assertFalse(NotificationRoute.isAllowed("admin"))
        assertFalse(NotificationRoute.isAllowed("chat/abc/recipe/x"))
        assertFalse(NotificationRoute.isAllowed("editor/0"))
    }
}
