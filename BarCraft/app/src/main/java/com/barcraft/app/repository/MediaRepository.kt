package com.barcraft.app.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.barcraft.app.data.remote.Collections
import com.barcraft.app.utils.ImageUtils
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Fotos y notas de voz compartidas (chat y comunidad).
 *
 * El archivo se guarda en el servidor (colección `media` de Firestore, como binario de hasta ~900 KB)
 * y se descarga al móvil la primera vez que se ve. A partir de ahí se abre desde el móvil,
 * también sin conexión. Desde Perfil se pueden borrar las descargas para liberar espacio.
 *
 * No usa Firebase Storage porque desde 2024 exige el plan de pago.
 */
/**
 * Zona elegida de la foto de perfil, en fracciones de la foto ya orientada:
 * [left] y [side] respecto al ancho, [top] respecto al alto. Así vale para cualquier resolución.
 */
data class AvatarCrop(val left: Float, val top: Float, val side: Float)

class MediaRepository(private val db: FirebaseFirestore, context: Context) {

    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "media").apply { mkdirs() }
    private val media get() = db.collection(Collections.MEDIA)
    private val downloadLock = Mutex()

    /**
     * Comprime la foto (máx. [MAX_SIDE] px de lado) y la sube. Devuelve el id del archivo.
     * Se guarda una sola versión: guardar otra a calidad completa duplicaría el espacio en Firestore.
     */
    suspend fun uploadImage(ownerUid: String, source: Uri, private: Boolean = false): String {
        val bytes = withContext(Dispatchers.Default) { compressImage(source) }
        return upload(ownerUid, bytes, "image/jpeg", private)
    }

    /**
     * Foto de perfil: se recorta el cuadrado [crop] que eligió el usuario (se ve en círculo) o, si no
     * llega, el del centro. Después se reduce a [AVATAR_SIDE] px.
     */
    suspend fun uploadAvatar(ownerUid: String, source: Uri, crop: AvatarCrop? = null): String {
        val bytes = withContext(Dispatchers.Default) {
            val full = decode(source, AVATAR_SOURCE_SIDE)
            val maxSide = minOf(full.width, full.height)
            val side = crop?.let { (it.side * full.width).toInt() }?.coerceIn(1, maxSide) ?: maxSide
            val x = crop?.let { (it.left * full.width).toInt() } ?: ((full.width - side) / 2)
            val y = crop?.let { (it.top * full.height).toInt() } ?: ((full.height - side) / 2)
            val square = Bitmap.createBitmap(
                full,
                x.coerceIn(0, full.width - side),
                y.coerceIn(0, full.height - side),
                side, side
            )
            val scaled = if (side > AVATAR_SIDE) Bitmap.createScaledBitmap(square, AVATAR_SIDE, AVATAR_SIDE, true) else square
            ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        }
        return upload(ownerUid, bytes, "image/jpeg")
    }

    /** Sube una nota de voz ya grabada. */
    suspend fun uploadAudio(ownerUid: String, file: File): String {
        val bytes = withContext(Dispatchers.IO) { file.readBytes() }
        require(bytes.size <= MAX_BYTES) { "La nota de voz es demasiado larga" }
        return upload(ownerUid, bytes, "audio/mp4")
    }

    /** [private]: solo la ven su dueño y los Admins (p. ej. la foto del título de barman, #125). */
    private suspend fun upload(ownerUid: String, bytes: ByteArray, mime: String, private: Boolean = false): String {
        val doc = media.document()
        val data = mutableMapOf<String, Any>(
            "ownerId" to ownerUid,
            "mime" to mime,
            "size" to bytes.size,
            "data" to Blob.fromBytes(bytes),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (private) data["private"] = true
        doc.set(data).await()
        withContext(Dispatchers.IO) { File(dir, doc.id).writeBytes(bytes) } // quien lo sube ya lo tiene
        return doc.id
    }

    /** Devuelve el archivo en el móvil, descargándolo si aún no está. */
    suspend fun localFile(mediaId: String): File? {
        if (mediaId.isBlank()) return null
        val file = File(dir, mediaId)
        if (file.exists() && file.length() > 0) return file
        return downloadLock.withLock {
            if (file.exists() && file.length() > 0) return@withLock file
            runCatching {
                val snap = media.document(mediaId).get().await()
                val blob = snap.getBlob("data") ?: return@runCatching null
                withContext(Dispatchers.IO) { file.writeBytes(blob.toBytes()) }
                file
            }.getOrNull()
        }
    }

    fun isDownloaded(mediaId: String): Boolean = File(dir, mediaId).exists()

    suspend fun delete(mediaId: String) {
        if (mediaId.isBlank()) return
        runCatching { media.document(mediaId).delete().await() }
        File(dir, mediaId).delete()
    }

    /** Espacio que ocupan las descargas, en bytes. */
    fun downloadedBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    /** Borra las descargas. Se volverán a bajar si se abren con conexión. */
    fun clearDownloads() {
        dir.listFiles()?.forEach { it.delete() }
    }

    /** Copia una foto descargada a la galería del móvil (carpeta Imágenes/BarCraft). */
    suspend fun saveToGallery(mediaId: String): Boolean = withContext(Dispatchers.IO) {
        val file = localFile(mediaId) ?: return@withContext false
        runCatching {
            val name = "BarCraft_${System.currentTimeMillis()}.jpg"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/BarCraft")
                }
                val uri = appContext.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                appContext.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                true
            } else {
                // Android 8 y 9: se guarda en la carpeta de imágenes de la app (no pide permisos).
                val target = File(appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES), name)
                file.copyTo(target, overwrite = true)
                true
            }
        }.getOrDefault(false)
    }

    private fun compressImage(source: Uri): ByteArray {
        var bitmap = decode(source, MAX_SIDE).fitInside(MAX_SIDE)
        var quality = INITIAL_JPEG_QUALITY
        while (true) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val bytes = out.toByteArray()
            if (bytes.size <= TARGET_IMAGE_BYTES) return bytes
            if (quality > 50) {
                quality -= 10
            } else {
                bitmap = Bitmap.createScaledBitmap(bitmap, (bitmap.width * 0.75f).toInt(), (bitmap.height * 0.75f).toInt(), true)
                if (bitmap.width < 200) return bytes.takeIf { it.size <= MAX_BYTES } ?: error("Imagen demasiado grande")
            }
        }
    }

    /** Reduce la foto para que su lado mayor no pase de [maxSide] (en Android 8 la decodificación no es exacta). */
    private fun Bitmap.fitInside(maxSide: Int): Bitmap {
        val longest = maxOf(width, height)
        if (longest <= maxSide) return this
        val scale = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(this, (width * scale).toInt(), (height * scale).toInt(), true)
    }

    private fun decode(source: Uri, maxSide: Int): Bitmap = ImageUtils.decodeOriented(appContext, source, maxSide)

    companion object {
        /** Límite de un documento de Firestore (1 MiB) con margen. */
        const val MAX_BYTES = 900 * 1024
        private const val TARGET_IMAGE_BYTES = 450 * 1024
        /** Lado mayor de las fotos del chat y las publicaciones: unas 3 veces menos que a 1280 px. */
        private const val MAX_SIDE = 720
        /** A 720 px los defectos del JPEG se notan más, así que se empieza con más calidad que antes (82). */
        private const val INITIAL_JPEG_QUALITY = 88
        /** La foto de perfil se lee más grande para que el recorte no pierda detalle. */
        private const val AVATAR_SOURCE_SIDE = 1280
        private const val AVATAR_SIDE = 512
    }
}
