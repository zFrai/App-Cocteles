package com.barcraft.app.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import com.barcraft.app.ui.theme.LocalReduceMotion

/** Una burbuja que sube flotando. [emoji] = true la dibuja grande y sin fondo. */
data class FloatingBubble(val id: Long, val text: String, val mine: Boolean, val emoji: Boolean)

/** Cola de burbujas visibles. Cada una se quita sola al terminar su vuelo. */
@Stable
class FloatingBubblesState {
    internal val bubbles = mutableStateListOf<FloatingBubble>()
    private var nextId = 0L

    fun launch(text: String, mine: Boolean, emoji: Boolean = false) {
        if (text.isBlank()) return
        // Como mucho 8 a la vez, para no tapar la pantalla si llegan muchos comentarios.
        if (bubbles.size >= MAX_BUBBLES) bubbles.removeAt(0)
        bubbles += FloatingBubble(nextId++, text.trim(), mine, emoji)
    }

    internal fun remove(id: Long) {
        bubbles.removeAll { it.id == id }
    }

    companion object {
        const val MAX_BUBBLES = 8
    }
}

/** Emojis de reacción rápida bajo el campo de comentario. */
val QuickReactions = listOf("🍸", "🔥", "👏", "😍", "🥂")

/** Un comentario que es solo una reacción rápida se dibuja como emoji grande, sin burbuja. */
fun String.isQuickReaction() = trim() in QuickReactions

/**
 * Transparencia de una burbuja según su avance [p] (0..1): aparece rápido (primer 12 %),
 * flota opaca y se apaga en el último tercio.
 */
internal fun bubbleAlpha(p: Float): Float = when {
    p < 0.12f -> p / 0.12f
    p > 0.66f -> (1f - p) / 0.34f
    else -> 1f
}.coerceIn(0f, 1f)

@Composable
fun rememberFloatingBubblesState() = remember { FloatingBubblesState() }

/**
 * Capa de burbujas que suben desde abajo con un ligero vaivén y se desvanecen, como los
 * comentarios en un directo. Se coloca encima del contenido y no intercepta toques.
 */
@Composable
fun FloatingBubbles(state: FloatingBubblesState, modifier: Modifier = Modifier) {
    if (LocalReduceMotion.current) {
        // "Quitar animaciones": no salen burbujas (el comentario ya aparece en la lista).
        LaunchedEffect(state.bubbles.size) { state.bubbles.map { it.id }.forEach(state::remove) }
        return
    }
    BoxWithConstraints(modifier) {
        val travel = with(LocalDensity.current) { (maxHeight * 0.55f).toPx() }
        state.bubbles.forEach { bubble ->
            key(bubble.id) {
                FlyingBubble(bubble, travel, Modifier.align(Alignment.BottomEnd)) { state.remove(bubble.id) }
            }
        }
    }
}

@Composable
private fun FlyingBubble(bubble: FloatingBubble, travel: Float, modifier: Modifier, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    // Cada burbuja tiene su propio carril y ritmo de vaivén.
    val lane = remember { Random.nextFloat() }
    val swayPhase = remember { Random.nextFloat() * 2f * PI.toFloat() }
    val duration = if (bubble.emoji) 2200 else 3000

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(duration, easing = LinearEasing))
        onDone()
    }

    val density = LocalDensity.current
    val sway = with(density) { 14.dp.toPx() }
    val laneOffset = with(density) { (lane * 60f).dp.toPx() }

    val content = @Composable {
        if (bubble.emoji) {
            Text(bubble.text, fontSize = 34.sp)
        } else {
            // Box en lugar de Surface: así la burbuja no bloquea los toques de lo que hay debajo.
            val shape = MaterialTheme.shapes.extraLarge
            Box(
                Modifier
                    .widthIn(max = 240.dp)
                    .shadow(8.dp, shape, ambientColor = MaterialTheme.colorScheme.primary, spotColor = MaterialTheme.colorScheme.primary)
                    .background(
                        if (bubble.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        shape
                    )
            ) {
                Text(
                    bubble.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (bubble.mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }

    Box(
        modifier
            .padding(end = 16.dp, bottom = 12.dp)
            .graphicsLayer {
                val p = progress.value
                translationY = -travel * p
                translationX = -laneOffset + sin(p * 3f * PI.toFloat() + swayPhase) * sway
                alpha = bubbleAlpha(p)
                val s = if (p < 0.12f) 0.6f + 0.4f * (p / 0.12f) else 1f
                scaleX = s
                scaleY = s
            }
    ) { content() }
}
