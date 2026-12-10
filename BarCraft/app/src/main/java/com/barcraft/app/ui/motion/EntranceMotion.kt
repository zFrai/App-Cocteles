package com.barcraft.app.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.barcraft.app.ui.theme.LocalDynamicEffects
import com.barcraft.app.ui.theme.LocalReduceMotion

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
 * Entrada de una tarjeta de lista (Comunidad, recetas compartidas): sube, crece un poco y se
 * enciende. Las primeras tarjetas entran escalonadas; las que aparecen al desplazarse entran sin
 * esperar. Cada tarjeta lo hace una sola vez: al volver a ella con el scroll ya está quieta.
 */
@Composable
fun Modifier.cardEnter(index: Int): Modifier {
    if (!LocalDynamicEffects.current) return this
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (played) return@LaunchedEffect
        if (index < 8) delay((index * Motion.STAGGER).toLong())
        progress.animateTo(1f, tween(Motion.LONG, easing = Motion.Emphasized))
        played = true
    }
    val rise = with(LocalDensity.current) { 28.dp.toPx() }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * rise
        val s = 0.92f + 0.08f * p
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
    if (LocalReduceMotion.current) return target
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
