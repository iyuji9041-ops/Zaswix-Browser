package com.zaswix.browser.engine

import android.content.Context
import android.webkit.MimeTypeMap
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import com.zaswix.browser.data.AudioTrackOption
import com.zaswix.browser.data.HlsVariant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URI
import java.util.Locale
import kotlin.math.roundToLong

data class YtDlpExtractedMetadata(
    val title: String,
    val posterUrl: String,
    val durationSeconds: Double,
    val variants: List<HlsVariant>,
    val availableSubtitles: List<String> = emptyList(),
    val availableAudioTracks: List<AudioTrackOption> = emptyList(),
)

data class YtDlpDownloadOptions(
    val includeSubtitles: Boolean = false,
    val subtitleLanguages: String = "en,.*-orig",
    val embedThumbnail: Boolean = true,
    val downloadSections: String = "",
    val forceKeyframesAtCuts: Boolean = false,
    val audioTrackSelectors: List<String> = emptyList(),
)

data class YtDlpProgressUpdate(
    val percent: Int,
    val stagingBytes: Long,
    val reportedTotalBytes: Long = -1L,
    val speedLabel: String = "",
    val etaSeconds: Long = -1L,
    val stageLabel: String = "",
)

data class YtDlpDownloadResult(
    val outputFile: File,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
)

enum class YtDlpUpdateOutcome {
    UPDATED,
    ALREADY_UP_TO_DATE,
    FAILED,
}

data class YtDlpUpdateResult(
    val outcome: YtDlpUpdateOutcome,
    val version: String? = null,
    val channel: String = "",
    val errorMessage: String = "",
)

/**
 * Lazy wrapper around junkfood02/youtubedl-android (yt-dlp + FFmpeg).
 * Never initializes Python/FFmpeg during cold start; initializes on first video extraction,
 * download, or user-initiated updater check. Supports private-mode (--no-cache-dir),
 * automatic NIGHTLY -> STABLE OTA updates when bundled binary is outdated, and clean
 * subprocess cancellation via destroyProcessById.
 */
object YtDlpMediaEngine {

    private val initMutex = Mutex()
    private val updateMutex = Mutex()

    private const val OTA_PREFS_NAME = "zaswix_ytdlp_ota"
    private const val KEY_LAST_OTA_CHECK_MS = "last_ota_check_ms"
    private const val AUTO_OTA_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val PROGRESS_EMIT_INTERVAL_MS = 1_000L

    @Volatile
    private var initialized: Boolean = false

    const val DEFAULT_VIDEO_SELECTOR =
        "bestvideo[ext=mp4][vcodec^=avc1]+bestaudio[ext=m4a]/bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best[ext=mp4]/best"

    private suspend fun ensureInitialized(context: Context) {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            withContext(Dispatchers.IO) {
                val appCtx = context.applicationContext
                // Discard any stale Python 3.8 environment directory left by older builds.
                cleanLegacyPythonEnvironment(appCtx)
                YoutubeDL.getInstance().init(appCtx)
                FFmpeg.getInstance().init(appCtx)
                initialized = true
            }
        }
    }

    private fun cleanLegacyPythonEnvironment(context: Context) {
        runCatching {
            val ytdlDir = File(context.noBackupFilesDir, "youtubedl-android")
            val legacyPython = File(ytdlDir, "packages/python/usr/lib/python3.8")
            if (legacyPython.exists()) {
                ytdlDir.deleteRecursively()
            }
        }
    }

    fun getInstalledVersion(context: Context): String? {
        val raw = runCatching {
            YoutubeDL.getInstance().version(context.applicationContext)
        }.getOrNull()?.trim()
        return raw?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    fun getEngineStatusLabel(context: Context): String {
        return formatEngineStatusLabel(getInstalledVersion(context))
    }

    internal fun formatEngineStatusLabel(version: String?): String {
        val clean = version?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        return if (clean != null) {
            "yt-dlp v$clean (Python 3.12)"
        } else {
            "yt-dlp (Bundled • Tap OTA Update)"
        }
    }

    fun isOtaUpdateDue(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (getInstalledVersion(context) == null) return true
        val prefs = context.applicationContext.getSharedPreferences(OTA_PREFS_NAME, Context.MODE_PRIVATE)
        val lastCheckMs = prefs.getLong(KEY_LAST_OTA_CHECK_MS, 0L)
        return lastCheckMs <= 0L || (nowMs - lastCheckMs) >= AUTO_OTA_INTERVAL_MS
    }

    private fun recordOtaCheckTimestamp(context: Context, nowMs: Long = System.currentTimeMillis()) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(OTA_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_OTA_CHECK_MS, nowMs)
                .apply()
        }
    }

    /**
     * Canonicalizes watch URLs (stripping playlist/tracking parameters such as ?si=, &list=,
     * &index= on YouTube and tracking queries on social platforms) so yt-dlp resolves a single video fast.
     */
    fun sanitizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return ""
        val scheme = parsed.scheme?.lowercase(Locale.US)?.takeIf { it == "http" || it == "https" } ?: return ""
        val host = parsed.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return ""
        val path = parsed.path.orEmpty()
        val rawQuery = parsed.rawQuery.orEmpty()

        return when {
            host == "youtu.be" -> {
                val id = path.trim('/').substringBefore('/')
                if (id.isNotEmpty()) "https://www.youtube.com/watch?v=$id" else trimmed
            }
            host == "youtube.com" || host == "m.youtube.com" || host == "music.youtube.com" -> {
                when {
                    path.startsWith("/shorts/") -> {
                        val id = path.removePrefix("/shorts/").substringBefore('/').substringBefore('?')
                        if (id.isNotEmpty()) "https://www.youtube.com/watch?v=$id" else trimmed
                    }
                    path.startsWith("/live/") -> {
                        val id = path.removePrefix("/live/").substringBefore('/').substringBefore('?')
                        if (id.isNotEmpty()) "https://www.youtube.com/watch?v=$id" else trimmed
                    }
                    else -> {
                        val vParam = rawQuery.split('&')
                            .firstOrNull { it.startsWith("v=") }
                            ?.substringAfter("v=")
                            ?.substringBefore('&')
                            .orEmpty()
                        if (vParam.isNotEmpty()) "https://www.youtube.com/watch?v=$vParam" else trimmed
                    }
                }
            }
            host == "x.com" || host == "twitter.com" || host == "mobile.twitter.com" -> {
                if (path.contains("/status/")) "$scheme://$host$path" else trimmed
            }
            else -> trimmed
        }
    }

    internal fun looksLikeRequestedFormatUnavailable(message: String?): Boolean {
        val lower = message?.lowercase(Locale.US).orEmpty()
        return lower.contains("requested format is not available") ||
            lower.contains("no video formats found")
    }

    internal fun looksLikeSubtitleDownloadError(message: String?): Boolean {
        val lower = message?.lowercase(Locale.US).orEmpty()
        return lower.contains("unable to download video subtitles") ||
            (lower.contains("subtitle") && lower.contains("429")) ||
            (lower.contains("subtitles") && lower.contains("http error"))
    }

    internal fun sanitizeSubtitleLanguages(rawLangs: String): String {
        val clean = rawLangs.trim()
        if (clean.isEmpty() || clean.equals("all", ignoreCase = true)) {
            // Avoid requesting 150+ YouTube auto-translate tracks (which triggers HTTP 429 on tracks like ab-ar).
            return "en.*,hi.*,es.*,fr.*,de.*,ja.*,ko.*,pt.*,ar.*,ru.*,.*-orig,-live_chat"
        }
        val filtered = clean.split(',')
            .map { it.trim() }
            .filter { it.matches(SUB_LANG_TOKEN_REGEX) }
            .joinToString(",")
        return if (filtered.isNotEmpty()) "$filtered,-live_chat" else "en.*,.*-orig,-live_chat"
    }

    internal fun sanitizeAudioFormat(rawFormat: String): String {
        val clean = rawFormat.trim().lowercase(Locale.US)
        return if (clean in ALLOWED_AUDIO_FORMATS) clean else ""
    }

    internal fun sanitizeSectionRange(rawSection: String): String {
        val clean = rawSection.trim().removePrefix("*").trim()
        return if (clean.matches(SECTION_RANGE_REGEX)) clean else ""
    }

    private val ALLOWED_AUDIO_FORMATS = setOf("mp3", "m4a", "opus", "aac", "flac", "wav", "ogg")
    private val SECTION_RANGE_REGEX = Regex("^\\d{1,2}(:\\d{2}){0,2}(\\.\\d+)?-\\d{1,2}(:\\d{2}){0,2}(\\.\\d+)?$")
    private val SUB_LANG_TOKEN_REGEX = Regex("^-?[a-zA-Z0-9._*-]{1,24}$")

    fun cleanTempCookies(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, "ytdlp_tmp")
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.deleteRecursively() }
            }
        }
    }

    internal fun looksLikeOutdatedExtractorError(message: String?): Boolean {
        val lower = message?.lowercase(Locale.US).orEmpty()
        if (lower.isBlank()) return false
        return lower.contains("older than") ||
            lower.contains("update yt-dlp") ||
            lower.contains("please update") ||
            lower.contains("unable to extract") ||
            lower.contains("n challenge") ||
            lower.contains("nsig") ||
            lower.contains("signature extraction") ||
            lower.contains("http error 403") ||
            lower.contains("sign in to confirm")
    }

    internal fun formatNetscapeCookieContents(pageUrl: String, rawCookie: String): String {
        val host = runCatching { URI(pageUrl).host?.trim().orEmpty() }.getOrDefault("")
        if (host.isEmpty() || rawCookie.isBlank()) return ""
        val domain = if (host.startsWith(".")) host else ".$host"
        val isHttps = pageUrl.startsWith("https://", ignoreCase = true)
        val secureFlag = if (isHttps) "TRUE" else "FALSE"

        val sb = StringBuilder("# Netscape HTTP Cookie File\n")
        var count = 0
        rawCookie.split(';').forEach { pair ->
            val trimmed = pair.trim()
            val eqIdx = trimmed.indexOf('=')
            if (eqIdx > 0) {
                val name = trimmed.substring(0, eqIdx).trim()
                val value = trimmed.substring(eqIdx + 1).trim()
                if (name.isNotEmpty() && !name.contains('\t') && !name.contains('\n')) {
                    sb.append(domain)
                        .append('\t')
                        .append("TRUE")
                        .append('\t')
                        .append('/')
                        .append('\t')
                        .append(secureFlag)
                        .append('\t')
                        .append("2147483647")
                        .append('\t')
                        .append(name)
                        .append('\t')
                        .append(value.replace("\r", "").replace("\n", ""))
                        .append('\n')
                    count++
                }
            }
        }
        return if (count > 0) sb.toString() else ""
    }

    private fun createTempCookieFile(context: Context, pageUrl: String, rawCookie: String?): File? {
        if (rawCookie.isNullOrBlank()) return null
        val content = formatNetscapeCookieContents(pageUrl, rawCookie)
        if (content.isEmpty()) return null
        return runCatching {
            val dir = File(context.applicationContext.cacheDir, "ytdlp_tmp").apply { mkdirs() }
            File.createTempFile("cookies_", ".txt", dir).apply {
                setReadable(false, false)
                setWritable(false, false)
                setReadable(true, true)
                setWritable(true, true)
                writeText(content)
            }
        }.getOrNull()
    }

    suspend fun fetchVideoMetadata(
        context: Context,
        pageUrl: String,
        userAgent: String,
        cookie: String?,
        referer: String,
        isPrivate: Boolean,
    ): Result<YtDlpExtractedMetadata> = withContext(Dispatchers.IO) {
        val cleanUrl = sanitizeUrl(pageUrl)
        if (cleanUrl.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Unsupported video URL scheme"))
        }
        // Ensure latest extractor rules if running on an un-updated bundled binary (skip in Private mode).
        if (!isPrivate && getInstalledVersion(context) == null) {
            runCatching { updateExtractorResult(context) }
        }
        val firstAttempt = runMetadataFetch(
            context = context,
            cleanUrl = cleanUrl,
            userAgent = userAgent,
            cookie = cookie,
            referer = referer,
            isPrivate = isPrivate,
        )
        val firstError = firstAttempt.exceptionOrNull()
        if (!isPrivate && firstError != null && looksLikeOutdatedExtractorError(firstError.message)) {
            // Auto-upgrade yt-dlp once on extractor/version failures and retry immediately.
            val updateRes = updateExtractorResult(context)
            if (updateRes.outcome == YtDlpUpdateOutcome.UPDATED) {
                return@withContext runMetadataFetch(
                    context = context,
                    cleanUrl = cleanUrl,
                    userAgent = userAgent,
                    cookie = cookie,
                    referer = referer,
                    isPrivate = isPrivate,
                )
            }
        }
        firstAttempt
    }

    private suspend fun runMetadataFetch(
        context: Context,
        cleanUrl: String,
        userAgent: String,
        cookie: String?,
        referer: String,
        isPrivate: Boolean,
    ): Result<YtDlpExtractedMetadata> = runCatching {
        ensureInitialized(context)
        val cookieFile = createTempCookieFile(context, cleanUrl, cookie)
        try {
            fun buildBaseRequest(forDumpJson: Boolean): YoutubeDLRequest = YoutubeDLRequest(cleanUrl).apply {
                addOption("--no-playlist")
                addOption("--skip-download")
                addOption("--quiet")
                addOption("--ignore-errors")
                addOption("--no-warnings")
                addOption("--compat-options", "manifest-filesize-approx,no-youtube-unavailable-videos")
                addOption("--socket-timeout", "15")
                addOption("--retries", "2")
                addOption("--extractor-retries", "2")
                if (forDumpJson) {
                    addOption("-J")
                }
                if (isPrivate) {
                    addOption("--no-cache-dir")
                }
                if (userAgent.isNotBlank()) {
                    addOption("--user-agent", userAgent)
                }
                if (referer.isNotBlank()) {
                    addOption("--referer", referer)
                }
                if (cookieFile != null && cookieFile.exists()) {
                    addOption("--cookies", cookieFile.absolutePath)
                }
            }

            // Primary fast YTDLnis-style extraction via `-J` (retrieves formats, tbr, duration,
            // thumbnails, and subtitles/auto-captions in one pass without strict DTO drops).
            val dumpOut = runCatching {
                YoutubeDL.getInstance().execute(buildBaseRequest(forDumpJson = true)).out
            }.getOrNull()
            val parsedJson = dumpOut?.let { parseSingleJsonMetadata(it, cleanUrl) }
            if (parsedJson != null) {
                return@runCatching parsedJson
            }

            // Fallback to structured getInfo API if stdout didn't yield a JSON document.
            val info = YoutubeDL.getInstance().getInfo(buildBaseRequest(forDumpJson = false))
            val title = info.title?.trim()
                ?.replace(Regex("\\s*-\\s*YouTube$", RegexOption.IGNORE_CASE), "")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                .orEmpty()
            val poster = info.thumbnail?.trim()?.takeIf {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            }.orEmpty()
            val duration = info.duration.toDouble().let { if (it > 0.0) it else -1.0 }
            val variants = buildVariantsFromVideoFormats(cleanUrl, info.formats.orEmpty(), duration)
            YtDlpExtractedMetadata(
                title = title,
                posterUrl = poster,
                durationSeconds = duration,
                variants = variants,
            )
        } finally {
            runCatching { cookieFile?.delete() }
        }
    }

    internal fun parseSingleJsonMetadata(
        rawOutput: String,
        pageUrl: String,
    ): YtDlpExtractedMetadata? {
        val jsonLine = rawOutput.lineSequence()
            .map { it.trim() }
            .lastOrNull { it.startsWith("{") && it.endsWith("}") }
            ?: return null

        val root = runCatching { JSONObject(jsonLine) }.getOrNull() ?: return null
        val targetObj = if (!root.has("formats") && root.has("entries")) {
            val entries = root.optJSONArray("entries")
            if (entries != null && entries.length() > 0) entries.optJSONObject(0) ?: root else root
        } else {
            root
        }

        val rawTitle = listOf("title", "alt_title", "fulltitle", "webpage_url_basename")
            .firstNotNullOfOrNull { key ->
                targetObj.optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            }.orEmpty()
        val title = rawTitle
            .replace(Regex("\\s*-\\s*YouTube$", RegexOption.IGNORE_CASE), "")
            .trim()

        var poster = targetObj.optString("thumbnail").trim()
        if (!poster.startsWith("http://", ignoreCase = true) && !poster.startsWith("https://", ignoreCase = true)) {
            poster = ""
            val thumbs = targetObj.optJSONArray("thumbnails")
            if (thumbs != null && thumbs.length() > 0) {
                for (i in thumbs.length() - 1 downTo 0) {
                    val urlCandidate = thumbs.optJSONObject(i)?.optString("url")?.trim().orEmpty()
                    if (urlCandidate.startsWith("http://", ignoreCase = true) ||
                        urlCandidate.startsWith("https://", ignoreCase = true)
                    ) {
                        poster = urlCandidate
                        break
                    }
                }
            }
        }

        val duration = targetObj.optDouble("duration", -1.0)
            .let { if (it.isNaN() || it <= 0.0) -1.0 else it }

        val formatSummaries = buildList {
            val formatsArr = targetObj.optJSONArray("formats")
            if (formatsArr != null) {
                for (i in 0 until formatsArr.length()) {
                    val fmt = formatsArr.optJSONObject(i) ?: continue
                    val note = fmt.optString("format_note")
                    if (note.contains("storyboard", ignoreCase = true)) continue
                    val exact = fmt.optLong("filesize", -1L).takeIf { it > 0L }
                    val approx = fmt.optLong("filesize_approx", -1L).takeIf { it > 0L }
                    val tbr = fmt.optDouble("tbr", 0.0).let { if (it.isNaN() || it <= 0.0) 0.0 else it }
                    val abr = fmt.optDouble("abr", 0.0).let { if (it.isNaN() || it <= 0.0) 0.0 else it }
                    val height = fmt.optInt("height", 0).coerceAtLeast(0)
                    val formatId = fmt.optString("format_id", "")
                        .takeIf { !it.equals("null", ignoreCase = true) }.orEmpty().trim()
                    val ext = fmt.optString("ext", "")
                        .takeIf { !it.equals("null", ignoreCase = true) }.orEmpty().trim()
                    val lang = fmt.optString("language", "")
                        .takeIf { !it.equals("null", ignoreCase = true) }.orEmpty().trim()
                    val langPref = fmt.optInt("language_preference", 0)
                    val cleanNote = note.takeIf { !it.equals("null", ignoreCase = true) }.orEmpty().trim()
                    add(
                        YtDlpFormatSummary(
                            vcodec = fmt.optString("vcodec", "").takeIf { !it.equals("null", ignoreCase = true) }.orEmpty(),
                            acodec = fmt.optString("acodec", "").takeIf { !it.equals("null", ignoreCase = true) }.orEmpty(),
                            height = height,
                            sizeBytes = exact ?: approx ?: 0L,
                            tbrKbps = tbr,
                            formatId = formatId,
                            ext = ext,
                            language = lang,
                            languagePreference = langPref,
                            formatNote = cleanNote,
                            abrKbps = abr,
                        ),
                    )
                }
            }
        }

        val subtitleCodes = linkedSetOf<String>()
        listOf("subtitles", "automatic_captions").forEach { key ->
            val obj = targetObj.optJSONObject(key)
            if (obj != null) {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val code = keys.next().trim()
                    if (code.isNotEmpty() && !code.equals("live_chat", ignoreCase = true)) {
                        subtitleCodes.add(code)
                    }
                }
            }
        }
        val priorityLangs = listOf("en", "en-US", "en-GB", "hi", "es", "fr", "de", "ja", "ko", "pt", "ar", "ru")
        val sortedSubtitles = subtitleCodes.sortedWith(
            compareBy<String>(
                { code ->
                    val idx = priorityLangs.indexOfFirst { code.equals(it, ignoreCase = true) }
                    if (idx >= 0) idx else Int.MAX_VALUE
                },
                { it.lowercase(Locale.US) },
            ),
        ).take(24)

        val variants = buildVariantsFromFormatSummaries(pageUrl, formatSummaries, duration)
        val audioTracks = extractAudioTrackOptions(formatSummaries, duration)
        if (title.isEmpty() && poster.isEmpty() && formatSummaries.isEmpty()) {
            return null
        }

        return YtDlpExtractedMetadata(
            title = title,
            posterUrl = poster,
            durationSeconds = duration,
            variants = variants,
            availableSubtitles = sortedSubtitles,
            availableAudioTracks = audioTracks,
        )
    }

    suspend fun downloadWithYtDlp(
        context: Context,
        pageUrl: String,
        formatSelector: String,
        audioFormat: String,
        workDir: File,
        userAgent: String,
        cookie: String?,
        referer: String,
        isPrivate: Boolean,
        processId: String,
        downloadOptions: YtDlpDownloadOptions = YtDlpDownloadOptions(),
        onProgress: suspend (YtDlpProgressUpdate) -> Unit,
    ): YtDlpDownloadResult = withContext(Dispatchers.IO) {
        val cleanUrl = sanitizeUrl(pageUrl)
        if (cleanUrl.isEmpty()) {
            throw IllegalArgumentException("Unsupported video URL scheme")
        }
        // If yt-dlp has never been OTA-updated yet (bundled AAR binary), pull the latest extractor
        // before attempting download so YouTube doesn't reject/warn on an outdated binary (skip in Private mode).
        if (!isPrivate && getInstalledVersion(context) == null) {
            runCatching { updateExtractorResult(context) }
        }
        try {
            executeYtDlpDownload(
                context = context,
                cleanUrl = cleanUrl,
                formatSelector = formatSelector,
                audioFormat = audioFormat,
                forceMergeMp4 = true,
                workDir = workDir,
                userAgent = userAgent,
                cookie = cookie,
                referer = referer,
                isPrivate = isPrivate,
                processId = processId,
                downloadOptions = downloadOptions,
                onProgress = onProgress,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            val cleanAudioExt = sanitizeAudioFormat(audioFormat)
            if (downloadOptions.includeSubtitles && looksLikeSubtitleDownloadError(err.message)) {
                // Subtitle rate limits (e.g. HTTP 429) must never fail the main video download.
                workDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
                return@withContext executeYtDlpDownload(
                    context = context,
                    cleanUrl = cleanUrl,
                    formatSelector = formatSelector,
                    audioFormat = audioFormat,
                    forceMergeMp4 = true,
                    workDir = workDir,
                    userAgent = userAgent,
                    cookie = cookie,
                    referer = referer,
                    isPrivate = isPrivate,
                    processId = processId,
                    downloadOptions = downloadOptions.copy(includeSubtitles = false),
                    onProgress = onProgress,
                )
            }
            if (cleanAudioExt.isEmpty() && looksLikeMuxerContainerError(err.message)) {
                workDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
                return@withContext executeYtDlpDownload(
                    context = context,
                    cleanUrl = cleanUrl,
                    formatSelector = formatSelector,
                    audioFormat = audioFormat,
                    forceMergeMp4 = true,
                    mergeOutputFormat = "mkv",
                    workDir = workDir,
                    userAgent = userAgent,
                    cookie = cookie,
                    referer = referer,
                    isPrivate = isPrivate,
                    processId = processId,
                    downloadOptions = downloadOptions.copy(embedThumbnail = false),
                    onProgress = onProgress,
                )
            }
            if (looksLikeRequestedFormatUnavailable(err.message) &&
                cleanAudioExt.isEmpty() &&
                formatSelector.trim() != "best"
            ) {
                // [generic] and single-stream HLS/MP4 sites often omit height metadata; retry with
                // plain "-f best" and without forcing --merge-output-format mp4.
                workDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
                return@withContext executeYtDlpDownload(
                    context = context,
                    cleanUrl = cleanUrl,
                    formatSelector = "best",
                    audioFormat = audioFormat,
                    forceMergeMp4 = false,
                    workDir = workDir,
                    userAgent = userAgent,
                    cookie = cookie,
                    referer = referer,
                    isPrivate = isPrivate,
                    processId = processId,
                    downloadOptions = downloadOptions,
                    onProgress = onProgress,
                )
            }
            if (!isPrivate && looksLikeOutdatedExtractorError(err.message)) {
                val updateRes = runCatching { updateExtractorResult(context) }.getOrNull()
                if (updateRes?.outcome == YtDlpUpdateOutcome.UPDATED) {
                    workDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
                    return@withContext executeYtDlpDownload(
                        context = context,
                        cleanUrl = cleanUrl,
                        formatSelector = formatSelector,
                        audioFormat = audioFormat,
                        forceMergeMp4 = true,
                        workDir = workDir,
                        userAgent = userAgent,
                        cookie = cookie,
                        referer = referer,
                        isPrivate = isPrivate,
                        processId = processId,
                        downloadOptions = downloadOptions,
                        onProgress = onProgress,
                    )
                }
            }
            throw err
        }
    }

    private suspend fun executeYtDlpDownload(
        context: Context,
        cleanUrl: String,
        formatSelector: String,
        audioFormat: String,
        forceMergeMp4: Boolean,
        mergeOutputFormat: String = "mp4",
        workDir: File,
        userAgent: String,
        cookie: String?,
        referer: String,
        isPrivate: Boolean,
        processId: String,
        downloadOptions: YtDlpDownloadOptions,
        onProgress: suspend (YtDlpProgressUpdate) -> Unit,
    ): YtDlpDownloadResult {
        ensureInitialized(context)
        if (!workDir.exists()) {
            workDir.mkdirs()
        }

        val cleanAudioExt = sanitizeAudioFormat(audioFormat)
        val cleanSection = sanitizeSectionRange(downloadOptions.downloadSections)
        val cookieFile = createTempCookieFile(context, cleanUrl, cookie)
        val request = YoutubeDLRequest(cleanUrl).apply {
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--no-mtime")
            addOption("--restrict-filenames")
            addOption("--newline")
            addOption("-N", "4")
            addOption("--retries", "8")
            addOption("--fragment-retries", "8")
            addOption("--extractor-retries", "3")
            addOption("--socket-timeout", "15")
            addOption("-o", "${workDir.absolutePath}/%(title).80s.%(ext)s")
            if (isPrivate) {
                addOption("--no-cache-dir")
            }
            if (userAgent.isNotBlank()) {
                addOption("--user-agent", userAgent)
            }
            if (referer.isNotBlank()) {
                addOption("--referer", referer)
            }
            if (cookieFile != null && cookieFile.exists()) {
                addOption("--cookies", cookieFile.absolutePath)
            }
            if (cleanSection.isNotEmpty()) {
                addOption("--download-sections", "*$cleanSection")
                if (downloadOptions.forceKeyframesAtCuts) {
                    addOption("--force-keyframes-at-cuts")
                }
                // Seekable progressive streams cut far faster than segmented manifests (YTDLnis pattern).
                addOption("-S", "proto:https")
            }
            if (downloadOptions.embedThumbnail && cleanAudioExt != "wav") {
                addOption("--embed-thumbnail")
                addOption("--convert-thumbnails", "jpg")
            }
            if (cleanAudioExt.isNotEmpty()) {
                val resolved = resolveEffectiveFormatSelector(
                    requestedFormatSelector = formatSelector,
                    audioFormat = cleanAudioExt,
                    selectedAudioSelectors = downloadOptions.audioTrackSelectors,
                )
                addOption("-f", resolved.formatSelector)
                addOption("-x")
                addOption("--audio-format", cleanAudioExt)
            } else {
                val resolved = resolveEffectiveFormatSelector(
                    requestedFormatSelector = formatSelector,
                    audioFormat = "",
                    selectedAudioSelectors = downloadOptions.audioTrackSelectors,
                )
                addOption("-f", resolved.formatSelector)
                if (resolved.useAudioMultistreams) {
                    addOption("--audio-multistreams")
                }
                if (forceMergeMp4) {
                    addOption("--merge-output-format", mergeOutputFormat.ifBlank { "mp4" })
                }
                if (downloadOptions.includeSubtitles) {
                    addOption("--ignore-errors")
                    addOption("--write-subs")
                    addOption("--write-auto-subs")
                    addOption("--embed-subs")
                    addOption("--sleep-subtitles", "1")
                    addOption("--sub-format", "srt/vtt/best")
                    addOption("--sub-langs", sanitizeSubtitleLanguages(downloadOptions.subtitleLanguages))
                }
            }
        }

        val progressChannel = Channel<YtDlpProgressUpdate>(Channel.CONFLATED)
        var lastEmitMs = 0L
        var lastKnownPercent = -1
        var lastKnownTotalBytes = -1L
        var lastKnownStage = "Preparing..."
        try {
            coroutineScope {
                val progressJob = launch(Dispatchers.IO) {
                    for (update in progressChannel) {
                        val bytesOnDisk = workDir.walkTopDown()
                            .filter { it.isFile }
                            .sumOf { it.length() }
                        onProgress(update.copy(stagingBytes = bytesOnDisk))
                    }
                }
                try {
                    YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                        val parsed = parseProgressLine(
                            progress = progress,
                            etaInSeconds = etaInSeconds,
                            line = line,
                            lastPercent = lastKnownPercent,
                            lastTotalBytes = lastKnownTotalBytes,
                            lastStage = lastKnownStage,
                        )
                        if (parsed.percent >= 0) lastKnownPercent = parsed.percent
                        if (parsed.reportedTotalBytes > 0L) lastKnownTotalBytes = parsed.reportedTotalBytes
                        if (parsed.stageLabel.isNotBlank()) lastKnownStage = parsed.stageLabel

                        val now = System.currentTimeMillis()
                        val stageChanged = parsed.stageLabel.isNotBlank() && parsed.stageLabel != "Downloading..."
                        if (now - lastEmitMs >= PROGRESS_EMIT_INTERVAL_MS || progress >= 99.5f || stageChanged) {
                            lastEmitMs = now
                            progressChannel.trySend(parsed)
                        }
                    }
                } finally {
                    progressChannel.close()
                    progressJob.join()
                }
            }
        } catch (ce: CancellationException) {
            cancelProcess(processId)
            throw ce
        } catch (ie: InterruptedException) {
            cancelProcess(processId)
            throw CancellationException("Download cancelled", ie)
        } finally {
            progressChannel.close()
            runCatching { cookieFile?.delete() }
        }

        val outputFile = resolveCompletedMediaFile(workDir, isAudioOnly = cleanAudioExt.isNotEmpty())
            ?: throw IOException("yt-dlp finished without a playable output file")

        val mime = detectOutputMimeType(outputFile.name)
        return YtDlpDownloadResult(
            outputFile = outputFile,
            fileName = outputFile.name,
            mimeType = mime,
            totalBytes = outputFile.length(),
        )
    }

    fun cancelProcess(processId: String) {
        if (!initialized || processId.isBlank()) return
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    suspend fun updateExtractor(context: Context): YtDlpUpdateOutcome =
        updateExtractorResult(context).outcome

    /**
     * Checks Nightly first (daily YouTube extractor/cipher fixes) and falls back to Stable if
     * Nightly fails, returning the resolved outcome and installed yt-dlp version tag.
     */
    suspend fun updateExtractorResult(context: Context): YtDlpUpdateResult = withContext(Dispatchers.IO) {
        updateMutex.withLock {
            val appCtx = context.applicationContext
            val initError = runCatching { ensureInitialized(appCtx) }.exceptionOrNull()
            if (initError != null) {
                return@withLock YtDlpUpdateResult(
                    outcome = YtDlpUpdateOutcome.FAILED,
                    version = getInstalledVersion(appCtx),
                    errorMessage = initError.localizedMessage ?: "Engine init failed",
                )
            }

            val channels = listOf(
                "NIGHTLY" to YoutubeDL.UpdateChannel.NIGHTLY,
                "STABLE" to YoutubeDL.UpdateChannel.STABLE,
            )
            var lastError = ""
            for ((channelName, channel) in channels) {
                val statusResult = runCatching {
                    YoutubeDL.getInstance().updateYoutubeDL(appCtx, channel)
                }
                if (statusResult.isSuccess) {
                    recordOtaCheckTimestamp(appCtx)
                    val version = getInstalledVersion(appCtx)
                    val outcome = when (statusResult.getOrNull()) {
                        YoutubeDL.UpdateStatus.DONE -> YtDlpUpdateOutcome.UPDATED
                        YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> YtDlpUpdateOutcome.ALREADY_UP_TO_DATE
                        else -> YtDlpUpdateOutcome.ALREADY_UP_TO_DATE
                    }
                    return@withLock YtDlpUpdateResult(
                        outcome = outcome,
                        version = version,
                        channel = channelName,
                    )
                } else {
                    lastError = statusResult.exceptionOrNull()?.localizedMessage.orEmpty()
                }
            }
            YtDlpUpdateResult(
                outcome = YtDlpUpdateOutcome.FAILED,
                version = getInstalledVersion(appCtx),
                errorMessage = lastError.ifBlank { "Network or GitHub release check failed" },
            )
        }
    }

    fun defaultPresets(pageUrl: String): List<HlsVariant> {
        return listOf(
            HlsVariant(
                url = pageUrl,
                label = "Best Quality (MP4)",
                formatSelector = DEFAULT_VIDEO_SELECTOR,
            ),
            HlsVariant(
                url = pageUrl,
                label = "1080p Full HD",
                resolution = "1080p",
                formatSelector = videoSelectorForMaxHeight(1080),
            ),
            HlsVariant(
                url = pageUrl,
                label = "720p HD",
                resolution = "720p",
                formatSelector = videoSelectorForMaxHeight(720),
            ),
            HlsVariant(
                url = pageUrl,
                label = "480p SD",
                resolution = "480p",
                formatSelector = videoSelectorForMaxHeight(480),
            ),
            HlsVariant(
                url = pageUrl,
                label = "360p",
                resolution = "360p",
                formatSelector = videoSelectorForMaxHeight(360),
            ),
            HlsVariant(
                url = pageUrl,
                label = "Audio Only (M4A)",
                formatSelector = "bestaudio/best",
                audioFormat = "m4a",
            ),
            HlsVariant(
                url = pageUrl,
                label = "Audio Only (MP3)",
                formatSelector = "bestaudio/best",
                audioFormat = "mp3",
            ),
        )
    }

    internal data class YtDlpFormatSummary(
        val vcodec: String,
        val acodec: String,
        val height: Int,
        val sizeBytes: Long,
        val tbrKbps: Double = 0.0,
        val formatId: String = "",
        val ext: String = "",
        val language: String = "",
        val languagePreference: Int = 0,
        val formatNote: String = "",
        val abrKbps: Double = 0.0,
    )

    internal data class ResolvedFormatSelection(
        val formatSelector: String,
        val useAudioMultistreams: Boolean,
    )

    internal fun looksLikeMuxerContainerError(message: String?): Boolean {
        val lower = message?.lowercase(Locale.US).orEmpty()
        return lower.contains("could not find tag for codec") ||
            lower.contains("codec not currently supported in container") ||
            lower.contains("conversion failed") ||
            lower.contains("ffmpeg")
    }

    internal fun resolveEffectiveFormatSelector(
        requestedFormatSelector: String,
        audioFormat: String,
        selectedAudioSelectors: List<String>,
    ): ResolvedFormatSelection {
        val cleanAudioSelectors = selectedAudioSelectors.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanAudioExt = audioFormat.trim().lowercase(Locale.US)
        if (cleanAudioExt.isNotEmpty()) {
            val audioSel = if (cleanAudioSelectors.isNotEmpty()) {
                "(${cleanAudioSelectors.first()})/bestaudio/best"
            } else {
                "bestaudio/best"
            }
            return ResolvedFormatSelection(formatSelector = audioSel, useAudioMultistreams = false)
        }
        val baseSelector = requestedFormatSelector.trim().ifBlank { DEFAULT_VIDEO_SELECTOR }
        if (cleanAudioSelectors.isEmpty()) {
            return ResolvedFormatSelection(formatSelector = baseSelector, useAudioMultistreams = false)
        }
        val heightFilter = Regex("height<=(\\d+)")
            .find(baseSelector)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { "[height<=$it]" }
            .orEmpty()
        val videoBranch = "(bestvideo$heightFilter[ext=mp4]/bestvideo$heightFilter)"
        val audioChain = cleanAudioSelectors.joinToString("+") { "($it)" }
        val isMulti = cleanAudioSelectors.size > 1
        val finalSelector = if (isMulti) {
            "$videoBranch+$audioChain"
        } else {
            "$videoBranch+$audioChain/bestvideo$heightFilter+bestaudio/best$heightFilter/best"
        }
        return ResolvedFormatSelection(formatSelector = finalSelector, useAudioMultistreams = isMulti)
    }

    internal fun extractAudioTrackOptions(
        formats: List<YtDlpFormatSummary>,
        durationSeconds: Double = -1.0,
    ): List<AudioTrackOption> {
        val audioByLang = linkedMapOf<String, MutableList<YtDlpFormatSummary>>()
        for (fmt in formats) {
            val isAudioOnly = fmt.vcodec.equals("none", ignoreCase = true) &&
                !fmt.acodec.equals("none", ignoreCase = true) &&
                fmt.acodec.isNotBlank()
            val lang = fmt.language.trim()
            if (!isAudioOnly || lang.isEmpty() || lang.equals("und", ignoreCase = true)) continue
            audioByLang.getOrPut(lang.lowercase(Locale.US)) { mutableListOf() }.add(fmt)
        }
        if (audioByLang.size < 2) return emptyList()

        val tracks = audioByLang.mapNotNull { (_, group) ->
            val chosen = group.maxByOrNull { fmt ->
                val isDrc = fmt.formatId.endsWith("-drc", ignoreCase = true) ||
                    fmt.formatNote.contains("(DRC)", ignoreCase = true)
                val isM4a = fmt.ext.equals("m4a", ignoreCase = true) ||
                    fmt.acodec.startsWith("mp4a", ignoreCase = true)
                val kbps = fmt.abrKbps.takeIf { it > 0.0 } ?: fmt.tbrKbps
                (if (isDrc) 0.0 else 10_000.0) + (if (isM4a) 1_000.0 else 0.0) + kbps
            } ?: return@mapNotNull null

            val resolvedSize = when {
                chosen.sizeBytes > 0L -> chosen.sizeBytes
                (chosen.abrKbps > 0.0 || chosen.tbrKbps > 0.0) && durationSeconds > 0.0 -> {
                    val kbps = chosen.abrKbps.takeIf { it > 0.0 } ?: chosen.tbrKbps
                    ((kbps * 1000.0 / 8.0) * durationSeconds).roundToLong().coerceAtLeast(0L)
                }
                else -> -1L
            }
            val isOriginal = group.any {
                it.languagePreference > 0 || it.formatNote.contains("original", ignoreCase = true)
            }
            val langCode = chosen.language.trim()
            val label = formatAudioTrackLabel(langCode, chosen.formatNote, isOriginal)
            AudioTrackOption(
                formatId = chosen.formatId,
                languageCode = langCode,
                label = label,
                ext = chosen.ext,
                isDefault = isOriginal,
                sizeBytes = resolvedSize.takeIf { it > 0L } ?: -1L,
            )
        }

        val priorityLangs = listOf("en", "hi", "es", "fr", "de", "ja", "ko", "pt", "ar", "ru", "ta", "te")
        return tracks.sortedWith(
            compareByDescending<AudioTrackOption> { it.isDefault }
                .thenBy { track ->
                    val base = track.languageCode.substringBefore('-').lowercase(Locale.US)
                    val idx = priorityLangs.indexOfFirst {
                        track.languageCode.equals(it, ignoreCase = true) || base == it
                    }
                    if (idx >= 0) idx else Int.MAX_VALUE
                }
                .thenBy { it.label.lowercase(Locale.US) },
        )
    }

    private fun formatAudioTrackLabel(
        langCode: String,
        formatNote: String,
        isOriginal: Boolean,
    ): String {
        val localeName = runCatching {
            Locale.forLanguageTag(langCode).getDisplayName(Locale.ENGLISH).trim()
        }.getOrNull().orEmpty()
        val noteBase = formatNote.substringBefore(',')
            .replace(Regex("\\s*\\(DRC\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\boriginal\\b", RegexOption.IGNORE_CASE), "")
            .trim()
        val baseName = when {
            localeName.isNotEmpty() && !localeName.equals(langCode, ignoreCase = true) -> localeName
            noteBase.isNotEmpty() -> noteBase
            else -> langCode.uppercase(Locale.US)
        }
        return if (isOriginal && !baseName.contains("Original", ignoreCase = true)) {
            "$baseName (Original)"
        } else {
            baseName
        }
    }

    internal fun parseProgressLine(
        progress: Float,
        etaInSeconds: Long,
        line: String,
        lastPercent: Int = -1,
        lastTotalBytes: Long = -1L,
        lastStage: String = "",
    ): YtDlpProgressUpdate {
        val trimmed = line.trim()
        val speedMatch = SPEED_REGEX.find(trimmed)?.groupValues?.getOrNull(1).orEmpty()
        val parsedTotal = parseReportedTotalBytes(trimmed).takeIf { it > 0L } ?: lastTotalBytes
        val parsedEta = when {
            etaInSeconds >= 0L -> etaInSeconds
            else -> parseEtaSeconds(trimmed)
        }
        val stage = when {
            trimmed.contains("[Merger]", ignoreCase = true) ||
                trimmed.contains("Merging formats", ignoreCase = true) ||
                trimmed.contains("[ffmpeg]", ignoreCase = true) ||
                trimmed.startsWith("size=", ignoreCase = true) -> "Merging FFmpeg..."
            trimmed.contains("[ExtractAudio]", ignoreCase = true) -> "Converting audio..."
            trimmed.contains("[EmbedSubtitle]", ignoreCase = true) ||
                trimmed.contains("Writing video subtitles", ignoreCase = true) -> "Embedding subtitles..."
            trimmed.contains("[EmbedThumbnail]", ignoreCase = true) -> "Embedding thumbnail..."
            trimmed.contains("[download]", ignoreCase = true) -> "Downloading..."
            trimmed.contains("[info]", ignoreCase = true) -> "Preparing stream..."
            trimmed.contains("Downloading webpage", ignoreCase = true) -> "Extracting stream..."
            else -> lastStage
        }
        val pct = when {
            progress >= 0f -> progress.toInt().coerceIn(0, 100)
            stage == "Merging FFmpeg..." || stage == "Embedding subtitles..." || stage == "Embedding thumbnail..." ->
                if (lastPercent >= 0) lastPercent.coerceIn(95, 99) else 95
            else -> lastPercent
        }
        return YtDlpProgressUpdate(
            percent = pct,
            stagingBytes = 0L,
            reportedTotalBytes = parsedTotal,
            speedLabel = speedMatch,
            etaSeconds = parsedEta,
            stageLabel = stage,
        )
    }

    private fun parseReportedTotalBytes(line: String): Long {
        val match = TOTAL_SIZE_REGEX.find(line) ?: return -1L
        val num = match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: return -1L
        val unit = match.groupValues.getOrNull(2).orEmpty().uppercase(Locale.US)
        val multiplier = when (unit) {
            "GIB" -> 1024.0 * 1024.0 * 1024.0
            "MIB" -> 1024.0 * 1024.0
            "KIB" -> 1024.0
            "GB" -> 1_000_000_000.0
            "MB" -> 1_000_000.0
            "KB" -> 1_000.0
            else -> 1.0
        }
        return (num * multiplier).roundToLong().takeIf { it > 0L } ?: -1L
    }

    private fun parseEtaSeconds(line: String): Long {
        val match = ETA_REGEX.find(line) ?: return -1L
        val parts = match.groupValues.getOrNull(1)?.split(':') ?: return -1L
        return when (parts.size) {
            2 -> (parts[0].toLongOrNull() ?: 0L) * 60L + (parts[1].toLongOrNull() ?: 0L)
            3 -> (parts[0].toLongOrNull() ?: 0L) * 3600L + (parts[1].toLongOrNull() ?: 0L) * 60L + (parts[2].toLongOrNull() ?: 0L)
            else -> -1L
        }
    }

    internal fun buildVariantsFromVideoFormats(
        pageUrl: String,
        formats: List<VideoFormat>,
        durationSeconds: Double = -1.0,
    ): List<HlsVariant> {
        val summaries = formats.map { fmt ->
            val size = fmt.fileSize.takeIf { it > 0L }
                ?: fmt.fileSizeApproximate.takeIf { it > 0L }
                ?: 0L
            YtDlpFormatSummary(
                vcodec = fmt.vcodec.orEmpty(),
                acodec = fmt.acodec.orEmpty(),
                height = fmt.height,
                sizeBytes = size,
                tbrKbps = fmt.tbr.toDouble().let { if (it > 0.0) it else 0.0 },
            )
        }
        return buildVariantsFromFormatSummaries(pageUrl, summaries, durationSeconds)
    }

    internal fun buildVariantsFromFormatSummaries(
        pageUrl: String,
        formats: List<YtDlpFormatSummary>,
        durationSeconds: Double = -1.0,
    ): List<HlsVariant> {
        fun resolvedFormatSize(fmt: YtDlpFormatSummary): Long {
            if (fmt.sizeBytes > 0L) return fmt.sizeBytes
            if (fmt.tbrKbps > 0.0 && durationSeconds > 0.0) {
                return ((fmt.tbrKbps * 1000.0 / 8.0) * durationSeconds).roundToLong().coerceAtLeast(0L)
            }
            return 0L
        }

        // Two-pass computation so bestAudioSize is always known regardless of JSON format ordering.
        var bestAudioSize = 0L
        for (fmt in formats) {
            val isAudioOnly = fmt.vcodec.equals("none", ignoreCase = true) && !fmt.acodec.equals("none", ignoreCase = true)
            if (isAudioOnly) {
                val sz = resolvedFormatSize(fmt)
                if (sz > bestAudioSize) {
                    bestAudioSize = sz
                }
            }
        }

        val maxVideoSizeByHeight = linkedMapOf<Int, Long>()
        for (fmt in formats) {
            val height = fmt.height
            if (height >= 144) {
                val size = resolvedFormatSize(fmt)
                val prev = maxVideoSizeByHeight[height] ?: 0L
                val combinedSize = if (fmt.acodec.equals("none", ignoreCase = true) && size > 0L && bestAudioSize > 0L) {
                    size + bestAudioSize
                } else {
                    size
                }
                if (combinedSize >= prev) {
                    maxVideoSizeByHeight[height] = combinedSize
                }
            }
        }

        if (maxVideoSizeByHeight.isEmpty()) {
            return defaultPresets(pageUrl)
        }

        val sortedHeights = maxVideoSizeByHeight.keys
            .filter { it in 144..4320 }
            .sortedDescending()
            .take(8)

        val videoVariants = sortedHeights.map { h ->
            val approxBytes = maxVideoSizeByHeight[h] ?: 0L
            val approxLabel = formatApproxSize(approxBytes)
            val label = if (approxLabel.isNotEmpty()) "${h}p MP4 • $approxLabel" else "${h}p MP4"
            HlsVariant(
                url = pageUrl,
                resolution = "${h}p",
                label = label,
                formatSelector = videoSelectorForMaxHeight(h),
                estimatedSizeBytes = approxBytes.takeIf { it > 0L } ?: -1L,
            )
        }

        val audioSizeLabel = formatApproxSize(bestAudioSize)
        val audioM4aLabel = if (audioSizeLabel.isNotEmpty()) "Audio Only (M4A) • $audioSizeLabel" else "Audio Only (M4A)"
        val audioMp3Label = "Audio Only (MP3)"

        return videoVariants + listOf(
            HlsVariant(
                url = pageUrl,
                label = audioM4aLabel,
                formatSelector = "bestaudio/best",
                audioFormat = "m4a",
                estimatedSizeBytes = bestAudioSize.takeIf { it > 0L } ?: -1L,
            ),
            HlsVariant(
                url = pageUrl,
                label = audioMp3Label,
                formatSelector = "bestaudio/best",
                audioFormat = "mp3",
                estimatedSizeBytes = bestAudioSize.takeIf { it > 0L } ?: -1L,
            ),
        )
    }

    private val SPEED_REGEX = Regex("\\bat\\s+([\\d.]+\\s*[KMGTP]?i?B/s)", RegexOption.IGNORE_CASE)
    private val TOTAL_SIZE_REGEX = Regex("\\bof\\s+~?\\s*([\\d.]+)\\s*(GiB|MiB|KiB|GB|MB|KB|B)\\b", RegexOption.IGNORE_CASE)
    private val ETA_REGEX = Regex("\\bETA\\s+(\\d{1,2}:\\d{2}(?::\\d{2})?)\\b", RegexOption.IGNORE_CASE)

    internal fun videoSelectorForMaxHeight(height: Int): String {
        return "bestvideo[height<=$height][ext=mp4][vcodec^=avc1]+bestaudio[ext=m4a]/bestvideo[height<=$height][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=$height]+bestaudio/best[height<=$height]/best[ext=mp4]/best"
    }

    /**
     * Resolves the finished playable media file in [workDir].
     * If yt-dlp / FFmpeg left separate unmerged video + audio track files, muxes them via
     * Android's MediaExtractor + MediaMuxer into a single MP4 so HD videos never lose audio.
     */
    internal fun resolveCompletedMediaFile(
        workDir: File,
        isAudioOnly: Boolean,
    ): File? {
        val ignoredSuffixes = setOf("part", "ytdl", "temp", "jpg", "jpeg", "png", "webp", "vtt", "srt", "ass", "json", "description")
        val mediaFiles = workDir.listFiles()
            ?.filter { file ->
                val ext = file.extension.lowercase(Locale.US)
                file.isFile && file.length() > 0L && ext !in ignoredSuffixes
            }
            .orEmpty()
        if (mediaFiles.isEmpty()) return null
        if (isAudioOnly || mediaFiles.size == 1) {
            return mediaFiles.maxByOrNull { it.length() }
        }

        val inspected = mediaFiles.map { file ->
            file to HlsMediaDownloader.inspectTrackPresence(file)
        }
        val alreadyMerged = inspected.firstOrNull { (_, tracks) -> tracks.first && tracks.second }?.first
        if (alreadyMerged != null) return alreadyMerged

        val videoOnly = inspected
            .filter { (_, tracks) -> tracks.first && !tracks.second }
            .maxByOrNull { it.first.length() }
            ?.first
        val audioOnlyFiles = inspected
            .filter { (_, tracks) -> !tracks.first && tracks.second }
            .map { it.first }

        if (videoOnly != null && audioOnlyFiles.isNotEmpty()) {
            val baseName = videoOnly.nameWithoutExtension.replace(Regex("\\.f\\d+$"), "").ifBlank { "merged_video" }
            val mergedTarget = File(workDir, "$baseName.mp4")
            val remuxTarget = if (mergedTarget == videoOnly) {
                File(workDir, "${baseName}_muxed.mp4")
            } else {
                mergedTarget
            }
            val muxed = runCatching {
                HlsMediaDownloader.remuxFilesToMp4(listOf(videoOnly) + audioOnlyFiles, remuxTarget)
            }.getOrDefault(false)
            if (muxed && remuxTarget.exists() && remuxTarget.length() > 0L) {
                runCatching { videoOnly.delete() }
                audioOnlyFiles.forEach { runCatching { it.delete() } }
                return remuxTarget
            }
        }
        return mediaFiles.maxByOrNull { it.length() }
    }

    internal fun formatApproxSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "~%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "~%.1f MB", mb)
        }
    }

    /**
     * Recognizes watch/post URLs on major video platforms so the floating download button can
     * appear even on MSE / SPA watch routes before an HTML5 <video> fallback element mounts.
     */
    fun isKnownVideoPlatformUrl(url: String): Boolean {
        val parsed = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.US) ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = parsed.host?.lowercase(Locale.US)?.removePrefix("www.") ?: return false
        val path = parsed.path?.lowercase(Locale.US).orEmpty()
        val query = parsed.query?.lowercase(Locale.US).orEmpty()

        return when {
            host == "youtu.be" -> path.length > 1
            host == "youtube.com" || host == "m.youtube.com" || host == "music.youtube.com" -> {
                (path == "/watch" && query.contains("v=")) ||
                    path.startsWith("/shorts/") ||
                    path.startsWith("/live/")
            }
            host == "vimeo.com" -> Regex("^/\\d+").containsMatchIn(path)
            host == "dailymotion.com" -> path.startsWith("/video/")
            host == "dai.ly" -> path.length > 1
            host == "twitch.tv" || host == "m.twitch.tv" -> {
                path.startsWith("/videos/") || path.contains("/clip/")
            }
            host == "tiktok.com" || host.endsWith(".tiktok.com") -> path.contains("/video/")
            host == "instagram.com" -> {
                path.startsWith("/reel/") || path.startsWith("/reels/") || path.startsWith("/p/") || path.startsWith("/tv/")
            }
            host == "facebook.com" || host == "m.facebook.com" || host == "fb.watch" -> {
                host == "fb.watch" || path.startsWith("/watch") || path.startsWith("/reel/") || path.contains("/videos/")
            }
            host == "x.com" || host == "twitter.com" || host == "mobile.twitter.com" -> path.contains("/status/")
            host == "reddit.com" || host == "old.reddit.com" -> path.contains("/comments/")
            host == "soundcloud.com" || host == "m.soundcloud.com" -> {
                path.count { it == '/' } >= 2 && !path.startsWith("/discover") && !path.startsWith("/search")
            }
            else -> false
        }
    }

    internal fun detectOutputMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val fromAndroid = runCatching {
            MimeTypeMap.getSingleton()?.getMimeTypeFromExtension(ext)
        }.getOrNull()
        if (!fromAndroid.isNullOrBlank()) return fromAndroid
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "opus", "ogg" -> "audio/ogg"
            else -> "video/mp4"
        }
    }
}
