package com.barcraft.app.ui.profile

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.barcraft.app.R
import com.barcraft.app.repository.AvatarCrop
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.utils.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/** Zoom máximo respecto al mínimo (el mínimo es el que llena el círculo justo). */
private const val MAX_ZOOM = 5f

/** Se lee con el mismo tamaño que usa la subida, para que la vista previa sea fiel. */
private const val PREVIEW_MAX_SIDE = 1280

/**
 * Pantalla para elegir qué parte de la foto queda en el círculo de la foto de perfil.
 * Se mueve con un dedo y se hace zoom con dos. La foto nunca deja huecos dentro del círculo.
 */
@Composable
fun AvatarCropScreen(source: Uri, onCancel: () -> Unit, onConfirm: (AvatarCrop) -> Unit) {
    val context = LocalContext.current
    // null mientras se lee; después, la foto o el error.
    val loaded by produceState<Result<Bitmap>?>(null, source) {
        value = withContext(Dispatchers.Default) {
            runCatching { ImageUtils.decodeOriented(context, source, PREVIEW_MAX_SIDE) }
        }
    }
    val bitmap = loaded?.getOrNull()
    var crop by remember(source) { mutableStateOf<AvatarCrop?>(null) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(color = Color.Black, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Text(
                    stringResource(R.string.avatar_crop_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp)
                )
                Text(
                    stringResource(R.string.avatar_crop_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val result = loaded
                    when {
                        result == null -> CircularProgressIndicator()
                        bitmap != null -> CropArea(bitmap) { crop = it }
                        else -> Text(stringResource(R.string.avatar_crop_failed), modifier = Modifier.padding(24.dp))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                        FitText(stringResource(R.string.action_cancel), color = Color.White)
                    }
                    Button(
                        onClick = { crop?.let(onConfirm) },
                        enabled = crop != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        FitText(stringResource(R.string.avatar_crop_use))
                    }
                }
            }
        }
    }
}

@Composable
private fun CropArea(bitmap: Bitmap, onCropChanged: (AvatarCrop) -> Unit) {
    val image: ImageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val marginPx = with(LocalDensity.current) { 24.dp.toPx() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val areaW = constraints.maxWidth.toFloat()
        val areaH = constraints.maxHeight.toFloat()
        val diameter = min(areaW, areaH) - 2 * marginPx
        val circle = Rect(
            Offset((areaW - diameter) / 2, (areaH - diameter) / 2),
            Size(diameter, diameter)
        )
        val iw = bitmap.width.toFloat()
        val ih = bitmap.height.toFloat()
        // Escala mínima: el lado corto de la foto ocupa justo el círculo (no se puede alejar más).
        val minScale = diameter / min(iw, ih)

        var scale by remember(bitmap, diameter) { mutableFloatStateOf(minScale) }
        // Esquina superior izquierda de la foto, relativa a la del círculo.
        var tx by remember(bitmap, diameter) { mutableFloatStateOf((diameter - iw * minScale) / 2) }
        var ty by remember(bitmap, diameter) { mutableFloatStateOf((diameter - ih * minScale) / 2) }

        fun clampAndReport() {
            tx = tx.coerceIn(diameter - iw * scale, 0f)
            ty = ty.coerceIn(diameter - ih * scale, 0f)
            onCropChanged(
                AvatarCrop(
                    left = (-tx / scale) / iw,
                    top = (-ty / scale) / ih,
                    side = (diameter / scale) / iw
                )
            )
        }
        LaunchedEffect(bitmap, diameter) { clampAndReport() }

        Canvas(
            Modifier.fillMaxSize().pointerInput(bitmap, diameter) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(minScale, minScale * MAX_ZOOM)
                    val factor = newScale / scale
                    // El punto bajo los dedos se queda en su sitio al hacer zoom.
                    val px = centroid.x - circle.left
                    val py = centroid.y - circle.top
                    tx = px - (px - tx) * factor + pan.x
                    ty = py - (py - ty) * factor + pan.y
                    scale = newScale
                    clampAndReport()
                }
            }
        ) {
            drawImage(
                image = image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bitmap.width, bitmap.height),
                dstOffset = IntOffset((circle.left + tx).toInt(), (circle.top + ty).toInt()),
                dstSize = IntSize((iw * scale).toInt(), (ih * scale).toInt())
            )
            // Oscurece todo menos el círculo, que es lo que se verá en el perfil.
            val mask = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addOval(circle)
            }
            drawPath(mask, Color.Black.copy(alpha = 0.6f))
            drawCircle(
                color = Color.White,
                radius = diameter / 2,
                center = circle.center,
                style = Stroke(width = max(2f, 1.5.dp.toPx()))
            )
        }
    }
}
