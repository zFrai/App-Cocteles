package com.barcraft.app.ui.chat

import com.barcraft.app.model.ChatMessage
import com.barcraft.app.model.MessageType
import com.barcraft.app.model.PrivateSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Buscar en el chat", apodos y silenciados del menú ⋮ de una conversación. */
class ChatSearchTest {

    private fun msg(id: String, text: String, type: MessageType = MessageType.TEXT) =
        ChatMessage(id = id, senderId = "a", senderName = "A", type = type, text = text, createdAt = 0)

    @Test fun buscaSinMayusculasNiTildes() {
        val list = listOf(msg("1", "Hola, ¿un Mojito?"), msg("2", "Mañana"), msg("3", "MOJITO de fresa"))
        assertEquals(listOf(0, 2), searchMatches(list, "mojito"))
        assertEquals(listOf(1), searchMatches(list, "manana"))
    }

    @Test fun busquedaVaciaNoDevuelveNada() {
        assertTrue(searchMatches(listOf(msg("1", "hola")), "   ").isEmpty())
    }

    @Test fun noBuscaEnFotosNiAudios() {
        assertTrue(searchMatches(listOf(msg("1", "foto", MessageType.IMAGE)), "foto").isEmpty())
    }

    @Test fun apodoSustituyeAlNombre() {
        val s = PrivateSettings(nicknames = mapOf("u1" to "Lauri", "u2" to "  "))
        assertEquals("Lauri", s.displayName("u1", "Laura"))
        assertEquals("Pedro", s.displayName("u2", "Pedro"))
        assertEquals("Ana", s.displayName("u3", "Ana"))
    }

    @Test fun silenciadoORestringidoNoAvisa() {
        val s = PrivateSettings(muted = listOf("m"), restricted = listOf("r"))
        assertTrue(s.isSilenced("m"))
        assertTrue(s.isSilenced("r"))
        assertFalse(s.isSilenced("x"))
    }
}
