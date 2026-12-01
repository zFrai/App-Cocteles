package com.barcraft.app.ui.effects

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.math.abs

/** Neón de usuario y física del cóctel de la barra inferior. ./gradlew testDebugUnitTest */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EffectsTest {

    @Test
    fun mismoNombre_mismoColor() {
        assertEquals(neonColorFor("Laura", dark = true), neonColorFor("Laura", dark = true))
        assertEquals(avatarColorFor("Laura"), avatarColorFor("Laura"))
        // En claro el neón es otro (más profundo) para que se vea sobre fondo blanco.
        assertNotEquals(neonColorFor("Laura", dark = true), neonColorFor("Laura", dark = false))
    }

    @Test
    fun liquido_seInclinaHaciaElMovil() {
        val liquid = LiquidState()
        liquid.targetTilt = 0.6f
        repeat(300) { liquid.step(1f / 60f) }
        assertTrue("tilt=${liquid.tilt}", abs(liquid.tilt - 0.6f) < 0.05f)
    }

    @Test
    fun agitar_dejaGotas_soloSiSeVeLaBarra() {
        val visible = LiquidState()
        visible.onShake(20f)
        assertTrue(visible.drops.size in 6..12)
        assertTrue(visible.slosh > 0f)

        val oculta = LiquidState().apply { dropsEnabled = false }
        oculta.onShake(20f)
        assertTrue(oculta.drops.isEmpty())
    }
}
