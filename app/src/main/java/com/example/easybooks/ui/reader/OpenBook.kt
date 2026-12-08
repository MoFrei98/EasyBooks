package com.example.easybooks.ui.reader

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.floor

/**
 * Das aufgeschlagene Buch beim Umblättern (Ansicht "Altes Buch" mit Umblättern): Das Buch liegt
 * still auf dem Tisch, der Blick wandert darüber. Rechte Seiten liegen rechts vom Bundsteg, linke
 * links davon.
 *
 * Wird eine rechte Seite umgeblättert, sieht man darunter schon die übernächste (die nächste rechte
 * Seite). Das Blatt dreht sich um den Bundsteg nach links, auf seiner Rückseite steht die nächste
 * Seite. Ist es gut zur Hälfte umgeschlagen, gleitet der Blick über die Mitte des Buchs nach links
 * zu ihr (siehe [bookCamera]), wie beim festen Deckel (siehe [coverGlance]).
 *
 * @param backCover Index des hinteren Deckels nach der letzten Seite, sonst -1
 * @param position Pager-Position (Seite plus Bruchteil)
 * @param from Seite, auf der das Blättern begann (dort lag der Pager zuletzt still)
 */
internal class OpenBook(
    val coverFirst: Boolean,
    val backCover: Int,
    val position: () -> Float,
    val from: () -> Int,
) {
    fun side(page: Int): PageSide = bookSide(page, coverFirst, backCover)

    /** Lage des Bundstegs auf dem Bildschirm, in Bildschirmbreiten (siehe [bookCamera]). */
    fun camera(): Float = bookCamera(position(), from(), coverFirst, backCover)

    fun visible(page: Int): Boolean = bookVisible(page, position(), coverFirst, backCover)

    fun underLeaf(): Int = bookUnderLeaf(position(), coverFirst, backCover)
}

internal val LocalOpenBook = staticCompositionLocalOf<OpenBook?> { null }

/** Lage der Seite im aufgeschlagenen Buch; der hintere Deckel ([backCover]) liegt immer rechts. */
internal fun bookSide(page: Int, coverFirst: Boolean, backCover: Int): PageSide =
    if (page == backCover) PageSide.RIGHT else pageSide(page, spread = true, coverFirst)

private fun isLeft(page: Int, coverFirst: Boolean, backCover: Int): Boolean =
    page >= 0 && bookSide(page, coverFirst, backCover) == PageSide.LEFT

/**
 * Wohin man aufs Buch schaut, an der Pager-Position [position]: Lage des Bundstegs in
 * Bildschirmbreiten. 0 = man liest eine rechte Seite (Bundsteg am linken Bildschirmrand),
 * 1 = eine linke (Bundsteg am rechten Rand).
 *
 * - Von einer linken zur rechten Seite wandern nur die Augen weiter: gleichmäßig.
 * - Beim Umblättern einer rechten Seite bleibt der Blick zuerst auf der Seite darunter und gleitet
 *   dann zur nächsten Seite auf der Rückseite des Blatts ([glide]). Zurück ([from] liegt dahinter)
 *   genauso: erst auf die Seite unter dem angehobenen Blatt schauen, dann hinübergleiten.
 * - Beim festen Deckel schaut man kurz nach links ([coverGlance]); beim hinteren Deckel bleibt der
 *   Blick rechts, dort liegt er unter dem letzten Blatt.
 */
internal fun bookCamera(position: Float, from: Int, coverFirst: Boolean, backCover: Int): Float {
    val k = floor(position).toInt()
    val t = position - k
    return when {
        t <= 0f -> if (isLeft(k, coverFirst, backCover)) 1f else 0f
        isLeft(k, coverFirst, backCover) -> 1f - t
        coverFirst && k == 0 -> coverGlance(t)
        !isLeft(k + 1, coverFirst, backCover) -> 0f
        from <= k -> glide(t)
        else -> 1f - glide(1f - t)
    }
}

/**
 * Der Blick beim Umblättern ([t] = Fortschritt des Blatts, 0..1): Erst bleibt er auf der Seite
 * darunter, dann gleitet er sanft hinüber und kommt weich zur Ruhe.
 */
internal fun glide(t: Float): Float {
    val x = ((t - GLIDE_START) / (1f - GLIDE_START)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** So weit ist das Blatt umgeschlagen, wenn der Blick zu gleiten beginnt. */
private const val GLIDE_START = 0.35f

/** Seite, die gerade unter dem Blatt liegt, das umgeblättert wird; sonst -1. */
internal fun bookUnderLeaf(position: Float, coverFirst: Boolean, backCover: Int): Int {
    val k = floor(position).toInt()
    val t = position - k
    if (t <= 0f || isLeft(k, coverFirst, backCover)) return -1
    // Unter einer rechten Seite liegt die nächste rechte; unter den Deckeln die Seite danach.
    return if (isLeft(k + 1, coverFirst, backCover)) k + 2 else k + 1
}

/**
 * Was links liegt, während die rechte Seite [page] umgeblättert wird: die linke Seite davor oder,
 * bei Seite 1 hinter dem festen Deckel, der aufgeschlagene Deckel (Index 0); sonst -1.
 */
private fun leftOf(page: Int, coverFirst: Boolean, backCover: Int): Int = when {
    isLeft(page - 1, coverFirst, backCover) -> page - 1
    coverFirst && page == 1 -> 0
    else -> -1
}

/**
 * Ist Seite [page] bei [position] zu sehen? Still liegend die Seite und ihre Nachbarin im
 * aufgeschlagenen Buch (außerhalb des Bildschirms, aber beim Zuklappen zu sehen), beim
 * Weitergleiten beide Seiten, beim Umblättern das Blatt, die Seite darunter und die linke Seite.
 * Die nächste Seite steht dabei auf der Rückseite des Blatts und ist selbst noch nicht zu sehen.
 */
internal fun bookVisible(page: Int, position: Float, coverFirst: Boolean, backCover: Int): Boolean {
    val k = floor(position).toInt()
    val t = position - k
    val left = isLeft(k, coverFirst, backCover)
    return when {
        page == k -> true
        t <= 0f -> page == if (left) k + 1 else if (isLeft(k - 1, coverFirst, backCover)) k - 1 else -1
        left -> page == k + 1
        else -> page == bookUnderLeaf(position, coverFirst, backCover) || page == leftOf(k, coverFirst, backCover)
    }
}

/** Fertig gezeichnete Seite: Bild und Farbfilter, so wie sie im Buch liegt. */
internal data class PageFace(val bitmap: ImageBitmap, val colorFilter: ColorFilter?)

/**
 * Die gezeichneten Seiten im Pager, je Index. Ein umgeblättertes Blatt zeigt auf seiner Rückseite
 * die nächste Seite; das Öffnen des Buchs wartet, bis die Seite unter dem Deckel bereitliegt.
 */
internal class BookFaces {
    private val faces = mutableStateMapOf<Int, PageFace>()

    operator fun get(page: Int): PageFace? = faces[page]

    fun report(page: Int, face: PageFace) {
        if (faces[page] != face) faces[page] = face
    }

    fun remove(page: Int, face: PageFace) {
        if (faces[page] == face) faces.remove(page)
    }
}

internal val LocalBookFaces = staticCompositionLocalOf<BookFaces?> { null }
