package com.barcraft.app.data.local

import android.content.Context

/**
 * Recetas recibidas por chat que ya se guardaron en "Mis recetas" (#114), para avisar en vez de
 * duplicarlas. Se recuerda por cuenta y por receta original (autor + id), así da igual que la
 * misma receta llegue en varios mensajes. Solo en este móvil, como las recetas.
 */
class SavedChatRecipes(context: Context) {

    private val prefs = context.getSharedPreferences("barcraft_chat_saves", Context.MODE_PRIVATE)

    fun isSaved(uid: String, authorId: String, recipeId: String): Boolean =
        prefs.getBoolean(key(uid, authorId, recipeId), false)

    fun markSaved(uid: String, authorId: String, recipeId: String) {
        prefs.edit().putBoolean(key(uid, authorId, recipeId), true).apply()
    }

    private fun key(uid: String, authorId: String, recipeId: String) = "$uid|$authorId/$recipeId"
}
