package com.barcraft.app.ui.effects

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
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
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import com.barcraft.app.ui.theme.LocalSurfaceAlpha

/** Gota que queda en la pantalla al agitar el móvil. Posición en fracción de pantalla (0..1). */
@Immutable
class LiquidDrop(val x: Float, val y: Float, val radiusDp: Float, val seed: Int, val born: Long)

private const val DROP_LIFE_MS = 1800L

/** Onda que levanta la moneda del perfil al girar sobre el líquido plano (#204). Posición en px de la ventana. */
@Immutable
class CoinRipple(val x: Float, val y: Float, val strength: Float, val born: Long)

private const val COIN_RIPPLE_LIFE_MS = 1600L

/**
 * Líquido de las pestañas, para que otras pantallas puedan tocarlo (la moneda del perfil levanta
 * ondas en él). Null si no hay líquido (Solidez apagada, sin efectos o fuera de las pestañas).
 */
val LocalLiquidState = compositionLocalOf<LiquidState?> { null }

/**
 * Estado del líquido de la barra inferior, con física de líquido:
 * - [angle] es hacia dónde cae la gravedad *en la pantalla* (0 = hacia abajo, π/2 = hacia la
 *   derecha). La superficie siempre queda perpendicular a la gravedad, así que si giras el móvil
 *   el líquido se queda abajo de verdad (respecto al suelo) y se acumula en la esquina más baja.
 * - Sigue a la gravedad con un muelle poco amortiguado: al girar se pasa un poco y vuelve (chapoteo).
 * - Al mover el móvil de lado, la inercia empuja el líquido hacia el lado contrario.
 * - Al agitarlo, oleaje fuerte y gotas salpicadas por la pantalla.
 * - Al tumbar el móvil (#190) el líquido va subiendo poco a poco hasta cubrir toda la pantalla, y
 *   con el móvil plano se ve "desde arriba": la superficie con ondas, reflejos y el fondo más hondo
 *   hacia el lado que quede más bajo.
 */
@Stable
class LiquidState {
    /** Dirección actual de la gravedad en la pantalla, en radianes (0 = abajo). */
    var angle by mutableFloatStateOf(0f)
        private set

    /** Energía del oleaje, 0 (en calma) .. 1 (recién agitado). */
    var slosh by mutableFloatStateOf(0f)
        private set

    /** Fase de las olas y burbujas (avanza más rápido cuanto más agitado). */
    var phase by mutableFloatStateOf(0f)
        private set

    /** Bote del líquido a lo largo de la gravedad, en fracción de la altura de la barra (negativo = sube). */
    var bob by mutableFloatStateOf(0f)
        private set

    /** Reloj de las gotas (ms desde el arranque). */
    var clock by mutableLongStateOf(0L)
        private set

    val drops = mutableStateListOf<LiquidDrop>()

    /**
     * Cuánto está tumbado el móvil, ya suavizado: 0 = de pie (o inclinado más de 60°), 1 = plano
     * (menos de 15°). Entre medias el líquido sube por la pantalla poco a poco.
     */
    var flat by mutableFloatStateOf(0f)
        private set

    /** Inclinación que queda con el móvil tumbado, en pantalla (x a la derecha, y hacia abajo; 1 = 90°). */
    var tiltX by mutableFloatStateOf(0f)
        private set
    var tiltY by mutableFloatStateOf(0f)
        private set

    /** Ondas de la moneda del perfil (easter egg de #204). Solo con el líquido plano. */
    val coinRipples = mutableStateListOf<CoinRipple>()
    private var lastCoinRipple = -100_000L

    /**
     * Una moneda gira en ([x], [y]) (px de la ventana): si el móvil está tumbado y el líquido cubre
     * la pantalla, salen ondas desde ahí. [strength] 0..1 según lo rápido que gira.
     */
    fun rippleFrom(x: Float, y: Float, strength: Float) {
        if (flat < 0.8f) return
        val now = SystemClock.uptimeMillis()
        if (now - lastCoinRipple < 220) return
        lastCoinRipple = now
        if (coinRipples.size >= 10) coinRipples.removeAt(0)
        coinRipples += CoinRipple(x, y, strength.coerceIn(0f, 1f), now)
    }

    internal var flatTarget = 0f
    internal var tiltTargetX = 0f
    internal var tiltTargetY = 0f

    /** Si es false (no se ve la barra) no se salpican gotas nuevas. */
    var dropsEnabled = true

    /** Hacia dónde cae la gravedad según el acelerómetro (radianes, 0 = abajo). */
    internal var targetAngle = 0f
    private var velocity = 0f
    private var bobVelocity = 0f
    private var lastShake = -100_000L
    private var lastSplash = -100_000L

    internal val isCalm: Boolean
        get() = abs(velocity) < 0.01f && abs(wrapPi(targetAngle - angle)) < 0.005f && slosh < 0.02f &&
            abs(bob) < 0.002f && abs(bobVelocity) < 0.01f && drops.isEmpty() && coinRipples.isEmpty() &&
            abs(flatTarget - flat) < 0.003f && abs(tiltTargetX - tiltX) < 0.003f && abs(tiltTargetY - tiltY) < 0.003f

    /**
     * Inercia al mover el móvil ([lateral] a lo largo de la superficie y [vertical] a lo largo de la
     * gravedad, en m/s²): el líquido se queda atrás, así que chapotea hacia el lado contrario y bota.
     */
    internal fun push(lateral: Float, vertical: Float = 0f) {
        velocity += lateral * 0.012f
        bobVelocity += vertical * 0.01f
    }

    /** Llamado con cada sacudida fuerte detectada. [strength] en m/s² por encima de la gravedad. */
    internal fun onShake(strength: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastShake < 120) return
        lastShake = now
        val push = (strength / 20f).coerceIn(0.3f, 1.5f)
        velocity += if (Random.nextBoolean()) 5f * push else -5f * push
        // Bota con el móvil: salta contra la gravedad y cae.
        bobVelocity -= (1.5f + Random.nextFloat()) * push
        slosh = (slosh + 0.5f * push).coerceAtMost(1f)
        // Pocas gotas, pequeñas y con pausa entre salpicaduras: que se note sin molestar.
        if (dropsEnabled && now - lastSplash > 1_500) {
            lastSplash = now
            repeat(Random.nextInt(3, 7)) {
                drops += LiquidDrop(
                    x = Random.nextFloat() * 0.92f + 0.04f,
                    y = Random.nextFloat() * 0.8f + 0.05f,
                    radiusDp = 4f + Random.nextFloat() * 8f,
                    seed = Random.nextInt(),
                    born = now
                )
            }
        }
    }

    /** Un paso de la física. [dt] en segundos. */
    internal fun step(dt: Float) {
        // Muelle poco amortiguado hacia la gravedad real: se pasa un poco y vuelve, como un líquido.
        // Valores suaves para que el movimiento tenga algo de "peso" (no siga al móvil al instante).
        val accel = wrapPi(targetAngle - angle) * 12f - velocity * 2.6f
        velocity = (velocity + accel * dt).coerceIn(-12f, 12f)
        angle = wrapPi(angle + velocity * dt)
        // Muelle del bote: sube, cae y rebota un par de veces.
        val bobAccel = -bob * 35f - bobVelocity * 3.2f
        bobVelocity = (bobVelocity + bobAccel * dt).coerceIn(-6f, 6f)
        bob = (bob + bobVelocity * dt).coerceIn(-0.7f, 0.5f)
        slosh = (slosh * exp(-dt * 1.0f) + abs(velocity) * 0.02f * dt * 60f * 0.25f).coerceIn(0f, 1f)
        phase = (phase + dt * (0.8f + slosh * 5f)) % 1000f
        // Tumbar el móvil es un proceso: el líquido sube (o baja) en algo menos de un segundo.
        val follow = 1f - exp(-dt * 4f)
        flat += (flatTarget - flat) * follow
        tiltX += (tiltTargetX - tiltX) * follow
        tiltY += (tiltTargetY - tiltY) * follow
        val now = SystemClock.uptimeMillis()
        clock = now
        if (drops.isNotEmpty()) {
            val dead = drops.filter { now - it.born > DROP_LIFE_MS }
            if (dead.isNotEmpty()) drops.removeAll(dead)
        }
        if (coinRipples.isNotEmpty()) {
            val dead = coinRipples.filter { now - it.born > COIN_RIPPLE_LIFE_MS }
            if (dead.isNotEmpty()) coinRipples.removeAll(dead)
        }
    }
}

/**
 * Progreso del "líquido plano" según el ángulo entre la pantalla y la mesa ([tilt] en radianes:
 * 0 = plano, π/2 = de pie): nada por encima de 60°, todo por debajo de 15° y gradual entre medias.
 */
internal fun flatProgress(tilt: Float): Float {
    val deg = tilt * 180f / PI.toFloat()
    return ((60f - deg) / 45f).coerceIn(0f, 1f)
}

/** Curva suave 0..1 (empieza y acaba despacio). */
private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Lleva un ángulo al rango -π..π (para girar siempre por el camino corto). */
internal fun wrapPi(a: Float): Float {
    val twoPi = 2f * PI.toFloat()
    var r = a % twoPi
    if (r > PI.toFloat()) r -= twoPi
    if (r < -PI.toFloat()) r += twoPi
    return r
}

/**
 * Crea el estado del líquido y lo conecta al acelerómetro mientras la app está en primer plano
 * y [enabled] es true. Si el móvil no tiene acelerómetro, el líquido se queda quieto con olas suaves.
 */
@Composable
fun rememberLiquidState(enabled: Boolean = true, splashDrops: Boolean = enabled): LiquidState {
    val context = LocalContext.current
    val view = LocalView.current
    val state = remember { LiquidState() }
    state.dropsEnabled = splashDrops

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
                for (i in 0..2) gravity[i] = gravity[i] * 0.92f + v[i] * 0.08f
                val rotation = view.display?.rotation ?: Surface.ROTATION_0
                val (gx, gy) = toScreen(gravity[0], gravity[1], rotation)
                // Solo si el móvil no está plano: tumbado en la mesa, el líquido se queda como estaba.
                val planar = sqrt(gx * gx + gy * gy)
                if (planar > 1.5f) state.targetAngle = atan2(gx, gy)
                // Líquido plano (#190): según lo tumbado que esté el móvil (ángulo con la mesa).
                val g = sqrt(planar * planar + gravity[2] * gravity[2]).coerceAtLeast(0.1f)
                state.flatTarget = flatProgress(atan2(planar, abs(gravity[2])))
                state.tiltTargetX = gx / g
                state.tiltTargetY = gy / g

                val lx = v[0] - gravity[0]
                val ly = v[1] - gravity[1]
                val lz = v[2] - gravity[2]
                val (sx, sy) = toScreen(lx, ly, rotation)
                // Inercia: componente de la aceleración a lo largo de la superficie.
                val a = state.angle
                state.push(lateral = sx * cos(a) - sy * sin(a), vertical = sx * sin(a) + sy * cos(a))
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

/**
 * Pasa un vector del acelerómetro (ejes del móvil: x a la derecha, y hacia arriba) a ejes de la
 * pantalla tal y como se ve (x a la derecha, y hacia abajo), teniendo en cuenta si la app está
 * girada. Devuelve la dirección hacia la que "cae" ese vector en la pantalla.
 */
internal fun toScreen(ax: Float, ay: Float, rotation: Int): Pair<Float, Float> {
    // Primero se reorienta al giro de la pantalla...
    val (x, y) = when (rotation) {
        Surface.ROTATION_90 -> -ay to ax
        Surface.ROTATION_180 -> -ax to -ay
        Surface.ROTATION_270 -> ay to -ax
        else -> ax to ay
    }
    // ...y el acelerómetro marca lo contrario de la gravedad: la gravedad va hacia (-x, +y) en pantalla.
    return -x to y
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
            top = lerp(scheme.tertiary, scheme.primary, 0.35f).copy(alpha = 0.8f),
            bottom = lerp(scheme.primary, scheme.primaryContainer, 0.55f).copy(alpha = 0.95f),
            foam = Color.White.copy(alpha = 0.7f),
            rim = scheme.tertiary
        )
    } else {
        CocktailColors(
            glass = scheme.surfaceContainer,
            top = lerp(scheme.tertiaryContainer, scheme.tertiary, 0.35f).copy(alpha = 0.9f),
            bottom = lerp(scheme.primary, scheme.primaryContainer, 0.5f).copy(alpha = 0.75f),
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
        drawCocktail(state, colors, fill = 0.78f, bobScale = size.height)
    }
}

/**
 * Cóctel a pantalla completa: una capa de líquido que se queda siempre en la parte de la pantalla
 * que está más abajo de verdad. Con el móvil de pie cubre todo el borde inferior (detrás de los
 * botones de la barra); si lo tumbas, el mismo líquido se reparte a lo largo del lado que quede
 * abajo. [depth] es la altura que tiene la capa con el móvil de pie. No bloquea toques.
 */
@Composable
fun LiquidOverlay(state: LiquidState, depth: Dp, modifier: Modifier = Modifier) {
    val colors = cocktailColors()
    // Control de solidez de los temas: a la izquierda el cóctel también se vuelve más transparente.
    val surfaceAlpha = LocalSurfaceAlpha.current
    // Dónde empieza el lienzo en la ventana, para colocar las ondas de la moneda del perfil.
    val origin = remember { floatArrayOf(0f, 0f) }
    Canvas(
        modifier
            .onGloballyPositioned { val p = it.positionInWindow(); origin[0] = p.x; origin[1] = p.y }
            .clipToBounds()
            .graphicsLayer { alpha = surfaceAlpha }
    ) {
        val volume = depth.toPx() * size.width
        val fill = (volume / (size.width * size.height)).coerceIn(0.01f, 0.95f)
        drawCocktail(state, colors, fill = fill, bobScale = depth.toPx(), origin = Offset(origin[0], origin[1]))
    }
}

/**
 * Fondo de pantalla con el mismo cóctel (p. ej. detrás de los mensajes de un chat): llena la mitad
 * de abajo, se inclina con el móvil, chapotea y bota al agitarlo. Va muy transparente para que
 * no estorbe la lectura (60 %), y sin gotas (esas solo salen en las pestañas principales).
 */
@Composable
fun LiquidBackground(modifier: Modifier = Modifier, fill: Float = 0.5f, alpha: Float = 0.6f) {
    val state = rememberLiquidState(enabled = true, splashDrops = false)
    val colors = cocktailColors()
    val surfaceAlpha = LocalSurfaceAlpha.current
    Canvas(modifier.clipToBounds().graphicsLayer { this.alpha = alpha * surfaceAlpha }) {
        drawCocktail(state, colors, fill = fill, bobScale = size.height * 0.15f)
    }
}

/**
 * Dibuja el cóctel llenando [fill] del área. [bobScale] es cuánto se desplaza la superficie
 * (en píxeles) con un bote completo.
 */
private fun DrawScope.drawCocktail(
    state: LiquidState,
    colors: CocktailColors,
    fill: Float,
    bobScale: Float,
    origin: Offset = Offset.Zero
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val a = state.angle
    val phase = state.phase
    val slosh = state.slosh
    // Líquido plano (#190): al tumbar el móvil el nivel sube hasta llenar la pantalla y el cuerpo
    // se aclara para que se siga viendo lo de debajo; con el móvil plano manda la vista desde arriba.
    val lying = smooth(state.flat)
    val level = fill + (1f - fill) * lying
    val bodyAlpha = 1f - 0.7f * lying
    val surfaceAlpha = 1f - smooth((state.flat - 0.75f) / 0.25f)
    // Gravedad en pantalla (d) y dirección de la superficie (t), perpendicular.
    val dx = sin(a)
    val dy = cos(a)
    val tx = dy
    val ty = -dx

    // Nivel: la superficie es perpendicular a la gravedad y el volumen se conserva, así que al
    // girar el líquido se acumula en la esquina de abajo.
    val c = levelFor(w, h, dx, dy, level)
    val cx = w / 2f
    val cy = h / 2f
    val k = c - (cx * dx + cy * dy)
    // El bote desplaza la superficie a lo largo de la gravedad.
    val k2 = k + state.bob * bobScale
    val q0 = Offset(cx + k2 * dx, cy + k2 * dy)
    val down = Offset(dx, dy)
    val along = Offset(tx, ty)
    val reach = sqrt(w * w + h * h)
    val deepest = maxOf(0f, w * dx, h * dy, w * dx + h * dy)
    val span = (deepest - c - state.bob * bobScale).coerceAtLeast(1f)

    val amp = 1.5.dp.toPx() + slosh * 12.dp.toPx()
    val steps = 96
    val surface = Path()
    val body = Path()
    for (i in 0..steps) {
        val s = -reach + 2f * reach * i / steps
        val u = s / w
        val wave = sin(u * 2f * PI.toFloat() * 1.4f + phase * 2.2f) * amp +
            sin(u * 2f * PI.toFloat() * 3.1f - phase * 3.1f) * amp * 0.45f
        // Las olas suben "hacia arriba" de verdad (contra la gravedad).
        val p = q0 + along * s - down * wave
        if (i == 0) {
            surface.moveTo(p.x, p.y)
            body.moveTo(p.x, p.y)
        } else {
            surface.lineTo(p.x, p.y)
            body.lineTo(p.x, p.y)
        }
    }
    val far = q0 + down * (reach * 2f)
    body.lineTo((far + along * reach).x, (far + along * reach).y)
    body.lineTo((far - along * reach).x, (far - along * reach).y)
    body.close()

    drawPath(body, Brush.linearGradient(listOf(colors.top, colors.bottom), start = q0, end = q0 + down * span), alpha = bodyAlpha)

    // Burbujas que suben contra la gravedad (más rápido cuanto más agitado).
    for (i in 0 until 9) {
        val seed = (i * 0.6180339f) % 1f
        val speed = 0.18f + seed * 0.22f
        val progress = (phase * speed + seed * 3f) % 1f
        val depth = (1f - progress) * span
        if (depth < 3.dp.toPx()) continue
        val s = (seed - 0.5f) * w * 0.9f + sin(phase * 1.7f + i) * 3.dp.toPx()
        val p = q0 + along * s + down * depth
        if (p.x < 0f || p.x > w || p.y < 0f || p.y > h) continue
        val r = (1.5f + (i % 3)) * 1.dp.toPx() * 0.8f
        drawCircle(colors.foam, radius = r, center = p, alpha = (0.35f + 0.25f * (1f - progress)) * surfaceAlpha)
    }

    // Línea de espuma brillante en la superficie, con halo neón.
    if (surfaceAlpha > 0.01f) {
        drawPath(surface, colors.rim, alpha = 0.35f * surfaceAlpha, style = Stroke(width = 10.dp.toPx()))
        drawPath(surface, colors.foam, alpha = surfaceAlpha, style = Stroke(width = 3.dp.toPx()))
    }

    val fromAbove = smooth((state.flat - 0.55f) / 0.45f)
    if (fromAbove > 0.01f) drawCocktailFromAbove(state, colors, fromAbove, origin)
}

/**
 * Vista "desde arriba" del cóctel con el móvil plano (#190): como mirar dentro del vaso.
 * - El fondo es más hondo (más oscuro) hacia el lado que quede más bajo y el líquido se corre
 *   hacia allí: reflejos y ondas se desplazan con la inclinación.
 * - Manchas de luz (cáusticas) que se mueven despacio y ondas circulares, como gotas que caen
 *   en el vaso; al agitar, hay más ondas y más rápidas.
 * - Borde del vaso: viñeta con el color del neón.
 * [strength] (0..1) es cuánto se ve, para que aparezca poco a poco al tumbar el móvil.
 */
private fun DrawScope.drawCocktailFromAbove(state: LiquidState, colors: CocktailColors, strength: Float, origin: Offset) {
    val w = size.width
    val h = size.height
    val minSide = minOf(w, h)
    val phase = state.phase
    val slosh = state.slosh
    val tx = state.tiltX.coerceIn(-1f, 1f)
    val ty = state.tiltY.coerceIn(-1f, 1f)
    val center = Offset(w / 2f, h / 2f)
    // El líquido se acumula hacia el lado bajo: todo se desplaza un poco hacia allí.
    val shift = Offset(tx * w * 0.35f, ty * h * 0.35f)

    // Profundidad: más color donde hay más líquido (lado bajo), más claro donde hay menos.
    val tiltLen = sqrt(tx * tx + ty * ty)
    if (tiltLen > 0.02f) {
        val dir = Offset(tx / tiltLen, ty / tiltLen)
        val reach = sqrt(w * w + h * h) / 2f
        drawRect(
            Brush.linearGradient(
                0f to colors.foam.copy(alpha = 0.10f * strength),
                0.5f to Color.Transparent,
                1f to colors.bottom.copy(alpha = (0.15f + 0.35f * tiltLen.coerceAtMost(1f)) * strength),
                start = center - dir * reach,
                end = center + dir * reach
            )
        )
    }

    // Reflejos de luz (cáusticas) que se pasean por el fondo.
    for (i in 0 until 6) {
        val seed = (i * 0.6180339f + 0.13f) % 1f
        val px = w * ((seed + sin(phase * 0.21f + i * 2.1f) * 0.18f + 1f) % 1f) + shift.x * 0.5f
        val py = h * (((i * 0.38196f + 0.27f) % 1f) + cos(phase * 0.17f + i * 1.3f) * 0.12f) + shift.y * 0.5f
        val r = minSide * (0.12f + 0.06f * ((i % 3) / 2f)) * (1f + 0.08f * sin(phase * 0.9f + i))
        val p = Offset(px, py)
        drawCircle(
            Brush.radialGradient(
                0f to colors.foam.copy(alpha = 0.16f * strength),
                0.6f to colors.top.copy(alpha = 0.06f * strength),
                1f to Color.Transparent,
                center = p,
                radius = r
            ),
            radius = r,
            center = p
        )
    }

    // Ondas circulares: tres a la vez en calma, hasta seis agitando el móvil.
    val waves = 3 + (slosh * 3f).toInt()
    val waveSpeed = 0.22f + slosh * 0.5f
    for (k in 0 until waves) {
        val cycle = phase * waveSpeed + k.toFloat() / waves
        val life = cycle % 1f
        val id = cycle.toInt() * 31 + k * 17
        // Posición pseudoaleatoria por onda, estable durante toda su vida.
        val ux = ((id * 0.7548777f) % 1f + 1f) % 1f
        val uy = ((id * 0.5698403f) % 1f + 1f) % 1f
        val origin = Offset(w * (0.1f + 0.8f * ux), h * (0.1f + 0.8f * uy)) + shift * 0.6f
        val maxR = minSide * (0.25f + 0.2f * slosh)
        val fade = (1f - life) * strength
        for (ring in 0 until 2) {
            val r = maxR * life - ring * 10.dp.toPx()
            if (r <= 0f) continue
            drawCircle(colors.foam, radius = r, center = origin, alpha = 0.35f * fade / (1 + ring), style = Stroke(width = (2.5f - ring).dp.toPx()))
            drawCircle(colors.rim, radius = r + 3.dp.toPx(), center = origin, alpha = 0.18f * fade / (1 + ring), style = Stroke(width = 6.dp.toPx()))
        }
    }

    // Ondas de la moneda del perfil (easter egg de #204): salen de donde gira la foto.
    if (state.coinRipples.isNotEmpty()) {
        val now = state.clock
        state.coinRipples.forEach { ripple ->
            val life = ((now - ripple.born).toFloat() / COIN_RIPPLE_LIFE_MS).coerceIn(0f, 1f)
            if (life >= 1f) return@forEach
            val at = Offset(ripple.x, ripple.y) - origin
            val fade = (1f - life) * strength * (0.5f + 0.5f * ripple.strength)
            val maxR = minSide * (0.35f + 0.25f * ripple.strength)
            for (ring in 0 until 3) {
                val r = maxR * life - ring * 12.dp.toPx() + 30.dp.toPx()
                if (r <= 0f) continue
                drawCircle(colors.foam, radius = r, center = at, alpha = 0.55f * fade / (1 + ring), style = Stroke(width = (3f - ring * 0.8f).dp.toPx()))
                drawCircle(colors.rim, radius = r + 4.dp.toPx(), center = at, alpha = 0.3f * fade / (1 + ring), style = Stroke(width = 7.dp.toPx()))
            }
        }
    }

    // Borde del vaso visto desde arriba: viñeta con el color del neón.
    val corner = sqrt(w * w + h * h) / 2f
    drawRect(
        Brush.radialGradient(
            0f to Color.Transparent,
            0.7f to Color.Transparent,
            1f to colors.rim.copy(alpha = 0.35f * strength),
            center = center + shift * 0.3f,
            radius = corner
        )
    )
}

/**
 * Busca la "profundidad" c de la superficie (puntos p con p·d ≥ c están bajo el líquido) para
 * que el líquido ocupe [fill] del rectángulo w×h. d = (dx, dy) es la gravedad, de módulo 1.
 */
internal fun levelFor(w: Float, h: Float, dx: Float, dy: Float, fill: Float): Float {
    val proj = floatArrayOf(0f, w * dx, h * dy, w * dx + h * dy)
    var lo = proj.min()
    var hi = proj.max()
    val target = w * h * fill
    repeat(28) {
        val mid = (lo + hi) / 2f
        // Más profundidad de corte = menos líquido.
        if (submergedArea(w, h, dx, dy, mid) > target) lo = mid else hi = mid
    }
    return (lo + hi) / 2f
}

/** Área del rectángulo w×h con p·d ≥ c (recorte de Sutherland–Hodgman y fórmula del lazo). */
internal fun submergedArea(w: Float, h: Float, dx: Float, dy: Float, c: Float): Float {
    val xs = floatArrayOf(0f, w, w, 0f)
    val ys = floatArrayOf(0f, 0f, h, h)
    val ox = FloatArray(8)
    val oy = FloatArray(8)
    var n = 0
    for (i in 0 until 4) {
        val j = (i + 1) % 4
        val di = xs[i] * dx + ys[i] * dy - c
        val dj = xs[j] * dx + ys[j] * dy - c
        if (di >= 0f) {
            ox[n] = xs[i]; oy[n] = ys[i]; n++
        }
        if ((di >= 0f) != (dj >= 0f)) {
            val t = di / (di - dj)
            ox[n] = xs[i] + (xs[j] - xs[i]) * t
            oy[n] = ys[i] + (ys[j] - ys[i]) * t
            n++
        }
    }
    var area = 0f
    for (i in 0 until n) {
        val j = (i + 1) % n
        area += ox[i] * oy[j] - ox[j] * oy[i]
    }
    return abs(area) / 2f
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
        val alpha = pop * fade * 0.7f // semitransparentes: se ven sin tapar nada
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
                center = c + Offset(cos(ang) * dist, sin(ang) * dist),
                alpha = 0.55f * alpha
            )
        }
    }
}
