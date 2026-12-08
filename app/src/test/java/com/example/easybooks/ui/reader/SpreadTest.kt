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
    fun `book stays when the hard cover opens`() {
        val turning = bookSpine(1, PageSide.LEFT, PageTurn.CURL, coverBefore = true) { -0.5f }
        assertEquals(1f, turning(), 0f)
        val normal = bookSpine(3, PageSide.LEFT, PageTurn.CURL, coverBefore = false) { -0.5f }
        assertEquals(0.5f, normal(), 1e-4f)
        assertEquals(0f, bookSpine(2, PageSide.RIGHT, PageTurn.CURL, coverBefore = false) { 0.5f }(), 0f)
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
    fun `slideshow keeps the desk centred`() {
        assertEquals(listOf(0.5f, 0.5f, 0.5f), listOf(0f, 0.4f, 3f).map { deskView(it, spread = false) })
    }
}
