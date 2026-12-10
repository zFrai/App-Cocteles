package com.barcraft.app.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.barcraft.app.ui.theme.LocalDynamicEffects

/**
 * Estilo de movimiento "noche" de BarCraft: tiempos, curvas y efectos de luz que comparten
 * todas las animaciones, para que la app se mueva siempre con el mismo carácter.
 */
object Motion {
    /** Cambios pequeños: un icono, un contador. */
    const val SHORT = 180

    /** Cambios de pantalla. */
    const val MEDIUM = 340

    /** Entradas con más presencia: cabecera del perfil, burbujas flotantes. */
    const val LONG = 520

    /** Retraso entre elementos que aparecen escalonados. */
    const val STAGGER = 70

    /** Sale rápido y frena suave, como una puerta que se abre. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Para lo que se va: acelera al final. */
    val Exit: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

/**
 * Halo de neón detrás del contenido: varios trazos superpuestos con transparencia decreciente,
 * que imitan el resplandor de un tubo de luz. Funciona en todas las versiones de Android
 * (no depende de sombras por hardware).
 */
fun Modifier.neonGlow(color: Color, radius: Dp = 10.dp, intensity: Float = 1f): Modifier = drawBehind {
    val maxR = radius.toPx()
    val center = Offset(size.width / 2f, size.height / 2f)
    val base = minOf(size.width, size.height) / 2f
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = 0.45f * intensity),
            0.6f to color.copy(alpha = 0.18f * intensity),
            1f to Color.Transparent,
            center = center,
            radius = base + maxR
        ),
        radius = base + maxR,
        center = center
    )
}

/**
 * Aro de luz que gira lentamente alrededor de un avatar. El degradado recorre el aro como
 * un letrero de neón encendiéndose. [width] es el grosor del trazo principal.
 */
@Composable
fun Modifier.neonRing(colors: List<Color>, width: Dp = 3.dp, glow: Dp = 8.dp): Modifier {
    if (!LocalDynamicEffects.current) return this
    val transition = rememberInfiniteTransition(label = "neonRing")
    val angle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)),
        label = "angle"
    )
    val pulse = transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse"
    )
    val ring = if (colors.size > 1) colors + colors.first() else listOf(colors.first(), colors.first())
    return drawBehind {
        val stroke = width.toPx()
        val glowPx = glow.toPx()
        val r = minOf(size.width, size.height) / 2f + stroke / 2f + 2.dp.toPx()
        rotate(angle.value) {
            val brush = Brush.sweepGradient(ring, center = center)
            // Resplandor: trazos anchos y casi transparentes por fuera del aro.
            for (i in 3 downTo 1) {
                drawCircle(
                    brush = brush,
                    radius = r,
                    alpha = 0.12f * pulse.value * (4 - i) / 3f,
                    style = Stroke(width = stroke + glowPx * i / 1.5f)
                )
            }
            drawCircle(brush = brush, radius = r, style = Stroke(width = stroke))
        }
    }
}

/**
 * Luces de bar desenfocadas (bokeh) que flotan despacio detrás del contenido.
 * Se dibujan en la fase de pintado, así que no recomponen nada al moverse.
 */
@Composable
fun Modifier.bokehBackground(colors: List<Color>, count: Int = 7): Modifier {
    if (!LocalDynamicEffects.current) return this
    val transition = rememberInfiniteTransition(label = "bokeh")
    val t = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
        label = "t"
    )
    // Posiciones fijas por luz (pseudoaleatorias pero estables entre recomposiciones).
    val seeds = List(count) { i ->
        val h = (i * 0.61803f) % 1f
        floatArrayOf(h, (i * 0.38196f + 0.21f) % 1f, 0.55f + (i % 3) * 0.25f, i * 1.7f)
    }
    return drawBehind {
        val minSide = minOf(size.width, size.height)
        seeds.forEachIndexed { i, s ->
            val phase = (t.value * 2f * PI.toFloat()) + s[3]
            val x = size.width * s[0] + cos(phase) * minSide * 0.08f
            val y = size.height * s[1] + sin(phase * 0.8f) * minSide * 0.06f
            val radius = minSide * 0.16f * s[2]
            val color = colors[i % colors.size]
            drawCircle(
                brush = Brush.radialGradient(
                    0f to color.copy(alpha = 0.28f),
                    0.7f to color.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                    center = Offset(x, y),
                    radius = radius
                ),
                radius = radius,
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Brillo suave en la cabecera (barra superior): de vez en cuando una franja de luz cruza la barra
 * despacio, como el reflejo de un foco sobre la barra del bar, y el borde inferior respira con
 * una línea de neón muy tenue. Se pinta encima sin tapar nada (franja casi transparente).
 */
@Composable
fun Modifier.headerShine(color: Color = MaterialTheme.colorScheme.primary): Modifier {
    if (!LocalDynamicEffects.current) return this
    val transition = rememberInfiniteTransition(label = "headerShine")
    val t = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "t"
    )
    val pulse = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        label = "pulse"
    )
    return drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        // La franja cruza durante el primer 45 % del ciclo y luego descansa.
        val p = (t.value / 0.45f).coerceAtMost(1f)
        if (p < 1f) {
            val band = w * 0.35f
            val x = -band + (w + 2f * band) * Motion.Emphasized.transform(p)
            drawRect(
                Brush.linearGradient(
                    0f to Color.Transparent,
                    0.5f to color.copy(alpha = 0.12f),
                    1f to Color.Transparent,
                    start = Offset(x - band / 2f, 0f),
                    end = Offset(x + band / 2f, h)
                )
            )
        }
        val line = 1.5.dp.toPx()
        drawLine(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                0.5f to color.copy(alpha = pulse.value),
                1f to Color.Transparent
            ),
            start = Offset(0f, h - line / 2f),
            end = Offset(w, h - line / 2f),
            strokeWidth = line
        )
    }
}
