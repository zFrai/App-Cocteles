package com.barcraft.app.ui.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random
import com.barcraft.app.ui.theme.LocalDynamicEffects

/**
 * Nombre que "destella" al entrar en un perfil: el neón se enciende con un par de parpadeos,
 * un brillo recorre las letras de izquierda a derecha y al final queda un halo suave
 * del color del usuario.
 */
@Composable
fun NeonFlashText(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier
) {
    // Sin animaciones (Barman/Admin sin "Perfil dinámico"): el nombre tal cual.
    if (!LocalDynamicEffects.current) {
        Text(text, style = style, modifier = modifier)
        return
    }
    val glow = remember(text) { Animatable(0f) }
    val sweep = remember(text) { Animatable(-0.4f) }
    LaunchedEffect(text) {
        glow.animateTo(1f, keyframes {
            durationMillis = 620
            1f at 70
            0.15f at 140
            0.9f at 230
            0.3f at 300
            1f at 440
        })
        launch { sweep.animateTo(1.4f, tween(900, easing = FastOutSlowInEasing)) }
        glow.animateTo(0.7f, tween(1100, delayMillis = 300))
        // Después, como un letrero de neón de verdad: cada pocos segundos chisporrotea y le pasa un brillo.
        var round = 0
        while (true) {
            delay(Random.nextLong(3_500, 7_000))
            if (round++ % 2 == 0) {
                sweep.snapTo(-0.4f)
                launch { sweep.animateTo(1.4f, tween(900, easing = FastOutSlowInEasing)) }
            }
            glow.animateTo(0.7f, keyframes {
                durationMillis = 420
                1f at 50
                0.2f at 110
                0.95f at 190
                0.35f at 250
                1f at 330
            })
        }
    }

    val dark = isDarkTheme()
    val base = style.color.orIfUnspecified { MaterialTheme.colorScheme.onSurface }
    val shine = if (dark) Color.White else lerp(color, Color.White, 0.55f)
    val g = glow.value
    Text(
        text,
        style = style.copy(
            color = lerp(base, color, (0.75f * g).coerceAtMost(0.75f)),
            shadow = Shadow(color = color.copy(alpha = g.coerceIn(0f, 1f)), offset = Offset.Zero, blurRadius = 36f * g)
        ),
        modifier = modifier
            // Capa aparte: así el brillo solo se pinta encima de las letras (SrcAtop).
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val p = sweep.value
                if (p > -0.4f && p < 1.4f) {
                    val x = size.width * p
                    val band = size.width * 0.25f + 24f
                    drawRect(
                        brush = Brush.linearGradient(
                            0f to Color.Transparent,
                            0.5f to shine.copy(alpha = 0.95f),
                            1f to Color.Transparent,
                            start = Offset(x - band, 0f),
                            end = Offset(x + band, size.height)
                        ),
                        blendMode = BlendMode.SrcAtop
                    )
                }
            }
    )
}

private inline fun Color.orIfUnspecified(block: () -> Color): Color = if (this != Color.Unspecified) this else block()
