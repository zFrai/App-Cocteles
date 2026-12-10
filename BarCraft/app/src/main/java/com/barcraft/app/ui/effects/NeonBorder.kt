package com.barcraft.app.ui.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Borde de neón alrededor de cualquier forma (burbujas de chat, tarjetas...).
 * Se dibuja detrás del contenido con varios trazos cada vez más anchos y transparentes,
 * que imitan el resplandor de un tubo de luz. Póngase ANTES de `clip` para que el halo
 * pueda salir por fuera de la forma.
 *
 * [intensity] va de 0 (apagado) a 1 (encendido del todo); se lee al dibujar, así que se
 * puede animar sin recomponer.
 */
fun Modifier.neonBorder(
    color: Color,
    shape: Shape,
    width: Dp = 1.5.dp,
    glow: Dp = 6.dp,
    intensity: () -> Float = { 1f }
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val w = width.toPx()
    val g = glow.toPx()
    onDrawBehind {
        val k = intensity().coerceIn(0f, 1f)
        if (k > 0f) {
            for (i in 3 downTo 1) {
                drawOutline(
                    outline,
                    color = color,
                    alpha = 0.11f * (4 - i) * k,
                    style = Stroke(width = w * 2f + g * i / 1.5f)
                )
            }
            // El trazo es el doble de ancho porque la mitad interior la tapa el fondo de la burbuja.
            drawOutline(outline, color = color, alpha = k, style = Stroke(width = w * 2f))
        }
    }
}

/**
 * Encendido de neón: parpadea un par de veces como un letrero que arranca y se queda fijo.
 * Si [animate] es false empieza ya encendido (p. ej. mensajes antiguos al hacer scroll).
 */
@Composable
fun rememberNeonIgnition(key: Any?, animate: Boolean = true): State<Float> {
    val level = remember(key) { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(key) {
            level.animateTo(1f, keyframes {
                durationMillis = 560
                0.9f at 60
                0.15f at 130
                0.8f at 220
                0.35f at 300
                1f at 430
            })
        }
    }
    return level.asState()
}
