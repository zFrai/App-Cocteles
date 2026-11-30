package com.barcraft.app.utils

import android.content.Intent
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lo que otra app comparte con BarCraft (una URL o una foto) para crear un cóctel nuevo con esa imagen.
 * MainActivity lo deja aquí y el editor lo recoge al abrirse.
 */
object IncomingShare {

    sealed interface Item {
        /** Texto con una URL (de una imagen o de una página con imagen de vista previa). */
        data class Link(val text: String) : Item
        /** Foto compartida (content://): se copia dentro de la app como las de la galería. */
        data class Photo(val uri: Uri) : Item
    }

    private val _pending = MutableStateFlow<Item?>(null)
    val pending: StateFlow<Item?> = _pending.asStateFlow()

    /** Lee un Intent ACTION_SEND. Devuelve true si traía algo útil. */
    fun offer(intent: Intent?): Boolean {
        if (intent?.action != Intent.ACTION_SEND) return false
        val type = intent.type.orEmpty()
        val item: Item? = when {
            type.startsWith("image/") -> intent.streamUri()?.let { Item.Photo(it) }
            else -> intent.getStringExtra(Intent.EXTRA_TEXT)
                ?.takeIf { ImageUrlResolver.extractUrl(it) != null }
                ?.let { Item.Link(it) }
        }
        _pending.value = item ?: return false
        return true
    }

    /** El editor recoge lo compartido (una sola vez). */
    fun consume(): Item? = _pending.value.also { _pending.value = null }

    @Suppress("DEPRECATION")
    private fun Intent.streamUri(): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
}
