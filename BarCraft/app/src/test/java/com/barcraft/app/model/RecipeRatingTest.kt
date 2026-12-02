package com.barcraft.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Media y permisos de las valoraciones de Comunidad (#120). */
class RecipeRatingTest {

    private val barman = UserProfile(uid = "barman", name = "Barman", role = Role.BARMAN)
    private val cliente = UserProfile(uid = "cliente", name = "Cliente", role = Role.CLIENTE)
    private val bloqueado = cliente.copy(uid = "bloqueado", banned = true)

    @Test fun mediaVacia() {
        assertEquals(0f, RatingStats().average)
    }

    @Test fun sumarYQuitarValoraciones() {
        val s = RatingStats().plus(6).plus(3)
        assertEquals(RatingStats(9, 2), s)
        assertEquals(4.5f, s.average)
        assertEquals(RatingStats(3, 1), s.minus(6))
        assertEquals(RatingStats(), s.minus(6).minus(3))
    }

    @Test fun quitarNuncaBajaDeCero() {
        assertEquals(RatingStats(), RatingStats().minus(4))
        assertEquals(RatingStats(0, 1), RatingStats(2, 2).minus(5))
    }

    @Test fun estrellasEntreUnoYSeis() {
        assertEquals(1, RecipeRating.clampStars(0))
        assertEquals(6, RecipeRating.clampStars(9))
        assertEquals(4, RecipeRating.clampStars(4))
    }

    @Test fun soloSeValoraUnaVezYNuncaLaPropia() {
        assertTrue(RatingRules.canRate(cliente, authorId = "barman", alreadyRated = false))
        assertFalse(RatingRules.canRate(cliente, authorId = "barman", alreadyRated = true))
        assertFalse(RatingRules.canRate(barman, authorId = "barman", alreadyRated = false))
        assertFalse(RatingRules.canRate(null, authorId = "barman", alreadyRated = false))
        assertFalse(RatingRules.canRate(bloqueado, authorId = "barman", alreadyRated = false))
    }

    @Test fun editarCambiaLaSumaPeroNoCuantasHay() {
        val s = RatingStats().plus(6).plus(3)
        assertEquals(RatingStats(7, 2), s.replace(oldStars = 6, newStars = 4))
        assertEquals(3.5f, s.replace(6, 4).average)
        assertEquals(RatingStats(), RatingStats().replace(3, 5))
    }

    @Test fun soloEditaQuienValoro() {
        val mia = RecipeRating(voterId = "cliente", voterName = "Cliente", stars = 4, comment = "", createdAt = 1L)
        assertTrue(RatingRules.canEdit(cliente, mia))
        assertFalse(RatingRules.canEdit(cliente, null))
        assertFalse(RatingRules.canEdit(barman, mia))
        assertFalse(RatingRules.canEdit(null, mia))
        assertFalse(RatingRules.canEdit(bloqueado, mia.copy(voterId = "bloqueado")))
    }
}
