package com.example.easybooks.ui.library

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.easybooks.R
import com.example.easybooks.data.Book
import com.example.easybooks.pdf.CropMath
import com.example.easybooks.ui.LocalBookFlight
import com.example.easybooks.ui.reader.CoverDesign
import com.example.easybooks.ui.reader.HardCover
import com.example.easybooks.ui.reader.rememberCoverDesign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Ein Buch im Regal, so wie es gebunden ist (issue #58): Leder mit Prägung, das Cover als Titelbild
 * (wenn die erste Seite ein Bild ist, wie im Reader) und der Titel in der gewählten Schrift.
 * Mit [flies] kann der Deckel beim Öffnen aus dem Regal zum Lesetisch fliegen (siehe [com.example.easybooks.ui.BookFlight]).
 */
@Composable
internal fun BoundCover(
    book: Book,
    file: File,
    modifier: Modifier = Modifier,
    flies: Boolean = false,
    elevation: Dp = 4.dp,
    design: CoverDesign = rememberCoverDesign(book),
) {
    val density = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    // pageCount ändert sich, sobald ein neu gefundenes Buch sein Cover bekommen hat.
    val board by produceState(BoundCovers.cached(file, book.pageCount, design, size), file.path, book.pageCount, design, size) {
        if (size.width > 0 && size.height > 0) value = BoundCovers.render(file, book.pageCount, design, size, density)
    }
    val flight = if (flies) LocalBookFlight.current else null
    if (flight != null) {
        DisposableEffect(flight, book.uuid) { onDispose { flight.forget(book.uuid) } }
        LaunchedEffect(flight, book.uuid, board) { board?.let { flight.shelve(book.uuid, cover = it) } }
    }
    val shape = RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 4.dp, bottomEnd = 4.dp)
    Box(
        modifier
            .onSizeChanged { size = it }
            .then(if (flight != null) Modifier.onGloballyPositioned { flight.shelve(book.uuid, coords = it) } else Modifier)
            .shadow(elevation, shape)
            .clip(shape)
            // Bis der Deckel gemalt ist, zeigt sich schon sein Leder.
            .background(Color(design.leather.top(dark = false))),
    ) {
        board?.let {
            Image(
                bitmap = it,
                contentDescription = stringResource(R.string.cover_description, book.title),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Gemalte Deckel fürs Regal, damit beim Scrollen nichts neu gemalt werden muss. */
internal object BoundCovers {
    /** Höchstens so viele Kilobyte an gemalten Deckeln. */
    private val boards = object : LruCache<String, ImageBitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
    }

    /** Titelbilder aus den Cover-Dateien; null, wenn die erste Seite kein Bild ist. */
    private val pictures = LruCache<String, Picture>(48)

    private class Picture(val image: ImageBitmap?)

    private fun key(file: File, pageCount: Int, design: CoverDesign, size: IntSize) =
        "${file.path}|${file.lastModified()}|$pageCount|${design.binding}|${design.title}|${design.author}|${size.width}x${size.height}"

    fun cached(file: File, pageCount: Int, design: CoverDesign, size: IntSize): ImageBitmap? =
        if (size.width > 0) boards.get(key(file, pageCount, design, size)) else null

    suspend fun render(file: File, pageCount: Int, design: CoverDesign, size: IntSize, density: Float): ImageBitmap {
        val key = key(file, pageCount, design, size)
        boards.get(key)?.let { return it }
        val picture = picture(file)
        return withContext(Dispatchers.Default) {
            HardCover.front(picture, size.width, size.height, dark = false, unit = density, design = design)
        }.also { boards.put(key, it) }
    }

    /**
     * Das Cover als Titelbild, wenn die erste Seite ein Bild ist (dunkel genug, wie im Reader);
     * eine erste Seite mit Text wird nicht auf den Deckel geklebt.
     */
    suspend fun picture(file: File): ImageBitmap? {
        val key = "${file.path}|${file.lastModified()}"
        pictures.get(key)?.let { return it.image }
        val image = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()
        }?.let { bitmap ->
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            if (CropMath.analyze(pixels, bitmap.width, bitmap.height).isImage) bitmap.asImageBitmap() else null
        }
        pictures.put(key, Picture(image))
        return image
    }
}
