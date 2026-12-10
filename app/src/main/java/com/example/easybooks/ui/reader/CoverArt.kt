package com.example.easybooks.ui.reader

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.example.easybooks.data.BackOrnament
import com.example.easybooks.data.Binding
import com.example.easybooks.data.BindingColor
import com.example.easybooks.data.Book
import com.example.easybooks.data.CoverSize
import com.example.easybooks.data.FrontOrnament
import com.example.easybooks.ui.theme.BindingFonts
import com.example.easybooks.ui.theme.Textures
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Wie ein Buch gebunden ist (issue #58): sein [Binding] und was auf den Deckel geprägt wird. Ohne
 * [title] bleibt der Deckel ohne Schrift (so sahen die Bücher vor dem Buchbinder aus).
 */
internal data class CoverDesign(
    val binding: Binding,
    val title: String? = null,
    val author: String? = null,
    /** Schrift der Prägung ([Binding.coverFont]); nötig, sobald es einen [title] gibt. */
    val face: Typeface? = null,
) {
    val leather: Leather get() = Leather.of(binding.color)

    companion object {
        val CLASSIC = CoverDesign(Binding.CLASSIC)
    }
}

/** Einband des Buchs, das der Reader zeigt. */
internal val LocalCoverDesign = staticCompositionLocalOf { CoverDesign.CLASSIC }

/** Einband für [book], mit Titel und Autor zum Prägen. */
@Composable
internal fun rememberCoverDesign(book: Book): CoverDesign =
    rememberCoverDesign(book.binding, book.title, book.author)

@Composable
internal fun rememberCoverDesign(binding: Binding, title: String?, author: String?): CoverDesign {
    val context = LocalContext.current
    return remember(binding, title, author) {
        CoverDesign(binding, title?.trim()?.ifEmpty { null }, author, BindingFonts.typeface(context, binding.coverFont))
    }
}

/** Farben eines Leders: Fläche (hell nach dunkel), Futter an den Innenseiten und Kanten, je Tag und Nacht. */
internal class Leather(
    private val light: Long,
    private val deep: Long,
    private val nightLight: Long,
    private val nightDeep: Long,
    private val lining: Long,
    private val nightLining: Long,
    private val edge: Long,
    private val nightEdge: Long,
) {
    fun top(dark: Boolean): Int = (if (dark) nightLight else light).toInt()
    fun bottom(dark: Boolean): Int = (if (dark) nightDeep else deep).toInt()
    fun lining(dark: Boolean): Int = (if (dark) nightLining else lining).toInt()
    fun edge(dark: Boolean): Color = Color((if (dark) nightEdge else edge).toInt())

    companion object {
        private val GREEN = Leather(0xFF34593A, 0xFF1E3823, 0xFF1C3320, 0xFF0E1A10, 0xFF2A4A30, 0xFF122216, 0xFF1B3020, 0xFF0E1A10)
        private val BORDEAUX = Leather(0xFF7E2B26, 0xFF4A1512, 0xFF4A1A17, 0xFF260C0A, 0xFF5E201C, 0xFF2E0F0D, 0xFF3A110F, 0xFF200908)
        private val MAHOGANY = Leather(0xFF6E4227, 0xFF3E2414, 0xFF402716, 0xFF20130A, 0xFF553320, 0xFF2A190F, 0xFF34200F, 0xFF1C1008)
        private val NAVY = Leather(0xFF2E4770, 0xFF16253D, 0xFF1B2B44, 0xFF0C1522, 0xFF22385A, 0xFF111C2E, 0xFF14223A, 0xFF0A111E)
        private val BLACK = Leather(0xFF3A3430, 0xFF181513, 0xFF221E1C, 0xFF0C0A09, 0xFF2A2522, 0xFF141110, 0xFF141110, 0xFF080706)
        private val COGNAC = Leather(0xFFA86C37, 0xFF6A401D, 0xFF5E3D20, 0xFF33200F, 0xFF8A5A2E, 0xFF452D16, 0xFF5A3818, 0xFF2E1C0C)

        fun of(color: BindingColor): Leather = when (color) {
            BindingColor.GREEN -> GREEN
            BindingColor.BORDEAUX -> BORDEAUX
            BindingColor.MAHOGANY -> MAHOGANY
            BindingColor.NAVY -> NAVY
            BindingColor.BLACK -> BLACK
            BindingColor.COGNAC -> COGNAC
        }
    }
}

/**
 * Malt die Deckel: Leder, Goldprägung, Titelbild und Titel. Maße sind Anteile der Breite [w], damit
 * der Deckel im Regal genauso aussieht wie groß auf dem Lesetisch.
 */
internal object CoverArt {

    /**
     * Vorderseite: Prägung am Rand, Titelbild ([picture], wenn das Buch eins hat) mit dem Rahmen der
     * gewählten Prägung, Titel und Autor. Ohne Titelbild stehen Titel und Autor auf einem Titelschild,
     * das denselben Rahmen bekommt.
     */
    fun front(canvas: Canvas, w: Float, h: Float, picture: Bitmap?, design: CoverDesign, dark: Boolean, unit: Float) {
        leather(canvas, w, h, design.leather, dark)
        val gold = Gold(dark, unit)
        val ornament = design.binding.front
        boardOrnament(canvas, w, h, ornament, gold, dark, unit)
        val reach = frameReach(ornament) * w
        val size = design.binding.coverSize
        val title = design.title
        val face = design.face
        if (title == null || face == null) {
            if (picture != null) {
                val box = pictureBox(w, h, picture, size, 0f, 0f, reach)
                picture(canvas, picture, box, dark, unit)
                frame(canvas, box, ornament, gold, dark, unit, w)
            } else {
                lozenge(canvas, w, h, gold, unit)
            }
        } else if (picture != null) {
            val titleBand = h * when (size) {
                CoverSize.SMALL -> 0.2f
                CoverSize.MEDIUM -> 0.155f
                CoverSize.LARGE -> 0.105f
            }
            val authorBand = if (design.author == null) 0f else h * when (size) {
                CoverSize.SMALL -> 0.085f
                CoverSize.MEDIUM -> 0.07f
                CoverSize.LARGE -> 0.055f
            }
            val margin = MARGIN * w
            val cx = w / 2f + SHIFT * w
            val half = w * 0.37f
            stamp(canvas, title, RectF(cx - half, margin, cx + half, margin + titleBand), face, 2, gold)
            design.author?.let {
                stamp(canvas, it, RectF(cx - half, h - margin - authorBand, cx + half, h - margin), face, 1, gold)
            }
            val box = pictureBox(w, h, picture, size, titleBand, authorBand, reach)
            picture(canvas, picture, box, dark, unit)
            frame(canvas, box, ornament, gold, dark, unit, w)
        } else {
            // Ohne Titelbild: Titelschild aus dunklerem Leder, darauf Titel, Zierleiste und Autor.
            val cx = w / 2f + SHIFT * w
            val panel = RectF(cx - w * 0.355f, h * 0.17f, cx + w * 0.355f, h * 0.71f)
            label(canvas, panel, unit)
            frame(canvas, panel, ornament, gold, dark, unit, w)
            val half = w * 0.31f
            stamp(canvas, title, RectF(cx - half, h * 0.2f, cx + half, h * 0.47f), face, 4, gold)
            divider(canvas, cx, h * 0.53f, w * 0.17f, gold, unit)
            design.author?.let { stamp(canvas, it, RectF(cx - half, h * 0.58f, cx + half, h * 0.66f), face, 2, gold) }
        }
        finish(canvas, w, h, unit)
    }

    /** Außenseite des hinteren Deckels: Leder mit der gewählten Prägung. */
    fun back(canvas: Canvas, w: Float, h: Float, design: CoverDesign, dark: Boolean, unit: Float) {
        leather(canvas, w, h, design.leather, dark)
        val gold = Gold(dark, unit)
        when (design.binding.back) {
            BackOrnament.LOZENGE -> {
                fillet(canvas, w, h, w * 0.035f, gold.stroke(1.2f))
                lozenge(canvas, w, h, gold, unit)
            }
            BackOrnament.BLIND -> blindPanel(canvas, w, h, unit)
            BackOrnament.CREST -> {
                fillet(canvas, w, h, w * 0.035f, gold.stroke(1.2f))
                crest(canvas, w, h, gold, unit)
            }
        }
        finish(canvas, w, h, unit)
    }

    // ------------------------------------------------------------ Leder

    private fun leather(canvas: Canvas, w: Float, h: Float, leather: Leather, dark: Boolean) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            shader = LinearGradient(0f, 0f, w, h, leather.top(dark), leather.bottom(dark), Shader.TileMode.CLAMP)
        })
    }

    /** Lederstruktur, abgegriffene Kanten, Rundung zum Rücken mit der Rille am Falz. */
    private fun finish(canvas: Canvas, w: Float, h: Float, unit: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        })
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            shader = BitmapShader(Textures.blotches, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                val s = max(w, h) / Textures.blotches.width
                setLocalMatrix(Matrix().apply { setScale(s, s) })
            }
            alpha = 45
        })
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            shader = RadialGradient(
                w / 2f, h / 2f, hypot(w, h) / 2f,
                intArrayOf(0x00281808, 0x00281808, 0x70281808), floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        })
        val hinge = w * 0.05f
        canvas.drawRect(0f, 0f, hinge * 0.6f, h, Paint().apply {
            shader = LinearGradient(0f, 0f, hinge * 0.6f, 0f, 0x70000000, 0x00000000, Shader.TileMode.CLAMP)
        })
        canvas.drawRect(hinge - 1.4f * unit, 0f, hinge, h, Paint().apply { color = 0x5A000000 })
        canvas.drawRect(hinge, 0f, hinge + 1.2f * unit, h, Paint().apply { color = 0x30FFFFFF })
        canvas.drawRect(
            0.75f * unit, 0.75f * unit, w - 0.75f * unit, h - 0.75f * unit,
            Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f * unit
                color = 0x50000000
            },
        )
    }

    // ------------------------------------------------------------ Titelbild und Titel

    /**
     * Platz des Titelbilds: so groß, wie [size] erlaubt, zwischen Titel ([titleBand]) und Autor.
     * Der Rahmen der Prägung reicht [reach] über das Bild hinaus und braucht dort Platz.
     */
    private fun pictureBox(
        w: Float,
        h: Float,
        picture: Bitmap,
        size: CoverSize,
        titleBand: Float,
        authorBand: Float,
        reach: Float,
    ): RectF {
        val margin = MARGIN * w
        val gap = if (titleBand > 0f) h * 0.015f else 0f
        val top = margin + titleBand + gap + reach
        val bottom = h - margin - authorBand - (if (authorBand > 0f) gap else 0f) - reach
        val maxWidth = min(
            w * when (size) {
                CoverSize.SMALL -> 0.5f
                CoverSize.MEDIUM -> 0.66f
                CoverSize.LARGE -> 1f
            },
            w * (1f - 2 * PICTURE_MARGIN) - 2 * reach,
        )
        val maxHeight = if (titleBand > 0f) bottom - top else h * (1f - 2 * PICTURE_MARGIN) - 2 * reach
        val scale = min(maxWidth / picture.width, maxHeight / picture.height)
        val pw = picture.width * scale
        val ph = picture.height * scale
        val left = (w - pw) / 2f + SHIFT * w
        val y = if (titleBand > 0f) top + (bottom - top - ph) / 2f else (h - ph) / 2f
        return RectF(left, y, left + pw, y + ph)
    }

    /** Titelbild, ins Leder eingelassen (den Rahmen malt [frame]). */
    private fun picture(canvas: Canvas, src: Bitmap, dst: RectF, dark: Boolean, unit: Float) {
        canvas.drawRect(dst.left - 1.5f * unit, dst.top - 1.5f * unit, dst.right + 1.5f * unit, dst.bottom + 1.5f * unit, Paint().apply {
            color = 0x66000000
        })
        canvas.drawBitmap(src, null, dst, Paint(Paint.FILTER_BITMAP_FLAG).apply {
            if (dark) colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(0.8f, 0.8f, 0.8f, 1f) })
        })
    }

    /** Titelschild: ein Stück dunkleres Leder, leicht vertieft. */
    private fun label(canvas: Canvas, panel: RectF, unit: Float) {
        canvas.drawRect(panel, Paint().apply { color = 0x30000000 })
        canvas.drawRect(panel, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * unit
            color = 0x50000000
        })
    }

    /**
     * Prägt [text] in Gold, so groß wie es in [box] passt (höchstens [maxLines] Zeilen, Wörter
     * werden nicht getrennt), mittig. Die Schrift sitzt leicht vertieft im Leder.
     */
    private fun stamp(canvas: Canvas, text: String, box: RectF, face: Typeface, maxLines: Int, gold: Gold) {
        val width = box.width().toInt().coerceAtLeast(1)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face }
        val words = text.split(' ').filter { it.isNotEmpty() }
        var size = min(box.height() * 0.62f, box.width() * 0.3f)
        val minSize = 6f * gold.unit
        var layout: StaticLayout
        while (true) {
            paint.textSize = size
            layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 0.92f)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build()
            val fits = layout.height <= box.height() &&
                (0 until layout.lineCount).none { layout.getEllipsisCount(it) > 0 } &&
                words.all { paint.measureText(it) <= width }
            if (fits || size <= minSize) break
            size *= 0.92f
        }
        canvas.save()
        canvas.translate(box.left, box.centerY() - layout.height / 2f)
        // Zeilen mittig setzen (ALIGN_CENTER rechnet die Breite der Leerzeichen am Ende mit).
        fun draw(dx: Float, dy: Float, setup: TextPaint.() -> Unit) {
            paint.setup()
            for (line in 0 until layout.lineCount) {
                val start = layout.getLineStart(line)
                val piece = if (layout.getEllipsisCount(line) > 0) {
                    text.substring(start, (start + layout.getEllipsisStart(line)).coerceAtMost(text.length)).trimEnd() + "…"
                } else {
                    text.substring(start, layout.getLineEnd(line)).trimEnd()
                }
                val lineWidth = paint.measureText(piece)
                val x = (width - lineWidth) / 2f
                canvas.drawText(piece, x + dx, layout.getLineBaseline(line) + dy, paint)
            }
        }
        draw(0.5f * gold.unit, 0.8f * gold.unit) {
            shader = null
            color = 0x99000000.toInt()
        }
        draw(0f, 0f) {
            shader = LinearGradient(0f, 0f, 0f, layout.height.toFloat(), gold.light, gold.deep, Shader.TileMode.CLAMP)
        }
        canvas.restore()
    }

    /** Zierleiste zwischen Titel und Autor: zwei Linien, in der Mitte eine Raute. */
    private fun divider(canvas: Canvas, cx: Float, y: Float, half: Float, gold: Gold, unit: Float) {
        val r = 2.6f * unit
        canvas.drawLine(cx - half, y, cx - 2.2f * r, y, gold.stroke(1f))
        canvas.drawLine(cx + 2.2f * r, y, cx + half, y, gold.stroke(1f))
        canvas.drawPath(diamond(cx, y, r * 1.6f, r), gold.fill())
        canvas.drawCircle(cx - half, y, 1.3f * unit, gold.fill())
        canvas.drawCircle(cx + half, y, 1.3f * unit, gold.fill())
    }

    // ------------------------------------------------------------ Prägung vorn

    /** Prägung am Rand des Deckels; die Mitte bleibt frei für Titelbild oder Titelschild. */
    private fun boardOrnament(canvas: Canvas, w: Float, h: Float, ornament: FrontOrnament, gold: Gold, dark: Boolean, unit: Float) {
        when (ornament) {
            FrontOrnament.FILLET -> fillet(canvas, w, h, w * 0.035f, gold.stroke(1.2f))
            FrontOrnament.DOUBLE -> {
                fillet(canvas, w, h, w * 0.03f, gold.stroke(1.5f))
                val inner = w * 0.056f
                fillet(canvas, w, h, inner, gold.stroke(0.8f))
                for ((x, y) in corners(w, h, inner)) canvas.drawPath(diamond(x, y, w * 0.016f, w * 0.016f), gold.fill())
            }
            FrontOrnament.CORNERS -> {
                fillet(canvas, w, h, w * 0.035f, gold.stroke(1.2f))
                corner(canvas, w, h, w * 0.055f) { fleuron(it, w * 0.1f, gold) }
            }
            FrontOrnament.BEADS -> {
                val outer = w * 0.028f
                val inner = w * 0.07f
                fillet(canvas, w, h, outer, gold.stroke(1.1f))
                fillet(canvas, w, h, inner, gold.stroke(1.1f))
                beads(canvas, RectF(0f, 0f, w, h).inset((outer + inner) / 2f), w * 0.028f, w * 0.0068f, gold)
            }
            FrontOrnament.BRASS -> {
                blindFillet(canvas, w, h, w * 0.05f, unit)
                corner(canvas, w, h, 0f) { brassCap(it, w * 0.17f, dark, unit) }
            }
            FrontOrnament.SCROLLS -> {
                fillet(canvas, w, h, w * 0.035f, gold.stroke(1.2f))
                corner(canvas, w, h, w * 0.05f) { scroll(it, w * 0.16f, gold) }
            }
        }
    }

    /** So weit reicht der Rahmen der Prägung [ornament] über das Titelbild hinaus (Anteil der Breite). */
    private fun frameReach(ornament: FrontOrnament): Float = when (ornament) {
        FrontOrnament.FILLET -> 0.012f
        FrontOrnament.DOUBLE -> 0.04f
        FrontOrnament.CORNERS -> 0.06f
        FrontOrnament.BEADS -> 0.04f
        FrontOrnament.BRASS -> 0.036f
        FrontOrnament.SCROLLS -> 0.064f
    }

    /** Rahmen um das Titelbild (oder Titelschild) [box], passend zur Prägung [ornament]; [k] ist die Deckelbreite. */
    private fun frame(canvas: Canvas, box: RectF, ornament: FrontOrnament, gold: Gold, dark: Boolean, unit: Float, k: Float) {
        when (ornament) {
            // Eine kräftige Goldlinie
            FrontOrnament.FILLET -> canvas.drawRect(box.grown(0.006f * k), gold.stroke(1.7f))
            // Zwei Linien, außen kleine Rauten an den Ecken
            FrontOrnament.DOUBLE -> {
                canvas.drawRect(box.grown(0.006f * k), gold.stroke(1.3f))
                val outer = box.grown(0.026f * k)
                canvas.drawRect(outer, gold.stroke(0.9f))
                for ((x, y) in outer.cornerPoints()) canvas.drawPath(diamond(x, y, 0.013f * k, 0.013f * k), gold.fill())
            }
            // Linie mit Blüten, die aus den Ecken nach außen wachsen
            FrontOrnament.CORNERS -> {
                val line = box.grown(0.006f * k)
                canvas.drawRect(line, gold.stroke(1.4f))
                outward(canvas, line) { fleuron(it, 0.056f * k, gold) }
            }
            // Perlband zwischen zwei feinen Linien
            FrontOrnament.BEADS -> {
                canvas.drawRect(box.grown(0.005f * k), gold.stroke(1f))
                canvas.drawRect(box.grown(0.036f * k), gold.stroke(1f))
                beads(canvas, box.grown(0.0205f * k), 0.021f * k, 0.0058f * k, gold)
            }
            // Gewölbte Messingleiste mit vier Schrauben
            FrontOrnament.BRASS -> brassFrame(canvas, box, 0.03f * k, dark, unit)
            // Linie, Ranken an den Ecken und Kartuschen oben und unten
            FrontOrnament.SCROLLS -> {
                val line = box.grown(0.008f * k)
                canvas.drawRect(line, gold.stroke(1.3f))
                canvas.drawRect(box.grown(0.018f * k), gold.stroke(0.7f))
                outward(canvas, line) { scroll(it, 0.07f * k, gold) }
                val s = 0.1f * k
                for ((y, up) in listOf(line.top to -1f, line.bottom to 1f)) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        canvas.save()
                        canvas.translate(line.centerX(), y)
                        canvas.scale(side, up)
                        midScroll(canvas, s, gold)
                        canvas.restore()
                    }
                    canvas.drawCircle(line.centerX(), y + up * 0.012f * k, 0.008f * k, gold.fill())
                }
            }
        }
    }

    /** Zeichnet [draw] an jede Ecke von [box], gespiegelt: x und y zeigen nach außen. */
    private inline fun outward(canvas: Canvas, box: RectF, draw: (Canvas) -> Unit) {
        for ((x, y) in box.cornerPoints()) {
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(if (x < box.centerX()) -1f else 1f, if (y < box.centerY()) -1f else 1f)
            draw(canvas)
            canvas.restore()
        }
    }

    /** Rahmen aus gewölbtem Messing um [box], [band] breit, mit einer Schraube in jeder Ecke. */
    private fun brassFrame(canvas: Canvas, box: RectF, band: Float, dark: Boolean, unit: Float) {
        val outer = box.grown(band)
        val ring = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(outer, Path.Direction.CW)
            addRect(box, Path.Direction.CW)
        }
        canvas.save()
        canvas.translate(0.8f * unit, 1.2f * unit)
        canvas.drawPath(ring, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 })
        canvas.restore()
        canvas.drawPath(ring, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                longArrayOf(0xFFF6DC98, 0xFFD2A955, 0xFFB08A3E, 0xFF7A5A24).map { it.toInt() }.toIntArray(),
                floatArrayOf(0f, 0.3f, 0.65f, 1f),
                Shader.TileMode.CLAMP,
            )
        })
        // Wölbung: innen und außen eine dunkle Kante, in der Mitte ein Glanzstreifen.
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * unit
            color = 0xAA3E2A0C.toInt()
        }
        canvas.drawRect(outer, edge)
        canvas.drawRect(box, edge)
        canvas.drawRect(box.grown(band * 0.45f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = band * 0.18f
            color = 0x55FFF5D2
        })
        for ((x, y) in box.grown(band / 2f).cornerPoints()) {
            val r = band * 0.24f
            canvas.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5E4418.toInt() })
            canvas.drawCircle(x - r * 0.2f, y - r * 0.2f, r * 0.62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE7C987.toInt() })
            canvas.drawLine(x - r * 0.55f, y + r * 0.35f, x + r * 0.35f, y - r * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = r * 0.22f
                color = 0xFF5E4418.toInt()
            })
        }
        if (dark) canvas.drawPath(ring, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 })
    }

    private fun fillet(canvas: Canvas, w: Float, h: Float, inset: Float, paint: Paint) {
        canvas.drawRect(inset, inset, w - inset, h - inset, paint)
    }

    /** Linie ohne Gold, nur ins Leder gedrückt: dunkle Kerbe, darunter ein Lichtsaum. */
    private fun blindFillet(canvas: Canvas, w: Float, h: Float, inset: Float, unit: Float) {
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.3f * unit
            color = 0x80000000.toInt()
        }
        val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f * unit
            color = 0x2CFFFFFF
        }
        canvas.drawRect(inset + 0.9f * unit, inset + 0.9f * unit, w - inset + 0.9f * unit, h - inset + 0.9f * unit, light)
        canvas.drawRect(inset, inset, w - inset, h - inset, dark)
    }

    /** Ecken eines um [inset] eingerückten Rechtecks. */
    private fun corners(w: Float, h: Float, inset: Float) = listOf(
        inset to inset, w - inset to inset, inset to h - inset, w - inset to h - inset,
    )

    /** Zeichnet [draw] in jede Ecke (um [inset] eingerückt), gespiegelt: x und y zeigen nach innen. */
    private inline fun corner(canvas: Canvas, w: Float, h: Float, inset: Float, draw: (Canvas) -> Unit) {
        for ((x, y) in corners(w, h, inset)) {
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(if (x < w / 2f) 1f else -1f, if (y < h / 2f) 1f else -1f)
            draw(canvas)
            canvas.restore()
        }
    }

    /** Blüte in der Ecke: ein Blatt zur Mitte hin, zwei Ranken an den Kanten, Punkte dazwischen. */
    private fun fleuron(canvas: Canvas, s: Float, gold: Gold) {
        val leaf = Path().apply {
            moveTo(0.06f * s, 0.06f * s)
            cubicTo(0.5f * s, 0.12f * s, 0.78f * s, 0.42f * s, 0.8f * s, 0.8f * s)
            cubicTo(0.42f * s, 0.78f * s, 0.12f * s, 0.5f * s, 0.06f * s, 0.06f * s)
            close()
        }
        canvas.drawPath(leaf, gold.fill())
        val vein = gold.stroke(0.7f).apply { color = 0x66000000 }
        canvas.drawLine(0.12f * s, 0.12f * s, 0.66f * s, 0.66f * s, vein)
        for (flip in 0..1) {
            canvas.save()
            if (flip == 1) {
                // An der Diagonale spiegeln: dieselbe Ranke an der anderen Kante.
                canvas.concat(Matrix().apply { setValues(floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) })
            }
            val tendril = Path().apply {
                moveTo(0.1f * s, 0f)
                cubicTo(0.45f * s, -0.02f * s, 0.7f * s, 0.05f * s, 0.78f * s, 0.16f * s)
                cubicTo(0.84f * s, 0.25f * s, 0.74f * s, 0.3f * s, 0.69f * s, 0.23f * s)
            }
            canvas.drawPath(tendril, gold.stroke(1f))
            canvas.drawCircle(0.98f * s, 0.02f * s, 0.045f * s, gold.fill())
            canvas.restore()
        }
        canvas.drawCircle(0.95f * s, 0.95f * s, 0.05f * s, gold.fill())
    }

    /** Ranke in der Ecke: an beiden Kanten entlang, die Enden eingerollt, in der Ecke ein Blatt. */
    private fun scroll(canvas: Canvas, s: Float, gold: Gold) {
        val stroke = gold.stroke(1.15f)
        for (flip in 0..1) {
            canvas.save()
            if (flip == 1) canvas.concat(Matrix().apply { setValues(floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) })
            val path = Path().apply {
                moveTo(0.08f * s, 0.1f * s)
                cubicTo(0.3f * s, 0.0f, 0.58f * s, 0.0f, 0.74f * s, 0.1f * s)
                cubicTo(0.88f * s, 0.19f * s, 0.84f * s, 0.34f * s, 0.72f * s, 0.33f * s)
                cubicTo(0.62f * s, 0.32f * s, 0.62f * s, 0.21f * s, 0.7f * s, 0.21f * s)
                // Kleiner Seitentrieb
                moveTo(0.38f * s, 0.05f * s)
                cubicTo(0.44f * s, 0.16f * s, 0.36f * s, 0.24f * s, 0.29f * s, 0.2f * s)
            }
            canvas.drawPath(path, stroke)
            canvas.drawCircle(0.52f * s, 0.18f * s, 0.025f * s, gold.fill())
            canvas.restore()
        }
        val leaf = Path().apply {
            moveTo(0.04f * s, 0.04f * s)
            cubicTo(0.24f * s, 0.08f * s, 0.34f * s, 0.2f * s, 0.34f * s, 0.34f * s)
            cubicTo(0.2f * s, 0.34f * s, 0.08f * s, 0.24f * s, 0.04f * s, 0.04f * s)
            close()
        }
        canvas.drawPath(leaf, gold.fill())
    }

    /** Halbe Ranke oben in der Mitte (die andere Hälfte ist gespiegelt). */
    private fun midScroll(canvas: Canvas, s: Float, gold: Gold) {
        val path = Path().apply {
            moveTo(0.06f * s, 0.12f * s)
            cubicTo(0.3f * s, 0.0f, 0.62f * s, 0.02f * s, 0.74f * s, 0.18f * s)
            cubicTo(0.82f * s, 0.3f * s, 0.7f * s, 0.4f * s, 0.6f * s, 0.32f * s)
            cubicTo(0.54f * s, 0.27f * s, 0.58f * s, 0.2f * s, 0.65f * s, 0.22f * s)
        }
        canvas.drawPath(path, gold.stroke(1.05f))
    }

    /** Punkte entlang des Rechtecks [r], Abstand etwa [spacing]. */
    private fun beads(canvas: Canvas, r: RectF, spacing: Float, radius: Float, gold: Gold) {
        val paint = gold.fill()
        fun run(x0: Float, y0: Float, x1: Float, y1: Float) {
            val length = hypot(x1 - x0, y1 - y0)
            val n = max(1, (length / spacing).toInt())
            for (i in 0..n) {
                val t = i / n.toFloat()
                canvas.drawCircle(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, radius, paint)
            }
        }
        run(r.left, r.top, r.right, r.top)
        run(r.left, r.bottom, r.right, r.bottom)
        run(r.left, r.top, r.left, r.bottom)
        run(r.right, r.top, r.right, r.bottom)
    }

    /** Messingecke: über die Ecke geschoben, mit gewölbter Kante und einer Niete. */
    private fun brassCap(canvas: Canvas, s: Float, dark: Boolean, unit: Float) {
        val cap = Path().apply {
            moveTo(0f, 0f)
            lineTo(s, 0f)
            quadTo(0.42f * s, 0.42f * s, 0f, s)
            close()
        }
        canvas.save()
        canvas.translate(0.8f * unit, 1.2f * unit)
        canvas.drawPath(cap, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 })
        canvas.restore()
        canvas.drawPath(cap, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, s * 0.6f, s * 0.6f,
                longArrayOf(0xFFF6DC98, 0xFFD2A955, 0xFF8C6A2C, 0xFF5E4418).map { it.toInt() }.toIntArray(),
                floatArrayOf(0f, 0.35f, 0.75f, 1f),
                Shader.TileMode.CLAMP,
            )
        })
        canvas.drawPath(cap, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * unit
            color = 0xAA3E2A0C.toInt()
        })
        val rivet = 0.06f * s
        canvas.drawCircle(0.24f * s, 0.24f * s, rivet, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5E4418.toInt() })
        canvas.drawCircle(0.24f * s - rivet * 0.3f, 0.24f * s - rivet * 0.3f, rivet * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF6DC98.toInt()
        })
        if (dark) canvas.drawPath(cap, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 })
    }

    // ------------------------------------------------------------ Prägung hinten

    /** Kleine Raute aus Gold in der Mitte. */
    private fun lozenge(canvas: Canvas, w: Float, h: Float, gold: Gold, unit: Float) {
        val r = w * 0.045f
        canvas.drawPath(diamond(w / 2f, h / 2f, r, r * 0.7f), gold.stroke(1.2f))
        canvas.drawCircle(w / 2f, h / 2f, 1.6f * unit, gold.fill())
    }

    /** Blindprägung: Rahmen und Mittelfeld, an den Ecken verbunden (Cambridge-Art), ohne Gold. */
    private fun blindPanel(canvas: Canvas, w: Float, h: Float, unit: Float) {
        val outer = w * 0.045f
        val px = w * 0.17f
        val py = h * 0.15f
        blindFillet(canvas, w, h, outer, unit)
        blindRect(canvas, px, py, w - px, h - py, unit)
        for ((a, b) in listOf(
            (outer to outer) to (px to py),
            (w - outer to outer) to (w - px to py),
            (outer to h - outer) to (px to h - py),
            (w - outer to h - outer) to (w - px to h - py),
        )) {
            blindLine(canvas, a.first, a.second, b.first, b.second, unit)
        }
        val r = w * 0.05f
        val lozenge = diamond(w / 2f, h / 2f, r, r * 0.7f)
        canvas.drawPath(lozenge, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40000000 })
    }

    private fun blindRect(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, unit: Float) {
        blindLine(canvas, l, t, r, t, unit)
        blindLine(canvas, r, t, r, b, unit)
        blindLine(canvas, r, b, l, b, unit)
        blindLine(canvas, l, b, l, t, unit)
    }

    private fun blindLine(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, unit: Float) {
        val off = 0.9f * unit
        canvas.drawLine(x0 + off, y0 + off, x1 + off, y1 + off, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 0.8f * unit
            color = 0x2CFFFFFF
        })
        canvas.drawLine(x0, y0, x1, y1, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.3f * unit
            color = 0x80000000.toInt()
        })
    }

    /** Wappen: ovales Medaillon mit einem Schild darin. */
    private fun crest(canvas: Canvas, w: Float, h: Float, gold: Gold, unit: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val rx = w * 0.15f
        val ry = w * 0.2f
        canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, gold.stroke(1.5f))
        canvas.drawOval(cx - rx * 0.86f, cy - ry * 0.88f, cx + rx * 0.86f, cy + ry * 0.88f, gold.stroke(0.8f))
        val sw = rx * 0.5f
        val top = cy - ry * 0.45f
        val shield = Path().apply {
            moveTo(cx - sw, top)
            lineTo(cx + sw, top)
            lineTo(cx + sw, top + ry * 0.4f)
            quadTo(cx + sw, top + ry * 0.78f, cx, top + ry * 0.92f)
            quadTo(cx - sw, top + ry * 0.78f, cx - sw, top + ry * 0.4f)
            close()
        }
        canvas.drawPath(shield, gold.stroke(1.2f))
        // Schrägbalken und drei Punkte im Schild
        canvas.drawLine(cx - sw, top + ry * 0.1f, cx + sw * 0.7f, top + ry * 0.75f, gold.stroke(1.6f))
        for ((dx, dy) in listOf(-0.45f to 0.55f, 0.45f to 0.2f, 0f to 0.82f)) {
            canvas.drawCircle(cx + dx * sw, top + dy * ry * 0.8f, 0.09f * sw, gold.fill())
        }
        for ((x, y) in listOf(cx to cy - ry * 1.18f, cx to cy + ry * 1.18f, cx - rx * 1.3f to cy, cx + rx * 1.3f to cy)) {
            canvas.drawPath(diamond(x, y, w * 0.014f, w * 0.014f), gold.fill())
        }
    }

    // ------------------------------------------------------------ Rücken und Schnitt

    /**
     * Buchrücken, [t] breit (so dick wie das Buch) und [h] hoch: gerundetes Leder mit Bünden oben und
     * unten, dazwischen der Titel in Gold, von unten nach oben zu lesen.
     */
    fun spine(canvas: Canvas, t: Float, h: Float, design: CoverDesign, dark: Boolean, unit: Float) {
        val leather = design.leather
        canvas.drawRect(0f, 0f, t, h, Paint().apply {
            shader = LinearGradient(
                0f, 0f, t, 0f,
                intArrayOf(leather.bottom(dark), leather.top(dark), leather.top(dark), leather.bottom(dark)),
                floatArrayOf(0f, 0.35f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        })
        canvas.drawRect(0f, 0f, t, h, Paint().apply {
            shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        })
        val gold = Gold(dark, unit)
        val band = h * 0.011f
        for (at in floatArrayOf(0.07f, 0.15f, 0.85f, 0.93f)) {
            val y = at * h
            // Erhabener Bund: oben Licht, unten Schatten, daneben je eine Goldlinie.
            canvas.drawRect(0f, y - band, t, y + band, Paint().apply {
                shader = LinearGradient(0f, y - band, 0f, y + band, 0x26FFFFFF, 0x60000000, Shader.TileMode.CLAMP)
            })
            canvas.drawLine(0f, y - band * 2f, t, y - band * 2f, gold.stroke(0.9f))
            canvas.drawLine(0f, y + band * 2f, t, y + band * 2f, gold.stroke(0.9f))
        }
        val title = design.title
        val face = design.face
        if (title != null && face != null && t > 6f * unit) {
            canvas.save()
            canvas.translate(t / 2f, h / 2f)
            canvas.rotate(-90f)
            val length = h * 0.56f
            stamp(canvas, title, RectF(-length / 2f, -t * 0.34f, length / 2f, t * 0.34f), face, 1, gold)
            canvas.restore()
        }
        canvas.drawRect(0f, 0f, t, h, Paint().apply { color = 0x20000000 })
    }

    /**
     * Schnitt an der Vorderkante, [t] breit und [h] hoch: links und rechts die Kanten der Deckel
     * ([board] dick), dazwischen die Papierkanten, oben und unten um [overhang] eingerückt (dort
     * bleibt das Bild durchsichtig).
     */
    fun foreEdge(canvas: Canvas, t: Float, h: Float, design: CoverDesign, dark: Boolean, unit: Float, board: Float, overhang: Float) {
        val edge = design.leather.edge(dark).toArgb()
        val boardPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h, design.leather.top(dark), edge, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, board, h, boardPaint)
        canvas.drawRect(t - board, 0f, t, h, boardPaint)
        val paper = if (dark) 0xFF7A6F58.toInt() else 0xFFEDE2C6.toInt()
        canvas.drawRect(board, overhang, t - board, h - overhang, Paint().apply { color = paper })
        // Feine Kanten der Blätter, unregelmäßig
        val random = java.util.Random(7)
        var x = board + 0.6f * unit
        val line = Paint().apply { strokeWidth = 0.5f * unit }
        while (x < t - board) {
            line.color = ((20 + random.nextInt(40)) shl 24)
            canvas.drawLine(x, overhang, x, h - overhang, line)
            x += (0.9f + random.nextFloat() * 0.9f) * unit
        }
        // Zu den Deckeln hin und oben und unten liegt der Schnitt im Schatten.
        canvas.drawRect(board, overhang, t - board, h - overhang, Paint().apply {
            shader = LinearGradient(
                board, 0f, t - board, 0f,
                intArrayOf(0x50000000, 0x00000000, 0x00000000, 0x50000000), floatArrayOf(0f, 0.2f, 0.8f, 1f),
                Shader.TileMode.CLAMP,
            )
        })
        canvas.drawRect(board, overhang, t - board, overhang + 3f * unit, Paint().apply { color = 0x30000000 })
        canvas.drawRect(board, h - overhang - 3f * unit, t - board, h - overhang, Paint().apply { color = 0x30000000 })
    }

    // ------------------------------------------------------------ Hilfen

    /** [this], um [d] nach allen Seiten vergrößert. */
    private fun RectF.grown(d: Float) = RectF(left - d, top - d, right + d, bottom + d)

    /** [this], um [d] nach allen Seiten verkleinert. */
    private fun RectF.inset(d: Float) = RectF(left + d, top + d, right - d, bottom - d)

    private fun RectF.cornerPoints() = listOf(left to top, right to top, left to bottom, right to bottom)

    private fun diamond(cx: Float, cy: Float, ry: Float, rx: Float) = Path().apply {
        moveTo(cx, cy - ry)
        lineTo(cx + rx, cy)
        lineTo(cx, cy + ry)
        lineTo(cx - rx, cy)
        close()
    }

    /** Blattgold: abends gedämpft. */
    private class Gold(dark: Boolean, val unit: Float) {
        val color = if (dark) 0xFF8C7445.toInt() else 0xFFC9A55A.toInt()
        val light = if (dark) 0xFFA88A50.toInt() else 0xFFEED38E.toInt()
        val deep = if (dark) 0xFF6E5630.toInt() else 0xFFA9853A.toInt()

        fun stroke(width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width * unit
            strokeCap = Paint.Cap.ROUND
            color = this@Gold.color
        }

        fun fill() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = this@Gold.color }
    }

    /** Rand für Titel und Titelbild (Anteil der Breite); die Prägung liegt außerhalb. */
    private const val MARGIN = 0.1f

    /** So weit bleibt das große Titelbild vom Rand (Anteil der Breite). */
    private const val PICTURE_MARGIN = 0.07f

    /** Alles rückt ein wenig vom Rücken weg (Anteil der Breite). */
    private const val SHIFT = 0.015f
}
