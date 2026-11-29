package com.barcraft.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tabla de permisos de `Permissions` (model/Role.kt), la misma que "Roles y permisos" del README (#77).
 * `null` es el invitado (sin cuenta).
 *
 * Si cambias un permiso, cambia también esta tabla y `firestore.rules`.
 */
class PermissionsTest {

    private val invitado: Role? = null
    private val todos: List<Role?> = listOf(invitado, Role.CLIENTE, Role.BARMAN, Role.ADMIN)

    private fun quienPuede(permiso: (Role?) -> Boolean): List<Role?> = todos.filter(permiso)

    @Test
    fun publicarEnElMuro_soloBarmanYAdmin() {
        assertEquals(listOf(Role.BARMAN, Role.ADMIN), quienPuede(Permissions::canPublishPosts))
    }

    @Test
    fun crearRecetas_soloBarmanYAdmin() {
        // Decisión de 29-11-2026: los comensales (con o sin cuenta) no tienen recetas propias.
        assertEquals(listOf(Role.BARMAN, Role.ADMIN), quienPuede(Permissions::canCreateRecipes))
    }

    @Test
    fun comentar_cualquieraConCuenta() {
        assertEquals(listOf(Role.CLIENTE, Role.BARMAN, Role.ADMIN), quienPuede(Permissions::canComment))
    }

    @Test
    fun borrarValoraciones_soloBarmanYAdmin() {
        assertEquals(listOf(Role.BARMAN, Role.ADMIN), quienPuede(Permissions::canDeleteRatings))
    }

    @Test
    fun moderar_soloAdmin() {
        assertEquals(listOf(Role.ADMIN), quienPuede(Permissions::canModerate))
    }

    @Test
    fun gestionarUsuarios_soloAdmin() {
        assertEquals(listOf(Role.ADMIN), quienPuede(Permissions::canManageUsers))
    }

    @Test
    fun elInvitadoNoPuedeNadaDeLaComunidad() {
        assertFalse(Permissions.canPublishPosts(invitado))
        assertFalse(Permissions.canCreateRecipes(invitado))
        assertFalse(Permissions.canComment(invitado))
        assertFalse(Permissions.canDeleteRatings(invitado))
        assertFalse(Permissions.canModerate(invitado))
        assertFalse(Permissions.canManageUsers(invitado))
    }

    @Test
    fun rolDesdeFirestore() {
        assertEquals(Role.ADMIN, Role.from("admin"))
        assertEquals(Role.BARMAN, Role.from("barman"))
        // "user" era el rol de la versión 2: se trata como Barman.
        assertEquals(Role.BARMAN, Role.from("user"))
        assertEquals(Role.CLIENTE, Role.from("cliente"))
        // Cualquier valor raro o vacío cae en el rol con menos permisos.
        assertEquals(Role.CLIENTE, Role.from(null))
        assertEquals(Role.CLIENTE, Role.from(""))
        assertEquals(Role.CLIENTE, Role.from("superadmin"))
    }

    @Test
    fun alRegistrarseNoSePuedeElegirAdmin() {
        assertTrue(Role.ADMIN !in Role.selfAssignable)
        assertEquals(listOf(Role.BARMAN, Role.CLIENTE), Role.selfAssignable)
    }
}
