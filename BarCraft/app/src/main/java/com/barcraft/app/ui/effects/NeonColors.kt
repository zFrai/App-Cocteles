package com.barcraft.app.ui.effects

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Color propio de cada usuario. Sale del nombre, igual que el círculo del avatar, así una persona
 * tiene siempre el mismo color en su avatar, en sus mensajes y en su perfil.
 */
private val AvatarPalette = listOf(
    Color(0xFFE9C46A), Color(0xFF8ED3C0), Color(0xFFD3BBF5), Color(0xFFFFB59A),
    Color(0xFF9ECAFF), Color(0xFFF4A3C0), Color(0xFFB5D98A)
)

/** Versión neón (saturada y brillante) de cada color, para fondos oscuros. */
private val NeonOnDark = listOf(
    Color(0xFFFFD23F), Color(0xFF2EFFD0), Color(0xFFC77DFF), Color(0xFFFF7A45),
    Color(0xFF4DA6FF), Color(0xFFFF4FA3), Color(0xFF9CFF3D)
)

/** Versión neón más profunda, para que se vea sobre fondos claros. */
private val NeonOnLight = listOf(
    Color(0xFFC79100), Color(0xFF00A383), Color(0xFF8A2BE2), Color(0xFFE0531B),
    Color(0xFF1E6FE0), Color(0xFFE01F7A), Color(0xFF4C9A00)
)

private fun indexFor(name: String): Int = (name.hashCode() and Int.MAX_VALUE) % AvatarPalette.size

/** Color de fondo del avatar con iniciales. */
fun avatarColorFor(name: String): Color = AvatarPalette[indexFor(name)]

/** Color neón del usuario según el fondo sea oscuro o claro. */
fun neonColorFor(name: String, dark: Boolean): Color =
    (if (dark) NeonOnDark else NeonOnLight)[indexFor(name)]

/** true si el tema elegido es oscuro (se mira el fondo, así vale para todos los temas). */
@Composable
@ReadOnlyComposable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Color neón del usuario con el tema actual. */
@Composable
@ReadOnlyComposable
fun userNeon(name: String): Color = neonColorFor(name, isDarkTheme())
