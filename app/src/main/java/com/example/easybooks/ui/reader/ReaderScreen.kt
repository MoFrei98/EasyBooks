package com.example.easybooks.ui.reader

import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.easybooks.R
import com.example.easybooks.data.AppSettings
import com.example.easybooks.data.LAMP_STANDARD
import com.example.easybooks.data.PageTurn
import com.example.easybooks.data.ReadingView
import com.example.easybooks.data.ZoomMode
import com.example.easybooks.reflow.ReflowFrame
import com.example.easybooks.ui.BookFlight
import com.example.easybooks.ui.LocalBookFlight
import com.example.easybooks.ui.settings.ThemeToggleButton
import com.example.easybooks.ui.theme.BookPlace
import com.example.easybooks.ui.theme.BrassRule
import com.example.easybooks.ui.theme.LeatherTopBar
import com.example.easybooks.ui.theme.LocalDarkTheme
import com.example.easybooks.ui.theme.Palette
import com.example.easybooks.ui.theme.Plaque
import com.example.easybooks.ui.theme.PlaqueStyle
import com.example.easybooks.ui.theme.brassSliderColors
import com.example.easybooks.ui.theme.drawLampLight
import com.example.easybooks.ui.theme.inBookFont
import com.example.easybooks.ui.theme.lampShade
import com.example.easybooks.ui.theme.lightOnScreen
import com.example.easybooks.ui.theme.leatherBackground
import com.example.easybooks.ui.theme.readerDesk
import com.example.easybooks.ui.theme.rememberCandleTime
import com.example.easybooks.ui.theme.rememberDesk
import com.example.easybooks.ui.theme.rememberReducedMotion
import com.example.easybooks.ui.theme.woodBackground
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun ReaderScreen(
    bookId: String,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenBindery: () -> Unit,
    onToggleDark: () -> Unit,
    onLampLight: (Float) -> Unit,
) {
    val vm: ReaderViewModel = viewModel(factory = ReaderViewModel.factory(bookId))
    val state by vm.state.collectAsStateWithLifecycle()
    LightNavigationIcons()

    Box(
        Modifier
            .fillMaxSize()
            // Die Seiten liegen auf einem Lesetisch aus Holz.
            .woodBackground(LocalDarkTheme.current)
    ) {
        when (val s = state) {
            // Fliegt das Buch gerade aus dem Regal herein, braucht es keinen Ladekreis.
            ReaderState.Loading -> if (LocalBookFlight.current?.arriving(bookId) != true) {
                CircularProgressIndicator(color = Palette.BrassLight, modifier = Modifier.align(Alignment.Center))
            }
            is ReaderState.Failed -> ReaderError(
                state = s,
                onBack = onBack,
                onRemove = {
                    vm.removeBook()
                    onBack()
                },
                modifier = Modifier.align(Alignment.Center),
            )
            is ReaderState.Ready -> CompositionLocalProvider(
                LocalReaderBook provides bookId,
                // Deckel, Prägung und Titelschrift wie beim Buchbinder gewählt (issue #58).
                LocalCoverDesign provides rememberCoverDesign(s.binding, s.title, s.author),
            ) {
                Reader(vm, s, settings, onBack, onOpenBindery, onToggleDark, onLampLight)
            }
        }
    }
}

@Composable
private fun Reader(
    vm: ReaderViewModel,
    ready: ReaderState.Ready,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenBindery: () -> Unit,
    onToggleDark: () -> Unit,
    onLampLight: (Float) -> Unit,
) {
    // Die Einstellungen gibt es nur in der Bibliothek, beim Lesen stören sie nicht.
    val actions: @Composable RowScope.() -> Unit = {
        // Zum Buchbinder: Einband und Angaben dieses Buchs ändern
        IconButton(onClick = onOpenBindery) {
            Icon(painterResource(R.drawable.ic_book_pencil), contentDescription = stringResource(R.string.edit_details))
        }
        ThemeToggleButton(onToggle = onToggleDark, sound = settings.pageTurnSound)
    }
    if (settings.pageSize == ZoomMode.CLOSE) {
        ReflowReader(vm, ready, settings, onBack, onLampLight, actions)
    } else {
        // Startseite nur beim Betreten festlegen, nicht bei jedem Umblättern neu.
        val initialPage = remember { vm.position.page }
        // Ist die erste Seite ein Bild, ist sie im alten Buch der feste Deckel. Davon hängt ab, ob eine
        // Seite links oder rechts liegt; deshalb erst blättern, wenn das feststeht.
        val coverFirst = produceState<Boolean?>(null, vm) { value = vm.isImagePage(0) }.value
            ?: if (settings.spread) return else false
        PagedReader(
            title = ready.title,
            settings = settings,
            coverFirst = coverFirst,
            initialPage = initialPage,
            pageCount = ready.pageCount,
            shownCount = ready.pageCount,
            estimated = false,
            onSettled = vm::onPageSettled,
            onBack = onBack,
            onLampLight = onLampLight,
            actions = actions,
        ) { page, pageOffset, grabRootY, onTap ->
            PageView(
                vm = vm,
                page = page,
                pageCount = ready.pageCount,
                zoom = settings.pageSize,
                pageTurn = settings.pageTurn,
                spread = settings.spread,
                coverFirst = coverFirst,
                // Im Dark Mode werden die Seiten immer abgedunkelt.
                darkPages = LocalDarkTheme.current,
                pageOffset = pageOffset,
                grabRootY = grabRootY,
                onTap = onTap,
                backCover = page >= ready.pageCount,
            )
        }
    }
}

/**
 * Schriftgröße "Groß": Der Text wird neu umbrochen. Beim ersten Öffnen eines Buchs wird es
 * dafür vorbereitet, bis die Lesestelle erreicht ist; der Rest folgt beim Lesen.
 */
@Composable
private fun ReflowReader(
    vm: ReaderViewModel,
    ready: ReaderState.Ready,
    settings: AppSettings,
    onBack: () -> Unit,
    onLampLight: (Float) -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val cutout = WindowInsets.displayCutout.asPaddingValues()
        // Im aufgeschlagenen Buch braucht es außen, oben und unten Platz für Einband und Buchblock.
        val book = settings.spread
        val params = with(density) {
            val width = maxWidth - cutout.calculateLeftPadding(direction) -
                cutout.calculateRightPadding(direction) - (if (book) BookOuterMargin else PageHPaddingClose * 2)
            val height = maxHeight - cutout.calculateTopPadding() - cutout.calculateBottomPadding() -
                (if (book) BookVerticalMargin else ReflowVPadding) * 2
            ReflowParams(
                frame = ReflowFrame(
                    width = width.roundToPx(),
                    height = height.roundToPx(),
                    marginX = ReflowMarginX.roundToPx(),
                    marginTop = ReflowMarginTop.roundToPx(),
                    marginBottom = ReflowMarginBottom.roundToPx(),
                ),
                targetXHeight = LargeTextXHeight.toPx(),
            )
        }
        LaunchedEffect(params) { vm.startReflow(params) }
        val layout by vm.reflowLayout.collectAsStateWithLifecycle()
        val current = layout?.takeIf { it.params == params }
        val initialPage = current?.let { vm.reflowIndexOfPosition(it) }

        if (current == null || initialPage == null) {
            val progress by vm.reflowProgress.collectAsStateWithLifecycle()
            ReflowPreparing(progress, ready.title, onBack, actions)
            return@BoxWithConstraints
        }
        // Neue Bildschirmgröße = neue Seiten: Pager mit der Lesestelle neu beginnen.
        key(params) {
            val start = remember { initialPage }
            PagedReader(
                title = ready.title,
                settings = settings,
                coverFirst = current.pages.firstOrNull()?.imageOnly == true,
                initialPage = start,
                pageCount = current.pages.size,
                shownCount = current.estimatedCount,
                estimated = !current.complete,
                onSettled = { vm.onReflowPageSettled(current, it) },
                onBack = onBack,
                onLampLight = onLampLight,
                actions = actions,
            ) { index, pageOffset, grabRootY, onTap ->
                ReflowPageView(
                    vm = vm,
                    layout = current,
                    index = index,
                    pageTurn = settings.pageTurn,
                    spread = settings.spread,
                    darkPages = LocalDarkTheme.current,
                    pageOffset = pageOffset,
                    grabRootY = grabRootY,
                    onTap = onTap,
                    backCover = index >= current.pages.size,
                )
            }
        }
    }
}

@Composable
private fun ReflowPreparing(
    progress: Float,
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                progress = { progress.coerceIn(0.02f, 1f) },
                color = Palette.BrassLight,
                trackColor = Palette.BrassLight.copy(alpha = 0.2f),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.reflow_preparing, (progress * 100).roundToInt()),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = Palette.OnWood,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.reflow_preparing_hint),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = Palette.BrassLight.copy(alpha = 0.8f),
            )
        }
        ReaderTopBar(title = title, onBack = onBack, actions = actions)
    }
}

/**
 * Pager mit Leisten, Blätter-Zonen und Geräusch, für beide Darstellungen.
 *
 * @param pageCount Seiten, zu denen man blättern kann (wächst bei "Groß" während der Vorbereitung)
 * @param shownCount Angezeigte Seitenzahl, bei [estimated] geschätzt
 *
 * Im aufgeschlagenen Buch folgt nach der letzten Seite die Innenseite des hinteren Deckels
 * (Index [pageCount]). Bleibt man dort, klappt der Deckel zu, man sieht das Buch von hinten; nach
 * einer Pause wird es kleiner, verschwindet, und es geht zurück in die Bibliothek (issue #50).
 * Ein angefangenes Buch liegt beim Öffnen zuerst geschlossen da und schlägt sich dann an der
 * Lesestelle auf.
 */
@Composable
private fun PagedReader(
    title: String,
    settings: AppSettings,
    coverFirst: Boolean,
    initialPage: Int,
    pageCount: Int,
    shownCount: Int,
    estimated: Boolean,
    onSettled: (Int) -> Unit,
    onBack: () -> Unit,
    onLampLight: (Float) -> Unit,
    actions: @Composable RowScope.() -> Unit,
    pageContent: @Composable (
        page: Int,
        pageOffset: () -> Float,
        grabRootY: () -> Float,
        onTap: (x: Float, width: Float) -> Unit,
    ) -> Unit,
) {
    val spread = settings.spread
    // Hinterer Deckel erst, wenn das Buch ganz umbrochen ist; vorher wächst es noch.
    val backCover = if (spread && !estimated && pageCount > 1) pageCount else -1
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, max(0, pageCount - 1))) {
        if (backCover >= 0) pageCount + 1 else pageCount
    }
    val scope = rememberCoroutineScope()
    // Ein frisch geöffnetes Buch liegt ohne Leisten da; Tippen in die Mitte holt sie (issue #56).
    var barsVisible by rememberSaveable { mutableStateOf(false) }
    val currentOnSettled by rememberUpdatedState(onSettled)
    val lastPage by rememberUpdatedState(pageCount - 1)

    // Fortschritt speichern und die Leisten beim Weiterblättern ausblenden.
    LaunchedEffect(pagerState) {
        var firstPage = true
        snapshotFlow { pagerState.settledPage }.collect { page ->
            // Der hintere Deckel zählt als letzte Seite: Das Buch ist gelesen.
            currentOnSettled(min(page, lastPage))
            if (!firstPage) barsVisible = false
            firstPage = false
        }
    }

    ImmersiveMode(enabled = !barsVisible)

    val bookPages = settings.pageTurn == PageTurn.CURL
    val context = LocalContext.current
    val sound = remember(settings.pageTurnSound) {
        if (settings.pageTurnSound) PageTurnSound(context.applicationContext) else null
    }
    DisposableEffect(sound) { onDispose { sound?.close() } }

    // Die gezeichneten Seiten; beim Umblättern steht die nächste auf der Rückseite des Blatts.
    val faces = remember { BookFaces() }
    // Der Lesetisch ist gemalt: Das geschlossene Buch soll gleich auf ihm liegen.
    var deskReady by remember { mutableStateOf(false) }

    // Am Ende legt man den hinteren Deckel wie ein Blatt mit dem Finger um (issue #56). Ist er zu,
    // eine Pause, dann wird das Buch kleiner und es geht zurück in die Bibliothek.
    val shut = remember(scope) { BackShut(scope) }
    val closing = remember { Animatable(0f) }
    val currentOnBack by rememberUpdatedState(onBack)
    val shutState = remember { { shut.value } }
    // Ein angefangenes Buch liegt zuerst geschlossen da und schlägt sich dann an der Lesestelle auf.
    // Mit „Animationen entfernen“ liegt es gleich offen da.
    val reducedMotion = rememberReducedMotion()
    val startPage = remember { pagerState.currentPage }
    var opening by rememberSaveable { mutableStateOf(spread && startPage > 0 && !reducedMotion) }
    // Kommt das Buch gerade aus dem Regal geflogen (siehe [BookFlight]), zeigt es sich erst nach der Landung.
    val flight = LocalBookFlight.current
    val bookId = LocalReaderBook.current
    val darkTheme = LocalDarkTheme.current
    val landing = remember { BookLanding() }
    val arriving = remember { flight != null && bookId != null && flight.arriving(bookId) }
    val appear = remember { Animatable(if (opening || arriving) 0f else 1f) }
    // Zurück ins Regal geflogen: Auf dem Tisch liegt nichts mehr.
    var flownAway by remember { mutableStateOf(false) }
    // Zurück in die Bibliothek: Das Buch klappt auf den Vorderdeckel zu (beim Öffnen umgekehrt).
    val front = remember { Animatable(if (opening) 1f else 0f) }

    /** So klappt das Buch auf Seite [current] zu: die linke Hälfte samt Deckel über die rechte. */
    fun frontCloseAt(current: Int): FrontClose {
        val before = current - 1
        return when {
            pageSide(current, spread = true, coverFirst) == PageSide.LEFT ->
                FrontClose(left = current, right = if (current + 1 < pagerState.pageCount) current + 1 else -1) { front.value }
            before >= 0 && pageSide(before, spread = true, coverFirst) == PageSide.LEFT ->
                FrontClose(left = before, right = current) { front.value }
            else -> FrontClose(left = -1, right = current) { front.value }
        }
    }
    var frontClose by remember { mutableStateOf(if (opening) frontCloseAt(startPage) else null) }
    var frontFromLeft by remember {
        mutableStateOf(opening && pageSide(startPage, spread = true, coverFirst) == PageSide.LEFT)
    }
    // Aufschlagen: warten, bis Deckel und Seite darunter gezeichnet sind, das geschlossene Buch
    // zeigen, kurz innehalten, dann klappt die linke Hälfte samt Deckel auf.
    LaunchedEffect(Unit) {
        if (!opening && !arriving) return@LaunchedEffect
        val close = frontClose
        if (arriving && flight != null) {
            // Landeplatz: das zugeklappte Buch oder gleich die erste Seite (bzw. der Deckel).
            val kind = when {
                coverFirst -> BookFlight.Landing.COVER
                opening -> BookFlight.Landing.BOARD
                else -> BookFlight.Landing.PAGE
            }
            flight.landAt(
                kind,
                rect = { landing.rect(closedFront = opening) },
                image = { landing.image(closedFront = opening) },
            )
        }
        withTimeoutOrNull(OPEN_WAIT_MS) {
            snapshotFlow {
                deskReady && if (close != null) {
                    close.ready && (close.right < 0 || faces[close.right] != null)
                } else {
                    landing.firstDrawn
                }
            }.first { it }
        }
        if (arriving && flight != null && bookId != null) {
            // Unter dem gelandeten Buch liegt jetzt das echte; das fliegende blendet aus.
            snapshotFlow { flight.landed || !flight.arriving(bookId) }.first { it }
            appear.snapTo(1f)
            flight.release()
        } else {
            appear.animateTo(1f, tween(OPEN_APPEAR_MS))
        }
        if (!opening) return@LaunchedEffect
        delay(OPEN_PAUSE_MS)
        sound?.playCover()
        front.animateTo(0f, tween(FRONT_OPEN_MS, easing = FastOutSlowInEasing))
        frontClose = null
        opening = false
    }
    // Blick beim Zuklappen: Am Ende schwenkt er mit dem hinteren Deckel nach links. Auf den
    // Vorderdeckel schwenkt er von einer linken Seite nach rechts, von einer rechten kurz nach links.
    val camera = remember {
        {
            val f = front.value
            shut.value + if (f <= 0f) 0f else if (frontFromLeft) -f else coverGlance(1f - f)
        }
    }
    /**
     * Das Buch am Ende zuklappen: Der hintere Deckel legt sich (weiter) über die Seiten, eine Pause,
     * dann wird es kleiner und es geht zurück in die Bibliothek. [sounded]: Das Geräusch kam schon.
     */
    fun shutBook(sounded: Boolean = false) {
        if (shut.committed) return
        shut.committed = true
        barsVisible = false
        if (reducedMotion) {
            currentOnBack()
            return
        }
        if (!sounded) sound?.playCover()
        scope.launch {
            val rest = (END_SHUT_MS * (1f - shut.value)).roundToInt().coerceAtLeast(END_SHUT_MIN_MS)
            shut.settleTo(1f, rest).join()
            delay(END_PAUSE_MS)
            closing.animateTo(1f, tween(END_CLOSE_MS, easing = FastOutSlowInEasing))
            currentOnBack()
        }
    }
    // Mit eingeschaltetem Geräusch regeln die Lautstärketasten im Reader die Medienlautstärke,
    // auch wenn gerade nichts zu hören ist.
    val activity = LocalActivity.current
    DisposableEffect(activity, sound != null) {
        val previous = activity?.volumeControlStream
        if (sound != null) activity?.volumeControlStream = AudioManager.STREAM_MUSIC
        onDispose { if (activity != null && previous != null) activity.volumeControlStream = previous }
    }

    // Seite, für die das Geräusch zuletzt gespielt wurde (verhindert doppeltes Rascheln).
    val soundedPage = remember { IntArray(1) { -1 } }
    LaunchedEffect(pagerState, sound, bookPages, spread, coverFirst) {
        if (sound == null) return@LaunchedEffect
        snapshotFlow { pagerState.currentPage to pagerState.settledPage }.collect { (current, settled) ->
            when {
                current == settled -> soundedPage[0] = settled
                // Beim Wischen kippt die Seite über die Mitte: jetzt raschelt es.
                abs(current - settled) == 1 && current != soundedPage[0] -> {
                    soundedPage[0] = current
                    // Von der linken zur rechten Seite gehen nur die Augen weiter: kein Rascheln.
                    val transition = min(current, settled)
                    when {
                        spread && coverFirst && transition == 0 -> sound.playCover()
                        curlsAfter(transition, spread, coverFirst) -> sound.play(bookPages)
                    }
                }
            }
        }
    }

    /**
     * Zurück in die Bibliothek. Im aufgeschlagenen Buch klappt es dabei zu, auf den Vorderdeckel,
     * wird kleiner und verschwindet wie am Ende des Buchs.
     */
    fun closeBook() {
        // Geht man zurück, während sich das Buch noch öffnet, gleich zurück in die Bibliothek.
        if (opening || appear.value < 1f) {
            if (bookId != null && flight?.arriving(bookId) == true) flight.abort()
            currentOnBack()
            return
        }
        if (frontClose != null || closing.isRunning || shut.committed) return
        val current = pagerState.currentPage
        // Mit „Animationen entfernen“ klappt nichts zu, es geht gleich zurück.
        if (!spread || reducedMotion) {
            currentOnBack()
            return
        }
        // Auf dem hinteren Deckel klappt das Buch zu wie am Ende.
        if (current == backCover) {
            shutBook()
            return
        }
        barsVisible = false
        // Bei geschlossenem Buch (nur der Deckel) gibt es nichts zuzuklappen.
        val closed = coverFirst && current == 0
        if (!closed) {
            frontFromLeft = pageSide(current, spread = true, coverFirst) == PageSide.LEFT
            frontClose = frontCloseAt(current)
        }
        scope.launch {
            if (!closed) {
                sound?.playCover()
                front.animateTo(1f, tween(FRONT_CLOSE_MS, easing = FastOutSlowInEasing))
                delay(FRONT_PAUSE_MS)
            }
            // Das zugeklappte Buch fliegt zurück an seinen Platz im Regal (siehe [BookFlight]).
            val from = landing.rect(closedFront = !closed)
            val kind = if (coverFirst) BookFlight.Landing.COVER else BookFlight.Landing.BOARD
            val image = landing.image(closedFront = !closed)
            if (from != null && bookId != null && !reducedMotion && flight?.flyBack(bookId, from, kind, darkTheme, image) == true) {
                flownAway = true
            } else {
                closing.animateTo(1f, tween(END_CLOSE_MS, easing = FastOutSlowInEasing))
            }
            currentOnBack()
        }
    }
    BackHandler(enabled = spread) { closeBook() }

    /**
     * Umblättern per Tippen auf den Rand: langsam genug, dass man die Animation sieht.
     * Schnelles Mehrfach-Tippen zählt vom Ziel der laufenden Animation weiter.
     */
    fun turnBy(delta: Int) {
        val base = if (pagerState.isScrollInProgress) pagerState.targetPage else pagerState.currentPage
        // Auf dem hinteren Deckel klappt Weiterblättern das Buch zu.
        if (delta > 0 && base == backCover) {
            if (!pagerState.isScrollInProgress) shutBook()
            return
        }
        val target = (base + delta).coerceIn(0, pagerState.pageCount - 1)
        if (target == base) return
        soundedPage[0] = target
        // Bei Doppelseiten wird nur nach einer rechten Seite umgeblättert, sonst gleiten die Seiten.
        val turnsLeaf = bookPages && curlsAfter(min(base, target), spread, coverFirst)
        // Der feste Buchdeckel klappt langsamer auf und klingt anders.
        val opensCover = spread && coverFirst && min(base, target) == 0
        when {
            opensCover -> sound?.playCover()
            !spread || turnsLeaf -> sound?.play(bookPages)
        }
        scope.launch {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = tween(
                    durationMillis = when {
                        opensCover -> TAP_TURN_COVER_MS
                        turnsLeaf -> TAP_TURN_BOOK_MS
                        else -> TAP_TURN_SLIDE_MS
                    },
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    val dark = LocalDarkTheme.current
    var area by remember { mutableStateOf(IntSize.Zero) }
    // Über den hinteren Deckel hinaus nach links gewischt: Er hebt sich, folgt dem Finger und klappt
    // beim Loslassen zu oder fällt zurück, wie jedes andere Blatt (issue #56).
    val flingVelocity = with(LocalDensity.current) { SHUT_FLING_VELOCITY.toPx() }
    val currentShutBook by rememberUpdatedState<(Boolean) -> Unit> { sounded -> shutBook(sounded) }
    val shutDrag = remember(pagerState, backCover, sound, flingVelocity) {
        object : NestedScrollConnection {
            /** Das Geräusch kam in diesem Zug schon (wenn der Deckel über die Mitte kippt). */
            var sounded = false

            fun drag(dx: Float) {
                val width = area.width.toFloat().takeIf { it > 0f } ?: return
                val before = shut.value
                shut.drag(-dx / width)
                if (before < 0.5f && shut.value >= 0.5f && !sounded) {
                    sounded = true
                    sound?.playCover()
                }
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Ist der Deckel angehoben, gehört ihm jede Bewegung, auch zurück.
                if (shut.committed || shut.value <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                drag(available.x)
                return Offset(available.x, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (backCover < 0 || shut.committed || source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.x >= 0f || pagerState.currentPage != backCover) return Offset.Zero
                drag(available.x)
                return Offset(available.x, 0f)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (shut.committed || shut.value <= 0f) return Velocity.Zero
                val closes = when {
                    available.x < -flingVelocity -> true
                    available.x > flingVelocity -> false
                    else -> shut.value >= 0.5f
                }
                if (closes) {
                    currentShutBook(sounded)
                } else {
                    shut.settleTo(0f, (END_SHUT_MS * BACK_FALL * shut.value).roundToInt().coerceAtLeast(END_SHUT_MIN_MS))
                }
                sounded = false
                return available
            }
        }
    }
    // Dinge auf dem Tisch nur im aufgeschlagenen Buch: Sie zeigen, ob man links oder rechts liest.
    // Sie liegen um das Buch herum, nie darunter; dafür melden die Seiten, wo sie liegen.
    val places = remember { BookPlaces() }
    // Beim Zuschlagen bleibt alles auf dem Tisch liegen, während das Buch kleiner wird.
    val closed by remember { derivedStateOf { !opening && (shut.value > 0f || front.value > 0f || closing.value > 0f) } }
    // Den hinteren Deckel legt man mit dem Finger um: Bis er losgelassen ist, bleibt das Wischen an.
    val locked by remember { derivedStateOf { opening || shut.committed || front.value > 0f || closing.value > 0f } }
    // Seite, auf der das Blättern begann: Dort lag der Pager zuletzt still. Nicht settledPage, das
    // springt schon beim Loslassen des Fingers aufs Ziel, mitten im Umblättern; dann hielte das Buch
    // den Rest für ein Zurückblättern und der Blick spränge auf die linke Seite.
    var restingPage by remember(pagerState) { mutableIntStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState) {
        snapshotFlow { if (pagerState.isScrollInProgress) null else pagerState.currentPage }
            .collect { page -> if (page != null) restingPage = page }
    }
    val turnFrom = remember(pagerState) { { restingPage } }
    // Aufgeschlagenes Buch mit Umblättern: Das Buch liegt still, der Blick wandert (siehe [OpenBook]).
    val openBook = if (spread && bookPages) {
        remember(pagerState, coverFirst, backCover) {
            OpenBook(
                coverFirst = coverFirst,
                backCover = backCover,
                position = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                from = turnFrom,
            )
        }
    } else null
    val lastPlace = remember { arrayOfNulls<BookPlace>(1) }
    val place = if (closed) lastPlace[0] else (if (spread) places.near(pagerState.settledPage) else null).also { lastPlace[0] = it }
    // Jedes Buch hat seinen eigenen Tisch: Die Gegenstände liegen je nach Buch anders.
    val desk = rememberDesk(
        area.width,
        area.height,
        dark,
        objects = spread,
        place = place,
        lamp = settings.atmosphericLight,
        seed = bookId.hashCode(),
    )
    LaunchedEffect(desk) { if (desk != null) deskReady = true }
    val deskShown by animateFloatAsState(if (desk != null) 1f else 0f, tween(450), label = "desk")
    // Welcher Teil des Tischs zu sehen ist (siehe [readerDesk]).
    val view = remember(openBook, spread, coverFirst, backCover) {
        {
            val view = openBook?.let { 1f - it.camera() } ?: deskView(
                pagerState.currentPage + pagerState.currentPageOffsetFraction,
                spread,
                coverFirst,
                glance = false,
                backCover = backCover,
            )
            view - camera()
        }
    }
    // Über dem Buch hängt eine Lampe außerhalb des Bildschirms: Ihr Licht flackert über Tisch und
    // Seiten, abends deutlich, tagsüber nur ein Hauch (issue #56). In den Einstellungen kann man sie
    // ausschalten, dann gibt es auch kein Rädchen (issue #69).
    val lamp = desk?.takeIf { it.light != null }
    val lampTime = rememberCandleTime(burning = lamp != null)
    val night = lamp?.takeIf { it.dark }
    // Wie hell sie brennt, stellt man am Rädchen ein (issue #69). Das fliegende Buch kennt nur das
    // gemalte Licht: Erst wenn es offen daliegt, brennt die Lampe wie eingestellt, beim Zuklappen
    // geht sie zurück.
    var lampLevel by remember { mutableFloatStateOf(settings.lampLight) }
    val settled by remember { derivedStateOf { !locked && appear.value >= 1f } }
    val lampSet by animateFloatAsState(if (settled) 1f else 0f, tween(LAMP_SET_MS), label = "lamp")
    val wick = remember { { LAMP_STANDARD + (lampLevel - LAMP_STANDARD) * lampSet } }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .readerDesk(dark, desk, { deskShown }, view)
    ) {
        // Wo greift der Finger die Seite? Danach richtet sich die Faltung beim Umblättern.
        // Wird nur beobachtet, nicht verbraucht – Wischen und Tippen funktionieren normal.
        var grabRootY by remember { mutableFloatStateOf(Float.NaN) }
        val pagerTop = remember { FloatArray(1) }

        HorizontalPager(
            state = pagerState,
            // Beim Umblättern liegt unter dem Blatt schon die übernächste Seite.
            beyondViewportPageCount = if (openBook != null) 2 else 1,
            userScrollEnabled = !locked,
            key = { it },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Das zugeschlagene Buch wird kleiner und verschwindet (issue #50).
                    // Erst kleiner werden, erst zum Schluss ausblenden: halb durchsichtig wirkt es wie ein Geist.
                    val c = closing.value
                    val scale = 1f - 0.94f * c
                    scaleX = scale
                    scaleY = scale
                    alpha = if (flownAway) 0f else appear.value * (1f - ((c - 0.7f) / 0.3f).coerceIn(0f, 1f))
                    // Für den Lampenschein, der abends nur auf den Seiten liegen soll (SrcAtop).
                    if (night != null) compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    val light = night?.lightOnScreen(size.width, view()) ?: return@drawWithContent
                    drawRect(lampShade(light, night.reach, wick()), blendMode = BlendMode.SrcAtop)
                }
                .onGloballyPositioned { pagerTop[0] = it.positionInRoot().y }
                .nestedScroll(shutDrag)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: continue
                            // Nur beim Aufsetzen: Beim Wischen fährt ein Daumen meist im
                            // Bogen nach unten, die Seite soll aber dort gegriffen bleiben.
                            if (change.pressed && !change.previousPressed) {
                                grabRootY = pagerTop[0] + change.position.y
                            }
                        }
                    }
                },
        ) { page ->
            CompositionLocalProvider(
                LocalBookPlaces provides places,
                LocalBookShut provides shutState,
                LocalBookCamera provides camera,
                LocalBookClose provides frontClose,
                LocalOpenBook provides openBook,
                LocalTurnFrom provides turnFrom,
                LocalBookFaces provides faces,
                LocalBookLanding provides landing,
            ) {
                pageContent(
                    page,
                    { (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction },
                    { grabRootY },
                    { x, width ->
                        when {
                            // Beim Auf- und Zuklappen nicht blättern.
                            closed || opening -> Unit
                            x < width * 0.25f -> turnBy(-1)
                            x > width * 0.75f -> turnBy(+1)
                            else -> barsVisible = !barsVisible
                        }
                    },
                )
            }
        }

        if (lamp != null) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val light = lamp.lightOnScreen(size.width, view()) ?: return@drawBehind
                        drawLampLight(light, lamp.reach, lampTime(), lamp.dark, wick())
                    }
            )
        }

        // Das Rädchen der Lampe sitzt rechts unter der Leiste und kommt und geht mit ihr (issue #69).
        var topBarHeight by remember { mutableIntStateOf(0) }
        AnimatedVisibility(
            visible = barsVisible && lamp != null,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, topBarHeight) },
        ) {
            LampWheel(
                level = { lampLevel },
                onTurn = { lampLevel = it },
                onTurned = { onLampLight(lampLevel) },
                modifier = Modifier.padding(top = 18.dp, bottom = 18.dp),
            )
        }

        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(Modifier.onSizeChanged { topBarHeight = it.height }) {
                ReaderTopBar(title = title, onBack = { closeBook() }, actions = actions)
            }
        }

        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderBottomBar(
                currentPage = min(pagerState.currentPage, pageCount - 1),
                pageCount = pageCount,
                shownCount = shownCount,
                estimated = estimated,
                onSeek = { page ->
                    // Springen über den Regler ist kein Umblättern: kein Geräusch.
                    soundedPage[0] = page
                    scope.launch { pagerState.scrollToPage(page) }
                },
            )
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    LeatherTopBar(
        medallion = false,
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // Der Titel steht in der Schrift, die das Buch beim Buchbinder bekommen hat.
                style = MaterialTheme.typography.titleMedium.inBookFont(LocalCoverDesign.current.binding.bookFont),
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        actions = actions,
    )
}

@Composable
private fun ReaderBottomBar(
    currentPage: Int,
    pageCount: Int,
    shownCount: Int,
    estimated: Boolean,
    onSeek: (Int) -> Unit,
) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val shownPage = dragValue?.roundToInt() ?: currentPage
    val night = LocalDarkTheme.current
    Column(
        Modifier
            .fillMaxWidth()
            .leatherBackground(night, flip = true)
    ) {
        BrassRule(medallion = false, modifier = Modifier.graphicsLayer { rotationZ = 180f })
        Column(
            Modifier
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(
                    if (estimated) R.string.page_of_estimated else R.string.page_of,
                    shownPage + 1,
                    max(shownCount, pageCount),
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = Palette.BrassLight,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (pageCount > 1) {
                Slider(
                    colors = brassSliderColors(),
                    value = dragValue ?: currentPage.toFloat(),
                    onValueChange = { dragValue = it },
                    onValueChangeFinished = {
                        dragValue?.let { onSeek(it.roundToInt()) }
                        dragValue = null
                    },
                    valueRange = 0f..(pageCount - 1).toFloat(),
                )
            }
        }
    }
}

@Composable
private fun ReaderError(
    state: ReaderState.Failed,
    onBack: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = state.message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = Palette.OnWood,
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Plaque(text = stringResource(R.string.back), onClick = onBack, style = PlaqueStyle.LEATHER, small = true)
            if (state.canRemove) {
                Plaque(text = stringResource(R.string.remove_from_library), onClick = onRemove, small = true)
            }
        }
    }
}

/** Unten liegt im Reader eine Lederleiste oder Holz: helle Symbole in der Navigationsleiste. */
@Composable
private fun LightNavigationIcons() {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    val dark = LocalDarkTheme.current
    DisposableEffect(dark) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightNavigationBars = false
        onDispose { controller.isAppearanceLightNavigationBars = !dark }
    }
}

/** Blendet Status- und Navigationsleiste aus, solange [enabled] gilt. */
@Composable
private fun ImmersiveMode(enabled: Boolean) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    DisposableEffect(enabled) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (enabled) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** x-Höhe der Schrift bei "Groß" (wie eine etwa 23 sp große Systemschrift). */
private val LargeTextXHeight = 11.5.sp

/** Ränder des Texts auf dem Blatt bei "Groß". */
private val ReflowMarginX = 14.dp
private val ReflowMarginTop = 18.dp
private val ReflowMarginBottom = 22.dp

/** Dauer des Umblätterns beim Tippen auf den Rand. */
private const val TAP_TURN_BOOK_MS = 1000
private const val TAP_TURN_SLIDE_MS = 450
private const val TAP_TURN_COVER_MS = 1000

/** Höchstens so lange wartet das geschlossene Buch beim Öffnen auf seine Bilder. */
private const val OPEN_WAIT_MS = 2500L

/** Das Buch, das der Reader zeigt (für den Flug zwischen Regal und Tisch, siehe [BookFlight]). */
private val LocalReaderBook = staticCompositionLocalOf<String?> { null }

/** So schnell geht die Lampe auf die eingestellte Helligkeit, sobald das Buch offen daliegt. */
private const val LAMP_SET_MS = 600

/** So schnell erscheint das geschlossene Buch beim Öffnen. */
private const val OPEN_APPEAR_MS = 250

/** So lange liegt es geschlossen da, bevor es sich an der Lesestelle aufschlägt. */
private const val OPEN_PAUSE_MS = 450L

/** So lange schlägt es sich auf. */
private const val FRONT_OPEN_MS = 1200

/** So lange klappt das Buch beim Zurückgehen auf den Vorderdeckel zu. */
private const val FRONT_CLOSE_MS = 1100

/** So lange liegt es danach zugeklappt da, bevor es verschwindet. */
private const val FRONT_PAUSE_MS = 500L

/** So lange klappt der hintere Deckel zu. */
private const val END_SHUT_MS = 1300

/** Mindestens so lange klappt er nach dem Loslassen weiter oder zurück. */
private const val END_SHUT_MIN_MS = 220

/** Zurückfallen geht schneller als Zuklappen (Anteil an [END_SHUT_MS]). */
private const val BACK_FALL = 0.6f

/** Ab dieser Wischgeschwindigkeit entscheidet die Richtung, nicht wie weit der Deckel gekommen ist. */
private val SHUT_FLING_VELOCITY = 400.dp

/** So lange liegt das zugeklappte Buch da, bevor es verschwindet. */
private const val END_PAUSE_MS = 1500L

/** So lange wird das Buch am Ende kleiner, bis es verschwunden ist. */
private const val END_CLOSE_MS = 900

/**
 * Lesen wie in einem aufgeschlagenen Buch (Ansicht "Altes Buch"): Dann liegen immer eine
 * linke und eine rechte Seite nebeneinander (siehe [curlsAfter]).
 */
internal val AppSettings.spread: Boolean
    get() = view == ReadingView.OLD_BOOK

/**
 * Wie weit der hintere Deckel zugeklappt ist (0 = offen, 1 = zu). Er folgt dem Finger ([drag]) und
 * klappt nach dem Loslassen weiter oder zurück ([settleTo]).
 */
private class BackShut(private val scope: CoroutineScope) {
    var value by mutableFloatStateOf(0f)
        private set

    /** Er klappt endgültig zu, danach geht es zurück in die Bibliothek. */
    var committed by mutableStateOf(false)

    private var settling: Job? = null

    fun drag(delta: Float) {
        settling?.cancel()
        value = (value + delta).coerceIn(0f, 1f)
    }

    fun settleTo(target: Float, durationMs: Int): Job {
        settling?.cancel()
        return scope.launch {
            animate(value, target, animationSpec = tween(durationMs, easing = FastOutSlowInEasing)) { v, _ -> value = v }
        }.also { settling = it }
    }
}
