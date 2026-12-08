package com.example.easybooks.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.easybooks.R
import com.example.easybooks.ui.theme.FellEnglish
import com.example.easybooks.ui.theme.LocalDarkTheme
import com.example.easybooks.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Siegel für gelesene Bücher (issue #50): Ein roter Wachsklecks oben rechts auf dem Cover hält
 * einen Papierzettel mit „Beendet“ fest, der schräg nach unten links herabhängt. Das Siegel steht
 * etwas über die Ecke des Rahmens hinaus.
 */
@Composable
internal fun FinishedSeal(modifier: Modifier = Modifier) {
    val dark = LocalDarkTheme.current
    // Abends liegt auch der Zettel im Halbdunkel.
    val paper = if (dark) Color(0xFFCBBB98) else Palette.Parchment
    Box(modifier, contentAlignment = Alignment.TopEnd) {
        // Zettel: Er beginnt unter dem Wachs und hängt von dort nach unten links,
        // am freien Ende mit Kerbe wie ein Anhänger.
        Box(
            Modifier
                .padding(top = SealSize / 2 - TagHeight / 2, end = SealSize / 2)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(1f, 0.5f)
                    rotationZ = -TAG_ANGLE
                }
                .height(TagHeight)
                .shadow(2.dp, TagShape)
                .background(paper, TagShape)
                .padding(start = 12.dp, end = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.book_finished_seal),
                style = TextStyle(fontFamily = FellEnglish, fontSize = 13.sp, lineHeight = 14.sp),
                color = Palette.Ink,
            )
        }
        Canvas(Modifier.size(SealSize)) { drawWaxSeal() }
    }
}

private val SealSize = 32.dp
private val TagHeight = 20.dp

/** So schräg hängt der Zettel (Grad gegen den Uhrzeigersinn). */
private const val TAG_ANGLE = 38f

/** Papierstreifen mit Schwalbenschwanz-Kerbe links. */
private val TagShape = GenericShape { size, _ ->
    val notch = size.height * 0.38f
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    lineTo(notch, size.height / 2f)
    close()
}

/** Erhabener Wachsklecks mit eingeprägtem Ring und Rosette, wie das Siegel auf dem Brief am Lesetisch. */
private fun DrawScope.drawWaxSeal() {
    val r = size.minDimension * 0.42f
    val center = Offset(size.width / 2f, size.height / 2f)
    // Unregelmäßiger Rand, aber bei jedem Buch gleich (kein Zufall beim Neuzeichnen).
    val blob = Path()
    val points = 30
    for (i in 0..points) {
        val a = 2f * PI.toFloat() * i / points
        val rr = r * (1f + 0.06f * sin(3f * a + 0.4f) + 0.035f * sin(7f * a + 1.3f))
        val p = Offset(center.x + rr * cos(a), center.y + rr * sin(a))
        if (i == 0) blob.moveTo(p.x, p.y) else blob.lineTo(p.x, p.y)
    }
    blob.close()
    val unit = r / 13f

    // Schatten und Wachsrand
    translate(0.8f * unit, 1.4f * unit) { drawPath(blob, Color.Black.copy(alpha = 0.35f)) }
    drawPath(blob, Color(0xFF5C140C))
    translate(-0.4f * unit, -0.8f * unit) {
        drawPath(
            blob,
            Brush.radialGradient(
                0f to Color(0xFFC0402C),
                0.5f to Color(0xFF962A1C),
                1f to Color(0xFF6A1A10),
                center = center + Offset(-0.35f * r, -0.4f * r),
                radius = r * 1.7f,
            ),
        )
        // Eingeprägter Ring: Schatten oben links, Licht unten rechts
        val ring = r * 0.68f
        drawCircle(Color(0x90400C06), ring, center + Offset(-0.3f * unit, -0.3f * unit), style = Stroke(1.1f * unit))
        drawCircle(Color(0x60FF9A80), ring, center + Offset(0.3f * unit, 0.4f * unit), style = Stroke(0.6f * unit))
        // Rosette
        for (i in 0 until 6) {
            val a = 2f * PI.toFloat() * i / 6
            val p = center + Offset(3.3f * unit * cos(a), 3.3f * unit * sin(a))
            drawCircle(Color(0x80400C06), 1.7f * unit, p + Offset(-0.25f * unit, -0.25f * unit))
            drawCircle(Color(0xFF8E2A1E), 1.3f * unit, p + Offset(0.15f * unit, 0.15f * unit))
        }
        drawCircle(Color(0xFFA8382A), 1.5f * unit, center)
        // Glanzlicht
        drawOval(
            Color.White.copy(alpha = 0.35f),
            topLeft = center + Offset(-0.72f * r, -0.78f * r),
            size = Size(0.5f * r, 0.26f * r),
        )
    }
}
