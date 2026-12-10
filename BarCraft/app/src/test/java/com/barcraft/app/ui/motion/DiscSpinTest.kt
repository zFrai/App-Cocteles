package com.barcraft.app.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Disco giratorio de la foto de perfil (#204). */
class DiscSpinTest {

    @Test
    fun arrastrarALaDerecha_giraEnSentidoHorario() {
        assertTrue(discSpinSpeed(500f, 100f) > 0f)
        assertTrue(discSpinSpeed(-500f, 100f) < 0f)
    }

    @Test
    fun laVelocidadTieneTope() {
        assertEquals(DISC_MAX_SPEED, discSpinSpeed(1_000_000f, 100f), 0.001f)
        assertEquals(-DISC_MAX_SPEED, discSpinSpeed(-1_000_000f, 100f), 0.001f)
        assertEquals(0f, discSpinSpeed(500f, 0f), 0.001f)
    }

    @Test
    fun separaConLaFotoDerecha_sinDarMarchaAtras() {
        assertEquals(720f, discRestAngle(400f, 1f), 0.001f)
        assertEquals(360f, discRestAngle(400f, -1f), 0.001f)
        assertEquals(-360f, discRestAngle(-20f, -1f), 0.001f)
        assertEquals(0f, discRestAngle(-20f, 1f), 0.001f)
        assertEquals(360f, discRestAngle(350f, 0f), 0.001f)
    }
}
