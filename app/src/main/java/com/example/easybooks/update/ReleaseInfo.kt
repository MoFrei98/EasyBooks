package com.example.easybooks.update

/** Ein Release auf GitHub, so weit es für Updates gebraucht wird. */
data class ReleaseInfo(
    val tag: String,
    val title: String,
    val notes: String,
    val preRelease: Boolean,
    val draft: Boolean,
    /** Download-Adresse der APK im Release oder `null`, wenn keine dabei ist. */
    val apkUrl: String?,
    val apkName: String?,
    val apkSize: Long,
    /** Wann das Release veröffentlicht wurde (ISO 8601, wie GitHub es liefert), sonst leer. */
    val published: String = "",
) {
    val version: AppVersion? get() = AppVersion.parse(tag)

    /** Die Neuheiten als Stichpunkte (siehe [ReleaseNotes]). */
    val highlights: List<String> get() = ReleaseNotes.highlights(notes)
}

object ReleaseSelector {

    /**
     * Das neueste Release, das als Update für [installed] in Frage kommt, oder `null`.
     *
     * Infrage kommen nur fertige Releases mit APK und lesbarer Versionsnummer im Tag. Vorab-
     * Releases (Testversionen) bekommt nur angeboten, wer selbst eine Testversion installiert
     * hat; alle anderen sehen ausschließlich normale Releases.
     */
    fun newest(releases: List<ReleaseInfo>, installed: AppVersion): ReleaseInfo? =
        releases
            .asSequence()
            .filter { !it.draft && it.apkUrl != null }
            .filter { installed.isPreRelease || !it.preRelease }
            .mapNotNull { release -> release.version?.let { it to release } }
            .filter { (version, _) -> installed.isPreRelease || !version.isPreRelease }
            .filter { (version, _) -> version > installed }
            .maxByOrNull { (version, _) -> version }
            ?.second
}
