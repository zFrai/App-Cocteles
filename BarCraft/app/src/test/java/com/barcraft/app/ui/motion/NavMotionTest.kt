package com.barcraft.app.ui.motion

import com.barcraft.app.ui.navigation.Routes
import com.barcraft.app.ui.navigation.TopDestination
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Qué transición se usa al navegar: fundido entre pestañas o deslizamiento al abrir un detalle. */
class NavMotionTest {

    private val motion = NavMotion { route -> TopDestination.entries.any { it.route == route } }

    @Test
    fun entrePestanasEsCambioDePestana() {
        assertTrue(motion.isTabSwitch(Routes.RECIPES, Routes.COMMUNITY))
        assertTrue(motion.isTabSwitch(Routes.PROFILE, Routes.CHATS))
    }

    @Test
    fun abrirOCerrarUnDetalleNoEsCambioDePestana() {
        assertFalse(motion.isTabSwitch(Routes.RECIPES, Routes.cocktail(3)))
        assertFalse(motion.isTabSwitch(Routes.COCKTAIL, Routes.RECIPES))
        assertFalse(motion.isTabSwitch(Routes.COMMUNITY, Routes.POST))
    }

    @Test
    fun sinRutaNoEsCambioDePestana() {
        assertFalse(motion.isTabSwitch(null, Routes.RECIPES))
    }
}
