package com.barcraft.app.repository

import androidx.room.withTransaction
import com.barcraft.app.R
import com.barcraft.app.data.local.AppDatabase
import com.barcraft.app.data.local.entity.CocktailEntity
import com.barcraft.app.data.local.entity.CocktailWithDetails
import com.barcraft.app.data.local.entity.IngredientEntity
import com.barcraft.app.data.local.entity.RatingEntity
import com.barcraft.app.data.local.entity.StepEntity
import com.barcraft.app.utils.ImageUtils
import com.barcraft.app.utils.Txt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.json.JSONArray
import org.json.JSONObject

/** Datos de una receta tal como los rellena el editor. */
data class CocktailDraft(
    val id: Long = 0,
    val name: String = "",
    val description: String = "",
    val imageUri: String = "",
    val category: String = "Clásico",
    val difficulty: Int = 2,
    val prepTimeMinutes: Int = 5,
    val hasSmoke: Boolean = false,
    val isCubata: Boolean = false,
    val hasGarnish: Boolean = false,
    val garnishDescription: String = "",
    val isFavorite: Boolean = false,
    /** "private", "followers" o "public" (ver RecipeVisibility). */
    val visibility: String = "private",
    val ingredients: List<IngredientDraft> = emptyList(),
    val steps: List<String> = emptyList()
)

data class IngredientDraft(val name: String, val amount: String, val type: String)

/**
 * Única fuente de verdad de las recetas locales (Room).
 *
 * [owner] dice de quién son las recetas que se ven ahora: el uid de la cuenta, "" para el
 * invitado (o sin Firebase) y null si no hay nadie dentro. Todas las lecturas y escrituras
 * se limitan a ese dueño, así al cambiar de cuenta no aparecen las recetas de la anterior.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CocktailRepository(
    private val db: AppDatabase,
    owner: Flow<String?>,
    /** true si hay cuentas (Firebase): entonces las recetas antiguas van a la primera cuenta, no al invitado. */
    private val accountsEnabled: Boolean
) {

    private val dao = db.cocktailDao()

    private val owner: Flow<String?> = owner.distinctUntilChanged()

    /** Dueño actual; las escrituras fallan si no hay nadie dentro. */
    private suspend fun currentOwner(): String =
        checkNotNull(owner.first()) { "No hay ninguna sesión activa" }

    /**
     * Ejecuta [block] con el dueño actual. Antes, si quedan recetas de antes de separar por usuario,
     * se las queda la primera cuenta que entra (o el móvil entero si la app no tiene cuentas).
     */
    private fun <T> forOwner(empty: T, block: (String) -> Flow<T>): Flow<T> =
        owner.flatMapLatest { o ->
            if (o == null) flowOf(empty)
            else flow {
                if (o.isNotEmpty() || !accountsEnabled) dao.claimLegacy(o)
                emitAll(block(o))
            }
        }

    fun observeAll(): Flow<List<CocktailWithDetails>> = forOwner(emptyList()) { dao.observeAll(it) }

    fun observe(id: Long): Flow<CocktailWithDetails?> = forOwner(null) { dao.observeById(id, it) }

    suspend fun get(id: Long): CocktailWithDetails? = owner.first()?.let { dao.getById(id, it) }

    /** Crea o actualiza la receta sin perder sus valoraciones. Devuelve el id. */
    suspend fun save(draft: CocktailDraft): Long {
        val me = currentOwner()
        return saveFor(me, draft)
    }

    private suspend fun saveFor(me: String, draft: CocktailDraft): Long = db.withTransaction {
        val existing = if (draft.id > 0) dao.getEntity(draft.id, me) else null
        val base = existing ?: CocktailEntity(name = draft.name, ownerId = me)
        val entity = base.copy(
            name = draft.name.trim(),
            description = draft.description.trim(),
            imageUri = draft.imageUri.trim(),
            category = draft.category,
            difficulty = draft.difficulty,
            prepTimeMinutes = draft.prepTimeMinutes,
            hasSmoke = draft.hasSmoke,
            isCubata = draft.isCubata,
            hasGarnish = draft.hasGarnish,
            garnishDescription = if (draft.hasGarnish) draft.garnishDescription.trim() else "",
            isFavorite = draft.isFavorite,
            visibility = draft.visibility
        )
        val id = if (existing != null) {
            dao.updateCocktail(entity); entity.id
        } else {
            dao.insertCocktail(entity.copy(id = 0))
        }

        dao.deleteIngredients(id)
        dao.insertIngredients(draft.ingredients.mapIndexed { i, ing ->
            IngredientEntity(cocktailId = id, name = ing.name.trim(), amount = ing.amount.trim(), type = ing.type, position = i)
        })
        dao.deleteSteps(id)
        dao.insertSteps(draft.steps.filter { it.isNotBlank() }.mapIndexed { i, s ->
            StepEntity(cocktailId = id, position = i, instruction = s.trim())
        })
        id
    }

    private val _recentlyDeleted = MutableStateFlow<CocktailWithDetails?>(null)

    /**
     * Última receta borrada que aún se puede recuperar con "Deshacer" (con sus ingredientes,
     * pasos y valoraciones). Su foto no se borra del móvil hasta [finishDelete].
     */
    val recentlyDeleted: StateFlow<CocktailWithDetails?> = _recentlyDeleted.asStateFlow()

    /** Borra la receta guardando una copia para poder deshacerlo. */
    suspend fun delete(cocktail: CocktailEntity) {
        val snapshot = dao.getById(cocktail.id, cocktail.ownerId)
        finishDelete() // la anterior ya no se puede deshacer
        dao.deleteCocktail(cocktail)
        _recentlyDeleted.value = snapshot
    }

    /** "Deshacer": vuelve a guardar la última receta borrada, con el mismo id. Devuelve la receta. */
    suspend fun undoDelete(): CocktailWithDetails? {
        val d = _recentlyDeleted.value ?: return null
        _recentlyDeleted.value = null
        db.withTransaction {
            dao.insertCocktail(d.cocktail)
            dao.insertIngredients(d.ingredients)
            dao.insertSteps(d.steps)
            dao.insertRatings(d.ratings)
        }
        return dao.getById(d.cocktail.id, d.cocktail.ownerId)
    }

    /** Ya no se puede deshacer: se borra la foto que la receta tenía copiada en el móvil. */
    fun finishDelete() {
        val d = _recentlyDeleted.value ?: return
        _recentlyDeleted.value = null
        ImageUtils.deleteLocal(d.cocktail.imageUri)
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, currentOwner(), favorite)

    suspend fun addRating(cocktailId: Long, voterName: String, stars: Int, comment: String) {
        db.withTransaction {
            dao.insertRating(
                RatingEntity(
                    cocktailId = cocktailId,
                    voterName = voterName.trim().ifBlank { Txt.get(R.string.rating_anonymous_voter) },
                    stars = stars.coerceIn(1, 6),
                    comment = comment.trim()
                )
            )
            dao.refreshRatingStats(cocktailId)
        }
    }

    suspend fun deleteRating(cocktailId: Long, ratingId: Long) {
        db.withTransaction {
            dao.deleteRating(ratingId)
            dao.refreshRatingStats(cocktailId)
        }
    }

    // ── Copia en la nube (ver RecipeCloudSync) ──────────────────────────────

    /** Recetas de [ownerId] aunque no sea la sesión que se ve ahora (para la copia en la nube). */
    fun observeAllOf(ownerId: String): Flow<List<CocktailWithDetails>> = flow {
        if (ownerId.isNotEmpty() || !accountsEnabled) dao.claimLegacy(ownerId)
        emitAll(dao.observeAll(ownerId))
    }

    /**
     * Guarda en el móvil una receta que venía de la nube. Si [cloudId] está libre se usa el mismo id
     * (así el documento de la nube sigue siendo el mismo); si no, se crea con uno nuevo. Devuelve el id.
     */
    suspend fun insertFromCloud(ownerId: String, cloudId: Long?, content: RecipeContent): Long =
        db.withTransaction {
            val reuse = cloudId != null && cloudId > 0 && !dao.idTaken(cloudId)
            val entity = content.toEntity(id = if (reuse) cloudId!! else 0, ownerId = ownerId)
            val id = dao.insertCocktail(entity)
            writeChildren(id, content)
            id
        }

    /** Sustituye la receta del móvil por la versión de la nube (se cambió en otro móvil). */
    suspend fun replaceFromCloud(ownerId: String, id: Long, content: RecipeContent) {
        db.withTransaction {
            val existing = dao.getEntity(id, ownerId) ?: return@withTransaction
            dao.updateCocktail(content.toEntity(id = id, ownerId = ownerId).copy(
                // La foto guardada en este móvil se mantiene si la nube no tiene una URL.
                imageUri = content.imageUrl.ifBlank { existing.imageUri }
            ))
            dao.deleteIngredients(id)
            dao.deleteSteps(id)
            dao.deleteRatings(id)
            writeChildren(id, content)
        }
    }

    private suspend fun writeChildren(id: Long, content: RecipeContent) {
        dao.insertIngredients(content.ingredients.mapIndexed { i, ing ->
            IngredientEntity(cocktailId = id, name = ing.name, amount = ing.amount, type = ing.type, position = i)
        })
        dao.insertSteps(content.steps.mapIndexed { i, s -> StepEntity(cocktailId = id, position = i, instruction = s) })
        if (content.ratings.isNotEmpty()) {
            dao.insertRatings(content.ratings.map {
                RatingEntity(cocktailId = id, voterName = it.voterName, stars = it.stars, comment = it.comment, createdAt = it.createdAt)
            })
        }
        dao.refreshRatingStats(id)
    }

    /** La receta se borró desde otro móvil: se quita de este (sin "Deshacer"). */
    suspend fun deleteFromCloud(ownerId: String, id: Long) {
        val entity = dao.getEntity(id, ownerId) ?: return
        dao.deleteCocktail(entity)
        ImageUtils.deleteLocal(entity.imageUri)
    }

    /** Resultado de importar: recetas nuevas y las que ya estaban (no se duplican). */
    data class ImportResult(val imported: Int, val skipped: Int)

    /**
     * Importa una copia hecha con [exportJson] (#75). Las que ya existen (mismo nombre e ingredientes)
     * se saltan. Si el archivo no es válido no se guarda nada ([InvalidRecipeFileException]).
     */
    suspend fun importJson(text: String): ImportResult {
        val recipes = RecipeJson.parse(text) // falla antes de tocar nada
        val me = currentOwner()
        return db.withTransaction {
            val known = dao.observeAll(me).first()
                .map { c -> RecipeJson.key(c.cocktail.name, c.ingredients.map { it.name }) }
                .toMutableSet()
            var imported = 0
            var skipped = 0
            recipes.forEach { r ->
                if (!known.add(r.key)) { skipped++; return@forEach }
                val id = saveFor(me, r.draft.copy(id = 0))
                if (r.ratings.isNotEmpty()) {
                    dao.insertRatings(r.ratings.map {
                        RatingEntity(cocktailId = id, voterName = it.voterName, stars = it.stars, comment = it.comment)
                    })
                    dao.refreshRatingStats(id)
                }
                imported++
            }
            ImportResult(imported, skipped)
        }
    }

    /** Copia de seguridad en JSON de las recetas de la cuenta actual. */
    suspend fun exportJson(): String {
        val array = JSONArray()
        observeAll().first().forEach { c ->
            array.put(JSONObject().apply {
                put("nombre", c.cocktail.name)
                put("descripcion", c.cocktail.description)
                put("categoria", c.cocktail.category)
                put("dificultad", c.cocktail.difficulty)
                put("tiempoMin", c.cocktail.prepTimeMinutes)
                put("humo", c.cocktail.hasSmoke)
                put("cubata", c.cocktail.isCubata)
                put("garnish", c.cocktail.hasGarnish)
                put("descripcionGarnish", c.cocktail.garnishDescription)
                put("imagen", c.cocktail.imageUri)
                put("ingredientes", JSONArray().apply {
                    c.sortedIngredients.forEach {
                        put(JSONObject().put("nombre", it.name).put("cantidad", it.amount).put("tipo", it.type))
                    }
                })
                put("pasos", JSONArray(c.sortedSteps.map { it.instruction }))
                put("valoraciones", JSONArray().apply {
                    c.sortedRatings.forEach {
                        put(JSONObject().put("votante", it.voterName).put("estrellas", it.stars).put("comentario", it.comment))
                    }
                })
            })
        }
        return array.toString(2)
    }
}
