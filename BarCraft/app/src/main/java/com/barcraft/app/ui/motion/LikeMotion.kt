package com.barcraft.app.ui.motion

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.theme.LocalReduceMotion
import kotlin.math.cos
import kotlin.math.sin

/**
 * Corazón de like / favorito con animación:
 * - Al encenderse: se encoge, rebota con un "pop", se ilumina en neón, suelta chispas y vibra.
 * - Al apagarse: solo se desvanece suavemente, sin fiesta.
 *
 * Va dentro del botón que ya existía (IconButton, TextButton...), que sigue gestionando el toque.
 */
@Composable
fun AnimatedLikeIcon(
    liked: Boolean,
    contentDescription: String?,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    val view = LocalView.current
    val reduceMotion = LocalReduceMotion.current
    val scale = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) } // 1 = sin chispas visibles
    // El estado con el que se abre la pantalla no se celebra: solo los cambios posteriores.
    val lastSeen = remember { MutableValue(liked) }

    LaunchedEffect(liked) {
        if (liked == lastSeen.value) return@LaunchedEffect
        lastSeen.value = liked
        if (reduceMotion) {
            // "Quitar animaciones": solo cambia el icono (y vibra al encenderse).
            if (liked) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            return@LaunchedEffect
        }
        if (liked) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            launch {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            }
            scale.animateTo(
                1f,
                keyframes {
                    durationMillis = 420
                    0.7f at 90 using FastOutSlowInEasing
                    1.3f at 220 using FastOutSlowInEasing
                    0.95f at 330
                    1f at 420
                }
            )
        } else {
            scale.snapTo(0.85f)
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    val glow by animateFloatAsState(
        if (liked) 1f else 0f,
        if (reduceMotion) snap() else tween(Motion.MEDIUM),
        label = "likeGlow"
    )
    val tint = lerp(inactiveColor, activeColor, glow)

    Box(
        modifier
            .size(size)
            .drawWithContent {
                drawContent()
                val p = burst.value
                if (p < 1f) {
                    // Chispas: 8 puntos que salen en círculo y se apagan.
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val maxDist = this.size.minDimension * 0.85f
                    val dist = this.size.minDimension * 0.35f + maxDist * p * 0.6f
                    val dot = this.size.minDimension * 0.09f * (1f - p)
                    for (i in 0 until 8) {
                        val a = (i * 45f + 22.5f) * (Math.PI / 180f).toFloat()
                        val color = if (i % 2 == 0) activeColor else lerp(activeColor, Color.White, 0.5f)
                        drawCircle(
                            color = color,
                            radius = dot,
                            center = Offset(center.x + cos(a) * dist, center.y + sin(a) * dist),
                            alpha = 1f - p
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(size)
                .then(if (glow > 0.01f) Modifier.neonGlow(activeColor, radius = size / 3, intensity = glow) else Modifier)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
        )
    }
}

/** Contador que rueda hacia arriba al subir y hacia abajo al bajar. */
@Composable
fun RollingCounter(value: Int, modifier: Modifier = Modifier) {
    if (LocalReduceMotion.current) {
        Box(modifier) { FitText("$value") }
        return
    }
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(tween(Motion.SHORT)) { h -> if (up) h else -h } + fadeIn(tween(Motion.SHORT)))
                .togetherWith(slideOutVertically(tween(Motion.SHORT)) { h -> if (up) -h else h } + fadeOut(tween(Motion.SHORT)))
        },
        modifier = modifier,
        label = "rollingCounter"
    ) { n -> FitText("$n") }
}

/** Caja mutable sencilla que no provoca recomposición al cambiar. */
private class MutableValue<T>(var value: T)
