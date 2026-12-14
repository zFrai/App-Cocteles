package com.barcraft.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.barcraft.app.data.local.entity.CocktailEntity
import com.barcraft.app.data.local.entity.IngredientEntity
import com.barcraft.app.data.local.entity.RatingEntity
import com.barcraft.app.data.local.entity.StepEntity

/**
 * Base de datos local (Room): las recetas funcionan sin conexión.
 *
 * Al cambiar una entidad hay que subir `version` y añadir su `Migration` en [ALL_MIGRATIONS]
 * (y el test en `AppDatabaseMigrationTest`). No hay `fallbackToDestructiveMigration`: si falta
 * una migración la app falla al abrir la base de datos en lugar de borrar las recetas sin avisar.
 */
@Database(
    entities = [CocktailEntity::class, IngredientEntity::class, StepEntity::class, RatingEntity::class],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun cocktailDao(): CocktailDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        /** v2: visibilidad de cada receta. Sin esta migración se borrarían las recetas al actualizar. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cocktails ADD COLUMN visibility TEXT NOT NULL DEFAULT 'private'")
            }
        }

        /** Dueño provisional de las recetas que ya existían antes de la v3 (ver CocktailDao.claimLegacy). */
        const val LEGACY_OWNER = "__legacy__"

        /**
         * v3: cada receta tiene dueño (ownerId) para que al cambiar de cuenta no se vean las del anterior.
         * Las recetas que ya había se marcan como LEGACY_OWNER: no se borra nada y las recibe
         * la primera cuenta que entra tras actualizar (o el invitado si la app no tiene Firebase).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cocktails ADD COLUMN ownerId TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE cocktails SET ownerId = '$LEGACY_OWNER'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cocktails_ownerId ON cocktails (ownerId)")
            }
        }

        /** v4: marca de cubata (#225). Las recetas que ya había quedan como "no cubata". */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cocktails ADD COLUMN isCubata INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Todas las migraciones, en orden. Se usan al abrir la base de datos y en los tests. */
        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "barcraft.db"
                ).addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
    }
}
