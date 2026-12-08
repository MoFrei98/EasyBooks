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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Gemalte Hintergründe (siehe [Scenes]). */
internal enum class Scene {
    /** Bücherwand hinter der Bibliothek. */
    LIBRARY,

    /** Schreibtisch in der Bibliothek hinter den Einstellungen. */
    STUDY,
}

private data class SceneKey(val scene: Scene, val width: Int, val height: Int, val dark: Boolean)

private data class DeskKey(val width: Int, val height: Int, val dark: Boolean, val place: BookPlace?)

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
    val key = SceneKey(scene, width, height, dark)
    val result by produceState<Pair<SceneKey, ImageBitmap>?>(null, key) {
        if (width <= 0 || height <= 0) return@produceState
        val image = SceneCache.get(key) ?: withContext(Dispatchers.Default) {
            when (scene) {
                Scene.LIBRARY -> Scenes.library(width, height, density, dark)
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
 */
@Composable
internal fun SceneBackdrop(scene: Scene, modifier: Modifier = Modifier) {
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
                    drawImage(
                        image,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        alpha = shown,
                        filterQuality = FilterQuality.Low,
                    )
                }
                drawRect(sceneVeil(scene, dark))
                drawRect(Textures.grainBrush, alpha = if (dark) 0.5f else 0.8f)
            }
    )
}

/** Grund, solange die Szene noch gemalt wird. */
private fun DrawScope.drawSceneGround(scene: Scene, dark: Boolean) {
    when (scene) {
        Scene.LIBRARY -> drawParchment(dark)
        Scene.STUDY -> drawRect(if (dark) Palette.Night else Palette.WoodDark)
    }
}

/** Schleier über der Szene: In der Bibliothek liegt der Text direkt darauf, er muss gut lesbar sein. */
private fun sceneVeil(scene: Scene, dark: Boolean): Color = when (scene) {
    Scene.LIBRARY -> if (dark) Palette.Night.copy(alpha = 0.55f) else Palette.Parchment.copy(alpha = 0.6f)
    Scene.STUDY -> if (dark) Palette.Night.copy(alpha = 0.25f) else Color.Transparent
}

/**
 * Der Lesetisch im Reader (siehe [Desk]) für eine Fläche von [width] × [height] Pixeln. Mit
 * [objects] liegt dort das aufgeschlagene Buch an [place], drumherum die Gegenstände; bis die
 * Lage bekannt ist, gibt es noch kein Bild. Während ein neues Bild entsteht, bleibt das alte stehen.
 */
@Composable
internal fun rememberDesk(width: Int, height: Int, dark: Boolean, objects: Boolean, place: BookPlace?): ImageBitmap? {
    val key = DeskKey(width, height, dark, if (objects) place else null)
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(key) {
        if (width <= 0 || height <= 0 || (objects && place == null)) return@LaunchedEffect
        image = SceneCache.get(key) ?: withContext(Dispatchers.Default) {
            Desk.paint(width, height, key.place, dark).asImageBitmap()
        }.also { SceneCache.put(key, it) }
    }
    return image
}

/**
 * Zeichnet den Lesetisch [desk] (siehe [rememberDesk]) mit Deckkraft [shown]. [view] sagt, welcher
 * Teil zu sehen ist: 0 = links (neben einer linken Buchseite), 1 = rechts, dazwischen beim Blättern.
 */
internal fun Modifier.readerDesk(dark: Boolean, desk: ImageBitmap?, shown: () -> Float, view: () -> Float): Modifier = drawBehind {
    drawRect(if (dark) Palette.Night else Palette.WoodDark)
    if (desk != null) {
        val extra = size.width * (Desk.WIDTH - 1f)
        translate(left = -view().coerceIn(0f, 1f) * extra) {
            drawImage(
                desk,
                dstSize = IntSize((size.width + extra).roundToInt(), size.height.roundToInt()),
                alpha = shown(),
                filterQuality = FilterQuality.Low,
            )
        }
    }
}
