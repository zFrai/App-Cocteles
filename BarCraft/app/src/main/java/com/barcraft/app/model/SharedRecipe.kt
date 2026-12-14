package com.barcraft.app.model

import com.barcraft.app.data.local.entity.CocktailWithDetails

/** Ingrediente de una receta compartida. */
data class SharedIngredient(val name: String, val amount: String, val type: String)

/**
 * Receta que alguien ha compartido como Seguidores o Pública (`users/{authorId}/recipes/{id}`).
 * El id del documento es el id local (Room) de la receta en el móvil de su autor.
 */
data class SharedRecipe(
    val id: String,
    val authorId: String,
    val authorName: String,
    /** Tag del autor sin @ (p. ej. "laura4821"). */
    val authorTag: String,
    val visibility: RecipeVisibility,
    val name: String,
    val description: String,
    val category: String,
    val difficulty: Int,
    val prepTimeMinutes: Int,
    val hasSmoke: Boolean,
    val isCubata: Boolean = false,
    val garnishDescription: String,
    /** Solo URLs http(s): las fotos guardadas en el móvil no se suben. */
    val imageUrl: String,
    val ingredients: List<SharedIngredient>,
    val steps: List<String>,
    val updatedAt: Long
) {
    /** "@laura #4821", o vacío. */
    val authorHandle: String
        get() = UserProfile(uid = authorId, name = authorName, tag = authorTag).handle

    companion object {
        const val MAX_NAME = 100
        const val MAX_TEXT = 1000
        const val MAX_ITEMS = 40

        /**
         * Copia para compartir una receta del móvil (Comunidad o chat). Las fotos guardadas en el móvil
         * (file://) no se pueden ver desde otro móvil: solo se comparten URLs.
         */
        fun from(recipe: CocktailWithDetails, me: UserProfile): SharedRecipe {
            val c = recipe.cocktail
            return SharedRecipe(
                id = c.id.toString(),
                authorId = me.uid,
                authorName = me.name,
                authorTag = me.tag,
                visibility = RecipeVisibility.from(c.visibility),
                name = c.name,
                description = c.description,
                category = c.category,
                difficulty = c.difficulty,
                prepTimeMinutes = c.prepTimeMinutes,
                hasSmoke = c.hasSmoke,
                isCubata = c.isCubata,
                garnishDescription = if (c.hasGarnish) c.garnishDescription else "",
                imageUrl = c.imageUri.takeIf { it.startsWith("http://") || it.startsWith("https://") }.orEmpty(),
                ingredients = recipe.sortedIngredients.map { SharedIngredient(it.name, it.amount, it.type) },
                steps = recipe.sortedSteps.map { it.instruction },
                updatedAt = 0L
            )
        }
    }
}
