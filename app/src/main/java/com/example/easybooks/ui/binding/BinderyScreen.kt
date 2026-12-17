package com.example.easybooks.ui.binding

import android.graphics.Matrix
import android.graphics.Path
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.easybooks.R
import com.example.easybooks.data.BackOrnament
import com.example.easybooks.data.Binding
import com.example.easybooks.data.BindingColor
import com.example.easybooks.data.BindingFont
import com.example.easybooks.data.Book
import com.example.easybooks.data.CoverSize
import com.example.easybooks.data.FrontOrnament
import com.example.easybooks.data.enumOr
import com.example.easybooks.ui.library.BoundCovers
import com.example.easybooks.ui.reader.CoverDesign
import com.example.easybooks.ui.reader.HardCover
import com.example.easybooks.ui.reader.Leather
import com.example.easybooks.ui.reader.rememberCoverDesign
import com.example.easybooks.ui.theme.Bindery
import com.example.easybooks.ui.theme.BindingFonts
import com.example.easybooks.ui.theme.BrassLabel
import com.example.easybooks.ui.theme.ClipEdge
import com.example.easybooks.ui.theme.Clipboard
import com.example.easybooks.ui.theme.ClipboardHand
import com.example.easybooks.ui.theme.ClipboardTyped
import com.example.easybooks.ui.theme.EasyBooksType
import com.example.easybooks.ui.theme.ErrorInk
import com.example.easybooks.ui.theme.LeatherTopBar
import com.example.easybooks.ui.theme.LocalDarkTheme
import com.example.easybooks.ui.theme.Palette
import com.example.easybooks.ui.theme.PenInk
import com.example.easybooks.ui.theme.Textures
import com.example.easybooks.ui.theme.TypeInk
import com.example.easybooks.ui.theme.parchmentBackground
import com.example.easybooks.ui.theme.woodBackground
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Titel, Autor und Jahr, wie sie auf dem Klemmbrett stehen. */
internal data class BookDetails(val title: String, val firstName: String?, val lastName: String?, val year: Int?)

/**
 * Werktisch des Buchbinders, gesehen von dem Platz davor (#62): oben lehnt das Klemmbrett mit den
 * Angaben an der Wand, davor steht das Buch zum Umdrehen auf der Platte, unten ist die Schublade
 * mit dem Einband. Zieht man sie heraus, fährt die Kamera mit nach unten, bis nur noch Buch und
 * Schublade im Bild sind. Alles wirkt sofort auf das Buch; gespeichert wird, sobald man die
 * Buchbinderei verlässt ([onSave] bekommt nur, was sich geändert hat).
 */
@Composable
internal fun BinderyScreen(
    book: Book?,
    coverFile: File?,
    onSave: (Binding?, BookDetails?) -> Unit,
    onBack: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            topBar = {
                LeatherTopBar(
                    title = { Text(stringResource(R.string.bindery_title), style = EasyBooksType.screenTitle) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                )
            },
        ) { padding ->
            val bench = Bench.of(screenWidth, screenHeight, padding.calculateTopPadding(), navigation)
            if (book != null) {
                Workbench(book, coverFile, bench, onSave)
            } else {
                Box(Modifier.fillMaxWidth().height(bench.drawerTop)) { BinderyBackdrop(bench) }
            }
        }
    }
}

/**
 * Wo was auf dem Werktisch liegt: oben das Klemmbrett, darunter das Buch so groß wie möglich, unten
 * die Schublade. Offen fährt die Kamera um [pan] nach unten.
 */
private data class Bench(
    val width: Dp,
    val top: Dp,
    val clipTop: Dp,
    val clipWidth: Dp,
    val bookTop: Dp,
    val bookWidth: Dp,
    val bookHeight: Dp,
    val drawerTop: Dp,
) {
    val clipBottom: Dp get() = clipTop + CLIP_HEIGHT
    val bookLeft: Dp get() = (width - bookWidth) / 2
    val bookBottom: Dp get() = bookTop + bookHeight

    /** So weit fährt die Kamera nach unten, wenn die Schublade offen ist: bis das Buch oben ankommt. */
    val pan: Dp get() = (bookTop - top - 10.dp).coerceAtLeast(0.dp)

    companion object {
        /** Höhe des Klemmbretts (quer gelegt). */
        val CLIP_HEIGHT = 210.dp

        /** Abstand des Buchs von der Schublade; dort liegt noch die Schneidematte. */
        private val BOOK_GAP = 40.dp

        fun of(width: Dp, height: Dp, top: Dp, navigation: Dp): Bench {
            val clipTop = top + 10.dp
            val drawerTop = height - navigation - DrawerFront
            val bookBottom = drawerTop - BOOK_GAP
            val room = bookBottom - (clipTop + CLIP_HEIGHT + 16.dp)
            val bookHeight = minOf(width * 0.68f / BOARD_RATIO, room).coerceAtLeast(180.dp)
            return Bench(
                width = width,
                top = top,
                clipTop = clipTop,
                clipWidth = minOf(width - 20.dp, 520.dp),
                bookTop = bookBottom - bookHeight,
                bookWidth = bookHeight * BOARD_RATIO,
                bookHeight = bookHeight,
                drawerTop = drawerTop,
            )
        }
    }
}

/** Der gemalte Werktisch; die Dinge darauf liegen neben dem Buch (siehe [Bindery]). */
@Composable
private fun BinderyBackdrop(bench: Bench) {
    val dark = LocalDarkTheme.current
    val density = LocalDensity.current
    var area by remember { mutableStateOf(IntSize.Zero) }
    val book = with(density) {
        android.graphics.Rect(
            bench.bookLeft.roundToPx(),
            bench.bookTop.roundToPx(),
            (bench.bookLeft + bench.bookWidth).roundToPx(),
            bench.bookBottom.roundToPx(),
        )
    }
    val image by produceState(
        Bindery.cached(area.width, area.height, dark, book)?.asImageBitmap(),
        area,
        dark,
        book,
    ) {
        if (area.width > 0 && area.height > 0) {
            value = withContext(Dispatchers.Default) { Bindery.paint(area.width, area.height, dark, book) }.asImageBitmap()
        }
    }
    val shown by animateFloatAsState(if (image != null) 1f else 0f, tween(450), label = "bench")
    Spacer(
        Modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .drawBehind {
                drawRect(if (dark) Palette.Night else Palette.WoodDark)
                image?.let {
                    drawImage(
                        it,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        alpha = shown,
                        filterQuality = FilterQuality.Low,
                    )
                }
                drawRect(Textures.grainBrush, alpha = if (dark) 0.5f else 0.8f)
            },
    )
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Workbench(book: Book, coverFile: File?, bench: Bench, onSave: (Binding?, BookDetails?) -> Unit) {
    var binding by rememberSaveable(book.uuid, stateSaver = BindingSaver) { mutableStateOf(book.binding) }
    var title by rememberSaveable(book.uuid) { mutableStateOf(book.title) }
    var firstName by rememberSaveable(book.uuid) { mutableStateOf(book.authorFirstName.orEmpty()) }
    var lastName by rememberSaveable(book.uuid) { mutableStateOf(book.authorLastName.orEmpty()) }
    var year by rememberSaveable(book.uuid) { mutableStateOf(book.publishYear?.toString().orEmpty()) }
    var back by rememberSaveable(book.uuid) { mutableStateOf(false) }
    val yearValid = year.isBlank() || year.trim().toIntOrNull()?.let { it in 1000..2100 } == true

    // Was zuletzt gespeichert wurde, damit nur Änderungen in die Datenbank gehen.
    val saved = remember(book.uuid) {
        object {
            var binding = book.binding
            var details = BookDetails(book.title, book.authorFirstName, book.authorLastName, book.publishYear)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        val details = BookDetails(
            title = title.trim().ifEmpty { saved.details.title },
            firstName = firstName.trim().ifEmpty { null },
            lastName = lastName.trim().ifEmpty { null },
            year = if (yearValid) year.trim().toIntOrNull() else saved.details.year,
        )
        val newBinding = binding.takeIf { it != saved.binding }
        val newDetails = details.takeIf { it != saved.details }
        if (newBinding != null || newDetails != null) {
            onSave(newBinding, newDetails)
            saved.binding = binding
            saved.details = details
        }
    }

    val author = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
    val design = rememberCoverDesign(binding, title.ifBlank { book.title }, author)
    val picture by produceState<ImageBitmap?>(null, coverFile) { value = coverFile?.let { BoundCovers.picture(it) } }

    val drawer = remember { DrawerState() }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawer.value > 0f) { drawer.settle(scope, 0f) }
    // Mit offener Tastatur (am Klemmbrett) bleibt die Schublade zu.
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) { if (imeVisible && drawer.value > 0f) drawer.settle(scope, 0f) }

    // Zieht man die Schublade heraus, fährt die Kamera mit nach unten, bis das Buch oben am Rand steht.
    val pan = with(LocalDensity.current) { bench.pan.toPx() }

    Box(Modifier.fillMaxSize()) {
        // Klemmbrett und Buch auf dem Werktisch fahren mit der Kamera. Schiebt man den Tisch nach
        // oben, kommt die Schublade heraus.
        Box(
            Modifier
                .fillMaxWidth()
                .height(bench.drawerTop)
                .drawerDrag(drawer, pan)
                .graphicsLayer { translationY = -drawer.value * pan },
        ) {
            BinderyBackdrop(bench)
            OrderSlip(
                book = book,
                title = title,
                onTitle = { title = it },
                firstName = firstName,
                onFirstName = { firstName = it },
                lastName = lastName,
                onLastName = { lastName = it },
                year = year,
                onYear = { input -> year = input.filter { it.isDigit() }.take(4) },
                yearValid = yearValid,
                modifier = Modifier
                    .offset(x = (bench.width - bench.clipWidth) / 2, y = bench.clipTop)
                    .size(bench.clipWidth, Bench.CLIP_HEIGHT),
            )
            BookOnBench(
                design = design,
                picture = picture,
                pageCount = book.pageCount,
                back = back,
                onBackChange = { back = it },
                modifier = Modifier
                    .offset(x = bench.bookLeft, y = bench.bookTop)
                    .size(bench.bookWidth, bench.bookHeight),
            )
            // Rechts neben dem Buch auf dem Tisch
            TurnButton(
                onClick = { back = !back },
                modifier = Modifier.offset(
                    x = bench.bookLeft + bench.bookWidth + (bench.bookLeft - TurnButtonSize) / 2,
                    y = bench.bookBottom - TurnButtonSize,
                ),
            )
        }
        // Innenraum der Schublade: steckt unter dem Tisch und kommt zum Vorschein, wenn die
        // Kamera nach unten fährt. Er liegt über der Szene, damit man in ihm wischen und tippen kann.
        DrawerInside(
            shown = { (pan * drawer.value).roundToInt() },
            modifier = Modifier
                .offset(y = bench.drawerTop - bench.pan)
                .fillMaxWidth()
                .height(bench.pan),
        ) {
            BindingChoices(design, picture, onChange = { binding = it }, onShowBack = { back = it })
        }
        DrawerFrontBoard(drawer, pan, Modifier.align(Alignment.BottomCenter))
    }
}

// ------------------------------------------------------------------ Buch

/** Seitenverhältnis des Deckels wie im Regal. */
private const val BOARD_RATIO = 0.707f

/** Dicke des Buchs als Anteil der Deckelbreite: dünne Hefte etwa 7 %, ab 600 Seiten 20 %. */
private fun bookThickness(pageCount: Int): Float = 0.07f + 0.13f * (pageCount.coerceIn(0, 600) / 600f)

/** Wie weit das Buch gedreht ist (Grad um die senkrechte Achse), mit eigenem Nachfedern. */
private class TurnState(start: Float) {
    var value by mutableFloatStateOf(start)
        private set
    private var settling: Job? = null

    fun drag(degrees: Float) {
        settling?.cancel()
        value = (value + degrees).coerceIn(-40f, 220f)
    }

    fun settle(scope: CoroutineScope, target: Float) {
        settling?.cancel()
        if (value == target) return
        val distance = abs(target - value)
        settling = scope.launch {
            animate(value, target, animationSpec = tween((350 + 4 * distance).roundToInt(), easing = FastOutSlowInEasing)) { v, _ ->
                value = v
            }
        }
    }
}

/**
 * Das Buch groß auf dem Werktisch, als Körper mit Deckeln, Rücken und Schnitt. Tippen dreht es um
 * die senkrechte Achse um; mit dem Finger lässt es sich auch von Hand drehen. Beim Drehen hebt es
 * sich etwas vom Tisch, und man sieht Rücken und Schnitt.
 */
@Composable
private fun BookOnBench(
    design: CoverDesign,
    picture: ImageBitmap?,
    pageCount: Int,
    back: Boolean,
    onBackChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val dark = LocalDarkTheme.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val turn = remember { TurnState(if (back) 180f else 0f) }
    LaunchedEffect(back) { turn.settle(this, if (back) 180f else 0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val thickness = (size.width * bookThickness(pageCount)).roundToInt().coerceAtLeast(6)
    val board = size.width * 0.016f
    val overhang = size.width * 0.02f
    val front by produceState<ImageBitmap?>(null, design, picture, size, dark) {
        if (size.width > 0) {
            value = withContext(Dispatchers.Default) { HardCover.front(picture, size.width, size.height, dark, density, design) }
        }
    }
    val rear by produceState<ImageBitmap?>(null, design, size, dark) {
        if (size.width > 0) value = withContext(Dispatchers.Default) { HardCover.back(size.width, size.height, dark, density, design) }
    }
    val spine by produceState<ImageBitmap?>(null, design, size, thickness, dark) {
        if (size.width > 0) value = withContext(Dispatchers.Default) { HardCover.spine(thickness, size.height, dark, density, design) }
    }
    val edge by produceState<ImageBitmap?>(null, design, size, thickness, dark) {
        if (size.width > 0) {
            value = withContext(Dispatchers.Default) {
                HardCover.foreEdge(thickness, size.height, dark, density, design, board, overhang)
            }
        }
    }
    val drag = rememberDraggableState { delta -> if (size.width > 0) turn.drag(-delta / size.width * 180f) }
    val description = stringResource(if (turn.value < 90f) R.string.bindery_front else R.string.bindery_back)
    val leather = design.leather
    val painter = remember { BookPainter() }
    Canvas(
        modifier
            .onSizeChanged { size = it }
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStopped = { velocity ->
                    // Ein kräftiger Schwung dreht das Buch weiter, sonst bleibt es auf der näheren Seite liegen.
                    val ahead = turn.value - velocity / size.width.coerceAtLeast(1) * 180f * 0.25f
                    val target = if (ahead > 90f) 180f else 0f
                    if ((target == 180f) == back) turn.settle(scope, target) else onBackChange(target == 180f)
                },
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBackChange(!back) }
            .semantics { contentDescription = description },
    ) {
        val faces = BookFaces(front, rear, spine, edge, Color(leather.top(dark)))
        painter.draw(this, faces, turn.value, thickness.toFloat())
    }
}

/** Bilder für die Seiten des Buchs; solange eins fehlt, steht dort nur das Leder. */
private class BookFaces(
    val front: ImageBitmap?,
    val back: ImageBitmap?,
    val spine: ImageBitmap?,
    val edge: ImageBitmap?,
    val leather: Color,
)

/**
 * Malt das Buch als Quader in Zentralperspektive: Jede sichtbare Seite wird mit
 * [Matrix.setPolyToPoly] auf ihr Viereck gezogen und nach ihrer Lage zum Licht schattiert.
 */
private class BookPainter {
    private val matrix = Matrix()
    private val src = FloatArray(8)
    private val dst = FloatArray(8)
    private val bitmapPaint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    fun draw(scope: DrawScope, faces: BookFaces, degrees: Float, thickness: Float) = with(scope) {
        val w = size.width
        val h = size.height
        val t = thickness
        val rad = Math.toRadians(degrees.toDouble())
        val cos = cos(rad).toFloat()
        val sin = sin(rad).toFloat()
        // Beim Umdrehen hebt sich das Buch etwas vom Tisch.
        val lift = sin(Math.toRadians(degrees.coerceIn(0f, 180f).toDouble())).toFloat().let { if (it < 0f) 0f else it }
        val camera = h * 3.2f
        val scale = 1f + 0.06f * lift
        val cx = w / 2f
        val cy = h / 2f - 0.02f * h * lift

        fun project(x: Float, y: Float, z: Float): Offset {
            val xr = x * cos + z * sin
            val zr = -x * sin + z * cos
            val f = camera / (camera - zr) * scale
            return Offset(cx + xr * f, cy + y * f)
        }

        val hw = w / 2f
        val hh = h / 2f
        val ht = t / 2f
        val corners = listOf(
            project(-hw, -hh, ht), project(hw, -hh, ht), project(hw, hh, ht), project(-hw, hh, ht),
            project(-hw, -hh, -ht), project(hw, -hh, -ht), project(hw, hh, -ht), project(-hw, hh, -ht),
        )
        // Schatten auf dem Tisch: unter dem Buch, beim Anheben weiter weg und weicher.
        val minX = corners.minOf { it.x }
        val maxX = corners.maxOf { it.x }
        val drop = Offset(w * (0.012f + 0.03f * lift), h * (0.012f + 0.04f * lift))
        val step = (2.5f + 5f * lift) * density
        for (i in 7 downTo 1) {
            drawRoundRect(
                Color.Black.copy(alpha = 0.09f * (1f - 0.3f * lift)),
                topLeft = Offset(minX - i * step * 0.5f, -i * step * 0.5f) + drop,
                size = androidx.compose.ui.geometry.Size(maxX - minX + i * step, h + i * step),
                cornerRadius = CornerRadius(4f * density + i * step),
            )
        }

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            // Vorn: Deckel bei z = +t/2, Normale (0, 0, 1)
            face(native, faces.front, faces.leather, 0f, 1f, cos, sin, camera, hw * 0f, ht, corners[0], corners[1], corners[2], corners[3])
            // Hinten: das Bild liegt so, dass der Rücken beim Blick auf die Rückseite rechts ist.
            face(native, faces.back, faces.leather, 0f, -1f, cos, sin, camera, 0f, -ht, corners[4], corners[5], corners[6], corners[7])
            // Rücken links: von der Rückseite (links im Bild) zur Vorderseite
            face(native, faces.spine, faces.leather, -1f, 0f, cos, sin, camera, -hw, 0f, corners[4], corners[0], corners[3], corners[7])
            // Schnitt rechts: von der Vorderseite zur Rückseite
            face(native, faces.edge, faces.leather, 1f, 0f, cos, sin, camera, hw, 0f, corners[1], corners[5], corners[6], corners[2])
        }
    }

    /**
     * Eine Seite des Buchs mit der Normalen ([nx], [nz]) durch den Punkt ([px], 0, [pz]); sie ist nur
     * zu sehen, wenn sie zur Kamera zeigt. [a]…[d] sind die Ecken oben links, oben rechts, unten
     * rechts, unten links des Bilds.
     */
    private fun face(
        canvas: android.graphics.Canvas,
        image: ImageBitmap?,
        leather: Color,
        nx: Float,
        nz: Float,
        cos: Float,
        sin: Float,
        camera: Float,
        px: Float,
        pz: Float,
        a: Offset,
        b: Offset,
        c: Offset,
        d: Offset,
    ) {
        val nxr = nx * cos + nz * sin
        val nzr = -nx * sin + nz * cos
        val pxr = px * cos + pz * sin
        val pzr = -px * sin + pz * cos
        if (nxr * -pxr + nzr * (camera - pzr) <= 0f) return
        path.reset()
        path.moveTo(a.x, a.y)
        path.lineTo(b.x, b.y)
        path.lineTo(c.x, c.y)
        path.lineTo(d.x, d.y)
        path.close()
        val bitmap = image?.asAndroidBitmap()
        if (bitmap != null) {
            src[0] = 0f; src[1] = 0f
            src[2] = bitmap.width.toFloat(); src[3] = 0f
            src[4] = bitmap.width.toFloat(); src[5] = bitmap.height.toFloat()
            src[6] = 0f; src[7] = bitmap.height.toFloat()
            dst[0] = a.x; dst[1] = a.y
            dst[2] = b.x; dst[3] = b.y
            dst[4] = c.x; dst[5] = c.y
            dst[6] = d.x; dst[7] = d.y
            if (!matrix.setPolyToPoly(src, 0, dst, 0, 4)) return
            canvas.save()
            canvas.concat(matrix)
            canvas.drawBitmap(bitmap, 0f, 0f, bitmapPaint)
            canvas.restore()
        } else {
            canvas.drawPath(path, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = leather.toArgb() })
        }
        // Licht von vorn links: Seiten, die sich wegdrehen, werden dunkler.
        val light = (nxr * LIGHT_X + nzr * LIGHT_Z).coerceIn(0f, 1f)
        val shade = ((1f - (0.35f + 0.65f * light)) * 0.9f).coerceIn(0f, 1f)
        if (shade > 0.01f) {
            canvas.drawPath(path, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb((shade * 255).roundToInt(), 0, 0, 0)
            })
        }
    }

    private companion object {
        const val LIGHT_X = -0.35f
        const val LIGHT_Z = 0.937f
    }
}


/** Größe des Knopfs zum Umdrehen. */
private val TurnButtonSize = 46.dp

/** Runder Messingknopf mit zwei Pfeilen im Kreis: dreht das Buch um. */
@Composable
private fun TurnButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.bindery_turn)
    Canvas(
        modifier
            .size(TurnButtonSize)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Palette.BrassShine, Palette.BrassMid, Palette.BrassDark)), CircleShape)
            .border(1.dp, Palette.BrassDark, CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        val r = size.minDimension * 0.26f
        val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        val ink = Palette.OnBrass
        val box = androidx.compose.ui.geometry.Rect(center.x - r, center.y - r, center.x + r, center.y + r)
        drawArc(ink, startAngle = 200f, sweepAngle = 130f, useCenter = false, topLeft = box.topLeft, size = box.size, style = stroke)
        drawArc(ink, startAngle = 20f, sweepAngle = 130f, useCenter = false, topLeft = box.topLeft, size = box.size, style = stroke)
        // Pfeilspitzen am Ende der Bögen
        for (end in floatArrayOf(330f, 150f)) {
            val a = Math.toRadians(end.toDouble())
            val tip = Offset(center.x + r * cos(a).toFloat(), center.y + r * sin(a).toFloat())
            val along = Offset(-sin(a).toFloat(), cos(a).toFloat())
            val out = Offset(cos(a).toFloat(), sin(a).toFloat())
            val head = 5.dp.toPx()
            drawLine(ink, tip, tip - along * head + out * head * 0.7f, strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
            drawLine(ink, tip, tip - along * head - out * head * 0.7f, strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

// ------------------------------------------------------------------ Klemmbrett

/**
 * Klemmbrett mit dem Auftragszettel (#62), quer gelegt, damit es über das Buch passt: Vorgedrucktes
 * in Schreibmaschinenschrift, eingetragen wird von Hand. Es lehnt hinten an der Wand.
 */
@Composable
private fun OrderSlip(
    book: Book,
    title: String,
    onTitle: (String) -> Unit,
    firstName: String,
    onFirstName: (String) -> Unit,
    lastName: String,
    onLastName: (String) -> Unit,
    year: String,
    onYear: (String) -> Unit,
    yearValid: Boolean,
    modifier: Modifier = Modifier,
) {
    val typed = ClipboardTyped
    val hand = ClipboardHand
    // Auftragsnummer, damit der Zettel echt aussieht; sie bleibt für ein Buch immer gleich.
    val order = remember(book.uuid) { "%04d".format(Locale.ROOT, (book.uuid.hashCode() and 0x7FFFFFFF) % 10000) }
    Clipboard(modifier, clip = ClipEdge.START, fill = true) {
        Text(
            stringResource(R.string.bindery_order, order).uppercase(),
            style = typed.copy(fontSize = 11.sp, letterSpacing = 1.6.sp),
            maxLines = 1,
        )
        ClipField(
            label = stringResource(R.string.title_label),
            value = title,
            onValueChange = onTitle,
            typed = typed,
            hand = hand,
            lines = 2,
            isError = title.isBlank(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ClipField(stringResource(R.string.author_firstname), firstName, onFirstName, typed, hand, Modifier.weight(1f))
            ClipField(stringResource(R.string.author_lastname), lastName, onLastName, typed, hand, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ClipField(
                label = stringResource(R.string.publish_year),
                value = year,
                onValueChange = onYear,
                typed = typed,
                hand = hand,
                modifier = Modifier.weight(1f),
                isError = !yearValid,
                keyboardType = KeyboardType.Number,
            )
            // Die Seitenzahl steht fest, sie ist vorgedruckt.
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.bindery_pages).uppercase(), style = typed, maxLines = 1)
                Text(
                    if (book.pageCount > 0) book.pageCount.toString() else "–",
                    style = typed.copy(fontSize = 14.sp),
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
        }
        Text(
            stringResource(R.string.details_location, book.pdfLocation ?: book.fileName ?: "–"),
            style = typed.copy(fontSize = 9.sp, letterSpacing = 0.sp),
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
    }
}

/** Eintrag auf dem Zettel: vorgedruckte Beschriftung, darunter von Hand auf einer Linie. */
@Composable
private fun ClipField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    typed: TextStyle,
    hand: TextStyle,
    modifier: Modifier = Modifier,
    lines: Int = 1,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val rule = if (isError) ErrorInk else Color(0xFF7F8FB0)
    Column(modifier) {
        Text(
            label.uppercase(),
            style = typed,
            color = if (isError) ErrorInk else TypeInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = lines == 1,
            minLines = lines,
            maxLines = lines,
            textStyle = hand,
            cursorBrush = SolidColor(PenInk),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Linien wie auf einem Vordruck, eine pro Zeile
                    val step = hand.lineHeight.toPx()
                    for (i in 1..lines) {
                        val y = i * step - 3.dp.toPx()
                        drawLine(rule, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }
                .semantics { contentDescription = label },
        )
    }
}

// ------------------------------------------------------------------ Schublade

/** Wie weit die Schublade offen ist (0 = zu, 1 = ganz offen), mit eigenem Nachfedern. */
private class DrawerState {
    var value by mutableFloatStateOf(0f)
        private set
    private var settling: Job? = null

    fun drag(delta: Float) {
        settling?.cancel()
        value = (value + delta).coerceIn(0f, 1f)
    }

    fun settle(scope: CoroutineScope, target: Float) {
        settling?.cancel()
        settling = scope.launch {
            animate(value, target, animationSpec = tween(380, easing = FastOutSlowInEasing)) { v, _ -> value = v }
        }
    }
}

/** Höhe des Vorderbretts der Schublade. */
private val DrawerFront = 62.dp

/** Ab dieser Geschwindigkeit (dp/s) entscheidet ein Wischen, ob die Schublade auf- oder zugeht. */
private const val DRAWER_FLING = 600f

/**
 * Den Tisch nach oben schieben öffnet die Schublade, nach unten schließt sie; [range] Pixel sind
 * der ganze Weg. Ein kräftiger Schwung entscheidet, sonst die nähere Lage.
 */
@Composable
private fun Modifier.drawerDrag(state: DrawerState, range: Float): Modifier {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val drag = rememberDraggableState { delta -> if (range > 0f) state.drag(-delta / range) }
    return draggable(
        state = drag,
        orientation = Orientation.Vertical,
        onDragStopped = { velocity ->
            val fling = velocity / density.density
            val target = when {
                fling < -DRAWER_FLING -> 1f
                fling > DRAWER_FLING -> 0f
                else -> if (state.value >= 0.5f) 1f else 0f
            }
            state.settle(scope, target)
        },
    )
}

/**
 * Vorderbrett der Schublade mit Messingschild und Messinggriff, unten in der Zarge des Tischs.
 * Tippen oder den Tisch nach oben schieben öffnet die Schublade; die Kamera fährt mit, deshalb
 * bleibt das Brett dabei unten im Bild. [range]: so weit (Pixel) schiebt man für den ganzen Weg.
 */
@Composable
private fun DrawerFrontBoard(state: DrawerState, range: Float, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val dark = LocalDarkTheme.current
    val toggleLabel = stringResource(if (state.value > 0.5f) R.string.bindery_drawer_close else R.string.bindery_drawer_open)
    Box(
        modifier
            .fillMaxWidth()
            .woodBackground(dark)
            .navigationBarsPadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(DrawerFront)
                .drawBehind { drawDrawerFront(dark) }
                .drawerDrag(state, range)
                .clickable(role = Role.Button, onClickLabel = toggleLabel) {
                    state.settle(scope, if (state.value > 0.5f) 0f else 1f)
                }
                .semantics { contentDescription = toggleLabel },
        ) {
            BrassLabel(
                stringResource(R.string.bindery_drawer),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp),
            )
            Icon(
                if (state.value > 0.5f) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                contentDescription = null,
                tint = Palette.BrassLight,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 18.dp),
            )
        }
    }
}

/**
 * Innenraum der Schublade, mit grünem Filz ausgeschlagen. Er liegt fest über dem Vorderbrett;
 * zu sehen ist nur der Teil, der schon unter dem Tisch hervorgekommen ist ([shown] Pixel).
 */
@Composable
private fun DrawerInside(shown: () -> Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dark = LocalDarkTheme.current
    Box(modifier) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // Zugeschnitten auf den herausgezogenen Teil (Größe aus dem layout darunter)
                .clipToBounds()
                .drawWithContent {
                    drawContent()
                    // Der Tisch wirft seinen Schatten in die Schublade.
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent), endY = 26.dp.toPx()),
                        size = Size(size.width, 26.dp.toPx()),
                    )
                }
                .layout { measurable, constraints ->
                    // Volle Höhe messen, aber nur den herausgezogenen Teil zeigen und anfassbar machen.
                    val full = constraints.maxHeight
                    val visible = shown().coerceIn(0, full)
                    val placeable = measurable.measure(constraints.copy(minHeight = full, maxHeight = full))
                    layout(constraints.maxWidth, visible) { placeable.place(0, visible - full) }
                },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (dark) Color(0xFF15231B) else Color(0xFF253D30))
                    .drawBehind { drawDrawerInside(dark) },
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { content() }
            }
        }
    }
}

/** Filz, Seitenwände und die Innenseite des Vorderbretts der offenen Schublade. */
private fun DrawScope.drawDrawerInside(dark: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(Textures.grainBrush, alpha = 0.6f)
    // Seitenwände: vorn breiter, nach hinten schmaler
    val near = 12.dp.toPx()
    val far = 8.dp.toPx()
    val wall = if (dark) Palette.Wood else Palette.WoodLight
    for (left in listOf(true, false)) {
        val path = androidx.compose.ui.graphics.Path().apply {
            if (left) {
                moveTo(0f, 0f); lineTo(far, 0f); lineTo(near, h); lineTo(0f, h)
            } else {
                moveTo(w, 0f); lineTo(w - far, 0f); lineTo(w - near, h); lineTo(w, h)
            }
            close()
        }
        drawPath(path, wall)
        // Schatten der Wand auf dem Filz
        val x = if (left) near else w - near - 10.dp.toPx()
        drawRect(
            Brush.horizontalGradient(
                if (left) listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent) else listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f)),
                startX = x,
                endX = x + 10.dp.toPx(),
            ),
            topLeft = Offset(x, 0f),
            size = Size(10.dp.toPx(), h),
        )
    }
    // Innenseite des Vorderbretts, vorn am Rand
    val board = 10.dp.toPx()
    drawRect(wall, topLeft = Offset(0f, h - board), size = Size(w, board))
    drawRect(Color.White.copy(alpha = 0.12f), topLeft = Offset(0f, h - board), size = Size(w, 1.dp.toPx()))
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startY = h - board - 12.dp.toPx(), endY = h - board),
        topLeft = Offset(0f, h - board - 12.dp.toPx()),
        size = Size(w, 12.dp.toPx()),
    )
}

/** Kanten und Messinggriff des Vorderbretts. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDrawerFront(dark: Boolean) {
    val w = size.width
    val h = size.height
    // Oben fängt die Kante Licht, unten liegt sie im Schatten.
    drawRect(Color.White.copy(alpha = if (dark) 0.06f else 0.14f), size = Size(w, 2.dp.toPx()))
    drawRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(0f, h - 3.dp.toPx()), size = Size(w, 3.dp.toPx()))
    // Abgesetzte Füllung
    val inset = 7.dp.toPx()
    drawRoundRect(
        Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(inset, inset),
        size = Size(w - 2 * inset, h - 2 * inset),
        cornerRadius = CornerRadius(3.dp.toPx()),
        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()),
    )
    // Muschelgriff aus Messing in der Mitte
    val gw = 74.dp.toPx()
    val gh = 20.dp.toPx()
    val left = (w - gw) / 2f
    val top = (h - gh) / 2f
    drawRoundRect(Color.Black.copy(alpha = 0.4f), Offset(left + 1.dp.toPx(), top + 2.dp.toPx()), Size(gw, gh), CornerRadius(gh / 2f))
    drawRoundRect(
        Brush.verticalGradient(
            listOf(Palette.BrassShine, Palette.BrassMid, Palette.BrassDark),
            startY = top,
            endY = top + gh,
        ),
        Offset(left, top),
        Size(gw, gh),
        CornerRadius(gh / 2f),
    )
    val slot = 5.dp.toPx()
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFF1C1206), Color(0xFF4A3410)), startY = top + slot, endY = top + gh - slot),
        Offset(left + slot * 1.6f, top + slot),
        Size(gw - slot * 3.2f, gh - 2 * slot),
        CornerRadius((gh - 2 * slot) / 2f),
    )
    for (x in floatArrayOf(left - 5.dp.toPx(), left + gw + 5.dp.toPx())) {
        drawCircle(Palette.BrassDark, radius = 2.6.dp.toPx(), center = Offset(x, h / 2f))
        drawCircle(Palette.BrassLight, radius = 1.6.dp.toPx(), center = Offset(x - 0.4.dp.toPx(), h / 2f - 0.4.dp.toPx()))
    }
}

// ------------------------------------------------------------------ Möglichkeiten

@Composable
private fun BindingChoices(design: CoverDesign, picture: ImageBitmap?, onChange: (Binding) -> Unit, onShowBack: (Boolean) -> Unit) {
    val binding = design.binding
    // Die Muster in der Schublade zeigen das Leder wie bei Tageslicht, sonst sind die Farben
    // abends kaum zu unterscheiden. Das große Buch zeigt, wie es im Lampenlicht aussieht.
    val dark = false
    ChoiceRow(R.string.bindery_row_color) {
        BindingColor.entries.forEach { color ->
            Choice(selected = binding.color == color, label = stringResource(colorLabel(color)), onClick = {
                onShowBack(false)
                onChange(binding.copy(color = color))
            }) {
                val leather = Leather.of(color)
                Box(
                    Modifier
                        .size(46.dp)
                        .shadow(3.dp, CircleShape)
                        .background(
                            Brush.radialGradient(listOf(Color(leather.top(dark)), Color(leather.bottom(dark)))),
                            CircleShape,
                        ),
                )
            }
        }
    }
    ChoiceRow(R.string.bindery_row_size) {
        CoverSize.entries.forEach { size ->
            Choice(selected = binding.coverSize == size, label = stringResource(sizeLabel(size)), onClick = {
                onShowBack(false)
                onChange(binding.copy(coverSize = size))
            }) {
                SizeSketch(Leather.of(binding.color), size, dark)
            }
        }
    }
    ChoiceRow(R.string.bindery_row_cover_font) {
        BindingFont.entries.forEach { font ->
            Choice(selected = binding.coverFont == font, label = stringResource(BindingFonts.label(font)), onClick = {
                onShowBack(false)
                onChange(binding.copy(coverFont = font))
            }) {
                FontSample(font, onLeather = Leather.of(binding.color), dark = dark)
            }
        }
    }
    ChoiceRow(R.string.bindery_row_book_font) {
        BindingFont.entries.forEach { font ->
            Choice(selected = binding.bookFont == font, label = stringResource(BindingFonts.label(font)), onClick = {
                onChange(binding.copy(bookFont = font))
            }) {
                FontSample(font, onLeather = null, dark = LocalDarkTheme.current)
            }
        }
    }
    // Die Prägungen zeigt je ein kleines Abbild dieses Buchs, vorn mit seinem Titelbild im Rahmen.
    ChoiceRow(R.string.bindery_row_front) {
        FrontOrnament.entries.forEach { ornament ->
            Choice(selected = binding.front == ornament, label = stringResource(frontLabel(ornament)), sampleHeight = 86.dp, onClick = {
                onShowBack(false)
                onChange(binding.copy(front = ornament))
            }) {
                MiniBoard(design.copy(binding = binding.copy(front = ornament)), picture, back = false)
            }
        }
    }
    ChoiceRow(R.string.bindery_row_back) {
        BackOrnament.entries.forEach { ornament ->
            Choice(selected = binding.back == ornament, label = stringResource(backLabel(ornament)), sampleHeight = 86.dp, onClick = {
                onShowBack(true)
                onChange(binding.copy(back = ornament))
            }) {
                MiniBoard(design.copy(binding = binding.copy(back = ornament)), null, back = true)
            }
        }
    }
}

/** Ein Fach der Schublade: Beschriftung und daneben die Möglichkeiten zum Wischen. */
@Composable
private fun ChoiceRow(@StringRes label: Int, content: @Composable () -> Unit) {
    Column {
        Text(
            stringResource(label),
            style = EasyBooksType.plaqueSmall,
            color = Palette.BrassLight,
            modifier = Modifier.padding(start = 18.dp, bottom = 6.dp),
        )
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

/** Eine Möglichkeit: Muster und Name, die gewählte mit Messingrahmen. */
@Composable
private fun Choice(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    sampleHeight: Dp = 64.dp,
    sample: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    Column(
        Modifier
            .widthIn(min = 92.dp)
            .background(if (selected) Palette.BrassLight.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.18f), shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) Palette.BrassLight else Color.Black.copy(alpha = 0.35f), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(sampleHeight), contentAlignment = Alignment.Center) { sample() }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Palette.BrassShine else Palette.OnWood.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Skizze eines Deckels mit Titelbild in der Größe [size]. */
@Composable
private fun SizeSketch(leather: Leather, size: CoverSize, dark: Boolean) {
    Canvas(Modifier.size(44.dp, 62.dp)) {
        drawRoundRect(Color(leather.top(dark)), cornerRadius = CornerRadius(2.dp.toPx()))
        val share = when (size) {
            CoverSize.SMALL -> 0.5f
            CoverSize.MEDIUM -> 0.66f
            CoverSize.LARGE -> 0.86f
        }
        val pw = this.size.width * share
        val ph = pw * 1.35f
        val left = (this.size.width - pw) / 2f
        val top = this.size.height * 0.56f - ph / 2f
        drawRect(Palette.BrassLight, Offset(left - 1.5f, top - 1.5f), Size(pw + 3f, ph + 3f))
        drawRect(Color(0xFFD9C7A0), Offset(left, top), Size(pw, ph))
        drawRect(Color(0xFF8A9AA8), Offset(left, top + ph * 0.45f), Size(pw, ph * 0.55f))
    }
}

/** "Aa" in der Schrift [font]: auf Leder in Gold (Deckel) oder auf Papier in Tinte (Buch). */
@Composable
private fun FontSample(font: BindingFont, onLeather: Leather?, dark: Boolean) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        Modifier
            .size(54.dp, 58.dp)
            .shadow(2.dp, shape)
            .then(
                if (onLeather != null) {
                    Modifier.background(Brush.verticalGradient(listOf(Color(onLeather.top(dark)), Color(onLeather.bottom(dark)))), shape)
                } else {
                    Modifier.parchmentBackground(dark)
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Aa",
            fontFamily = BindingFonts.family(font),
            fontSize = (24 * BindingFonts.scale(font)).sp,
            color = if (onLeather != null) Palette.BrassShine else if (dark) Palette.NightText else Palette.Ink,
            maxLines = 1,
        )
    }
}

/** Kleiner Deckel mit der Prägung aus [design]: vorn mit Titelbild ([picture]) und Titel, oder hinten. */
@Composable
private fun MiniBoard(design: CoverDesign, picture: ImageBitmap?, back: Boolean) {
    val dark = false
    val density = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    val image by produceState<ImageBitmap?>(null, design, picture, back, size, dark) {
        if (size.width > 0) {
            value = withContext(Dispatchers.Default) {
                // Feinere Linien als auf dem großen Buch, sonst wirkt der kleine Deckel grob.
                val unit = density * 0.45f
                if (back) HardCover.back(size.width, size.height, dark, unit, design)
                else HardCover.front(picture, size.width, size.height, dark, unit, design)
            }
        }
    }
    Canvas(
        Modifier
            .size(58.dp, 82.dp)
            .onSizeChanged { size = it }
            .shadow(2.dp, RoundedCornerShape(2.dp)),
    ) {
        val current = image
        if (current == null) drawRect(Color(design.leather.top(dark)))
        else drawImage(current, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
    }
}

@StringRes
private fun colorLabel(color: BindingColor) = when (color) {
    BindingColor.GREEN -> R.string.color_green
    BindingColor.BORDEAUX -> R.string.color_bordeaux
    BindingColor.MAHOGANY -> R.string.color_mahogany
    BindingColor.NAVY -> R.string.color_navy
    BindingColor.BLACK -> R.string.color_black
    BindingColor.COGNAC -> R.string.color_cognac
}

@StringRes
private fun sizeLabel(size: CoverSize) = when (size) {
    CoverSize.SMALL -> R.string.size_small
    CoverSize.MEDIUM -> R.string.size_medium
    CoverSize.LARGE -> R.string.size_large
}

@StringRes
private fun frontLabel(ornament: FrontOrnament) = when (ornament) {
    FrontOrnament.FILLET -> R.string.front_fillet
    FrontOrnament.DOUBLE -> R.string.front_double
    FrontOrnament.CORNERS -> R.string.front_corners
    FrontOrnament.BEADS -> R.string.front_beads
    FrontOrnament.BRASS -> R.string.front_brass
    FrontOrnament.SCROLLS -> R.string.front_scrolls
}

@StringRes
private fun backLabel(ornament: BackOrnament) = when (ornament) {
    BackOrnament.LOZENGE -> R.string.back_lozenge
    BackOrnament.BLIND -> R.string.back_blind
    BackOrnament.CREST -> R.string.back_crest
}

/** Der Einband übersteht das Neuerstellen der Activity (z. B. beim Wechsel des Designs). */
private val BindingSaver = Saver<Binding, String>(
    save = { listOf(it.color, it.coverSize, it.coverFont, it.bookFont, it.front, it.back).joinToString(",") { e -> e.name } },
    restore = { saved ->
        val parts = saved.split(",")
        Binding(
            color = enumOr(parts.getOrNull(0), Binding.CLASSIC.color),
            coverSize = enumOr(parts.getOrNull(1), Binding.CLASSIC.coverSize),
            coverFont = enumOr(parts.getOrNull(2), Binding.CLASSIC.coverFont),
            bookFont = enumOr(parts.getOrNull(3), Binding.CLASSIC.bookFont),
            front = enumOr(parts.getOrNull(4), Binding.CLASSIC.front),
            back = enumOr(parts.getOrNull(5), Binding.CLASSIC.back),
        )
    },
)
