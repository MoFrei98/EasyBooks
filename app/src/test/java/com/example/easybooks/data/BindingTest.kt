package com.example.easybooks.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BindingTest {

    @Test
    fun `der Buchbinder bietet so viele Möglichkeiten wie im Issue verlangt`() {
        assertEquals(6, BindingColor.entries.size)
        assertEquals(3, CoverSize.entries.size)
        assertEquals(6, BindingFont.entries.size)
        assertEquals(6, FrontOrnament.entries.size)
        assertEquals(3, BackOrnament.entries.size)
    }

    @Test
    fun `alte Bücher bekommen für dieselbe uuid immer denselben Einband`() {
        val uuid = "0b7e7c3a-5d1f-4e0e-9a51-6f5b8c2d1e44"
        assertEquals(Binding.seeded(uuid), Binding.seeded(uuid))
        // Verschiedene Bücher sehen (fast immer) verschieden aus.
        val bindings = (0 until 40).map { Binding.seeded("book-$it") }.toSet()
        assertTrue(bindings.size > 30)
    }

    @Test
    fun `zufällige Einbände nutzen alle Möglichkeiten`() {
        val random = Random(7)
        val bindings = List(600) { Binding.random(random) }
        assertEquals(BindingColor.entries.toSet(), bindings.map { it.color }.toSet())
        assertEquals(CoverSize.entries.toSet(), bindings.map { it.coverSize }.toSet())
        assertEquals(BindingFont.entries.toSet(), bindings.map { it.coverFont }.toSet())
        assertEquals(BindingFont.entries.toSet(), bindings.map { it.bookFont }.toSet())
        assertEquals(FrontOrnament.entries.toSet(), bindings.map { it.front }.toSet())
        assertEquals(BackOrnament.entries.toSet(), bindings.map { it.back }.toSet())
    }

    @Test
    fun `neue Bücher bekommen einen zufälligen Einband`() {
        val books = List(30) { Book(uri = "content://x/$it", title = "Buch $it", pageCount = 1) }
        assertTrue(books.map { it.binding }.toSet().size > 20)
    }

    @Test
    fun `unbekannte Werte aus der Datenbank fallen auf den Ersatz zurück`() {
        assertEquals(BindingColor.NAVY, enumOr("NAVY", BindingColor.GREEN))
        assertEquals(BindingColor.GREEN, enumOr("PURPLE", BindingColor.GREEN))
        assertEquals(BackOrnament.CREST, enumOr(null, BackOrnament.CREST))
        assertNotEquals(Binding.CLASSIC, Binding.CLASSIC.copy(color = BindingColor.BLACK))
    }
}
