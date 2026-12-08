package com.example.easybooks.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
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
import kotlin.math.asin
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Gemalte Hintergründe der alten Bücherei:
 * - [library]: Bücherwand hinter der Bibliothek
 * - [study]: Schreibtisch in der Bibliothek hinter den Einstellungen
 * - [deskObjects]: Leuchter, Brille, Tintenfass mit Feder und Brief auf dem Lesetisch im Reader
 *
 * Wie die Strukturen in [Textures] entstehen sie im Code, in den Farben der [Palette].
 * Gemalt wird in einem Bruchteil der Bildschirmauflösung ([SCALE]) und danach weichgezeichnet:
 * Der Hintergrund ist leicht unscharf, der Blick bleibt auf der Oberfläche davor.
 * Alle Maße sind in Bildschirm-Pixeln angegeben, die Leinwand rechnet sie herunter.
 */
internal object Scenes {

    /** Gemalt wird in einem Drittel der Auflösung; beim Anzeigen wird weich vergrößert. */
    const val SCALE = 1f / 3f

    /** Der Lesetisch ist so viel breiter als der Bildschirm (siehe [readerDesk]). */
    const val DESK_WIDTH = 1.5f

    /** Bücherwand der Bibliothek. */
    fun library(width: Int, height: Int, density: Float, dark: Boolean): Bitmap =
        render(width, height, blur = 2) { c ->
            val w = width.toFloat()
            val h = height.toFloat()
            c.bookshelfWall(0f, 0f, w, h, density, scale = 1f, random = Random(7))
            c.roomLight(w, h, dark, lightX = w * 0.5f, lightY = h * 0.2f)
        }

    /**
     * Vor einem Schreibtisch in der Bibliothek stehen: oben die Regale, davor die hintere
     * Tischkante mit Lampe, Tintenfass und Büchern, darunter die Tischplatte mit grüner
     * Schreibunterlage. Auf ihr liegen die Einstellungen wie Karten (siehe [STUDY_EDGE]).
     */
    fun study(width: Int, height: Int, density: Float, dark: Boolean): Bitmap =
        render(width, height, blur = 2) { c ->
            val w = width.toFloat()
            val h = height.toFloat()
            // Maßstab der Dinge auf dem Tisch: wie auf einem 412 dp breiten Bildschirm.
            val k = w / 412f
            val edge = h * STUDY_EDGE
            c.bookshelfWall(0f, 0f, w, edge, density, scale = 0.62f, random = Random(19))
            // Die Regale stehen weiter hinten: etwas dunkler.
            c.drawRect(0f, 0f, w, edge, paint(0x38000000))
            c.deskTop(w, h, edge, k)
            c.roomLight(w, h, dark, lightX = w * LAMP_X, lightY = edge)
            c.lampLight(w * LAMP_X, edge + LAMP_BASE * k, w, h, k, dark)
        }

    /** Hintere Kante des Schreibtischs (Anteil der Höhe); die Einstellungen beginnen knapp darunter. */
    const val STUDY_EDGE = 0.27f

    private const val LAMP_X = 0.2f
    private const val LAMP_BASE = 22f

    /**
     * Dinge auf dem Lesetisch, auf durchsichtigem Grund, [DESK_WIDTH] mal so breit wie der
     * Bildschirm. Links liegt, was man neben einer linken Buchseite sieht (Leuchter, Brille),
     * rechts, was neben einer rechten liegt (Tintenfass mit Feder, Brief mit Siegel). Beides
     * liegt außen, so ist sofort klar, auf welcher Seite des Buchs man gerade ist (issue #37).
     */
    fun deskObjects(width: Int, height: Int, density: Float, dark: Boolean): Bitmap =
        render((width * DESK_WIDTH).roundToInt(), height, blur = 2) { c ->
            val w = width.toFloat()
            val h = height.toFloat()
            val k = density * 1.15f
            val right = w * (DESK_WIDTH - 1f)
            // Oben stehen die Dinge hinter dem Buch, unten liegen sie davor.
            val top = h * 0.165f
            val bottom = h * 0.905f
            c.candlestick(w * 0.2f, top, k)
            c.spectacles(w * 0.27f, bottom, k, angle = -14f)
            val ink = right + w * 0.78f
            c.inkwell(ink, top, k)
            c.quill(ink + 1f * k, top - 43f * k, ink + 46f * k, top - 128f * k, k)
            c.letter(right + w * 0.72f, bottom, k, angle = -7f)
            // Im dunklen Design liegt alles im Schatten, nur die Kerze leuchtet.
            if (dark) {
                c.drawRect(0f, 0f, w * DESK_WIDTH, h, paint(0x80000000.toInt()).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                })
            }
            c.flame(w * 0.2f, top, k, dark)
        }

    private inline fun render(width: Int, height: Int, blur: Int, paint: (Canvas) -> Unit): Bitmap {
        val bw = max(1, (width * SCALE).roundToInt())
        val bh = max(1, (height * SCALE).roundToInt())
        val bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(bw / width.toFloat(), bh / height.toFloat())
        paint(canvas)
        Blur.apply(bitmap, blur)
        return bitmap
    }
}

// ------------------------------------------------------------------ Bücherwand

/** Lederfarben der Buchrücken, aus der Palette der App. */
private val BookColors: IntArray = longArrayOf(
    0xFF3B1F1A, // Mahagoni-Leder
    0xFF5E3526,
    0xFF8E2A1E, // Siegelrot
    0xFF6A2117,
    0xFF2F4A2F, // Bibliotheksgrün
    0xFF3F5E3E,
    0xFF2C4446, // dunkles Petrol
    0xFF8B5A2B, // Sattelbraun
    0xFFA27646,
    0xFFD2BD92, // Pergament
    0xFFB89E70,
    0xFF4A3A28,
    0xFF221A14,
).map { it.toInt() }.toIntArray()

private const val GOLD = 0xFFC9A55A.toInt()

/**
 * Regalwand von vorn: Gesims oben, Seitenwände zwischen den Fächern, Regalböden und Bücher.
 * [scale] verkleinert alles (weiter hinten im Raum).
 */
private fun Canvas.bookshelfWall(l: Float, t: Float, r: Float, b: Float, d: Float, scale: Float, random: Random) {
    val u = d * scale
    save()
    clipRect(l, t, r, b)
    // Rückwand der Fächer
    drawRect(l, t, r, b, paint(0xFF1C0F08.toInt()))
    drawRect(l, t, r, b, woodPaint(1.5f * scale, alpha = 70))

    val upright = 18f * u
    val cornice = 30f * u
    val board = 15f * u
    val pitch = 152f * u
    val width = r - l
    val bays = max(1, (width / (210f * u)).roundToInt())
    val xs = FloatArray(bays + 1) { l + width * it / bays }

    val boards = ArrayList<Float>()
    var top = t + cornice
    while (top < b) {
        val floor = top + pitch - board
        for (i in 0 until bays) {
            val x0 = xs[i] + upright / 2f
            val x1 = xs[i + 1] - upright / 2f
            books(x0, x1, floor, floor - top, u, random)
            // Schatten unter dem Regalboden darüber und an den Seitenwänden.
            val shadow = 40f * u
            drawRect(x0, top, x1, top + shadow, paint().apply { shader = linear(0f, top, 0f, top + shadow, 0xA0000000.toInt(), 0) })
            val side = 16f * u
            drawRect(x0, top, x0 + side, floor, paint().apply { shader = linear(x0, 0f, x0 + side, 0f, 0x80000000.toInt(), 0) })
            drawRect(x1 - side, top, x1, floor, paint().apply { shader = linear(x1, 0f, x1 - side, 0f, 0x80000000.toInt(), 0) })
        }
        boards += floor
        top = floor + board
    }
    for (y in boards) shelfBoard(l, r, y, board, u, scale)
    for (x in xs) upright(x - upright / 2f, x + upright / 2f, t, b, u, scale)
    cornice(l, r, t, cornice, u, scale)
    restore()
}

private fun Canvas.shelfBoard(l: Float, r: Float, y: Float, board: Float, u: Float, scale: Float) {
    drawRect(l, y, r, y + board, paint().apply { shader = linear(0f, y, 0f, y + board, 0xFF8A5530.toInt(), 0xFF5A331D.toInt()) })
    drawRect(l, y, r, y + board, woodPaint(1.5f * scale, alpha = 110))
    drawRect(l, y, r, y + 1.6f * u, paint(0xFFB98552.toInt()))
    drawRect(l, y + board - 1.5f * u, r, y + board, paint(0x99000000.toInt()))
}

private fun Canvas.upright(x0: Float, x1: Float, t: Float, b: Float, u: Float, scale: Float) {
    drawRect(x0, t, x1, b, paint().apply {
        shader = LinearGradient(
            x0, 0f, x1, 0f,
            longArrayOf(0xFF2C170D, 0xFF6B3F22, 0xFF55321C, 0xFF24130A).map { it.toInt() }.toIntArray(),
            floatArrayOf(0f, 0.3f, 0.7f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    drawRect(x0, t, x1, b, woodPaint(1.5f * scale, rotate = 90f, alpha = 90))
    // Kannelur: zwei eingeschnittene Rillen.
    val groove = paint(0x66000000)
    val edge = paint(0x30F0C890)
    for (x in floatArrayOf(x0 + 5f * u, x1 - 6.2f * u)) {
        drawRect(x, t, x + 1.2f * u, b, groove)
        drawRect(x + 1.2f * u, t, x + 1.9f * u, b, edge)
    }
}

private fun Canvas.cornice(l: Float, r: Float, t: Float, height: Float, u: Float, scale: Float) {
    drawRect(l, t, r, t + height, paint().apply {
        shader = linear(0f, t, 0f, t + height, 0xFF24130A.toInt(), 0xFF5A331D.toInt(), 0xFF3A1F10.toInt())
    })
    drawRect(l, t, r, t + height, woodPaint(1.5f * scale, alpha = 90))
    val y = t + height
    drawRect(l, y - 7f * u, r, y - 2f * u, paint(0xFF8A5530.toInt()))
    drawRect(l, y - 7f * u, r, y - 6f * u, paint(0xFFC08A55.toInt()))
    drawRect(l, y - 2f * u, r, y, paint(0xAA000000.toInt()))
}

/** Füllt ein Fach von [x0] bis [x1] mit Büchern, die auf [base] stehen. */
private fun Canvas.books(x0: Float, x1: Float, base: Float, clear: Float, u: Float, random: Random) {
    var x = x0 + random.nextFloat() * 4f * u
    while (true) {
        val room = x1 - x
        if (room < 12f * u) break
        val roll = random.nextFloat()
        when {
            roll < 0.06f && room > 84f * u -> x = lyingStack(x, base, clear, u, random) + (3f + random.nextFloat() * 4f) * u
            roll < 0.1f -> x += (6f + random.nextFloat() * 16f) * u
            else -> {
                // Bände einer Reihe sind gleich gebunden.
                val series = if (random.nextFloat() < 0.3f) 3 + random.nextInt(4) else 1
                val color = BookColors[random.nextInt(BookColors.size)]
                val height = clear * (0.62f + random.nextFloat() * 0.3f)
                val width = (10f + random.nextFloat() * 12f) * u
                var placed = false
                for (n in 0 until series) {
                    val bw = width * (0.92f + random.nextFloat() * 0.16f)
                    if (x + bw > x1) break
                    val bh = (height * (0.97f + random.nextFloat() * 0.06f)).coerceAtMost(clear - 4f * u)
                    spine(x, base - bh, bw, bh, shade(color, (random.nextFloat() - 0.5f) * 0.12f), u, random)
                    x += bw + random.nextFloat() * 0.8f * u
                    placed = true
                }
                if (!placed) break
            }
        }
    }
    // Am Ende des Fachs lehnt manchmal ein Buch schräg.
    val room = x1 - x
    if (room > 12f * u && random.nextFloat() < 0.6f) {
        val bw = (10f + random.nextFloat() * 6f) * u
        val bh = clear * (0.65f + random.nextFloat() * 0.2f)
        val tilt = asin(((room - bw - 2f * u) / bh).coerceIn(0.06f, 0.42f)) * 180f / PI.toFloat()
        save()
        rotate(tilt, x + 1f * u, base)
        spine(x + 1f * u, base - bh, bw, bh, BookColors[random.nextInt(BookColors.size)], u, random)
        restore()
    }
}

/** Buchrücken: rund gewölbt, mit Goldlinien oder Bünden und manchmal einem Titelschild. */
private fun Canvas.spine(x: Float, y: Float, w: Float, h: Float, color: Int, u: Float, random: Random) {
    drawRect(x, y, x + w, y + h, paint().apply {
        shader = LinearGradient(
            x, 0f, x + w, 0f,
            intArrayOf(shade(color, -0.55f), shade(color, 0.14f), shade(color, -0.02f), shade(color, -0.6f)),
            floatArrayOf(0f, 0.32f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    when (random.nextInt(3)) {
        0 -> {
            val line = paint(withAlpha(GOLD, 0.75f))
            for (f in floatArrayOf(0.07f, 0.105f, 0.895f, 0.93f)) {
                drawRect(x + 0.6f * u, y + h * f, x + w - 0.6f * u, y + h * f + 0.9f * u, line)
            }
        }
        1 -> {
            val light = paint(withAlpha(shade(color, 0.35f), 0.8f))
            val dark = paint(withAlpha(shade(color, -0.65f), 0.85f))
            for (f in floatArrayOf(0.2f, 0.4f, 0.6f, 0.8f)) {
                drawRect(x, y + h * f - 1.3f * u, x + w, y + h * f, light)
                drawRect(x, y + h * f, x + w, y + h * f + 1.3f * u, dark)
            }
        }
    }
    if (w > 9f * u && random.nextFloat() < 0.55f) {
        val top = y + h * (0.17f + random.nextFloat() * 0.08f)
        val labelColor = when (random.nextInt(3)) {
            0 -> shade(color, -0.5f)
            1 -> 0xFF2A1A12.toInt()
            else -> 0xFF8E2A1E.toInt()
        }
        drawRect(x + 1.6f * u, top, x + w - 1.6f * u, top + h * 0.11f, paint(labelColor))
        val line = paint(withAlpha(GOLD, 0.7f))
        drawRect(x + 1.6f * u, top, x + w - 1.6f * u, top + 0.8f * u, line)
        drawRect(x + 1.6f * u, top + h * 0.11f - 0.8f * u, x + w - 1.6f * u, top + h * 0.11f, line)
    }
    // Kopf im Schatten
    drawRect(x, y, x + w, y + 1.4f * u, paint(0x55000000))
}

/** Ein paar Bücher liegen flach übereinander. Liefert die rechte Kante. */
private fun Canvas.lyingStack(x: Float, base: Float, clear: Float, u: Float, random: Random): Float {
    val count = 2 + random.nextInt(3)
    val length = (52f + random.nextFloat() * 22f) * u
    var y = base
    var right = x
    for (n in 0 until count) {
        val thick = (9f + random.nextFloat() * 7f) * u
        if (base - (y - thick) > clear * 0.7f) break
        val len = length * (0.85f + random.nextFloat() * 0.2f)
        val dx = random.nextFloat() * 4f * u
        lyingBook(x + dx, y - thick, len, thick, BookColors[random.nextInt(BookColors.size)], u)
        right = max(right, x + dx + len)
        y -= thick
    }
    return right
}

private fun Canvas.lyingBook(x: Float, y: Float, len: Float, thick: Float, color: Int, u: Float) {
    drawRect(x, y, x + len, y + thick, paint().apply {
        shader = LinearGradient(
            0f, y, 0f, y + thick,
            intArrayOf(shade(color, -0.5f), shade(color, 0.14f), shade(color, -0.55f)),
            floatArrayOf(0f, 0.38f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    val line = paint(withAlpha(GOLD, 0.7f))
    for (f in floatArrayOf(0.08f, 0.11f, 0.89f, 0.92f)) {
        drawRect(x + len * f, y + 0.6f * u, x + len * f + 0.9f * u, y + thick - 0.6f * u, line)
    }
}

// ------------------------------------------------------------------ Arbeitszimmer

/** Tischplatte von vorn-oben, ab der hinteren Kante [edge]; darauf Lampe, Tintenfass und Bücher. */
private fun Canvas.deskTop(w: Float, h: Float, edge: Float, k: Float) {
    // Holz, hinten im Schatten der Regale
    drawRect(0f, edge, w, h, paint(0xFF4A2A18.toInt()))
    drawRect(0f, edge, w, h, woodPaint(1.6f, alpha = 210))
    drawRect(0f, edge, w, h, paint().apply {
        shader = linear(0f, edge, 0f, edge + (h - edge) * 0.5f, 0x55000000, 0x18000000, 0x00000000)
    })
    // Hintere Kante
    drawRect(0f, edge - 2f * k, w, edge + 1f * k, paint(0xFF1E1008.toInt()))
    drawRect(0f, edge + 1f * k, w, edge + 2.2f * k, paint(0x66C08A55))
    // Schreibunterlage aus grünem Leder mit Goldrand, nach vorn breiter
    val padTop = edge + 34f * k
    val pad = Path().apply {
        moveTo(w * 0.1f, padTop); lineTo(w * 0.9f, padTop)
        lineTo(w * 1.02f, h); lineTo(w * -0.02f, h); close()
    }
    drawPath(pad, paint().apply { shader = linear(0f, padTop, 0f, h, 0xFF263D27.toInt(), 0xFF3F5E3E.toInt(), 0xFF2F4A2F.toInt()) })
    drawPath(Path().apply {
        moveTo(w * 0.1f + 6f * k, padTop + 5f * k); lineTo(w * 0.9f - 6f * k, padTop + 5f * k)
        lineTo(w * 1.02f - 8f * k, h); lineTo(w * -0.02f + 8f * k, h); close()
    }, paint(withAlpha(0xFFB8913F.toInt(), 0.8f)).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * k })

    // Auf dem hinteren Teil des Tischs, von hinten nach vorn
    bookStack(w * 0.66f, edge + 16f * k, k)
    uprightBooks(w * 0.88f, edge + 14f * k, k)
    lamp(w * 0.2f, edge + 22f * k, k)
    val ink = w * 0.47f
    val inkBase = edge + 20f * k
    inkwell(ink, inkBase, k * 0.9f)
    quill(ink + 0.9f * k, inkBase - 39f * k, ink + 38f * k, inkBase - 118f * k, k * 0.9f)
}

/** Ein paar Bücher stehen am Tischrand, das letzte lehnt sich an. */
private fun Canvas.uprightBooks(x: Float, base: Float, k: Float) {
    softShadow(x, base + 1f * k, 34f * k, 5f * k, 0.45f)
    val random = Random(5)
    var left = x - 26f * k
    for (color in intArrayOf(0xFF2C4446.toInt(), 0xFF8E2A1E.toInt(), 0xFF5E3526.toInt())) {
        val bw = (11f + random.nextFloat() * 4f) * k
        val bh = (46f + random.nextFloat() * 10f) * k
        spine(left, base - bh, bw, bh, color, k * 0.8f, random)
        left += bw + 0.6f * k
    }
    save()
    rotate(16f, left + 1f * k, base)
    spine(left + 1f * k, base - 50f * k, 12f * k, 50f * k, 0xFF2F4A2F.toInt(), k * 0.8f, random)
    restore()
}

/** Bankierslampe: Messingfuß, grüner Glasschirm. Ihr Licht malt [lampLight]. */
private fun Canvas.lamp(x: Float, base: Float, k: Float) {
    softShadow(x + 8f * k, base + 1f * k, 34f * k, 7f * k, 0.5f)
    // Fuß
    drawOval(x - 24f * k, base - 4f * k, x + 24f * k, base + 6f * k, paint(0xFF6E5020.toInt()))
    drawRect(x - 24f * k, base - 7f * k, x + 24f * k, base + 1f * k, paint().apply { shader = brass(x - 24f * k, x + 24f * k) })
    drawOval(x - 24f * k, base - 12f * k, x + 24f * k, base - 2f * k, paint(0xFFD9B56A.toInt()))
    // Stange
    val shadeBottom = base - 64f * k
    drawRect(x - 2.4f * k, shadeBottom, x + 2.4f * k, base - 7f * k, paint().apply { shader = brass(x - 2.4f * k, x + 2.4f * k) })
    // Schirm: liegender Halbzylinder
    val l = x - 42f * k
    val r = x + 42f * k
    val shadeTop = shadeBottom - 26f * k
    val glass = Path().apply {
        moveTo(l, shadeBottom)
        lineTo(l, shadeTop + 12f * k)
        cubicTo(l, shadeTop - 2f * k, r, shadeTop - 2f * k, r, shadeTop + 12f * k)
        lineTo(r, shadeBottom)
        close()
    }
    drawPath(glass, paint().apply {
        shader = LinearGradient(
            0f, shadeTop, 0f, shadeBottom,
            longArrayOf(0xFF5E9466, 0xFF3A6A44, 0xFF2F4A2F, 0xFF1A2E1E).map { it.toInt() }.toIntArray(),
            floatArrayOf(0f, 0.3f, 0.65f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    // Glanzlicht auf dem Glas
    drawPath(Path().apply {
        moveTo(l + 8f * k, shadeTop + 9f * k)
        cubicTo(l + 20f * k, shadeTop + 2f * k, r - 20f * k, shadeTop + 2f * k, r - 8f * k, shadeTop + 9f * k)
    }, paint(0x66FFFFFF).apply { style = Paint.Style.STROKE; strokeWidth = 2f * k })
    // Messingrand
    drawRect(l, shadeBottom - 3f * k, r, shadeBottom, paint().apply { shader = brass(l, r) })
    drawOval(l - 2.5f * k, shadeTop + 8f * k, l + 2.5f * k, shadeBottom, paint(0xFFC49A45.toInt()))
    drawOval(r - 2.5f * k, shadeTop + 8f * k, r + 2.5f * k, shadeBottom, paint(0xFFC49A45.toInt()))
}

/** Warmes Licht der Lampe mit Fuß bei ([x], [base]); wird nach dem Raumlicht gezeichnet. */
private fun Canvas.lampLight(x: Float, base: Float, w: Float, h: Float, k: Float, dark: Boolean) {
    val pool = if (dark) 0x99FFD98A.toInt() else 0x55FFE6B0
    val rx = w * 0.42f
    val ry = h * 0.07f
    val cy = base + 6f * k
    drawOval(x - rx, cy - ry, x + rx, cy + ry, paint().apply {
        shader = RadialGradient(x, cy, rx, pool, 0, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(1f, ry / rx, x, cy) })
        }
    })
    // Der Rand des Schirms leuchtet.
    val shadeBottom = base - 64f * k
    drawRect(x - 40f * k, shadeBottom - 1.2f * k, x + 40f * k, shadeBottom + 1.2f * k, paint(if (dark) 0xFFFFE6A8.toInt() else 0xCCFFF0C8.toInt()))
    drawOval(x - 60f * k, shadeBottom - 20f * k, x + 60f * k, shadeBottom + 20f * k, paint().apply {
        shader = RadialGradient(x, shadeBottom, 60f * k, if (dark) 0x66FFD98A else 0x33FFE6B0, 0, Shader.TileMode.CLAMP)
    })
}

/** Drei Bücher übereinander, Rücken nach vorn. */
private fun Canvas.bookStack(x: Float, base: Float, k: Float) {
    softShadow(x + 32f * k, base + 1f * k, 44f * k, 6f * k, 0.5f)
    val books = listOf(
        Triple(0xFF8E2A1E.toInt(), 74f, 0f),
        Triple(0xFF2F4A2F.toInt(), 66f, 5f),
        Triple(0xFF5E3526.toInt(), 70f, -2f),
    )
    var y = base
    for ((color, len, dx) in books) {
        val thick = 9f * k
        // Deckel von oben
        drawRect(x + dx * k + 2f * k, y - thick - 3f * k, x + (dx + len) * k - 2f * k, y - thick, paint(shade(color, -0.25f)))
        lyingBook(x + dx * k, y - thick, len * k, thick, color, k)
        y -= thick
    }
}

// ------------------------------------------------------------------ Dinge auf dem Lesetisch

/** Messingleuchter mit Kerze; die Flamme malt [flame]. */
private fun Canvas.candlestick(cx: Float, base: Float, k: Float) {
    softShadow(cx + 8f * k, base + 1f * k, 34f * k, 9f * k, 0.45f)
    drawOval(cx - 24f * k, base - 4f * k, cx + 24f * k, base + 5f * k, paint(0xFF6E5020.toInt()))
    drawRect(cx - 24f * k, base - 6f * k, cx + 24f * k, base, paint().apply { shader = brass(cx - 24f * k, cx + 24f * k) })
    drawOval(cx - 24f * k, base - 11f * k, cx + 24f * k, base - 1f * k, paint(0xFFE3C47C.toInt()))
    drawRect(cx - 3.5f * k, base - 48f * k, cx + 3.5f * k, base - 6f * k, paint().apply { shader = brass(cx - 3.5f * k, cx + 3.5f * k) })
    drawOval(cx - 7f * k, base - 30f * k, cx + 7f * k, base - 22f * k, paint().apply { shader = brass(cx - 7f * k, cx + 7f * k) })
    drawRect(cx - 9f * k, base - 53f * k, cx + 9f * k, base - 46f * k, paint().apply { shader = brass(cx - 9f * k, cx + 9f * k) })
    drawOval(cx - 14f * k, base - 52f * k, cx + 14f * k, base - 44f * k, paint(0xFFD9B56A.toInt()))
    // Kerze
    drawRect(cx - 6.5f * k, base - 96f * k, cx + 6.5f * k, base - 50f * k, paint().apply {
        shader = LinearGradient(
            cx - 6.5f * k, 0f, cx + 6.5f * k, 0f,
            longArrayOf(0xFFBFAE88, 0xFFF4EBD3, 0xFFE3D5B2, 0xFFB09C74).map { it.toInt() }.toIntArray(),
            floatArrayOf(0f, 0.35f, 0.7f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    drawOval(cx - 6.5f * k, base - 98f * k, cx + 6.5f * k, base - 94f * k, paint(0xFFEFE4C8.toInt()))
    // Wachstropfen
    drawRoundRect(cx + 2f * k, base - 96f * k, cx + 5f * k, base - 82f * k, 1.5f * k, 1.5f * k, paint(0xFFF7F0DC.toInt()))
    drawRect(cx - 0.4f * k, base - 102f * k, cx + 0.4f * k, base - 97f * k, paint(0xFF2A1A10.toInt()))
}

/** Kerzenflamme mit Lichtschein. */
private fun Canvas.flame(cx: Float, base: Float, k: Float, dark: Boolean) {
    val fy = base - 106f * k
    val glow = if (dark) 110f * k else 70f * k
    drawCircle(cx, fy, glow, paint().apply {
        shader = RadialGradient(cx, fy, glow, if (dark) 0x99FFC870.toInt() else 0x55FFD98A, 0, Shader.TileMode.CLAMP)
    })
    val flame = Path().apply {
        moveTo(cx, base - 99f * k)
        cubicTo(cx - 6f * k, base - 101f * k, cx - 4f * k, base - 110f * k, cx + 0.5f * k, base - 118f * k)
        cubicTo(cx + 4f * k, base - 110f * k, cx + 6f * k, base - 101f * k, cx, base - 99f * k)
        close()
    }
    drawPath(flame, paint(0xFFF5B54A.toInt()))
    drawOval(cx - 2.2f * k, base - 109f * k, cx + 2.2f * k, base - 100f * k, paint(0xFFFFF6D8.toInt()))
}

/** Tintenfass aus dunklem Glas mit Messinghals. */
private fun Canvas.inkwell(cx: Float, base: Float, k: Float) {
    softShadow(cx + 6f * k, base + 1f * k, 32f * k, 8f * k, 0.5f)
    val body = Path().apply {
        moveTo(cx - 22f * k, base - 4f * k)
        lineTo(cx - 22f * k, base - 24f * k)
        cubicTo(cx - 22f * k, base - 33f * k, cx - 9f * k, base - 34f * k, cx - 8f * k, base - 38f * k)
        lineTo(cx + 8f * k, base - 38f * k)
        cubicTo(cx + 9f * k, base - 34f * k, cx + 22f * k, base - 33f * k, cx + 22f * k, base - 24f * k)
        lineTo(cx + 22f * k, base - 4f * k)
        quadTo(cx + 22f * k, base, cx + 16f * k, base)
        lineTo(cx - 16f * k, base)
        quadTo(cx - 22f * k, base, cx - 22f * k, base - 4f * k)
        close()
    }
    drawPath(body, paint().apply {
        shader = LinearGradient(
            cx - 22f * k, 0f, cx + 22f * k, 0f,
            longArrayOf(0xFF0B130E, 0xFF34493B, 0xFF16241B, 0xFF070C09).map { it.toInt() }.toIntArray(),
            floatArrayOf(0f, 0.3f, 0.65f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
    drawRoundRect(cx - 15f * k, base - 28f * k, cx - 11f * k, base - 6f * k, 2f * k, 2f * k, paint(0x40FFFFFF))
    drawRect(cx - 9f * k, base - 44f * k, cx + 9f * k, base - 37f * k, paint().apply { shader = brass(cx - 9f * k, cx + 9f * k) })
    drawOval(cx - 9f * k, base - 46.5f * k, cx + 9f * k, base - 41.5f * k, paint(0xFFEBCD86.toInt()))
    drawOval(cx - 6f * k, base - 45.5f * k, cx + 6f * k, base - 42.5f * k, paint(0xFF050505.toInt()))
}

/** Schreibfeder: Kiel von ([x0], [y0]) bis zur Spitze ([x3], [y3]), leicht gebogen. */
private fun Canvas.quill(x0: Float, y0: Float, x3: Float, y3: Float, k: Float) {
    val x1 = x0 + (x3 - x0) * 0.15f
    val y1 = y0 + (y3 - y0) * 0.35f
    val x2 = x0 + (x3 - x0) * 0.5f
    val y2 = y0 + (y3 - y0) * 0.75f
    fun at(t: Float, a: Float, b: Float, c: Float, d: Float): Float {
        val m = 1f - t
        return m * m * m * a + 3f * m * m * t * b + 3f * m * t * t * c + t * t * t * d
    }
    fun slope(t: Float, a: Float, b: Float, c: Float, d: Float): Float {
        val m = 1f - t
        return 3f * m * m * (b - a) + 6f * m * t * (c - b) + 3f * t * t * (d - c)
    }
    // Fahne: an der Spitze breit, zum Kiel hin schmal, auf einer Seite breiter.
    val outer = ArrayList<FloatArray>()
    val inner = ArrayList<FloatArray>()
    val steps = 28
    for (i in 0..steps) {
        val t = 0.28f + 0.72f * i / steps
        val px = at(t, x0, x1, x2, x3)
        val py = at(t, y0, y1, y2, y3)
        val dx = slope(t, x0, x1, x2, x3)
        val dy = slope(t, y0, y1, y2, y3)
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val nx = -dy / len
        val ny = dx / len
        val s = (t - 0.28f) / 0.72f
        val width = 15f * k * sin(PI.toFloat() * s.coerceIn(0f, 1f)).pow(0.55f) * (if (s > 0.9f) 1f - (s - 0.9f) * 4f else 1f)
        outer += floatArrayOf(px - nx * width, py - ny * width)
        inner += floatArrayOf(px + nx * width * 0.55f, py + ny * width * 0.55f)
    }
    softShadow((x0 + x3) / 2f + 10f * k, y0 + 4f * k, 30f * k, 5f * k, 0.25f)
    val vane = Path().apply {
        moveTo(outer[0][0], outer[0][1])
        for (p in outer) lineTo(p[0], p[1])
        for (p in inner.asReversed()) lineTo(p[0], p[1])
        close()
    }
    drawPath(vane, paint().apply {
        shader = linear(0f, y0, 0f, y3, 0xFFC4B392.toInt(), 0xFFF6F1E6.toInt(), 0xFFB09A74.toInt())
    })
    // Ein paar Äste der Fahne
    val barb = paint(0x40000000).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f * k }
    for (i in 4..steps - 3 step 3) {
        val t = 0.28f + 0.72f * i / steps
        val px = at(t, x0, x1, x2, x3)
        val py = at(t, y0, y1, y2, y3)
        drawLine(px, py, outer[i][0], outer[i][1] - 3f * k, barb)
    }
    drawPath(Path().apply { moveTo(x0, y0); cubicTo(x1, y1, x2, y2, x3, y3) }, paint(0xFFE9E0CC.toInt()).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * k
        strokeCap = Paint.Cap.ROUND
    })
}

/** Lesebrille mit Messingfassung, zusammengeklappt. */
private fun Canvas.spectacles(cx: Float, cy: Float, k: Float, angle: Float) {
    save()
    rotate(angle, cx, cy)
    val r = 16f * k
    val rimWidth = 2.6f * k
    val shadow = paint(0x55000000).apply { style = Paint.Style.STROKE; strokeWidth = rimWidth * 1.4f }
    for (x in floatArrayOf(cx - 20f * k, cx + 20f * k)) {
        drawCircle(x + 4f * k, cy + 5f * k, r, shadow)
        drawCircle(x, cy, r, paint(0x26FFF8E8))
    }
    val rim = paint(0xFFB8913F.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = rimWidth }
    val arm = paint(0xFF8C6A2C.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * k; strokeCap = Paint.Cap.ROUND }
    drawLine(cx - 36f * k, cy - 4f * k, cx + 6f * k, cy - 13f * k, arm)
    drawLine(cx + 36f * k, cy - 4f * k, cx - 4f * k, cy - 17f * k, arm)
    for (x in floatArrayOf(cx - 20f * k, cx + 20f * k)) {
        drawCircle(x, cy, r, rim)
        drawArc(x - r * 0.7f, cy - r * 0.7f, x + r * 0.7f, cy + r * 0.7f, 200f, 60f, false,
            paint(0x88FFFFFF.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * k })
    }
    drawPath(Path().apply { moveTo(cx - 5f * k, cy - 5f * k); quadTo(cx, cy - 11f * k, cx + 5f * k, cy - 5f * k) }, rim)
    restore()
}

/** Gefalteter Brief mit rotem Siegel. */
private fun Canvas.letter(cx: Float, cy: Float, k: Float, angle: Float) {
    save()
    rotate(angle, cx, cy)
    val l = cx - 64f * k
    val r = cx + 64f * k
    val t = cy - 38f * k
    val b = cy + 38f * k
    drawRect(l + 4f * k, t + 6f * k, r + 4f * k, b + 6f * k, paint(0x66000000))
    drawRect(l, t, r, b, paint().apply { shader = linear(l, t, r, b, 0xFFF1E6CB.toInt(), 0xFFDCCBA4.toInt()) })
    val fold = paint(0x44000000).apply { style = Paint.Style.STROKE; strokeWidth = 1f * k }
    drawPath(Path().apply { moveTo(l, t); lineTo(cx, cy + 10f * k); lineTo(r, t) }, fold)
    drawLine(l, b, cx - 14f * k, cy + 4f * k, paint(0x22000000).apply { strokeWidth = 1f * k })
    drawLine(r, b, cx + 14f * k, cy + 4f * k, paint(0x22000000).apply { strokeWidth = 1f * k })
    // Siegel
    val sy = cy + 10f * k
    drawCircle(cx + 1f * k, sy + 1.5f * k, 13.5f * k, paint(0x55000000))
    drawCircle(cx, sy, 13f * k, paint(0xFF6A2117.toInt()))
    drawCircle(cx, sy, 10f * k, paint(0xFF8E2A1E.toInt()))
    drawCircle(cx, sy, 7f * k, paint(0xFF7A2418.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * k })
    drawCircle(cx - 3.5f * k, sy - 3.5f * k, 2.6f * k, paint(0x55FFFFFF))
    restore()
}

// ------------------------------------------------------------------ Licht und Hilfen

/** Raumlicht: Lichtschein, im dunklen Design Dämmerung, und dunkle Ecken. */
private fun Canvas.roomLight(w: Float, h: Float, dark: Boolean, lightX: Float, lightY: Float) {
    if (dark) {
        drawRect(0f, 0f, w, h, paint(0x80000000.toInt()))
        drawRect(0f, 0f, w, h, paint().apply {
            shader = RadialGradient(lightX, lightY, h * 0.5f, 0x38F0AA46, 0, Shader.TileMode.CLAMP)
        })
    } else {
        drawRect(0f, 0f, w, h, paint().apply {
            shader = RadialGradient(lightX, lightY, h * 0.75f, 0x40FFEFC8, 0, Shader.TileMode.CLAMP)
        })
    }
    drawRect(0f, 0f, w, h, paint().apply {
        shader = RadialGradient(
            w / 2f, h / 2f, hypot(w, h) / 2f,
            intArrayOf(0, 0, 0x99000000.toInt()),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP,
        )
    })
}

/** Weicher, elliptischer Schatten unter einem Gegenstand. */
private fun Canvas.softShadow(cx: Float, cy: Float, rx: Float, ry: Float, strength: Float) {
    drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint().apply {
        shader = RadialGradient(cx, cy, rx, withAlpha(0xFF000000.toInt(), strength), 0, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(1f, ry / rx, cx, cy) })
        }
    })
}

private fun paint(color: Int = 0xFF000000.toInt()) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

private fun linear(x0: Float, y0: Float, x1: Float, y1: Float, vararg colors: Int): Shader =
    LinearGradient(x0, y0, x1, y1, colors, null, Shader.TileMode.CLAMP)

/** Poliertes Messing quer über eine runde Form. */
private fun brass(x0: Float, x1: Float): Shader = LinearGradient(
    x0, 0f, x1, 0f,
    longArrayOf(0xFF6E5020, 0xFFF2D68F, 0xFFC49A45, 0xFF5A4018).map { it.toInt() }.toIntArray(),
    floatArrayOf(0f, 0.35f, 0.62f, 1f),
    Shader.TileMode.CLAMP,
)

/** Holzmaserung aus [Textures.wood]. */
private fun woodPaint(scale: Float, rotate: Float = 0f, alpha: Int = 255) = Paint(Paint.FILTER_BITMAP_FLAG).apply {
    shader = BitmapShader(Textures.wood, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
        setLocalMatrix(Matrix().apply {
            setScale(scale, scale)
            postRotate(rotate)
        })
    }
    this.alpha = alpha
}

/** Heller ([amount] > 0) oder dunkler (< 0), Deckkraft bleibt. */
private fun shade(color: Int, amount: Float): Int {
    val target = if (amount >= 0f) 255 else 0
    val t = kotlin.math.abs(amount).coerceIn(0f, 1f)
    fun mix(c: Int) = (c + (target - c) * t).roundToInt().coerceIn(0, 255)
    return (color and 0xFF000000.toInt()) or
        (mix(color shr 16 and 0xFF) shl 16) or
        (mix(color shr 8 and 0xFF) shl 8) or
        mix(color and 0xFF)
}

private fun withAlpha(color: Int, alpha: Float): Int =
    ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24) or (color and 0xFFFFFF)
