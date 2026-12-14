package com.barcraft.app.repository

import com.barcraft.app.model.CocktailCatalog
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Valoración de una receta importada. */
data class ImportedRating(val voterName: String, val stars: Int, val comment: String)

/** Receta leída de una copia de seguridad (#75). */
data class ImportedRecipe(val draft: CocktailDraft, val ratings: List<ImportedRating> = emptyList()) {
    /** Para no duplicar: mismo nombre y mismos ingredientes (sin tildes ni mayúsculas). */
    val key: String get() = RecipeJson.key(draft.name, draft.ingredients.map { it.name })
}

/** El archivo no es una copia de recetas de BarCraft. */
class InvalidRecipeFileException(message: String) : Exception(message)

/**
 * Formato de "Exportar recetas (JSON)" (ver CocktailRepository.exportJson) y su lectura (#75).
 * Si algo no cuadra se lanza [InvalidRecipeFileException] antes de guardar nada.
 */
object RecipeJson {
    const val MAX_RECIPES = 1000
    private const val MAX_TEXT = 2000

    fun parse(text: String): List<ImportedRecipe> {
        val array = try {
            JSONArray(text.trim())
        } catch (e: JSONException) {
            throw InvalidRecipeFileException("No es un JSON de recetas")
        }
        if (array.length() > MAX_RECIPES) throw InvalidRecipeFileException("Demasiadas recetas")
        return (0 until array.length()).map { i ->
            val o = array.optJSONObject(i) ?: throw InvalidRecipeFileException("Receta $i no válida")
            parseRecipe(o, i)
        }
    }

    private fun parseRecipe(o: JSONObject, i: Int): ImportedRecipe {
        val name = o.optString("nombre").trim()
        if (name.isEmpty()) throw InvalidRecipeFileException("La receta $i no tiene nombre")
        val ingredients = o.optJSONArray("ingredientes")?.let { arr ->
            (0 until arr.length()).mapNotNull { j ->
                arr.optJSONObject(j)?.let {
                    IngredientDraft(
                        name = it.optString("nombre").trim().take(MAX_TEXT),
                        amount = it.optString("cantidad").trim().take(MAX_TEXT),
                        type = it.optString("tipo").ifBlank { "Alcohol" }
                    )
                }?.takeIf { it.name.isNotEmpty() }
            }
        }.orEmpty()
        val steps = o.optJSONArray("pasos")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it).trim().take(MAX_TEXT) }.filter { it.isNotEmpty() }
        }.orEmpty()
        val ratings = o.optJSONArray("valoraciones")?.let { arr ->
            (0 until arr.length()).mapNotNull { j ->
                arr.optJSONObject(j)?.let {
                    ImportedRating(
                        voterName = it.optString("votante").take(100),
                        stars = it.optInt("estrellas", 0).coerceIn(1, 6),
                        comment = it.optString("comentario").take(500)
                    )
                }
            }
        }.orEmpty()
        val garnish = o.optString("descripcionGarnish").trim()
        // La foto exportada es un archivo de otro móvil: solo se conserva si es un enlace.
        val image = o.optString("imagen").trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }.orEmpty()
        return ImportedRecipe(
            CocktailDraft(
                name = name.take(100),
                description = o.optString("descripcion").trim().take(MAX_TEXT),
                imageUri = image,
                category = o.optString("categoria").ifBlank { "Clásico" },
                difficulty = o.optInt("dificultad", 2).coerceIn(1, CocktailCatalog.MAX_DIFFICULTY),
                prepTimeMinutes = o.optInt("tiempoMin", 5).coerceIn(1, 600),
                hasSmoke = o.optBoolean("humo", false),
                isCubata = o.optBoolean("cubata", false),
                hasGarnish = o.optBoolean("garnish", garnish.isNotEmpty()),
                garnishDescription = garnish.take(MAX_TEXT),
                ingredients = ingredients,
                steps = steps
            ),
            ratings
        )
    }

    fun key(name: String, ingredientNames: List<String>): String =
        (listOf(name) + ingredientNames.sorted()).joinToString("|") { fold(it) }

    private fun fold(s: String): String =
        java.text.Normalizer.normalize(s.trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
}
