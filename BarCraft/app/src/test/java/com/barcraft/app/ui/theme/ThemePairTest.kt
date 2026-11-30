package com.barcraft.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** Todos los temas, Noche incluido, se pueden elegir en el selector. */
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
}
