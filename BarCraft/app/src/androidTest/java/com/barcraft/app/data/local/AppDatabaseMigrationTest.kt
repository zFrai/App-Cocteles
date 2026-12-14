package com.barcraft.app.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Comprueba que actualizar la app conserva recetas, ingredientes, pasos y valoraciones (#73).
 * Se ejecuta en Android Studio con un móvil o emulador: clic derecho > Run 'AppDatabaseMigrationTest'.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate1To3_conservaLosDatos() {
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                "INSERT INTO cocktails (id, name, description, imageUri, category, difficulty, prepTimeMinutes, " +
                    "hasSmoke, hasGarnish, garnishDescription, isFavorite, averageRating, ratingCount, createdAt) " +
                    "VALUES (1, 'Mojito', 'Fresco', '', 'Clásico', 2, 5, 0, 1, 'Hierbabuena', 1, 5.0, 1, 1000)"
            )
            execSQL("INSERT INTO ingredients (id, cocktailId, name, amount, type, position) VALUES (1, 1, 'Ron', '50 ml', 'Alcohol', 0)")
            execSQL("INSERT INTO steps (id, cocktailId, position, instruction) VALUES (1, 1, 0, 'Machacar la hierbabuena')")
            execSQL("INSERT INTO ratings (id, cocktailId, voterName, stars, comment, createdAt) VALUES (1, 1, 'Ana', 5, 'Rico', 2000)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 3, true, AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)

        db.query("SELECT name, visibility, ownerId FROM cocktails WHERE id = 1").use {
            assertEquals(1, it.count)
            it.moveToFirst()
            assertEquals("Mojito", it.getString(0))
            assertEquals("private", it.getString(1))
            assertEquals(AppDatabase.LEGACY_OWNER, it.getString(2))
        }
        db.query("SELECT COUNT(*) FROM ingredients WHERE cocktailId = 1").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM steps WHERE cocktailId = 1").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM ratings WHERE cocktailId = 1").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.close()
    }

    @Test
    fun migrate2To3_conservaLaVisibilidad() {
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                "INSERT INTO cocktails (id, name, description, imageUri, category, difficulty, prepTimeMinutes, " +
                    "hasSmoke, hasGarnish, garnishDescription, isFavorite, averageRating, ratingCount, createdAt, visibility) " +
                    "VALUES (1, 'Negroni', '', '', 'Clásico', 1, 3, 0, 0, '', 0, 0, 0, 1000, 'public')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 3, true, AppDatabase.MIGRATION_2_3)

        db.query("SELECT visibility, ownerId FROM cocktails WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("public", it.getString(0))
            assertEquals(AppDatabase.LEGACY_OWNER, it.getString(1))
        }
        db.close()
    }

    @Test
    fun migrate3To4_lasRecetasNoSonCubata() {
        helper.createDatabase(dbName, 3).apply {
            execSQL(
                "INSERT INTO cocktails (id, name, description, imageUri, category, difficulty, prepTimeMinutes, " +
                    "hasSmoke, hasGarnish, garnishDescription, isFavorite, averageRating, ratingCount, createdAt, visibility, ownerId) " +
                    "VALUES (1, 'Cuba libre', '', '', 'Clásico', 1, 2, 0, 1, 'Lima', 0, 0, 0, 1000, 'private', 'uid1')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 4, true, AppDatabase.MIGRATION_3_4)

        db.query("SELECT name, isCubata, ownerId FROM cocktails WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("Cuba libre", it.getString(0))
            assertEquals(0, it.getInt(1))
            assertEquals("uid1", it.getString(2))
        }
        db.close()
    }

    /** Abre con Room la base de datos ya migrada: falla si el esquema no coincide con las entidades. */
    @Test
    fun abrirConRoomTrasMigrar() {
        helper.createDatabase(dbName, 1).close()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .build()
            .apply {
                openHelper.writableDatabase
                close()
            }
    }
}
