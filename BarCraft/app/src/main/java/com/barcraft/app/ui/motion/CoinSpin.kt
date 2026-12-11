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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import com.barcraft.app.ui.effects.LocalLiquidState
import com.barcraft.app.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Velocidad máxima de la moneda: 4 vueltas por segundo. */
internal const val COIN_MAX_SPEED = 1440f

/** A partir de esta velocidad (grados/s) la moneda levanta ondas en el líquido plano. */
private const val COIN_RIPPLE_SPEED = 180f

/**
 * Velocidad de giro (grados por segundo) al soltar la moneda, a partir de la velocidad horizontal
 * del dedo ([dragVelocityX], px/s) y el radio de la foto ([radiusPx]). Hacia la derecha es
 * positivo y hacia la izquierda negativo.
 */
internal fun coinSpinSpeed(dragVelocityX: Float, radiusPx: Float): Float {
    if (radiusPx <= 0f) return 0f
    return (dragVelocityX / radiusPx * 180f / PI.toFloat()).coerceIn(-COIN_MAX_SPEED, COIN_MAX_SPEED)
}

/**
 * Ángulo en el que se queda quieta la moneda: la siguiente vuelta completa en el sentido en que
 * giraba, para que acabe siempre de cara (con la foto) y sin dar marcha atrás.
 */
internal fun coinRestAngle(angle: Float, direction: Float): Float = when {
    direction > 0f -> ceil(angle / 360f) * 360f
    direction < 0f -> floor(angle / 360f) * 360f
    else -> Math.round(angle / 360f) * 360f
}

/**
 * Moneda giratoria (#204): al arrastrar la foto de perfil hacia la derecha o la izquierda gira
 * sobre su eje vertical, como una moneda que haces girar sobre la mesa, en ese sentido. Mientras
 * se arrastra sigue al dedo; al soltarla sigue girando con la fuerza del gesto, frena poco a poco
 * y se para de cara. Al pasar de canto se ve el brillo metálico, por detrás se ve el reverso
 * dorado, y vibra un poco con cada vuelta.
 *
 * Easter egg: con el móvil tumbado (líquido plano a pantalla completa) la moneda girando levanta
 * ondas en el líquido desde donde está la foto.
 *
 * Solo responde a gestos horizontales: el desplazamiento vertical y el toque para cambiar la foto
 * siguen igual. Con "Quitar animaciones" de Android no hace nada.
 */
@Composable
fun Modifier.coinSpin(): Modifier {
    if (LocalReduceMotion.current) return this
    val view = LocalView.current
    val liquid = LocalLiquidState.current
    val angle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // Vuelta en la que estaba la última vibración, para vibrar una vez por vuelta completa.
    val lastTurn = remember { IntArray(1) }
    val dragging = remember { mutableStateOf(false) }
    // Centro de la foto en la ventana, para que las ondas salgan de ahí.
    val centerInWindow = remember { floatArrayOf(0f, 0f) }

    fun onTurn(value: Float, speed: Float) {
        val turn = floor(value / 360f).toInt()
        if (turn != lastTurn[0]) {
            lastTurn[0] = turn
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        if (liquid != null && abs(speed) > COIN_RIPPLE_SPEED) {
            liquid.rippleFrom(centerInWindow[0], centerInWindow[1], (abs(speed) / COIN_MAX_SPEED).coerceIn(0.2f, 1f))
        }
    }

    fun settle(direction: Float) = scope.launch {
        angle.animateTo(
            coinRestAngle(angle.value, direction),
            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)
        )
        // Vuelve a 0 sin que se note (misma posición) para no acumular vueltas.
        angle.snapTo(0f)
        lastTurn[0] = 0
    }

    return this
        .onGloballyPositioned {
            val p = it.positionInWindow()
            centerInWindow[0] = p.x + it.size.width / 2f
            centerInWindow[1] = p.y + it.size.height / 2f
        }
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
                    val next = angle.value + dx / (size.width / 2f) * 180f / PI.toFloat()
                    scope.launch { angle.snapTo(next) }
                    onTurn(next, coinSpinSpeed(tracker.calculateVelocity().x, size.width / 2f))
                },
                onDragEnd = {
                    dragging.value = false
                    val speed = coinSpinSpeed(tracker.calculateVelocity().x, size.width / 2f)
                    scope.launch {
                        // Sigue girando con la inercia y frena como una moneda que se apaga.
                        angle.animateDecay(speed, exponentialDecay(frictionMultiplier = 0.7f)) {
                            onTurn(value, velocity)
                        }
                        settle(if (speed != 0f) speed else angle.value)
                    }
                },
                onDragCancel = {
                    dragging.value = false
                    settle(0f)
                }
            )
        }
        .drawWithContent {
            drawContent()
            val a = angle.value * PI.toFloat() / 180f
            val facing = cos(a) // 1 = de cara, 0 = de canto, -1 = de espaldas
            val edge = abs(sin(a))
            val active = dragging.value || angle.isRunning
            if (!active && edge < 0.01f) return@drawWithContent
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // Reverso de la moneda: dorado cuando se ve por detrás.
            if (facing < 0f) {
                drawCircle(
                    Brush.radialGradient(
                        0f to Color(0xFFFFE08A),
                        0.7f to Color(0xFFD4A537),
                        1f to Color(0xFF8C6514),
                        center = c - Offset(r * 0.3f, r * 0.3f),
                        radius = r * 1.4f
                    ),
                    radius = r,
                    center = c,
                    alpha = (-facing * 1.6f).coerceAtMost(0.9f)
                )
                drawCircle(Color(0xFF8C6514), radius = r * 0.78f, center = c, alpha = -facing * 0.6f, style = Stroke(width = 2f))
            }
            // Brillo metálico que cruza la cara al acercarse al canto.
            drawCircle(
                Brush.linearGradient(
                    0f to Color.Transparent,
                    0.45f to Color.White.copy(alpha = 0.55f * edge),
                    0.55f to Color.White.copy(alpha = 0.55f * edge),
                    1f to Color.Transparent,
                    start = Offset(c.x - r, c.y - r),
                    end = Offset(c.x + r, c.y + r)
                ),
                radius = r,
                center = c
            )
            // Canto de la moneda.
            drawCircle(Color(0xFFD4A537), radius = r - 1.5f, center = c, alpha = 0.5f + 0.5f * edge, style = Stroke(width = 3f))
        }
        .graphicsLayer {
            rotationY = angle.value
            // Cámara lejos para que el giro tenga perspectiva suave y no se deforme.
            cameraDistance = 12f * density
        }
}
