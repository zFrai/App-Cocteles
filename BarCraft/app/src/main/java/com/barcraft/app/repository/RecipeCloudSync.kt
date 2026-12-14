package com.barcraft.app.repository

import android.content.Context
import android.util.Log
import com.barcraft.app.data.local.entity.CocktailEntity
import com.barcraft.app.data.local.entity.CocktailWithDetails
import com.barcraft.app.data.remote.Collections
import com.barcraft.app.model.RecipeVisibility
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.model.UserProfile
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

/**
 * Contenido de una receta tal como se guarda en la nube (`users/{uid}/recipes/{idLocal}`).
 * Lo mismo sale del móvil ([fromLocal]) y de Firestore ([fromCloud]), así se puede comparar.
 */
data class RecipeContent(
    val name: String,
    val description: String,
    /** Solo URLs http(s): las fotos guardadas en el móvil no se suben. */
    val imageUrl: String,
    val category: String,
    val difficulty: Int,
    val prepTimeMinutes: Int,
    val hasSmoke: Boolean,
    val isCubata: Boolean = false,
    val hasGarnish: Boolean,
    val garnishDescription: String,
    val favorite: Boolean,
    val visibility: String,
    val createdAt: Long,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val ratings: List<Rating>
) {
    data class Ingredient(val name: String, val amount: String, val type: String)
    data class Rating(val voterName: String, val stars: Int, val comment: String, val createdAt: Long)

    fun toEntity(id: Long, ownerId: String) = CocktailEntity(
        id = id,
        name = name,
        description = description,
        imageUri = imageUrl,
        category = category,
        difficulty = difficulty,
        prepTimeMinutes = prepTimeMinutes,
        hasSmoke = hasSmoke,
        isCubata = isCubata,
        hasGarnish = hasGarnish,
        garnishDescription = garnishDescription,
        isFavorite = favorite,
        createdAt = if (createdAt > 0) createdAt else System.currentTimeMillis(),
        visibility = visibility,
        ownerId = ownerId
    )

    /** Documento de Firestore: los campos de [SharedRecipe] (Comunidad) más los de la copia de seguridad. */
    fun toCloudMap(me: UserProfile, visibilityOverride: String? = null): Map<String, Any> = mapOf(
        "authorId" to me.uid,
        "authorName" to me.name,
        "authorTag" to me.tag,
        "visibility" to (visibilityOverride ?: visibility),
        "name" to name,
        "description" to description,
        "category" to category,
        "difficulty" to difficulty,
        "prepTimeMinutes" to prepTimeMinutes,
        "hasSmoke" to hasSmoke,
        "isCubata" to isCubata,
        "garnishDescription" to garnishDescription,
        "imageUrl" to imageUrl,
        "ingredients" to ingredients.map { mapOf("name" to it.name, "amount" to it.amount, "type" to it.type) },
        "steps" to steps,
        // Solo para la copia de seguridad (no salen en Comunidad):
        "hasGarnish" to hasGarnish,
        "favorite" to favorite,
        "createdAtLocal" to createdAt,
        "localRatings" to ratings.map {
            mapOf("voterName" to it.voterName, "stars" to it.stars, "comment" to it.comment, "createdAt" to it.createdAt)
        },
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        private const val MAX_RATINGS = 200

        fun fromLocal(r: CocktailWithDetails): RecipeContent {
            val c = r.cocktail
            return RecipeContent(
                name = c.name.take(SharedRecipe.MAX_NAME),
                description = c.description.take(SharedRecipe.MAX_TEXT),
                imageUrl = c.imageUri.takeIf { it.startsWith("http://") || it.startsWith("https://") }.orEmpty(),
                category = c.category,
                difficulty = c.difficulty,
                prepTimeMinutes = c.prepTimeMinutes,
                hasSmoke = c.hasSmoke,
                isCubata = c.isCubata,
                hasGarnish = c.hasGarnish,
                garnishDescription = (if (c.hasGarnish) c.garnishDescription else "").take(SharedRecipe.MAX_TEXT),
                favorite = c.isFavorite,
                visibility = RecipeVisibility.from(c.visibility).id,
                createdAt = c.createdAt,
                ingredients = r.sortedIngredients.take(SharedRecipe.MAX_ITEMS).map { Ingredient(it.name, it.amount, it.type) },
                steps = r.sortedSteps.take(SharedRecipe.MAX_ITEMS).map { it.instruction.take(SharedRecipe.MAX_TEXT) },
                ratings = r.ratings.sortedBy { it.createdAt }.takeLast(MAX_RATINGS).map {
                    Rating(it.voterName.take(100), it.stars, it.comment.take(500), it.createdAt)
                }
            )
        }

        fun fromCloud(map: Map<*, *>): RecipeContent {
            val garnish = map["garnishDescription"] as? String ?: ""
            return RecipeContent(
                name = map["name"] as? String ?: "",
                description = map["description"] as? String ?: "",
                imageUrl = map["imageUrl"] as? String ?: "",
                category = map["category"] as? String ?: "Clásico",
                difficulty = (map["difficulty"] as? Number)?.toInt() ?: 2,
                prepTimeMinutes = (map["prepTimeMinutes"] as? Number)?.toInt() ?: 5,
                hasSmoke = map["hasSmoke"] as? Boolean ?: false,
                // Las recetas guardadas antes de #225 no traen isCubata: no son cubata.
                isCubata = map["isCubata"] as? Boolean ?: false,
                // Las recetas compartidas antes de esta versión no traen hasGarnish.
                hasGarnish = map["hasGarnish"] as? Boolean ?: garnish.isNotBlank(),
                garnishDescription = garnish,
                favorite = map["favorite"] as? Boolean ?: false,
                visibility = RecipeVisibility.from(map["visibility"] as? String).id,
                createdAt = (map["createdAtLocal"] as? Number)?.toLong() ?: 0L,
                ingredients = (map["ingredients"] as? List<*>)?.mapNotNull { item ->
                    (item as? Map<*, *>)?.let {
                        Ingredient(
                            name = it["name"] as? String ?: return@let null,
                            amount = it["amount"] as? String ?: "",
                            type = it["type"] as? String ?: "Alcohol"
                        )
                    }
                } ?: emptyList(),
                steps = (map["steps"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                ratings = (map["localRatings"] as? List<*>)?.mapNotNull { item ->
                    (item as? Map<*, *>)?.let {
                        Rating(
                            voterName = it["voterName"] as? String ?: "",
                            stars = ((it["stars"] as? Number)?.toInt() ?: return@let null).coerceIn(1, 6),
                            comment = it["comment"] as? String ?: "",
                            createdAt = (it["createdAt"] as? Number)?.toLong() ?: 0L
                        )
                    }
                } ?: emptyList()
            )
        }
    }
}

/**
 * Copia en la nube de TODAS las recetas de cada cuenta, también las privadas, para recuperarlas
 * al entrar desde otro móvil. Las privadas solo las puede leer su dueño (ver firestore.rules).
 *
 * Al entrar en una cuenta (o abrir la app con la sesión iniciada):
 * 1. Si hay conexión, se baja la copia de la nube y se junta con lo del móvil:
 *    - lo que está en la nube y no en el móvil se guarda en el móvil;
 *    - lo que se borró en otro móvil se borra aquí;
 *    - si una receta cambió en otro móvil y aquí no se ha tocado, se coge la de la nube.
 * 2. Después se sube cada receta nueva o cambiada (incluidas las que ya había antes de esta versión)
 *    y se quitan de la nube las que se borran. Sin conexión Firestore lo guarda y lo envía después.
 *
 * Para saber qué ha cambiado en cada lado se guarda, por cuenta, el contenido que se subió por
 * última vez de cada receta (su hash) en las preferencias del móvil.
 */
class RecipeCloudSync(
    private val db: FirebaseFirestore,
    private val cocktails: CocktailRepository,
    private val users: UserRepository,
    context: Context,
    private val scope: CoroutineScope = MainScope()
) {
    private val prefs = context.getSharedPreferences("recipe_cloud_sync", Context.MODE_PRIVATE)

    private fun recipesOf(uid: String) =
        db.collection(Collections.USERS).document(uid).collection(Collections.RECIPES)

    fun start(uids: Flow<String?>) {
        scope.launch {
            uids.distinctUntilChanged().collectLatest { uid ->
                if (uid == null) return@collectLatest
                try {
                    syncAccount(uid)
                } catch (e: CancellationException) {
                    throw e // cambio de cuenta: se empieza con la nueva
                } catch (e: Exception) {
                    Log.w(TAG, "Copia de recetas en la nube: ${e.message}")
                }
            }
        }
    }

    private suspend fun syncAccount(uid: String) {
        // Hace falta el perfil para el nombre del autor (Comunidad). Sale de la caché si no hay red.
        val me = users.observeUser(uid).filterNotNull().first()
        val synced = loadSynced(uid)

        restore(uid, synced)

        // A partir de aquí, cualquier cambio en el móvil (crear, editar, favorito, valorar, borrar,
        // importar...) se sube solo.
        val pending = HashMap<String, Int>() // subidas en curso, para no repetirlas en cada cambio
        val deleting = HashSet<String>()
        cocktails.observeAllOf(uid).collect { list ->
            val present = HashSet<String>()
            list.forEach { r ->
                val id = r.cocktail.id.toString()
                present += id
                val content = RecipeContent.fromLocal(r)
                val hash = content.hashCode()
                if (synced[id] != hash && pending[id] != hash) {
                    pending[id] = hash
                    upload(uid, me, id, content, hash, synced) { if (pending[id] == hash) pending.remove(id) }
                }
            }
            (synced.keys - present - deleting).forEach { id ->
                deleting += id
                recipesOf(uid).document(id).delete()
                    .addOnSuccessListener { synced.remove(id); saveSynced(uid, synced) }
                    .addOnFailureListener { Log.w(TAG, "No se pudo borrar la receta $id de la nube: ${it.message}") }
                    .addOnCompleteListener { deleting -= id }
            }
        }
    }

    /** Junta la nube con el móvil. Sin conexión no hace nada (se reintenta al volver a abrir la app). */
    private suspend fun restore(uid: String, synced: MutableMap<String, Int>) {
        val snap = try {
            recipesOf(uid).get(Source.SERVER).await()
        } catch (e: Exception) {
            Log.i(TAG, "Sin conexión: las recetas se juntarán con la nube más tarde (${e.message})")
            return
        }
        val cloud = snap.documents.associate { it.id to RecipeContent.fromCloud(it.data.orEmpty()) }
        val local = cocktails.observeAllOf(uid).first().associateBy { it.cocktail.id.toString() }

        // Borradas desde otro móvil: estaban subidas y ya no están en la nube.
        (local.keys - cloud.keys).filter { it in synced }.forEach { id ->
            cocktails.deleteFromCloud(uid, id.toLong())
            synced.remove(id)
        }

        cloud.forEach { (id, content) ->
            val here = local[id]
            if (here == null) {
                // Nueva en este móvil (otro móvil, o recién instalada).
                val newId = cocktails.insertFromCloud(uid, id.toLongOrNull(), content)
                if (newId.toString() == id) {
                    synced[id] = content.hashCode()
                } else {
                    // El id ya lo usaba otra cuenta de este móvil: se sube con el nuevo y se quita el viejo.
                    recipesOf(uid).document(id).delete()
                    synced.remove(id)
                }
            } else {
                val localHash = RecipeContent.fromLocal(here).hashCode()
                val cloudHash = content.hashCode()
                val changedHere = synced[id] != localHash
                if (localHash != cloudHash && !changedHere) {
                    cocktails.replaceFromCloud(uid, here.cocktail.id, content)
                    // Tras guardarla, el móvil puede diferir en la foto local: se compara de nuevo al subir.
                    synced[id] = cloudHash
                } else if (localHash == cloudHash) {
                    synced[id] = cloudHash
                }
                // Si cambió aquí (sin conexión, o antes de esta versión) gana el móvil y se sube después.
            }
        }
        saveSynced(uid, synced)
    }

    private fun upload(
        uid: String, me: UserProfile, id: String, content: RecipeContent, hash: Int,
        synced: MutableMap<String, Int>, done: () -> Unit
    ) {
        val doc = recipesOf(uid).document(id)
        doc.set(content.toCloudMap(me))
            .addOnSuccessListener { synced[id] = hash; saveSynced(uid, synced); done() }
            .addOnFailureListener { e ->
                val denied = (e as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                if (denied && content.visibility != RecipeVisibility.PRIVATE.id) {
                    // Un comensal no puede compartir recetas (#123): se guarda igual, pero como privada.
                    doc.set(content.toCloudMap(me, visibilityOverride = RecipeVisibility.PRIVATE.id))
                        .addOnSuccessListener { synced[id] = hash; saveSynced(uid, synced) }
                        .addOnFailureListener { Log.w(TAG, "No se pudo guardar la receta $id en la nube: ${it.message}") }
                        .addOnCompleteListener { done() }
                } else {
                    Log.w(TAG, "No se pudo guardar la receta $id en la nube: ${e.message}")
                    done()
                }
            }
    }

    private fun loadSynced(uid: String): MutableMap<String, Int> {
        val json = runCatching { JSONObject(prefs.getString(uid, null) ?: "{}") }.getOrElse { JSONObject() }
        return json.keys().asSequence().associateWith { json.getInt(it) }.toMutableMap()
    }

    private fun saveSynced(uid: String, synced: Map<String, Int>) {
        prefs.edit().putString(uid, JSONObject(synced as Map<*, *>).toString()).apply()
    }

    private companion object {
        const val TAG = "BarCraft"
    }
}
