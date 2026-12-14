package com.barcraft.app.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.barcraft.app.R

/**
 * Visor de imágenes a pantalla completa (#197): se amplía con dos dedos o con doble toque,
 * y se cierra con la X o con el botón Atrás. [onSave] añade el botón de guardar en la galería.
 */
@Composable
fun FullScreenImageViewer(
    onClose: () -> Unit,
    onSave: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(color = MaterialTheme.colorScheme.scrim, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                ZoomableBox(Modifier.fillMaxSize()) { content() }
                Row(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(16.dp)) {
                    if (onSave != null) {
                        FilledIconButton(onClick = onSave) { Icon(Icons.Outlined.Download, stringResource(R.string.chat_save_to_gallery)) }
                        Spacer(Modifier.width(8.dp))
                    }
                    FilledIconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

/** Contenedor que se puede ampliar (1x a 5x) y mover cuando está ampliado. Doble toque: 2,5x o vuelta a 1x. */
@Composable
private fun ZoomableBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                })
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    if (scale == 1f) {
                        offset = Offset.Zero
                    } else {
                        // No deja sacar la imagen de la pantalla más allá de lo que se ha ampliado.
                        val maxX = size.width * (scale - 1f) / 2f
                        val maxY = size.height * (scale - 1f) / 2f
                        val next = offset + pan * scale
                        offset = Offset(next.x.coerceIn(-maxX, maxX), next.y.coerceIn(-maxY, maxY))
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentAlignment = Alignment.Center
        ) { content() }
    }
}

/** Foto guardada en el servidor (chat, publicaciones) a pantalla completa. */
@Composable
fun MediaImageViewer(mediaId: String, onClose: () -> Unit, onSave: (() -> Unit)? = null) {
    FullScreenImageViewer(onClose, onSave) {
        RemoteImage(mediaId, Modifier.fillMaxSize(), backdrop = false)
    }
}

/** GIF o imagen de internet (GIPHY) a pantalla completa. */
@Composable
fun UrlImageViewer(url: String, contentDescription: String?, onClose: () -> Unit) {
    FullScreenImageViewer(onClose) {
        AsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Foto de un cóctel (enlace o archivo del móvil) a pantalla completa. */
@Composable
fun CocktailImageViewer(model: String, name: String, onClose: () -> Unit) {
    FullScreenImageViewer(onClose) {
        CocktailImage(model, name, Modifier.fillMaxSize(), fullQuality = true)
    }
}

/** Foto de perfil en grande: un círculo que ocupa el ancho de la pantalla. */
@Composable
fun AvatarViewer(name: String, uid: String?, photoId: String?, onClose: () -> Unit) {
    FullScreenImageViewer(onClose) {
        UserAvatar(
            name,
            size = 320.dp,
            uid = uid,
            photoId = photoId,
            modifier = Modifier.padding(24.dp)
        )
    }
}
