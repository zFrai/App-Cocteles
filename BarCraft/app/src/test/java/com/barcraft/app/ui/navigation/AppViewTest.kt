package com.barcraft.app.ui.navigation

import com.barcraft.app.model.Role
import com.barcraft.app.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vista Cliente y Vista Barman (#123). */
class AppViewTest {

    @Test
    fun barmanYAdminEmpiezanEnVistaBarman() {
        assertEquals(AppView.BARMAN, viewFor(Role.BARMAN, clientViewChosen = false))
        assertEquals(AppView.BARMAN, viewFor(Role.ADMIN, clientViewChosen = false))
    }

    @Test
    fun barmanYAdminPuedenVerLaVistaCliente() {
        assertEquals(AppView.CLIENTE, viewFor(Role.BARMAN, clientViewChosen = true))
        assertEquals(AppView.CLIENTE, viewFor(Role.ADMIN, clientViewChosen = true))
    }

    @Test
    fun comensalEInvitadoSiempreVistaCliente() {
        assertEquals(AppView.CLIENTE, viewFor(Role.CLIENTE, clientViewChosen = false))
        assertEquals(AppView.CLIENTE, viewFor(null, clientViewChosen = false))
    }

    @Test
    fun sinFirebaseSeVenLasRecetas() {
        assertEquals(AppView.BARMAN, viewFor(null, clientViewChosen = true, firebaseEnabled = false))
    }

    @Test
    fun barras() {
        val barman = TopDestination.forView(AppView.BARMAN)
        val cliente = TopDestination.forView(AppView.CLIENTE)
        assertEquals(TopDestination.RECIPES, TopDestination.startFor(AppView.BARMAN))
        assertEquals(TopDestination.COMMUNITY, TopDestination.startFor(AppView.CLIENTE))
        assertFalse(TopDestination.RECIPES in cliente)
        assertTrue(TopDestination.FAVORITES in cliente)
        assertFalse(TopDestination.FAVORITES in barman)
    }

    @Test
    fun soloLaVistaBarmanCreaRecetas() {
        val barman = UserProfile(uid = "b", name = "B", role = Role.BARMAN)
        val cliente = UserProfile(uid = "c", name = "C", role = Role.CLIENTE)
        assertTrue(AppSession(profile = barman, firebaseEnabled = true).canCreateRecipes)
        assertFalse(AppSession(profile = barman, firebaseEnabled = true, view = AppView.CLIENTE).canCreateRecipes)
        assertFalse(AppSession(profile = cliente, firebaseEnabled = true).canCreateRecipes)
        assertFalse(AppSession(profile = null, firebaseEnabled = true).canCreateRecipes)
        assertTrue(AppSession(profile = barman, firebaseEnabled = true).canSwitchView)
        assertFalse(AppSession(profile = cliente, firebaseEnabled = true).canSwitchView)
    }

    @Test
    fun animacionesSiempreEnVistaClienteYOpcionalesEnVistaBarman() {
        assertTrue(dynamicEffectsFor(viewFor(Role.CLIENTE, clientViewChosen = false), dynamicProfile = false))
        assertTrue(dynamicEffectsFor(viewFor(null, clientViewChosen = false), dynamicProfile = false))
        assertTrue(dynamicEffectsFor(viewFor(Role.BARMAN, clientViewChosen = true), dynamicProfile = false))
        assertFalse(dynamicEffectsFor(viewFor(Role.BARMAN, clientViewChosen = false), dynamicProfile = false))
        assertFalse(dynamicEffectsFor(viewFor(Role.ADMIN, clientViewChosen = false), dynamicProfile = false))
        assertTrue(dynamicEffectsFor(viewFor(Role.ADMIN, clientViewChosen = false), dynamicProfile = true))
    }
}
