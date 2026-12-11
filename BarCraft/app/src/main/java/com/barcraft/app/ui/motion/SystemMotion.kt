package com.barcraft.app.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * true si en Android está puesto "Quitar animaciones" (escala de duración de animaciones a 0).
 * Se vuelve a mirar cada vez que la app vuelve a primer plano, por si la persona lo cambió
 * en Ajustes mientras tanto.
 */
@Composable
fun rememberSystemAnimationsOff(): Boolean {
    val context = LocalContext.current
    var off by remember { mutableStateOf(systemAnimationsOff(context)) }
    LifecycleResumeEffect(context) {
        off = systemAnimationsOff(context)
        onPauseOrDispose { }
    }
    return off
}

private fun systemAnimationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
