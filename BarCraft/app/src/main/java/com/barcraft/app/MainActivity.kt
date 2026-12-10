package com.barcraft.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barcraft.app.ui.navigation.BarCraftRoot
import com.barcraft.app.ui.theme.BarCraftTheme
import com.barcraft.app.utils.IncomingShare
import com.barcraft.app.notifications.NotificationRoute

/** FragmentActivity (subclase de ComponentActivity) porque el diálogo de huella lo necesita. */
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as BarCraftApplication).container
        // Compartir una URL o una foto con BarCraft abre un cóctel nuevo con esa imagen.
        if (savedInstanceState == null) IncomingShare.offer(intent)
        // Al tocar una notificación se abre su chat, perfil o publicación (#115).
        NotificationRoute.offer(intent)

        setContent {
            val theme by container.settings.theme.collectAsStateWithLifecycle()
            val solidity by container.settings.solidity.collectAsStateWithLifecycle()
            val solidityOn by container.settings.solidityEnabled.collectAsStateWithLifecycle()

            // Iconos de la barra de estado legibles en temas claros y oscuros.
            DisposableEffect(theme) {
                val style = if (theme.isLight) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            // Con Solidez apagada todo es sólido, como antes de existir el control.
            BarCraftTheme(theme, if (solidityOn) solidity else 1f) {
                BarCraftRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        IncomingShare.offer(intent)
        NotificationRoute.offer(intent)
    }
}
