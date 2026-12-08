package com.example.easybooks.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Wo das aufgeschlagene Buch auf dem Bildschirm liegt (Pixel): Ober- und Unterkante der Seite und
 * ihre Breite. Der Lesetisch legt nichts darunter und richtet den Maßstab danach (issues #48, #51).
 */
internal data class BookPlace(val top: Int, val bottom: Int, val pageWidth: Int) {
    companion object {
        /** Auf 8 px gerundet, damit kleine Unterschiede zwischen Seiten den Tisch nicht neu malen. */
        fun of(top: Float, bottom: Float, pageWidth: Float) = BookPlace(snap(top), snap(bottom), snap(pageWidth))

        private fun snap(value: Float) = (value / 8f).roundToInt() * 8
    }
}

/**
 * Der Lesetisch im Reader: Holzplatte und die Dinge darauf, als ein Bild gemalt und gemeinsam
 * weichgezeichnet, damit alles gleich unscharf ist (issue #51).
 *
 * Der Tisch ist [WIDTH] mal so breit wie der Bildschirm. Links liegt, was man neben einer linken
 * Buchseite sieht (Kerzenleuchter, Brille), rechts, was neben einer rechten liegt (Feder,
 * Tintenfass, Brief). So ist sofort klar, auf welcher Seite man ist (issue #37). Beim Blättern
 * gleitet der Tisch genauso weit wie die Seiten, er liegt ja unter dem Buch.
 *
 * Alles ist im Maßstab des Buchs gemalt (eine Seite ist [PAGE_CM] cm breit) und von vorne oben
 * gesehen: Die Tischfläche ist in der Tiefe gestaucht ([TILT]), Höhen etwas weniger ([RISE]).
 * Das Licht fällt von hinten links ein. Gegenstände stehen hinter dem Buch oder liegen davor,
 * nie darunter (issue #48).
 */
internal object Desk {

    /** Der Tisch ist doppelt so breit wie der Bildschirm: links und rechts vom Bundsteg. */
    const val WIDTH = 2f

    /** Gemalt wird in halber Auflösung; das Weichzeichnen macht den Rest. */
    private const val SCALE = 0.5f

    /** Etwas weniger unscharf als die Szenen hinter Bibliothek und Einstellungen. */
    private const val BLUR = 2

    /** Seitenbreite eines alten Buchs in Zentimetern: daraus folgt der Maßstab auf dem Tisch. */
    private const val PAGE_CM = 23f

    /**
     * Malt den Tisch für einen Bildschirm von [width] × [height] Pixeln. Mit [place] liegt dort das
     * aufgeschlagene Buch und die Gegenstände liegen drumherum; ohne (Slideshow) nur Holz.
     */
    fun paint(width: Int, height: Int, place: BookPlace?, dark: Boolean): Bitmap {
        val deskWidth = (width * WIDTH).roundToInt()
        val bw = max(1, (deskWidth * SCALE).roundToInt())
        val bh = max(1, (height * SCALE).roundToInt())
        val sx = bw / deskWidth.toFloat()
        val sy = bh / height.toFloat()
        val c = (place?.pageWidth ?: width) / PAGE_CM

        val pixels = IntArray(bw * bh)
        Wood(c, height.toFloat()).fill(pixels, bw, bh, sx, sy)
        val bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, bw, 0, 0, bw, bh)

        val canvas = Canvas(bitmap)
        canvas.scale(sx, sy)
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.daylight(w * WIDTH, h, dark)
        var flame: Flame? = null
        if (place != null) {
            canvas.bookShadow(w, place, c)
            flame = canvas.objects(w, place, c)
        }
        if (dark) {
            // Abends liegt alles im Dunkeln, nur die Kerze leuchtet.
            canvas.drawRect(0f, 0f, w * WIDTH, h, paint(0xA6000000.toInt()))
        }
        if (flame != null) canvas.candleLight(flame, w, h, c, dark)
        Blur.apply(bitmap, BLUR)
        return bitmap
    }
}

/** Neigung der Ansicht: Tiefe auf dem Tisch wird so gestaucht (Kreise werden flache Ellipsen). */
private const val TILT = 0.64f

/** Senkrechte Höhen erscheinen so verkürzt. */
private const val RISE = 0.77f

private class Flame(val x: Float, val y: Float, val height: Float)

// ------------------------------------------------------------------ Holz

/**
 * Tischplatte aus Nussbaum, Pixel für Pixel: Bretter quer zum Betrachter mit Fugen, darin
 * Jahresringe, bei Fladerschnitt als gewölbte "Kathedralen", dazu dunkle Streifen, hellere und
 * dunklere Zonen und feine Fasern. Weil der Tisch unscharf ist, zählt vor allem die grobe
 * Zeichnung. [c] ist der Maßstab (Pixel pro Zentimeter).
 */
private class Wood(private val c: Float, private val height: Float) {
    private val boardCm = 13.5f
    private val seed = 41

    private class Board(
        val tone: Float,
        val red: Float,
        val arched: Boolean,
        val centerU: Float,
        val centerV: Float,
        val stretch: Float,
        val spacing: Float,
        val seed: Int,
    )

    private val boards = HashMap<Int, Board>()

    private fun board(index: Int): Board = boards.getOrPut(index) {
        val r = Random(seed * 7919 + index * 104729)
        Board(
            tone = 0.88f + r.nextFloat() * 0.2f,
            red = -0.05f + r.nextFloat() * 0.1f,
            arched = r.nextFloat() < 0.8f,
            centerU = 6f + r.nextFloat() * 40f,
            centerV = boardCm * (0.15f + r.nextFloat() * 0.7f),
            stretch = 0.07f + r.nextFloat() * 0.07f,
            spacing = 0.8f + r.nextFloat() * 0.55f,
            seed = r.nextInt(1 shl 20),
        )
    }

    fun fill(pixels: IntArray, bw: Int, bh: Int, sx: Float, sy: Float) {
        val earlyR = 0x90; val earlyG = 0x58; val earlyB = 0x33
        val lateR = 0x33; val lateG = 0x19; val lateB = 0x0B
        val depthScale = 1f / (TILT * c)
        for (py in 0 until bh) {
            val y = (py + 0.5f) / sy
            // Tiefe in cm, vom unteren Bildschirmrand nach hinten gemessen.
            val depth = (height - y) * depthScale + 3.1f
            val index = floor(depth / boardCm).toInt()
            val b = board(index)
            val v = depth - index * boardCm
            // Fugen zwischen den Brettern: dunkler Spalt, davor ein Hauch Schatten.
            val seam = when {
                v < 0.09f || v > boardCm - 0.06f -> 0.3f
                v < 0.4f -> 0.3f + 0.7f * ((v - 0.09f) / 0.31f).pow(0.6f)
                else -> 1f
            }
            for (px in 0 until bw) {
                val u = (px + 0.5f) / sx / c
                // Die Maserung schlängelt sich.
                val du = u + 3f * noise(u * 0.04f, v * 0.15f, b.seed)
                val dv = v - b.centerV + 1.8f * (noise(u * 0.05f, v * 0.25f, b.seed + 1) - 0.5f) +
                    0.5f * (noise(u * 0.3f, v * 1.2f, b.seed + 2) - 0.5f)
                val r = if (b.arched) {
                    val a = b.stretch * (du - b.centerU)
                    sqrt(dv * dv + a * a)
                } else abs(dv)
                val phase = r / b.spacing - floor(r / b.spacing)
                // Frühholz hell, zum Spätholz hin dunkler, dann ein scharfer Sprung.
                val late = smooth((phase - 0.55f) / 0.4f)
                val zone = noise(u * 0.045f, v * 0.2f, b.seed + 5) - 0.5f
                val streak = (noise(u * 0.025f, v * 1.3f, b.seed + 6) - 0.6f).coerceAtLeast(0f)
                val fibers = noise(u * 0.9f, v * 14f, b.seed + 3) - 0.5f
                val t = (0.22f + 0.5f * late + 0.1f * phase + 0.3f * zone + 1.4f * streak + 0.12f * fibers).coerceIn(0f, 1f)
                val light = b.tone * seam
                val red = 1f + b.red
                val pr = ((earlyR + (lateR - earlyR) * t) * light * red).toInt().coerceIn(0, 255)
                val pg = ((earlyG + (lateG - earlyG) * t) * light).toInt().coerceIn(0, 255)
                val pb = ((earlyB + (lateB - earlyB) * t) * light / red).toInt().coerceIn(0, 255)
                pixels[py * bw + px] = (0xFF shl 24) or (pr shl 16) or (pg shl 8) or pb
            }
        }
    }

    private fun smooth(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/** Glattes Wertrauschen (0..1) ohne Wiederholung. */
private fun noise(x: Float, y: Float, seed: Int): Float {
    val x0 = floor(x)
    val y0 = floor(y)
    val ix = x0.toInt()
    val iy = y0.toInt()
    val fx = x - x0
    val fy = y - y0
    val sx = fx * fx * (3f - 2f * fx)
    val sy = fy * fy * (3f - 2f * fy)
    val a = hash(ix, iy, seed)
    val b = hash(ix + 1, iy, seed)
    val c = hash(ix, iy + 1, seed)
    val d = hash(ix + 1, iy + 1, seed)
    return a + (b - a) * sx + (c - a) * sy + (a - b - c + d) * sx * sy
}

private fun hash(i: Int, j: Int, seed: Int): Float {
    var h = i * 374761393 + j * 668265263 + seed * 1442695041
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16777215f
}

// ------------------------------------------------------------------ Licht

/** Tageslicht von hinten links: hinten heller Glanz auf dem Lack, vorn und an den Rändern dunkler. */
private fun Canvas.daylight(w: Float, h: Float, dark: Boolean) {
    if (!dark) {
        // Breiter, weicher Glanz des Fensters auf dem Lack.
        drawRect(0f, 0f, w, h, paint().apply {
            shader = RadialGradient(w * 0.18f, h * 0.02f, h * 0.55f, 0x2EFFF1D6, 0, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(2.2f, 1f, w * 0.18f, h * 0.02f) })
            }
        })
    }
    drawRect(0f, 0f, w, h, paint().apply {
        shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(0x40000000, 0x08000000, 0x00000000, 0x00000000, 0x66000000),
            floatArrayOf(0f, 0.18f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
}

/** Das Buch liegt dick auf dem Tisch und wirft einen weichen Schatten nach vorn rechts. */
private fun Canvas.bookShadow(w: Float, place: BookPlace, c: Float) {
    val page = place.pageWidth.toFloat()
    val paint = paint(0x8C000000.toInt()).apply { maskFilter = BlurMaskFilter(1.1f * c, BlurMaskFilter.Blur.NORMAL) }
    drawRect(w - page + 0.3f * c, place.top + 0.5f * c, w + page + 0.6f * c, place.bottom + 0.75f * c, paint)
}

/** Schein der Kerze auf Tisch und Dingen; danach die Flamme selbst. */
private fun Canvas.candleLight(flame: Flame, w: Float, h: Float, c: Float, dark: Boolean) {
    val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    val reach = if (dark) 28f * c else 16f * c
    drawRect(0f, 0f, w * Desk.WIDTH, h, paint().apply {
        xfermode = add
        shader = RadialGradient(
            flame.x, flame.y + 3f * c, reach,
            intArrayOf(if (dark) 0x70A0602A else 0x30A0703A, if (dark) 0x2A60381A else 0x10604020, 0),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP,
        ).apply { setLocalMatrix(Matrix().apply { setScale(1f, 0.75f, flame.x, flame.y + 3f * c) }) }
    })
    flame(flame, c)
}

// ------------------------------------------------------------------ Anordnung

/**
 * Hinter dem Buch (über seiner Oberkante) stehen Kerzenleuchter und Tintenfass, davor (unter der
 * Unterkante) liegen Brille und Brief. Alles ganz außerhalb des Buchs.
 */
private fun Canvas.objects(w: Float, place: BookPlace, c: Float): Flame {
    val top = place.top.toFloat()
    val bottom = place.bottom.toFloat()
    val gap = 0.9f * c * TILT

    // Links hinter dem Buch: Kerzenstummel im Messingleuchter.
    val dishR = 4.2f * c
    val flame = chamberstick(w * 0.3f, top - gap - dishR * TILT, dishR, c)
    // Links vor dem Buch: zusammengeklappte Lesebrille.
    spectacles(w * 0.5f, bottom + 2f * gap, c)

    // Rechts hinter dem Buch: Schreibfeder auf dem Tisch, daneben das Tintenfass.
    quill(w * 1.08f, top - 1.3f * c * TILT, c)
    val inkR = 2.8f * c
    inkwell(w * 1.72f, top - gap - 0.6f * c * TILT - inkR * TILT, inkR, c)
    // Rechts vor dem Buch: Brief mit Wachssiegel.
    letter(w * 1.46f, bottom + gap, c)
    return flame
}

// ------------------------------------------------------------------ Kerzenleuchter

/**
 * Messingleuchter mit Tropfschale, Griff und Tülle, darin ein heruntergebrannter Kerzenstummel.
 * ([cx], [cy]) ist die Mitte des Tellerbodens. Die Kerze ist so hoch, dass die Flamme noch ins
 * Bild passt. Liefert die Lage der Flamme.
 */
private fun Canvas.chamberstick(cx: Float, cy: Float, r: Float, c: Float): Flame {
    val rise = RISE * c
    val rim = 0.75f * rise
    val rimY = cy - rim
    // Schatten nach vorn rechts
    softShadow(cx + 0.9f * c, cy + 0.35f * c, r * 1.05f, r * TILT * 1.05f, 0.5f, 0.6f * c)

    // Griff: flache, geschwungene Lasche mit Loch rechts am Rand.
    save()
    translate(cx, rimY + 0.15f * rise)
    scale(1f, TILT)
    val handle = Path().apply {
        moveTo(r * 0.82f, -1.1f * c)
        cubicTo(r + 1.2f * c, -1.6f * c, r + 2.9f * c, -1.4f * c, r + 2.9f * c, 0f)
        cubicTo(r + 2.9f * c, 1.4f * c, r + 1.2f * c, 1.6f * c, r * 0.82f, 1.1f * c)
        close()
    }
    drawPath(handle, paint(0xFF5A4018.toInt()).apply { maskFilter = BlurMaskFilter(0.25f * c, BlurMaskFilter.Blur.NORMAL) })
    translate(0f, -0.25f * rise / TILT)
    drawPath(handle, paint().apply { shader = linear(r, -1.6f * c, r + 2.9f * c, 1.6f * c, 0xFFE9C97F.toInt(), 0xFFB08436.toInt(), 0xFF6E5020.toInt()) })
    drawCircle(r + 1.9f * c, 0f, 0.6f * c, paint(0xFF2A1A0C.toInt()))
    drawArc(r + 1.3f * c, -0.6f * c, r + 2.5f * c, 0.6f * c, 200f, 140f, false, stroke(0xAAFFF0C0.toInt(), 0.12f * c))
    restore()

    // Teller: Außenwand, Rand, Mulde.
    cylinder(cx, cy, r, rim, brassShader(cx - r, cx + r))
    drawOval(cx - r, rimY - r * TILT, cx + r, rimY + r * TILT, paint().apply {
        shader = linear(cx - r, rimY - r * TILT, cx + r * 0.6f, rimY + r * TILT, 0xFFF4DA98.toInt(), 0xFFC9A04E.toInt(), 0xFF8C6A2C.toInt())
    })
    val inner = r - 0.45f * c
    drawOval(cx - inner, rimY - inner * TILT, cx + inner, rimY + inner * TILT, paint().apply {
        shader = linear(0f, rimY - inner * TILT, 0f, rimY + inner * TILT, 0xFFE3C27A.toInt(), 0xFFB88E42.toInt(), 0xFF6E5020.toInt())
    })
    drawArc(cx - inner, rimY - inner * TILT, cx + inner, rimY + inner * TILT, 200f, 70f, false, stroke(0xCCFFF3CC.toInt(), 0.14f * c))
    drawArc(cx - r, rimY - r * TILT, cx + r, rimY + r * TILT, 20f, 140f, false, stroke(0x99FFF0C8.toInt(), 0.1f * c))

    // Tülle mit Kragen
    val socketR = 1.45f * c
    val socketH = 1.1f * rise
    softShadow(cx + 0.6f * c, rimY + 0.2f * c, socketR * 1.3f, socketR * TILT * 1.3f, 0.35f, 0.3f * c)
    cylinder(cx, rimY, socketR, socketH, brassShader(cx - socketR, cx + socketR))
    val lipR = 1.75f * c
    val lipY = rimY - socketH
    cylinder(cx, lipY + 0.18f * rise, lipR, 0.18f * rise, brassShader(cx - lipR, cx + lipR))
    drawOval(cx - lipR, lipY - lipR * TILT, cx + lipR, lipY + lipR * TILT, paint(0xFFDDBB6E.toInt()))

    // Kerze: so hoch, dass Docht und Flamme unter den oberen Bildrand passen.
    val candleR = 1.15f * c
    val flameH = 2.5f * rise
    val room = lipY - (flameH + 0.6f * rise + 0.4f * c)
    val candleH = room.coerceIn(1.4f * rise, 9f * rise)
    val candleTop = lipY - candleH
    cylinder(cx, lipY, candleR, candleH, waxShader(cx - candleR, cx + candleR))
    // Das Wachs leuchtet oben vom Licht der Flamme.
    drawRect(cx - candleR, candleTop, cx + candleR, candleTop + 1.2f * rise, paint().apply {
        shader = linear(0f, candleTop, 0f, candleTop + 1.2f * rise, 0x66FFE2A6, 0)
    })
    // Geschmolzener See oben, mit Rand
    drawOval(cx - candleR, candleTop - candleR * TILT, cx + candleR, candleTop + candleR * TILT, paint(0xFFF6EBCF.toInt()))
    val pool = candleR * 0.8f
    drawOval(cx - pool, candleTop - pool * TILT, cx + pool, candleTop + pool * TILT, paint().apply {
        shader = RadialGradient(cx, candleTop, pool, 0xFFFFE7A8.toInt(), 0xFFE9D4A2.toInt(), Shader.TileMode.CLAMP)
    })
    // Wachstropfen an der Seite, einer läuft bis in die Tülle.
    val drip = paint().apply { shader = linear(cx - candleR, 0f, cx + candleR, 0f, 0xFFFFF8E8.toInt(), 0xFFE4D6B6.toInt()) }
    for ((dx, len) in listOf(-0.55f to 0.55f, 0.15f to 0.95f, 0.7f to 0.4f)) {
        val x = cx + dx * candleR
        val y0 = candleTop + candleR * TILT * sqrt(1f - dx * dx) - 0.05f * c
        val y1 = (y0 + len * candleH).coerceAtMost(lipY + 0.1f * c)
        drawRoundRect(x - 0.2f * c, y0, x + 0.2f * c, y1, 0.2f * c, 0.2f * c, drip)
        drawCircle(x, y1 - 0.1f * c, 0.26f * c, drip)
    }
    // Docht
    val wickTop = candleTop - 0.55f * rise
    drawPath(Path().apply { moveTo(cx, candleTop); quadTo(cx + 0.05f * c, candleTop - 0.3f * rise, cx + 0.14f * c, wickTop) },
        stroke(0xFF1A120C.toInt(), 0.16f * c))
    drawCircle(cx + 0.14f * c, wickTop, 0.1f * c, paint(0xFFE05A20.toInt()))
    return Flame(cx + 0.1f * c, wickTop, flameH)
}

/** Kerzenflamme: blauer Fuß, weißgelber Kern, orangefarbener Saum und ein Lichthof. */
private fun Canvas.flame(f: Flame, c: Float) {
    val x = f.x
    val base = f.y + 0.15f * c
    val h = f.height
    val half = 0.48f * c
    drawCircle(x, base - h * 0.45f, h * 1.6f, paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        shader = RadialGradient(x, base - h * 0.45f, h * 1.6f, 0x66FFB04A, 0, Shader.TileMode.CLAMP)
    })
    val outline = Path().apply {
        moveTo(x, base + 0.1f * c)
        cubicTo(x - half * 1.25f, base, x - half * 0.9f, base - h * 0.55f, x + 0.05f * c, base - h)
        cubicTo(x + half * 0.9f, base - h * 0.55f, x + half * 1.25f, base, x, base + 0.1f * c)
        close()
    }
    drawPath(outline, paint().apply {
        shader = linear(0f, base, 0f, base - h, 0xFFF08A2A.toInt(), 0xFFFFC65A.toInt(), 0xFFFF9A30.toInt(), 0x00FF8020)
    })
    // Kern
    drawOval(x - half * 0.55f, base - h * 0.62f, x + half * 0.55f, base - h * 0.04f, paint().apply {
        shader = RadialGradient(x, base - h * 0.3f, half * 0.9f, 0xFFFFFCF0.toInt(), 0x00FFF0C0, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(0.7f, 1.6f, x, base - h * 0.3f) })
        }
    })
    // Blauer Fuß um den Docht
    drawOval(x - half * 0.6f, base - h * 0.14f, x + half * 0.6f, base + 0.08f * c, paint(0x704A6AE0))
}

// ------------------------------------------------------------------ Tintenfass und Feder

/**
 * Bauchiges Tintenfass aus dickem Glas mit Messinghals; darin steht die Tinte etwa zu zwei
 * Dritteln. ([cx], [cy]) ist die Mitte des Bodens, [r] der Radius.
 */
private fun Canvas.inkwell(cx: Float, cy: Float, r: Float, c: Float) {
    val rise = RISE * c
    val bodyH = 2.4f * rise
    val neckR = 1.05f * c
    val shoulderH = 1.15f * rise
    val neckH = 0.75f * rise
    val bodyTop = cy - bodyH
    val neckBase = bodyTop - shoulderH
    val neckTop = neckBase - neckH
    val ry = r * TILT

    // Schatten nach vorn rechts, darin das grünliche Licht, das das Glas bündelt.
    softShadow(cx + 1.4f * c, cy + 0.5f * c, r * 1.35f, ry * 1.3f, 0.55f, 0.5f * c)
    drawOval(cx + 0.7f * c, cy + 0.1f * c, cx + 2.4f * c, cy + 0.1f * c + 0.9f * c * TILT, paint(0x2850C890).apply {
        maskFilter = BlurMaskFilter(0.35f * c, BlurMaskFilter.Blur.NORMAL)
    })

    val glass = Path().apply {
        moveTo(cx - r, bodyTop)
        lineTo(cx - r, cy)
        arcTo(cx - r, cy - ry, cx + r, cy + ry, 180f, -180f, false)
        lineTo(cx + r, bodyTop)
        cubicTo(cx + r, bodyTop - shoulderH * 0.7f, cx + neckR * 1.3f, neckBase + 0.1f * rise, cx + neckR, neckBase)
        lineTo(cx - neckR, neckBase)
        cubicTo(cx - neckR * 1.3f, neckBase + 0.1f * rise, cx - r, bodyTop - shoulderH * 0.7f, cx - r, bodyTop)
        close()
    }
    // Dunkles Glas voller Tinte
    drawPath(glass, paint().apply {
        shader = LinearGradient(
            cx - r, 0f, cx + r, 0f,
            longArrayOf(0xFF22342C, 0xFF0B1210, 0xFF05080A, 0xFF0A100E, 0xFF2A3E36).map { it.toInt() }.toIntArray(),
            floatArrayOf(0f, 0.12f, 0.5f, 0.86f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    // Oberhalb der Tinte ist das Glas durchsichtig grünlich.
    val inkLevel = cy - bodyH * 0.62f
    save()
    clipPath(glass)
    drawRect(cx - r, neckTop, cx + r, inkLevel, paint().apply {
        shader = LinearGradient(cx - r, 0f, cx + r, 0f, intArrayOf(0xC0405A4A.toInt(), 0x90304A3C.toInt(), 0xC0486A58.toInt()), null, Shader.TileMode.CLAMP)
    })
    // Tintenspiegel
    drawOval(cx - r * 0.93f, inkLevel - ry * 0.93f, cx + r * 0.93f, inkLevel + ry * 0.93f, paint(0xFF05070A.toInt()))
    drawArc(cx - r * 0.93f, inkLevel - ry * 0.93f, cx + r * 0.93f, inkLevel + ry * 0.93f, 200f, 110f, false, stroke(0x5590B0C8, 0.1f * c))
    // Dicker Glasboden
    drawRect(cx - r, cy - 0.5f * rise, cx + r, cy + ry, paint().apply {
        shader = linear(0f, cy - 0.5f * rise, 0f, cy + ry, 0x00000000, 0x305A7A68, 0x10000000)
    })
    // Spiegelungen: Fenster links als heller Streifen, schmaler Saum rechts, Glanz auf der Schulter.
    drawRoundRect(cx - r * 0.62f, bodyTop - shoulderH * 0.1f, cx - r * 0.44f, cy - 0.35f * rise, 0.3f * c, 0.3f * c, paint().apply {
        shader = linear(cx - r * 0.62f, 0f, cx - r * 0.44f, 0f, 0x10FFFFFF, 0x90FFFFFF.toInt(), 0x20FFFFFF)
    })
    drawRect(cx + r * 0.8f, bodyTop, cx + r * 0.9f, cy - 0.3f * rise, paint(0x40FFFFFF))
    restore()
    drawArc(cx - r * 0.95f, bodyTop - shoulderH * 0.9f, cx + r * 0.95f, bodyTop + shoulderH * 0.5f, 195f, 55f, false,
        stroke(0xB0FFFFFF.toInt(), 0.18f * c))
    drawArc(cx - r, cy - ry, cx + r, cy + ry, 30f, 120f, false, stroke(0x50B0D0C0, 0.12f * c))

    // Messinghals mit Öffnung voller Tinte
    cylinder(cx, neckBase + 0.05f * rise, neckR, neckH, brassShader(cx - neckR, cx + neckR))
    drawOval(cx - neckR, neckTop - neckR * TILT, cx + neckR, neckTop + neckR * TILT, paint(0xFFE7C987.toInt()))
    val hole = neckR * 0.72f
    drawOval(cx - hole, neckTop - hole * TILT, cx + hole, neckTop + hole * TILT, paint(0xFF040506.toInt()))
    drawArc(cx - hole, neckTop - hole * TILT, cx + hole, neckTop + hole * TILT, 20f, 120f, false, stroke(0x6090B0C8, 0.08f * c))
}

/**
 * Schreibfeder, flach auf dem Tisch: Spitze bei ([x], [y]) nach vorn links, die Fahne schräg nach
 * hinten rechts. Länge 30 cm; was über den oberen Rand ragt, ist nicht zu sehen.
 */
private fun Canvas.quill(x: Float, y: Float, c: Float) {
    val length = 30f * c
    val angle = -40f
    save()
    translate(x, y)
    scale(1f, TILT)
    rotate(angle)
    // Leicht gebogener Kiel entlang der x-Achse (in der Tischebene)
    fun bend(t: Float) = -0.9f * c * sin(PI.toFloat() * t)
    val vaneStart = 0.26f
    val steps = 60
    val upper = ArrayList<FloatArray>()
    val lower = ArrayList<FloatArray>()
    for (i in 0..steps) {
        val t = vaneStart + (1f - vaneStart) * i / steps
        val s = (t - vaneStart) / (1f - vaneStart)
        val px = t * length
        val py = bend(t)
        // Breite Fahne auf der einen, schmale auf der anderen Seite, zum Ende rund.
        val shape = vaneShape(s)
        val notch = if ((s * 13f).toInt() % 4 == 1) 0.88f else 1f
        upper += floatArrayOf(px + 0.6f * c * s, py - 2.3f * c * shape * notch)
        lower += floatArrayOf(px + 0.3f * c * s, py + 0.95f * c * shape)
    }
    val vane = Path().apply {
        moveTo(vaneStart * length, bend(vaneStart))
        for (p in upper) lineTo(p[0], p[1])
        for (p in lower.asReversed()) lineTo(p[0], p[1])
        close()
    }
    // Schatten: Die Feder liegt auf dem gebogenen Kiel, die Fahne schwebt etwas.
    save()
    translate(0.35f * c, 0.55f * c)
    drawPath(vane, paint(0x60000000).apply { maskFilter = BlurMaskFilter(0.35f * c, BlurMaskFilter.Blur.NORMAL) })
    drawLine(0f, 0f, length, 0f, stroke(0x70000000, 0.35f * c).apply { maskFilter = BlurMaskFilter(0.2f * c, BlurMaskFilter.Blur.NORMAL) })
    restore()
    drawPath(vane, paint().apply {
        shader = LinearGradient(0f, -2.3f * c, 0f, 1f * c,
            intArrayOf(0xFFCFC3AE.toInt(), 0xFFF7F2E6.toInt(), 0xFFFFFDF6.toInt(), 0xFFE6DCC8.toInt()),
            floatArrayOf(0f, 0.35f, 0.6f, 1f), Shader.TileMode.CLAMP)
    })
    // Äste der Fahne, schräg zur Spitze
    val barbDark = stroke(0x30402A10, 0.05f * c)
    val barbLight = stroke(0x50FFFFFF, 0.05f * c)
    val count = 90
    for (i in 2 until count - 2) {
        val t = vaneStart + (1f - vaneStart) * i / count
        val s = (t - vaneStart) / (1f - vaneStart)
        val shape = vaneShape(s)
        val px = t * length
        val py = bend(t)
        val paint = if (i % 2 == 0) barbDark else barbLight
        drawLine(px, py, px + 1.6f * c * shape, py - 2.2f * c * shape, paint)
        drawLine(px, py, px + 0.7f * c * shape, py + 0.9f * c * shape, paint)
    }
    // Flaum am Ansatz der Fahne
    val down = stroke(0x80FFFFFF.toInt(), 0.07f * c)
    val random = Random(3)
    for (i in 0 until 26) {
        val px = (vaneStart - 0.02f + random.nextFloat() * 0.05f) * length
        val a = -150f + random.nextFloat() * 300f
        val l = (0.5f + random.nextFloat() * 0.9f) * c
        drawLine(px, bend(px / length), px + l * cos(a * PI.toFloat() / 180f), bend(px / length) + l * sin(a * PI.toFloat() / 180f), down)
    }
    // Kiel: vorn durchsichtig hornfarben mit Tinte an der Spitze, dann weißer Schaft.
    val shaft = Path().apply { moveTo(0f, 0f); for (i in 1..40) { val t = i / 40f; lineTo(t * length, bend(t)) } }
    drawPath(shaft, stroke(0xFFE9DFC8.toInt(), 0.32f * c).apply { strokeCap = Paint.Cap.ROUND })
    drawPath(shaft, stroke(0x80FFFFFF.toInt(), 0.1f * c).apply { strokeCap = Paint.Cap.ROUND })
    drawLine(0.2f * c, bend(0.2f / 30f), vaneStart * length, bend(vaneStart), stroke(0xFFD8C8A0.toInt(), 0.42f * c).apply { strokeCap = Paint.Cap.ROUND })
    drawLine(0.25f * c, -0.08f * c, vaneStart * length * 0.9f, bend(vaneStart * 0.9f) - 0.08f * c, stroke(0x90FFFFF0.toInt(), 0.1f * c))
    drawPath(Path().apply { moveTo(-0.5f * c, 0f); lineTo(0.9f * c, -0.22f * c); lineTo(0.9f * c, 0.22f * c); close() }, paint(0xFF1C1A20.toInt()))
    restore()
}

/** Breite der Fahne entlang der Feder (0 = Ansatz, 1 = Ende): schnell breit, zum Ende rund. */
private fun vaneShape(s: Float): Float = sin(PI.toFloat() * s.coerceIn(0f, 1f).pow(0.75f)).coerceAtLeast(0f).pow(0.5f)

// ------------------------------------------------------------------ Brille und Brief

/**
 * Zusammengeklappte Lesebrille mit runden Gläsern und Messingfassung. Die Gläser stehen schräg,
 * die Bügel liegen dahinter auf dem Tisch. [top] ist der hinterste Punkt.
 */
private fun Canvas.spectacles(cx: Float, top: Float, c: Float) {
    val r = 2.2f * c
    val lensTilt = 0.8f
    val ry = r * lensTilt
    val spread = 3.15f * c
    val cy = top + ry + 0.3f * c
    save()
    rotate(-5f, cx, cy)
    // Schatten der Fassung fallen nach vorn auf den Tisch.
    for (dx in floatArrayOf(-spread, spread)) {
        drawOval(cx + dx - r + 0.5f * c, cy - ry * 0.4f + 0.9f * c, cx + dx + r + 0.5f * c, cy + ry * 0.75f + 0.9f * c,
            stroke(0x70000000, 0.3f * c).apply { maskFilter = BlurMaskFilter(0.3f * c, BlurMaskFilter.Blur.NORMAL) })
        // Durch das Glas gebündeltes Licht
        drawOval(cx + dx - r * 0.5f + 0.6f * c, cy + 0.6f * c, cx + dx + r * 0.3f + 0.6f * c, cy + ry * 0.55f + 0.6f * c,
            paint(0x22FFF0D0).apply { maskFilter = BlurMaskFilter(0.4f * c, BlurMaskFilter.Blur.NORMAL) })
    }
    // Bügel hinter den Gläsern, eingeklappt und überkreuzt
    val temple = stroke(0xFF9C7A36.toInt(), 0.16f * c).apply { strokeCap = Paint.Cap.ROUND }
    val templeShine = stroke(0x80FFF0C0.toInt(), 0.06f * c)
    val hingeY = cy - ry * 0.35f
    for (side in floatArrayOf(-1f, 1f)) {
        val hx = cx + side * (spread + r)
        val end = cx - side * (spread * 0.55f)
        val bow = Path().apply {
            moveTo(hx, hingeY)
            cubicTo(hx - side * 1.5f * c, hingeY - 0.9f * c, end + side * 2f * c, hingeY - 1.4f * c - side * 0.2f * c, end, hingeY - 1.1f * c - side * 0.2f * c)
            quadTo(end - side * 1.2f * c, hingeY - 0.9f * c, end - side * 1.3f * c, hingeY + 0.2f * c)
        }
        drawPath(bow, stroke(0x50000000, 0.2f * c).apply { maskFilter = BlurMaskFilter(0.2f * c, BlurMaskFilter.Blur.NORMAL) })
        drawPath(bow, temple)
        drawPath(bow, templeShine)
    }
    // Gläser: durchsichtig, mit Spiegelung
    for (dx in floatArrayOf(-spread, spread)) {
        val lx = cx + dx
        drawOval(lx - r, cy - ry, lx + r, cy + ry, paint().apply {
            shader = linear(lx - r, cy - ry, lx + r, cy + ry, 0x30FFFFFF, 0x0AFFFFFF, 0x20E8F0FF)
        })
        drawArc(lx - r * 0.78f, cy - ry * 0.78f, lx + r * 0.78f, cy + ry * 0.78f, 195f, 65f, false, stroke(0xB0FFFFFF.toInt(), 0.18f * c))
        drawArc(lx - r * 0.6f, cy - ry * 0.6f, lx + r * 0.6f, cy + ry * 0.6f, 20f, 40f, false, stroke(0x50FFFFFF, 0.1f * c))
    }
    // Fassung aus Messingdraht
    for (dx in floatArrayOf(-spread, spread)) {
        val lx = cx + dx
        drawOval(lx - r, cy - ry, lx + r, cy + ry, stroke(0xFF6E5020.toInt(), 0.24f * c))
        drawOval(lx - r, cy - ry, lx + r, cy + ry, stroke(0xFFC49A45.toInt(), 0.15f * c))
        drawArc(lx - r, cy - ry, lx + r, cy + ry, 190f, 80f, false, stroke(0xFFF6DE9C.toInt(), 0.08f * c))
        // Scharnier außen
        val hx = lx + (if (dx < 0) -r else r)
        drawRoundRect(hx - 0.22f * c, hingeY - 0.3f * c, hx + 0.22f * c, hingeY + 0.3f * c, 0.1f * c, 0.1f * c,
            paint().apply { shader = brassShader(hx - 0.22f * c, hx + 0.22f * c) })
    }
    // Steg
    val bridge = Path().apply {
        moveTo(cx - spread + r * 0.96f, cy - ry * 0.3f)
        cubicTo(cx - 0.4f * c, cy - ry * 0.75f, cx + 0.4f * c, cy - ry * 0.75f, cx + spread - r * 0.96f, cy - ry * 0.3f)
    }
    drawPath(bridge, stroke(0xFF6E5020.toInt(), 0.24f * c))
    drawPath(bridge, stroke(0xFFD8B263.toInt(), 0.13f * c))
    restore()
}

/**
 * Brief im Umschlag aus gelblichem Büttenpapier, die Klappe mit rotem Wachssiegel verschlossen.
 * Er liegt leicht schräg; [top] ist sein hinterster Punkt.
 */
private fun Canvas.letter(cx: Float, top: Float, c: Float) {
    val hw = 7.5f * c
    val hh = 5.25f * c
    val angle = -4f
    val rad = angle * PI.toFloat() / 180f
    val halfDepth = hw * abs(sin(rad)) + hh * cos(rad)
    val cy = top + halfDepth * TILT
    save()
    translate(cx, cy)
    scale(1f, TILT)
    rotate(angle)
    // Schatten, das Papier liegt nicht ganz flach.
    drawRect(-hw + 0.3f * c, -hh + 0.5f * c, hw + 0.5f * c, hh + 0.8f * c, paint(0x80000000.toInt()).apply {
        maskFilter = BlurMaskFilter(0.45f * c, BlurMaskFilter.Blur.NORMAL)
    })
    // Papier
    drawRect(-hw, -hh, hw, hh, paint().apply {
        shader = linear(-hw, -hh, hw, hh, 0xFFF4EAD0.toInt(), 0xFFE9DBBA.toInt(), 0xFFD9C7A0.toInt())
    })
    drawRect(-hw, -hh, hw, hh, Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(Textures.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        alpha = 200
    })
    // Seitenklappen: feine Falzlinien von unten
    val fold = stroke(0x30000000, 0.06f * c)
    drawLine(-hw, hh, -2.2f * c, 0.6f * c, fold)
    drawLine(hw, hh, 2.2f * c, 0.6f * c, fold)
    // Obere Klappe mit Schatten an ihrer Kante
    val tipY = -hh + 4.3f * c
    val flap = Path().apply { moveTo(-hw, -hh); lineTo(0f, tipY); lineTo(hw, -hh); close() }
    save()
    translate(0.1f * c, 0.22f * c)
    drawPath(flap, paint(0x40000000).apply { maskFilter = BlurMaskFilter(0.2f * c, BlurMaskFilter.Blur.NORMAL) })
    restore()
    drawPath(flap, paint().apply { shader = linear(0f, -hh, 0f, tipY, 0xFFF6EED8.toInt(), 0xFFE8DAB8.toInt()) })
    drawPath(Path().apply { moveTo(-hw, -hh); lineTo(0f, tipY); lineTo(hw, -hh) }, stroke(0x50705030, 0.06f * c))
    // Helle Papierkante hinten
    drawLine(-hw, -hh, hw, -hh, stroke(0xA0FFFFFF.toInt(), 0.08f * c))
    restore()
    seal(cx, cy, tipY, angle, c)
}

/** Wachssiegel auf der Spitze der Klappe: erhabener Klecks mit eingeprägtem Ring und Rosette. */
private fun Canvas.seal(cx: Float, cy: Float, tipY: Float, angle: Float, c: Float) {
    val r = 1.55f * c
    val random = Random(11)
    val blob = Path()
    val points = 28
    for (i in 0..points) {
        val a = 2f * PI.toFloat() * i / points
        val rr = r * (1f + 0.07f * sin(3f * a) + 0.05f * (random.nextFloat() - 0.5f))
        val x = rr * cos(a)
        val y = rr * sin(a)
        if (i == 0) blob.moveTo(x, y) else blob.lineTo(x, y)
    }
    blob.close()
    val thick = 0.35f * c * RISE
    save()
    translate(cx, cy)
    scale(1f, TILT)
    rotate(angle)
    translate(0f, tipY)
    // Schatten und Wachsrand (die Seite des Kleckses)
    save()
    translate(0.35f * c, 0.5f * c)
    drawPath(blob, paint(0x70000000).apply { maskFilter = BlurMaskFilter(0.3f * c, BlurMaskFilter.Blur.NORMAL) })
    restore()
    drawPath(blob, paint(0xFF5C140C.toInt()))
    translate(0f, -thick / TILT)
    drawPath(blob, paint().apply {
        shader = RadialGradient(-0.5f * c, -0.6f * c, r * 1.7f,
            intArrayOf(0xFFC0402C.toInt(), 0xFF962A1C.toInt(), 0xFF6A1A10.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    })
    // Eingeprägter Ring: Schatten oben links, Licht unten rechts
    val ring = r * 0.68f
    drawCircle(-0.04f * c, -0.04f * c, ring, stroke(0x90400C06.toInt(), 0.14f * c))
    drawCircle(0.04f * c, 0.05f * c, ring, stroke(0x60FF9A80, 0.08f * c))
    // Rosette in der Mitte
    for (i in 0 until 6) {
        val a = 2f * PI.toFloat() * i / 6
        val x = 0.42f * c * cos(a)
        val y = 0.42f * c * sin(a)
        drawCircle(x - 0.03f * c, y - 0.03f * c, 0.22f * c, paint(0x80400C06.toInt()))
        drawCircle(x + 0.02f * c, y + 0.02f * c, 0.17f * c, paint(0xFF8E2A1E.toInt()))
    }
    drawCircle(0f, 0f, 0.2f * c, paint(0xFFA8382A.toInt()))
    // Glanzlicht
    drawOval(-1.0f * c, -1.05f * c, -0.3f * c, -0.7f * c, paint(0x70FFFFFF).apply { maskFilter = BlurMaskFilter(0.12f * c, BlurMaskFilter.Blur.NORMAL) })
    restore()
}

// ------------------------------------------------------------------ Hilfen

/**
 * Senkrechter Zylinder ohne Deckel: Boden-Mitte ([cx], [base]), Radius [r], Höhe [h]
 * (schon verkürzt). Die Seite wird mit [side] gefüllt; die Deckfläche malt der Aufrufer.
 */
private fun Canvas.cylinder(cx: Float, base: Float, r: Float, h: Float, side: Shader) {
    val ry = r * TILT
    val path = Path().apply {
        moveTo(cx - r, base - h)
        lineTo(cx - r, base)
        arcTo(cx - r, base - ry, cx + r, base + ry, 180f, -180f, false)
        lineTo(cx + r, base - h)
        arcTo(cx - r, base - h - ry, cx + r, base - h + ry, 0f, -180f, false)
        close()
    }
    drawPath(path, paint().apply { shader = side })
}

/** Weicher, elliptischer Schatten auf dem Tisch. */
private fun Canvas.softShadow(cx: Float, cy: Float, rx: Float, ry: Float, strength: Float, blur: Float) {
    drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint((strength * 255).roundToInt() shl 24).apply {
        maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    })
}

/** Poliertes Messing an einer runden Form, Licht von links. */
private fun brassShader(x0: Float, x1: Float): Shader = LinearGradient(
    x0, 0f, x1, 0f,
    longArrayOf(0xFF7A5A24, 0xFFF6DC98, 0xFFD2A955, 0xFF8C6A2C, 0xFF4E3812, 0xFF7A5A24).map { it.toInt() }.toIntArray(),
    floatArrayOf(0f, 0.22f, 0.42f, 0.7f, 0.92f, 1f),
    Shader.TileMode.CLAMP,
)

/** Bienenwachs, durchscheinend, Licht von links. */
private fun waxShader(x0: Float, x1: Float): Shader = LinearGradient(
    x0, 0f, x1, 0f,
    longArrayOf(0xFFD9C9A2, 0xFFFBF4E2, 0xFFEFE3C4, 0xFFCDBB92, 0xFFB09C72).map { it.toInt() }.toIntArray(),
    floatArrayOf(0f, 0.25f, 0.5f, 0.8f, 1f),
    Shader.TileMode.CLAMP,
)

private fun paint(color: Int = 0xFF000000.toInt()) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

private fun stroke(color: Int, width: Float) = paint(color).apply {
    style = Paint.Style.STROKE
    strokeWidth = width
}

private fun linear(x0: Float, y0: Float, x1: Float, y1: Float, vararg colors: Int): Shader =
    LinearGradient(x0, y0, x1, y1, colors, null, Shader.TileMode.CLAMP)
