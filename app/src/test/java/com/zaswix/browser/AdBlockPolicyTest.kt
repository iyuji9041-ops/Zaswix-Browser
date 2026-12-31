package com.zaswix.browser

import com.zaswix.browser.engine.AdBlockPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockPolicyTest {

    @Test
    fun `blocks ad network hosts and popunder traps while allowing same-site and auth links`() {
        assertTrue(
            AdBlockPolicy.shouldBlockNavigation(
                targetUrl = "https://cdn.popads.net/pop.js",
                currentPageUrl = "https://movies-site.example/watch/123",
                isNewWindow = true,
            ),
        )
        assertTrue(
            AdBlockPolicy.shouldBlockNavigation(
                targetUrl = "https://unknown-tracker.example/popunder?click=1",
                currentPageUrl = "https://movies-site.example/watch/123",
                isNewWindow = true,
            ),
        )
        assertFalse(
            AdBlockPolicy.shouldBlockNavigation(
                targetUrl = "https://movies-site.example/movie/456",
                currentPageUrl = "https://movies-site.example/home",
                isNewWindow = true,
            ),
        )
        assertFalse(
            AdBlockPolicy.shouldBlockNavigation(
                targetUrl = "https://accounts.google.com/o/oauth2/auth",
                currentPageUrl = "https://someapp.example/login",
                isNewWindow = true,
            ),
        )
        assertTrue(
            AdBlockPolicy.shouldBlockNavigation(
                targetUrl = "https://adservice.google.com/adsid/google/ui",
                currentPageUrl = "https://news.example/article",
                isNewWindow = true,
            ),
        )
        assertFalse(AdBlockPolicy.isSameSite("victim.github.io", "attacker.github.io"))
        assertFalse(AdBlockPolicy.isSameSite("a.co.uk", "b.co.uk"))
        assertTrue(AdBlockPolicy.isSameSite("m.example.co.uk", "www.example.co.uk"))
    }
}
