package com.example.easybooks.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Hat jemand unter Android „Animationen entfernen“ eingeschaltet? Dann flackert keine Kerze und
 * nichts fliegt oder klappt lange auf. Compose-Animationen springen dann von selbst ans Ende;
 * das hier gilt für alles, was mit eigenen Pausen und Schleifen läuft. Ändert sich die
 * Einstellung, während die App läuft, gilt sie sofort.
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { MotionSetting.reduced(context) }.value
}

/** Die Einstellung „Animationen entfernen“, einmal für die ganze App beobachtet. */
private object MotionSetting {
    private val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
    private var reduced: MutableState<Boolean>? = null

    fun reduced(context: Context): State<Boolean> = reduced ?: run {
        val app = context.applicationContext
        val state = mutableStateOf(read(app))
        app.contentResolver.registerContentObserver(uri, false, object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                state.value = read(app)
            }
        })
        reduced = state
        state
    }

    private fun read(context: Context) =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}

/**
 * Uhr für Kerzenflammen in Sekunden. Sie läuft nur, solange eine Kerze [burning] brennt, und nur
 * etwa 25-mal je Sekunde: Ein Flackern braucht nicht jedes Bild, so bleibt der Akku geschont.
 * Mit „Animationen entfernen“ steht sie still.
 */
@Composable
internal fun rememberCandleTime(burning: Boolean): () -> Float {
    val reduced = rememberReducedMotion()
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(burning, reduced) {
        if (!burning || reduced) return@LaunchedEffect
        val start = withFrameMillis { it } - (time.floatValue * 1000f).toLong()
        while (true) {
            delay(FLICKER_STEP_MS)
            withFrameMillis { time.floatValue = (it - start) / 1000f }
        }
    }
    return remember { { time.floatValue } }
}

private const val FLICKER_STEP_MS = 40L

/** Wie eine Kerzenflamme sich zur Zeit [t] (Sekunden, siehe [rememberCandleTime]) bewegt. */
internal object Candle {

    /** Helligkeit um 1: drei Wellen, die nicht zusammenpassen, wirken unruhig, ohne zu zucken. */
    fun brightness(t: Float): Float =
        1f + 0.06f * sin(4.5f * t) + 0.04f * sin(10.5f * t + 1.3f) + 0.025f * sin(19.4f * t + 0.4f)

    /** Seitliches Wiegen der Spitze, -1..1. */
    fun sway(t: Float): Float = 0.6f * sin(2.3f * t + 0.5f) + 0.4f * sin(5.9f * t + 0.8f)

    /** Länge der Flamme um 1. */
    fun stretch(t: Float): Float = 1f + 0.07f * sin(7.7f * t + 2f) + 0.04f * sin(15.1f * t)
}

/** Maße der Flamme in Zentimetern auf dem Tisch. */
private const val FLAME_H = 1.7f
private const val FLAME_R = 0.3f

/**
 * Malt die Kerzenflamme über dem Docht bei [wick], [cm] Pixel je Zentimeter, zur Zeit [t]:
 * erst ein warmer Hof, dann die gelbe Flamme mit blauem Fuß und weißem Kern.
 */
internal fun DrawScope.drawCandleFlame(wick: Offset, cm: Float, t: Float, alpha: Float = 1f) {
    if (alpha <= 0f) return
    val light = Candle.brightness(t)
    val h = FLAME_H * cm * Candle.stretch(t)
    val r = FLAME_R * cm
    // Die Flamme umschließt die Dochtspitze; ihr Fuß sitzt etwas darunter.
    val base = Offset(wick.x, wick.y + 0.15f * cm)
    val tip = Offset(base.x + Candle.sway(t) * 0.12f * h, base.y - h)

    // Hof um die Flamme.
    val halo = 4.2f * cm * light
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFC46A).copy(alpha = 0.75f * alpha),
            0.25f to Color(0xFFFF9A3C).copy(alpha = 0.3f * alpha),
            1f to Color(0x00FF8A30),
            center = Offset(base.x, base.y - 0.45f * h),
            radius = halo,
        ),
        radius = halo,
        center = Offset(base.x, base.y - 0.45f * h),
        blendMode = BlendMode.Screen,
    )
    // Weicher Saum, dann die Flamme: unten rund, oben spitz, die Spitze wiegt sich.
    drawPath(
        flamePath(Offset(base.x, base.y - 0.1f * r), Offset(tip.x, tip.y - 0.12f * h), 1.6f * r, 1.12f * h),
        Color(0xFFFFB050).copy(alpha = 0.22f * alpha),
    )
    drawPath(
        flamePath(base, tip, r, h),
        Brush.verticalGradient(
            0f to Color(0xFFFFE9A8).copy(alpha = 0.55f * alpha),
            0.55f to Color(0xFFFFC35A).copy(alpha = 0.95f * alpha),
            0.85f to Color(0xFFF08A2C).copy(alpha = 0.9f * alpha),
            1f to Color(0xFF5A6CC8).copy(alpha = 0.7f * alpha),
            startY = tip.y,
            endY = base.y + r,
        ),
    )
    // Heller Kern.
    val coreTip = Offset(base.x + (tip.x - base.x) * 0.5f, base.y - 0.55f * h)
    drawPath(
        flamePath(Offset(base.x, base.y - 0.1f * r), coreTip, 0.5f * r, 0.55f * h),
        Color(0xFFFFFBEA).copy(alpha = 0.85f * alpha),
    )
}

/** Tropfenform von [base] (Mitte des runden Fußes, Halbbreite [r]) bis [tip], [h] hoch. */
private fun flamePath(base: Offset, tip: Offset, r: Float, h: Float) = Path().apply {
    val bottom = base.y + r
    moveTo(base.x, bottom)
    cubicTo(base.x - 1.35f * r, bottom, base.x - 1.1f * r, base.y - 0.45f * h, tip.x, tip.y)
    cubicTo(base.x + 1.1f * r, base.y - 0.45f * h, base.x + 1.35f * r, bottom, base.x, bottom)
    close()
}

/**
 * Kerzenschein auf dem Buch: In der Nähe der Flamme bei [flame] warm, weiter weg dunkler.
 * Wird mit [BlendMode.SrcAtop] über die Seiten gelegt, damit nur sie getönt werden.
 */
internal fun candleShade(flame: Offset, reach: Float): Brush = Brush.radialGradient(
    0f to Color(0xFFFFB060).copy(alpha = 0.14f),
    0.3f to Color(0xFFFFB060).copy(alpha = 0f),
    0.5f to Color.Black.copy(alpha = 0.1f),
    1f to Color.Black.copy(alpha = 0.42f),
    center = flame,
    radius = reach,
)

/** Flackern des Kerzenscheins im Raum: ein warmer Schimmer um [flame], im Takt der Flamme. */
internal fun DrawScope.drawCandleFlicker(flame: Offset, reach: Float, t: Float) {
    val light = Candle.brightness(t)
    val warm = (0.05f + 0.6f * (light - 1f)).coerceIn(0f, 0.14f)
    drawRect(
        Brush.radialGradient(
            0f to Color(0xFFFFA850).copy(alpha = warm),
            1f to Color(0x00FFA850),
            center = flame,
            radius = reach * (0.95f + 0.4f * (light - 1f)),
        ),
    )
}
