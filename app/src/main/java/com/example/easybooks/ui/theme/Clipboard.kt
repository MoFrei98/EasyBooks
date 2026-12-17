package com.example.easybooks.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.easybooks.data.BindingFont

/** Farbe des Farbbands der Schreibmaschine. */
internal val TypeInk = Color(0xFF27231F)

/** Blauschwarze Tinte für die Einträge von Hand. */
internal val PenInk = Color(0xFF1C2B5E)

/** Rot für fehlende oder falsche Einträge. */
internal val ErrorInk = Color(0xFFA3261E)

/** Vorgedrucktes auf einem Zettel am Klemmbrett: Schreibmaschine. */
internal val ClipboardTyped: TextStyle
    get() = TextStyle(
        fontFamily = BindingFonts.family(BindingFont.TYPEWRITER),
        fontSize = 10.sp,
        letterSpacing = 0.4.sp,
        color = TypeInk,
    )

/** Von Hand Eingetragenes auf einem Zettel am Klemmbrett. */
internal val ClipboardHand = TextStyle(fontFamily = FontFamily.Cursive, fontSize = 21.sp, lineHeight = 25.sp, color = PenInk)

/** Wo die Messingklammer sitzt: links am quer liegenden, oben am stehenden Klemmbrett. */
internal enum class ClipEdge { START, TOP }

/** So weit ragt die Klammer vom Rand ins Brett. */
private val ClipDepth = 30.dp

/** So lang ist die Klammer am Rand entlang. */
private val ClipLength = 118.dp

/**
 * Klemmbrett aus Hartfaser mit einem Zettel unter einer Messingklammer an der Kante [clip], wie
 * beim Buchbinder (#62) und bei der Meldung einer neuen Version. [fill]: Der Zettel füllt das
 * ganze Brett, sonst ist er so hoch wie sein Inhalt.
 */
@Composable
internal fun Clipboard(
    modifier: Modifier = Modifier,
    clip: ClipEdge = ClipEdge.START,
    fill: Boolean = false,
    spacing: Int = 5,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .shadow(10.dp, shape, clip = false)
            .background(
                Brush.verticalGradient(
                    if (dark) listOf(Color(0xFF4E3522), Color(0xFF34231A)) else listOf(Color(0xFF8A5E3B), Color(0xFF5F3F27)),
                ),
                shape,
            )
            .drawBehind {
                drawRoundRect(Textures.grainBrush, alpha = 0.7f, cornerRadius = CornerRadius(10.dp.toPx()))
                // Kante der Hartfaserplatte
                drawRoundRect(
                    Color.White.copy(alpha = 0.12f),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
            },
    ) {
        // Der Zettel, unter der Klammer eingeklemmt
        val edges = when (clip) {
            ClipEdge.START -> Modifier.padding(start = 10.dp, top = 9.dp, end = 9.dp, bottom = 9.dp)
            ClipEdge.TOP -> Modifier.padding(start = 9.dp, top = 10.dp, end = 9.dp, bottom = 9.dp)
        }
        val inner = when (clip) {
            ClipEdge.START -> Modifier.padding(start = ClipDepth + 8.dp, end = 14.dp, top = 9.dp, bottom = 8.dp)
            ClipEdge.TOP -> Modifier.padding(start = 18.dp, end = 18.dp, top = ClipDepth + 4.dp, bottom = 12.dp)
        }
        Column(
            (if (fill) Modifier.fillMaxSize() else Modifier)
                .then(edges)
                .shadow(2.dp, RectangleShape, clip = false)
                .background(if (dark) Color(0xFFCDBF9F) else Color(0xFFF4EDDC))
                .drawBehind { drawRect(Textures.grainBrush, alpha = 0.35f) }
                .then(inner),
            verticalArrangement = Arrangement.spacedBy(spacing.dp),
            content = content,
        )
        // Klammer aus Messing an der Kante
        when (clip) {
            ClipEdge.START -> Canvas(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .size(ClipDepth, ClipLength),
            ) { drawClip(size.width, size.height) }
            ClipEdge.TOP -> Canvas(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .size(ClipLength, ClipDepth),
            ) {
                // Dieselbe Klammer, um 90° gedreht: Die Druckkante zeigt nach unten zum Zettel.
                translate(left = size.width) {
                    rotate(90f, pivot = Offset.Zero) { drawClip(size.height, size.width) }
                }
            }
        }
    }
}

/**
 * Messingklammer, [w] breit und [h] lang, die Druckkante rechts: Platte mit Nieten, darüber der
 * Bügel.
 */
private fun DrawScope.drawClip(w: Float, h: Float) {
    val r = 5.dp.toPx()
    // Schatten auf Brett und Zettel
    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(2.dp.toPx(), 3.dp.toPx()), Size(w, h), CornerRadius(r))
    drawRoundRect(
        Brush.horizontalGradient(listOf(Palette.BrassDark, Palette.BrassShine, Palette.BrassMid, Palette.BrassDark), startX = 0f, endX = w),
        size = Size(w, h),
        cornerRadius = CornerRadius(r),
    )
    // Gebogene Druckkante zum Zettel hin
    drawLine(Color.Black.copy(alpha = 0.3f), Offset(w - 3.dp.toPx(), r), Offset(w - 3.dp.toPx(), h - r), strokeWidth = 1.5.dp.toPx())
    // Bügel: ein flacher Bogen über der Platte
    val bar = Size(w * 0.42f, h * 0.62f)
    val barTopLeft = Offset(w * 0.14f, (h - bar.height) / 2f)
    drawRoundRect(Color.Black.copy(alpha = 0.3f), barTopLeft + Offset(1.dp.toPx(), 1.5.dp.toPx()), bar, CornerRadius(bar.width / 2f))
    drawRoundRect(
        Brush.horizontalGradient(listOf(Palette.BrassMid, Palette.BrassShine, Palette.BrassDark), startX = barTopLeft.x, endX = barTopLeft.x + bar.width),
        barTopLeft,
        bar,
        CornerRadius(bar.width / 2f),
    )
    // Nieten an beiden Enden
    for (y in floatArrayOf(h * 0.1f, h * 0.9f)) {
        val center = Offset(w * 0.35f, y)
        drawCircle(Palette.BrassDark, radius = 2.6.dp.toPx(), center = center)
        drawCircle(Palette.BrassLight, radius = 1.5.dp.toPx(), center = center - Offset(0.4.dp.toPx(), 0.4.dp.toPx()))
    }
}
