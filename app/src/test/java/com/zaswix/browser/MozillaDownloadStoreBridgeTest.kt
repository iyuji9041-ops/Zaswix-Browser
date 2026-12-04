package com.zaswix.browser

import com.zaswix.browser.data.DownloadRecord
import com.zaswix.browser.data.DownloadStatus
import com.zaswix.browser.mozilla.MozillaComponentsCore
import mozilla.components.browser.state.action.DownloadAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.content.DownloadState
import mozilla.components.browser.state.store.BrowserStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MozillaDownloadStoreBridgeTest {

    @Test
    fun `mapToMozillaDownloadState preserves yt-dlp and direct download metadata`() {
        val ytRecord = DownloadRecord(
            id = "dl-ytdlp-1",
            fileName = "Sample Video.mp4",
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            mimeType = "video/mp4",
            bytesDownloaded = 5_000_000L,
            totalBytes = 10_000_000L,
            status = DownloadStatus.DOWNLOADING,
            isPrivate = false,
            relativeSubdir = "Zaswix",
            streamType = "ytdlp",
            progressPercent = 50,
        )

        val mapped = MozillaComponentsCore.mapToMozillaDownloadState(ytRecord, "/sdcard/Download/Zaswix")
        assertEquals("dl-ytdlp-1", mapped.id)
        assertEquals("Sample Video.mp4", mapped.fileName)
        assertEquals("video/mp4", mapped.contentType)
        assertEquals(10_000_000L, mapped.contentLength)
        assertEquals(5_000_000L, mapped.currentBytesCopied)
        assertEquals(DownloadState.Status.DOWNLOADING, mapped.status)
        assertFalse(mapped.private)
    }

    @Test
    fun `BrowserStore records and updates mapped DownloadState entries`() {
        val store = BrowserStore(initialState = BrowserState())
        val initial = MozillaComponentsCore.mapToMozillaDownloadState(
            DownloadRecord(
                id = "dl-1",
                fileName = "clip.mp4",
                url = "https://example.com/clip.mp4",
                mimeType = "video/mp4",
                status = DownloadStatus.DOWNLOADING,
                isPrivate = true,
                streamType = "hls",
            ),
            "/data/user/0/com.zaswix.browser/files/private_downloads",
        )
        store.dispatch(DownloadAction.AddDownloadAction(initial))
        val added = store.state.downloads["dl-1"]
        assertEquals(DownloadState.Status.DOWNLOADING, added?.status)
        assertTrue(added?.private == true)

        val completed = initial.copy(
            status = DownloadState.Status.COMPLETED,
            currentBytesCopied = 2048L,
            contentLength = 2048L,
        )
        store.dispatch(DownloadAction.UpdateDownloadAction(completed))
        assertEquals(DownloadState.Status.COMPLETED, store.state.downloads["dl-1"]?.status)
        assertEquals(2048L, store.state.downloads["dl-1"]?.currentBytesCopied)
    }
}
