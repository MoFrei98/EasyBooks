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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import com.example.easybooks.ui.theme.EasyBooksType
import com.example.easybooks.ui.theme.LeatherTopBar
import com.example.easybooks.ui.theme.LocalDarkTheme
import com.example.easybooks.ui.theme.Palette
import com.example.easybooks.ui.theme.Textures
import com.example.easybooks.ui.theme.brassCorners
import com.example.easybooks.ui.theme.doubleFrame
import com.example.easybooks.ui.theme.inBookFont
import com.example.easybooks.ui.theme.parchmentBackground
import com.example.easybooks.ui.theme.woodBackground
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Titel, Autor und Jahr, wie sie auf der Karteikarte stehen. */
internal data class BookDetails(val title: String, val firstName: String?, val lastName: String?, val year: Int?)

/**
 * Werktisch des Buchbinders: oben groß das Buch zum Umdrehen, darunter die Karteikarte mit den
 * Angaben, unten die Schublade mit dem Einband, die beim Herausziehen die Karte verdeckt. Alles
 * wirkt sofort auf das Buch; gespeichert wird, sobald man die Buchbinderei verlässt ([onSave]
 * bekommt nur, was sich geändert hat).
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
            BinderyBackdrop(bench)
            if (book != null) Workbench(book, coverFile, bench, onSave)
        }
    }
}

/**
 * Wo was auf dem Werktisch liegt: das Buch so groß wie möglich oben in der Mitte, darunter Platz
 * für die Karte, ganz unten die Schublade.
 */
private data class Bench(val width: Dp, val height: Dp, val bookTop: Dp, val bookWidth: Dp, val bookHeight: Dp, val navigation: Dp) {
    val bookLeft: Dp get() = (width - bookWidth) / 2
    val bookBottom: Dp get() = bookTop + bookHeight
    val cardTop: Dp get() = bookBottom + CARD_GAP

    /** Höchstens so tief geht die offene Schublade auf, damit das Buch zu sehen bleibt. */
    val drawerInside: Dp get() = (height - navigation - DrawerFront - bookBottom - 10.dp).coerceAtLeast(height * 0.3f)

    companion object {
        private val CARD_GAP = 18.dp

        /** So viel Platz braucht die Karte mit den Angaben mindestens. */
        private val CARD_HEIGHT = 250.dp

        fun of(width: Dp, height: Dp, top: Dp, navigation: Dp): Bench {
            val bookTop = top + 16.dp
            val room = height - navigation - DrawerFront - 14.dp - CARD_HEIGHT - CARD_GAP - bookTop
            val bookHeight = minOf(width * 0.7f / BOARD_RATIO, room).coerceAtLeast(220.dp)
            return Bench(width, height, bookTop, bookHeight * BOARD_RATIO, bookHeight, navigation)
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
    val imeVisible = WindowInsets.isImeVisible

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(top = bench.bookTop, bottom = DrawerFront + 24.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(bench.bookHeight)) {
                BookOnBench(
                    design = design,
                    picture = picture,
                    pageCount = book.pageCount,
                    back = back,
                    onBackChange = { back = it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(bench.bookWidth, bench.bookHeight),
                )
                // Rechts neben dem Buch, auf dem Tisch
                TurnButton(
                    onClick = { back = !back },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = bench.bookLeft + bench.bookWidth + (bench.bookLeft - TurnButtonSize) / 2),
                )
            }
            Spacer(Modifier.height(bench.cardTop - bench.bookBottom))
            IndexCard(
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
                bookFont = binding.bookFont,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
        // Mit offener Tastatur bleibt die Schublade zu und verschwindet, damit die Karte Platz hat.
        if (!imeVisible) {
            // Offen reicht die Schublade bis knapp unter das Buch, damit man es beim Wählen sieht.
            Drawer(
                state = drawer,
                maxInside = bench.drawerInside,
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                BindingChoices(design, picture, onChange = { binding = it }, onShowBack = { back = it })
            }
        }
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

// ------------------------------------------------------------------ Karteikarte

@Composable
private fun IndexCard(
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
    bookFont: BindingFont,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDarkTheme.current
    val line = if (dark) Palette.Brass else Palette.Saddle
    Column(
        modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(1.dp), clip = false)
            .brassCorners(12.dp, overhang = 2.dp)
            .parchmentBackground(dark)
            .doubleFrame(line, outer = 3.dp, inner = 6.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.bindery_card),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        LedgerField(
            label = stringResource(R.string.title_label),
            value = title,
            onValueChange = onTitle,
            isError = title.isBlank(),
            maxLines = 2,
            // Der Titel steht schon in der Schrift, die das Buch in der App bekommt.
            textStyle = MaterialTheme.typography.titleSmall.inBookFont(bookFont),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LedgerField(stringResource(R.string.author_firstname), firstName, onFirstName, modifier = Modifier.weight(1f))
            LedgerField(stringResource(R.string.author_lastname), lastName, onLastName, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LedgerField(
                label = stringResource(R.string.publish_year),
                value = year,
                onValueChange = onYear,
                isError = !yearValid,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
            // Nur zur Info, nicht bearbeitbar.
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.bindery_pages),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (book.pageCount > 0) book.pageCount.toString() else "–",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Text(
            stringResource(R.string.details_location, book.pdfLocation ?: book.fileName ?: "–"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Eingabe wie auf einer Karteikarte: kleine Beschriftung, darunter Tinte auf einer Linie. */
@Composable
private fun LedgerField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    maxLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val rule = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isError) rule else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = maxLines == 1,
            maxLines = maxLines,
            textStyle = textStyle.copy(color = ink),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .drawBehind {
                    val y = size.height + 2.dp.toPx()
                    drawLine(rule, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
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
 * Schublade unter dem Werktisch: Vorn das Brett mit dem Messinggriff, das immer zu sehen ist.
 * Hochziehen oder Tippen öffnet sie; darin liegen die Möglichkeiten für den Einband.
 */
@Composable
private fun Drawer(state: DrawerState, maxInside: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val dark = LocalDarkTheme.current
    val density = LocalDensity.current
    var inside by remember { mutableIntStateOf(0) }
    val drag = rememberDraggableState { delta -> if (inside > 0) state.drag(-delta / inside) }
    val toggleLabel = stringResource(if (state.value > 0.5f) R.string.bindery_drawer_close else R.string.bindery_drawer_open)
    Column(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // Was von der Schublade noch unter dem Tisch steckt, bleibt unsichtbar; der Schatten
            // über dem Vorderbrett darf aber stehen bleiben.
            .drawWithContent {
                clipRect(top = -size.height, bottom = size.height) { this@drawWithContent.drawContent() }
            }
            .offset { IntOffset(0, ((1f - state.value) * inside).roundToInt()) },
    ) {
        // Vorderbrett mit Griff
        Box(
            Modifier
                .fillMaxWidth()
                .height(DrawerFront)
                .shadow(12.dp, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp), clip = false)
                .woodBackground(dark)
                .drawBehind { drawDrawerFront(dark) }
                .draggable(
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
                .clickable(role = Role.Button, onClickLabel = toggleLabel) {
                    state.settle(scope, if (state.value > 0.5f) 0f else 1f)
                }
                .semantics { contentDescription = toggleLabel },
        ) {
            Text(
                stringResource(R.string.bindery_drawer),
                style = EasyBooksType.plaqueSmall,
                color = Palette.BrassLight,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp),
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
        // Innenraum: dunkles Holz, Fächer mit den Möglichkeiten
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxInside)
                .onSizeChanged { inside = it.height }
                .background(if (dark) Color(0xFF1A0F09) else Color(0xFF3A2114))
                .drawBehind {
                    // Schatten unter dem Vorderbrett
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), endY = 18.dp.toPx()),
                    )
                },
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content() }
        }
    }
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
