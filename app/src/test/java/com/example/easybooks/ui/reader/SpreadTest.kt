package com.example.easybooks.ui.reader

import com.example.easybooks.data.PageTurn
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
    fun `book under a turning page moves smoothly from right to left half`() {
        // Rechte Seite liegt noch flach: Bundsteg links. Ganz umgeblättert: rechts.
        assertEquals(0f, spineWhileTurning(-0.9999f), 1e-3f)
        assertEquals(0.5f, spineWhileTurning(-0.5f), 1e-4f)
        assertEquals(1f, spineWhileTurning(0f), 0f)
        // Stetig und ohne Sprung: kleine Schritte im Wischen ändern ihn nur wenig.
        var previous = spineWhileTurning(-0.999f)
        for (i in 1..999) {
            val next = spineWhileTurning(-0.999f + i / 1000f)
            assertTrue(next >= previous && next - previous < 0.002f)
            previous = next
        }
    }

    @Test
    fun `only left pages move the spine while turning`() {
        val turning = bookSpine(PageSide.LEFT, PageTurn.CURL) { -0.5f }
        assertEquals(0.5f, turning(), 1e-4f)
        assertEquals(0f, bookSpine(PageSide.RIGHT, PageTurn.CURL) { 0.5f }(), 0f)
        assertEquals(1f, bookSpine(PageSide.LEFT, PageTurn.SLIDE) { -0.5f }(), 0f)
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
