package com.example.easybooks.ui.settings

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.easybooks.R
import com.example.easybooks.ui.theme.LocalDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Schneller Umschalter zwischen hellem und dunklem Design, als Kerze (issue #52): Im hellen Design
 * brennt sie, im dunklen ist sie aus. Beim Umschalten entzündet sich die Flamme am Docht, oder sie
 * erlischt und Rauch steigt auf, der nach ein paar Sekunden verweht.
 *
 * Mit [sound] (Einstellung "Geräusche") reißt beim Anzünden ein Streichholz an, beim Löschen
 * zischt es leise.
 */
@Composable
fun ThemeToggleButton(onToggle: () -> Unit, sound: Boolean) {
    val dark = LocalDarkTheme.current
    val description = stringResource(if (dark) R.string.switch_to_light else R.string.switch_to_dark)
    val candle = rememberCandle(lit = !dark)
    val context = LocalContext.current
    val player = remember(sound) { if (sound) CandleSound(context.applicationContext) else null }
    DisposableEffect(player) { onDispose { player?.close() } }
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = {
                // Gleich beim Tippen, damit das Kratzen des Streichholzes vor der Flamme kommt.
                if (dark) player?.light() else player?.extinguish()
                onToggle()
            },
            modifier = Modifier.semantics { contentDescription = description },
        ) {
            val color = LocalContentColor.current
            Canvas(Modifier.size(24.dp)) {
                val u = size.width / 24f
                drawCandle(color, u)
                val wick = wick(u)
                if (candle.flame.value > 0f) drawFlame(wick, candle.flame.value, u)
                if (candle.spark.value < 1f) drawSpark(wick, candle.spark.value, u)
            }
        }
        // Der Rauch steigt über die Schaltfläche hinaus, die rund abschneidet: daneben gezeichnet.
        Canvas(Modifier.size(24.dp)) {
            val u = size.width / 24f
            if (candle.smoke.value < 1f) drawSmoke(wick(u), candle.smoke.value, u)
        }
    }
}

/** Flamme (0 = aus, 1 = brennt), Funke und Rauch; die beiden laufen von 0 bis 1 und sind dann vorbei. */
private class Candle(lit: Boolean) {
    val flame = Animatable(if (lit) 1f else 0f)
    val spark = Animatable(1f)
    val smoke = Animatable(1f)
}

@Composable
private fun rememberCandle(lit: Boolean): Candle {
    val candle = remember { Candle(lit) }
    LaunchedEffect(lit) {
        with(candle) {
            if (lit && flame.value < 1f) {
                // Anzünden: ein Funke am Docht, dann wächst die Flamme und flackert kurz nach.
                smoke.snapTo(1f)
                spark.snapTo(0f)
                launch { spark.animateTo(1f, tween(SPARK_MS, easing = LinearEasing)) }
                delay(SPARK_MS / 3L)
                flame.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 90f))
            } else if (!lit && flame.value > 0f) {
                // Löschen: Die Flamme fällt zusammen, Rauch steigt auf und verweht.
                spark.snapTo(1f)
                smoke.snapTo(0f)
                launch { flame.animateTo(0f, tween(EXTINGUISH_MS, easing = FastOutLinearInEasing)) }
                smoke.animateTo(1f, tween(SMOKE_MS, easing = LinearEasing))
            }
        }
    }
    return candle
}

private fun wick(u: Float) = Offset(12f * u, 8.6f * u)

/** Streichholz und Zischen (siehe tools/make_candle_sounds.py), wie das Umblättern über die Medienlautstärke. */
private class CandleSound(context: Context) : AutoCloseable {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val strike = pool.load(context, R.raw.match_strike, 1)
    private val out = pool.load(context, R.raw.candle_out, 1)

    fun light() {
        pool.play(strike, 1f, 1f, 1, 0, Random.nextDouble(0.96, 1.04).toFloat())
    }

    fun extinguish() {
        pool.play(out, 1f, 1f, 1, 0, Random.nextDouble(0.95, 1.05).toFloat())
    }

    override fun close() {
        pool.release()
    }
}

/** Kerze im Halter mit Docht, in der Farbe der anderen Symbole. Raster: 24 × 24 Einheiten [u]. */
private fun DrawScope.drawCandle(color: Color, u: Float) {
    // Halter: flache Schale mit Fuß
    drawRoundRect(color, topLeft = Offset(4f * u, 20f * u), size = Size(16f * u, 2.2f * u), cornerRadius = CornerRadius(1.1f * u))
    // Kerze mit einem Wachstropfen links
    drawRoundRect(color, topLeft = Offset(8.4f * u, 10.6f * u), size = Size(7.2f * u, 9.8f * u), cornerRadius = CornerRadius(0.9f * u))
    drawRoundRect(color, topLeft = Offset(7.7f * u, 11.2f * u), size = Size(1.5f * u, 4.2f * u), cornerRadius = CornerRadius(0.75f * u))
    // Docht
    drawLine(color, Offset(12f * u, 10.8f * u), Offset(12.2f * u, 8.6f * u), strokeWidth = 1f * u, cap = StrokeCap.Round)
}

/** Flamme über dem Docht, [f] = Größe (0..1, beim Anzünden kurz darüber). */
private fun DrawScope.drawFlame(wick: Offset, f: Float, u: Float) {
    val g = f.coerceIn(0f, 1.3f)
    val alpha = f.coerceIn(0f, 1f)
    // Lichtschein
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFFC870).copy(alpha = 0.55f * alpha), Color(0x00FFC870)),
            center = Offset(wick.x, wick.y - 3f * u * g),
            radius = 8f * u * g.coerceAtLeast(0.01f),
        ),
        radius = 8f * u * g.coerceAtLeast(0.01f),
        center = Offset(wick.x, wick.y - 3f * u * g),
    )
    val h = 8.2f * u * g
    val half = 2.2f * u * g
    val base = wick.y + 0.6f * u
    val outline = Path().apply {
        moveTo(wick.x, base)
        cubicTo(wick.x - half * 1.3f, base - 0.2f * h, wick.x - half * 0.8f, base - 0.62f * h, wick.x + 0.15f * u, base - h)
        cubicTo(wick.x + half * 0.9f, base - 0.6f * h, wick.x + half * 1.3f, base - 0.2f * h, wick.x, base)
        close()
    }
    drawPath(
        outline,
        Brush.verticalGradient(
            0f to Color(0xFFFFF6D0),
            0.45f to Color(0xFFFFD25A),
            0.85f to Color(0xFFFF9230),
            1f to Color(0xFFE0602A),
            startY = base - h,
            endY = base,
        ),
        alpha = alpha,
    )
    // Heller Kern
    drawOval(
        Color(0xFFFFFFF0).copy(alpha = 0.85f * alpha),
        topLeft = Offset(wick.x - half * 0.38f, base - 0.55f * h),
        size = Size(half * 0.76f, 0.42f * h),
    )
}

/** Funke beim Anzünden: ein heller Blitz am Docht und ein paar Funken, die davonfliegen. */
private fun DrawScope.drawSpark(wick: Offset, t: Float, u: Float) {
    val fade = 1f - t
    drawCircle(Color(0xFFFFF2B0).copy(alpha = fade), radius = (0.6f + 2.4f * t) * u, center = wick)
    for (i in 0 until 6) {
        val angle = -PI.toFloat() * (0.1f + 0.8f * i / 5f)
        val reach = (1.5f + 5f * t) * u * (0.8f + 0.25f * (i % 3))
        val p = Offset(wick.x + cos(angle) * reach, wick.y + sin(angle) * reach)
        drawCircle(Color(0xFFFFB040).copy(alpha = fade), radius = 0.45f * u * fade + 0.1f * u, center = p)
    }
}

/**
 * Rauch nach dem Löschen, Fortschritt [t] (0..1): Zwei Fahnen steigen vom Docht auf, kräuseln
 * sich, lösen sich unten vom Docht und verblassen. Darf über das Symbol hinaus nach oben steigen.
 */
private fun DrawScope.drawSmoke(wick: Offset, t: Float, u: Float) {
    // Kurz glüht der Docht noch nach.
    val ember = (1f - t * 4f).coerceIn(0f, 1f)
    if (ember > 0f) drawCircle(Color(0xFFFF6A28).copy(alpha = ember), radius = 0.7f * u, center = wick)

    val fade = (1f - t).pow(0.9f)
    for (wisp in 0 until 2) {
        val phase = wisp * 2.4f
        val top = (6f + 30f * t.pow(0.6f)) * u * (1f - 0.18f * wisp)
        val bottom = 18f * u * t.pow(1.8f)
        if (top <= bottom) continue
        val path = Path()
        val steps = 28
        for (k in 0..steps) {
            val h = bottom + (top - bottom) * k / steps
            val sway = (0.1f + 0.04f * wisp) * h * sin(h / u * 0.32f - t * 6f + phase)
            val x = wick.x + sway + (if (wisp == 0) 0.4f else -0.6f) * h / 6f
            val y = wick.y - h
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path,
            Brush.verticalGradient(
                0f to Color(0x00CFC8BE),
                0.4f to Color(0xFFD8D2C8).copy(alpha = 0.7f * fade),
                1f to Color(0xFFD8D2C8).copy(alpha = 0.95f * fade),
                startY = wick.y - top,
                endY = wick.y - bottom,
            ),
            style = Stroke(width = (1.1f + 2.2f * t) * u, cap = StrokeCap.Round),
        )
    }
}

private const val SPARK_MS = 420
private const val EXTINGUISH_MS = 240
private const val SMOKE_MS = 4500
