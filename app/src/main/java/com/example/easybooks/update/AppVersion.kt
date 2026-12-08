package com.example.easybooks.update

/**
 * Versionsnummer der App bzw. eines Release-Tags, z. B. "1.6.1", "v1.7" oder "1.7-test.2".
 *
 * Verglichen wird wie bei Semantic Versioning: erst die Zahlen (fehlende zählen als 0, also
 * 1.7 == 1.7.0), dann gilt eine Vorabversion mit Zusatz ("1.7-test.2") als älter als dieselbe
 * Version ohne Zusatz ("1.7"). Zusätze werden Teil für Teil verglichen, Zahlen als Zahlen.
 */
data class AppVersion(val numbers: List<Int>, val preRelease: List<String>) : Comparable<AppVersion> {

    /** Testversion, z. B. "1.7-test.2". */
    val isPreRelease: Boolean get() = preRelease.isNotEmpty()

    override fun compareTo(other: AppVersion): Int {
        for (i in 0 until maxOf(numbers.size, other.numbers.size)) {
            val diff = numbers.getOrElse(i) { 0 }.compareTo(other.numbers.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        if (preRelease.isEmpty() || other.preRelease.isEmpty()) {
            // Ohne Zusatz ist neuer als mit Zusatz.
            return other.preRelease.size.coerceAtMost(1) - preRelease.size.coerceAtMost(1)
        }
        for (i in 0 until minOf(preRelease.size, other.preRelease.size)) {
            val diff = comparePart(preRelease[i], other.preRelease[i])
            if (diff != 0) return diff
        }
        return preRelease.size.compareTo(other.preRelease.size)
    }

    override fun toString(): String =
        numbers.joinToString(".") + if (preRelease.isEmpty()) "" else "-" + preRelease.joinToString(".")

    companion object {
        private val pattern = Regex("""^[vV]?(\d+(?:\.\d+)*)(?:-([0-9A-Za-z.-]+))?(?:\+.*)?$""")

        /** Liest "1.6.1", "v1.7" oder "1.7-test.2"; `null`, wenn es keine Versionsnummer ist. */
        fun parse(text: String?): AppVersion? {
            val match = pattern.matchEntire(text?.trim() ?: return null) ?: return null
            val numbers = match.groupValues[1].split('.').map { it.toIntOrNull() ?: return null }
            val pre = match.groupValues[2].takeIf { it.isNotEmpty() }?.split('.')?.filter { it.isNotEmpty() }.orEmpty()
            return AppVersion(numbers, pre)
        }

        private fun comparePart(a: String, b: String): Int {
            val x = a.toIntOrNull()
            val y = b.toIntOrNull()
            return when {
                x != null && y != null -> x.compareTo(y)
                x != null -> -1 // Zahlen vor Wörtern, wie bei Semantic Versioning
                y != null -> 1
                else -> a.compareTo(b)
            }
        }
    }
}
