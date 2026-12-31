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

    private val MULTI_PART_PUBLIC_SUFFIXES = setOf(
        "co.uk", "org.uk", "gov.uk", "ac.uk", "co.in", "net.in", "org.in", "gov.in",
        "com.au", "net.au", "org.au", "co.jp", "ne.jp", "or.jp", "com.br", "co.nz",
        "github.io", "gitlab.io", "pages.dev", "vercel.app", "netlify.app", "appspot.com",
        "cloudfront.net", "azurewebsites.net", "herokuapp.com", "blogspot.com", "wordpress.com",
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

    private fun registrableRoot(host: String): String {
        val parts = host.split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return parts.joinToString(".")
        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        return if (lastTwo in MULTI_PART_PUBLIC_SUFFIXES && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    fun isSameSite(firstHost: String, secondHost: String): Boolean {
        val a = firstHost.lowercase(Locale.US).removePrefix("www.")
        val b = secondHost.lowercase(Locale.US).removePrefix("www.")
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        val rootA = registrableRoot(a)
        val rootB = registrableRoot(b)
        return rootA.isNotEmpty() && rootA == rootB
    }

    fun isKnownAdHost(host: String): Boolean {
        var candidate = host.lowercase(Locale.US).removePrefix("www.")
        if (candidate.isEmpty()) return false
        while (candidate.isNotEmpty()) {
            if (candidate in AD_AND_POPUP_HOSTS) return true
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot >= candidate.lastIndex) break
            candidate = candidate.substring(dot + 1)
        }
        return false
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
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val targetHost = uri.host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty()
        if (targetHost.isEmpty()) return false
        // Check explicit ad/tracker hosts BEFORE safe allowlist so adservice.google.com is blocked.
        if (isKnownAdHost(targetHost)) {
            return true
        }
        if (SAFE_AUTH_AND_MEDIA_HOSTS.any { matchesDomain(targetHost, it) }) {
            return false
        }
        val currentHost = extractHost(currentPageUrl)
        if (currentHost.isNotEmpty() && isSameSite(currentHost, targetHost)) {
            return false
        }
        val pathAndQuery = uri.path.orEmpty() + "?" + uri.rawQuery.orEmpty()
        if (isNewWindow && POPUP_PATH_REGEX.containsMatchIn(pathAndQuery)) {
            return true
        }
        return false
    }
}
