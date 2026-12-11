@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.barcraft.app.ui.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import com.barcraft.app.ui.theme.LocalReduceMotion

/**
 * Transiciones entre pantallas.
 *
 * - Entre pestañas de la barra inferior: fundido rápido, para que se sienta ágil.
 * - Al abrir un detalle: la nueva pantalla entra deslizándose y la de atrás se aleja y se
 *   oscurece, como cuando bajan las luces del local. Al volver, al revés.
 */
class NavMotion(
    /** "Quitar animaciones" de Android: las pantallas cambian al instante. */
    private val reduceMotion: Boolean = false,
    private val isTopLevel: (String?) -> Boolean
) {

    /** Cambio entre dos pestañas de la barra inferior (fundido) en vez de abrir un detalle (deslizar). */
    fun isTabSwitch(fromRoute: String?, toRoute: String?): Boolean = isTopLevel(fromRoute) && isTopLevel(toRoute)

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs(): Boolean =
        isTabSwitch(initialState.destination.route, targetState.destination.route)

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduceMotion) EnterTransition.None
        else if (betweenTabs()) fadeIn(tween(Motion.SHORT, delayMillis = 60))
        else slideIntoContainer(
            AnimatedContentTransitionScope.SlideDirection.Start,
            tween(Motion.MEDIUM, easing = Motion.Emphasized)
        ) + fadeIn(tween(Motion.MEDIUM / 2))
    }

    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduceMotion) ExitTransition.None
        else if (betweenTabs()) fadeOut(tween(Motion.SHORT / 2))
        else scaleOut(tween(Motion.MEDIUM, easing = Motion.Emphasized), targetScale = 0.92f) +
            fadeOut(tween(Motion.MEDIUM), targetAlpha = 0.25f)
    }

    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduceMotion) EnterTransition.None
        else if (betweenTabs()) fadeIn(tween(Motion.SHORT, delayMillis = 60))
        else scaleIn(tween(Motion.MEDIUM, easing = Motion.Emphasized), initialScale = 0.92f) +
            fadeIn(tween(Motion.MEDIUM), initialAlpha = 0.25f)
    }

    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduceMotion) ExitTransition.None
        else if (betweenTabs()) fadeOut(tween(Motion.SHORT / 2))
        else slideOutOfContainer(
            AnimatedContentTransitionScope.SlideDirection.End,
            tween(Motion.MEDIUM, easing = Motion.Exit)
        ) + fadeOut(tween(Motion.MEDIUM, delayMillis = Motion.MEDIUM / 3))
    }
}

/** Escena de transición compartida (la da [androidx.compose.animation.SharedTransitionLayout]). */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** Animación de la pantalla actual dentro del NavHost. */
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Marca un elemento que "vuela" de una pantalla a otra (por ejemplo, la foto de un cóctel desde
 * la lista hasta su detalle). Las dos pantallas deben usar la misma [key]. Si no hay escena de
 * transición disponible (vista previa, otra pantalla), no hace nada.
 */
@Composable
fun Modifier.flyingElement(key: Any): Modifier {
    if (LocalReduceMotion.current) return this
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalNavAnimatedScope.current ?: return this
    return with(shared) {
        this@flyingElement.sharedElement(rememberSharedContentState(key), animated)
    }
}

/** Claves de elementos compartidos. */
object SharedKeys {
    fun cocktailImage(id: Long) = "cocktail-image-$id"
}
