package com.example.easybooks.ui.reader

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.example.easybooks.R
import com.example.easybooks.ui.theme.LampWick
import com.example.easybooks.ui.theme.LocalDarkTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/**
 * Das gezackte Messingrad, mit dem man an einer Öllampe den Docht hoch- und herunterdreht: Es stellt
 * ein, wie hell die Lampe über dem Lesetisch brennt (issue #69). Es sitzt am rechten Bildschirmrand
 * auf einer kurzen Welle, und man sieht es von der Kante, also nur seine Rillen. Nach oben ziehen
 * macht heller, nach unten dunkler; die Rillen laufen mit dem Finger mit und rasten spürbar ein.
 *
 * @param level Stellung des Dochts, 0..1 (siehe [LampWick])
 * @param onTurn neue Stellung, laufend beim Drehen
 * @param onTurned losgelassen: jetzt speichern
 */
@Composable
internal fun LampWheel(
    level: () -> Float,
    onTurn: (Float) -> Unit,
    onTurned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val night = LocalDarkTheme.current
    val haptics = LocalHapticFeedback.current
    val radius = with(LocalDensity.current) { WHEEL_RADIUS.toPx() }
    val currentLevel by rememberUpdatedState(level)
    val currentOnTurn by rememberUpdatedState(onTurn)
    val currentOnTurned by rememberUpdatedState(onTurned)
    val description = stringResource(R.string.lamp_brightness)
    // Neben einer Kameraaussparung oder Navigationsleiste rückt das Rad herein, damit man es greifen kann.
    val inset = WindowInsets.safeDrawing.asPaddingValues().calculateRightPadding(LocalLayoutDirection.current)

    Spacer(
        modifier
            .absoluteOffset(x = -inset)
            .size(TOUCH_WIDTH, WHEEL_RADIUS * 2 + 8.dp)
            // Am Rand beginnt sonst die Zurück-Geste von Android.
            .systemGestureExclusion()
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(currentLevel(), 0f..1f)
                setProgress { value ->
                    currentOnTurn(value.coerceIn(0f, 1f))
                    currentOnTurned()
                    true
                }
            }
            .draggable(
                state = rememberDraggableState { dy ->
                    val before = currentLevel()
                    val after = LampWick.turned(before, dy, radius)
                    if (after != before) {
                        currentOnTurn(after)
                        if (notch(after) != notch(before)) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    }
                },
                orientation = Orientation.Vertical,
                startDragImmediately = true,
                onDragStopped = { currentOnTurned() },
            )
            .drawBehind { drawLampWheel(LampWick.angle(currentLevel()), night) }
    )
}

/** Wie viele Zähne sich seit dem unteren Anschlag vorbeigedreht haben. */
private fun notch(level: Float): Int = floor(level * LampWick.SWEEP / (360f / TEETH)).toInt()

/** Halbmesser des Rads und seine Dicke; davon sieht man nur die Kante. */
private val WHEEL_RADIUS = 52.dp
private val WHEEL_WIDTH = 30.dp

/** So weit ragt die Welle vom Bildschirmrand herein. */
private val SHAFT = 13.dp

/** Breiter als das Rad, damit man es mit dem Daumen trifft. */
private val TOUCH_WIDTH = 64.dp

private const val TEETH = 30

/**
 * Ein Streifen der Radkante zwischen den Höhen [top] und [bottom], um [phi] vom Betrachter
 * weggedreht. [head]: ein Zahnkopf, seine Kanten zeichnen sich ab.
 */
private class Ridge(val phi: Float, val top: Float, val bottom: Float, val color: Color, val head: Boolean)

/** So hell ist das Rad bei [phi]: Zum Rand hin wird es dunkler, so sieht man seine Rundung. */
private fun roundness(phi: Float): Float = (0.34f + 0.66f * cos(phi - 0.4f)).coerceAtLeast(0.1f)

/**
 * Das Rad von der Kante gesehen, um [angle] Grad gedreht (nach oben): Die Zähne sind waagerechte
 * Rillen, die in der Mitte breit sind und nach oben und unten schmaler werden, wo sich das Rad
 * wegkrümmt. Rechts hält es eine Welle, die aus dem Bildschirmrand kommt. Das Licht fällt von oben.
 */
private fun DrawScope.drawLampWheel(angle: Float, night: Boolean) {
    val r = WHEEL_RADIUS.toPx()
    val cy = size.height / 2f
    val right = size.width - SHAFT.toPx()
    val left = right - WHEEL_WIDTH.toPx()
    val shade = if (night) 0.8f else 1f
    fun metal(color: Long) = Color(color).let { Color(it.red * shade, it.green * shade, it.blue * shade) }

    // Schatten auf dem Tisch.
    for (i in 5 downTo 1) {
        val g = (i - 1) * 1.7.dp.toPx()
        drawRoundRect(
            Color.Black.copy(alpha = 0.1f),
            topLeft = Offset(left - g - 1.5.dp.toPx(), cy - r - g + 4.dp.toPx()),
            size = Size(size.width - left + g + 1.5.dp.toPx(), 2f * (r + g)),
            cornerRadius = CornerRadius(4.dp.toPx() + g),
        )
    }

    // Welle mit Bund, dahinter verschwindet sie im Bildschirmrand; links schaut ihr Ende heraus.
    fun rod(x0: Float, x1: Float, half: Float) = drawRect(
        Brush.verticalGradient(
            0f to metal(0xFF5C4118),
            0.24f to metal(0xFFFBE3A4),
            0.45f to metal(0xFFC1923F),
            1f to metal(0xFF2E1D08),
            startY = cy - half,
            endY = cy + half,
        ),
        topLeft = Offset(x0, cy - half),
        size = Size(x1 - x0, 2f * half),
    )
    rod(right, size.width, 7.dp.toPx())
    rod(right, right + 4.dp.toPx(), 13.dp.toPx())
    rod(left - 3.5.dp.toPx(), left, 8.dp.toPx())

    // Die Kante: erst die Streifen am oberen und unteren Rand, zuletzt die vorderen. So verdecken
    // die Zähne, was hinter ihnen liegt.
    val chamfer = 2.2.dp.toPx()
    for (ridge in ridges(cy, r, 0.87f * r, angle, ::metal)) {
        val height = ridge.bottom - ridge.top
        drawRect(ridge.color, Offset(left, ridge.top), Size(right - left, height))
        val round = roundness(ridge.phi)
        if (ridge.head) {
            // Die obere Kante des Zahns blitzt im Licht, unter der unteren liegt Schatten.
            val line = min(0.9.dp.toPx(), height / 2f)
            drawRect(Color(0xFFFFF0C4).copy(alpha = 0.7f * round * shade), Offset(left, ridge.top), Size(right - left, line))
            drawRect(Color.Black.copy(alpha = 0.4f), Offset(left, ridge.bottom - line), Size(right - left, line))
        }
        // Gebrochene Kanten: links fällt etwas Licht darauf, rechts liegen sie im Schatten.
        drawRect(Color(0xFFFFF0C4).copy(alpha = 0.28f * round), Offset(left, ridge.top), Size(chamfer, height))
        drawRect(Color.Black.copy(alpha = 0.35f), Offset(right - chamfer, ridge.top), Size(chamfer, height))
    }
}

/** Die sichtbaren Streifen der Radkante (Zahnköpfe, Flanken, Rillen), die hintersten zuerst. */
private fun ridges(cy: Float, outer: Float, inner: Float, angle: Float, metal: (Long) -> Color): List<Ridge> {
    val step = (2.0 * PI / TEETH).toFloat()
    val quarter = (PI / 2.0).toFloat()
    val start = Math.toRadians(angle.toDouble()).toFloat()
    val dark = metal(0xFF241505)
    val brass = metal(0xFFB3843A)
    val bright = metal(0xFFFFEAB0)
    val list = ArrayList<Ridge>()

    /**
     * Farbe einer Fläche bei [phi], die in Richtung [normal] zeigt (0 = zum Betrachter, 90° = nach
     * oben). [depth]: So viel Licht kommt zwischen den Zähnen noch an.
     */
    fun lit(phi: Float, normal: Float = phi, depth: Float = 1f): Color {
        val light = (0.16f + 0.84f * cos(normal - LIGHT_FROM).coerceAtLeast(0f)) * depth * roundness(phi)
        return if (light < 0.62f) lerp(dark, brass, light / 0.62f) else lerp(brass, bright, (light - 0.62f) / 0.38f * 0.8f)
    }

    /** Fläche vom Winkel [a] (Halbmesser [ra]) hinauf zu [b] ([rb]); zeigt sie nach hinten, sieht man sie nicht. */
    fun face(a: Float, ra: Float, b: Float, rb: Float, color: Color, head: Boolean = false) {
        if (a >= quarter || b <= -quarter) return
        val bottom = cy - ra * sin(a.coerceIn(-quarter, quarter))
        val top = cy - rb * sin(b.coerceIn(-quarter, quarter))
        if (bottom > top) list += Ridge((a + b) / 2f, top, bottom, color, head)
    }

    for (i in 0 until TEETH) {
        var phi = (start + i * step) % (2f * PI.toFloat())
        if (phi > PI) phi -= 2f * PI.toFloat()
        if (phi < -PI) phi += 2f * PI.toFloat()
        if (abs(phi) > quarter + step) continue
        face(phi - 0.68f * step, inner, phi - 0.32f * step, inner, lit(phi - 0.5f * step, depth = 0.2f))
        face(phi - 0.32f * step, inner, phi - 0.17f * step, outer, lit(phi, phi - FLANK, depth = 0.5f))
        face(phi - 0.17f * step, outer, phi + 0.17f * step, outer, lit(phi), head = true)
        face(phi + 0.17f * step, outer, phi + 0.32f * step, inner, lit(phi, phi + FLANK, depth = 0.32f))
    }
    return list.sortedByDescending { abs(it.phi) }
}

/** Woher das Licht kommt: von schräg oben (Bogenmaß über der Blickrichtung). */
private const val LIGHT_FROM = 0.6f

/** So steil stehen die Flanken der Zähne zu ihrem Kopf (Bogenmaß). */
private const val FLANK = 1.05f
