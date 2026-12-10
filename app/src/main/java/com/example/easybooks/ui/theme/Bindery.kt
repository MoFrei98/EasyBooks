package com.example.easybooks.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Werktisch des Buchbinders hinter der Buchbinderei (issue #58): Nussbaumplatte wie am Lesetisch,
 * darauf eine grüne Schneidematte unter dem Buch. Aufgeräumt: links liegt nur ein Messinglineal,
 * rechts ein Falzbein, beide gerade neben dem Buch.
 */
internal object Bindery {

    /** Gemalt wird in halber Auflösung, danach leicht weichgezeichnet. */
    private const val SCALE = 0.5f

    /** So weit (cm) ragt die Schneidematte rings unter dem Buch hervor. */
    private const val MAT_MARGIN = 1f

    private data class Key(val width: Int, val height: Int, val dark: Boolean, val book: Rect)

    /** Zuletzt gemalter Tisch, damit er beim nächsten Öffnen sofort da ist. */
    @Volatile
    private var last: Pair<Key, Bitmap>? = null

    /** Schon gemalter Tisch für diese Maße, sonst `null`. */
    fun cached(width: Int, height: Int, dark: Boolean, book: Rect): Bitmap? =
        last?.takeIf { it.first == Key(width, height, dark, book) }?.second

    /** Tisch für [width] × [height] Pixel; das Buch liegt in [book] (Pixel). */
    fun paint(width: Int, height: Int, dark: Boolean, book: Rect): Bitmap {
        val key = Key(width, height, dark, book)
        last?.takeIf { it.first == key }?.let { return it.second }
        val bw = max(1, (width * SCALE).roundToInt())
        val bh = max(1, (height * SCALE).roundToInt())
        val sx = bw / width.toFloat()
        val sy = bh / height.toFloat()
        // Maßstab: Der Bildschirm ist 30 cm breit.
        val c = width / 30f
        val pixels = IntArray(bw * bh)
        Wood(c, height.toFloat()).fill(pixels, bw, bh, sx, sy)
        val bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, bw, 0, 0, bw, bh)
        val canvas = Canvas(bitmap)
        canvas.scale(sx, sy)
        // Lage des Buchs in cm
        val left = book.left / c
        val top = book.top / c
        val right = book.right / c
        val bottom = book.bottom / c
        // Holz zwischen Bildschirmrand und Matte, links und rechts
        val leftWood = left - MAT_MARGIN
        val rightWood = 30f - right - MAT_MARGIN
        with(canvas) {
            cuttingMat(RectF((left - MAT_MARGIN) * c, (top - MAT_MARGIN) * c, (right + MAT_MARGIN) * c, (bottom + 8f) * c), c)
            // Links das Lineal, mittig im Holzstreifen, die Teilung zum Buch hin; es läuft unter die Karte.
            val rulerWidth = (leftWood - 0.8f).coerceIn(1.2f, 2.8f)
            ruler((leftWood + rulerWidth) / 2f * c, (top + 0.5f) * c, 30f * c, rulerWidth * c, c)
            // Rechts das Falzbein, oben, damit unten Platz für den Knopf zum Umdrehen bleibt.
            val folderX = (right + MAT_MARGIN + rightWood / 2f) * c
            boneFolder(folderX, (top + 1.5f) * c, folderX, (top + 15.5f) * c, c)
            light(width.toFloat(), height.toFloat(), dark, (left + right) / 2f * c, (top + bottom) / 2f * c)
        }
        Blur.apply(bitmap, 1)
        last = key to bitmap
        return bitmap
    }

    // ------------------------------------------------------------ Dinge

    /** Grüne Schneidematte mit feinem Raster, alle 5 cm kräftiger. */
    private fun Canvas.cuttingMat(r: RectF, c: Float) {
        softShadow(r, 0.6f * c, 0.35f, 0.5f * c)
        val radius = 0.5f * c
        drawRoundRect(r, radius, radius, paint(0xFF2C4A38.toInt()))
        drawRoundRect(r, radius, radius, paint().apply {
            shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        })
        save()
        clipRect(r)
        val fine = stroke(0x30D8F0D8, 0.03f * c)
        val bold = stroke(0x60D8F0D8, 0.06f * c)
        var i = 0
        var x = r.left + 1f * c
        while (x < r.right) {
            drawLine(x, r.top, x, r.bottom, if (i % 5 == 4) bold else fine)
            x += c
            i++
        }
        i = 0
        var y = r.top + 1f * c
        while (y < r.bottom) {
            drawLine(r.left, y, r.right, y, if (i % 5 == 4) bold else fine)
            y += c
            i++
        }
        restore()
        drawRoundRect(r, radius, radius, stroke(0x50000000, 0.08f * c))
    }

    /**
     * Messinglineal, [length] lang und [width] breit, senkrecht ab ([x], [y]) nach unten; [x] ist
     * die rechte Kante mit der Teilung.
     */
    private fun Canvas.ruler(x: Float, y: Float, length: Float, width: Float, c: Float) {
        save()
        rotate(90f, x, y)
        val r = RectF(x, y, x + length, y + width)
        softShadow(RectF(r.left, r.top + 0.3f * c, r.right, r.bottom + 0.3f * c), 0.3f * c, 0.45f, 0.25f * c)
        drawRect(r, paint().apply {
            shader = LinearGradient(
                0f, r.top, 0f, r.bottom,
                longArrayOf(0xFFF6DC98, 0xFFD2A955, 0xFFB08A3E, 0xFF7A5A24).map { it.toInt() }.toIntArray(),
                floatArrayOf(0f, 0.25f, 0.7f, 1f),
                Shader.TileMode.CLAMP,
            )
        })
        val tick = stroke(0xC0402C0C.toInt(), 0.05f * c)
        var mm = 0
        var tx = x + 0.5f * c
        while (tx < r.right) {
            val len = when {
                mm % 10 == 0 -> 0.9f * c
                mm % 5 == 0 -> 0.6f * c
                else -> 0.35f * c
            }
            drawLine(tx, r.top, tx, r.top + len, tick)
            tx += 0.1f * c
            mm++
        }
        drawLine(r.left, r.bottom - 0.05f * c, r.right, r.bottom - 0.05f * c, stroke(0x90000000.toInt(), 0.1f * c))
        restore()
    }

    /** Falzbein aus Knochen: lang, flach, an einem Ende spitz. */
    private fun Canvas.boneFolder(x0: Float, y0: Float, x1: Float, y1: Float, c: Float) {
        val length = hypot(x1 - x0, y1 - y0)
        val angle = Math.toDegrees(atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())).toFloat()
        save()
        translate(x0, y0)
        rotate(angle)
        val half = 1.1f * c
        val shape = Path().apply {
            moveTo(0f, -half)
            lineTo(length - 2.5f * c, -half)
            quadTo(length, -half * 0.4f, length, 0f)
            quadTo(length, half * 0.4f, length - 2.5f * c, half)
            lineTo(0f, half)
            quadTo(-half, half, -half, 0f)
            quadTo(-half, -half, 0f, -half)
            close()
        }
        save()
        translate(0.3f * c, 0.4f * c)
        drawPath(shape, paint(0x70000000).apply { maskFilter = BlurMaskFilter(0.3f * c, BlurMaskFilter.Blur.NORMAL) })
        restore()
        drawPath(shape, paint().apply {
            shader = LinearGradient(0f, -half, 0f, half, 0xFFFBF3DE.toInt(), 0xFFCDBE98.toInt(), Shader.TileMode.CLAMP)
        })
        drawLine(0.5f * c, -half * 0.45f, length - 3f * c, -half * 0.45f, stroke(0x60FFFFFF, 0.12f * c))
        restore()
    }

    /** Tageslicht von oben links; abends nur eine Lampe über dem Buch bei ([lx], [ly]). */
    private fun Canvas.light(w: Float, h: Float, dark: Boolean, lx: Float, ly: Float) {
        if (dark) {
            drawRect(0f, 0f, w, h, paint().apply {
                shader = RadialGradient(
                    lx, ly, h * 0.8f,
                    intArrayOf(0x20000000, 0x80000000.toInt(), 0xC8000000.toInt()), floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            })
            drawRect(0f, 0f, w, h, paint().apply {
                shader = RadialGradient(lx, ly, h * 0.45f, 0x30F0AA46, 0, Shader.TileMode.CLAMP)
            })
        } else {
            drawRect(0f, 0f, w, h, paint().apply {
                shader = RadialGradient(w * 0.15f, 0f, h * 0.6f, 0x30FFF1D6, 0, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(Matrix().apply { setScale(1.8f, 1f, w * 0.15f, 0f) })
                }
            })
            drawRect(0f, 0f, w, h, paint().apply {
                shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(0x30000000, 0, 0, 0x60000000), floatArrayOf(0f, 0.2f, 0.7f, 1f), Shader.TileMode.CLAMP)
            })
        }
    }

    // ------------------------------------------------------------ Hilfen

    private fun Canvas.softShadow(r: RectF, offset: Float, strength: Float, blur: Float) {
        drawRoundRect(
            RectF(r.left + offset * 0.5f, r.top + offset, r.right + offset * 0.5f, r.bottom + offset),
            blur, blur,
            paint((strength * 255).roundToInt() shl 24).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) },
        )
    }

    private fun paint(color: Int = 0xFF000000.toInt()) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun stroke(color: Int, width: Float) = paint(color).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
    }
}
