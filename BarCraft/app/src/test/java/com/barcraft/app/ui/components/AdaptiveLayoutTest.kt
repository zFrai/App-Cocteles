package com.barcraft.app.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {
    @Test
    fun movilUnPanelTabletDos() {
        assertFalse(isTwoPaneWidth(411))  // móvil en vertical
        assertFalse(isTwoPaneWidth(800))  // tablet pequeña en vertical
        assertTrue(isTwoPaneWidth(840))
        assertTrue(isTwoPaneWidth(1280)) // tablet en horizontal
    }
}
