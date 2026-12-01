package com.barcraft.app.repository

import com.barcraft.app.data.remote.Collections
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/**
 * Tokens de FCM (#115) en `users/{uid}/private/push` (`tokens`: lista). Solo los lee su dueño y las
 * Cloud Functions, que los usan para avisar con la app cerrada y quitan los que ya no valen.
 */
class PushTokenRepository(private val db: FirebaseFirestore) {

    private fun doc(uid: String) =
        db.collection(Collections.USERS).document(uid).collection(Collections.PRIVATE).document(Collections.PUSH_DOC)

    /** Guarda el token de este móvil en mi cuenta. Si no se pasa, se pide a FCM. */
    suspend fun register(uid: String, token: String? = null) {
        val t = token ?: FirebaseMessaging.getInstance().token.await()
        if (t.isNullOrBlank()) return
        doc(uid).set(mapOf("tokens" to FieldValue.arrayUnion(t)), SetOptions.merge()).await()
    }

    /** Al cerrar sesión: este móvil deja de recibir avisos de esta cuenta. */
    suspend fun unregister(uid: String) {
        val t = FirebaseMessaging.getInstance().token.await()
        if (t.isNullOrBlank()) return
        doc(uid).set(mapOf("tokens" to FieldValue.arrayRemove(t)), SetOptions.merge()).await()
    }
}
