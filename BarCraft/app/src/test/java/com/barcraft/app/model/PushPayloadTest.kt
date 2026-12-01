package com.barcraft.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lectura de los avisos que mandan las Cloud Functions (#115). */
class PushPayloadTest {

    @Test fun mensaje() {
        assertEquals(
            PushPayload.Message("room1", "Laura", "¿Hacemos un mojito?"),
            PushPayload.parse(mapOf("kind" to "message", "roomId" to "room1", "title" to "Laura", "preview" to "¿Hacemos un mojito?"))
        )
    }

    @Test fun seguidorYSolicitud() {
        assertEquals(
            PushPayload.Follow("u2", "Pepe", pending = true),
            PushPayload.parse(mapOf("kind" to "follow", "followerId" to "u2", "name" to "Pepe", "pending" to "1"))
        )
        assertEquals(
            PushPayload.Follow("u2", "Pepe", pending = false),
            PushPayload.parse(mapOf("kind" to "follow", "followerId" to "u2", "name" to "Pepe", "pending" to "0"))
        )
    }

    @Test fun comentario() {
        assertEquals(PushPayload.Comment("p1", "Mi negroni"), PushPayload.parse(mapOf("kind" to "comment", "postId" to "p1", "preview" to "Mi negroni")))
    }

    @Test fun descartaLoRaro() {
        assertNull(PushPayload.parse(emptyMap()))
        assertNull(PushPayload.parse(mapOf("kind" to "otro", "roomId" to "r")))
        assertNull(PushPayload.parse(mapOf("kind" to "message", "roomId" to "")))
        // Un id con "/" podría colarse en la ruta de navegación.
        assertNull(PushPayload.parse(mapOf("kind" to "message", "roomId" to "a/../b")))
    }

    @Test fun recortaTextosLargos() {
        val p = PushPayload.parse(mapOf("kind" to "comment", "postId" to "p1", "preview" to "x".repeat(500))) as PushPayload.Comment
        assertEquals(200, p.preview.length)
    }
}
