package com.barcraft.app.data.remote

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp

/**
 * Comprueba si Firebase está configurado (si existe app/google-services.json).
 * Sin configuración la app funciona en modo local: recetas sí, comunidad y chat no.
 */
object FirebaseProvider {

    fun isConfigured(context: Context): Boolean = try {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    } catch (e: Exception) {
        Log.w("BarCraft", "Firebase no disponible: ${e.message}")
        false
    }
}

/** Nombres de colecciones y campos en Firestore. */
object Collections {
    const val USERS = "users"
    /** Un documento por tag (`tags/{tag}` -> uid) para que no haya dos iguales. */
    const val TAGS = "tags"
    /** Email de cada cuenta, fuera del perfil público: solo lo ven su dueño y los Admins. */
    const val EMAILS = "emails"
    const val CHATS = "chats"
    const val MESSAGES = "messages"
    const val POSTS = "posts"
    const val COMMENTS = "comments"
    /** Amistades del sistema anterior; solo se leen para convertirlas en seguimientos. */
    const val FRIENDSHIPS = "friendships"
    /** Seguimientos: `follows/{followerUid_followedUid}`. */
    const val FOLLOWS = "follows"
    /** Recetas compartidas: `users/{uid}/recipes/{idLocal}` (consulta de grupo para las públicas). */
    const val RECIPES = "recipes"
    /**
     * Valoraciones de Comunidad (#120): `users/{autor}/recipeRatings/{idReceta}` guarda la media
     * (suma y número) y `.../votes/{uid}` cada valoración, que solo ven el autor y quien la escribió.
     */
    const val RECIPE_RATINGS = "recipeRatings"
    const val VOTES = "votes"
    /** Publicaciones guardadas: `users/{uid}/saved/{postId}` (privado). */
    const val SAVED = "saved"
    /** Favoritos de la Vista Cliente (#123): `users/{uid}/favorites/{autor_receta}`. */
    const val FAVORITES = "favorites"
    const val MEDIA = "media"
    const val REPORTS = "reports"
    /** Solicitudes para ser Barman (#125): `barmanRequests/{uid}`, solo las ven su dueño y los Admins. */
    const val BARMAN_REQUESTS = "barmanRequests"
    const val PRIVATE = "private"
    const val SETTINGS_DOC = "settings"
    /** `users/{uid}/private/push`: tokens de FCM de mis móviles (#115). */
    const val PUSH_DOC = "push"
}
