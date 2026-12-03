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
}
