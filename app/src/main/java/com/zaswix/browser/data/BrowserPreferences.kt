package com.zaswix.browser.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zaswix.browser.model.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.browserPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zaswix_browser_prefs",
)

enum class SitePermissionSetting {
    ASK,
    ALLOW,
    BLOCK,
}

enum class SiteTrackingProtectionLevel {
    STRICT,
    STANDARD,
    OFF,
}

enum class AutoplayPolicy(val id: String) {
    ALLOW_ALL("allow_all"),
    BLOCK_AUDIBLE("block_audible"),
    BLOCK_ALL("block_all"),
    ;

    companion object {
        fun fromId(raw: String?): AutoplayPolicy {
            return entries.firstOrNull { it.id == raw } ?: BLOCK_AUDIBLE
        }
    }
}

data class SiteSettings(
    val host: String = "",
    val camera: SitePermissionSetting = SitePermissionSetting.ASK,
    val microphone: SitePermissionSetting = SitePermissionSetting.ASK,
    val location: SitePermissionSetting = SitePermissionSetting.ASK,
    val notifications: SitePermissionSetting = SitePermissionSetting.ASK,
    // Popups are blocked by default unless explicitly allowed for a host.
    val popups: SitePermissionSetting = SitePermissionSetting.BLOCK,
    val desktopMode: Boolean? = null,
    val javascriptEnabled: Boolean = true,
    val trackingProtection: SiteTrackingProtectionLevel = SiteTrackingProtectionLevel.STRICT,
    val hideMediaDownloadButton: Boolean = false,
    val textSizePercent: Int? = null,
)

enum class DohMode(val id: String) {
    OFF("off"),
    FIRST("first"),
    ONLY("only"),
    ;

    companion object {
        fun fromId(raw: String?): DohMode? = entries.firstOrNull { it.id == raw }
    }
}

enum class IncognitoDownloadMode(val id: String) {
    ASK("ask"),
    PUBLIC("public"),
    PRIVATE("private"),
    ;

    companion object {
        fun fromId(raw: String?): IncognitoDownloadMode =
            entries.firstOrNull { it.id == raw } ?: ASK
    }
}

enum class DohProvider(
    val id: String,
    val displayName: String,
    val uri: String,
) {
    MULLVAD("mullvad", "Mullvad", "https://dns.mullvad.net/dns-query"),
    CLOUDFLARE("cloudflare", "Cloudflare", "https://mozilla.cloudflare-dns.com/dns-query"),
    QUAD9("quad9", "Quad9", "https://dns.quad9.net/dns-query"),
    ADGUARD("adguard", "AdGuard", "https://dns.adguard-dns.com/dns-query"),
    GOOGLE("google", "Google", "https://dns.google/dns-query"),
    CUSTOM("custom", "Custom", ""),
    ;

    companion object {
        fun fromId(raw: String?): DohProvider = entries.firstOrNull { it.id == raw } ?: MULLVAD
    }
}

data class HomepageShortcut(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
)

data class PrivacyPreferences(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val httpsOnlyEnabled: Boolean = true,
    val dohEnabled: Boolean = false,
    val dohMode: DohMode = DohMode.OFF,
    val dohProvider: DohProvider = DohProvider.MULLVAD,
    val dohCustomUrl: String = "",
    val darkReaderEnabled: Boolean = false,
    val searchSuggestionsEnabled: Boolean = true,
    val passwordSavingEnabled: Boolean = true,
    val mediaDownloadButtonEnabled: Boolean = true,
    val mediaButtonAfterPlaybackOnly: Boolean = false,
    val mediaButtonSnapRight: Boolean = true,
    val mediaButtonVerticalFraction: Float = 0.72f,
    val autoplayPolicy: AutoplayPolicy = AutoplayPolicy.BLOCK_AUDIBLE,
    val backgroundPlaybackEnabled: Boolean = true,
    val textSizePercent: Int = 100,
    val firefoxUiEnabled: Boolean = false,
    val toolbarAtTop: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val openLinksInSameTab: Boolean = true,
    val incognitoDownloadMode: IncognitoDownloadMode = IncognitoDownloadMode.ASK,
    val homepageShortcutsEnabled: Boolean = true,
    val homepageProtectionBadgeEnabled: Boolean = true,
    val homepageShortcuts: List<HomepageShortcut> = BrowserPreferences.DEFAULT_HOMEPAGE_SHORTCUTS,
    val siteSettingsByHost: Map<String, SiteSettings> = emptyMap(),
) {
    fun siteSettingsFor(urlOrHost: String): SiteSettings {
        val normalized = BrowserPreferences.normalizeSiteHost(urlOrHost)
        if (normalized.isEmpty()) return SiteSettings()
        return siteSettingsByHost[normalized] ?: SiteSettings(host = normalized)
    }
}

class BrowserPreferences(context: Context) {
    private val dataStore = context.applicationContext.browserPreferencesDataStore

    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine_id")
        val HTTPS_ONLY = booleanPreferencesKey("https_only_enabled")
        val DOH_ENABLED = booleanPreferencesKey("doh_enabled")
        val DOH_MODE = stringPreferencesKey("doh_mode")
        val DOH_PROVIDER = stringPreferencesKey("doh_provider")
        val DOH_CUSTOM_URL = stringPreferencesKey("doh_custom_url")
        val DARK_READER = booleanPreferencesKey("dark_reader_enabled")
        val SEARCH_SUGGESTIONS = booleanPreferencesKey("search_suggestions_enabled")
        val PASSWORD_SAVING = booleanPreferencesKey("password_saving_enabled")
        val MEDIA_BUTTON_ENABLED = booleanPreferencesKey("media_download_button_enabled")
        val MEDIA_BUTTON_AFTER_PLAYBACK = booleanPreferencesKey("media_button_after_playback_only")
        val MEDIA_BUTTON_SNAP_RIGHT = booleanPreferencesKey("media_button_snap_right")
        val MEDIA_BUTTON_Y_FRACTION = floatPreferencesKey("media_button_vertical_fraction")
        val AUTOPLAY_POLICY = stringPreferencesKey("media_autoplay_policy")
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("media_background_playback")
        val TEXT_SIZE_PERCENT = androidx.datastore.preferences.core.intPreferencesKey("global_text_size_percent")
        val FIREFOX_UI_ENABLED = booleanPreferencesKey("firefox_ui_enabled")
        val TOOLBAR_AT_TOP = booleanPreferencesKey("toolbar_at_top")
        val AD_BLOCKER_ENABLED = booleanPreferencesKey("ad_blocker_enabled")
        val OPEN_LINKS_IN_SAME_TAB = booleanPreferencesKey("open_links_in_same_tab")
        val INCOGNITO_DOWNLOAD_MODE = stringPreferencesKey("incognito_download_mode")
        val HOMEPAGE_SHORTCUTS_ENABLED = booleanPreferencesKey("homepage_shortcuts_enabled")
        val HOMEPAGE_PROTECTION_BADGE_ENABLED = booleanPreferencesKey("homepage_protection_badge_enabled")
        val HOMEPAGE_SHORTCUTS_JSON = stringPreferencesKey("homepage_shortcuts_json")
        val SITE_SETTINGS_JSON = stringPreferencesKey("site_settings_json")
    }

    val preferencesFlow: Flow<PrivacyPreferences> = dataStore.data.map { prefs ->
        // Default DoH to OFF (fast native system DNS) so slow mobile DoH endpoints never stall searches
        // unless the user explicitly enables DoH and picks a provider.
        val resolvedDohMode = DohMode.fromId(prefs[Keys.DOH_MODE])
            ?: DohMode.OFF
        val resolvedProvider = DohProvider.fromId(prefs[Keys.DOH_PROVIDER])
        val customUrl = prefs[Keys.DOH_CUSTOM_URL].orEmpty().trim()
        PrivacyPreferences(
            searchEngine = SearchEngine.fromId(prefs[Keys.SEARCH_ENGINE]),
            httpsOnlyEnabled = prefs[Keys.HTTPS_ONLY] ?: true,
            dohEnabled = resolvedDohMode != DohMode.OFF,
            dohMode = resolvedDohMode,
            dohProvider = resolvedProvider,
            dohCustomUrl = customUrl,
            darkReaderEnabled = prefs[Keys.DARK_READER] ?: false,
            searchSuggestionsEnabled = prefs[Keys.SEARCH_SUGGESTIONS] ?: true,
            passwordSavingEnabled = prefs[Keys.PASSWORD_SAVING] ?: true,
            mediaDownloadButtonEnabled = prefs[Keys.MEDIA_BUTTON_ENABLED] ?: true,
            mediaButtonAfterPlaybackOnly = prefs[Keys.MEDIA_BUTTON_AFTER_PLAYBACK] ?: false,
            mediaButtonSnapRight = prefs[Keys.MEDIA_BUTTON_SNAP_RIGHT] ?: true,
            mediaButtonVerticalFraction = (prefs[Keys.MEDIA_BUTTON_Y_FRACTION] ?: 0.72f).coerceIn(0.12f, 0.85f),
            autoplayPolicy = AutoplayPolicy.fromId(prefs[Keys.AUTOPLAY_POLICY]),
            backgroundPlaybackEnabled = prefs[Keys.BACKGROUND_PLAYBACK] ?: true,
            textSizePercent = (prefs[Keys.TEXT_SIZE_PERCENT] ?: 100).coerceIn(75, 200),
            firefoxUiEnabled = prefs[Keys.FIREFOX_UI_ENABLED] ?: false,
            toolbarAtTop = prefs[Keys.TOOLBAR_AT_TOP] ?: true,
            adBlockerEnabled = prefs[Keys.AD_BLOCKER_ENABLED] ?: true,
            openLinksInSameTab = prefs[Keys.OPEN_LINKS_IN_SAME_TAB] ?: true,
            incognitoDownloadMode = IncognitoDownloadMode.fromId(prefs[Keys.INCOGNITO_DOWNLOAD_MODE]),
            homepageShortcutsEnabled = prefs[Keys.HOMEPAGE_SHORTCUTS_ENABLED] ?: true,
            homepageProtectionBadgeEnabled = prefs[Keys.HOMEPAGE_PROTECTION_BADGE_ENABLED] ?: true,
            homepageShortcuts = parseHomepageShortcuts(prefs[Keys.HOMEPAGE_SHORTCUTS_JSON]),
            siteSettingsByHost = parseSiteSettingsMap(prefs[Keys.SITE_SETTINGS_JSON]),
        )
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_ENGINE] = engine.id
        }
    }

    suspend fun setHttpsOnlyEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HTTPS_ONLY] = enabled
        }
    }

    suspend fun setDohEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DOH_ENABLED] = enabled
            prefs[Keys.DOH_MODE] = if (enabled) DohMode.FIRST.id else DohMode.OFF.id
        }
    }

    suspend fun setDohConfig(mode: DohMode, provider: DohProvider, customUrl: String) {
        val cleanCustom = sanitizeDohUrl(customUrl)
        dataStore.edit { prefs ->
            prefs[Keys.DOH_MODE] = mode.id
            prefs[Keys.DOH_ENABLED] = mode != DohMode.OFF
            prefs[Keys.DOH_PROVIDER] = provider.id
            prefs[Keys.DOH_CUSTOM_URL] = cleanCustom
        }
    }

    suspend fun setDarkReaderEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DARK_READER] = enabled
        }
    }

    suspend fun setSearchSuggestionsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_SUGGESTIONS] = enabled
        }
    }

    suspend fun setPasswordSavingEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.PASSWORD_SAVING] = enabled
        }
    }

    suspend fun setAutoplayPolicy(policy: AutoplayPolicy) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTOPLAY_POLICY] = policy.id
        }
    }

    suspend fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_PLAYBACK] = enabled
        }
    }

    suspend fun setTextSizePercent(percent: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.TEXT_SIZE_PERCENT] = percent.coerceIn(75, 200)
        }
    }

    suspend fun setFirefoxUiEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.FIREFOX_UI_ENABLED] = enabled
        }
    }

    suspend fun setToolbarAtTop(atTop: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.TOOLBAR_AT_TOP] = atTop
        }
    }

    suspend fun setAdBlockerEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AD_BLOCKER_ENABLED] = enabled
        }
    }

    suspend fun setOpenLinksInSameTab(sameTab: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.OPEN_LINKS_IN_SAME_TAB] = sameTab
        }
    }

    suspend fun setIncognitoDownloadMode(mode: IncognitoDownloadMode) {
        dataStore.edit { prefs ->
            prefs[Keys.INCOGNITO_DOWNLOAD_MODE] = mode.id
        }
    }

    suspend fun setHomepageShortcutsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HOMEPAGE_SHORTCUTS_ENABLED] = enabled
        }
    }

    suspend fun setHomepageProtectionBadgeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HOMEPAGE_PROTECTION_BADGE_ENABLED] = enabled
        }
    }

    suspend fun addHomepageShortcut(title: String, rawUrl: String) {
        val cleanUrl = sanitizeShortcutUrl(rawUrl) ?: return
        val cleanTitle = title.trim().ifEmpty { normalizeSiteHost(cleanUrl).ifEmpty { cleanUrl } }
        dataStore.edit { prefs ->
            val current = parseHomepageShortcuts(prefs[Keys.HOMEPAGE_SHORTCUTS_JSON]).toMutableList()
            if (current.none { it.url.equals(cleanUrl, ignoreCase = true) }) {
                current.add(HomepageShortcut(title = cleanTitle, url = cleanUrl))
                prefs[Keys.HOMEPAGE_SHORTCUTS_JSON] = encodeHomepageShortcuts(current)
            }
        }
    }

    suspend fun removeHomepageShortcut(id: String) {
        dataStore.edit { prefs ->
            val current = parseHomepageShortcuts(prefs[Keys.HOMEPAGE_SHORTCUTS_JSON])
            val updated = current.filterNot { it.id == id }
            prefs[Keys.HOMEPAGE_SHORTCUTS_JSON] = encodeHomepageShortcuts(updated)
        }
    }

    suspend fun resetHomepageShortcuts() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.HOMEPAGE_SHORTCUTS_JSON)
        }
    }

    suspend fun setMediaDownloadButtonEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MEDIA_BUTTON_ENABLED] = enabled
        }
    }

    suspend fun setMediaButtonAfterPlaybackOnly(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MEDIA_BUTTON_AFTER_PLAYBACK] = enabled
        }
    }

    suspend fun setMediaButtonPosition(snapRight: Boolean, verticalFraction: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.MEDIA_BUTTON_SNAP_RIGHT] = snapRight
            prefs[Keys.MEDIA_BUTTON_Y_FRACTION] = verticalFraction.coerceIn(0.12f, 0.85f)
        }
    }

    suspend fun updateSiteSettings(
        urlOrHost: String,
        transform: (SiteSettings) -> SiteSettings,
    ) {
        val host = normalizeSiteHost(urlOrHost)
        if (host.isEmpty()) return
        dataStore.edit { prefs ->
            val currentMap = parseSiteSettingsMap(prefs[Keys.SITE_SETTINGS_JSON]).toMutableMap()
            val existing = currentMap[host] ?: SiteSettings(host = host)
            currentMap[host] = transform(existing).copy(host = host)
            prefs[Keys.SITE_SETTINGS_JSON] = encodeSiteSettingsMap(currentMap)
        }
    }

    suspend fun resetSiteSettings(urlOrHost: String) {
        val host = normalizeSiteHost(urlOrHost)
        if (host.isEmpty()) return
        dataStore.edit { prefs ->
            val currentMap = parseSiteSettingsMap(prefs[Keys.SITE_SETTINGS_JSON]).toMutableMap()
            currentMap.remove(host)
            prefs[Keys.SITE_SETTINGS_JSON] = encodeSiteSettingsMap(currentMap)
        }
    }

    internal suspend fun restoreFromBackup(restored: PrivacyPreferences) {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_ENGINE] = restored.searchEngine.id
            prefs[Keys.HTTPS_ONLY] = restored.httpsOnlyEnabled
            prefs[Keys.DOH_ENABLED] = restored.dohMode != DohMode.OFF
            prefs[Keys.DOH_MODE] = restored.dohMode.id
            prefs[Keys.DOH_PROVIDER] = restored.dohProvider.id
            prefs[Keys.DOH_CUSTOM_URL] = sanitizeDohUrl(restored.dohCustomUrl)
            prefs[Keys.DARK_READER] = restored.darkReaderEnabled
            prefs[Keys.SEARCH_SUGGESTIONS] = restored.searchSuggestionsEnabled
            prefs[Keys.PASSWORD_SAVING] = restored.passwordSavingEnabled
            prefs[Keys.MEDIA_BUTTON_ENABLED] = restored.mediaDownloadButtonEnabled
            prefs[Keys.MEDIA_BUTTON_AFTER_PLAYBACK] = restored.mediaButtonAfterPlaybackOnly
            prefs[Keys.AUTOPLAY_POLICY] = restored.autoplayPolicy.id
            prefs[Keys.BACKGROUND_PLAYBACK] = restored.backgroundPlaybackEnabled
            prefs[Keys.TEXT_SIZE_PERCENT] = restored.textSizePercent.coerceIn(75, 200)
            prefs[Keys.FIREFOX_UI_ENABLED] = restored.firefoxUiEnabled
            prefs[Keys.TOOLBAR_AT_TOP] = restored.toolbarAtTop
            prefs[Keys.AD_BLOCKER_ENABLED] = restored.adBlockerEnabled
            prefs[Keys.OPEN_LINKS_IN_SAME_TAB] = restored.openLinksInSameTab
            prefs[Keys.INCOGNITO_DOWNLOAD_MODE] = restored.incognitoDownloadMode.id
            val currentSiteMap = parseSiteSettingsMap(prefs[Keys.SITE_SETTINGS_JSON]).toMutableMap()
            restored.siteSettingsByHost.forEach { (host, settings) ->
                val cleanHost = normalizeSiteHost(host)
                if (cleanHost.isNotEmpty()) {
                    currentSiteMap[cleanHost] = settings.copy(host = cleanHost)
                }
            }
            prefs[Keys.SITE_SETTINGS_JSON] = encodeSiteSettingsMap(currentSiteMap)
        }
    }

    companion object {
        val DEFAULT_HOMEPAGE_SHORTCUTS: List<HomepageShortcut> = listOf(
            HomepageShortcut(id = "default_youtube", title = "YouTube", url = "https://m.youtube.com"),
            HomepageShortcut(id = "default_duckduckgo", title = "DuckDuckGo", url = "https://duckduckgo.com"),
            HomepageShortcut(id = "default_google", title = "Google", url = "https://www.google.com"),
            HomepageShortcut(id = "default_wikipedia", title = "Wikipedia", url = "https://en.m.wikipedia.org"),
            HomepageShortcut(id = "default_github", title = "GitHub", url = "https://github.com"),
            HomepageShortcut(id = "default_bing", title = "Bing", url = "https://www.bing.com"),
            HomepageShortcut(id = "default_amazon", title = "Amazon", url = "https://www.amazon.com"),
            HomepageShortcut(id = "default_reddit", title = "Reddit", url = "https://www.reddit.com"),
        )

        internal fun parseHomepageShortcuts(rawJson: String?): List<HomepageShortcut> {
            if (rawJson == null) return DEFAULT_HOMEPAGE_SHORTCUTS
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return emptyList()
            return runCatching {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = sanitizeShortcutUrl(obj.optString("url")) ?: continue
                        val id = obj.optString("id").trim().ifEmpty { UUID.randomUUID().toString() }
                        val title = obj.optString("title").trim().ifEmpty {
                            normalizeSiteHost(url).ifEmpty { url }
                        }
                        add(HomepageShortcut(id = id, title = title, url = url))
                    }
                }
            }.getOrDefault(DEFAULT_HOMEPAGE_SHORTCUTS)
        }

        internal fun encodeHomepageShortcuts(items: List<HomepageShortcut>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("title", item.title)
                        .put("url", item.url),
                )
            }
            return arr.toString()
        }

        private fun sanitizeShortcutUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null
            val hasExplicitScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(trimmed)
            val candidate = when {
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                hasExplicitScheme -> return null
                else -> "https://$trimmed"
            }
            val parsed = runCatching { java.net.URI(candidate) }.getOrNull() ?: return null
            val scheme = parsed.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return null
            val host = parsed.host?.trim().orEmpty()
            return if (host.isNotEmpty()) candidate else null
        }

        internal fun parseSiteSettingsMap(rawJson: String?): Map<String, SiteSettings> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(rawJson)
                buildMap {
                    val keys = root.keys()
                    while (keys.hasNext()) {
                        val host = keys.next()
                        val obj = root.optJSONObject(host) ?: continue
                        put(
                            host,
                            SiteSettings(
                                host = host,
                                camera = parsePerm(obj.optString("camera"), SitePermissionSetting.ASK),
                                microphone = parsePerm(obj.optString("microphone"), SitePermissionSetting.ASK),
                                location = parsePerm(obj.optString("location"), SitePermissionSetting.ASK),
                                notifications = parsePerm(obj.optString("notifications"), SitePermissionSetting.ASK),
                                popups = parsePerm(obj.optString("popups"), SitePermissionSetting.BLOCK),
                                desktopMode = if (obj.has("desktopMode") && !obj.isNull("desktopMode")) {
                                    obj.optBoolean("desktopMode")
                                } else {
                                    null
                                },
                                javascriptEnabled = obj.optBoolean("javascriptEnabled", true),
                                trackingProtection = parseEtp(obj.optString("trackingProtection")),
                                hideMediaDownloadButton = obj.optBoolean("hideMediaDownloadButton", false),
                                textSizePercent = if (obj.has("textSizePercent") && !obj.isNull("textSizePercent")) {
                                    obj.optInt("textSizePercent").coerceIn(75, 200)
                                } else {
                                    null
                                },
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyMap())
        }

        internal fun encodeSiteSettingsMap(map: Map<String, SiteSettings>): String {
            val root = JSONObject()
            map.forEach { (host, s) ->
                val obj = JSONObject()
                    .put("camera", s.camera.name)
                    .put("microphone", s.microphone.name)
                    .put("location", s.location.name)
                    .put("notifications", s.notifications.name)
                    .put("popups", s.popups.name)
                    .put("javascriptEnabled", s.javascriptEnabled)
                    .put("trackingProtection", s.trackingProtection.name)
                    .put("hideMediaDownloadButton", s.hideMediaDownloadButton)
                if (s.desktopMode != null) {
                    obj.put("desktopMode", s.desktopMode)
                }
                if (s.textSizePercent != null) {
                    obj.put("textSizePercent", s.textSizePercent.coerceIn(75, 200))
                }
                root.put(host, obj)
            }
            return root.toString()
        }

        private fun parsePerm(value: String?, fallback: SitePermissionSetting): SitePermissionSetting {
            if (value.isNullOrBlank()) return fallback
            return runCatching { SitePermissionSetting.valueOf(value) }.getOrDefault(fallback)
        }

        private fun parseEtp(value: String?): SiteTrackingProtectionLevel {
            if (value.isNullOrBlank()) return SiteTrackingProtectionLevel.STRICT
            return runCatching { SiteTrackingProtectionLevel.valueOf(value) }
                .getOrDefault(SiteTrackingProtectionLevel.STRICT)
        }

        fun sanitizeDohUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return ""
            val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return ""
            return if (parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()) {
                trimmed
            } else {
                ""
            }
        }

        fun resolveEffectiveDohUri(provider: DohProvider, customUrl: String): String {
            return if (provider == DohProvider.CUSTOM) {
                sanitizeDohUrl(customUrl).ifEmpty { DohProvider.MULLVAD.uri }
            } else {
                provider.uri
            }
        }

        fun normalizeSiteHost(urlOrHost: String): String {
            val trimmed = urlOrHost.trim()
            if (trimmed.isEmpty()) return ""
            val parsedHost = runCatching { Uri.parse(trimmed).host }.getOrNull()
            return (parsedHost?.takeIf { it.isNotBlank() } ?: trimmed)
                .lowercase()
                .removePrefix("www.")
        }
    }
}
