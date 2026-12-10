package com.barcraft.app.ui.motion

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalView
import com.barcraft.app.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Velocidad máxima del disco: 4 vueltas por segundo. */
internal const val DISC_MAX_SPEED = 1440f

/**
 * Velocidad de giro (grados por segundo) al soltar el disco, a partir de la velocidad horizontal
 * del dedo ([dragVelocityX], px/s) y el radio del disco ([radiusPx]). Hacia la derecha = sentido
 * horario (positivo); hacia la izquierda = antihorario.
 */
internal fun discSpinSpeed(dragVelocityX: Float, radiusPx: Float): Float {
    if (radiusPx <= 0f) return 0f
    return (dragVelocityX / radiusPx * 180f / PI.toFloat()).coerceIn(-DISC_MAX_SPEED, DISC_MAX_SPEED)
}

/**
 * Ángulo en el que se queda quieto el disco: la siguiente vuelta completa en el sentido en que
 * giraba, para que la foto acabe siempre derecha y sin dar marcha atrás.
 */
internal fun discRestAngle(angle: Float, direction: Float): Float = when {
    direction > 0f -> ceil(angle / 360f) * 360f
    direction < 0f -> floor(angle / 360f) * 360f
    else -> Math.round(angle / 360f) * 360f
}

/**
 * Disco giratorio (#204): al arrastrar la foto de perfil hacia la derecha o la izquierda gira
 * como un vinilo en ese sentido. Mientras se arrastra sigue al dedo; al soltarla sigue girando
 * con la fuerza del gesto, frena poco a poco y se para con la foto derecha. Mientras gira se ven
 * los surcos y el brillo de un disco, y vibra un poco con cada vuelta completa.
 *
 * Solo responde a gestos horizontales: el desplazamiento vertical de la pantalla sigue igual, y
 * un toque normal (cambiar la foto) también. Con "Quitar animaciones" de Android no hace nada.
 */
@Composable
fun Modifier.discSpin(): Modifier {
    if (LocalReduceMotion.current) return this
    val view = LocalView.current
    val angle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // Vuelta en la que estaba la última vibración, para vibrar una vez por vuelta completa.
    val lastTurn = remember { IntArray(1) }
    val dragging = remember { mutableStateOf(false) }

    fun tickOnFullTurn(value: Float) {
        val turn = floor(value / 360f).toInt()
        if (turn != lastTurn[0]) {
            lastTurn[0] = turn
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    return this
        .pointerInput(Unit) {
            val tracker = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = {
                    dragging.value = true
                    tracker.resetTracking()
                    scope.launch { angle.stop() }
                },
                onHorizontalDrag = { change, dx ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    // Arrastrar la longitud del radio = girar un radián.
                    val radius = size.width / 2f
                    val next = angle.value + dx / radius * 180f / PI.toFloat()
                    scope.launch { angle.snapTo(next) }
                    tickOnFullTurn(next)
                },
                onDragEnd = {
                    dragging.value = false
                    val speed = discSpinSpeed(tracker.calculateVelocity().x, size.width / 2f)
                    scope.launch {
                        // Sigue girando con la inercia y frena como un plato que se apaga.
                        angle.animateDecay(speed, exponentialDecay(frictionMultiplier = 0.7f)) {
                            tickOnFullTurn(value)
                        }
                        val direction = if (speed != 0f) speed else angle.value
                        angle.animateTo(
                            discRestAngle(angle.value, direction),
                            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)
                        )
                        // Vuelve a 0 sin que se note (misma posición) para no acumular vueltas.
                        angle.snapTo(0f)
                        lastTurn[0] = 0
                    }
                },
                onDragCancel = {
                    dragging.value = false
                    scope.launch { angle.animateTo(discRestAngle(angle.value, 0f)); angle.snapTo(0f); lastTurn[0] = 0 }
                }
            )
        }
        .drawWithContent {
            drawContent()
            // Surcos y brillo del vinilo: se encienden con la velocidad y no giran (así parece
            // que gira el disco bajo la luz).
            val spin = (abs(angle.velocity) / 720f).coerceIn(0f, 1f)
            val show = maxOf(spin, if (dragging.value) 0.6f else 0f)
            if (show <= 0.01f) return@drawWithContent
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // Surcos concéntricos.
            var groove = r * 0.38f
            while (groove < r * 0.97f) {
                drawCircle(Color.Black, radius = groove, center = c, alpha = 0.22f * show, style = Stroke(width = 1f))
                groove += r * 0.07f
            }
            // Brillo en dos cuñas opuestas, como la luz sobre un vinilo.
            drawCircle(
                Brush.sweepGradient(
                    0f to Color.Transparent,
                    0.08f to Color.White.copy(alpha = 0.35f * show),
                    0.16f to Color.Transparent,
                    0.5f to Color.Transparent,
                    0.58f to Color.White.copy(alpha = 0.25f * show),
                    0.66f to Color.Transparent,
                    1f to Color.Transparent,
                    center = c
                ),
                radius = r,
                center = c
            )
            // Etiqueta central con su agujero.
            drawCircle(Color.Black, radius = r * 0.2f, center = c, alpha = 0.25f * show, style = Stroke(width = 2f))
            drawCircle(Color.Black, radius = r * 0.05f, center = c, alpha = 0.6f * show)
        }
        .graphicsLayer { rotationZ = angle.value }
}
