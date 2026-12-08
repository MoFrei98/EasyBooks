package com.example.easybooks.ui.theme

import android.graphics.Bitmap

/**
 * Weichzeichner für die gemalten Hintergründe: dreimal ein Kastenfilter, das kommt einer
 * Gaußschen Unschärfe sehr nahe. Läuft auf allen Android-Versionen (RenderEffect erst ab 12).
 */
internal object Blur {

    /** Zeichnet [bitmap] an Ort und Stelle weich. [radius] in Pixeln der Bitmap. */
    fun apply(bitmap: Bitmap, radius: Int) {
        if (radius < 1) return
        val w = bitmap.width
        val h = bitmap.height
        val n = w * h
        val pixels = IntArray(n)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        // Mit Deckkraft vormultipliziert rechnen, sonst bekommen Dinge auf durchsichtigem
        // Grund einen dunklen Rand.
        val a = IntArray(n)
        val r = IntArray(n)
        val g = IntArray(n)
        val b = IntArray(n)
        for (i in 0 until n) {
            val p = pixels[i]
            val alpha = p ushr 24
            a[i] = alpha
            r[i] = (p shr 16 and 0xFF) * alpha / 255
            g[i] = (p shr 8 and 0xFF) * alpha / 255
            b[i] = (p and 0xFF) * alpha / 255
        }
        val tmp = IntArray(n)
        for (channel in arrayOf(a, r, g, b)) {
            repeat(3) {
                horizontal(channel, tmp, w, h, radius)
                vertical(tmp, channel, w, h, radius)
            }
        }
        for (i in 0 until n) {
            val alpha = a[i].coerceIn(0, 255)
            pixels[i] = if (alpha == 0) 0 else {
                val red = (r[i] * 255 / alpha).coerceIn(0, 255)
                val green = (g[i] * 255 / alpha).coerceIn(0, 255)
                val blue = (b[i] * 255 / alpha).coerceIn(0, 255)
                (alpha shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun horizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val div = 2 * radius + 1
        for (y in 0 until h) {
            val row = y * w
            var sum = 0
            for (i in -radius..radius) sum += src[row + i.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                dst[row + x] = sum / div
                sum += src[row + (x + radius + 1).coerceAtMost(w - 1)] - src[row + (x - radius).coerceAtLeast(0)]
            }
        }
    }

    private fun vertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val div = 2 * radius + 1
        for (x in 0 until w) {
            var sum = 0
            for (i in -radius..radius) sum += src[i.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                dst[y * w + x] = sum / div
                sum += src[(y + radius + 1).coerceAtMost(h - 1) * w + x] - src[(y - radius).coerceAtLeast(0) * w + x]
            }
        }
    }
}
