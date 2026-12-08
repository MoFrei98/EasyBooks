package com.example.easybooks.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lesen wie in einem aufgeschlagenen Buch: rechte Seiten werden umgeblättert, linke gleiten weiter. */
class SpreadTest {

    @Test
    fun `with spreads only right pages are turned`() {
        // Seite 1 (Index 0) liegt rechts: umblättern. Seite 2 liegt links: weitergleiten zu Seite 3.
        assertEquals(
            listOf(true, false, true, false, true, false),
            (0..5).map { curlsAfter(it, spread = true) },
        )
    }

    @Test
    fun `without spreads every page is turned`() {
        assertEquals(List(6) { true }, (0..5).map { curlsAfter(it, spread = false) })
    }

    @Test
    fun `turning a right page shows the next right page underneath, then the view glides left`() {
        // Sechs Seiten ohne Deckel: 0 rechts, 1 links, 2 rechts, 3 links ...
        // Seite 2 (rechts) wird umgeblättert: darunter liegt Seite 4, links noch Seite 1.
        assertEquals(4, bookUnderLeaf(2.3f, coverFirst = false, backCover = -1))
        assertTrue(bookVisible(4, 2.3f, coverFirst = false, backCover = -1))
        assertTrue(bookVisible(1, 2.3f, coverFirst = false, backCover = -1))
        // Seite 3 steht auf der Rückseite des Blatts, sie selbst liegt erst danach da.
        assertTrue(!bookVisible(3, 2.3f, coverFirst = false, backCover = -1))
        assertTrue(bookVisible(3, 3f, coverFirst = false, backCover = -1))
        // Erst bleibt der Blick auf der Seite darunter, dann gleitet er nach links.
        assertEquals(0f, bookCamera(2.2f, from = 2, coverFirst = false, backCover = -1), 0f)
        assertEquals(1f, bookCamera(3f, from = 2, coverFirst = false, backCover = -1), 0f)
        assertEquals(1f, bookCamera(2.9999f, from = 2, coverFirst = false, backCover = -1), 1e-3f)
        var previous = 0f
        for (i in 0..1000) {
            val next = bookCamera(2f + i / 1000f, from = 2, coverFirst = false, backCover = -1)
            assertTrue(next >= previous && next - previous < 0.01f)
            previous = next
        }
    }

    @Test
    fun `turning back first shows the page under the lifted leaf`() {
        // Von Seite 3 (links) zurück: Der Blick bleibt erst links, dann gleitet er nach rechts.
        assertEquals(1f, bookCamera(2.8f, from = 3, coverFirst = false, backCover = -1), 0f)
        assertTrue(bookCamera(2.05f, from = 3, coverFirst = false, backCover = -1) < 0.05f)
        assertEquals(0f, bookCamera(2f, from = 3, coverFirst = false, backCover = -1), 0f)
    }

    @Test
    fun `from a left page the eyes simply move on to the right page`() {
        assertEquals(0.75f, bookCamera(1.25f, from = 1, coverFirst = false, backCover = -1), 1e-5f)
        assertTrue(bookVisible(1, 1.25f, coverFirst = false, backCover = -1))
        assertTrue(bookVisible(2, 1.25f, coverFirst = false, backCover = -1))
        assertEquals(-1, bookUnderLeaf(1.25f, coverFirst = false, backCover = -1))
    }

    @Test
    fun `hard cover glances left and the opened cover lies left while page 1 is turned`() {
        // Deckel: kurz nach links schauen, darunter liegt gleich Seite 1.
        assertEquals(coverGlance(0.6f), bookCamera(0.6f, from = 0, coverFirst = true, backCover = -1), 0f)
        assertEquals(1, bookUnderLeaf(0.6f, coverFirst = true, backCover = -1))
        // Seite 1 wird umgeblättert: links liegt der aufgeschlagene Deckel, darunter Seite 3.
        assertTrue(bookVisible(0, 1.5f, coverFirst = true, backCover = -1))
        assertEquals(3, bookUnderLeaf(1.5f, coverFirst = true, backCover = -1))
    }

    @Test
    fun `the last right page turns onto the back cover without moving the view`() {
        // Fünf Seiten: die letzte (Index 4) liegt rechts, danach der hintere Deckel (Index 5).
        assertEquals(0f, bookCamera(4.6f, from = 4, coverFirst = false, backCover = 5), 0f)
        assertEquals(5, bookUnderLeaf(4.6f, coverFirst = false, backCover = 5))
    }

    @Test
    fun `with a hard cover page 1 lies right under it`() {
        // Deckel rechts, dann links seine Innenseite und rechts gleich Seite 1 (Index 1).
        assertEquals(
            listOf(PageSide.RIGHT, PageSide.RIGHT, PageSide.LEFT, PageSide.RIGHT, PageSide.LEFT),
            (0..4).map { pageSide(it, spread = true, coverFirst = true) },
        )
        // Umgeblättert wird der Deckel und danach jede rechte Seite.
        assertEquals(
            listOf(true, true, false, true, false),
            (0..4).map { curlsAfter(it, spread = true, coverFirst = true) },
        )
    }

    @Test
    fun `desk glances left while the cover opens and ends on page 1`() {
        // Vor und nach dem Aufklappen liegt der Blick rechts.
        assertEquals(1f, deskView(0f, spread = true, coverFirst = true), 0f)
        assertEquals(1f, deskView(1f, spread = true, coverFirst = true), 0f)
        assertEquals(1f, deskView(0.9999f, spread = true, coverFirst = true), 1e-3f)
        // Dazwischen schaut er nach links, wo sich der Deckel hinlegt.
        assertTrue(deskView(0.65f, spread = true, coverFirst = true) < 0.5f)
        // Ohne Schwenk (Seiten gleiten) bleibt er rechts; danach wie gewohnt: Seite 2 links.
        assertEquals(1f, deskView(0.5f, spread = true, coverFirst = true, glance = false), 0f)
        assertEquals(0f, deskView(2f, spread = true, coverFirst = true), 0f)
        assertEquals(0.5f, deskView(2.5f, spread = true, coverFirst = true), 1e-5f)
    }

    @Test
    fun `desk shows the side of the page being read`() {
        // Seite 1 (Index 0) liegt rechts: rechter Teil des Tischs. Seite 2 liegt links: linker Teil.
        assertEquals(listOf(1f, 0f, 1f, 0f), (0..3).map { deskView(it.toFloat(), spread = true) })
        // Beim Umblättern und Weitergleiten wandert der Blick gleichmäßig mit.
        assertEquals(0.75f, deskView(0.25f, spread = true), 1e-5f)
        assertEquals(0.25f, deskView(1.25f, spread = true), 1e-5f)
        assertEquals(0.5f, deskView(1.5f, spread = true), 1e-5f)
        assertEquals(0f, deskView(0.9999f, spread = true), 1e-3f)
    }

    @Test
    fun `back cover after the last page lies on the right`() {
        // Vier Seiten ohne Deckel: Seite 4 (Index 3) liegt links, der hintere Deckel (Index 4) rechts.
        assertEquals(0f, deskView(3f, spread = true, backCover = 4), 0f)
        assertEquals(1f, deskView(4f, spread = true, backCover = 4), 0f)
        assertEquals(0.5f, deskView(3.5f, spread = true, backCover = 4), 1e-5f)
        // Liegt die letzte Seite rechts, bleibt der Blick beim Umblättern rechts.
        assertEquals(1f, deskView(2.5f, spread = true, backCover = 3), 0f)
    }

    @Test
    fun `slideshow keeps the desk centred`() {
        assertEquals(listOf(0.5f, 0.5f, 0.5f), listOf(0f, 0.4f, 3f).map { deskView(it, spread = false) })
    }
}
