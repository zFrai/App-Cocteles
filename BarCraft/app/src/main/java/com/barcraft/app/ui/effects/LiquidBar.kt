package com.barcraft.app.ui.effects

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Gota que queda en la pantalla al agitar el móvil. Posición en fracción de pantalla (0..1). */
@Immutable
class LiquidDrop(val x: Float, val y: Float, val radiusDp: Float, val seed: Int, val born: Long)

private const val DROP_LIFE_MS = 2600L

/**
 * Estado del líquido de la barra inferior: inclinación (con un muelle, para que "chapotee"
 * al moverse), energía del oleaje y gotas salpicadas. Lo alimenta el acelerómetro.
 */
@Stable
class LiquidState {
    /** Inclinación actual de la superficie: -1 (sube a la derecha) .. 1 (sube a la izquierda). */
    var tilt by mutableFloatStateOf(0f)
        private set

    /** Energía del oleaje, 0 (en calma) .. 1 (recién agitado). */
    var slosh by mutableFloatStateOf(0f)
        private set

    /** Fase de las olas y burbujas (avanza más rápido cuanto más agitado). */
    var phase by mutableFloatStateOf(0f)
        private set

    /** Reloj de las gotas (ms desde el arranque). */
    var clock by mutableLongStateOf(0L)
        private set

    val drops = mutableStateListOf<LiquidDrop>()

    /** Si es false (no se ve la barra) no se salpican gotas nuevas. */
    var dropsEnabled = true

    internal var targetTilt = 0f
    private var velocity = 0f
    private var lastShake = -100_000L
    private var lastSplash = -100_000L

    internal val isCalm: Boolean
        get() = abs(velocity) < 0.01f && abs(targetTilt - tilt) < 0.01f && slosh < 0.02f && drops.isEmpty()

    /** Llamado con cada sacudida fuerte detectada. [strength] en m/s² por encima de la gravedad. */
    internal fun onShake(strength: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastShake < 120) return
        lastShake = now
        val push = (strength / 20f).coerceIn(0.3f, 1.5f)
        velocity += if (Random.nextBoolean()) 4f * push else -4f * push
        slosh = (slosh + 0.45f * push).coerceAtMost(1f)
        if (dropsEnabled && now - lastSplash > 650) {
            lastSplash = now
            repeat(Random.nextInt(6, 13)) {
                drops += LiquidDrop(
                    x = Random.nextFloat() * 0.92f + 0.04f,
                    y = Random.nextFloat() * 0.8f + 0.05f,
                    radiusDp = 5f + Random.nextFloat() * 13f,
                    seed = Random.nextInt(),
                    born = now
                )
            }
        }
    }

    /** Un paso de la física. [dt] en segundos. */
    internal fun step(dt: Float) {
        // Muelle poco amortiguado: la superficie se pasa un poco y vuelve, como un líquido.
        val accel = (targetTilt - tilt) * 38f - velocity * 5f
        velocity += accel * dt
        tilt = (tilt + velocity * dt).coerceIn(-1.4f, 1.4f)
        slosh = (slosh * exp(-dt * 1.1f) + abs(velocity) * 0.015f).coerceIn(0f, 1f)
        phase = (phase + dt * (1.1f + slosh * 7f)) % 1000f
        val now = SystemClock.uptimeMillis()
        clock = now
        if (drops.isNotEmpty()) {
            val dead = drops.filter { now - it.born > DROP_LIFE_MS }
            if (dead.isNotEmpty()) drops.removeAll(dead)
        }
    }
}

/**
 * Crea el estado del líquido y lo conecta al acelerómetro mientras la app está en primer plano
 * y [enabled] es true. Si el móvil no tiene acelerómetro, el líquido se queda quieto con olas suaves.
 */
@Composable
fun rememberLiquidState(enabled: Boolean = true): LiquidState {
    val context = LocalContext.current
    val state = remember { LiquidState() }
    state.dropsEnabled = enabled

    LifecycleResumeEffect(state, enabled) {
        val manager = if (enabled) context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager else null
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private val gravity = FloatArray(3)
            private var ready = false

            override fun onSensorChanged(event: SensorEvent) {
                val v = event.values
                if (!ready) {
                    v.copyInto(gravity, endIndex = 3)
                    ready = true
                }
                // Filtro paso bajo: separa la gravedad (inclinación) de los golpes (sacudidas).
                for (i in 0..2) gravity[i] = gravity[i] * 0.85f + v[i] * 0.15f
                state.targetTilt = (gravity[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                val lx = v[0] - gravity[0]
                val ly = v[1] - gravity[1]
                val lz = v[2] - gravity[2]
                val linear = sqrt(lx * lx + ly * ly + lz * lz)
                if (linear > 13f) state.onShake(linear)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onPauseOrDispose { manager?.unregisterListener(listener) }
    }

    LaunchedEffect(state) {
        var last = 0L
        while (true) {
            val frame = withFrameNanos { it }
            val dt = if (last == 0L) 0.016f else ((frame - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = frame
            state.step(dt)
            // En calma basta con ~20 fotogramas por segundo para las olas lentas: ahorra batería.
            if (state.isCalm) delay(40)
        }
    }
    return state
}

/** Colores del cóctel según el tema: más intensos y brillantes en oscuro, más suaves en claro. */
@Immutable
class CocktailColors(
    val glass: Color,
    val top: Color,
    val bottom: Color,
    val foam: Color,
    val rim: Color
)

@Composable
fun cocktailColors(): CocktailColors {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkTheme()
    return if (dark) {
        CocktailColors(
            glass = scheme.surfaceContainer,
            top = lerp(scheme.tertiary, scheme.primary, 0.35f).copy(alpha = 0.55f),
            bottom = lerp(scheme.primary, scheme.primaryContainer, 0.45f).copy(alpha = 0.85f),
            foam = Color.White.copy(alpha = 0.5f),
            rim = scheme.tertiary
        )
    } else {
        CocktailColors(
            glass = scheme.surfaceContainer,
            top = lerp(scheme.tertiaryContainer, scheme.primaryContainer, 0.4f).copy(alpha = 0.75f),
            bottom = lerp(scheme.primary, scheme.primaryContainer, 0.55f).copy(alpha = 0.5f),
            foam = Color.White.copy(alpha = 0.85f),
            rim = scheme.primary
        )
    }
}

/**
 * Fondo de la barra inferior: un vaso con cóctel. La superficie se inclina con el móvil,
 * ondula sola, sube burbujas y al agitarlo las olas se vuelven bruscas.
 */
@Composable
fun LiquidBarBackground(state: LiquidState, modifier: Modifier = Modifier) {
    val colors = cocktailColors()
    Canvas(modifier.clipToBounds()) {
        drawRect(colors.glass)
        drawCocktail(state, colors)
    }
}

private fun DrawScope.drawCocktail(state: LiquidState, colors: CocktailColors) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val level = h * 0.38f
    val tilt = state.tilt
    val phase = state.phase
    val slosh = state.slosh
    val amp = 2.dp.toPx() + slosh * 9.dp.toPx()
    val lean = h * 0.32f

    val steps = 32
    val surface = Path()
    val body = Path()
    var minY = h
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val wave = sin(u * 2f * PI.toFloat() * 1.4f + phase * 2.2f) * amp +
            sin(u * 2f * PI.toFloat() * 3.1f - phase * 3.1f) * amp * 0.45f
        val y = (level - tilt * (0.5f - u) * lean * 2f + wave).coerceIn(0f, h)
        if (y < minY) minY = y
        val x = u * w
        if (i == 0) {
            surface.moveTo(x, y)
            body.moveTo(0f, h)
            body.lineTo(x, y)
        } else {
            surface.lineTo(x, y)
            body.lineTo(x, y)
        }
    }
    body.lineTo(w, h)
    body.close()

    drawPath(body, Brush.verticalGradient(listOf(colors.top, colors.bottom), startY = minY, endY = h))

    // Burbujas que suben (más rápido cuanto más agitado).
    for (i in 0 until 9) {
        val seed = (i * 0.6180339f) % 1f
        val speed = 0.18f + seed * 0.22f
        val progress = (phase * speed + seed * 3f) % 1f
        val x = w * ((seed * 0.9f + 0.05f) + sin(phase * 1.7f + i) * 0.006f)
        val y = h - progress * (h - level * 0.8f)
        val surfaceAtX = level - tilt * (0.5f - x / w) * lean * 2f
        if (y > surfaceAtX + 3.dp.toPx()) {
            val r = (1.5f + (i % 3)) * 1.dp.toPx() * 0.8f
            drawCircle(colors.foam, radius = r, center = Offset(x, y), alpha = 0.35f + 0.25f * (1f - progress))
        }
    }

    // Línea de espuma brillante en la superficie, con halo neón.
    drawPath(surface, colors.rim, alpha = 0.25f, style = Stroke(width = 6.dp.toPx()))
    drawPath(surface, colors.foam, style = Stroke(width = 1.5.dp.toPx()))
}

/**
 * Pinta encima de la pantalla las gotas que deja el cóctel al agitar el móvil: aparecen,
 * resbalan un poco hacia abajo y se secan. No bloquea toques.
 */
fun Modifier.liquidDrops(state: LiquidState, colors: CocktailColors): Modifier = drawWithContent {
    drawContent()
    if (state.drops.isEmpty()) return@drawWithContent
    val now = state.clock
    state.drops.forEach { d ->
        val age = ((now - d.born).toFloat() / DROP_LIFE_MS).coerceIn(0f, 1f)
        // Aparece de golpe (salpicadura) y se desvanece al final.
        val pop = (age / 0.08f).coerceAtMost(1f)
        val fade = if (age < 0.6f) 1f else 1f - (age - 0.6f) / 0.4f
        val alpha = pop * fade
        if (alpha <= 0f) return@forEach
        val r = d.radiusDp.dp.toPx() * (0.6f + 0.4f * pop)
        val slide = age * age * 26.dp.toPx() * (d.radiusDp / 18f)
        val c = Offset(d.x * size.width, d.y * size.height + slide)
        val tint = lerp(colors.bottom.copy(alpha = 1f), colors.top.copy(alpha = 1f), ((d.seed and 0xFF) / 255f))
        drawCircle(
            brush = Brush.radialGradient(
                0f to tint.copy(alpha = 0.35f * alpha),
                0.75f to tint.copy(alpha = 0.6f * alpha),
                1f to tint.copy(alpha = 0.15f * alpha),
                center = c,
                radius = r
            ),
            radius = r,
            center = c
        )
        // Reflejo de luz.
        drawCircle(Color.White, radius = r * 0.28f, center = c + Offset(-r * 0.32f, -r * 0.32f), alpha = 0.7f * alpha)
        // Gotitas satélite de la salpicadura.
        for (k in 0 until 3) {
            val bits = (d.seed ushr (k * 8)) and 0xFF
            val ang = bits / 255f * 2f * PI.toFloat()
            val dist = r * (1.4f + (bits % 7) / 6f)
            val sr = r * (0.12f + (bits % 5) / 30f)
            drawCircle(
                tint,
                radius = sr,
                center = c + Offset(kotlin.math.cos(ang) * dist, sin(ang) * dist),
                alpha = 0.55f * alpha
            )
        }
    }
}
