package com.example.easybooks.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.easybooks.ui.theme.LocalReaderColors
import com.example.easybooks.ui.theme.ReaderColors
import com.example.easybooks.ui.theme.Textures
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val MAX_SHEETS = 3

/** Größte Zahl der Blattlagen im Buchblock unter einer Seite im aufgeschlagenen Buch. */
private const val MAX_BLOCK_LAYERS = 7

/** Abstand der Blattlagen im Buchblock. */
private val BlockStep = 1.4.dp

/**
 * So weit stehen Einband und Buchblock des aufgeschlagenen Buchs außen, oben und unten über die
 * Seite hinaus. Der feste Buchdeckel ist genauso groß (issue #46).
 */
internal val BindingOverhang = BlockStep * MAX_BLOCK_LAYERS + 5.dp

/** Lage einer Seite im aufgeschlagenen Buch. */
internal enum class PageSide {
    /** Einzelne Seite: Blattkanten links und rechts, Bundsteg links. */
    SINGLE,

    /** Linke Seite: gelesene Blätter links, Bundsteg rechts. */
    LEFT,

    /** Rechte Seite: noch zu lesende Blätter rechts, Bundsteg links. */
    RIGHT,

    /** Fester Buchdeckel des geschlossenen Buchs (erste Seite, wenn sie ein Bild ist). */
    COVER,
}

/** Platz außen (und oben/unten) für Einband und Buchblock, wenn ein aufgeschlagenes Buch daliegt. */
internal val BookOuterMargin = 18.dp
internal val BookVerticalMargin = 18.dp

/** Rechteck, das um [inset] kleiner ist: Schatten und Grund unter ausgefransten Kanten. */
private class InsetRectangle(private val inset: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val i = with(density) { inset.toPx() }
        return Outline.Rectangle(Rect(i, i, size.width - i, size.height - i))
    }
}

/**
 * Zeichnet eine Seite als Blatt Papier.
 *
 * - Schatten unter dem Blatt
 * - Blattkanten links (schon gelesen) und rechts (noch zu lesen), je nach Fortschritt
 * - Schattierung am Bundsteg (linker Rand), wie bei einem aufgeschlagenen Buch
 * - [dim]: Abdunkeln, solange die Seite noch von der umgeblätterten Seite bedeckt ist (0..1)
 * - [aged]: Die Seite ist auf altes Papier mit ausgefransten Kanten gedruckt. Schatten und Grund
 *   liegen dann etwas innen, damit die Ausfransung sichtbar bleibt.
 * - [side] links oder rechts: Die Seite liegt in einem aufgeschlagenen Buch. Darunter sind der
 *   Buchblock und der Ledereinband zu sehen, am Bundsteg ist die Seite bündig, damit sich linke
 *   und rechte Seite beim Weitergleiten zu einem Buch zusammenfügen.
 * - [spine] Lage des Bundstegs im aufgeschlagenen Buch: 0 = links (rechte Seite), 1 = rechts
 *   (linke Seite). Beim Umblättern wandert er mit, damit das Buch nicht plötzlich die Richtung
 *   wechselt. Ohne Angabe folgt er aus [side].
 */
@Composable
internal fun Paper(
    paperColor: Color,
    darkPaper: Boolean,
    readFraction: Float,
    dim: () -> Float,
    modifier: Modifier = Modifier,
    aged: Boolean = false,
    side: PageSide = PageSide.SINGLE,
    spine: () -> Float = { if (side == PageSide.LEFT) 1f else 0f },
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalReaderColors.current
    // Der Einband hat das Leder, das der Buchbinder gewählt hat (issue #58).
    val leather = LocalCoverDesign.current.leather
    if (side == PageSide.COVER) {
        CoverBoard(darkPaper, dim, modifier, content)
        return
    }
    val book = side != PageSide.SINGLE
    val spineAlpha = when {
        book && darkPaper -> 0.5f
        book -> 0.3f
        darkPaper -> 0.35f
        else -> 0.13f
    }
    val leftSheets = if (side == PageSide.RIGHT) 0 else ceil(MAX_SHEETS * readFraction).toInt().coerceIn(0, MAX_SHEETS)
    val rightSheets = if (side == PageSide.LEFT) 0 else ceil(MAX_SHEETS * (1f - readFraction)).toInt().coerceIn(0, MAX_SHEETS)
    val ground: Shape = if (aged) InsetRectangle(FrayDepth) else RectangleShape
    // Schatten am Bundsteg und Abdunkeln nur auf dem Papier, nicht in den ausgefransten Lücken.
    val overlay = if (aged) BlendMode.SrcAtop else BlendMode.SrcOver

    Box(
        modifier
            .drawBehind {
                if (book) {
                    // Linke Seiten: gelesene Blätter darunter; rechte Seiten: die noch zu lesenden.
                    val s = spine().coerceIn(0f, 1f)
                    val right = blockLayers(1f - readFraction)
                    val layers = (right + (blockLayers(readFraction) - right) * s).roundToInt()
                    drawOpenBook(colors, spine = s, layers = layers, dark = darkPaper, leather = leather)
                } else {
                    // Bei ausgefransten Kanten oben und unten nicht hervorschauen lassen.
                    drawSheetEdges(colors, leftSheets, rightSheets, if (aged) FrayDepth.toPx() else 0f)
                }
            }
            .shadow(3.dp, ground, clip = !aged)
            .graphicsLayer { if (aged) compositingStrategy = CompositingStrategy.Offscreen }
            .background(paperColor, ground)
            .drawWithContent {
                drawContent()
                if (book) {
                    // Der Schatten am Bundsteg wandert beim Umblättern mit dem Bundsteg.
                    val s = spine().coerceIn(0f, 1f)
                    if (s < 1f) drawSpineShade(colors.shade, spineAlpha * (1f - s), onRight = false, widthFraction = 0.075f, blendMode = overlay)
                    if (s > 0f) drawSpineShade(colors.shade, spineAlpha * s, onRight = true, widthFraction = 0.075f, blendMode = overlay)
                } else {
                    drawSpineShade(colors.shade, spineAlpha, onRight = false, widthFraction = 0.045f, blendMode = overlay)
                }
                val d = dim()
                if (d > 0f) drawRect(colors.shade, alpha = 0.22f * d, blendMode = overlay)
            },
        content = content,
    )
}

/** Der Buchdeckel liegt auf dem geschlossenen Buch: abgerundet, ohne Papiergrund und Bundsteg. */
@Composable
private fun CoverBoard(
    dark: Boolean,
    dim: () -> Float,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalReaderColors.current
    val leather = LocalCoverDesign.current.leather
    val shape = RoundedCornerShape(topStart = 1.5.dp, bottomStart = 1.5.dp, topEnd = 5.dp, bottomEnd = 5.dp)
    Box(
        modifier
            .drawBehind { drawClosedBook(colors, dark, leather) }
            .shadow(2.dp, shape)
            .drawWithContent {
                drawContent()
                val d = dim()
                if (d > 0f) drawRect(colors.shade, alpha = 0.22f * d)
            },
        content = content,
    )
}

/**
 * Das geschlossene Buch unter dem Deckel: rechts und unten sieht man den Buchblock und den
 * hinteren Deckel, dazu den Schatten auf dem Tisch.
 */
private fun DrawScope.drawClosedBook(colors: ReaderColors, dark: Boolean, binding: Leather) {
    val w = size.width
    val h = size.height
    val depth = 7.dp.toPx()
    val radius = CornerRadius(5.dp.toPx())
    // Schatten auf dem Tisch.
    val step = 1.6.dp.toPx()
    for (i in 7 downTo 1) {
        drawRoundRect(
            Color.Black.copy(alpha = 0.07f),
            topLeft = Offset(-i * step * 0.3f, -i * step * 0.5f + 2.dp.toPx()),
            size = Size(w + depth + i * step * 1.3f, h + depth + i * step * 1.5f),
            cornerRadius = CornerRadius(radius.x + i * step),
        )
    }
    // Hinterer Deckel, um die Buchdicke nach rechts unten versetzt.
    val leather = listOf(Color(binding.top(dark)), binding.edge(dark))
    drawRoundRect(
        Brush.linearGradient(leather, start = Offset(0f, 0f), end = Offset(w, h)),
        topLeft = Offset(depth * 0.55f, depth),
        size = Size(w, h),
        cornerRadius = radius,
    )
    // Buchblock dazwischen: Papierkanten mit feinen Linien.
    val block = Rect(depth * 0.25f, depth * 0.45f, w + depth * 0.4f, h + depth * 0.8f)
    drawRect(colors.paperEdge, topLeft = block.topLeft, size = block.size)
    val line = lerp(colors.paperEdge, Color.Black, 0.3f).copy(alpha = 0.55f)
    var y = h
    while (y < block.bottom) {
        drawLine(line, Offset(block.left, y), Offset(block.right, y), strokeWidth = 0.5.dp.toPx())
        y += 1.3.dp.toPx()
    }
    var x = w
    while (x < block.right) {
        drawLine(line, Offset(x, block.top), Offset(x, block.bottom), strokeWidth = 0.5.dp.toPx())
        x += 1.3.dp.toPx()
    }
}

private fun DrawScope.drawSheetEdges(colors: ReaderColors, left: Int, right: Int, vInset: Float) {
    val step = 2.dp.toPx()
    val inset = 1.dp.toPx()
    val line = 0.6.dp.toPx()
    fun sheet(i: Int, direction: Float) {
        val dx = i * step * direction
        val dy = i * inset + vInset
        drawRect(colors.paperEdge, topLeft = Offset(dx, dy), size = Size(size.width, size.height - 2 * dy))
        val x = if (direction > 0) size.width + dx - line / 2 else dx + line / 2
        drawLine(
            color = colors.shade.copy(alpha = 0.18f),
            start = Offset(x, dy),
            end = Offset(x, size.height - dy),
            strokeWidth = line,
        )
    }
    // Von außen nach innen zeichnen, damit nähere Blätter die äußeren überdecken.
    for (i in right downTo 1) sheet(i, direction = 1f)
    for (i in left downTo 1) sheet(i, direction = -1f)
}

/**
 * Das aufgeschlagene Buch unter einer Seite: Schatten auf dem Tisch, Ledereinband und der
 * Buchblock aus übereinanderliegenden Blättern. Außen, oben und unten steht beides über die
 * Seite hinaus, am Bundsteg schließt es bündig ab (dort liegt die andere Buchhälfte).
 *
 * Der Einband steht immer gleich weit über, egal wie dick der Buchblock gerade ist. So passen
 * linke und rechte Buchhälfte am Bundsteg immer genau zusammen.
 *
 * @param spine Lage des Bundstegs: 0 = links (rechte Buchhälfte), 1 = rechts (linke Buchhälfte).
 *   Dazwischen wandert der Überstand des Einbands von der einen auf die andere Seite.
 * @param layers Blattlagen des Buchblocks unter der Seite (siehe [blockLayers])
 */
private fun DrawScope.drawOpenBook(colors: ReaderColors, spine: Float, layers: Int, dark: Boolean, leather: Leather) {
    val w = size.width
    val h = size.height
    val step = BlockStep.toPx()
    val cover = BindingOverhang.toPx()
    val shadowStep = 1.6.dp.toPx()
    // Wie weit das Buch links und rechts übersteht (1 = ganz, 0 = bündig am Bundsteg).
    val outLeft = spine
    val outRight = 1f - spine

    /** Fläche, die oben und unten um [grow] und außen (je nach Bundsteg) über die Seite hinausgeht. */
    fun outer(grow: Float): Rect = Rect(-grow * outLeft, -grow, w + grow * outRight, h + grow)

    // Am Bundsteg wird abgeschnitten; je weiter er wandert, desto mehr Buch ist dort zu sehen.
    val reach = cover + 8 * shadowStep
    clipRect(left = -reach * outLeft, top = -10_000f, right = w + reach * outRight, bottom = 10_000f) {
        // Weicher Schatten des Buchs auf dem Tisch; am Bundsteg wie der Einband über den Rand
        // hinaus, sonst hätte er dort eine Kerbe zwischen den Buchhälften.
        val extra = 24.dp.toPx()
        for (i in 7 downTo 1) {
            val r = outer(cover + i * shadowStep)
            val shadow = Rect(r.left - extra * outRight, r.top, r.right + extra * outLeft, r.bottom)
            drawRoundRect(
                Color.Black.copy(alpha = 0.07f),
                topLeft = shadow.topLeft + Offset(0f, 1.5.dp.toPx()),
                size = shadow.size,
                cornerRadius = CornerRadius(6.dp.toPx() + i * shadowStep),
            )
        }
        // Einband aus Leder, außen abgerundet; am Bundsteg über den Rand hinaus, damit dort
        // keine Rundung zu sehen ist.
        val c = outer(cover)
        val binding = Rect(c.left - extra * outRight, c.top, c.right + extra * outLeft, c.bottom)
        drawRoundRect(
            Brush.linearGradient(
                listOf(Color(leather.top(dark)), Color(leather.bottom(dark))),
                start = binding.topLeft,
                end = binding.bottomRight,
            ),
            topLeft = binding.topLeft,
            size = binding.size,
            cornerRadius = CornerRadius(4.dp.toPx()),
        )
        drawRect(Textures.grainBrush, topLeft = binding.topLeft, size = binding.size, alpha = 0.9f)
        // Feine Goldlinie entlang der Einbandkante.
        val gold = if (dark) Color(0xFF8C7445) else Color(0xFFC9A55A)
        val g = outer(cover - 2.dp.toPx())
        drawRoundRect(
            gold.copy(alpha = 0.55f),
            topLeft = Offset(g.left - extra * outRight, g.top),
            size = Size(g.width + extra * (outLeft + outRight), g.height),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx()),
        )
        // Buchblock: Blätter von außen nach innen, jedes Blatt ein Stück kleiner.
        val light = colors.paperEdge
        val shade = lerp(colors.paperEdge, Color.Black, 0.25f)
        for (i in layers downTo 1) {
            val r = outer(i * step)
            drawRect(if (i % 2 == 0) light else lerp(light, shade, 0.5f), topLeft = r.topLeft, size = r.size)
            // Dunkle Kante jedes Blatts außen, oben und unten.
            val line = 0.6.dp.toPx()
            val edge = shade.copy(alpha = 0.6f)
            drawRect(edge, topLeft = r.topLeft, size = Size(r.width, line))
            drawRect(edge, topLeft = Offset(r.left, r.bottom - line), size = Size(r.width, line))
            if (outLeft > 0f) drawRect(edge, topLeft = Offset(r.left, r.top), size = Size(line, r.height), alpha = outLeft)
            if (outRight > 0f) drawRect(edge, topLeft = Offset(r.right - line, r.top), size = Size(line, r.height), alpha = outRight)
        }
    }
}

/** Blattlagen des Buchblocks auf einer Seite des Buchs mit dem Anteil [fraction] (0..1) der Blätter. */
private fun blockLayers(fraction: Float): Int = (2 + (5 * fraction).roundToInt()).coerceIn(2, MAX_BLOCK_LAYERS)

private fun DrawScope.drawSpineShade(
    shade: Color,
    alpha: Float,
    onRight: Boolean,
    widthFraction: Float,
    blendMode: BlendMode,
) {
    val width = size.width * widthFraction
    val start = if (onRight) size.width else 0f
    val end = if (onRight) size.width - width else width
    drawRect(
        brush = Brush.horizontalGradient(
            0f to shade.copy(alpha = alpha),
            0.35f to shade.copy(alpha = alpha * 0.35f),
            1f to Color.Transparent,
            startX = start,
            endX = end,
        ),
        topLeft = Offset(if (onRight) size.width - width else 0f, 0f),
        size = Size(width, size.height),
        blendMode = blendMode,
    )
}
