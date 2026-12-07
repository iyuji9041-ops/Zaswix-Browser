package com.zaswix.browser.engine

import java.net.URI
import java.util.Locale

/**
 * Pure-Kotlin ad, tracker, and popunder/redirect classifier used by TabManager's
 * NavigationDelegate (blocking malicious redirects & popunder windows before they hijack
 * or freeze the active tab) alongside the WebExtension webRequest blocker.
 */
object AdBlockPolicy {

    private val AD_AND_POPUP_HOSTS = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "appnexus.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "casalemedia.com",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "adskeeper.com",
        "revcontent.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "propellerclick.com",
        "propu.sh",
        "adsterra.com",
        "adsterratools.com",
        "profitabledisplaynetwork.com",
        "topcreativeformat.com",
        "highperformanceformat.com",
        "exoclick.com",
        "exosrv.com",
        "realsrv.com",
        "trafficjunky.net",
        "juicyads.com",
        "clickadu.com",
        "hilltopads.net",
        "adcash.com",
        "acscdn.com",
        "onclkds.com",
        "onclickalgo.com",
        "bidgear.com",
        "adf.ly",
        "bc.vc",
        "ouo.io",
        "sh.st",
        "linkvertise.com",
        "shorte.st",
        "moatads.com",
        "scorecardresearch.com",
        "quantserve.com",
        "chartbeat.com",
        "adsafeprotected.com",
        "2mdn.net",
        "yieldmo.com",
        "teads.tv",
        "sharethrough.com",
        "smartadserver.com",
        "adform.net",
        "advertising.com",
        "media.net",
        "bidswitch.net",
        "lijit.com",
        "contextweb.com",
        "spotxchange.com",
        "springserve.com",
        "monetag.com",
        "alwingulla.com",
        "pushwhy.com",
        "notifpush.com",
        "galaksion.com",
        "richads.com",
        "push.house",
        "evadav.com",
        "admaven.com",
        "a-ads.com",
        "coinzilla.com",
    )

    private val POPUP_PATH_REGEX = Regex(
        "(/popunder|/popupad|/afu\\.php|/adclick|/clicktrack|/vast\\.xml|/vmap\\.xml|/prebid)",
        RegexOption.IGNORE_CASE,
    )

    private val SAFE_AUTH_AND_MEDIA_HOSTS = setOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "appleid.apple.com",
        "login.microsoftonline.com",
        "login.live.com",
        "github.com",
        "youtube.com",
        "youtu.be",
        "m.youtube.com",
        "google.com",
        "duckduckgo.com",
        "bing.com",
        "wikipedia.org",
    )

    fun extractHost(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        return runCatching { URI(trimmed).host?.lowercase(Locale.US)?.removePrefix("www.") }
            .getOrNull()
            .orEmpty()
    }

    fun matchesDomain(host: String, domain: String): Boolean {
        return host == domain || host.endsWith(".$domain")
    }

    fun isSameSite(firstHost: String, secondHost: String): Boolean {
        val a = firstHost.lowercase(Locale.US).removePrefix("www.")
        val b = secondHost.lowercase(Locale.US).removePrefix("www.")
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        val rootA = a.split('.').takeLast(2).joinToString(".")
        val rootB = b.split('.').takeLast(2).joinToString(".")
        return rootA.isNotEmpty() && rootA == rootB
    }

    fun isKnownAdHost(host: String): Boolean {
        val clean = host.lowercase(Locale.US).removePrefix("www.")
        if (clean.isEmpty()) return false
        return AD_AND_POPUP_HOSTS.any { matchesDomain(clean, it) }
    }

    /**
     * Returns true when [targetUrl] (triggered as a navigation or popup from [currentPageUrl])
     * should be blocked as an ad, popunder, or redirect trap.
     */
    fun shouldBlockNavigation(
        targetUrl: String,
        currentPageUrl: String,
        isNewWindow: Boolean,
    ): Boolean {
        val trimmed = targetUrl.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return false
        }
        val targetHost = extractHost(trimmed)
        if (targetHost.isEmpty()) return false
        if (SAFE_AUTH_AND_MEDIA_HOSTS.any { matchesDomain(targetHost, it) }) {
            return false
        }
        if (isKnownAdHost(targetHost)) {
            return true
        }
        val currentHost = extractHost(currentPageUrl)
        if (currentHost.isNotEmpty() && isSameSite(currentHost, targetHost)) {
            return false
        }
        val pathAndQuery = runCatching {
            val uri = URI(trimmed)
            (uri.path.orEmpty() + "?" + uri.rawQuery.orEmpty())
        }.getOrDefault("")
        if (isNewWindow && POPUP_PATH_REGEX.containsMatchIn(pathAndQuery)) {
            return true
        }
        return false
    }
}
