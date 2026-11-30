package com.barcraft.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Ancho a partir del cual se ven dos paneles (#67): el mismo corte que la clase de ventana
 * "Expanded" de Material 3 (840 dp), que cumplen las tablets en horizontal y las grandes en vertical.
 */
const val TWO_PANE_MIN_WIDTH_DP = 840

/** ¿La ventana es lo bastante ancha para lista y detalle lado a lado? */
fun isTwoPaneWidth(widthDp: Int): Boolean = widthDp >= TWO_PANE_MIN_WIDTH_DP

@Composable
fun rememberTwoPane(): Boolean = isTwoPaneWidth(LocalConfiguration.current.screenWidthDp)
