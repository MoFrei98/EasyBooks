package com.example.easybooks.data

import kotlin.random.Random

/**
 * Einband eines Buchs, beim Buchbinder gewählt (issue #58): Leder, Größe des Titelbilds, Schriften
 * und die Goldprägung auf Vorder- und Rückseite. Neue Bücher bekommen einen zufälligen Einband.
 */
data class Binding(
    val color: BindingColor,
    val coverSize: CoverSize,
    val coverFont: BindingFont,
    val bookFont: BindingFont,
    val front: FrontOrnament,
    val back: BackOrnament,
) {
    companion object {
        /** So sahen alle Bücher vor dem Buchbinder aus: grünes Leder, Goldlinie, Raute hinten. */
        val CLASSIC = Binding(
            color = BindingColor.GREEN,
            coverSize = CoverSize.LARGE,
            coverFont = BindingFont.FELL_SC,
            bookFont = BindingFont.ALEGREYA,
            front = FrontOrnament.FILLET,
            back = BackOrnament.LOZENGE,
        )

        /** Ein zufälliger Einband. */
        fun random(random: Random = Random.Default) = Binding(
            color = BindingColor.entries.random(random),
            coverSize = CoverSize.entries.random(random),
            coverFont = BindingFont.entries.random(random),
            bookFont = BindingFont.entries.random(random),
            front = FrontOrnament.entries.random(random),
            back = BackOrnament.entries.random(random),
        )

        /** Ein zufälliger, aber für [seed] immer gleicher Einband (für Bücher von vor dem Buchbinder). */
        fun seeded(seed: String) = random(Random(seed.hashCode()))
    }
}

/** Farbe des Leders. */
enum class BindingColor { GREEN, BORDEAUX, MAHOGANY, NAVY, BLACK, COGNAC }

/** Wie groß das Titelbild auf dem Deckel ist. */
enum class CoverSize { SMALL, MEDIUM, LARGE }

/**
 * Schriften für die Prägung auf dem Deckel und den Titel des Buchs in der App; die letzten drei
 * sind Schreibschriften, Pinyon und Great Vibes mit besonders vielen Schnörkeln.
 */
enum class BindingFont { FELL_SC, ALEGREYA, TYPEWRITER, TANGERINE, PINYON, GREAT_VIBES }

/** Goldprägung auf dem vorderen Deckel. */
enum class FrontOrnament { FILLET, DOUBLE, CORNERS, BEADS, BRASS, SCROLLS }

/** Prägung auf dem hinteren Deckel. */
enum class BackOrnament { LOZENGE, BLIND, CREST }

/** Wert aus der Datenbank; unbekannt oder leer (ältere Version) wird [fallback]. */
internal inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: fallback
