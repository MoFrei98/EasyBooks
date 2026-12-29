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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.isSupported
import androidx.compose.ui.platform.LocalContext
import com.example.easybooks.data.LAMP_STANDARD
import kotlinx.coroutines.delay
import kotlin.math.PI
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

/**
 * Der Docht der Lampe über dem Lesetisch, eingestellt am Rädchen im Reader (issue #69). [level] geht
 * von 0 (heruntergedreht, es glimmt nur noch) bis 1 (ganz hoch); bei [LAMP_STANDARD] sieht der Tisch
 * aus wie gemalt.
 */
internal object LampWick {

    /** So weit dreht sich das Rädchen von einem Anschlag zum anderen (Grad). */
    const val SWEEP = 270f

    /** Wie viel dunkler als gemalt, 0..1. */
    fun dim(level: Float): Float = ((LAMP_STANDARD - level) / LAMP_STANDARD).coerceIn(0f, 1f)

    /** Wie viel heller als gemalt, 0..1. */
    fun boost(level: Float): Float = ((level - LAMP_STANDARD) / (1f - LAMP_STANDARD)).coerceIn(0f, 1f)

    /** Stärke des warmen Schimmers um 1: Je größer die Flamme, desto mehr. */
    fun glow(level: Float): Float = 1f - 0.6f * dim(level) + 0.8f * boost(level)

    /** Unruhe der Flamme um 1: Eine kleine flackert, eine große brennt fast ruhig. */
    fun flicker(level: Float): Float = 1f + 0.5f * dim(level) - 0.8f * boost(level)

    /** Stellung des Rädchens in Grad, im Uhrzeigersinn; bei [LAMP_STANDARD] 0. */
    fun angle(level: Float): Float = (level - LAMP_STANDARD) * SWEEP

    /**
     * Der Finger zieht am linken Rand eines Rädchens mit [radius] um [dy] Pixel (nach unten positiv):
     * Es rollt unter ihm mit, nach oben wird es heller. Am Ende ist ein Anschlag.
     */
    fun turned(level: Float, dy: Float, radius: Float): Float {
        val degrees = -dy / radius * 180f / PI.toFloat()
        return (level + degrees / SWEEP).coerceIn(0f, 1f)
    }
}

/**
 * Schein der Lampe über dem Bildschirm (siehe [Desk.light]) auf dem Buch, abends: nach oben zur
 * Lampe hin warm, weiter weg dunkler, bei hoch gedrehtem Docht ([level], siehe [LampWick]) weniger.
 * Wird mit [BlendMode.SrcAtop] über die Seiten gelegt, damit nur sie getönt werden.
 */
internal fun lampShade(light: Offset, reach: Float, level: Float): Brush {
    val shade = 1f - 0.7f * LampWick.boost(level)
    return Brush.radialGradient(
        0f to Color(0xFFFFB060).copy(alpha = 0.12f),
        0.35f to Color(0xFFFFB060).copy(alpha = 0f),
        0.6f to Color.Black.copy(alpha = 0.12f * shade),
        1f to Color.Black.copy(alpha = 0.36f * shade),
        center = light,
        radius = reach,
    )
}

/**
 * Flackern des Lichts von oben: ein warmer Schimmer, der von der Lampe bei [light] her über Tisch
 * und Buch zieht, im Takt einer Flamme (Zeit [t], siehe [rememberCandleTime]). Tagsüber nur ein
 * Hauch, abends deutlich (issue #56). Ist der Docht verstellt ([level], siehe [LampWick]), werden
 * Tisch und Buch als Ganzes dunkler oder heller; je heller, desto ruhiger das Licht (issue #69).
 */
internal fun DrawScope.drawLampLight(light: Offset, reach: Float, t: Float, dark: Boolean, level: Float) {
    val flame = 1f + (Candle.brightness(t) - 1f) * LampWick.flicker(level)
    drawWick(light, reach, flame, dark, level)
    val warm = LampWick.glow(level) * if (dark) (0.05f + 0.6f * (flame - 1f)).coerceIn(0f, 0.14f)
    else (0.025f + 0.3f * (flame - 1f)).coerceIn(0f, 0.06f)
    drawRect(
        Brush.radialGradient(
            0f to Color(0xFFFFA850).copy(alpha = warm),
            1f to Color(0x00FFA850),
            center = light,
            radius = reach * (0.95f + 0.4f * (flame - 1f)),
        ),
    )
}

/**
 * Licht und Dunkel über allem, wenn der Docht verstellt ist. Dunkler: Schwarz darüber, weiter weg
 * von der Lampe mehr. Heller: Alles wird mit warmem Licht vervielfacht ([BlendMode.ColorDodge]), so
 * bleiben Schrift und Schatten dunkel. Das kann Android ab Version 10; davor kommt etwas Licht dazu.
 */
private fun DrawScope.drawWick(light: Offset, reach: Float, flame: Float, dark: Boolean, level: Float) {
    val dim = LampWick.dim(level)
    val boost = LampWick.boost(level)
    if (dim > 0f) {
        // Brennt die Flamme kurz heller, weicht das Dunkel ein wenig zurück.
        val depth = dim * (1f - 0.8f * (flame - 1f))
        drawRect(
            Brush.radialGradient(
                0f to Color.Black.copy(alpha = (0.2f * depth).coerceIn(0f, 1f)),
                1f to Color.Black.copy(alpha = (0.54f * depth).coerceIn(0f, 1f)),
                center = light,
                radius = reach,
            ),
        )
    }
    if (boost > 0f) {
        val multiplies = BlendMode.ColorDodge.isSupported()
        val strength = boost * flame * if (multiplies) 1f else 0.35f
        val warm = if (dark) Color(0.46f, 0.37f, 0.24f) else Color(0.16f, 0.155f, 0.15f)
        fun lit(part: Float) = (strength * part).let { Color(warm.red * it, warm.green * it, warm.blue * it) }
        drawRect(
            Brush.radialGradient(0f to lit(1f), 1f to lit(0.45f), center = light, radius = reach),
            blendMode = if (multiplies) BlendMode.ColorDodge else BlendMode.Plus,
        )
    }
}
