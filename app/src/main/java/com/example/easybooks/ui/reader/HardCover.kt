package com.example.easybooks.ui.reader

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.easybooks.ui.theme.AgedDarkReaderColors
import com.example.easybooks.ui.theme.AgedLightReaderColors
import com.example.easybooks.ui.theme.Textures
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Ansicht "Altes Buch": Ist die erste Seite ein Bild (das Cover), wird sie zum festen
 * Buchdeckel. Er bekommt eine Lederstruktur, abgegriffene Kanten und die Rille am Falz,
 * und beim Umblättern klappt er starr um den Buchrücken auf, statt sich wie Papier zu biegen.
 */
internal object HardCover {

    /**
     * Vorderseite des Deckels in der Größe [boardWidth] × [boardHeight] (so groß wie die Seiten
     * plus Überstand), gebunden nach [design] (issue #58): Leder mit Goldprägung, das Cover ([page])
     * als eingelassenes Titelbild mit Goldrahmen, darüber der Titel. Ohne [page] stehen nur Titel und
     * Autor darauf (ohne Titel eine kleine Goldraute in der Mitte).
     */
    fun front(
        page: ImageBitmap?,
        boardWidth: Int,
        boardHeight: Int,
        dark: Boolean,
        unit: Float,
        design: CoverDesign = CoverDesign.CLASSIC,
    ): ImageBitmap {
        val out = Bitmap.createBitmap(boardWidth, boardHeight, Bitmap.Config.ARGB_8888)
        CoverArt.front(Canvas(out), boardWidth.toFloat(), boardHeight.toFloat(), page?.asAndroidBitmap(), design, dark, unit)
        return out.asImageBitmap()
    }

    /** Außenseite des hinteren Deckels mit ihrer Prägung. So sieht man das zugeklappte Buch von hinten. */
    fun back(boardWidth: Int, boardHeight: Int, dark: Boolean, unit: Float, design: CoverDesign = CoverDesign.CLASSIC): ImageBitmap {
        val out = Bitmap.createBitmap(boardWidth, boardHeight, Bitmap.Config.ARGB_8888)
        CoverArt.back(Canvas(out), boardWidth.toFloat(), boardHeight.toFloat(), design, dark, unit)
        return out.asImageBitmap()
    }

    /** Buchrücken mit Bünden und Titel, [thickness] breit (für das Buch beim Buchbinder). */
    fun spine(thickness: Int, boardHeight: Int, dark: Boolean, unit: Float, design: CoverDesign): ImageBitmap {
        val out = Bitmap.createBitmap(thickness, boardHeight, Bitmap.Config.ARGB_8888)
        CoverArt.spine(Canvas(out), thickness.toFloat(), boardHeight.toFloat(), design, dark, unit)
        return out.asImageBitmap()
    }

    /** Schnitt an der Vorderkante: Kanten der Deckel und Papier (siehe [CoverArt.foreEdge]). */
    fun foreEdge(
        thickness: Int,
        boardHeight: Int,
        dark: Boolean,
        unit: Float,
        design: CoverDesign,
        board: Float,
        overhang: Float,
    ): ImageBitmap {
        val out = Bitmap.createBitmap(thickness, boardHeight, Bitmap.Config.ARGB_8888)
        CoverArt.foreEdge(Canvas(out), thickness.toFloat(), boardHeight.toFloat(), design, dark, unit, board, overhang)
        return out.asImageBitmap()
    }

    /**
     * Innenseite des Deckels: am Rand umgeschlagenes Leder, in der Mitte Vorsatzpapier.
     * Der Rücken liegt rechts (so liegt der Deckel aufgeklappt links neben dem Buch).
     */
    fun inside(width: Int, height: Int, dark: Boolean, unit: Float, design: CoverDesign = CoverDesign.CLASSIC): ImageBitmap {
        val w = width.toFloat()
        val h = height.toFloat()
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(design.leather.lining(dark))
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        })
        // Vorsatzpapier, links, oben und unten vom Leder eingefasst.
        val turnIn = w * 0.06f
        val paper = if (dark) AgedDarkReaderColors.paper else AgedLightReaderColors.paper
        canvas.drawRect(turnIn, turnIn, w, h - turnIn, Paint().apply { color = paper.toArgb() })
        canvas.drawRect(turnIn, turnIn, w, h - turnIn, Paint().apply {
            shader = BitmapShader(Textures.blotches, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                val s = max(w, h) / Textures.blotches.width * 0.7f
                setLocalMatrix(Matrix().apply { setScale(s, s) })
            }
            alpha = 70
        })
        canvas.drawRect(turnIn, turnIn, w, h - turnIn, Paint().apply {
            shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        })
        // Schatten am Falz (rechts).
        canvas.drawRect(w - w * 0.08f, 0f, w, h, Paint().apply {
            shader = LinearGradient(w, 0f, w - w * 0.08f, 0f, 0x66000000, 0x00000000, Shader.TileMode.CLAMP)
        })
        return out.asImageBitmap()
    }

    /**
     * Innenseite des hinteren Deckels, auf die man nach der letzten Seite blättert (issue #50):
     * wie die vordere Innenseite, nur gespiegelt, der Rücken liegt links.
     */
    fun backInside(width: Int, height: Int, dark: Boolean, unit: Float, design: CoverDesign = CoverDesign.CLASSIC): ImageBitmap {
        val inside = inside(width, height, dark, unit, design).asAndroidBitmap()
        val mirror = Matrix().apply { setScale(-1f, 1f) }
        return Bitmap.createBitmap(inside, 0, 0, width, height, mirror, false).asImageBitmap()
    }

    /**
     * Die linke Hälfte des aufgeschlagenen Buchs als Block auf dem Deckel ([boardWidth] ×
     * [boardHeight]): oben die Seite [page], am Rücken (rechts) bündig, außen, oben und unten
     * [overhang] Leder. So klappt sie beim Zurückgehen in die Bibliothek um (issue #50).
     */
    fun pageOnBoard(
        page: ImageBitmap,
        boardWidth: Int,
        boardHeight: Int,
        overhang: Int,
        dark: Boolean,
        design: CoverDesign = CoverDesign.CLASSIC,
    ): ImageBitmap {
        val out = Bitmap.createBitmap(boardWidth, boardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(design.leather.lining(dark))
        canvas.drawRect(0f, 0f, boardWidth.toFloat(), boardHeight.toFloat(), Paint().apply {
            shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        })
        val dst = android.graphics.RectF(
            overhang.toFloat(), overhang.toFloat(), boardWidth.toFloat(), (boardHeight - overhang).toFloat(),
        )
        canvas.drawBitmap(page.asAndroidBitmap(), null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        return out.asImageBitmap()
    }

    /**
     * Der ganze hintere Deckel von innen, so groß wie das Buch ([boardWidth] × [boardHeight]): die
     * Innenseite [backInside] in Seitengröße am Rücken, außen, oben und unten [overhang] Leder.
     * So sieht er beim Zuklappen aus wie vorher flach im aufgeschlagenen Buch.
     */
    fun backInsideBoard(
        boardWidth: Int,
        boardHeight: Int,
        overhang: Int,
        dark: Boolean,
        unit: Float,
        design: CoverDesign = CoverDesign.CLASSIC,
    ): ImageBitmap {
        val out = Bitmap.createBitmap(boardWidth, boardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(design.leather.lining(dark))
        canvas.drawRect(0f, 0f, boardWidth.toFloat(), boardHeight.toFloat(), Paint().apply {
            shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        })
        val page = backInside(boardWidth - overhang, boardHeight - 2 * overhang, dark, unit, design).asAndroidBitmap()
        canvas.drawBitmap(page, 0f, overhang.toFloat(), null)
        return out.asImageBitmap()
    }
}

private val coverMeshPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

/**
 * Zeichnet den Buchdeckel beim Aufklappen: Er dreht sich starr um den Buchrücken (linker
 * Rand) und wird dabei perspektivisch kleiner. Ab der Hälfte zeigt er seine Innenseite.
 * Seine Dicke ist an den Kanten zu sehen, und er wirft einen Schatten auf die Seite darunter.
 *
 * @param progress 0 = Deckel liegt, 1 = ganz aufgeklappt
 * @param leather Leder des Einbands, für die Kanten
 */
internal fun DrawScope.drawHardCover(
    progress: Float,
    front: ImageBitmap?,
    inside: ImageBitmap?,
    shade: Color,
    dark: Boolean,
    leather: Leather = CoverDesign.CLASSIC.leather,
) {
    val p = progress.coerceIn(0f, 1f)
    val theta = PI * p
    val cosT = cos(theta).toFloat()
    val sinT = sin(theta).toFloat()
    val w = size.width
    val h = size.height
    val thick = 3.dp.toPx()
    val distance = 2.4f * max(w, h)
    val cx = w / 2f
    val cy = h / 2f

    /** Punkt (u, v) auf dem Deckel, [off] Richtung Unterseite, perspektivisch auf den Bildschirm. */
    fun point(u: Float, v: Float, off: Float = 0f): Offset {
        val x = u * cosT + off * sinT
        val z = u * sinT - off * cosT
        val s = distance / (distance - z)
        return Offset(cx + (x - cx) * s, cy + (v - cy) * s)
    }

    // Schatten des angehobenen Deckels auf der Seite darunter.
    if (sinT > 0.01f) {
        val reach = (w * max(cosT, 0f) + 40.dp.toPx() * sinT).coerceAtMost(w)
        drawRect(
            Brush.horizontalGradient(
                0f to shade.copy(alpha = 0.4f * sinT),
                1f to Color.Transparent,
                startX = 0f,
                endX = reach,
            ),
            size = androidx.compose.ui.geometry.Size(reach, h),
        )
    }

    // Kanten des Deckels (seine Dicke): außen, oben und unten.
    val edge = leather.edge(dark)
    fun quad(a: Offset, b: Offset, c: Offset, d: Offset, color: Color) {
        val path = Path().apply {
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(c.x, c.y)
            lineTo(d.x, d.y)
            close()
        }
        drawPath(path, color)
    }
    quad(point(w, 0f), point(w, h), point(w, h, thick), point(w, 0f, thick), edge)
    quad(point(0f, 0f), point(w, 0f), point(w, 0f, thick), point(0f, 0f, thick), edge.copy(alpha = 0.9f))
    quad(point(0f, h), point(w, h), point(w, h, thick), point(0f, h, thick), edge.copy(alpha = 0.9f))

    // Fläche: vorne das Cover, danach die Innenseite (an der Unterseite des Deckels). Welche Seite
    // man sieht, entscheidet die Perspektive: Vom Auge über der Mitte aus steht der Deckel schon vor
    // 90° hochkant, danach liegt seine Außenkante links vom Rücken. Sonst blitzt dort kurz das
    // gespiegelte Titelbild auf, wenn man langsam umblättert.
    val showFront = cosT * distance >= sinT * cx
    val image = (if (showFront) front else inside) ?: return
    val bitmap = image.asAndroidBitmap()
    val cols = 12
    val rows = 12
    val verts = FloatArray((cols + 1) * (rows + 1) * 2)
    val colors = IntArray((cols + 1) * (rows + 1))
    val light = if (showFront) 0.55f + 0.45f * cosT else 0.6f - 0.4f * cosT
    val lit = Color(light, light, light).toArgb()
    var k = 0
    for (row in 0..rows) {
        for (col in 0..cols) {
            // Die Innenseite hat ihren Rücken rechts: von hinten gesehen ist sie gespiegelt.
            val u = if (showFront) col / cols.toFloat() * w else (1f - col / cols.toFloat()) * w
            val v = row / rows.toFloat() * h
            val pt = point(u, v, if (showFront) 0f else thick)
            verts[k * 2] = pt.x
            verts[k * 2 + 1] = pt.y
            colors[k] = lit
            k++
        }
    }
    drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(bitmap, cols, rows, verts, 0, colors, 0, coverMeshPaint) }
}
