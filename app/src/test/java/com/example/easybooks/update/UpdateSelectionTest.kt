package com.example.easybooks.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSelectionTest {

    private fun v(text: String) = AppVersion.parse(text)!!

    private fun release(tag: String, pre: Boolean = false, apk: Boolean = true, draft: Boolean = false) =
        ReleaseInfo(
            tag = tag, title = tag, notes = "", preRelease = pre, draft = draft,
            apkUrl = if (apk) "https://example.invalid/$tag.apk" else null,
            apkName = if (apk) "EasyBooks.apk" else null, apkSize = 1,
        )

    @Test
    fun parsesTagsAndVersionNames() {
        assertEquals(listOf(1, 6, 1), v("v1.6.1").numbers)
        assertEquals(listOf(1, 7), v("1.7").numbers)
        assertEquals(listOf("test", "2"), v("v1.7-test.2").preRelease)
        assertNull(AppVersion.parse("ios-v1.1"))
        assertNull(AppVersion.parse("obsidian-0.1.0"))
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse(null))
    }

    @Test
    fun comparesLikeSemanticVersions() {
        assertTrue(v("1.6.1") > v("1.6"))
        assertEquals(0, v("1.7").compareTo(v("1.7.0")))
        assertTrue(v("1.7") > v("1.7-test.3"))
        assertTrue(v("1.7-test.10") > v("1.7-test.2"))
        assertTrue(v("1.7-test.1") > v("1.6.1"))
        assertTrue(v("1.10") > v("1.9"))
        assertTrue(v("1.7-beta") > v("1.7-alpha"))
        assertTrue(v("1.7-test.2.1") > v("1.7-test.2"))
    }

    @Test
    fun normalVersionsOnlySeeNormalReleases() {
        val releases = listOf(
            release("v1.6"), release("v1.6.1"), release("v1.7-test.2", pre = true), release("ios-v1.1", pre = true),
        )
        assertNull(ReleaseSelector.newest(releases, v("1.6.1")))
        assertEquals("v1.6.1", ReleaseSelector.newest(releases, v("1.6"))?.tag)
    }

    @Test
    fun testVersionsAlsoSeeTestReleases() {
        val releases = listOf(release("v1.6.1"), release("v1.7-test.2", pre = true), release("v1.7-test.3", pre = true))
        assertEquals("v1.7-test.3", ReleaseSelector.newest(releases, v("1.7-test.1"))?.tag)
        assertNull(ReleaseSelector.newest(releases, v("1.7-test.3")))
        // Die fertige Version löst die Testversionen ab.
        assertEquals("v1.7", ReleaseSelector.newest(releases + release("v1.7"), v("1.7-test.3"))?.tag)
    }

    @Test
    fun skipsDraftsReleasesWithoutApkAndOlderVersions() {
        val releases = listOf(release("v1.8", draft = true), release("v1.7.1", apk = false), release("v1.5"))
        assertNull(ReleaseSelector.newest(releases, v("1.6.1")))
        assertFalse(v("1.5") > v("1.6.1"))
    }
}

class ReleaseNotesTest {
    @Test
    fun removesMarkdown() {
        val notes = com.example.easybooks.ui.settings.plainNotes(
            "**Install:** see [Install on Android](https://example.invalid).\r\n\r\n> **Coming from 1.5?** Uninstall first.\n\n- Fixed `H`"
        )
        assertEquals("Install: see Install on Android.\n\nComing from 1.5? Uninstall first.\n\n• Fixed H", notes)
    }
}
