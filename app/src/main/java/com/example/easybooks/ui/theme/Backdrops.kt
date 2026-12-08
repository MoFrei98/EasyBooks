package com.example.easybooks.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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

    /** Dinge auf dem Lesetisch im Reader (siehe [readerDesk]). */
    DESK,
}

private data class SceneKey(val scene: Scene, val width: Int, val height: Int, val dark: Boolean)

/** Fertig gemalte Szenen, damit sie beim Zurückkehren nicht neu entstehen müssen. */
private object SceneCache {
    private val entries = object : LinkedHashMap<SceneKey, ImageBitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SceneKey, ImageBitmap>?) = size > 6
    }

    @Synchronized
    fun get(key: SceneKey): ImageBitmap? = entries[key]

    @Synchronized
    fun put(key: SceneKey, image: ImageBitmap) {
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
                Scene.DESK -> Scenes.deskObjects(width, height, density, dark)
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
        Scene.STUDY, Scene.DESK -> drawRect(if (dark) Palette.Night else Palette.WoodDark)
    }
}

/** Schleier über der Szene: In der Bibliothek liegt der Text direkt darauf, er muss gut lesbar sein. */
private fun sceneVeil(scene: Scene, dark: Boolean): Color = when (scene) {
    Scene.LIBRARY -> if (dark) Palette.Night.copy(alpha = 0.55f) else Palette.Parchment.copy(alpha = 0.6f)
    Scene.STUDY, Scene.DESK -> if (dark) Palette.Night.copy(alpha = 0.25f) else Color.Transparent
}

/**
 * Lesetisch im Reader: Holz, darauf leicht unscharf Leuchter und Brille (links) sowie Tintenfass
 * mit Feder und ein Brief (rechts). Der Tisch ist [Scenes.DESK_WIDTH] mal so breit wie der
 * Bildschirm; [view] sagt, welcher Teil zu sehen ist: 0 = linker Teil (neben einer linken
 * Buchseite), 1 = rechter Teil (neben einer rechten), dazwischen beim Blättern.
 * Ohne [objects] (Slideshow) ist es nur der Tisch.
 */
internal fun Modifier.readerDesk(dark: Boolean, objects: ImageBitmap?, view: () -> Float): Modifier = drawBehind {
    val extra = size.width * (Scenes.DESK_WIDTH - 1f)
    val shift = -view().coerceIn(0f, 1f) * extra
    translate(left = shift) {
        drawRect(Textures.woodBrush, size = Size(size.width + extra, size.height))
    }
    drawRect(
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.35f),
            0.3f to Color.Transparent,
            0.7f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.45f),
        )
    )
    if (dark) drawRect(Color.Black.copy(alpha = 0.45f))
    if (objects != null) {
        translate(left = shift) {
            drawImage(
                objects,
                dstSize = IntSize((size.width + extra).roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        }
    }
}
