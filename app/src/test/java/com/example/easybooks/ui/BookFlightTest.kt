package com.example.easybooks.ui

import com.example.easybooks.ui.theme.Candle
import org.junit.Assert.assertTrue
import org.junit.Test

class BookFlightTest {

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
