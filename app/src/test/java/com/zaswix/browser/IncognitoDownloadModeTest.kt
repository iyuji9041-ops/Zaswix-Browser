package com.zaswix.browser

import com.zaswix.browser.data.IncognitoDownloadMode
import com.zaswix.browser.data.PrivacyPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class IncognitoDownloadModeTest {

    @Test
    fun `default preference asks user before storing incognito downloads`() {
        val prefs = PrivacyPreferences()
        assertEquals(IncognitoDownloadMode.ASK, prefs.incognitoDownloadMode)
    }

    @Test
    fun `fromId parses valid modes and falls back to ASK`() {
        assertEquals(IncognitoDownloadMode.ASK, IncognitoDownloadMode.fromId("ask"))
        assertEquals(IncognitoDownloadMode.PUBLIC, IncognitoDownloadMode.fromId("public"))
        assertEquals(IncognitoDownloadMode.PRIVATE, IncognitoDownloadMode.fromId("private"))
        assertEquals(IncognitoDownloadMode.ASK, IncognitoDownloadMode.fromId(null))
        assertEquals(IncognitoDownloadMode.ASK, IncognitoDownloadMode.fromId(""))
        assertEquals(IncognitoDownloadMode.ASK, IncognitoDownloadMode.fromId("unknown"))
    }
}
