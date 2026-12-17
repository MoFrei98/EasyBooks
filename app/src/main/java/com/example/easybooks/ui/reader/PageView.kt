package com.example.easybooks.ui.reader

import android.util.Size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.easybooks.ui.rectInRoot
import com.example.easybooks.R
import com.example.easybooks.data.PageTurn
import com.example.easybooks.data.ZoomMode
import com.example.easybooks.pdf.Crop
import com.example.easybooks.ui.theme.BookPlace
import com.example.easybooks.ui.theme.DarkReaderColors
import com.example.easybooks.ui.theme.LocalReaderColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

private val PageHPadding = 12.dp
internal val PageHPaddingClose = 2.dp
private val PageVPadding = 16.dp
internal val ReflowVPadding = 10.dp

/**
 * So weit steht der feste Buchdeckel außen, oben und unten über die Seiten über: genauso weit wie
 * der Einband des aufgeschlagenen Buchs, sonst schaut das Buch beim Aufklappen darunter hervor
 * (issue #46).
 */
internal val CoverOverhang = BindingOverhang

/** Andere Papierflecken für neu umbrochene Seiten als für PDF-Seiten mit gleicher Nummer. */
private const val REFLOW_SEED = 50021

/**
 * Eine einzelne PDF-Seite im Reader (Schriftgröße Klein oder Normal).
 *
 * Links und rechts wird nie etwas abgeschnitten: Die Seite ist höchstens so breit
 * wie der Bildschirm. Ist sie dadurch höher als der Bildschirm, wird vertikal gescrollt.
 *
 * @param pageOffset Abstand dieser Seite zur aktuell sichtbaren Position im Pager:
 *   0 = sichtbar, > 0 = liegt links (schon umgeblättert), < 0 = liegt rechts (kommt noch).
 * @param darkPages PDF-Seite dunkel darstellen (Dark Mode).
 * @param coverFirst Die erste Seite ist ein Bild, im aufgeschlagenen Buch der feste Deckel.
 * @param grabRootY Höhe, an der der Finger zuletzt aufgesetzt hat (Bildschirmkoordinaten, NaN = unbekannt).
 *   Beim Umblättern hebt sich die Seite zuerst an dieser Stelle.
 * @param onTap Tippen mit x-Position und Breite der Fläche (für die Blätter-Zonen).
 * @param backCover Diese Seite ([page]) liegt nach der letzten: die Innenseite des hinteren Deckels,
 *   so groß wie die Seite davor (issue #50).
 */
@Composable
internal fun PageView(
    vm: ReaderViewModel,
    page: Int,
    pageCount: Int,
    zoom: ZoomMode,
    pageTurn: PageTurn,
    spread: Boolean,
    coverFirst: Boolean,
    darkPages: Boolean,
    pageOffset: () -> Float,
    grabRootY: () -> Float,
    onTap: (x: Float, width: Float) -> Unit,
    modifier: Modifier = Modifier,
    backCover: Boolean = false,
) {
    // Der hintere Deckel liegt immer rechts und richtet seine Größe nach der letzten Seite.
    val source = if (backCover) page - 1 else page
    val side = if (backCover) PageSide.RIGHT else pageSide(page, spread, coverFirst)
    val shutting = rememberShutting(backCover)
    val flipping = rememberFlipping(page)
    PageBox(page, pageTurn, spread, coverFirst, side, pageOffset, onTap, modifier.onTopWhile(shutting || flipping)) {
        val pageSize by produceState<Size?>(null, source) { value = vm.pageSize(source) }
        // "Normal": Ränder ganz weg, der Text füllt die Breite. ("Groß" wird neu umbrochen und
        // läuft über ReflowPageView.) Im aufgeschlagenen Buch sind alle Blätter gleich groß.
        suspend fun cropOf(p: Int) = when (zoom) {
            ZoomMode.WIDE -> Crop.FULL
            ZoomMode.NORMAL, ZoomMode.CLOSE -> vm.pageCrop(p, tight = true, sameSize = spread)
        }
        val crop = rememberResult(source, zoom, spread) { cropOf(source) }
        // Seitengröße der PDF in Punkten. Bewusst nicht "size" genannt: In den Zeichen-
        // Lambdas meint "size" die Fläche in Pixeln (DrawScope.size).
        val pdfSize = pageSize
        if (pdfSize == null || crop == null) return@PageBox

        // Seitenverhältnis des sichtbaren Ausschnitts.
        val aspect = (pdfSize.height * crop.height) / (pdfSize.width * crop.width)
        val aged = LocalReaderColors.current.aged
        // Im Dark Mode und auf altem Papier erst wissen, ob es eine Bildseite ist, damit nichts aufblitzt.
        val imagePage = when {
            backCover -> true
            darkPages || aged -> rememberResult(page, "image") { vm.isImagePage(page) }
            else -> false
        }
        // Ansicht "Altes Buch": Ist die erste Seite ein Bild, ist sie der feste Buchdeckel. Er ist so
        // groß wie das Buch darunter (gemessen an der nächsten Seite) und steht wie der Einband über;
        // das Titelbild wird darin eingepasst.
        val cover = !backCover && side == PageSide.RIGHT && page == 0 && imagePage == true
        val pagesAspect = if (cover && pageCount > 1) {
            rememberResult(zoom, spread, "pages") {
                val next = vm.pageSize(1)
                val nextCrop = cropOf(1)
                (next.height * nextCrop.height) / (next.width * nextCrop.width)
            } ?: return@PageBox
        } else aspect
        val sheetAspect = if (cover) pagesAspect else aspect
        // Ohne Ränder zählt jeder Millimeter, dort ist der Abstand zum Bildschirmrand schmaler.
        // Im aufgeschlagenen Buch liegt die Seite am Bundsteg bündig, außen sind Einband und Buchblock.
        val hPadding = if (zoom == ZoomMode.WIDE) PageHPadding else PageHPaddingClose
        val vPadding = if (side == PageSide.SINGLE) PageVPadding else BookVerticalMargin
        val availableWidth = if (side == PageSide.SINGLE) maxWidth - hPadding * 2 else maxWidth - BookOuterMargin
        val availableHeight = maxHeight - vPadding * 2
        val overhang = if (cover) CoverOverhang else 0.dp
        val pageWidth = when (zoom) {
            ZoomMode.WIDE -> minOf(availableWidth, availableHeight / sheetAspect)
            ZoomMode.NORMAL, ZoomMode.CLOSE -> availableWidth
        }
        val width = pageWidth + overhang
        val height = pageWidth * sheetAspect + overhang * 2
        // Der Überstand des Deckels liegt im Rand, den das Buch ohnehin für den Einband hat.
        val scrollable = height - overhang * 2 > availableHeight + 1.dp

        val density = LocalDensity.current
        val widthPx = with(density) { width.roundToPx() }
        val heightPx = with(density) { height.roundToPx() }
        val fray = with(density) { FrayDepth.toPx() }
        val design = LocalCoverDesign.current
        val bitmap = rememberResult(page, widthPx, heightPx, crop, aged, darkPages, imagePage, cover, design.takeIf { cover || backCover }) {
            if (backCover) {
                return@rememberResult withContext(Dispatchers.Default) {
                    HardCover.backInside(widthPx, heightPx, darkPages, density.density, design)
                }
            }
            val raw = vm.renderPage(page, widthPx, crop)
            when {
                cover -> withContext(Dispatchers.Default) {
                    HardCover.front(raw, widthPx, heightPx, darkPages, density.density, design)
                }
                aged && imagePage != null -> withContext(Dispatchers.Default) {
                    AgedPaper.print(
                        raw, seed = page, dark = darkPages, picture = imagePage, fray = fray,
                        unit = density.density, bound = side.boundEdge,
                    )
                }
                else -> raw
            }
        }
        val back = when {
            cover -> rememberInside(bitmap, darkPages)
            backCover -> null
            else -> rememberBack(bitmap, aged && pageTurn == PageTurn.CURL && ownBack(page, pageCount, side, spread, coverFirst), darkPages)
        }
        // Die Deckel zum Zuklappen schon bereitlegen: Der hintere Deckel folgt dem Finger, sobald er sich hebt.
        val boards = if (backCover) rememberBackBoards(width, height, darkPages) else null
        if (shutting && boards != null) {
            ClosingBook(width, height, darkPages, blankLeft = pageSide(source, spread, coverFirst) != PageSide.LEFT, boards)
            return@PageBox
        }
        // Zurück in die Bibliothek: Das Buch klappt auf den Vorderdeckel zu (siehe [ClosingFront]).
        val frontBoard: suspend (Int, Int) -> ImageBitmap = { boardWidth, boardHeight ->
            val raw = if (coverFirst) vm.renderPage(0, boardWidth, cropOf(0)) else null
            withContext(Dispatchers.Default) { HardCover.front(raw, boardWidth, boardHeight, darkPages, density.density, design) }
        }
        if (flipping && side == PageSide.LEFT) {
            ClosingFront(width, height, side, bitmap, darkPages, frontBoard)
            return@PageBox
        }

        FirstPageSpot(page, image = bitmap) { Sheet(
            page = page,
            width = width,
            height = height,
            bitmap = bitmap,
            imagePage = imagePage,
            readFraction = if (pageCount > 1) (source / (pageCount - 1f)).coerceAtMost(1f) else 0f,
            pageTurn = pageTurn,
            spread = spread,
            coverFirst = coverFirst,
            side = if (cover) PageSide.COVER else side,
            back = back,
            darkPages = darkPages,
            pageOffset = pageOffset,
            grabRootY = grabRootY,
            scrollable = scrollable,
            vPadding = vPadding,
        ) }
        if (flipping) ClosingFront(width, height, side, null, darkPages, frontBoard)
    }
}

/**
 * Eine neu umbrochene Bildschirmseite (Schriftgröße Groß). Sie füllt den Bildschirm,
 * gescrollt wird nie.
 */
@Composable
internal fun ReflowPageView(
    vm: ReaderViewModel,
    layout: ReflowLayout,
    index: Int,
    pageTurn: PageTurn,
    spread: Boolean,
    darkPages: Boolean,
    pageOffset: () -> Float,
    grabRootY: () -> Float,
    onTap: (x: Float, width: Float) -> Unit,
    modifier: Modifier = Modifier,
    backCover: Boolean = false,
) {
    val coverFirst = layout.pages.firstOrNull()?.imageOnly == true
    val side = if (backCover) PageSide.RIGHT else pageSide(index, spread, coverFirst)
    val shutting = rememberShutting(backCover)
    val flipping = rememberFlipping(index)
    PageBox(index, pageTurn, spread, coverFirst, side, pageOffset, onTap, modifier.onTopWhile(shutting || flipping)) {
        val frame = layout.params.frame
        val density = LocalDensity.current
        val design = LocalCoverDesign.current
        val frameWidth = with(density) { frame.width.toDp() }
        val frameHeight = with(density) { frame.height.toDp() }
        val boards = if (backCover) rememberBackBoards(frameWidth, frameHeight, darkPages) else null
        if (shutting && boards != null) {
            ClosingBook(
                width = frameWidth,
                height = frameHeight,
                darkPages = darkPages,
                blankLeft = pageSide(index - 1, spread, coverFirst) != PageSide.LEFT,
                boards = boards,
            )
            return@PageBox
        }
        if (backCover) {
            // Nach der letzten Seite: die Innenseite des hinteren Deckels (issue #50).
            val inside = rememberResult(frame.width, frame.height, darkPages, design) {
                withContext(Dispatchers.Default) { HardCover.backInside(frame.width, frame.height, darkPages, density.density, design) }
            }
            Sheet(
                page = index,
                width = with(density) { frame.width.toDp() },
                height = with(density) { frame.height.toDp() },
                bitmap = inside,
                imagePage = true,
                readFraction = 1f,
                pageTurn = pageTurn,
                spread = spread,
                coverFirst = coverFirst,
                side = side,
                back = null,
                darkPages = darkPages,
                pageOffset = pageOffset,
                grabRootY = grabRootY,
                scrollable = false,
                vPadding = PageVPadding,
            )
            return@PageBox
        }
        val fray = with(density) { FrayDepth.toPx() }
        val screenPage = layout.pages.getOrNull(index)
        val imageOnly = screenPage?.imageOnly == true
        val aged = LocalReaderColors.current.aged
        val cover = side == PageSide.RIGHT && index == 0 && imageOnly
        // Im aufgeschlagenen Buch sind alle Blätter gleich groß, Bilder liegen auf dem Blatt.
        val fullSheet = spread && !cover
        val bitmap = rememberResult(layout.params, index, aged, darkPages, cover, fullSheet, design.takeIf { cover }) {
            val raw = vm.renderReflowPage(layout, index, fullSheet)
            when {
                raw == null -> null
                cover -> withContext(Dispatchers.Default) {
                    val o = with(density) { CoverOverhang.roundToPx() }
                    HardCover.front(raw, frame.width + o, frame.height + 2 * o, darkPages, density.density, design)
                }
                aged -> withContext(Dispatchers.Default) {
                    AgedPaper.print(
                        raw, seed = REFLOW_SEED + index, dark = darkPages, picture = imageOnly,
                        fray = fray, unit = density.density, bound = side.boundEdge,
                    )
                }
                else -> raw
            }
        }
        val back = when {
            cover -> rememberInside(bitmap, darkPages)
            else -> rememberBack(
                bitmap,
                aged && pageTurn == PageTurn.CURL && ownBack(index, layout.pages.size, side, spread, coverFirst),
                darkPages,
            )
        }
        // Ganzseitige Bilder (z. B. Cover) liegen in der Slideshow auf einem Blatt in ihrer eigenen Größe.
        val image = screenPage?.placements?.singleOrNull()?.takeIf { imageOnly && !fullSheet }
        val count = layout.estimatedCount
        val sheetWidth = when {
            cover -> with(density) { frame.width.toDp() } + CoverOverhang
            else -> with(density) { (image?.dstWidth ?: frame.width.toFloat()).toDp() }
        }
        // Zurück in die Bibliothek: Das Buch klappt auf den Vorderdeckel zu (siehe [ClosingFront]).
        val frontBoard: suspend (Int, Int) -> ImageBitmap = { boardWidth, boardHeight ->
            val raw = if (coverFirst) vm.renderReflowPage(layout, 0, false) else null
            withContext(Dispatchers.Default) { HardCover.front(raw, boardWidth, boardHeight, darkPages, density.density, design) }
        }
        val pageWidth = with(density) { frame.width.toDp() }
        val pageHeight = with(density) { frame.height.toDp() }
        if (flipping && side == PageSide.LEFT) {
            ClosingFront(pageWidth, pageHeight, side, bitmap, darkPages, frontBoard)
            return@PageBox
        }
        FirstPageSpot(index, image = bitmap) { Sheet(
            page = index,
            // Der Buchdeckel ist so groß wie die Seiten und steht über; andere Bilder liegen in ihrer Größe.
            width = sheetWidth,
            height = when {
                cover -> with(density) { frame.height.toDp() } + CoverOverhang * 2
                else -> with(density) { (image?.dstHeight ?: frame.height.toFloat()).toDp() }
            },
            bitmap = bitmap,
            imagePage = if (darkPages || aged) imageOnly else false,
            readFraction = if (count > 1) (index / (count - 1f)).coerceAtMost(1f) else 0f,
            pageTurn = pageTurn,
            spread = spread,
            coverFirst = coverFirst,
            side = if (cover) PageSide.COVER else side,
            back = back,
            darkPages = darkPages,
            pageOffset = pageOffset,
            grabRootY = grabRootY,
            scrollable = false,
            vPadding = PageVPadding,
        ) }
        if (flipping) ClosingFront(pageWidth, pageHeight, side, null, darkPages, frontBoard)
    }
}

/** Fläche einer Seite im Pager: Blätter-Zonen, Buch-Modus und Abstand zur Kamera-Aussparung. */
@Composable
private fun PageBox(
    page: Int,
    pageTurn: PageTurn,
    spread: Boolean,
    coverFirst: Boolean,
    side: PageSide,
    pageOffset: () -> Float,
    onTap: (x: Float, width: Float) -> Unit,
    modifier: Modifier,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val curl = pageTurn == PageTurn.CURL
    val camera = LocalBookCamera.current
    val book = LocalOpenBook.current
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // Beim Zuklappen schwenkt der Blick mit dem Deckel (issue #50).
            .graphicsLayer { translationX = camera() * size.width }
            .then(
                when {
                    book != null -> Modifier.bookTransform(page, book, rememberBookLayer(page, book))
                    curl -> Modifier.curlTransform(page, pageOffset)
                    else -> Modifier
                }
            )
            .pointerInput(Unit) {
                detectTapGestures { offset -> currentOnTap(offset.x, size.width.toFloat()) }
            }
            .windowInsetsPadding(WindowInsets.displayCutout),
        // Im aufgeschlagenen Buch liegt jede Seite am Bundsteg: rechte Seiten links, linke rechts.
        contentAlignment = when (side) {
            PageSide.SINGLE -> Alignment.Center
            PageSide.RIGHT, PageSide.COVER -> Alignment.CenterStart
            PageSide.LEFT -> Alignment.CenterEnd
        },
        content = content,
    )
}

/**
 * Die Seite als Blatt Papier; während des Umblätterns als gebogenes 3D-Blatt.
 *
 * @param imagePage `null`, solange noch unklar ist, ob die Seite ein Bild ist (Dark Mode)
 * @param spine Lage des Bundstegs im aufgeschlagenen Buch (siehe [Paper] und [bookSpine])
 * @param shift Abstand zwischen dem Platz einer rechten und dem einer linken Seite
 */
@Composable
private fun Sheet(
    page: Int,
    width: Dp,
    height: Dp,
    bitmap: ImageBitmap?,
    imagePage: Boolean?,
    readFraction: Float,
    pageTurn: PageTurn,
    spread: Boolean,
    coverFirst: Boolean,
    side: PageSide,
    back: ImageBitmap?,
    darkPages: Boolean,
    pageOffset: () -> Float,
    grabRootY: () -> Float,
    scrollable: Boolean,
    vPadding: Dp,
) {
    val curl = pageTurn == PageTurn.CURL
    val readerColors = LocalReaderColors.current
    val paperColor = readerColors.paper
    val nightFilter = remember { PageColors.night(DarkReaderColors.paper, DarkReaderColors.ink) }
    val shadowColor = readerColors.shade
    // Nur während die Seite gerade umgeblättert wird, zeichnen wir sie als gebogenes 3D-Blatt.
    // Der aufgeschlagene Deckel liegt danach links (zu sehen, während Seite 1 umgeblättert wird).
    val turning by remember(curl, spread, coverFirst, page, side) {
        derivedStateOf {
            val offset = pageOffset()
            curl && curlsAfter(page, spread, coverFirst) && offset > 0f && (offset < 1f || side == PageSide.COVER)
        }
    }
    val book = LocalOpenBook.current
    val faces = LocalBookFaces.current
    val turnFrom = LocalTurnFrom.current
    val leather = LocalCoverDesign.current.leather
    val colorFilter = when {
        // Altes Papier: Die Seite ist schon auf das Papier gedruckt.
        readerColors.aged -> null
        !darkPages -> PageColors.day
        imagePage == true -> PageColors.dimmedImage
        else -> nightFilter
    }

    // Die fertige Seite merken: Sie steht auf der Rückseite des Blatts davor (siehe [OpenBook]).
    val face = if (bitmap != null && imagePage != null) PageFace(bitmap, colorFilter) else null
    if (faces != null && face != null) {
        DisposableEffect(faces, page, face) {
            faces.report(page, face)
            onDispose { faces.remove(page, face) }
        }
    }

    val paperTop = remember { FloatArray(1) }
    val screenHeight = LocalView.current.height.toFloat()
    val places = LocalBookPlaces.current
    val binding = with(LocalDensity.current) { BindingOverhang.toPx() }
    val paper: @Composable () -> Unit = {
        if (turning) {
            Canvas(
                Modifier
                    .size(width, height)
                    .onGloballyPositioned { paperTop[0] = it.positionInRoot().y }
            ) {
                val top = paperTop[0]
                // Bei hohen Seiten ist nur ein Teil sichtbar. Griff und Perspektive
                // beziehen sich auf diesen sichtbaren Teil.
                val visibleTop = top.coerceAtLeast(0f)
                val visibleBottom = (top + size.height).coerceAtMost(screenHeight).coerceAtLeast(visibleTop + 1f)
                val y = grabRootY()
                val grabY = if (y.isNaN()) (visibleTop + visibleBottom) / 2f else y.coerceIn(visibleTop, visibleBottom)
                if (side == PageSide.COVER) {
                    drawHardCover(pageOffset().coerceAtMost(1f), bitmap, back, shadowColor, darkPages, leather)
                    return@Canvas
                }
                // Im aufgeschlagenen Buch steht auf der Rückseite die nächste Seite.
                val next = if (book != null && book.side(page + 1) == PageSide.LEFT) faces?.get(page + 1) else null
                drawCurledPage(
                    progress = pageOffset(),
                    grab = ((grabY - visibleTop) / (visibleBottom - visibleTop)).coerceIn(0f, 1f),
                    visibleTop = visibleTop - top,
                    visibleBottom = visibleBottom - top,
                    bitmap = bitmap.takeIf { imagePage != null },
                    colorFilter = colorFilter,
                    paperColor = paperColor,
                    shadowColor = shadowColor,
                    backBitmap = next?.bitmap ?: back,
                    backMirrored = next != null,
                    backColorFilter = next?.colorFilter,
                    frayed = readerColors.aged,
                    // Begann das Blättern hinter diesem Blatt, wird es zurückgeblättert.
                    backward = turnFrom() > page,
                )
            }
        } else Paper(
            paperColor = paperColor,
            darkPaper = darkPages,
            readFraction = readFraction,
            dim = {
                // Die Seite darunter ist dunkler, solange sie noch bedeckt ist.
                val offset = pageOffset()
                when {
                    book != null -> if (book.underLeaf() == page) book.position().let { 1f - (it - floor(it)) } else 0f
                    curl && curlsAfter(page - 1, spread, coverFirst) && offset < 0f && offset > -1f -> -offset
                    else -> 0f
                }
            },
            aged = readerColors.aged,
            side = side,
            modifier = Modifier
                .size(width, height)
                .onGloballyPositioned { coordinates ->
                    // Wo das Buch liegt (mit Einband), damit auf dem Lesetisch nichts darunter
                    // liegt. Eine hohe Seite, die gescrollt wird, deckt den ganzen Bildschirm ab.
                    // Der Deckel ist schon so groß wie das Buch, seine Seite um den Überstand schmaler.
                    val cover = side == PageSide.COVER
                    val grow = if (side == PageSide.LEFT || side == PageSide.RIGHT) binding else 0f
                    val pageWidth = coordinates.size.width - if (cover) binding else 0f
                    val place = if (scrollable) {
                        BookPlace.of(0f, screenHeight, pageWidth)
                    } else {
                        val top = coordinates.positionInRoot().y
                        BookPlace.of(top - grow, top + coordinates.size.height + grow, pageWidth)
                    }
                    places?.report(page, place)
                },
        ) {
            if (bitmap != null && imagePage != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.page_description, page + 1),
                    contentScale = ContentScale.FillBounds,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (scrollable) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = vPadding),
            horizontalAlignment = when (side) {
                PageSide.SINGLE -> Alignment.CenterHorizontally
                PageSide.RIGHT, PageSide.COVER -> Alignment.Start
                PageSide.LEFT -> Alignment.End
            },
        ) { paper() }
    } else {
        paper()
    }
}

/**
 * Lädt einen Wert im Hintergrund und liefert ihn nur, solange er zu den aktuellen
 * [keys] gehört. So wird beim Wechsel des Zooms kein veraltetes Bild verzerrt angezeigt.
 */
@Composable
private fun <T> rememberResult(vararg keys: Any?, load: suspend () -> T): T? {
    val keyList = keys.toList()
    val result by produceState<Pair<List<Any?>, T>?>(null, *keys) { value = keyList to load() }
    return result?.takeIf { it.first == keyList }?.second
}

/**
 * Wo die Seiten auf dem Bildschirm liegen, je Seite. Der Lesetisch legt nichts darunter und richtet
 * den Maßstab der Dinge darauf nach der Seitenbreite (siehe [BookPlace]).
 */
internal class BookPlaces {
    private val places = mutableStateMapOf<Int, BookPlace>()

    fun report(page: Int, place: BookPlace) {
        if (places[page] != place) places[page] = place
    }

    /** Lage der Seite [page], sonst einer benachbarten. */
    fun near(page: Int): BookPlace? = places[page] ?: places[page - 1] ?: places[page + 1]
}

internal val LocalBookPlaces = staticCompositionLocalOf<BookPlaces?> { null }

/**
 * Wie weit das Buch am Ende zugeklappt ist (0 = offen, 1 = zu; issue #50). Der hintere Deckel
 * klappt dabei über die Seiten nach links, und der Blick schwenkt mit.
 */
internal val LocalBookShut = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * Verschiebung des Blicks beim Zuklappen, in Bildschirmbreiten: > 0 schaut nach links. Die Seiten
 * werden um so viel verschoben, der Lesetisch entgegengesetzt (siehe [deskView]).
 */
internal val LocalBookCamera = staticCompositionLocalOf<() -> Float> { { 0f } }

/** Seite, auf der das Blättern begann (dort lag der Pager zuletzt still); -1 = unbekannt. */
internal val LocalTurnFrom = staticCompositionLocalOf<() -> Int> { { -1 } }

/**
 * Zuklappen auf den Vorderdeckel beim Zurückgehen in die Bibliothek: [progress] von 0 (offen) bis 1
 * (zu). Die linke Hälfte des aufgeschlagenen Buchs ([left], Index der linken Seite oder -1) klappt
 * samt Vorderdeckel um den Rücken über die rechte ([right]). Gibt es links keine Seite (links liegt
 * nur die Innenseite des Deckels), klappt die rechte Seite den Deckel über sich.
 */
internal class FrontClose(val left: Int, val right: Int, val progress: () -> Float) {
    /** Deckel und Seite darauf sind gezeichnet (das Buch kann sich geschlossen zeigen und aufgehen). */
    var ready by mutableStateOf(false)
}

internal val LocalBookClose = staticCompositionLocalOf<FrontClose?> { null }

/**
 * Wo das Buch auf dem Tisch liegt, für den Flug zwischen Regal und Tisch (siehe [BookFlight]):
 * zugeklappt ([front], siehe [ClosingFront]) oder mit der ersten Seite bzw. dem Deckel ([first]).
 */
internal class BookLanding {
    var front: LayoutCoordinates? = null
    var first: LayoutCoordinates? = null

    /** Die erste Seite ist gezeichnet (nicht mehr leeres Papier). */
    var firstDrawn by mutableStateOf(false)

    /** So sehen der zugeklappte Deckel und die erste Seite aus, damit das fliegende Buch gleich aussieht (issue #63). */
    var frontImage: ImageBitmap? = null
    var firstImage: ImageBitmap? = null

    /** Lage des zugeklappten Buchs ([closedFront]) bzw. der ersten Seite auf dem Bildschirm. */
    fun rect(closedFront: Boolean): Rect? = (if (closedFront) front else first)?.takeIf { it.isAttached }?.rectInRoot()

    /** Bild des zugeklappten Buchs ([closedFront]) bzw. der ersten Seite; null, solange es nicht gemalt ist. */
    fun image(closedFront: Boolean): ImageBitmap? = if (closedFront) frontImage else firstImage
}

internal val LocalBookLanding = staticCompositionLocalOf<BookLanding?> { null }

/** Die erste Seite meldet, wo sie liegt und wie sie aussieht (siehe [BookLanding]); null = noch nicht gemalt. */
@Composable
private fun FirstPageSpot(page: Int, image: ImageBitmap?, content: @Composable () -> Unit) {
    val landing = LocalBookLanding.current
    if (page != 0 || landing == null) {
        content()
        return
    }
    LaunchedEffect(landing, image) {
        landing.firstImage = image
        landing.firstDrawn = image != null
    }
    Box(Modifier.onGloballyPositioned { landing.first = it }) { content() }
}

/** Zeichnet diese Seite ([page]) gerade das Zuklappen auf den Vorderdeckel? */
@Composable
private fun rememberFlipping(page: Int): Boolean {
    val close = LocalBookClose.current
    val flipping by remember(close, page) {
        derivedStateOf {
            close != null && close.progress() > 0f && (page == close.left || (close.left < 0 && page == close.right))
        }
    }
    return flipping
}

/**
 * Das Buch klappt auf den Vorderdeckel zu: Die linke Hälfte dreht sich als steifer Block um den
 * Rücken nach rechts. Erst sieht man ihre oberste Seite [leftPage] (ohne sie die Innenseite des
 * Deckels), nach der Hälfte den Deckel von außen mit dem Titelbild ([frontBoard]). [width] × [height]
 * ist die Seite; der Deckel steht außen, oben und unten über. Eine linke Seite ([side]) zeichnet
 * den Block rechts neben sich, am Rücken.
 */
@Composable
private fun ClosingFront(
    width: Dp,
    height: Dp,
    side: PageSide,
    leftPage: ImageBitmap?,
    darkPages: Boolean,
    frontBoard: suspend (Int, Int) -> ImageBitmap,
) {
    val close = LocalBookClose.current ?: return
    val density = LocalDensity.current
    val shade = LocalReaderColors.current.shade
    val overhang = CoverOverhang
    val boardWidth = with(density) { (width + overhang).roundToPx() }
    val boardHeight = with(density) { (height + overhang * 2).roundToPx() }
    val overhangPx = with(density) { overhang.roundToPx() }
    val design = LocalCoverDesign.current
    val front = rememberResult(boardWidth, boardHeight, darkPages, "front", design) { frontBoard(boardWidth, boardHeight) }
    val inside = rememberResult(boardWidth, boardHeight, darkPages, leftPage, design) {
        withContext(Dispatchers.Default) {
            when {
                side != PageSide.LEFT -> HardCover.inside(boardWidth, boardHeight, darkPages, density.density, design)
                leftPage != null -> HardCover.pageOnBoard(leftPage, boardWidth, boardHeight, overhangPx, darkPages, design)
                else -> null
            }
        }
    }
    val drawn = front != null && (inside != null || (side == PageSide.LEFT && leftPage == null))
    LaunchedEffect(close, drawn) { if (drawn) close.ready = true }
    val landing = LocalBookLanding.current
    LaunchedEffect(landing, front) { if (front != null) landing?.frontImage = front }
    Canvas(
        Modifier
            .size(width + overhang, height + overhang * 2)
            .graphicsLayer { if (side == PageSide.LEFT) translationX = size.width }
            .then(if (landing != null) Modifier.onGloballyPositioned { landing.front = it } else Modifier)
    ) {
        drawHardCover(1f - close.progress(), front, inside, shade, darkPages, design.leather)
    }
}

/** Klappt der hintere Deckel ([backCover]) gerade zu? */
@Composable
private fun rememberShutting(backCover: Boolean): Boolean {
    val shut = LocalBookShut.current
    val shutting by remember(backCover, shut) { derivedStateOf { backCover && shut() > 0f } }
    return shutting
}

/** Der zuklappende Deckel liegt über allen Seiten, auch über der letzten links. */
private fun Modifier.onTopWhile(shutting: Boolean): Modifier = if (shutting) zIndex(ON_TOP) else this

private const val ON_TOP = 100_000f

/**
 * Der hintere Deckel klappt zu: Er dreht sich um den Rücken nach links über die Seiten, bis man
 * das geschlossene Buch von hinten sieht (schlichtes Leder). [width] × [height] ist die Seite;
 * der Deckel steht wie der Einband außen, oben und unten über. Lag die letzte Seite rechts, liegt
 * links ihre leere Rückseite ([blankLeft]).
 */
@Composable
private fun ClosingBook(
    width: Dp,
    height: Dp,
    darkPages: Boolean,
    blankLeft: Boolean,
    boards: Pair<ImageBitmap, ImageBitmap>,
) {
    val shut = LocalBookShut.current
    val readerColors = LocalReaderColors.current
    val overhang = CoverOverhang
    if (blankLeft) {
        Paper(
            paperColor = readerColors.paper,
            darkPaper = darkPages,
            readFraction = 1f,
            dim = { 0f },
            aged = readerColors.aged,
            side = PageSide.LEFT,
            spine = { 1f },
            modifier = Modifier
                .graphicsLayer { translationX = -size.width }
                .size(width, height),
        ) {}
    }
    val leather = LocalCoverDesign.current.leather
    Canvas(Modifier.size(width + overhang, height + overhang * 2)) {
        val (inside, outside) = boards
        drawHardCover(shut(), inside, outside, readerColors.shade, darkPages, leather)
    }
}

/** Innen- und Außenseite des hinteren Deckels für eine Seite von [width] × [height] (siehe [ClosingBook]). */
@Composable
private fun rememberBackBoards(width: Dp, height: Dp, dark: Boolean): Pair<ImageBitmap, ImageBitmap>? {
    val density = LocalDensity.current
    val overhang = CoverOverhang
    val boardWidth = with(density) { (width + overhang).roundToPx() }
    val boardHeight = with(density) { (height + overhang * 2).roundToPx() }
    val overhangPx = with(density) { overhang.roundToPx() }
    val design = LocalCoverDesign.current
    return rememberResult(boardWidth, boardHeight, dark, design) {
        withContext(Dispatchers.Default) {
            HardCover.backInsideBoard(boardWidth, boardHeight, overhangPx, dark, density.density, design) to
                HardCover.back(boardWidth, boardHeight, dark, density.density, design)
        }
    }
}

/**
 * Platz der Seite im aufgeschlagenen Buch, gezählt ab dem ersten rechten Platz. Ohne festen Deckel
 * ist das die Seite selbst. Mit Deckel ([coverFirst]) liegt nach dem Aufklappen links seine
 * Innenseite mit leerem Vorsatzpapier und rechts gleich Seite 1 (Index 1); alle weiteren Seiten
 * rücken dadurch um einen Platz (issue #49).
 */
internal fun bookSlot(page: Int, coverFirst: Boolean): Int = if (coverFirst && page > 0) page + 1 else page

/** Lage der Seite: im aufgeschlagenen Buch liegt die erste Seite rechts (siehe [bookSlot]). */
internal fun pageSide(page: Int, spread: Boolean, coverFirst: Boolean = false): PageSide = when {
    !spread -> PageSide.SINGLE
    bookSlot(page, coverFirst).mod(2) == 0 -> PageSide.RIGHT
    else -> PageSide.LEFT
}

/** Kante am Bundsteg (gebunden, nicht ausgefranst): 3 = links, 1 = rechts, -1 = keine. */
private val PageSide.boundEdge: Int
    get() = when (this) {
        PageSide.SINGLE, PageSide.COVER -> -1
        PageSide.RIGHT -> 3
        PageSide.LEFT -> 1
    }

/** Innenseite des Buchdeckels (Leder und Vorsatzpapier) in der Größe des Deckels. */
@Composable
private fun rememberInside(front: ImageBitmap?, dark: Boolean): ImageBitmap? {
    val density = LocalDensity.current.density
    return if (front != null) {
        val design = LocalCoverDesign.current
        rememberResult(front.width, front.height, dark, design) {
            withContext(Dispatchers.Default) { HardCover.inside(front.width, front.height, dark, density, design) }
        }
    } else null
}

/** Rückseite des Blatts für das Umblättern (altes Papier, ausgefranst, Schrift scheint durch). */
@Composable
private fun rememberBack(front: ImageBitmap?, enabled: Boolean, dark: Boolean): ImageBitmap? =
    if (enabled && front != null) {
        rememberResult(front, dark) { withContext(Dispatchers.Default) { AgedPaper.back(front, dark) } }
    } else null

/**
 * Wird nach Seite [page] umgeblättert (sonst gleiten die Seiten wie in der Slideshow)?
 *
 * Mit [spread] liest man wie in einem aufgeschlagenen Buch: Seite 1 liegt rechts, Seite 2
 * links, Seite 3 rechts usw. Von der linken zur rechten Seite wandern nur die Augen weiter,
 * die Seiten gleiten. Erst nach einer rechten Seite (gerader Index) wird umgeblättert.
 */
internal fun curlsAfter(page: Int, spread: Boolean, coverFirst: Boolean = false): Boolean =
    pageSide(page, spread, coverFirst) != PageSide.LEFT

/**
 * Welcher Teil des Lesetischs zu sehen ist (siehe [com.example.easybooks.ui.theme.Desk]):
 * neben einer rechten Buchseite der rechte (1), neben einer linken der linke (0). Beim Blättern
 * wandert der Blick mit (issue #37); beim Aufklappen des Deckels schaut er mit [glance] kurz nach
 * links ([coverGlance]). [position] ist die Pager-Position (Seite plus Bruchteil); ohne [spread] bleibt
 * der Blick in der Mitte.
 */
internal fun deskView(
    position: Float,
    spread: Boolean,
    coverFirst: Boolean = false,
    glance: Boolean = coverFirst,
    backCover: Int = -1,
): Float {
    if (!spread) return 0.5f
    val page = floor(position).toInt()
    val t = position - page
    // Der hintere Deckel ([backCover], der Index nach der letzten Seite) liegt immer rechts.
    fun view(p: Int) = if (p != backCover && pageSide(p, spread = true, coverFirst) == PageSide.LEFT) 0f else 1f
    val view = view(page) + (view(page + 1) - view(page)) * t
    return if (glance && page == 0) view - coverGlance(t) else view
}

/**
 * Beim Aufklappen des festen Deckels (Fortschritt [progress], 0..1) schaut man kurz mit nach links,
 * wo er sich hinlegt: Man sieht seine Innenseite mit dem leeren Vorsatzpapier. Danach liegt der
 * Blick wieder auf Seite 1 rechts (issue #49). Angegeben in Bildschirmbreiten; am weitesten, wenn
 * der Deckel gut zur Hälfte umgeschlagen ist.
 */
internal fun coverGlance(progress: Float): Float {
    if (progress <= 0f || progress >= 1f) return 0f
    return COVER_GLANCE * sin(PI.toFloat() * progress.pow(1.6f))
}

private const val COVER_GLANCE = 0.55f

/**
 * Braucht die Seite [page] eine eigene Rückseite zum Umblättern? Im aufgeschlagenen Buch werden
 * nur rechte Seiten umgeblättert, und auf ihrer Rückseite steht die nächste Seite. Nur das letzte
 * Blatt vor dem hinteren Deckel hat eine leere Rückseite.
 */
private fun ownBack(page: Int, count: Int, side: PageSide, spread: Boolean, coverFirst: Boolean): Boolean = when {
    !spread -> true
    side == PageSide.LEFT -> false
    else -> page + 1 >= count || pageSide(page + 1, spread = true, coverFirst) != PageSide.LEFT
}

/**
 * Buch-Modus mit einzelnen Seiten: Alle Seiten bleiben an ihrem Platz liegen, statt mit dem Pager
 * zur Seite zu gleiten. Seiten mit kleinerer Nummer liegen oben. Die oberste Seite wird während
 * des Wischens als gebogenes 3D-Blatt gezeichnet (siehe [drawCurledPage]).
 */
private fun Modifier.curlTransform(page: Int, pageOffset: () -> Float): Modifier =
    zIndex(-page.toFloat()).graphicsLayer {
        val offset = pageOffset()
        // Natürliche Position wäre um offset Seitenbreiten verschoben – das heben wir auf.
        translationX = offset * size.width
        // Nur die beiden beteiligten Seiten sind sichtbar.
        alpha = if (offset <= -1f || offset >= 1f) 0f else 1f
    }

/**
 * Aufgeschlagenes Buch (siehe [OpenBook]): Jede Seite liegt an ihrem Platz im Buch, rechte Seiten
 * rechts vom Bundsteg, linke links davon. Das ganze Buch verschiebt sich, wenn der Blick wandert.
 * [layer]: Umgeblätterte Seiten links liegen mit der höheren Nummer oben, die rechten mit der
 * kleineren; das Blatt, das gerade umgeblättert wird, liegt über allen.
 */
private fun Modifier.bookTransform(page: Int, book: OpenBook, layer: Float): Modifier =
    zIndex(layer).graphicsLayer {
        val position = book.position()
        // Natürliche Position im Pager und Platz im Buch, in Bildschirmbreiten.
        val natural = page - position
        val place = (if (book.side(page) == PageSide.LEFT) -1f else 0f) + book.camera()
        translationX = (place - natural) * size.width
        alpha = if (book.visible(page)) 1f else 0f
    }

/** Stapelhöhe der Seite [page] im aufgeschlagenen Buch (siehe [bookTransform]). */
@Composable
private fun rememberBookLayer(page: Int, book: OpenBook): Float {
    val layer by remember(page, book) {
        derivedStateOf { if (page <= floor(book.position())) page.toFloat() else -page.toFloat() }
    }
    return layer
}
