package com.barcraft.app.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Burbujas flotantes de los comentarios y reacciones rápidas. */
class FloatingBubblesTest {

    @Test
    fun ignoraTextoVacio() {
        val state = FloatingBubblesState()
        state.launch("   ", mine = true)
        assertTrue(state.bubbles.isEmpty())
    }

    @Test
    fun recortaEspaciosYGuardaQuienLoEscribe() {
        val state = FloatingBubblesState()
        state.launch("  ¡Qué buen Negroni!  ", mine = true)
        val b = state.bubbles.single()
        assertEquals("¡Qué buen Negroni!", b.text)
        assertTrue(b.mine)
        assertFalse(b.emoji)
    }

    @Test
    fun comoMuchoOchoALaVezYSaleLaMasAntigua() {
        val state = FloatingBubblesState()
        repeat(10) { state.launch("c$it", mine = false) }
        assertEquals(FloatingBubblesState.MAX_BUBBLES, state.bubbles.size)
        assertEquals("c2", state.bubbles.first().text)
        assertEquals("c9", state.bubbles.last().text)
    }

    @Test
    fun cadaBurbujaTieneIdUnicoYSeQuitaSola() {
        val state = FloatingBubblesState()
        state.launch("a", mine = false)
        state.launch("b", mine = false)
        val ids = state.bubbles.map { it.id }
        assertEquals(ids.distinct(), ids)
        state.remove(ids.first())
        assertEquals(listOf("b"), state.bubbles.map { it.text })
    }

    @Test
    fun reconoceLasReaccionesRapidas() {
        QuickReactions.forEach { assertTrue(it.isQuickReaction()) }
        assertTrue(" 🍸 ".isQuickReaction())
        assertFalse("🍸🍸".isQuickReaction())
        assertFalse("Salud 🥂".isQuickReaction())
    }

    @Test
    fun laTransparenciaApareceFlotaYSeApaga() {
        assertEquals(0f, bubbleAlpha(0f), 0.001f)
        assertEquals(1f, bubbleAlpha(0.12f), 0.001f)
        assertEquals(1f, bubbleAlpha(0.5f), 0.001f)
        assertEquals(0f, bubbleAlpha(1f), 0.001f)
        assertTrue(bubbleAlpha(0.06f) in 0.4f..0.6f)
        assertTrue(bubbleAlpha(0.83f) in 0.4f..0.6f)
    }
}
