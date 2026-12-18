package com.example.easybooks.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageCurlTest {

    private val w = 1000f
    private val h = 1400f

    /** x-Position des freien Rands in der obersten und untersten Zeile. */
    private fun edges(grab: Float, progress: Float = 0.25f, top: Float = 0f, bottom: Float = h): Pair<Float, Float> {
        val m = PageCurl.project(w, h, progress, grab, top, bottom)
        return m.x[m.index(m.cols, 0)] to m.x[m.index(m.cols, m.rows)]
    }

    @Test
    fun `grabbing the top lifts the top corner first`() {
        val (top, bottom) = edges(grab = 0.05f)
        assertTrue("oben weiter links: top=$top bottom=$bottom", top < bottom - 50f)
    }

    @Test
    fun `grabbing the bottom lifts the bottom corner first`() {
        val (top, bottom) = edges(grab = 0.95f)
        assertTrue("unten weiter links: top=$top bottom=$bottom", bottom < top - 50f)
    }

    @Test
    fun `grabbing the middle keeps the edge straight`() {
        val (top, bottom) = edges(grab = 0.5f)
        assertEquals(top, bottom, 1f)
    }

    @Test
    fun `tall page uses the visible part`() {
        // Seite doppelt so hoch wie sichtbar, oben sichtbar: Griff oben im Sichtbaren
        // muss die obere Ecke heben, nicht die untere.
        val m = PageCurl.project(w, h * 2, 0.25f, 0.05f, 0f, h)
        val topEdge = m.x[m.index(m.cols, 0)]
        val visibleBottomEdge = m.x[m.index(m.cols, m.rows / 2)]
        assertTrue("top=$topEdge visibleBottom=$visibleBottomEdge", topEdge < visibleBottomEdge - 50f)
    }

    @Test
    fun `page is straight again near the end`() {
        val (top, bottom) = edges(grab = 0.05f, progress = 0.97f)
        assertEquals(top, bottom, 15f)
    }

    @Test
    fun `turning back lifts the free edge first`() {
        // Kurz nach Beginn des Zurückblätterns: Das Blatt liegt noch links (Winkel π am Rücken),
        // aber der freie Rand hat sich schon gehoben.
        val m = PageCurl.project(w, h, 0.85f, 0.5f, backward = true)
        val row = m.rows / 2
        val spine = m.angle[m.index(1, row)]
        val edge = m.angle[m.index(m.cols, row)]
        assertEquals(Math.PI.toFloat(), spine, 0.05f)
        assertTrue("Rand gehoben: edge=$edge", edge < Math.PI.toFloat() - 0.3f)
    }

    @Test
    fun `turning back starts and ends like turning forward`() {
        for (progress in listOf(0f, 1f)) {
            val back = PageCurl.project(w, h, progress, 0.2f, backward = true)
            val forward = PageCurl.project(w, h, progress, 0.2f)
            for (i in back.x.indices) {
                assertEquals("x bei $progress", forward.x[i], back.x[i], 1f)
                assertEquals("y bei $progress", forward.y[i], back.y[i], 1f)
            }
        }
    }

    /**
     * Seiten der Zellen einer Zeile vom Buchrücken zum freien Rand, zusammengefasst: z. B. "VR" =
     * erst Vorderseite, dann Rückseite. Entlang des Blatts liegt jede Zelle höher als die davor.
     */
    private fun faces(m: PageCurl.Mesh, row: Int): String =
        (0 until m.cols).map { if (PageCurl.backFacing(m, it, row)) 'R' else 'V' }
            .joinToString("").replace(Regex("(.)\\1+"), "$1")

    @Test
    fun `turning forward shows the front near the spine and the back above it`() {
        // Gezeichnet wird vom Rücken aus: erst die tiefere Vorderseite, dann die Rückseite darüber.
        for (progress in listOf(0.2f, 0.4f, 0.5f, 0.6f, 0.8f)) {
            for (grab in listOf(0.05f, 0.5f, 0.95f)) {
                val m = PageCurl.project(w, h, progress, grab)
                for (row in 0 until m.rows) {
                    val f = faces(m, row)
                    assertTrue("vorwärts p=$progress grab=$grab Zeile $row: $f", f == "V" || f == "R" || f == "VR")
                }
            }
        }
    }

    @Test
    fun `turning back shows the back near the spine and the front above it`() {
        // Beim Zurückblättern umgekehrt: Am Rücken liegt die Rückseite tiefer, die vorauseilende
        // Vorderseite darüber. Deshalb wird dort zuerst die Rückseite gezeichnet (issue #65).
        for (progress in listOf(0.2f, 0.4f, 0.5f, 0.6f, 0.8f)) {
            for (grab in listOf(0.05f, 0.5f, 0.95f)) {
                val m = PageCurl.project(w, h, progress, grab, backward = true)
                for (row in 0 until m.rows) {
                    val f = faces(m, row)
                    assertTrue("zurück p=$progress grab=$grab Zeile $row: $f", f == "V" || f == "R" || f == "RV")
                }
            }
        }
    }

    @Test
    fun `turning back with a corner grab lifts that corner first`() {
        // Oben gegriffen: Die obere Ecke hat sich schon weiter nach rechts gedreht als die untere.
        val m = PageCurl.project(w, h, 0.75f, 0.05f, backward = true)
        val top = m.angle[m.index(m.cols, 0)]
        val bottom = m.angle[m.index(m.cols, m.rows)]
        assertTrue("oben weiter gedreht: top=$top bottom=$bottom", top < bottom - 0.2f)
    }
}
