package com.example.easybooks.ui

import androidx.compose.ui.geometry.Rect
import com.example.easybooks.ui.theme.Candle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookFlightTest {

    private val board = Rect(0f, 100f, 1000f, 1500f)

    @Test
    fun `title picture sits inside the board margins`() {
        val art = titleArea(board, imageWidth = 707, imageHeight = 1000)
        val margin = board.width * 0.07f
        assertTrue("links: $art", art.left >= board.left + margin - 1f)
        assertTrue("rechts: $art", art.right <= board.right - margin + board.width * 0.015f + 1f)
        assertTrue("oben: $art", art.top >= board.top + margin - 1f)
        assertTrue("unten: $art", art.bottom <= board.bottom - margin + 1f)
    }

    @Test
    fun `title picture keeps its aspect ratio`() {
        val art = titleArea(board, imageWidth = 600, imageHeight = 900)
        assertEquals(600f / 900f, art.width / art.height, 0.001f)
    }

    @Test
    fun `title picture is centred vertically`() {
        val art = titleArea(board, imageWidth = 1000, imageHeight = 700)
        assertEquals(board.center.y, art.center.y, 0.5f)
    }

    @Test
    fun `candle flicker stays gentle`() {
        var t = 0f
        while (t < 30f) {
            val light = Candle.brightness(t)
            assertTrue("Helligkeit $light bei $t", light in 0.85f..1.15f)
            assertTrue("Wiegen bei $t", Candle.sway(t) in -1f..1f)
            t += 0.013f
        }
    }
}
