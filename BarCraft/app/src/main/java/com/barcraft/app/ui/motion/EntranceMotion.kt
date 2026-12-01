package com.barcraft.app.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.barcraft.app.ui.theme.LocalDynamicEffects

/**
 * Aparición escalonada: el elemento número [index] entra subiendo y encendiéndose un poco
 * después que el anterior. Se reproduce una vez, al aparecer en pantalla.
 */
@Composable
fun Modifier.staggeredEnter(index: Int): Modifier {
    if (!LocalDynamicEffects.current) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index * Motion.STAGGER).toLong())
        progress.animateTo(1f, tween(Motion.LONG, easing = Motion.Emphasized))
    }
    val rise = with(LocalDensity.current) { 18.dp.toPx() }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * rise
        val s = 0.94f + 0.06f * p
        scaleX = s
        scaleY = s
    }
}

/**
 * Número que cuenta desde cero hasta [target] al aparecer, y después sigue al valor real
 * (si cambia, cuenta desde el valor anterior).
 */
@Composable
fun animatedCount(target: Int, durationMillis: Int = 900): Int {
    val anim = remember { Animatable(0f) }
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(target) {
        anim.animateTo(target.toFloat(), tween(durationMillis, easing = Motion.Emphasized)) {
            shown = value.toInt()
        }
        shown = target
    }
    return shown
}
