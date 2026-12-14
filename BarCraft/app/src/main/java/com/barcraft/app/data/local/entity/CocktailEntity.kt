package com.barcraft.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cocktails", indices = [Index("ownerId")])
data class CocktailEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    /** URL http(s) o ruta `file://` de una imagen copiada al almacenamiento de la app. */
    val imageUri: String = "",
    val category: String = "Clásico",
    val difficulty: Int = 2,
    val prepTimeMinutes: Int = 5,
    val hasSmoke: Boolean = false,
    /** Es un cubata (combinado largo: destilado + refresco) (#225). Añadida en la versión 4 de la base de datos. */
    @ColumnInfo(defaultValue = "0") val isCubata: Boolean = false,
    val hasGarnish: Boolean = false,
    val garnishDescription: String = "",
    val isFavorite: Boolean = false,
    val averageRating: Float = 0f,
    val ratingCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    /** "private", "followers" o "public" (ver RecipeVisibility). Añadida en la versión 2 de la base de datos. */
    @ColumnInfo(defaultValue = "private") val visibility: String = "private",
    /**
     * Dueño de la receta: uid de Firebase, o "" para el modo invitado / sin Firebase.
     * Cada persona solo ve las suyas. Añadida en la versión 3 de la base de datos.
     */
    @ColumnInfo(defaultValue = "") val ownerId: String = ""
)
