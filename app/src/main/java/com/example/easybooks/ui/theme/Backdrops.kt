package com.example.easybooks.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Gemalte Hintergründe (siehe [Scenes]). */
internal enum class Scene {
    /** Bücherwand hinter der Bibliothek. */
    LIBRARY,

    /** Schreibtisch in der Bibliothek hinter den Einstellungen. */
    STUDY,
}

private data class SceneKey(val scene: Scene, val width: Int, val height: Int, val dark: Boolean)

private data class DeskKey(
    val width: Int,
    val height: Int,
    val dark: Boolean,
    val place: BookPlace?,
    val lamp: Boolean,
    val seed: Int,
)

/** Fertig gemalte Szenen und Tische, damit sie beim Zurückkehren nicht neu entstehen müssen. */
private object SceneCache {
    private val entries = object : LinkedHashMap<Any, ImageBitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, ImageBitmap>?) = size > 6
    }

    @Synchronized
    fun get(key: Any): ImageBitmap? = entries[key]

    @Synchronized
    fun put(key: Any, image: ImageBitmap) {
        entries[key] = image
    }
}

/**
 * Die Szene in der Größe [width] × [height] (Pixel). Sie wird im Hintergrund gemalt;
 * bis dahin `null`.
 */
@Composable
internal fun rememberScene(scene: Scene, width: Int, height: Int, dark: Boolean): ImageBitmap? {
    val density = LocalDensity.current.density
    // Das Licht über der Bücherwand kommt erst beim Zeichnen dazu, die Wand ist Tag und Nacht gleich.
    val key = SceneKey(scene, width, height, dark && scene != Scene.LIBRARY)
    val result by produceState<Pair<SceneKey, ImageBitmap>?>(null, key) {
        if (width <= 0 || height <= 0) return@produceState
        val image = SceneCache.get(key) ?: withContext(Dispatchers.Default) {
            when (scene) {
                Scene.LIBRARY -> Scenes.library(width, height, density)
                Scene.STUDY -> Scenes.study(width, height, density, dark)
            }.asImageBitmap().also { SceneCache.put(key, it) }
        }
        value = key to image
    }
    return SceneCache.get(key) ?: result?.takeIf { it.first == key }?.second
}

/**
 * Gemalter, leicht unscharfer Hintergrund über die ganze Fläche. Darüber liegt ein Schleier
 * in der Farbe des Designs, damit alles davor gut lesbar bleibt, und feine Papierkörnung.
 *
 * @param scroll Wie weit der Inhalt davor gescrollt ist (Pixel). Die Bücherwand der Bibliothek
 *   gleitet langsamer mit ([PARALLAX]), als stünde sie hinter den Büchern.
 */
@Composable
internal fun SceneBackdrop(scene: Scene, modifier: Modifier = Modifier, scroll: () -> Float = { 0f }) {
    val dark = LocalDarkTheme.current
    var area by remember { mutableStateOf(IntSize.Zero) }
    val image = rememberScene(scene, area.width, area.height, dark)
    // Beim ersten Mal blendet die Szene ein, statt aufzuploppen.
    val shown by animateFloatAsState(if (image != null) 1f else 0f, tween(450), label = "scene")
    Spacer(
        modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .drawBehind {
                if (shown < 1f) drawSceneGround(scene, dark)
                if (image != null) {
                    when (scene) {
                        Scene.LIBRARY -> drawWall(image, scroll() * PARALLAX, shown)
                        Scene.STUDY -> drawImage(
                            image,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            alpha = shown,
                            filterQuality = FilterQuality.Low,
                        )
                    }
                }
                if (scene == Scene.LIBRARY) drawRoomLight(dark)
                drawRect(sceneVeil(scene, dark))
                drawRect(Textures.grainBrush, alpha = if (dark) 0.5f else 0.8f)
            }
    )
}

/** So schnell gleitet die Bücherwand mit, verglichen mit dem Scrollen davor. */
private const val PARALLAX = 0.4f

/** Die Bücherwand [wall], um [shift] Pixel nach oben geschoben und untereinander wiederholt. */
private fun DrawScope.drawWall(wall: ImageBitmap, shift: Float, alpha: Float) {
    val width = size.width.roundToInt()
    val height = (size.width * wall.height / wall.width).roundToInt()
    if (height <= 0) return
    var y = -(shift.mod(height.toFloat()))
    while (y < size.height) {
        drawImage(
            wall,
            dstOffset = IntOffset(0, y.roundToInt()),
            dstSize = IntSize(width, height),
            alpha = alpha,
            filterQuality = FilterQuality.Low,
        )
        y += height
    }
}

/**
 * Licht im Raum über der Bücherwand: oben in der Mitte ein warmer Schein, zu den Ecken dunkler,
 * nachts insgesamt dunkler. Es bleibt stehen, während die Wand gleitet.
 */
private fun DrawScope.drawRoomLight(dark: Boolean) {
    val w = size.width
    val h = size.height
    val light = Offset(w * 0.5f, h * 0.2f)
    if (dark) {
        drawRect(Color.Black.copy(alpha = 0.5f))
        drawRect(Brush.radialGradient(listOf(Color(0x38F0AA46), Color.Transparent), center = light, radius = h * 0.5f))
    } else {
        drawRect(Brush.radialGradient(listOf(Color(0x40FFEFC8), Color.Transparent), center = light, radius = h * 0.75f))
    }
    drawRect(
        Brush.radialGradient(
            0f to Color.Transparent,
            0.6f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.6f),
            center = Offset(w / 2f, h / 2f),
            radius = hypot(w, h) / 2f,
        )
    )
}

/**
 * Schrift, die direkt vor der Bücherwand steht: Ein weicher Lichthof in der Farbe des Grunds hält
 * sie lesbar, ohne dass ein Kasten die Wand verdeckt.
 */
internal fun TextStyle.onWall(dark: Boolean): TextStyle =
    copy(shadow = Shadow(if (dark) Palette.Night else Palette.Parchment, Offset.Zero, blurRadius = WALL_HALO))

/** Radius des Lichthofs um die Schrift (Pixel). */
private const val WALL_HALO = 20f

/** Grund, solange die Szene noch gemalt wird. */
private fun DrawScope.drawSceneGround(scene: Scene, dark: Boolean) {
    when (scene) {
        Scene.LIBRARY -> drawParchment(dark)
        Scene.STUDY -> drawRect(if (dark) Palette.Night else Palette.WoodDark)
    }
}

/** Schleier über der Szene: In der Bibliothek liegt der Text direkt darauf, er muss gut lesbar sein. */
private fun sceneVeil(scene: Scene, dark: Boolean): Color = when (scene) {
    Scene.LIBRARY -> if (dark) Palette.Night.copy(alpha = 0.22f) else Palette.Parchment.copy(alpha = 0.28f)
    Scene.STUDY -> if (dark) Palette.Night.copy(alpha = 0.25f) else Color.Transparent
}

/**
 * Der Lesetisch im Reader (siehe [Desk]) für eine Fläche von [width] × [height] Pixeln. Mit
 * [objects] liegt dort das aufgeschlagene Buch an [place], drumherum die Gegenstände, angeordnet
 * nach [seed]; bis die Lage bekannt ist, gibt es noch kein Bild. Während ein neues Bild entsteht,
 * bleibt das alte stehen. Mit [lamp] hängt eine Lampe darüber, sonst ist es gleichmäßig hell.
 */
@Composable
internal fun rememberDesk(
    width: Int,
    height: Int,
    dark: Boolean,
    objects: Boolean,
    place: BookPlace?,
    lamp: Boolean,
    seed: Int = 0,
): PaintedDesk? {
    val key = DeskKey(width, height, dark, if (objects) place else null, lamp, seed)
    var desk by remember { mutableStateOf<PaintedDesk?>(null) }
    LaunchedEffect(key) {
        if (width <= 0 || height <= 0 || (objects && place == null)) return@LaunchedEffect
        val image = SceneCache.get(key) ?: withContext(Dispatchers.Default) {
            Desk.paint(width, height, key.place, dark, lamp, seed).asImageBitmap()
        }.also { SceneCache.put(key, it) }
        desk = PaintedDesk(image, width, height, key.place, dark, lamp)
    }
    return desk
}

/** Ein gemalter Lesetisch (siehe [rememberDesk]): das Bild und wo darauf das Buch liegt. */
internal class PaintedDesk(
    val image: ImageBitmap,
    width: Int,
    height: Int,
    place: BookPlace?,
    val dark: Boolean,
    lamp: Boolean,
) {
    /**
     * Neben dem Buch hängt über dem Bildschirm eine Lampe, deren Licht flackert: wo sie auf dem
     * ganzen Tisch hängt, sonst (Slideshow oder ausgeschaltet) null.
     */
    val light: Offset? = if (lamp && place != null) Desk.light(width, height) else null

    /** Wie weit ihr Licht reicht (Pixel). */
    val reach: Float = Desk.lightReach(height)
}

/**
 * Zeichnet den Lesetisch [desk] (siehe [rememberDesk]) mit Deckkraft [shown]. [view] sagt, welcher
 * Teil zu sehen ist: 0 = links (neben einer linken Buchseite), 1 = rechts, dazwischen beim Blättern.
 */
internal fun Modifier.readerDesk(
    dark: Boolean,
    desk: PaintedDesk?,
    shown: () -> Float,
    view: () -> Float,
): Modifier = drawBehind {
    // Bis der Tisch gemalt ist, liegt schon Holz da (issue #63): Das ankommende Buch landet nicht
    // auf einer leeren Fläche.
    drawWood(dark)
    if (desk != null) {
        val extra = size.width * (Desk.WIDTH - 1f)
        translate(left = -view().coerceIn(0f, 1f) * extra) {
            drawImage(
                desk.image,
                dstSize = IntSize((size.width + extra).roundToInt(), size.height.roundToInt()),
                alpha = shown(),
                filterQuality = FilterQuality.Low,
            )
        }
    }
}

/** Wo die Lampe gerade über dem Bildschirm hängt (siehe [readerDesk]), sonst null. */
internal fun PaintedDesk.lightOnScreen(width: Float, view: Float): Offset? =
    light?.let { Offset(it.x - view.coerceIn(0f, 1f) * width * (Desk.WIDTH - 1f), it.y) }
