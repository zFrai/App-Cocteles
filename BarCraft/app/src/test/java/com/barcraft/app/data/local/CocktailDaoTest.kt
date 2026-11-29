package com.barcraft.app.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.barcraft.app.data.local.entity.CocktailEntity
import com.barcraft.app.data.local.entity.IngredientEntity
import com.barcraft.app.data.local.entity.RatingEntity
import com.barcraft.app.data.local.entity.StepEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * CocktailDao con una base de datos Room en memoria (#78). Corre en el PC con Robolectric:
 * ./gradlew testDebugUnitTest
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class CocktailDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: CocktailDao
    private val owner = "uid-ana"

    @Before
    fun abrir() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.cocktailDao()
    }

    @After
    fun cerrar() = db.close()

    /** Guarda un Mojito con 2 ingredientes, 2 pasos y las valoraciones indicadas. */
    private suspend fun guardarMojito(estrellas: List<Int> = listOf(5, 3)): Long {
        val id = dao.insertCocktail(
            CocktailEntity(name = "Mojito", description = "Fresco", category = "Clásico", ownerId = owner)
        )
        dao.insertIngredients(
            listOf(
                IngredientEntity(cocktailId = id, name = "Ron blanco", amount = "50 ml", type = "Alcohol", position = 0),
                IngredientEntity(cocktailId = id, name = "Soda", amount = "100 ml", type = "Mezcla", position = 1)
            )
        )
        dao.insertSteps(
            listOf(
                StepEntity(cocktailId = id, position = 1, instruction = "Completar con soda"),
                StepEntity(cocktailId = id, position = 0, instruction = "Machacar la hierbabuena")
            )
        )
        estrellas.forEachIndexed { i, s ->
            dao.insertRating(RatingEntity(cocktailId = id, voterName = "Persona $i", stars = s, createdAt = 1000L + i))
        }
        return id
    }

    @Test
    fun guardarYLeer_devuelveLoMismo() = runTest {
        val id = guardarMojito()

        val leido = dao.getById(id, owner)
        assertNotNull(leido)
        leido!!
        assertEquals("Mojito", leido.cocktail.name)
        assertEquals("Fresco", leido.cocktail.description)
        assertEquals(listOf("Ron blanco", "Soda"), leido.sortedIngredients.map { it.name })
        assertEquals(listOf("50 ml", "100 ml"), leido.sortedIngredients.map { it.amount })
        // Los pasos salen ordenados por posición aunque se guarden desordenados.
        assertEquals(listOf("Machacar la hierbabuena", "Completar con soda"), leido.sortedSteps.map { it.instruction })
        assertEquals(2, leido.ratings.size)
        // La más reciente primero.
        assertEquals(listOf(3, 5), leido.sortedRatings.map { it.stars })
    }

    @Test
    fun observeAll_soloDevuelveLasDelDueno() = runTest {
        guardarMojito()
        dao.insertCocktail(CocktailEntity(name = "Daiquiri", ownerId = "uid-otro"))
        dao.insertCocktail(CocktailEntity(name = "Caipiriña", ownerId = owner))

        val mias = dao.observeAll(owner).first().map { it.cocktail.name }
        // Orden alfabético sin distinguir mayúsculas.
        assertEquals(listOf("Caipiriña", "Mojito"), mias)
        assertEquals(listOf("Daiquiri"), dao.observeAll("uid-otro").first().map { it.cocktail.name })
    }

    @Test
    fun otroUsuarioNoPuedeLeerla() = runTest {
        val id = guardarMojito()
        assertNull(dao.getById(id, "uid-otro"))
    }

    @Test
    fun borrarReceta_borraIngredientesPasosYValoraciones() = runTest {
        val id = guardarMojito()
        val receta = dao.getEntity(id, owner)!!

        dao.deleteCocktail(receta)

        assertNull(dao.getById(id, owner))
        db.query("SELECT COUNT(*) FROM ingredients WHERE cocktailId = ?", arrayOf(id)).use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM steps WHERE cocktailId = ?", arrayOf(id)).use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM ratings WHERE cocktailId = ?", arrayOf(id)).use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun refreshRatingStats_calculaLaMedia() = runTest {
        val id = guardarMojito(estrellas = listOf(5, 4, 3))

        dao.refreshRatingStats(id)

        val receta = dao.getEntity(id, owner)!!
        assertEquals(4.0f, receta.averageRating, 0.001f)
        assertEquals(3, receta.ratingCount)
    }

    @Test
    fun refreshRatingStats_sinValoraciones_quedaACero() = runTest {
        val id = guardarMojito(estrellas = listOf(6))
        dao.refreshRatingStats(id)
        val unaValoracion = dao.getById(id, owner)!!.ratings.single()

        dao.deleteRating(unaValoracion.id)
        dao.refreshRatingStats(id)

        val receta = dao.getEntity(id, owner)!!
        assertEquals(0f, receta.averageRating, 0.001f)
        assertEquals(0, receta.ratingCount)
    }

    @Test
    fun recetasAntiguas_pasanALaPrimeraCuenta() = runTest {
        dao.insertCocktail(CocktailEntity(name = "Negroni", ownerId = AppDatabase.LEGACY_OWNER))
        dao.insertCocktail(CocktailEntity(name = "Spritz", ownerId = AppDatabase.LEGACY_OWNER))

        assertEquals(2, dao.claimLegacy(owner))
        // La segunda cuenta ya no recibe nada.
        assertEquals(0, dao.claimLegacy("uid-otro"))
        assertTrue(dao.observeAll(owner).first().map { it.cocktail.name }.containsAll(listOf("Negroni", "Spritz")))
    }

    @Test
    fun favorito_soloCambiaParaElDueno() = runTest {
        val id = guardarMojito()

        dao.setFavorite(id, "uid-otro", true)
        assertEquals(false, dao.getEntity(id, owner)!!.isFavorite)

        dao.setFavorite(id, owner, true)
        assertEquals(true, dao.getEntity(id, owner)!!.isFavorite)
    }
}
