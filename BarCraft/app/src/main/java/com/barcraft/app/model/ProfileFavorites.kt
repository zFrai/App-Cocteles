package com.barcraft.app.model

/**
 * Orden de los Favoritos en el perfil de otra persona (#119). Los filtros solo los usa un barman
 * (o un Admin); el resto ve siempre los últimos añadidos.
 */
enum class FavoriteSort {
    /** Último añadido primero. */
    LATEST,
    /** Solo los que son recetas mías (del barman que mira). */
    OWN,
    /** De la receta más conocida a la menos: más valoraciones, y a igualdad, mejor media. */
    FAME;

    companion object {
        /** ¿Puede [viewer] usar los filtros? Barman y Admin. */
        fun canFilter(viewer: UserProfile?): Boolean = viewer != null && (viewer.isBarman || viewer.isAdmin)
    }
}

/** Un favorito reducido a lo que hace falta para ordenarlo. */
data class FavoriteEntry<T>(val item: T, val authorId: String, val savedAt: Long, val key: String)

/**
 * Ordena/filtra favoritos. [fame] es la media de cada receta por [FavoriteEntry.key]; si falta, cuenta
 * como sin valoraciones. A igualdad de fama, el último añadido va antes.
 */
fun <T> sortFavorites(
    list: List<FavoriteEntry<T>>,
    sort: FavoriteSort,
    viewerUid: String?,
    fame: Map<String, RatingStats> = emptyMap()
): List<FavoriteEntry<T>> {
    val latest = list.sortedByDescending { it.savedAt }
    return when (sort) {
        FavoriteSort.LATEST -> latest
        FavoriteSort.OWN -> latest.filter { viewerUid != null && it.authorId == viewerUid }
        FavoriteSort.FAME -> latest.sortedWith(
            compareByDescending<FavoriteEntry<T>> { fame[it.key]?.count ?: 0 }
                .thenByDescending { fame[it.key]?.average ?: 0f }
        )
    }
}
