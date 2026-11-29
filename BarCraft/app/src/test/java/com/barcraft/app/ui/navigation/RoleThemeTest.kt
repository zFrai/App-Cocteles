package com.barcraft.app.ui.navigation

import com.barcraft.app.model.Role
import com.barcraft.app.model.UserProfile
import com.barcraft.app.ui.theme.AppTheme
import com.barcraft.app.ui.theme.ThemePair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Tema Noche fijo para comensales (#124). */
class RoleThemeTest {

    private fun conCuenta(role: Role) = SessionState.SignedIn(UserProfile(uid = "u1", name = "Ana", role = role))

    @Test
    fun comensalConCuenta_siempreNoche() {
        assertEquals(AppTheme.NOCHE, roleThemeFor(conCuenta(Role.CLIENTE)))
    }

    @Test
    fun invitado_tambienNoche() {
        assertEquals(AppTheme.NOCHE, roleThemeFor(SessionState.Local(firebaseEnabled = true)))
    }

    @Test
    fun barmanYAdmin_eligenSuTema() {
        assertNull(roleThemeFor(conCuenta(Role.BARMAN)))
        assertNull(roleThemeFor(conCuenta(Role.ADMIN)))
    }

    @Test
    fun sinRoles_temaElegido() {
        // Modo local sin Firebase, pantalla de inicio de sesión, cargando o cuenta bloqueada.
        assertNull(roleThemeFor(SessionState.Local(firebaseEnabled = false)))
        assertNull(roleThemeFor(SessionState.SignedOut))
        assertNull(roleThemeFor(SessionState.Loading))
        assertNull(roleThemeFor(SessionState.Banned(UserProfile(uid = "u1", name = "Ana", role = Role.CLIENTE, banned = true))))
    }

    @Test
    fun nocheNoSaleEnElSelector() {
        assertFalse(ThemePair.entries.any { AppTheme.NOCHE in it })
    }
}
