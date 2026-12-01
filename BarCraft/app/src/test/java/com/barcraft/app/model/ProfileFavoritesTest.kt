package com.barcraft.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Filtros de Favoritos en el perfil de otra persona (#119). */
class ProfileFavoritesTest {

    private fun fav(name: String, author: String, savedAt: Long) = FavoriteEntry(name, author, savedAt, name)

    private val mojito = fav("mojito", author = "barman", savedAt = 1)
    private val negroni = fav("negroni", author = "otro", savedAt = 3)
    private val daiquiri = fav("daiquiri", author = "barman", savedAt = 2)
    private val list = listOf(mojito, negroni, daiquiri)

    @Test fun ultimoAnadidoPrimero() {
        assertEquals(listOf("negroni", "daiquiri", "mojito"), sortFavorites(list, FavoriteSort.LATEST, "barman").map { it.item })
    }

    @Test fun propioSoloLasDelBarmanQueMira() {
        assertEquals(listOf("daiquiri", "mojito"), sortFavorites(list, FavoriteSort.OWN, "barman").map { it.item })
        assertEquals(emptyList<String>(), sortFavorites(list, FavoriteSort.OWN, null).map { it.item })
    }

    @Test fun famaPorValoracionesYMedia() {
        val fame = mapOf(
            "mojito" to RatingStats(sum = 20, count = 5),
            "negroni" to RatingStats(sum = 6, count = 1),
            "daiquiri" to RatingStats(sum = 25, count = 5)
        )
        assertEquals(listOf("daiquiri", "mojito", "negroni"), sortFavorites(list, FavoriteSort.FAME, "barman", fame).map { it.item })
        // Sin datos de fama: se queda el orden de último añadido.
        assertEquals(listOf("negroni", "daiquiri", "mojito"), sortFavorites(list, FavoriteSort.FAME, "barman").map { it.item })
    }

    @Test fun soloBarmanYAdminFiltran() {
        assertTrue(FavoriteSort.canFilter(UserProfile(uid = "b", name = "B", role = Role.BARMAN)))
        assertTrue(FavoriteSort.canFilter(UserProfile(uid = "a", name = "A", role = Role.ADMIN)))
        assertFalse(FavoriteSort.canFilter(UserProfile(uid = "c", name = "C", role = Role.CLIENTE)))
        assertFalse(FavoriteSort.canFilter(null))
    }
}
