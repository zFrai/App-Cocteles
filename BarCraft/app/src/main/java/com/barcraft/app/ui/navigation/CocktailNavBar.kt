package com.barcraft.app.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.effects.neonBorder
import com.barcraft.app.ui.theme.LocalSurfaceAlpha
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.launch
import com.barcraft.app.ui.theme.LocalDynamicEffects

/** Alto de la barra de botones (sin contar la barra de navegación del sistema). */
val CocktailNavBarHeight = 76.dp

/**
 * Barra inferior sin fondo ni borde: solo un botón redondo por pestaña, con el icono y el texto
 * centrados dentro. Va encima del cóctel ([com.barcraft.app.ui.effects.LiquidOverlay]), que es
 * lo que se ve detrás. La pestaña elegida se ilumina con un borde neón y crece un poco.
 */
@Composable
fun CocktailNavBar(
    tabs: List<TopDestination>,
    isSelected: (TopDestination) -> Boolean,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = isSelected(tab)
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val diameter = minOf(maxWidth - 6.dp, maxHeight - 8.dp, 66.dp)
                CocktailTab(
                    label = stringResource(tab.labelRes),
                    tab = tab,
                    selected = selected,
                    diameter = diameter.value,
                    onClick = { onSelect(tab) }
                )
            }
        }
    }
}

@Composable
private fun CocktailTab(label: String, tab: TopDestination, selected: Boolean, diameter: Float, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        // surfaceContainerHighest ya trae la transparencia del control de solidez.
        if (selected) scheme.primaryContainer.copy(alpha = LocalSurfaceAlpha.current)
        else scheme.surfaceContainerHighest.copy(alpha = scheme.surfaceContainerHighest.alpha * 0.88f),
        label = "tabBackground"
    )
    val content by animateColorAsState(
        if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        label = "tabContent"
    )
    val scale by animateFloatAsState(if (selected) 1.08f else 1f, label = "tabScale")
    val effects = LocalDynamicEffects.current
    // Onda: al volver a pulsar el botón en el que ya estás, salen dos aros de luz desde su círculo.
    val wave = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val waveColor = scheme.primary
    Box(
        Modifier
            .size(diameter.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val p = wave.value
                if (p < 1f) {
                    val base = size.minDimension / 2f
                    val spread = 22.dp.toPx()
                    // Segundo aro un poco por detrás del primero.
                    for (q in listOf(p, (p - 0.25f) / 0.75f)) {
                        if (q <= 0f || q >= 1f) continue
                        drawCircle(
                            color = waveColor,
                            radius = base + spread * q,
                            alpha = 0.85f * (1f - q),
                            style = Stroke(width = (1.dp + 3.dp * (1f - q)).toPx())
                        )
                    }
                }
            }
            .neonBorder(scheme.primary, CircleShape, width = 1.dp, glow = 5.dp, intensity = { if (selected && effects) 1f else 0f })
            .clip(CircleShape)
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = {
                if (selected && effects) scope.launch {
                    wave.snapTo(0f)
                    wave.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
                }
                onClick()
            }),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                if (selected) tab.selectedIcon else tab.icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(22.dp)
            )
            FitText(
                label,
                color = content,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                minFontSize = 7.sp,
                modifier = Modifier.padding(horizontal = 5.dp)
            )
        }
    }
}
