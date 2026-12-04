package com.zaswix.browser

import com.zaswix.browser.data.BrowserPreferences
import com.zaswix.browser.data.HomepageShortcut
import com.zaswix.browser.data.PrivacyPreferences
import com.zaswix.browser.mozilla.MozillaComponentsCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FenixHomeCustomizationTest {

    @Test
    fun `default homepage preferences include pinned YouTube and DuckDuckGo shortcuts`() {
        val prefs = PrivacyPreferences()
        assertTrue(prefs.homepageShortcutsEnabled)
        assertTrue(prefs.homepageProtectionBadgeEnabled)
        assertTrue(prefs.homepageShortcuts.any { it.url == "https://m.youtube.com" })
        assertTrue(prefs.homepageShortcuts.any { it.url == "https://duckduckgo.com" })
    }

    @Test
    fun `homepage shortcuts encode and parse roundtrip preserves valid entries and empty list`() {
        val items = listOf(
            HomepageShortcut(id = "s1", title = "YouTube", url = "https://m.youtube.com"),
            HomepageShortcut(id = "s2", title = "DuckDuckGo", url = "https://duckduckgo.com"),
        )
        val encoded = BrowserPreferences.encodeHomepageShortcuts(items)
        val decoded = BrowserPreferences.parseHomepageShortcuts(encoded)
        assertEquals(2, decoded.size)
        assertEquals("YouTube", decoded[0].title)
        assertEquals("https://duckduckgo.com", decoded[1].url)

        assertTrue(BrowserPreferences.parseHomepageShortcuts("[]").isEmpty())
        assertEquals(
            BrowserPreferences.DEFAULT_HOMEPAGE_SHORTCUTS.size,
            BrowserPreferences.parseHomepageShortcuts(null).size,
        )
    }

    @Test
    fun `buildIconRequest adds favicon and touch-icon candidates including desktop fallbacks`() {
        val ytRequest = MozillaComponentsCore.buildIconRequest("https://m.youtube.com", isPrivate = false)
        assertFalse(ytRequest.isPrivate)
        val resourceUrls = ytRequest.resources.map { it.url }
        assertTrue(resourceUrls.contains("https://m.youtube.com/apple-touch-icon.png"))
        assertTrue(resourceUrls.contains("https://m.youtube.com/favicon.ico"))
        assertTrue(resourceUrls.contains("https://www.youtube.com/apple-touch-icon.png"))
        assertTrue(resourceUrls.contains("https://www.youtube.com/favicon.ico"))

        val wikiRequest = MozillaComponentsCore.buildIconRequest("https://en.m.wikipedia.org", isPrivate = true)
        assertTrue(wikiRequest.isPrivate)
        assertTrue(wikiRequest.resources.any { it.url == "https://en.wikipedia.org/favicon.ico" })
    }
}
