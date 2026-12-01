package com.barcraft.app.ui.effects

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val SPARK_MS = 480L

private class Spark(val at: Offset, val start: Long, val color: Color)

/**
 * Chispazo de neón cada vez que se pulsa algo (botones, pestañas, tarjetas...): un aro de luz
 * que se abre desde el dedo con unos destellos alrededor.
 *
 * Se pone una sola vez en la raíz de la app. Solo observa los toques (no los consume), así que
 * todos los botones siguen funcionando igual. Un arrastre o un scroll no hace chispazo.
 */
@Composable
fun Modifier.tapSparks(): Modifier {
    val dark = isDarkTheme()
    val colors by rememberUpdatedState(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))
    val sparks = remember { mutableStateListOf<Spark>() }
    var now by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            if (sparks.isEmpty()) snapshotFlow { sparks.size }.first { it > 0 }
            withFrameNanos { }
            val t = SystemClock.uptimeMillis()
            now = t
            val done = sparks.filter { t - it.start > SPARK_MS }
            if (done.isNotEmpty()) sparks.removeAll(done)
        }
    }

    return this
        .pointerInput(Unit) {
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                // Pase "Initial": vemos el toque antes que los botones, sin quitárselo.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var moved = false
                var released = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > slop) moved = true
                    if (!change.pressed) {
                        released = true
                        break
                    }
                }
                if (released && !moved) {
                    val t = SystemClock.uptimeMillis()
                    sparks += Spark(down.position, t, colors[(t % colors.size).toInt()])
                    now = t
                }
            }
        }
        .drawWithContent {
            drawContent()
            val t = now
            sparks.forEach { s ->
                val p = ((t - s.start).toFloat() / SPARK_MS).coerceIn(0f, 1f)
                val ease = 1f - (1f - p) * (1f - p)
                val fade = 1f - p
                val r = 6.dp.toPx() + 34.dp.toPx() * ease
                // Halo ancho y aro fino.
                drawCircle(s.color, radius = r, center = s.at, alpha = 0.18f * fade, style = Stroke(10.dp.toPx() * fade + 1f))
                drawCircle(s.color, radius = r, center = s.at, alpha = 0.9f * fade, style = Stroke(2.dp.toPx()))
                if (!dark) drawCircle(Color.White, radius = r - 2.dp.toPx(), center = s.at, alpha = 0.35f * fade, style = Stroke(1.dp.toPx()))
                // Seis destellos que salen disparados.
                for (i in 0 until 6) {
                    val a = (i / 6f) * 2f * PI.toFloat() + (s.start % 360) / 57.3f
                    val dir = Offset(cos(a), sin(a))
                    val from = s.at + dir * (r + 2.dp.toPx())
                    val to = s.at + dir * (r + 2.dp.toPx() + 9.dp.toPx() * fade)
                    drawLine(s.color, from, to, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round, alpha = fade)
                }
            }
        }
}
