package com.example.easybooks.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ein Buch fliegt zwischen Regal und Lesetisch: Beim Öffnen hebt sich sein Cover aus dem Regal und
 * landet als geschlossenes Buch auf dem Tisch, beim Zurückgehen fliegt es wieder an seinen Platz.
 * Das Regal meldet, wo die Cover stehen ([shelve]), der Reader, wo das Buch liegt ([landAt]).
 * Gezeichnet wird über allen Bildschirmen ([BookFlightOverlay]).
 */
@Stable
internal class BookFlight {

    /** Was auf dem Tisch liegt: Deckel mit Titelbild, schlichter Deckel oder gleich die erste Seite. */
    enum class Landing { COVER, BOARD, PAGE }

    /** Ein Cover im Regal. */
    private class Spot(var coords: LayoutCoordinates? = null, var cover: ImageBitmap? = null)

    private val spots = HashMap<String, Spot>()

    /** Das Buch, das gerade fliegt (oder auf dem Tisch auf den Reader wartet). */
    var bookId by mutableStateOf<String?>(null)
        private set

    /** Fliegt es zurück ins Regal? */
    var returning by mutableStateOf(false)
        private set

    /** Angekommen (auf dem Tisch oder im Regal). */
    var landed by mutableStateOf(false)
        private set

    /** Zählt die Flüge: Jeder neue startet die Animation neu. */
    var serial by mutableIntStateOf(0)
        private set

    private var released by mutableStateOf(false)
    private var cover: ImageBitmap? = null
    private var landing = Landing.COVER
    private var dark = false

    /** Fester Punkt des Flugs: das Regal beim Öffnen, der Tisch beim Zurückgehen. */
    private var fixed = Rect.Zero

    /** Wo der Reader das Buch hinlegt; null, solange er es noch nicht weiß. */
    private var desk: () -> Rect? = { null }

    /**
     * So zeigt der Reader das Buch auf dem Tisch; null, solange es nicht gemalt ist. Der Deckel aus
     * dem Regal ist klein gemalt und sieht vergrößert anders aus, deshalb geht er im Flug in dieses
     * Bild über (issue #63).
     */
    private var deskImage: () -> ImageBitmap? = { null }

    /** Anteil des Bilds vom Tisch am fliegenden Buch (0 = Deckel aus dem Regal). */
    private var deskMix by mutableFloatStateOf(0f)

    /** Letzter Platz im Regal und Cover des zuletzt geöffneten Buchs, für den Rückflug. */
    private var lastBook: String? = null
    private var lastCover: ImageBitmap? = null
    private var lastShelf: Rect? = null

    // Lage für die Zeichnung, je Bild gesetzt.
    private var travel by mutableFloatStateOf(0f)
    private var shelfRect by mutableStateOf(Rect.Zero)
    private var deskRect by mutableStateOf(Rect.Zero)
    private var alpha by mutableFloatStateOf(1f)
    private var screen = Size.Zero

    /** Ein Cover im Regal steht an [coords] (null = unverändert) und zeigt [cover]. */
    fun shelve(id: String, coords: LayoutCoordinates? = null, cover: ImageBitmap? = null) {
        val spot = spots.getOrPut(id) { Spot() }
        if (coords != null) spot.coords = coords
        if (cover != null) spot.cover = cover
    }

    /** Das Cover ist nicht mehr zu sehen (aus dem Regal gescrollt, andere Ansicht). */
    fun forget(id: String) {
        spots.remove(id)
    }

    /** Ist das Cover von [id] gerade unterwegs? Dann bleibt sein Platz im Regal leer. */
    fun hides(id: String): Boolean = bookId == id && !(returning && landed)

    /** Kommt das Buch [id] gerade aus dem Regal geflogen? */
    fun arriving(id: String): Boolean = bookId == id && !returning

    /**
     * Das Buch [id] wird geöffnet: Sein Cover hebt sich aus dem Regal. Ohne bekannten Platz oder
     * ohne Bild fliegt nichts (false).
     */
    fun takeOff(id: String, dark: Boolean): Boolean {
        val spot = spots[id] ?: return false
        val coords = spot.coords?.takeIf { it.isAttached } ?: return false
        val image = spot.cover ?: return false
        val from = coords.rectInRoot()
        if (from.isEmpty) return false
        start(id, image, from, returning = false, dark = dark)
        lastBook = id
        lastCover = image
        lastShelf = from
        desk = { null }
        deskImage = { null }
        landing = Landing.COVER
        return true
    }

    /** Der Reader legt das ankommende Buch an [rect] (live abgefragt) als [kind] hin; dort sieht es aus wie [image]. */
    fun landAt(kind: Landing, rect: () -> Rect?, image: () -> ImageBitmap? = { null }) {
        landing = kind
        desk = rect
        deskImage = image
    }

    /** Der Reader zeigt das Buch jetzt selbst: Das fliegende blendet aus. */
    fun release() {
        released = true
    }

    /**
     * Das zugeklappte Buch [id] fliegt von [from] (als [kind], dort aussehend wie [image]) zurück in
     * sein Regal. Ohne Cover (das Buch kam nicht aus dem Regal) fliegt nichts (false).
     */
    fun flyBack(id: String, from: Rect, kind: Landing, dark: Boolean, image: ImageBitmap? = null): Boolean {
        val cover = spots[id]?.cover ?: lastCover?.takeIf { lastBook == id } ?: return false
        if (from.isEmpty) return false
        landing = kind
        deskImage = { image }
        start(id, cover, from, returning = true, dark = dark)
        return true
    }

    /** Sofort aufhören, etwa wenn man während des Anflugs schon wieder zurückgeht. */
    fun abort() {
        bookId = null
    }

    private fun start(id: String, image: ImageBitmap, from: Rect, returning: Boolean, dark: Boolean) {
        cover = image
        fixed = from
        this.dark = dark
        this.returning = returning
        landed = false
        released = false
        alpha = 1f
        travel = if (returning) 1f else 0f
        deskMix = if (returning && deskImage() != null) 1f else 0f
        if (returning) deskRect = from else shelfRect = from
        bookId = id
        serial++
    }

    /** Der Flug selbst; läuft in [BookFlightOverlay]. */
    suspend fun fly() {
        val back = returning
        // Das bewegliche Ende: beim Öffnen der Tisch, beim Zurückgehen das Regal.
        var target: Rect? = null
        var seen = false
        val start = withFrameNanos { it }
        var last = start
        while (true) {
            val now = withFrameNanos { it }
            val t = ((now - start) / 1_000_000f / FLIGHT_MS).coerceIn(0f, 1f)
            val live = if (back) spots[bookId]?.coords?.takeIf { it.isAttached }?.rectInRoot() else desk()
            seen = seen || live != null
            // Neue Ziele werden weich angesteuert, damit nichts springt.
            target = when {
                live == null -> target ?: if (back) lastShelf else estimateDesk()
                target == null -> live
                else -> lerp(target, live, TARGET_FOLLOW)
            }
            val e = FastOutSlowInEasing.transform(t)
            if (back) {
                shelfRect = target ?: fixed
                travel = 1f - e
                // Ist der Platz im Regal nicht zu sehen, verschwindet das Buch unterwegs.
                if (!seen) alpha = 1f - ((t - 0.5f) / 0.5f).coerceIn(0f, 1f)
            } else {
                deskRect = target ?: fixed
                travel = e
            }
            mix(back, (now - last) / 1_000_000f)
            last = now
            if (t >= 1f) break
        }
        landed = true
        if (back) {
            // Das Cover im Regal blendet unter dem fliegenden wieder ein.
            delay(SHELF_FADE_MS)
        } else {
            // Auf dem Tisch geht der Deckel noch ganz in das Bild des Readers über, falls es spät kam.
            withTimeoutOrNull(RELEASE_WAIT_MS) {
                while (!released) {
                    val now = withFrameNanos { it }
                    mix(back = false, (now - last) / 1_000_000f)
                    last = now
                }
            }
        }
        val from = alpha
        animate(from, 0f, animationSpec = tween(FADE_MS)) { value, _ -> alpha = value }
        bookId = null
        cover = null
    }

    /**
     * Gegen Ende des Flugs übernimmt das Bild vom Tisch (beim Rückflug zu Beginn umgekehrt). Ist es
     * beim Anflug erst spät fertig, blendet es in [MIX_FADE_MS] ein statt zu springen; [elapsed] in ms.
     */
    private fun mix(back: Boolean, elapsed: Float) {
        if (deskImage() == null) {
            deskMix = 0f
            return
        }
        val s = ((travel - MIX_FROM) / (1f - MIX_FROM)).coerceIn(0f, 1f)
        val wanted = s * s * (3f - 2f * s)
        deskMix = if (back) wanted else min(wanted, deskMix + elapsed / MIX_FADE_MS)
    }

    /** Wo das geschlossene Buch vermutlich liegt, bevor der Reader es meldet. */
    private fun estimateDesk(): Rect? {
        if (screen.isEmpty()) return null
        val w = screen.width * 0.96f
        val h = (w * 1.45f).coerceAtMost(screen.height * 0.8f)
        return Rect(Offset(0f, (screen.height - h) / 2f), Size(w, h))
    }

    /**
     * Zeichnet das fliegende Buch: Der gebundene Deckel aus dem Regal (siehe
     * [com.example.easybooks.ui.library.BoundCover]) wird zum Deckel auf dem Tisch oder legt sich
     * auf die erste Seite, die der Reader danach selbst zeigt.
     */
    fun draw(scope: DrawScope) = with(scope) {
        screen = size
        val image = cover ?: return@with
        val q = travel
        val desk = deskImage()?.takeIf { deskMix > 0f }
        val mixed = landing != Landing.PAGE
        val deskBoard = deskRect.takeUnless { it.isEmpty } ?: estimateDesk() ?: return@with
        val board = lerp(shelfRect, deskBoard, q)
        val lift = sin(PI * q).toFloat()
        val center = board.center
        // Im Flug hebt sich das Buch dem Betrachter entgegen und dreht sich ein wenig.
        rotate(-LIFT_TURN * lift, center) {
            scale(1f + LIFT_SCALE * lift, center) {
                val shadow = LIFT_SHADOW * lift * board.width
                drawRoundRect(
                    Color.Black.copy(alpha = 0.32f * lift * alpha),
                    topLeft = board.topLeft + Offset(shadow * 0.6f, shadow),
                    size = board.size,
                    cornerRadius = CornerRadius(board.width * 0.02f),
                )
                // Deckel und Tischbild haben fast dasselbe Format: gestreckt statt beschnitten, damit
                // beim Übergang nichts verrutscht. Nur auf die erste Seite legt sich der Deckel oben bündig.
                val filter = if (dark && mixed) dimmed(q) else null
                if (desk == null || deskMix < 1f) {
                    if (mixed) drawStretched(image, board, alpha, filter) else drawCropped(image, board, alpha, filter)
                }
                // Abends liegt das Buch auf dem Tisch im Halbdunkel.
                if (dark) drawRect(Color.Black.copy(alpha = NIGHT_SHADE * q * alpha * (1f - deskMix)), board.topLeft, board.size)
                if (desk != null) {
                    drawStretched(desk, board, alpha * deskMix, null)
                    if (dark) drawRect(Color.Black.copy(alpha = DESK_SHADE * alpha * deskMix), board.topLeft, board.size)
                }
            }
        }
    }

    /** Abends ist der Deckel auf dem Tisch etwas dunkler (wie im Reader). */
    private fun dimmed(q: Float): ColorFilter {
        val k = 1f - 0.2f * q
        return ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(k, k, k, 1f) })
    }
}

/** Lage von [this] auf dem Bildschirm, auch wo es über den Rand eines Elternteils ragt. */
internal fun LayoutCoordinates.rectInRoot(): Rect = findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)

/** Bild in [dst], auf dessen Format gestreckt. */
private fun DrawScope.drawStretched(image: ImageBitmap, dst: Rect, alpha: Float, colorFilter: ColorFilter?) {
    if (dst.width < 1f || dst.height < 1f || alpha <= 0f) return
    drawImage(
        image,
        dstOffset = IntOffset(dst.left.roundToInt(), dst.top.roundToInt()),
        dstSize = IntSize(dst.width.roundToInt(), dst.height.roundToInt()),
        alpha = alpha,
        colorFilter = colorFilter,
    )
}

/** Bild in [dst], oben ausgerichtet und beschnitten, falls die Seitenverhältnisse nicht ganz passen. */
private fun DrawScope.drawCropped(image: ImageBitmap, dst: Rect, alpha: Float, colorFilter: ColorFilter?) {
    if (dst.width < 1f || dst.height < 1f) return
    val srcAspect = image.width.toFloat() / image.height
    val dstAspect = dst.width / dst.height
    val (sw, sh) = if (srcAspect > dstAspect) {
        (image.height * dstAspect) to image.height.toFloat()
    } else {
        image.width.toFloat() to (image.width / dstAspect)
    }
    val sx = (image.width - sw) / 2f
    drawImage(
        image,
        srcOffset = IntOffset(sx.roundToInt(), 0),
        srcSize = IntSize(sw.roundToInt().coerceAtLeast(1), sh.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset(dst.left.roundToInt(), dst.top.roundToInt()),
        dstSize = IntSize(dst.width.roundToInt(), dst.height.roundToInt()),
        alpha = alpha,
        colorFilter = colorFilter,
    )
}

/** Zeichnet das fliegende Buch über allen Bildschirmen. */
@Composable
internal fun BookFlightOverlay(flight: BookFlight) {
    val serial = flight.serial
    if (flight.bookId == null) return
    LaunchedEffect(serial) { flight.fly() }
    Canvas(Modifier.fillMaxSize()) { flight.draw(this) }
}

/** Die Flüge zwischen Regal und Tisch; null = ohne Flug (etwa in Vorschauen). */
internal val LocalBookFlight = staticCompositionLocalOf<BookFlight?> { null }

/** Dauer des Flugs. */
private const val FLIGHT_MS = 720f

/** Wie schnell ein neues Ziel angesteuert wird (Anteil je Bild). */
private const val TARGET_FOLLOW = 0.3f

/** So lange wartet das gelandete Buch höchstens, bis der Reader es selbst zeigt. */
private const val RELEASE_WAIT_MS = 2500L

/** Zeit, in der das Cover im Regal wieder einblendet. */
private const val SHELF_FADE_MS = 200L

/** Ausblenden nach der Landung. */
private const val FADE_MS = 220

/** So dunkel liegt das Buch abends auf dem Tisch (wie der Kerzenschein im Reader). */
private const val NIGHT_SHADE = 0.3f

/** Das Bild vom Tisch ist schon abendlich gemalt; so viel dunkler macht es noch das Licht im Reader. */
private const val DESK_SHADE = 0f

/** Ab diesem Teil des Wegs geht der Deckel aus dem Regal in das Bild vom Tisch über. */
private const val MIX_FROM = 0.3f

/** Kommt das Bild vom Tisch spät, blendet es in dieser Zeit ein (ms). */
private const val MIX_FADE_MS = 180f

/** Im Flug: so viel größer, so weit gedreht (Grad), so weit fällt der Schatten (Anteil der Breite). */
private const val LIFT_SCALE = 0.07f
private const val LIFT_TURN = 3f
private const val LIFT_SHADOW = 0.05f
