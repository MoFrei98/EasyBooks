package com.example.easybooks.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.easybooks.R

/**
 * Messingschild, wie es in alten Bibliotheken an den Regalen hängt: gegossene Platte mit
 * abgeschrägter Kante, eine Schraube links und rechts, die Schrift eingraviert. Das gewählte
 * Schild leuchtet warm, als hielte man eine Kerze davor; das Licht flackert leise.
 */
@Composable
internal fun ShelfSign(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDarkTheme.current
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(SIGN_LIGHT_MS), label = "candle")
    val flame = rememberFlicker(selected)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(90), label = "press")
    Box(
        modifier
            .graphicsLayer {
                // Beim Drücken gibt das Schild ein wenig nach.
                val s = 1f - 0.035f * press
                scaleX = s
                scaleY = s
            }
            .drawBehind { drawShelfSign(lit, flame(), dark) }
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .heightIn(min = 38.dp)
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Engraved(text, SignType, ink = lerp(EngravingInk, EngravingInkLit, lit), shine = EngravingShine.copy(alpha = 0.45f + 0.3f * lit))
    }
}

/**
 * Messingschild zum Lesen, ohne Knopf, etwa auf der Schublade in der Buchbinderei: dieselbe
 * Platte mit Schrauben und eingravierter Schrift wie [ShelfSign], leicht poliert.
 */
@Composable
internal fun BrassLabel(text: String, modifier: Modifier = Modifier) {
    val dark = LocalDarkTheme.current
    Box(
        modifier
            .drawBehind { drawShelfSign(lit = LABEL_SHINE, flame = 1f, dark = dark) }
            .heightIn(min = 34.dp)
            .padding(start = 22.dp, end = 22.dp, top = 7.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Engraved(text, SignType, ink = lerp(EngravingInk, EngravingInkLit, LABEL_SHINE), shine = EngravingShine.copy(alpha = 0.55f))
    }
}

/** So blank ist ein [BrassLabel] (0 = matt wie ein Regalschild, 1 = im Kerzenschein). */
private const val LABEL_SHINE = 0.3f

/**
 * Gegossenes Bronzeschild zum Hinzufügen eines Buchs: ein liegendes Oval mit wulstigem Rand und
 * Grünspan in den Vertiefungen, darauf erhaben ein Plus und ein aufgeschlagenes Buch aus
 * poliertem Messing.
 */
@Composable
internal fun AddBookSign(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDarkTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(90), label = "press")
    val book = painterResource(R.drawable.ic_book)
    Box(
        modifier
            .size(width = 112.dp, height = 70.dp)
            .graphicsLayer {
                val s = 1f - 0.05f * press
                scaleX = s
                scaleY = s
            }
            .drawBehind { drawCastPlate(press, dark) }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmbossedPlus(Modifier.size(20.dp))
            Spacer(Modifier.width(7.dp))
            EmbossedIcon(book, 34.dp)
        }
    }
}

private val SignType = TextStyle(fontFamily = FellEnglishSc, fontSize = 15.sp, lineHeight = 18.sp, letterSpacing = 0.03.em)

private val EngravingInk = Color(0xFF2B1B08)
private val EngravingInkLit = Color(0xFF3A1E05)
private val EngravingShine = Color(0xFFFFF1C8)

/** So lange braucht das Licht, um von einem Schild zum anderen zu wandern. */
private const val SIGN_LIGHT_MS = 450

/** Eingravierte Schrift: dunkle Rille, darunter eine feine Lichtkante. */
@Composable
private fun Engraved(text: String, style: TextStyle, ink: Color, shine: Color) {
    Box {
        Text(text, style = style, color = shine, maxLines = 1, modifier = Modifier.offset(y = 0.8.dp))
        Text(text, style = style, color = ink, maxLines = 1)
    }
}

/**
 * Leises Kerzenflackern (um 1) für ein leuchtendes Schild; ohne Licht steht es still, damit
 * keine Animation umsonst läuft.
 */
@Composable
private fun rememberFlicker(burning: Boolean): () -> Float {
    val time = rememberCandleTime(burning)
    return { if (burning) Candle.brightness(time()) else 1f }
}

/** Lagen des Kerzenscheins um das Schild (je mehr, desto weicher). */
private const val GLOW_LAYERS = 6

/** Messingplatte mit Fase, zwei Schrauben, Schatten; [lit] = Kerzenschein (0..1), [flame] flackert. */
private fun DrawScope.drawShelfSign(lit: Float, flame: Float, dark: Boolean) {
    val w = size.width
    val h = size.height
    val r = CornerRadius(3.dp.toPx())
    val night = if (dark) 0.72f else 1f

    // Warmer Schein um das Schild, als stünde eine Kerze davor: nach außen weich auslaufend.
    if (lit > 0f) {
        val glow = lit * flame
        val reach = 12.dp.toPx()
        for (i in GLOW_LAYERS downTo 1) {
            val g = reach * i / GLOW_LAYERS
            drawRoundRect(
                Color(0xFFFFB24D).copy(alpha = (if (dark) 0.16f else 0.13f) * glow),
                topLeft = Offset(-g, -g * 0.7f + 2.dp.toPx()),
                size = Size(w + 2f * g, h + 1.4f * g),
                cornerRadius = CornerRadius(r.x + g),
            )
        }
    }
    // Schatten an der Wand.
    for (i in 3 downTo 1) {
        val grow = i * 1.2.dp.toPx()
        drawRoundRect(
            Color.Black.copy(alpha = 0.12f),
            topLeft = Offset(-grow * 0.5f, 1.5.dp.toPx() - grow * 0.3f),
            size = Size(w + grow, h + grow),
            cornerRadius = CornerRadius(r.x + grow),
        )
    }
    // Die Platte: matt gewordenes Messing, im Kerzenschein hell und warm.
    fun metal(dull: Color, bright: Color) = lerp(dull, bright, lit).let { Color(it.red * night, it.green * night, it.blue * night) }
    drawRoundRect(
        Brush.verticalGradient(
            0f to metal(Color(0xFF9E8650), Color(0xFFFFF0C2)),
            0.45f to metal(Color(0xFF786030), Color(0xFFF2C66A)),
            1f to metal(Color(0xFF4C391B), Color(0xFFB4822F)),
        ),
        cornerRadius = r,
    )
    drawRoundRect(Textures.grainBrush, cornerRadius = r, alpha = 0.35f, blendMode = BlendMode.Multiply)
    // Gebürstet: feine waagerechte Striche.
    val streak = 0.5.dp.toPx()
    var y = 2.dp.toPx()
    var k = 0
    while (y < h - 2.dp.toPx()) {
        val a = 0.05f + 0.05f * ((k * 7919) % 5) / 4f
        drawLine(Color.White.copy(alpha = a * (0.6f + 0.4f * lit)), Offset(3.dp.toPx(), y), Offset(w - 3.dp.toPx(), y), strokeWidth = streak)
        y += 2.3.dp.toPx() + (k % 3) * 0.6.dp.toPx()
        k++
    }
    // Lichtfleck der Kerze auf dem polierten Metall.
    if (lit > 0f) {
        drawRoundRect(
            Brush.radialGradient(
                0f to Color(0xFFFFF6DC).copy(alpha = 0.55f * lit * flame),
                1f to Color.Transparent,
                center = Offset(w * (0.42f + 0.04f * (flame - 1f) * 10f), h * 0.35f),
                radius = w * 0.45f,
            ),
            cornerRadius = r,
        )
    }
    // Fase: oben und links hell, unten und rechts dunkel, außen eine dunkle Kante.
    val bevel = 1.2.dp.toPx()
    drawLine(Color(0xB0FFF4D6), Offset(r.x, bevel), Offset(w - r.x, bevel), strokeWidth = bevel)
    drawLine(Color(0x70FFF4D6), Offset(bevel, r.y), Offset(bevel, h - r.y), strokeWidth = bevel)
    drawLine(Color(0x80000000), Offset(r.x, h - bevel), Offset(w - r.x, h - bevel), strokeWidth = bevel)
    drawLine(Color(0x60000000), Offset(w - bevel, r.y), Offset(w - bevel, h - r.y), strokeWidth = bevel)
    drawRoundRect(Color(0xFF3B2A10), cornerRadius = r, style = Stroke(width = 0.9.dp.toPx()))
    // Eingravierter Rahmen.
    val inset = 4.5.dp.toPx()
    val frame = Rect(inset, inset, w - inset, h - inset)
    drawRoundRect(EngravingShine.copy(alpha = 0.35f), topLeft = frame.topLeft + Offset(0f, 0.7.dp.toPx()), size = frame.size, cornerRadius = CornerRadius(1.5.dp.toPx()), style = Stroke(0.7.dp.toPx()))
    drawRoundRect(Color(0x99301E08), topLeft = frame.topLeft, size = frame.size, cornerRadius = CornerRadius(1.5.dp.toPx()), style = Stroke(0.7.dp.toPx()))
    // Schrauben links und rechts, die Schlitze schief, wie von Hand eingedreht.
    val screw = 2.6.dp.toPx()
    drawScrew(Offset(inset + 6.5.dp.toPx(), h / 2f), screw, 35f, lit)
    drawScrew(Offset(w - inset - 6.5.dp.toPx(), h / 2f), screw, -20f, lit)
}

/** Eine kleine Schlitzschraube aus Messing bei [center]. */
private fun DrawScope.drawScrew(center: Offset, radius: Float, angle: Float, lit: Float) {
    drawCircle(Color(0x66000000), radius + 0.8.dp.toPx(), center + Offset(0.4.dp.toPx(), 0.7.dp.toPx()))
    drawCircle(
        Brush.radialGradient(
            0f to lerp(Color(0xFFE2C98C), Color(0xFFFFF0C4), lit),
            1f to lerp(Color(0xFF5E4520), Color(0xFF8E6224), lit),
            center = center - Offset(radius * 0.35f, radius * 0.35f),
            radius = radius * 1.4f,
        ),
        radius,
        center,
    )
    rotate(angle, center) {
        drawLine(Color(0xCC2A1A08), center - Offset(radius * 0.8f, 0f), center + Offset(radius * 0.8f, 0f), strokeWidth = 0.7.dp.toPx())
    }
}

/** Gegossenes Bronze-Oval mit wulstigem Rand, Grünspan und zwei Nieten; [press] drückt es dunkler. */
private fun DrawScope.drawCastPlate(press: Float, dark: Boolean) {
    val w = size.width
    val h = size.height
    val night = if (dark) 0.8f else 1f
    fun bronze(c: Color) = Color(c.red * night * (1f - 0.12f * press), c.green * night * (1f - 0.12f * press), c.blue * night * (1f - 0.12f * press))
    // Schatten darunter.
    for (i in 4 downTo 1) {
        val g = i * 1.6.dp.toPx()
        drawOval(Color.Black.copy(alpha = 0.1f), topLeft = Offset(-g * 0.5f, 2.5.dp.toPx() - g * 0.2f), size = Size(w + g, h + g))
    }
    // Wulstiger Rand: dunkle Bronze, oben links vom Licht getroffen.
    drawOval(
        Brush.linearGradient(
            0f to bronze(Color(0xFFD9A863)),
            0.45f to bronze(Color(0xFF8A5A2A)),
            1f to bronze(Color(0xFF3A230F)),
            start = Offset(0f, 0f),
            end = Offset(w * 0.7f, h),
        ),
    )
    drawOval(Color(0xFF2A190A), style = Stroke(0.9.dp.toPx()))
    // Vertieftes Feld mit Grünspan.
    val rim = 6.dp.toPx()
    val field = Rect(rim, rim, w - rim, h - rim)
    drawOval(
        Brush.radialGradient(
            0f to bronze(Color(0xFF7B6A45)),
            0.7f to bronze(Color(0xFF4E5A3E)),
            1f to bronze(Color(0xFF2E3A2A)),
            center = field.center - Offset(0f, field.height * 0.12f),
            radius = field.width * 0.62f,
        ),
        topLeft = field.topLeft,
        size = field.size,
    )
    drawOval(Textures.grainBrush, topLeft = field.topLeft, size = field.size, alpha = 0.5f, blendMode = BlendMode.Multiply)
    // Innenkante: oben im Schatten des Rands, unten vom Licht getroffen.
    drawArc(Color(0x99000000), 180f, 180f, false, topLeft = field.topLeft, size = field.size, style = Stroke(1.6.dp.toPx()))
    drawArc(Color(0x66FFE2A8), 0f, 180f, false, topLeft = field.topLeft, size = field.size, style = Stroke(1.dp.toPx()))
    // Nieten links und rechts im Rand.
    for (x in listOf(rim * 0.55f, w - rim * 0.55f)) {
        val c = Offset(x, h / 2f)
        val rr = 2.2.dp.toPx()
        drawCircle(Color(0x80000000), rr + 0.6.dp.toPx(), c + Offset(0.4.dp.toPx(), 0.6.dp.toPx()))
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFF3D9A0), bronze(Color(0xFF6B4420))), center = c - Offset(rr * 0.4f, rr * 0.4f), radius = rr * 1.5f),
            rr,
            c,
        )
    }
}

/** Polierter Messingguss für erhabene Zeichen auf dem Bronzeschild. */
private val RaisedBrass: Brush = Brush.verticalGradient(
    0f to Color(0xFFFFF0C0),
    0.4f to Color(0xFFE2B862),
    1f to Color(0xFF9A6E2A),
)

/** Ein Zeichen erhaben gegossen: Schatten nach rechts unten, Lichtkante oben links, Messingfläche. */
@Composable
private fun EmbossedIcon(painter: Painter, size: Dp) {
    Box(Modifier.size(size)) {
        Icon(painter, null, tint = Color(0xB0140C04), modifier = Modifier.size(size).offset(1.dp, 1.6.dp))
        Icon(painter, null, tint = Color(0xCCFFF6DA), modifier = Modifier.size(size).offset((-0.7).dp, (-0.7).dp))
        Icon(
            painter,
            null,
            tint = Color.White,
            modifier = Modifier
                .size(size)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(RaisedBrass, blendMode = BlendMode.SrcIn)
                },
        )
    }
}

/** Ein erhabenes Plus aus Messing, mit gerundeten Enden. */
@Composable
private fun EmbossedPlus(modifier: Modifier) {
    Canvas(modifier) {
        val bar = size.minDimension * 0.24f
        fun plus(offset: Offset): Path = Path().apply {
            val c = center + offset
            val l = size.minDimension / 2f
            addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(c.x - l, c.y - bar / 2f, c.x + l, c.y + bar / 2f), CornerRadius(bar / 2f)))
            addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(c.x - bar / 2f, c.y - l, c.x + bar / 2f, c.y + l), CornerRadius(bar / 2f)))
        }
        drawPath(plus(Offset(1.dp.toPx(), 1.6.dp.toPx())), Color(0xB0140C04))
        drawPath(plus(Offset(-0.7.dp.toPx(), -0.7.dp.toPx())), Color(0xCCFFF6DA))
        drawPath(plus(Offset.Zero), RaisedBrass)
    }
}
