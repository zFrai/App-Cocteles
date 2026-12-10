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
    fun liquido_sigueLaGravedad() {
        val liquid = LiquidState()
        liquid.targetAngle = 0.6f
        repeat(400) { liquid.step(1f / 60f) }
        assertTrue("angle=${liquid.angle}", abs(liquid.angle - 0.6f) < 0.03f)
    }

    @Test
    fun liquido_giraPorElCaminoCorto() {
        // De casi +π a casi -π hay solo un poco de giro, no una vuelta entera.
        assertEquals(-0.2832f, wrapPi(3.0f - (-3.0f)), 0.001f)
        assertEquals(0f, wrapPi(2f * Math.PI.toFloat()), 0.001f)
    }

    @Test
    fun nivel_conservaElVolumen() {
        val w = 1000f
        val h = 80f
        for (a in listOf(0f, 0.3f, 1.2f, Math.PI.toFloat() / 2f, -2f, Math.PI.toFloat())) {
            val dx = kotlin.math.sin(a)
            val dy = kotlin.math.cos(a)
            val c = levelFor(w, h, dx, dy, 0.78f)
            assertEquals("a=$a", 0.78f, submergedArea(w, h, dx, dy, c) / (w * h), 0.005f)
        }
        // Móvil derecho: la superficie queda al 22 % desde arriba.
        assertEquals(17.6f, levelFor(w, h, 0f, 1f, 0.78f), 0.1f)
    }

    @Test
    fun movilDerecho_laGravedadVaHaciaAbajoDeLaPantalla() {
        val (gx, gy) = toScreen(0f, 9.8f, android.view.Surface.ROTATION_0)
        assertEquals(0f, gx, 0.001f)
        assertTrue(gy > 0f)
        // Inclinado con el borde izquierdo abajo: el líquido va a la izquierda.
        val (lx, _) = toScreen(9.8f, 0f, android.view.Surface.ROTATION_0)
        assertTrue(lx < 0f)
    }

    @Test
    fun agitar_dejaGotas_soloSiSeVeLaBarra() {
        val visible = LiquidState()
        visible.onShake(20f)
        assertTrue(visible.drops.size in 3..6)
        assertTrue(visible.slosh > 0f)

        val oculta = LiquidState().apply { dropsEnabled = false }
        oculta.onShake(20f)
        assertTrue(oculta.drops.isEmpty())
    }

    @Test
    fun liquidoPlano_creceGradualmenteAlTumbarElMovil() {
        val deg = (Math.PI / 180).toFloat()
        // De pie o poco inclinado: nada.
        assertEquals(0f, flatProgress(90f * deg), 0.001f)
        assertEquals(0f, flatProgress(60f * deg), 0.001f)
        // A medio camino: a medias.
        assertEquals(0.5f, flatProgress(37.5f * deg), 0.01f)
        // Plano sobre la mesa: todo.
        assertEquals(1f, flatProgress(15f * deg), 0.001f)
        assertEquals(1f, flatProgress(0f), 0.001f)
    }

    @Test
    fun liquidoPlano_subePocoAPoco() {
        val state = LiquidState()
        state.flatTarget = 1f
        state.step(0.016f)
        assertTrue(state.flat > 0f && state.flat < 0.2f)
        repeat(200) { state.step(0.016f) }
        assertEquals(1f, state.flat, 0.01f)
    }

    @Test
    fun monedaDelPerfil_haceOndasSoloConElLiquidoPlano() {
        val dePie = LiquidState()
        dePie.rippleFrom(100f, 200f, 1f)
        assertTrue(dePie.coinRipples.isEmpty())

        val tumbado = LiquidState()
        tumbado.flatTarget = 1f
        repeat(200) { tumbado.step(0.016f) }
        tumbado.rippleFrom(100f, 200f, 1f)
        assertEquals(1, tumbado.coinRipples.size)
        // Seguidas no se amontonan: como mucho una cada 220 ms.
        tumbado.rippleFrom(100f, 200f, 1f)
        assertEquals(1, tumbado.coinRipples.size)
    }
}
