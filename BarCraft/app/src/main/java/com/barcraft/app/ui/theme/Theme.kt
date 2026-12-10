package com.barcraft.app.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.barcraft.app.R
import com.barcraft.app.utils.Txt

/**
 * Temas visuales que cualquier usuario puede elegir en Perfil.
 * [DIA] es la versión clara de [NOCHE].
 */
enum class AppTheme(@StringRes val labelRes: Int, @StringRes val descriptionRes: Int, val emoji: String, val isLight: Boolean) {
    DIA(R.string.theme_dia, R.string.theme_dia_desc, "🌅", true),
    DELUXE(R.string.theme_deluxe, R.string.theme_deluxe_desc, "🥃", false),
    CHAMPAN(R.string.theme_champan, R.string.theme_champan_desc, "🍾", true),
    VOLCAN(R.string.theme_volcan, R.string.theme_volcan_desc, "🌋", false),
    TERRACOTA(R.string.theme_terracota, R.string.theme_terracota_desc, "🏺", true),
    ABISAL(R.string.theme_abisal, R.string.theme_abisal_desc, "🌊", false),
    LAGUNA(R.string.theme_laguna, R.string.theme_laguna_desc, "🏝️", true),
    CIELO(R.string.theme_cielo, R.string.theme_cielo_desc, "☀️", true),
    TORMENTA(R.string.theme_tormenta, R.string.theme_tormenta_desc, "⛈️", false),
    ABSENTA(R.string.theme_absenta, R.string.theme_absenta_desc, "🌿", false),
    MENTA(R.string.theme_menta, R.string.theme_menta_desc, "🍃", true),
    GRANADINA(R.string.theme_granadina, R.string.theme_granadina_desc, "🍒", false),
    FRESA(R.string.theme_fresa, R.string.theme_fresa_desc, "🍓", true),
    MEDIANOCHE(R.string.theme_medianoche, R.string.theme_medianoche_desc, "🌙", false),
    LAVANDA(R.string.theme_lavanda, R.string.theme_lavanda_desc, "💜", true),
    NEGRONI(R.string.theme_negroni, R.string.theme_negroni_desc, "🍊", false),
    SPRITZ(R.string.theme_spritz, R.string.theme_spritz_desc, "🥂", true),
    ESPRESSO(R.string.theme_espresso, R.string.theme_espresso_desc, "☕", false),
    CREMA(R.string.theme_crema, R.string.theme_crema_desc, "🥛", true),
    NOCHE(R.string.theme_noche, R.string.theme_noche_desc, "🪩", false);

    /** Nombre visible (sale de strings.xml). */
    val label: String get() = Txt.get(labelRes)
    val description: String get() = Txt.get(descriptionRes)

    val colorScheme: ColorScheme
        get() = when (this) {
            DIA -> DiaScheme
            DELUXE -> DeluxeScheme
            CHAMPAN -> ChampanScheme
            VOLCAN -> VolcanScheme
            TERRACOTA -> TerracotaScheme
            ABISAL -> AbisalScheme
            LAGUNA -> LagunaScheme
            CIELO -> CieloScheme
            TORMENTA -> TormentaScheme
            ABSENTA -> AbsentaScheme
            MENTA -> MentaScheme
            GRANADINA -> GranadinaScheme
            FRESA -> FresaScheme
            MEDIANOCHE -> MedianocheScheme
            LAVANDA -> LavandaScheme
            NEGRONI -> NegroniScheme
            SPRITZ -> SpritzScheme
            ESPRESSO -> EspressoScheme
            CREMA -> CremaScheme
            NOCHE -> NocheScheme
        }
}

/** Fichas del selector: cada una junta la versión oscura y la clara (si la hay) de un mismo tema. */
enum class ThemePair(val dark: AppTheme, val light: AppTheme?) {
    // Primera de la lista: Noche y su versión clara, Día.
    NOCHE(AppTheme.NOCHE, AppTheme.DIA),
    DELUXE(AppTheme.DELUXE, AppTheme.CHAMPAN),
    VOLCAN(AppTheme.VOLCAN, AppTheme.TERRACOTA),
    ABISAL(AppTheme.ABISAL, AppTheme.LAGUNA),
    CIELO(AppTheme.TORMENTA, AppTheme.CIELO),
    ABSENTA(AppTheme.ABSENTA, AppTheme.MENTA),
    GRANADINA(AppTheme.GRANADINA, AppTheme.FRESA),
    MEDIANOCHE(AppTheme.MEDIANOCHE, AppTheme.LAVANDA),
    NEGRONI(AppTheme.NEGRONI, AppTheme.SPRITZ),
    ESPRESSO(AppTheme.ESPRESSO, AppTheme.CREMA);

    operator fun contains(theme: AppTheme): Boolean = theme == dark || theme == light

    companion object {
        /** Ficha del tema. */
        fun of(theme: AppTheme): ThemePair = entries.first { theme in it }
    }
}

private val BarCraftShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/** Opacidad mínima de las superficies con el control de solidez del todo a la izquierda. */
const val MIN_SURFACE_ALPHA = 0.3f

/**
 * Opacidad de las superficies (0 = lo más transparente, 1 = sólido), tal como la guarda el
 * control de "Solidez" de los temas. Pasa de la posición del control a un alfa real.
 */
fun surfaceAlphaFor(solidity: Float): Float =
    MIN_SURFACE_ALPHA + (1f - MIN_SURFACE_ALPHA) * solidity.coerceIn(0f, 1f)

/**
 * Alfa de las superficies que no salen del ColorScheme (burbujas del chat, botones de la barra,
 * cócteles de fondo). 1 = sólido.
 */
val LocalSurfaceAlpha = compositionLocalOf { 1f }

/**
 * Animaciones decorativas (chispazos, neón, líquido, onda de la barra...). Comensales e invitados
 * las tienen siempre; Barman y Admin solo si activan "Perfil dinámico" en Tema del perfil.
 * Se decide en [com.barcraft.app.ui.navigation.BarCraftRoot] con [dynamicEffectsFor].
 */
val LocalDynamicEffects = compositionLocalOf { true }

/**
 * El ajuste de Android "Quitar animaciones" (Opciones de desarrollador o Accesibilidad, escala de
 * animación 0) está activo. Con él no hay efectos ni transiciones: todo cambia al instante (#124).
 * Se lee en [com.barcraft.app.ui.navigation.BarCraftRoot] con
 * [com.barcraft.app.ui.motion.rememberSystemAnimationsOff].
 */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * Cóctel líquido (barra, gotas y fondo de los chats). Hace falta [LocalDynamicEffects] y además
 * tener encendido el interruptor de Solidez: apagarlo quita el líquido para que el móvil no se
 * caliente ni gaste batería.
 */
val LocalLiquidEnabled = compositionLocalOf { true }

/**
 * Tarjetas, listas y fichas se vuelven translúcidas. Se quedan sólidos el fondo, `surface`
 * (barras superiores), `surfaceContainerHigh` (diálogos) y `surfaceContainerLow` (hojas
 * inferiores), para que los diálogos y menús se sigan leyendo bien.
 */
internal fun ColorScheme.withSurfaceAlpha(alpha: Float): ColorScheme {
    if (alpha >= 1f) return this
    return copy(
        surfaceVariant = surfaceVariant.copy(alpha = alpha),
        surfaceContainerLowest = surfaceContainerLowest.copy(alpha = alpha),
        surfaceContainer = surfaceContainer.copy(alpha = alpha),
        surfaceContainerHighest = surfaceContainerHighest.copy(alpha = alpha)
    )
}

/** Fondo sólido para menús desplegables aunque las superficies estén translúcidas. */
val ColorScheme.solidMenuColor: Color get() = surfaceContainer.compositeOver(surface)

/** [solidity]: posición del control de solidez, de 0 (transparente) a 1 (sólido). */
@Composable
fun BarCraftTheme(theme: AppTheme = AppTheme.DELUXE, solidity: Float = 1f, content: @Composable () -> Unit) {
    val alpha = surfaceAlphaFor(solidity)
    CompositionLocalProvider(LocalSurfaceAlpha provides alpha) {
        MaterialTheme(
            colorScheme = theme.colorScheme.withSurfaceAlpha(alpha),
            typography = BarCraftTypography,
            shapes = BarCraftShapes,
            content = content
        )
    }
}
