package com.jarvislite.app

import com.jarvislite.app.executor.AppMatcher
import com.jarvislite.app.executor.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppMatcherTest {

    private val apps = listOf(
        InstalledApp("YouTube", "com.google.android.youtube"),
        InstalledApp("WhatsApp", "com.whatsapp"),
        InstalledApp("Instagram", "com.instagram.android"),
        InstalledApp("Spotify", "com.spotify.music"),
        InstalledApp("Camera", "com.android.camera2"),
        InstalledApp("Google Maps", "com.google.android.apps.maps"),
        InstalledApp("Settings", "com.android.settings")
    )

    @Test
    fun matchesExactNameCaseInsensitively() {
        val match = AppMatcher.findBestMatch("youtube", apps)
        assertNotNull(match)
        assertEquals("com.google.android.youtube", match!!.app.packageName)
        assertEquals(100, match.score)
    }

    @Test
    fun matchesHinglishShorthandAliases() {
        assertEquals("com.google.android.youtube", AppMatcher.findBestMatch("yt", apps)?.app?.packageName)
        assertEquals("com.whatsapp", AppMatcher.findBestMatch("wa", apps)?.app?.packageName)
        assertEquals("com.instagram.android", AppMatcher.findBestMatch("insta", apps)?.app?.packageName)
    }

    @Test
    fun matchesHindiDevanagariAppNames() {
        assertEquals("com.google.android.youtube", AppMatcher.findBestMatch("यूट्यूब खोलो", apps)?.app?.packageName)
        assertEquals("com.whatsapp", AppMatcher.findBestMatch("व्हाट्सएप", apps)?.app?.packageName)
        assertEquals("com.instagram.android", AppMatcher.findBestMatch("इंस्टाग्राम ऐप", apps)?.app?.packageName)
        assertEquals("com.android.settings", AppMatcher.findBestMatch("सेटिंग्स", apps)?.app?.packageName)
    }

    @Test
    fun matchesFuzzyTypo() {
        assertEquals("com.whatsapp", AppMatcher.findBestMatch("whatsap", apps)?.app?.packageName)
        assertEquals("com.spotify.music", AppMatcher.findBestMatch("spotfy", apps)?.app?.packageName)
    }

    @Test
    fun returnsNullForUnrelatedQuery() {
        assertNull(AppMatcher.findBestMatch("zzzzunknownapp", apps))
    }
}
