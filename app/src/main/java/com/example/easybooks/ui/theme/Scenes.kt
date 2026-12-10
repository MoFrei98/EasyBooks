package com.example.easybooks.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.ceil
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
 *
 * Den Lesetisch im Reader malt [Desk].
 *
 * Wie die Strukturen in [Textures] entstehen sie im Code, in den Farben der [Palette].
 * Gemalt wird in einem Bruchteil der Bildschirmauflösung ([SCALE]) und danach weichgezeichnet:
 * Der Hintergrund ist leicht unscharf, der Blick bleibt auf der Oberfläche davor.
 * Alle Maße sind in Bildschirm-Pixeln angegeben, die Leinwand rechnet sie herunter.
 */
internal object Scenes {

    /** Gemalt wird in einem Drittel der Auflösung; beim Anzeigen wird weich vergrößert. */
    const val SCALE = 1f / 3f

    /**
     * Bücherwand der Bibliothek, mindestens [height] hoch. Sie lässt sich nahtlos untereinander
     * legen: Beim Scrollen gleitet sie langsamer als die Bücher davor mit. Das Licht im Raum liegt
     * nicht darin, es bleibt beim Scrollen stehen (siehe [libraryHeight]).
     */
    fun library(width: Int, height: Int, density: Float): Bitmap {
        val h = libraryHeight(height, density)
        // Nur leicht unscharf, damit die Bücherwand gut zu erkennen bleibt.
        return render(width, h, blur = 1) { c ->
            c.bookshelfWall(0f, 0f, width.toFloat(), h.toFloat(), density, scale = 1f, random = Random(7), withCornice = false)
        }
    }

    /** Höhe der Bücherwand für eine Fläche der Höhe [height]: ganze Regalfächer, damit sie sich wiederholen lässt. */
    fun libraryHeight(height: Int, density: Float): Int {
        val pitch = SHELF_PITCH * density
        return (ceil(height / pitch) * pitch).roundToInt()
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

/** Abstand der Regalböden in dp (Fach plus Boden). */
private const val SHELF_PITCH = 152f

/**
 * Regalwand von vorn: Gesims oben, Seitenwände zwischen den Fächern, Regalböden und Bücher.
 * [scale] verkleinert alles (weiter hinten im Raum).
 */
private fun Canvas.bookshelfWall(
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    d: Float,
    scale: Float,
    random: Random,
    withCornice: Boolean = true,
) {
    val u = d * scale
    save()
    clipRect(l, t, r, b)
    // Rückwand der Fächer
    drawRect(l, t, r, b, paint(0xFF1C0F08.toInt()))
    drawRect(l, t, r, b, woodPaint(1.5f * scale, alpha = 70))

    val upright = 18f * u
    val corniceHeight = if (withCornice) 30f * u else 0f
    val board = 15f * u
    val pitch = SHELF_PITCH * u
    val width = r - l
    val bays = max(1, (width / (210f * u)).roundToInt())
    val xs = FloatArray(bays + 1) { l + width * it / bays }

    val boards = ArrayList<Float>()
    var top = t + corniceHeight
    // Ohne Gesims endet die Wand genau unter einem Regalboden und lässt sich darunter fortsetzen.
    while (top < b - 0.5f) {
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
    if (withCornice) cornice(l, r, t, corniceHeight, u, scale)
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
            roll < 0.06f && room > 92f * u -> x = lyingStack(x, base, clear, u, random) + (3f + random.nextFloat() * 4f) * u
            roll < 0.1f -> x += (6f + random.nextFloat() * 16f) * u
            else -> {
                // Bände einer Reihe sind gleich gebunden.
                val series = if (random.nextFloat() < 0.3f) 3 + random.nextInt(4) else 1
                val color = BookColors[random.nextInt(BookColors.size)]
                val height = clear * bookHeight(random)
                val width = height / bookSlenderness(random)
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
        val bh = clear * (0.62f + random.nextFloat() * 0.2f)
        val bw = bh / bookSlenderness(random)
        val tilt = asin(((room - bw - 2f * u) / bh).coerceIn(0.06f, 0.42f)) * 180f / PI.toFloat()
        save()
        rotate(tilt, x + 1f * u, base)
        spine(x + 1f * u, base - bh, bw, bh, BookColors[random.nextInt(BookColors.size)], u, random)
        restore()
    }
}

/**
 * Höhe eines Bands (Anteil der Fachhöhe), nach den Formaten einer alten Bücherei: viele Oktav-,
 * einige Quart- und wenige Foliobände (issue #56).
 */
private fun bookHeight(random: Random): Float {
    val format = random.nextFloat()
    return when {
        format < 0.5f -> 0.56f + random.nextFloat() * 0.14f
        format < 0.86f -> 0.7f + random.nextFloat() * 0.14f
        else -> 0.84f + random.nextFloat() * 0.1f
    }
}

/**
 * Höhe durch Dicke eines Bands: Alte Bücher sind kräftig, ein Viertel bis ein Sechstel so dick
 * wie hoch; selten steht ein dünnes Heft dazwischen.
 */
private fun bookSlenderness(random: Random): Float =
    if (random.nextFloat() < 0.12f) 7f + random.nextFloat() * 2f else 3.4f + random.nextFloat() * 2.6f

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
    val length = (60f + random.nextFloat() * 24f) * u
    var y = base
    var right = x
    for (n in 0 until count) {
        val thick = (13f + random.nextFloat() * 10f) * u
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
