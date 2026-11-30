package com.barcraft.app.repository

import android.net.Uri
import com.barcraft.app.data.remote.Collections
import com.barcraft.app.data.remote.snapshotFlow
import com.barcraft.app.model.BarmanRequest
import com.barcraft.app.model.BarmanRequestForm
import com.barcraft.app.model.BarmanRequestRules
import com.barcraft.app.model.BarmanRequestStatus
import com.barcraft.app.model.Role
import com.barcraft.app.model.UserProfile
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Solicitudes "Soy barman" (#125): `barmanRequests/{uid}`, una por persona.
 * La envía un Comensal desde Perfil y la acepta o rechaza un Admin desde su panel.
 * Las reglas de Firestore comprueban los campos obligatorios y la espera de 6 meses tras un rechazo.
 */
class BarmanRequestRepository(
    private val db: FirebaseFirestore,
    private val media: MediaRepository
) {
    private val requests get() = db.collection(Collections.BARMAN_REQUESTS)

    /** Mi solicitud (null si nunca la he enviado). */
    fun observeMine(uid: String): Flow<BarmanRequest?> =
        requests.document(uid).snapshotFlow().map { it.toBarmanRequest() }

    /** Solicitudes pendientes, las más antiguas primero (solo Admin). */
    fun observePending(): Flow<List<BarmanRequest>> =
        requests.whereEqualTo("status", BarmanRequestStatus.PENDING.id).snapshotFlow()
            .map { snap -> snap.documents.mapNotNull { it.toBarmanRequest() }.sortedBy { it.createdAt } }

    /**
     * Envía la solicitud. Sin local, [titlePhoto] es obligatoria y se sube como archivo privado.
     * Si Firestore la rechaza, se borra la foto subida.
     */
    suspend fun submit(me: UserProfile, form: BarmanRequestForm, titlePhoto: Uri?) {
        val f = form.cleaned()
        val photoId = if (f.noLocal && titlePhoto != null) media.uploadImage(me.uid, titlePhoto, private = true) else ""
        try {
            requests.document(me.uid).set(
                mapOf(
                    "name" to me.name.take(100),
                    "local" to f.local,
                    "localAddress" to f.localAddress,
                    "noLocal" to f.noLocal,
                    "contact" to f.contact,
                    "title" to f.title,
                    "titlePhotoId" to photoId,
                    "links" to f.links,
                    "status" to BarmanRequestStatus.PENDING.id,
                    "reason" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "reviewedAt" to null,
                    "reviewedBy" to ""
                )
            ).await()
        } catch (e: Exception) {
            if (photoId.isNotBlank()) media.delete(photoId)
            throw e
        }
    }

    /** Acepta: la persona pasa a Barman. La foto del título se borra. */
    suspend fun accept(request: BarmanRequest, adminUid: String) {
        db.runBatch { b ->
            b.update(db.collection(Collections.USERS).document(request.uid), "role", Role.BARMAN.id)
            b.update(requests.document(request.uid), resolution(BarmanRequestStatus.ACCEPTED, adminUid, ""))
        }.await()
        media.delete(request.titlePhotoId)
    }

    /** Rechaza con un motivo opcional, que la persona ve en su Perfil. La foto del título se borra. */
    suspend fun reject(request: BarmanRequest, adminUid: String, reason: String) {
        requests.document(request.uid)
            .update(resolution(BarmanRequestStatus.REJECTED, adminUid, reason.trim().take(BarmanRequestRules.MAX_REASON)))
            .await()
        media.delete(request.titlePhotoId)
    }

    private fun resolution(status: BarmanRequestStatus, adminUid: String, reason: String): Map<String, Any> = mapOf(
        "status" to status.id,
        "reason" to reason,
        "reviewedAt" to FieldValue.serverTimestamp(),
        "reviewedBy" to adminUid,
        "titlePhotoId" to ""
    )

    private fun DocumentSnapshot.toBarmanRequest(): BarmanRequest? {
        if (!exists()) return null
        fun millis(field: String): Long =
            getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
        return BarmanRequest(
            uid = id,
            name = getString("name").orEmpty(),
            local = getString("local").orEmpty(),
            localAddress = getString("localAddress").orEmpty(),
            noLocal = getBoolean("noLocal") == true,
            contact = getString("contact").orEmpty(),
            title = getString("title").orEmpty(),
            titlePhotoId = getString("titlePhotoId").orEmpty(),
            links = getString("links").orEmpty(),
            status = BarmanRequestStatus.from(getString("status")),
            reason = getString("reason").orEmpty(),
            createdAt = millis("createdAt"),
            reviewedAt = millis("reviewedAt"),
            reviewedBy = getString("reviewedBy").orEmpty()
        )
    }
}
