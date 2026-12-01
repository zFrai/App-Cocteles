package com.barcraft.app.ui.profile

import com.barcraft.app.model.Follow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Contadores de la cabecera del perfil. */
class ProfileStatsTest {

    private fun follow(accepted: Boolean) = Follow("id", "a", "b", accepted, 0L)

    @Test
    fun soloCuentanLosSeguimientosAceptados() {
        val stats = profileStatsOf(
            posts = 4,
            followers = listOf(follow(true), follow(true), follow(false)),
            following = listOf(follow(false), follow(true))
        )
        assertEquals(ProfileStats(posts = 4, followers = 2, following = 1), stats)
    }

    @Test
    fun sinDatosTodoACero() {
        assertEquals(ProfileStats(), profileStatsOf(0, emptyList(), emptyList()))
    }
}
