package com.barcraft.app.ui.social

import com.barcraft.app.model.Comment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comentarios que suben flotando mientras se mira una publicación. */
class IncomingCommentsTest {

    private fun comment(id: String, author: String, at: Long) = Comment(id, author, author, "hola", at)

    @Test
    fun soloLosDeOtrosEscritosDespuesDeAbrir() {
        val comments = listOf(
            comment("viejo", "ana", at = 50),
            comment("mio", "yo", at = 200),
            comment("nuevo", "luis", at = 200)
        )
        val result = incomingComments(comments, myUid = "yo", openedAt = 100, floated = mutableSetOf())
        assertEquals(listOf("nuevo"), result.map { it.id })
    }

    @Test
    fun cadaComentarioFlotaUnaSolaVez() {
        val floated = mutableSetOf<String>()
        val first = listOf(comment("a", "luis", 200))
        assertEquals(1, incomingComments(first, "yo", 100, floated).size)
        val second = first + comment("b", "ana", 300)
        assertEquals(listOf("b"), incomingComments(second, "yo", 100, floated).map { it.id })
        assertTrue(incomingComments(second, "yo", 100, floated).isEmpty())
    }

    @Test
    fun comoInvitadoFlotanTodosLosNuevos() {
        val comments = listOf(comment("a", "luis", 200), comment("b", "ana", 300))
        assertEquals(2, incomingComments(comments, myUid = null, openedAt = 100, floated = mutableSetOf()).size)
    }
}
