package com.barcraft.app.model

/**
 * Valoración de una receta de Comunidad (#120). Una por persona y receta; quien la escribió puede
 * cambiar sus estrellas y su comentario (#62), y el autor de la receta puede borrarla.
 * Solo la ven el autor de la receta (el barman) y quien la escribió.
 */
data class RecipeRating(
    /** uid de quien valora; también es el id del documento, así no puede haber dos. */
    val voterId: String,
    val voterName: String,
    val stars: Int,
    val comment: String,
    val createdAt: Long,
    /** Última vez que quien la escribió la cambió (#62); 0 si nunca. */
    val editedAt: Long = 0L
) {
    companion object {
        const val MIN_STARS = 1
        const val MAX_STARS = 6
        /** Debe coincidir con firestore.rules (validVote). */
        const val MAX_COMMENT = 500

        fun clampStars(stars: Int): Int = stars.coerceIn(MIN_STARS, MAX_STARS)
    }
}

/** Media pública de una receta: la suma de estrellas y cuántas valoraciones hay. */
data class RatingStats(val sum: Int = 0, val count: Int = 0) {
    val average: Float get() = if (count > 0) sum.toFloat() / count else 0f

    fun plus(stars: Int): RatingStats = RatingStats(sum + stars, count + 1)

    /** Nunca baja de cero aunque los datos estuvieran mal. */
    fun minus(stars: Int): RatingStats =
        if (count <= 1) RatingStats() else RatingStats((sum - stars).coerceAtLeast(0), count - 1)

    /** Al editar una valoración (#62): cambian las estrellas, no cuántas hay. */
    fun replace(oldStars: Int, newStars: Int): RatingStats =
        if (count == 0) RatingStats() else copy(sum = (sum - oldStars + newStars).coerceAtLeast(0))
}

/**
 * Quién puede valorar una receta de Comunidad. Ver y borrar las valoraciones solo puede el autor de la
 * receta (o un Admin); eso lo imponen las reglas de Firestore.
 */
object RatingRules {
    /** Valorar: con cuenta, sin estar bloqueado, no en sus propias recetas y solo una vez. */
    fun canRate(me: UserProfile?, authorId: String, alreadyRated: Boolean): Boolean =
        me != null && !me.banned && me.uid != authorId && !alreadyRated

    /** Editar mi valoración (#62): la tengo y no estoy bloqueado. */
    fun canEdit(me: UserProfile?, mine: RecipeRating?): Boolean =
        me != null && !me.banned && mine != null && mine.voterId == me.uid
}
