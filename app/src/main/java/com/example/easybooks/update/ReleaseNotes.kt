package com.example.easybooks.update

/**
 * Das Wichtigste aus den Release-Notizen für die Meldung einer neuen Version: die Neuheiten als
 * Stichpunkte.
 */
object ReleaseNotes {

    /** Mehr passt nicht auf den Zettel. */
    private const val MAX_ITEMS = 6

    /** So lang darf ein Stichpunkt höchstens sein (Zeichen). */
    private const val MAX_LENGTH = 90

    private val newHeading = Regex("""^\*\*New:\s*(.+?)\*\*(.*)$""", RegexOption.IGNORE_CASE)
    private val bullet = Regex("""^[-*]\s+""")

    /**
     * Die Neuheiten in [markdown]: die Überschriften `**New: …**`, so schreiben die Releases von
     * Easy Books sie. Gibt es keine, die ersten Sätze der Aufzählungspunkte. Zitate (Hinweise zur
     * Installation) zählen nicht mit.
     */
    fun highlights(markdown: String): List<String> {
        val lines = markdown.replace("\r\n", "\n").lines()
            .map { it.trimEnd() }
            .filterNot { it.trimStart().startsWith(">") }
        val headings = lines.mapNotNull { line ->
            newHeading.find(line.trim())?.let { plain(it.groupValues[1] + it.groupValues[2]) }
        }
        val items = headings.ifEmpty {
            lines.filter { bullet.containsMatchIn(it) }.map { firstSentence(plain(it.replaceFirst(bullet, ""))) }
        }
        return items
            .filter { it.isNotBlank() }
            .map { it.replaceFirstChar(Char::uppercaseChar) }
            .take(MAX_ITEMS)
    }

    /** Ohne Markdown: Links werden zu ihrem Text, Hervorhebungen und Code-Zeichen fallen weg. */
    private fun plain(text: String): String =
        text
            .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")
            .replace(Regex("""[*_`]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun firstSentence(text: String): String {
        val end = Regex("""[.!?](\s|$)""").find(text)?.range?.first
        val sentence = if (end != null) text.substring(0, end) else text
        return if (sentence.length <= MAX_LENGTH) sentence else sentence.take(MAX_LENGTH - 1).trimEnd() + "…"
    }
}
