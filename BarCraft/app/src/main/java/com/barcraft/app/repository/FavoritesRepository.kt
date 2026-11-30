package com.barcraft.app.repository

import com.barcraft.app.data.remote.Collections
import com.barcraft.app.data.remote.sharedRecipeFrom
import com.barcraft.app.data.remote.snapshotFlow
import com.barcraft.app.data.remote.toFirestoreMap
import com.barcraft.app.model.SharedRecipe
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Un cóctel guardado en Favoritos, con la copia de la receta tal como estaba al guardarlo. */
data class Favorite(val recipe: SharedRecipe, val savedAt: Long) {
    val key: String get() = FavoritesRepository.key(recipe.authorId, recipe.id)
}

/**
 * Favoritos de la Vista Cliente (#123): `users/{uid}/favorites/{autor_receta}`.
 * Se guarda una copia de la receta para que se vea aunque su autor la cambie o la quite.
 * Están en Firestore (no solo en el móvil) para poder enseñarlos en el perfil (#119).
 */
class FavoritesRepository(private val db: FirebaseFirestore) {

    private fun favorites(uid: String) =
        db.collection(Collections.USERS).document(uid).collection(Collections.FAVORITES)

    fun observe(uid: String): Flow<List<Favorite>> =
        favorites(uid).orderBy("savedAt", Query.Direction.DESCENDING).limit(MAX).snapshotFlow()
            .map { snap -> snap.documents.mapNotNull { it.toFavorite() } }

    fun observeOne(uid: String, authorId: String, recipeId: String): Flow<Favorite?> =
        favorites(uid).document(key(authorId, recipeId)).snapshotFlow().map { it.toFavorite() }

    suspend fun add(uid: String, recipe: SharedRecipe) {
        favorites(uid).document(key(recipe.authorId, recipe.id)).set(
            mapOf(
                "authorId" to recipe.authorId,
                "recipeId" to recipe.id,
                "recipe" to recipe.toFirestoreMap(),
                "savedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun remove(uid: String, authorId: String, recipeId: String) {
        favorites(uid).document(key(authorId, recipeId)).delete().await()
    }

    private fun DocumentSnapshot.toFavorite(): Favorite? {
        if (!exists()) return null
        val map = get("recipe") as? Map<*, *> ?: return null
        val recipeId = getString("recipeId").orEmpty()
        val savedAt = getTimestamp("savedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
        return Favorite(sharedRecipeFrom(recipeId, map, updatedAt = savedAt), savedAt)
    }

    companion object {
        const val MAX = 200L

        /** Id del documento: autor y receta (Firestore no admite "/" en un id). */
        fun key(authorId: String, recipeId: String): String =
            (authorId + "_" + recipeId).replace("/", "%2F")
    }
}
