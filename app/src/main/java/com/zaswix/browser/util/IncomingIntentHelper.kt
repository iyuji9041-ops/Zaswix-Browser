package com.zaswix.browser.util

import android.app.SearchManager
import android.content.Intent
import com.zaswix.browser.model.OmniboxInputParser
import com.zaswix.browser.model.SearchEngine
import java.net.URI

data class IncomingIntentAction(
    val url: String,
    val standaloneWebApp: Boolean = false,
    val appTitle: String = "",
)

/**
 * Sanitizes and resolves external Android intents (VIEW, WEB_SEARCH, SEND text/plain)
 * while strictly blocking unsafe schemes (javascript:, external content:, and file:).
 */
object IncomingIntentHelper {

    private val SCHEME_PREFIX_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):.*")

    fun resolveIntent(
        intent: Intent?,
        searchEngine: SearchEngine,
        ownPackageName: String,
    ): IncomingIntentAction? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> {
                val rawUri = intent.dataString?.trim().orEmpty()
                val sanitized = rawUri.replace(Regex("[\\u0000-\\u001F]"), "")
                if (!isAllowedExternalUri(sanitized, ownPackageName)) return null
                val isWebApp = intent.getBooleanExtra(WebAppShortcutHelper.EXTRA_WEBAPP_MODE, false) &&
                    (sanitized.startsWith("https://", ignoreCase = true) || sanitized.startsWith("http://", ignoreCase = true))
                val realHost = extractAuthority(sanitized).substringAfter('@').substringBefore(':')
                val appTitle = if (isWebApp) realHost else ""
                IncomingIntentAction(
                    url = sanitized,
                    standaloneWebApp = isWebApp,
                    appTitle = appTitle,
                )
            }

            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY)?.trim().orEmpty()
                val fallbackUri = intent.dataString?.trim().orEmpty()
                resolveQueryOrText(
                    raw = query.ifEmpty { fallbackUri },
                    searchEngine = searchEngine,
                    ownPackageName = ownPackageName,
                    preferSearch = query.isNotEmpty(),
                )?.let { IncomingIntentAction(url = it) }
            }

            Intent.ACTION_SEND -> {
                val mimeType = intent.type
                if (mimeType != null && !mimeType.startsWith("text/", ignoreCase = true)) {
                    return null
                }
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                resolveQueryOrText(
                    raw = sharedText,
                    searchEngine = searchEngine,
                    ownPackageName = ownPackageName,
                    preferSearch = false,
                )?.let { IncomingIntentAction(url = it) }
            }

            else -> null
        }
    }

    internal fun resolveQueryOrText(
        raw: String,
        searchEngine: SearchEngine,
        ownPackageName: String,
        preferSearch: Boolean,
    ): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val cleanedForScheme = trimmed.replace(Regex("[\\u0000-\\u0020]"), "")
        val schemeMatch = SCHEME_PREFIX_REGEX.matchEntire(cleanedForScheme)
        if (schemeMatch != null) {
            // Explicit URI scheme present: validate strictly so javascript:, file:, and external
            // content: URIs can never be loaded via ACTION_SEND or ACTION_WEB_SEARCH.
            val sanitized = trimmed.replace(Regex("[\\u0000-\\u001F]"), "")
            return if (isAllowedExternalUri(sanitized, ownPackageName)) sanitized else null
        }

        if (!preferSearch && !trimmed.contains(" ") && OmniboxInputParser.isLikelyUrl(trimmed)) {
            return "https://$trimmed"
        }

        return searchEngine.buildSearchUrl(trimmed)
    }

    /**
     * Allows only http:, https:, and non-private content: URIs served by Zaswix's own FileProvider.
     * Rejects javascript:, file:, data:, and external content: providers to prevent local file/XSS leaks.
     */
    fun isAllowedExternalUri(rawUri: String, ownPackageName: String): Boolean {
        val cleaned = rawUri.trim()
        if (cleaned.isEmpty()) return false

        val noControl = cleaned.replace(Regex("[\\u0000-\\u0020]"), "")
        val scheme = SCHEME_PREFIX_REGEX.matchEntire(noControl)?.groupValues?.getOrNull(1)?.lowercase()
            ?: return false

        return when (scheme) {
            "http", "https" -> {
                val authority = extractAuthority(noControl)
                val host = authority.substringAfter('@').substringBefore(':')
                host.isNotBlank() && !host.contains('\\')
            }

            "content" -> {
                val authority = extractAuthority(noControl)
                val expectedAuthority = "$ownPackageName.fileprovider"
                val path = runCatching { URI(noControl).path.orEmpty() }.getOrDefault("")
                authority.equals(expectedAuthority, ignoreCase = true) &&
                    !path.contains("/private_downloads/", ignoreCase = true) &&
                    !path.contains("..")
            }

            // Explicitly reject javascript:, file:, data:, view-source:, etc. from external intents.
            else -> false
        }
    }

    private fun extractAuthority(uri: String): String {
        val parsed = runCatching { URI(uri).authority }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed
        val afterScheme = uri.substringAfter("://", "")
        if (afterScheme.isEmpty()) return ""
        return afterScheme
            .substringBefore('/')
            .substringBefore('\\')
            .substringBefore('?')
            .substringBefore('#')
    }
}
