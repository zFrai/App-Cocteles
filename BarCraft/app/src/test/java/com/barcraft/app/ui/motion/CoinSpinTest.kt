package com.barcraft.app.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Moneda giratoria de la foto de perfil (#204). */
class CoinSpinTest {

    @Test
    fun arrastrarALaDerechaOIzquierda_giraEnEseSentido() {
        assertTrue(coinSpinSpeed(500f, 100f) > 0f)
        assertTrue(coinSpinSpeed(-500f, 100f) < 0f)
    }

    @Test
    fun laVelocidadTieneTope() {
        assertEquals(COIN_MAX_SPEED, coinSpinSpeed(1_000_000f, 100f), 0.001f)
        assertEquals(-COIN_MAX_SPEED, coinSpinSpeed(-1_000_000f, 100f), 0.001f)
        assertEquals(0f, coinSpinSpeed(500f, 0f), 0.001f)
    }

    @Test
    fun separaDeCara_sinDarMarchaAtras() {
        assertEquals(720f, coinRestAngle(400f, 1f), 0.001f)
        assertEquals(360f, coinRestAngle(400f, -1f), 0.001f)
        assertEquals(-360f, coinRestAngle(-20f, -1f), 0.001f)
        assertEquals(0f, coinRestAngle(-20f, 1f), 0.001f)
        assertEquals(360f, coinRestAngle(350f, 0f), 0.001f)
    }
}
