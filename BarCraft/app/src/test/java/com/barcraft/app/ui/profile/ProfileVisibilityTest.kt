package com.barcraft.app.ui.profile

import com.barcraft.app.model.FollowState
import com.barcraft.app.model.Role
import com.barcraft.app.model.UserProfile
import com.barcraft.app.ui.chat.Person
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quién ve el perfil de otra persona (#119). */
class ProfileVisibilityTest {

    private val yo = UserProfile(uid = "yo", name = "Yo", role = Role.CLIENTE)
    private val admin = UserProfile(uid = "admin", name = "Admin", role = Role.ADMIN)

    private fun persona(privada: Boolean, laSigo: FollowState = FollowState.NONE) = Person(
        profile = UserProfile(uid = "ana", name = "Ana", role = Role.BARMAN, privateAccount = privada),
        iFollow = laSigo,
        followsMe = FollowState.NONE,
        favorite = false,
        blocked = false
    )

    @Test
    fun cuentaPublica_laVeCualquiera() {
        assertTrue(canSeeProfile(yo, persona(privada = false)))
    }

    @Test
    fun cuentaPrivada_soloSiLaSigo() {
        assertFalse(canSeeProfile(yo, persona(privada = true)))
        assertFalse(canSeeProfile(yo, persona(privada = true, laSigo = FollowState.REQUESTED)))
        assertTrue(canSeeProfile(yo, persona(privada = true, laSigo = FollowState.FOLLOWING)))
    }

    @Test
    fun elAdmin_veTodo() {
        assertTrue(canSeeProfile(admin, persona(privada = true)))
    }
}
