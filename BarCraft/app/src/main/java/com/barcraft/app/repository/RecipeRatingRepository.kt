package com.barcraft.app.repository

import com.barcraft.app.data.remote.Collections
import com.barcraft.app.data.remote.snapshotFlow
import com.barcraft.app.model.RatingStats
import com.barcraft.app.model.RecipeRating
import com.barcraft.app.model.UserProfile
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Ya habías valorado esta receta: solo se puede una vez. */
class AlreadyRatedException : IllegalStateException("Ya has valorado esta receta")

/** Se quería editar una valoración que el autor de la receta ya había borrado. */
class RatingGoneException : IllegalStateException("La valoración ya no existe")

/**
 * Valoraciones de las recetas de Comunidad (#120).
 *
 * - `users/{autor}/recipeRatings/{idReceta}`: `sum` y `count`, que cualquiera con cuenta lee para la media.
 * - `.../votes/{uid}`: la valoración de cada persona. Solo la leen el autor, quien la escribió y el Admin.
 *
 * Cada valoración y su cambio en la media se guardan juntos (transacción), y las reglas comprueban que
 * cuadren, así que nadie puede inflar la media. Viven fuera de `recipes/`, por lo que no se pierden si
 * la receta pasa a Privada y luego vuelve a compartirse. Room no reutiliza ids (AUTOINCREMENT), así que
 * una receta nueva nunca hereda las valoraciones de una borrada.
 */
class RecipeRatingRepository(private val db: FirebaseFirestore) {

    private fun stats(authorId: String, recipeId: String) =
        db.collection(Collections.USERS).document(authorId)
            .collection(Collections.RECIPE_RATINGS).document(recipeId)

    private fun votes(authorId: String, recipeId: String) = stats(authorId, recipeId).collection(Collections.VOTES)

    fun observeStats(authorId: String, recipeId: String): Flow<RatingStats> =
        stats(authorId, recipeId).snapshotFlow().map { it.toStats() }

    /** La media de una receta, una sola vez (para ordenar Favoritos por fama, #119). */
    suspend fun getStats(authorId: String, recipeId: String): RatingStats =
        stats(authorId, recipeId).get().await().toStats()

    /** Mi valoración de esta receta, o null si aún no he valorado. */
    fun observeMine(authorId: String, recipeId: String, myUid: String): Flow<RecipeRating?> =
        votes(authorId, recipeId).document(myUid).snapshotFlow()
            .map { if (it.exists()) it.toRating() else null }

    /** Todas las valoraciones, las más recientes primero. Solo para el autor de la receta (y el Admin). */
    fun observeAll(authorId: String, recipeId: String): Flow<List<RecipeRating>> =
        votes(authorId, recipeId).orderBy("createdAt", Query.Direction.DESCENDING).limit(MAX_LISTED)
            .snapshotFlow().map { snap -> snap.documents.map { it.toRating() } }

    /** Valora una receta de otra persona. Falla con [AlreadyRatedException] si ya lo habías hecho. */
    suspend fun rate(me: UserProfile, authorId: String, recipeId: String, stars: Int, comment: String) {
        require(me.uid != authorId) { "No puedes valorar tus propias recetas" }
        val statsRef = stats(authorId, recipeId)
        val voteRef = votes(authorId, recipeId).document(me.uid)
        val safeStars = RecipeRating.clampStars(stars)
        db.runTransaction { tx ->
            if (tx.get(voteRef).exists()) throw AlreadyRatedException()
            val next = tx.get(statsRef).toStats().plus(safeStars)
            tx.set(
                voteRef, mapOf(
                    "voterName" to me.name.take(MAX_NAME),
                    "stars" to safeStars,
                    "comment" to comment.trim().take(RecipeRating.MAX_COMMENT),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(statsRef, next.toMap(lastRemoved = ""))
            null
        }.await()
    }

    /**
     * Cambio las estrellas y el comentario de mi valoración (#62). La media se recalcula a la vez y la
     * fecha original se conserva. Si mientras tanto el autor la borró, no se crea otra.
     */
    suspend fun edit(me: UserProfile, authorId: String, recipeId: String, stars: Int, comment: String) {
        val statsRef = stats(authorId, recipeId)
        val voteRef = votes(authorId, recipeId).document(me.uid)
        val safeStars = RecipeRating.clampStars(stars)
        db.runTransaction { tx ->
            val vote = tx.get(voteRef)
            if (!vote.exists()) throw RatingGoneException()
            val oldStars = vote.getLong("stars")?.toInt() ?: 0
            val next = tx.get(statsRef).toStats().replace(oldStars, safeStars)
            tx.update(
                voteRef, mapOf(
                    "voterName" to me.name.take(MAX_NAME),
                    "stars" to safeStars,
                    "comment" to comment.trim().take(RecipeRating.MAX_COMMENT),
                    "editedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(statsRef, next.toMap(lastRemoved = ""))
            null
        }.await()
    }

    /** El autor de la receta (o un Admin) borra una valoración; la media se recalcula a la vez. */
    suspend fun delete(authorId: String, recipeId: String, voterId: String) {
        val statsRef = stats(authorId, recipeId)
        val voteRef = votes(authorId, recipeId).document(voterId)
        db.runTransaction { tx ->
            val vote = tx.get(voteRef)
            if (!vote.exists()) return@runTransaction null // ya estaba borrada
            val next = tx.get(statsRef).toStats().minus(vote.getLong("stars")?.toInt() ?: 0)
            tx.delete(voteRef)
            tx.set(statsRef, next.toMap(lastRemoved = voterId))
            null
        }.await()
    }

    private fun DocumentSnapshot.toStats(): RatingStats =
        if (!exists()) RatingStats()
        else RatingStats(sum = getLong("sum")?.toInt() ?: 0, count = getLong("count")?.toInt() ?: 0)

    private fun RatingStats.toMap(lastRemoved: String): Map<String, Any> =
        mapOf("sum" to sum, "count" to count, "lastRemoved" to lastRemoved)

    private fun DocumentSnapshot.toRating(): RecipeRating = RecipeRating(
        voterId = id,
        voterName = getString("voterName").orEmpty(),
        stars = getLong("stars")?.toInt() ?: 0,
        comment = getString("comment").orEmpty(),
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L,
        editedAt = getTimestamp("editedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
    )

    private companion object {
        const val MAX_NAME = 100
        const val MAX_LISTED = 200L
    }
}
