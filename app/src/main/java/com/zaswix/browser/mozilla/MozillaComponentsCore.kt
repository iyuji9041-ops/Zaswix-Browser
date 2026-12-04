package com.zaswix.browser.mozilla

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.zaswix.browser.data.DownloadRecord
import com.zaswix.browser.data.DownloadStatus
import com.zaswix.browser.engine.GeckoRuntimeProvider
import com.zaswix.browser.engine.TabsState
import com.zaswix.browser.model.OmniboxInputParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import mozilla.components.browser.domains.autocomplete.ShippedDomainsProvider
import mozilla.components.browser.engine.gecko.GeckoEngine
import mozilla.components.browser.engine.gecko.fetch.GeckoViewFetchClient
import mozilla.components.browser.icons.BrowserIcons
import mozilla.components.browser.icons.IconRequest
import mozilla.components.browser.state.action.ContentAction
import mozilla.components.browser.state.action.DownloadAction
import mozilla.components.browser.state.action.TabListAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.SecurityInfo
import mozilla.components.browser.state.state.content.DownloadState
import mozilla.components.browser.state.state.createTab
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.DefaultSettings
import mozilla.components.concept.engine.Engine
import mozilla.components.concept.fetch.Client
import java.io.File

data class DownloadExtraMetadata(
    val streamType: String = "",
    val progressPercent: Int = -1,
    val errorMessage: String = "",
    val contentUri: String = "",
    val tempFilePath: String = "",
    val isPrivate: Boolean = false,
    val speedLabel: String = "",
    val etaSeconds: Long = -1L,
    val downloadStage: String = "",
)

/**
 * Mozilla Android Components bridge sharing the single process-wide GeckoRuntime
 * from [GeckoRuntimeProvider].
 *
 * Powers Firefox UI components (`BrowserToolbar`, `TabCounterToolbarButton`,
 * `BrowserMenuController`, `ShippedDomainsProvider`) and keeps every download
 * (direct HTTP, HLS, yt-dlp, and FFmpeg-merged media) synchronized inside
 * Mozilla's [BrowserStore] (`BrowserState.downloads`) so it appears in the
 * Firefox Download Manager.
 */
class MozillaComponentsCore(context: Context) {

    private val appContext = context.applicationContext

    val store: BrowserStore by lazy {
        BrowserStore(initialState = BrowserState())
    }

    val engine: Engine by lazy {
        GeckoEngine(
            context = appContext,
            defaultSettings = DefaultSettings(),
            runtime = GeckoRuntimeProvider.getOrCreate(appContext),
        )
    }

    val client: Client by lazy {
        GeckoViewFetchClient(
            context = appContext,
            runtime = GeckoRuntimeProvider.getOrCreate(appContext),
        )
    }

    val shippedDomainsProvider: ShippedDomainsProvider by lazy {
        ShippedDomainsProvider().also { provider ->
            runCatching { provider.initialize(appContext) }
        }
    }

    val icons: BrowserIcons by lazy {
        BrowserIcons(
            context = appContext,
            httpClient = client,
        )
    }

    private val _downloadExtras = MutableStateFlow<Map<String, DownloadExtraMetadata>>(emptyMap())
    val downloadExtras: StateFlow<Map<String, DownloadExtraMetadata>> = _downloadExtras.asStateFlow()

    private val lock = Any()
    private val lastSyncedDownloads = HashMap<String, DownloadState>()

    /**
     * Synchronizes all Zaswix downloads (direct HTTP, HLS, yt-dlp + FFmpeg, and private tab
     * downloads) into [BrowserStore.state.downloads] so Firefox Download Manager displays them
     * live alongside standard browser downloads.
     */
    fun syncDownloads(records: List<DownloadRecord>) {
        synchronized(lock) {
            val baseDownloadsDir = runCatching {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path
            }.getOrElse { File(appContext.filesDir, "downloads").path }

            val incomingById = LinkedHashMap<String, DownloadState>(records.size)
            val nextExtras = LinkedHashMap<String, DownloadExtraMetadata>(records.size)

            for (record in records) {
                val targetDir = if (record.relativeSubdir.isNotBlank()) {
                    File(baseDownloadsDir, record.relativeSubdir).path
                } else {
                    baseDownloadsDir
                }
                val mapped = mapToMozillaDownloadState(record, targetDir)
                incomingById[record.id] = mapped
                nextExtras[record.id] = DownloadExtraMetadata(
                    streamType = record.streamType,
                    progressPercent = record.progressPercent,
                    errorMessage = record.errorMessage,
                    contentUri = record.contentUri,
                    tempFilePath = record.tempFilePath,
                    isPrivate = record.isPrivate,
                    speedLabel = record.speedLabel,
                    etaSeconds = record.etaSeconds,
                    downloadStage = record.downloadStage,
                )
            }

            _downloadExtras.value = nextExtras

            // Remove entries deleted from BrowserRepository
            val existingIds = lastSyncedDownloads.keys.toList()
            for (oldId in existingIds) {
                if (!incomingById.containsKey(oldId)) {
                    lastSyncedDownloads.remove(oldId)
                    store.dispatch(DownloadAction.RemoveDownloadAction(downloadId = oldId))
                }
            }

            // Add or update active/completed entries in BrowserStore
            for ((id, nextState) in incomingById) {
                val prev = lastSyncedDownloads[id]
                if (prev == null) {
                    lastSyncedDownloads[id] = nextState
                    store.dispatch(DownloadAction.AddDownloadAction(download = nextState))
                } else if (prev != nextState) {
                    lastSyncedDownloads[id] = nextState
                    store.dispatch(DownloadAction.UpdateDownloadAction(download = nextState))
                }
            }
        }
    }

    /**
     * Mirrors active tabs and selected tab metadata from [com.zaswix.browser.engine.TabManager]
     * into Mozilla [BrowserStore] so Firefox UI widgets (such as `TabCounterToolbarButton`)
     * stay live without duplicating GeckoView sessions or reloading pages on UI switch.
     */
    fun syncTabs(tabsState: TabsState) {
        synchronized(lock) {
            val storeTabsById = store.state.tabs.associateBy { it.id }
            val desiredIds = tabsState.tabs.map { it.id }.toSet()

            for (existing in store.state.tabs) {
                if (existing.id !in desiredIds) {
                    store.dispatch(TabListAction.RemoveTabAction(tabId = existing.id))
                }
            }

            for (tab in tabsState.tabs) {
                val existing = storeTabsById[tab.id]
                val resolvedUrl = if (tab.isBlank) "about:blank" else tab.url
                val host = OmniboxInputParser.extractDisplayHost(resolvedUrl)
                val security = if (tab.isBlank) {
                    SecurityInfo.Unknown
                } else {
                    SecurityInfo.from(isSecure = tab.isSecure, host = host)
                }

                if (existing == null) {
                    val created = createTab(
                        url = resolvedUrl,
                        private = tab.isPrivate,
                        id = tab.id,
                        title = tab.title,
                        securityInfo = security,
                    )
                    store.dispatch(
                        TabListAction.AddTabAction(
                            tab = created,
                            select = tab.id == tabsState.activeTabId,
                        ),
                    )
                } else {
                    if (existing.content.url != resolvedUrl) {
                        store.dispatch(ContentAction.UpdateUrlAction(tab.id, resolvedUrl))
                    }
                    if (existing.content.title != tab.title) {
                        store.dispatch(ContentAction.UpdateTitleAction(tab.id, tab.title))
                    }
                    if (existing.content.loading != tab.isLoading) {
                        store.dispatch(ContentAction.UpdateLoadingStateAction(tab.id, tab.isLoading))
                    }
                    if (existing.content.progress != tab.progress) {
                        store.dispatch(ContentAction.UpdateProgressAction(tab.id, tab.progress))
                    }
                    if (existing.content.securityInfo != security) {
                        store.dispatch(ContentAction.UpdateSecurityInfoAction(tab.id, security))
                    }
                }
            }

            val desiredSelected = tabsState.activeTabId
            if (desiredSelected != null && store.state.selectedTabId != desiredSelected && desiredSelected in desiredIds) {
                store.dispatch(TabListAction.SelectTabAction(desiredSelected))
            }
        }
    }

    companion object {
        @Volatile
        private var instance: MozillaComponentsCore? = null

        fun getInstance(context: Context): MozillaComponentsCore {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: MozillaComponentsCore(context.applicationContext).also {
                    instance = it
                }
            }
        }

        internal fun mapToMozillaDownloadState(
            record: DownloadRecord,
            directoryPath: String,
        ): DownloadState {
            val mappedStatus = when (record.status) {
                DownloadStatus.DOWNLOADING -> DownloadState.Status.DOWNLOADING
                DownloadStatus.PAUSED -> DownloadState.Status.PAUSED
                DownloadStatus.COMPLETED -> DownloadState.Status.COMPLETED
                DownloadStatus.FAILED -> DownloadState.Status.FAILED
                DownloadStatus.CANCELLED -> DownloadState.Status.CANCELLED
            }
            return DownloadState(
                url = record.url,
                fileName = record.fileName,
                contentType = record.mimeType.takeIf { it.isNotBlank() },
                contentLength = record.totalBytes.takeIf { it > 0L },
                currentBytesCopied = record.bytesDownloaded.coerceAtLeast(0L),
                status = mappedStatus,
                userAgent = record.userAgent.takeIf { it.isNotBlank() },
                directoryPath = directoryPath,
                referrerUrl = record.referer.takeIf { it.isNotBlank() },
                skipConfirmation = true,
                id = record.id,
                private = record.isPrivate,
                createdTime = record.createdAt,
                etag = record.etag.takeIf { it.isNotBlank() },
            )
        }

        fun buildIconRequest(
            url: String,
            isPrivate: Boolean = false,
            size: IconRequest.Size = IconRequest.Size.LAUNCHER,
        ): IconRequest {
            val parsed = runCatching { Uri.parse(url) }.getOrNull()
            val scheme = parsed?.scheme?.takeIf {
                it.equals("https", ignoreCase = true) || it.equals("http", ignoreCase = true)
            } ?: "https"
            val host = parsed?.host?.trim()?.takeIf { it.isNotBlank() }
            val resources = buildList {
                if (host != null) {
                    val baseOrigin = "$scheme://$host"
                    add(
                        IconRequest.Resource(
                            url = "$baseOrigin/apple-touch-icon.png",
                            type = IconRequest.Resource.Type.APPLE_TOUCH_ICON,
                        ),
                    )
                    add(
                        IconRequest.Resource(
                            url = "$baseOrigin/favicon.ico",
                            type = IconRequest.Resource.Type.FAVICON,
                        ),
                    )
                    val desktopHost = when {
                        host.startsWith("en.m.", ignoreCase = true) -> "en.${host.substring(5)}"
                        host.startsWith("m.", ignoreCase = true) -> "www.${host.substring(2)}"
                        else -> null
                    }
                    if (desktopHost != null && !desktopHost.equals(host, ignoreCase = true)) {
                        val desktopOrigin = "$scheme://$desktopHost"
                        add(
                            IconRequest.Resource(
                                url = "$desktopOrigin/apple-touch-icon.png",
                                type = IconRequest.Resource.Type.APPLE_TOUCH_ICON,
                            ),
                        )
                        add(
                            IconRequest.Resource(
                                url = "$desktopOrigin/favicon.ico",
                                type = IconRequest.Resource.Type.FAVICON,
                            ),
                        )
                    }
                }
            }
            return IconRequest(
                url = url,
                size = size,
                resources = resources,
                isPrivate = isPrivate,
                waitOnNetworkLoad = true,
            )
        }
    }
}
