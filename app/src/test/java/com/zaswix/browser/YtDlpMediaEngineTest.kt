package com.zaswix.browser

import com.zaswix.browser.data.DetectedMediaType
import com.zaswix.browser.data.MediaDetectionRepository
import com.zaswix.browser.engine.RawDetectedMedia
import com.zaswix.browser.engine.YtDlpMediaEngine
import com.zaswix.browser.engine.YtDlpMediaEngine.YtDlpFormatSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YtDlpMediaEngineTest {

    @Test
    fun `recognizes watch URLs on YouTube and streaming sites while skipping home feeds`() {
        assertTrue(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://m.youtube.com/watch?v=abc123"))
        assertTrue(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://www.youtube.com/shorts/xyz987"))
        assertTrue(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://youtu.be/dQw4w9WgXcQ"))
        assertTrue(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://vimeo.com/123456789"))
        assertTrue(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://www.instagram.com/reel/C9xyz/"))
        assertTrue(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://x.com/user/status/1234567890"))

        assertFalse(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://www.youtube.com/"))
        assertFalse(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://m.youtube.com/feed/subscriptions"))
        assertFalse(YtDlpMediaEngine.isKnownVideoPlatformUrl("https://www.google.com/search?q=cats"))
        assertFalse(YtDlpMediaEngine.isKnownVideoPlatformUrl("about:blank"))
    }

    @Test
    fun `builds resolution and audio variants from extracted VideoFormat list`() {
        val pageUrl = "https://www.youtube.com/watch?v=test"
        val audioFmt = YtDlpFormatSummary(
            vcodec = "none",
            acodec = "mp4a.40.2",
            height = 0,
            sizeBytes = 4L * 1024L * 1024L,
        )
        val video720 = YtDlpFormatSummary(
            vcodec = "avc1",
            acodec = "none",
            height = 720,
            sizeBytes = 20L * 1024L * 1024L,
        )
        val video1080 = YtDlpFormatSummary(
            vcodec = "avc1",
            acodec = "none",
            height = 1080,
            sizeBytes = 45L * 1024L * 1024L,
        )

        val variants = YtDlpMediaEngine.buildVariantsFromFormatSummaries(
            pageUrl = pageUrl,
            formats = listOf(audioFmt, video720, video1080),
        )

        assertTrue(variants.first().label.startsWith("1080p MP4"))
        assertEquals("720p", variants[1].resolution)
        assertTrue(variants.any { it.audioFormat == "m4a" })
        assertTrue(variants.any { it.audioFormat == "mp3" })
    }

    @Test
    fun `repository surfaces ytdlp candidates immediately without HEAD probe and updates SPA title`() {
        val repo = MediaDetectionRepository(scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
        val watchUrl = "https://m.youtube.com/watch?v=demo123"
        repo.onCandidateDetected(
            RawDetectedMedia(
                tabId = "tab-yt",
                isPrivate = false,
                url = watchUrl,
                kind = "ytdlp",
                title = "Loading...",
                poster = "",
                pageUrl = watchUrl,
                frameUrl = watchUrl,
                durationSeconds = -1.0,
                drm = false,
                playbackStarted = false,
                userAgent = "Mozilla/5.0",
            ),
        )

        val detected = repo.mediaByTab.value["tab-yt"].orEmpty()
        assertEquals(1, detected.size)
        assertEquals(DetectedMediaType.YTDLP, detected.first().mediaType)
        assertTrue(detected.first().hlsVariants.isNotEmpty())

        repo.updateTitleForPage("tab-yt", watchUrl, "My YouTube Video")
        assertEquals("My YouTube Video", repo.mediaByTab.value["tab-yt"]!!.first().title)
    }

    @Test
    fun `sanitizeUrl canonicalizes YouTube watch, shorts, and live links`() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            YtDlpMediaEngine.sanitizeUrl("https://youtu.be/dQw4w9WgXcQ?si=abc123"),
        )
        assertEquals(
            "https://www.youtube.com/watch?v=xyz987",
            YtDlpMediaEngine.sanitizeUrl("https://m.youtube.com/shorts/xyz987?feature=share"),
        )
        assertEquals(
            "https://www.youtube.com/watch?v=live123",
            YtDlpMediaEngine.sanitizeUrl("https://www.youtube.com/live/live123?pp=test"),
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            YtDlpMediaEngine.sanitizeUrl("https://m.youtube.com/watch?v=abc123&list=RDabc123&index=2"),
        )
    }

    @Test
    fun `detects outdated extractor errors and formats engine status cleanly`() {
        assertTrue(YtDlpMediaEngine.looksLikeOutdatedExtractorError("WARNING: Your yt-dlp version is older than 90 days"))
        assertTrue(YtDlpMediaEngine.looksLikeOutdatedExtractorError("ERROR: Unable to extract nsig function"))
        assertTrue(YtDlpMediaEngine.looksLikeOutdatedExtractorError("HTTP Error 403: Forbidden"))
        assertFalse(YtDlpMediaEngine.looksLikeOutdatedExtractorError("User cancelled download"))

        assertEquals(
            "yt-dlp v2026.12.02.020153 (Python 3.12)",
            YtDlpMediaEngine.formatEngineStatusLabel("2026.12.02.020153"),
        )
        assertEquals(
            "yt-dlp (Bundled • Tap OTA Update)",
            YtDlpMediaEngine.formatEngineStatusLabel(null),
        )
    }

    @Test
    fun `format selectors include best fallback and Netscape cookie export avoids deprecated header`() {
        assertTrue(YtDlpMediaEngine.DEFAULT_VIDEO_SELECTOR.endsWith("/best"))
        assertTrue(YtDlpMediaEngine.videoSelectorForMaxHeight(720).endsWith("/best"))
        assertTrue(
            YtDlpMediaEngine.looksLikeRequestedFormatUnavailable(
                "ERROR: [generic] clip: Requested format is not available. Use --list-formats",
            ),
        )

        val netscape = YtDlpMediaEngine.formatNetscapeCookieContents(
            pageUrl = "https://example.com/watch/123",
            rawCookie = "session_id=abc123; theme=dark",
        )
        assertTrue(netscape.startsWith("# Netscape HTTP Cookie File"))
        assertTrue(netscape.contains(".example.com\tTRUE\t/\tTRUE\t2147483647\tsession_id\tabc123"))
        assertTrue(netscape.contains(".example.com\tTRUE\t/\tTRUE\t2147483647\ttheme\tdark"))
    }

    @Test
    fun `parses -J single json metadata with tbr size fallback, subtitles, and thumbnail`() {
        val rawJson = """
            {
              "title": "Sample Tech Review - YouTube",
              "duration": 120,
              "thumbnail": "https://i.ytimg.com/vi/abc123/maxresdefault.jpg",
              "subtitles": {
                "en": [{"ext": "vtt"}],
                "hi": [{"ext": "vtt"}]
              },
              "automatic_captions": {
                "es": [{"ext": "vtt"}],
                "live_chat": []
              },
              "formats": [
                {"vcodec": "avc1", "acodec": "none", "height": 1080, "tbr": 2000.0},
                {"vcodec": "none", "acodec": "mp4a.40.2", "height": 0, "filesize": 2000000}
              ]
            }
        """.trimIndent().replace("\n", " ")

        val meta = YtDlpMediaEngine.parseSingleJsonMetadata(rawJson, "https://www.youtube.com/watch?v=abc123")
        assertTrue(meta != null)
        meta!!
        assertEquals("Sample Tech Review", meta.title)
        assertEquals(120.0, meta.durationSeconds, 0.01)
        assertTrue(meta.availableSubtitles.containsAll(listOf("en", "hi", "es")))
        assertFalse(meta.availableSubtitles.contains("live_chat"))
        val topVariant = meta.variants.first()
        assertEquals("1080p", topVariant.resolution)
        // 2000 kbps * 120s = 30_000_000 bytes video + 2_000_000 bytes audio = 32_000_000 bytes
        assertEquals(32_000_000L, topVariant.estimatedSizeBytes)
        assertTrue(topVariant.label.contains("MB"))
    }

    @Test
    fun `parses yt-dlp download progress line telemetry and clip byte estimate`() {
        val dlUpdate = YtDlpMediaEngine.parseProgressLine(
            progress = 42.5f,
            etaInSeconds = 15L,
            line = "[download]  42.5% of ~  50.00MiB at    2.35MiB/s ETA 00:15",
        )
        assertEquals(42, dlUpdate.percent)
        assertEquals("2.35MiB/s", dlUpdate.speedLabel)
        assertEquals(15L, dlUpdate.etaSeconds)
        assertEquals("Downloading...", dlUpdate.stageLabel)
        assertTrue(dlUpdate.reportedTotalBytes > 50_000_000L)

        val mergeUpdate = YtDlpMediaEngine.parseProgressLine(
            progress = -1f,
            etaInSeconds = -1L,
            line = "[Merger] Merging formats into \"output.mp4\"",
            lastPercent = 98,
        )
        assertEquals(98, mergeUpdate.percent)
        assertEquals("Merging FFmpeg...", mergeUpdate.stageLabel)

        val clipBytes = com.zaswix.browser.engine.DownloadExecutor.estimateSectionBytes(
            fullBytes = 100L * 1024L * 1024L,
            totalDurationSeconds = 120.0,
            sectionRange = "0:30-1:30",
        )
        assertEquals(50L * 1024L * 1024L, clipBytes)
    }

    @Test
    fun `extracts dubbed multi-audio tracks preferring non-DRC m4a and builds multistream selector`() {
        val rawJson = """
            {
              "title": "MrBeast Dubbed Video",
              "duration": 60,
              "formats": [
                {"format_id": "137", "vcodec": "avc1", "acodec": "none", "height": 1080, "ext": "mp4", "filesize": 40000000},
                {"format_id": "251-0", "vcodec": "none", "acodec": "opus", "ext": "webm", "language": "en", "language_preference": 10, "format_note": "English original, medium", "abr": 130.0},
                {"format_id": "140-0", "vcodec": "none", "acodec": "mp4a.40.2", "ext": "m4a", "language": "en", "language_preference": 10, "format_note": "English original, medium", "abr": 129.0, "filesize": 1000000},
                {"format_id": "140-1-drc", "vcodec": "none", "acodec": "mp4a.40.2", "ext": "m4a", "language": "hi", "language_preference": -1, "format_note": "Hindi, medium (DRC)", "abr": 129.0, "filesize": 1000000},
                {"format_id": "140-1", "vcodec": "none", "acodec": "mp4a.40.2", "ext": "m4a", "language": "hi", "language_preference": -1, "format_note": "Hindi, medium", "abr": 129.0, "filesize": 1100000},
                {"format_id": "251-2", "vcodec": "none", "acodec": "opus", "ext": "webm", "language": "es", "language_preference": -1, "format_note": "Spanish, medium", "abr": 130.0, "filesize": 1050000}
              ]
            }
        """.trimIndent().replace("\n", " ")

        val meta = YtDlpMediaEngine.parseSingleJsonMetadata(rawJson, "https://www.youtube.com/watch?v=dub123")!!
        assertEquals(3, meta.availableAudioTracks.size)

        val firstTrack = meta.availableAudioTracks[0]
        assertEquals("en", firstTrack.languageCode)
        assertEquals("140-0", firstTrack.formatId)
        assertTrue(firstTrack.isDefault)
        assertTrue(firstTrack.label.contains("Original"))

        val secondTrack = meta.availableAudioTracks[1]
        assertEquals("hi", secondTrack.languageCode)
        assertEquals("140-1", secondTrack.formatId)
        assertFalse(secondTrack.isDefault)

        val multiResolved = YtDlpMediaEngine.resolveEffectiveFormatSelector(
            requestedFormatSelector = YtDlpMediaEngine.videoSelectorForMaxHeight(1080),
            audioFormat = "",
            selectedAudioSelectors = listOf(firstTrack.formatSelector, secondTrack.formatSelector),
        )
        assertTrue(multiResolved.useAudioMultistreams)
        assertTrue(multiResolved.formatSelector.contains("[height<=1080]"))
        assertTrue(multiResolved.formatSelector.contains("140-0"))
        assertTrue(multiResolved.formatSelector.contains("140-1"))

        val singleAudioResolved = YtDlpMediaEngine.resolveEffectiveFormatSelector(
            requestedFormatSelector = "bestaudio/best",
            audioFormat = "mp3",
            selectedAudioSelectors = listOf(secondTrack.formatSelector),
        )
        assertFalse(singleAudioResolved.useAudioMultistreams)
        assertTrue(singleAudioResolved.formatSelector.contains("140-1"))
    }

    @Test
    fun `detects subtitle 429 errors and sanitizes all-subtitles spam`() {
        assertTrue(
            YtDlpMediaEngine.looksLikeSubtitleDownloadError(
                "ERROR: Unable to download video subtitles for 'ab-ar': HTTP Error 429: Too Many Requests",
            ),
        )
        assertFalse(
            YtDlpMediaEngine.looksLikeSubtitleDownloadError("Sign in to confirm you are not a bot"),
        )

        val sanitizedAll = YtDlpMediaEngine.sanitizeSubtitleLanguages("all")
        assertFalse(sanitizedAll.equals("all", ignoreCase = true))
        assertTrue(sanitizedAll.contains("-live_chat"))
        assertTrue(sanitizedAll.contains("en.*"))

        val hdSelector = YtDlpMediaEngine.videoSelectorForMaxHeight(720)
        assertTrue(hdSelector.contains("vcodec^=avc1"))
        assertTrue(hdSelector.contains("bestaudio[ext=m4a]"))
    }
}
