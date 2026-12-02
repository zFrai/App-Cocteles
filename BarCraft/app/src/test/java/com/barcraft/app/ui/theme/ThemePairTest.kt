package com.barcraft.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** Todos los temas, Noche y Día incluidos, se pueden elegir en el selector. */
class ThemePairTest {

    @Test
    fun cadaTemaEstaEnUnaSolaFicha() {
        AppTheme.entries.forEach { theme ->
            assertEquals("$theme", 1, ThemePair.entries.count { theme in it })
        }
    }

    @Test
    fun nocheSeElige() {
        assertEquals(ThemePair.NOCHE, ThemePair.of(AppTheme.NOCHE))
    }

    @Test
    fun diaEsLaVersionClaraDeNocheYVaPrimero() {
        assertEquals(ThemePair.NOCHE, ThemePair.of(AppTheme.DIA))
        assertEquals(AppTheme.DIA, ThemePair.NOCHE.light)
        assertEquals(ThemePair.NOCHE, ThemePair.entries.first())
    }

    @Test
    fun solidezVaDeTransparenteASolido() {
        assertEquals(MIN_SURFACE_ALPHA, surfaceAlphaFor(0f), 0.0001f)
        assertEquals(1f, surfaceAlphaFor(1f), 0.0001f)
        assertEquals(1f, surfaceAlphaFor(2f), 0.0001f)
    }
}
