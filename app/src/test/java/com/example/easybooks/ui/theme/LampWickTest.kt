package com.example.easybooks.ui.theme

import com.example.easybooks.data.LAMP_STANDARD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/** Das Rädchen der Lampe über dem Lesetisch (issue #69). */
class LampWickTest {

    @Test
    fun `standard leaves the desk as painted`() {
        assertEquals(0f, LampWick.dim(LAMP_STANDARD), 0f)
        assertEquals(0f, LampWick.boost(LAMP_STANDARD), 0f)
        assertEquals(1f, LampWick.flicker(LAMP_STANDARD), 0f)
        assertEquals(1f, LampWick.glow(LAMP_STANDARD), 0f)
        assertEquals(0f, LampWick.angle(LAMP_STANDARD), 0f)
    }

    @Test
    fun `lower is darker, higher is brighter, never both`() {
        assertEquals(1f, LampWick.dim(0f), 0f)
        assertEquals(1f, LampWick.boost(1f), 0f)
        for (i in 0..20) {
            val level = i / 20f
            assertTrue("level $level", LampWick.dim(level) == 0f || LampWick.boost(level) == 0f)
        }
    }

    @Test
    fun `the brighter the light, the calmer the flame`() {
        val flicker = (0..20).map { LampWick.flicker(it / 20f) }
        assertTrue(flicker.zipWithNext().all { (a, b) -> b < a })
        // Ganz still steht sie nie.
        assertTrue(flicker.last() > 0f)
    }

    @Test
    fun `the glow grows with the flame`() {
        val glow = (0..20).map { LampWick.glow(it / 20f) }
        assertTrue(glow.first() > 0f)
        assertTrue(glow.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `dragging up turns the wick up, dragging down turns it down`() {
        assertTrue(LampWick.turned(0.5f, dy = -20f, radius = 100f) > 0.5f)
        assertTrue(LampWick.turned(0.5f, dy = 20f, radius = 100f) < 0.5f)
    }

    @Test
    fun `the wheel rolls under the finger`() {
        // Ein Viertel des Umfangs dreht das Rad um 90 Grad.
        val radius = 100f
        val quarter = (PI * radius / 2.0).toFloat()
        val after = LampWick.turned(0.4f, dy = -quarter, radius = radius)
        assertEquals(90f, LampWick.angle(after) - LampWick.angle(0.4f), 0.01f)
    }

    @Test
    fun `the wheel stops at both ends`() {
        assertEquals(1f, LampWick.turned(0.9f, dy = -10_000f, radius = 100f), 0f)
        assertEquals(0f, LampWick.turned(0.1f, dy = 10_000f, radius = 100f), 0f)
        // Danach greift es sofort wieder, ohne Leerlauf.
        assertTrue(LampWick.turned(1f, dy = 5f, radius = 100f) < 1f)
    }
}
