package com.zaswix.browser.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zaswix.browser.R
import com.zaswix.browser.data.BookmarkItem
import com.zaswix.browser.data.BookmarkRepository
import com.zaswix.browser.data.BrowserPreferences
import com.zaswix.browser.data.BrowserRepository
import com.zaswix.browser.data.DetectedMedia
import com.zaswix.browser.data.DohMode
import com.zaswix.browser.data.DohProvider
import com.zaswix.browser.data.DownloadRecord
import com.zaswix.browser.data.EncryptedBackupManager
import com.zaswix.browser.data.DownloadStatus
import com.zaswix.browser.data.HistoryEntry
import com.zaswix.browser.data.HlsVariant
import com.zaswix.browser.data.IncognitoDownloadMode
import com.zaswix.browser.data.MediaDetectionRepository
import com.zaswix.browser.data.PasswordVaultRepository
import com.zaswix.browser.data.PrivacyPreferences
import com.zaswix.browser.data.SavedLogin
import com.zaswix.browser.data.SitePermissionSetting
import com.zaswix.browser.data.SiteSettings
import com.zaswix.browser.data.VaultState
import com.zaswix.browser.engine.ActiveExtensionPopup
import com.zaswix.browser.engine.ActivePromptRequest
import com.zaswix.browser.engine.BrowserAutocompleteDelegate
import com.zaswix.browser.engine.BrowserPermissionDelegate
import com.zaswix.browser.engine.BrowserPromptDelegate
import com.zaswix.browser.engine.ContextMenuRequest
import com.zaswix.browser.engine.DownloadExecutor
import com.zaswix.browser.engine.DownloadForegroundService
import com.zaswix.browser.engine.ExtensionActionDelegate
import com.zaswix.browser.engine.ExtensionManager
import com.zaswix.browser.engine.ExtensionPromptRequest
import com.zaswix.browser.engine.GeckoRuntimeProvider
import com.zaswix.browser.engine.ManagedExtension
import com.zaswix.browser.engine.OmniboxSuggestion
import com.zaswix.browser.engine.PendingAndroidPermissionsRequest
import com.zaswix.browser.engine.PendingLoginSavePrompt
import com.zaswix.browser.engine.PendingLoginSelectPrompt
import com.zaswix.browser.engine.PendingPopupRequest
import com.zaswix.browser.engine.PendingSitePermissionDialog
import com.zaswix.browser.engine.SearchSuggestionProvider
import com.zaswix.browser.engine.TabManager
import com.zaswix.browser.engine.TabsState
import com.zaswix.browser.media.MediaPlaybackService
import com.zaswix.browser.model.SearchEngine
import com.zaswix.browser.ZaswixApplication
import com.zaswix.browser.MemoryTrimDispatcher
import com.zaswix.browser.mozilla.MozillaComponentsCore
import com.zaswix.browser.util.CrashLogManager
import com.zaswix.browser.util.DefaultBrowserHelper
import com.zaswix.browser.util.IncomingIntentHelper
import com.zaswix.browser.util.WebAppShortcutHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.Autocomplete
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

enum class ActiveModal {
    NONE,
    TOOLS,
    TAB_SWITCHER,
    EXTENSIONS,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    SETTINGS,
    PASSWORDS,
    SITE_SETTINGS,
    SHRED_CONFIRM,
    INSTALL_WEBAPP,
    DETECTED_MEDIA,
    CUSTOMIZE_HOME,
}

data class BrowserUiState(
    val tabsState: TabsState = TabsState(),
    val preferences: PrivacyPreferences = PrivacyPreferences(),
    val activeModal: ActiveModal = ActiveModal.NONE,
    val bookmarks: List<BookmarkItem> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val downloads: List<DownloadRecord> = emptyList(),
    val savedLogins: List<SavedLogin> = emptyList(),
    val vaultState: VaultState = VaultState.READY,
    val installedExtensions: List<ManagedExtension> = emptyList(),
    val isInstallingExtension: Boolean = false,
    val isCheckingExtensionUpdates: Boolean = false,
    val isShredding: Boolean = false,
    val isWebAppMode: Boolean = false,
    val webAppTitle: String = "",
    val isDefaultBrowser: Boolean = false,
    val pendingExtensionPrompt: ExtensionPromptRequest? = null,
    val activeExtensionPopup: ActiveExtensionPopup? = null,
    val contextMenuRequest: ContextMenuRequest? = null,
) {
    val isCurrentPageBookmarked: Boolean
        get() {
            val currentUrl = tabsState.activeTab?.url ?: return false
            if (currentUrl.isBlank() || tabsState.activeTab?.isBlank == true) return false
            return bookmarks.any { it.url.equals(currentUrl, ignoreCase = true) }
        }
}

sealed interface PendingIncognitoDownload {
    val displayFileName: String

    data class ExternalResponse(
        val session: GeckoSession,
        val response: WebResponse,
        override val displayFileName: String,
    ) : PendingIncognitoDownload

    data class Image(
        val imageUrl: String,
        val referer: String,
        override val displayFileName: String,
    ) : PendingIncognitoDownload

    data class DetectedMediaItem(
        val media: DetectedMedia,
        val variant: HlsVariant?,
        val ytDlpOptions: com.zaswix.browser.engine.YtDlpDownloadOptions,
        override val displayFileName: String,
    ) : PendingIncognitoDownload

    data class PagePdf(
        val title: String,
        val pageUrl: String,
        override val displayFileName: String,
    ) : PendingIncognitoDownload
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    @Volatile
    private var engineConfigured = false
    @Volatile
    private var firstFrameHandled = false
    @Volatile
    private var startupDataLoaded = false
    private val startupDataMutex = Mutex()
    private val runtimeProvider: () -> org.mozilla.geckoview.GeckoRuntime = {
        ensureEngineConfigured()
    }
    private val preferencesStore = BrowserPreferences(appContext)
    private val bookmarkRepository = BookmarkRepository(appContext)
    // Shared singleton ensures DownloadForegroundService updates stream directly into uiState.
    private val repository = BrowserRepository.getInstance(appContext)
    private val passwordVault = PasswordVaultRepository(appContext)
    val mozillaCore: MozillaComponentsCore = MozillaComponentsCore.getInstance(appContext)

    private val preferencesFlow = preferencesStore.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PrivacyPreferences(),
    )

    val promptDelegate: BrowserPromptDelegate = BrowserPromptDelegate(
        isPasswordSavingEnabled = { preferencesFlow.value.passwordSavingEnabled },
        isPopupAllowedForCurrentSite = {
            val activeUrl = tabManager.state.value.activeTab?.url.orEmpty()
            preferencesFlow.value.siteSettingsFor(activeUrl).popups == SitePermissionSetting.ALLOW
        },
        onAllowBlockedPopupUrl = { blockedUrl ->
            val isPrivate = tabManager.state.value.activeTab?.isPrivate == true
            tabManager.createNewTab(initialUrl = blockedUrl, isPrivate = isPrivate)
        },
    )
    val permissionDelegate = BrowserPermissionDelegate(
        appContext = appContext,
        siteSettingsProvider = { urlOrHost -> preferencesFlow.value.siteSettingsFor(urlOrHost) },
        autoplayPolicyProvider = { preferencesFlow.value.autoplayPolicy },
    )

    val activePrompt: StateFlow<ActivePromptRequest?> = promptDelegate.activePrompt
    val pendingPopup: StateFlow<PendingPopupRequest?> = promptDelegate.pendingPopup
    val pendingLoginSave: StateFlow<PendingLoginSavePrompt?> = promptDelegate.pendingLoginSave
    val pendingLoginSelect: StateFlow<PendingLoginSelectPrompt?> = promptDelegate.pendingLoginSelect
    val pendingAndroidPermissions: StateFlow<PendingAndroidPermissionsRequest?> =
        permissionDelegate.pendingAndroidPermissions
    val pendingSitePermission: StateFlow<PendingSitePermissionDialog?> =
        permissionDelegate.pendingSitePermission

    private val contextMenuRequest = MutableStateFlow<ContextMenuRequest?>(null)

    private lateinit var extensionManager: ExtensionManager

    private val mediaDetectionRepository: MediaDetectionRepository = MediaDetectionRepository(
        cookieProvider = { url, isPrivate ->
            tabManager.queryCookiesForUrl(url, isPrivate)
        },
        scope = viewModelScope,
    )

    val detectedMediaByTab: StateFlow<Map<String, List<DetectedMedia>>> = mediaDetectionRepository.mediaByTab
    val playbackStartedTabs: StateFlow<Set<String>> = mediaDetectionRepository.playbackStartedTabs

    private val tabManager: TabManager = TabManager(
        appContext = appContext,
        runtimeProvider = runtimeProvider,
        repository = repository,
        scope = viewModelScope,
        promptDelegate = promptDelegate,
        permissionDelegate = permissionDelegate,
        onContextMenuRequested = { request ->
            contextMenuRequest.value = request
        },
        onDownloadRequested = { session, response ->
            startDownload(session, response)
        },
        onAmoExtensionInstallRequested = { xpiUri ->
            installExtensionFromAmo(xpiUri)
        },
        onSessionAttached = { session ->
            if (::extensionManager.isInitialized) {
                extensionManager.attachDelegatesForSession(session)
            }
        },
        onSessionDetached = { session ->
            if (::extensionManager.isInitialized) {
                extensionManager.detachDelegatesForSession(session)
            }
        },
        onLastPrivateTabClosed = {
            clearPrivateDownloadsSession()
        },
        siteSettingsProvider = { urlOrHost -> preferencesFlow.value.siteSettingsFor(urlOrHost) },
        globalTextSizeProvider = { preferencesFlow.value.textSizePercent },
        onMediaDetected = { raw ->
            mediaDetectionRepository.onCandidateDetected(raw)
        },
        onMediaPlaybackStarted = { tabId ->
            mediaDetectionRepository.markPlaybackStarted(tabId)
        },
        onTabMediaCleared = { tabId ->
            mediaDetectionRepository.clearTab(tabId)
        },
        onMediaPageTitleUpdated = { tabId, url, title ->
            mediaDetectionRepository.updateTitleForPage(tabId, url, title)
        },
        adBlockerEnabledProvider = { preferencesFlow.value.adBlockerEnabled },
        openLinksInSameTabProvider = { preferencesFlow.value.openLinksInSameTab },
    )

    private val extensionActionDelegate: ExtensionActionDelegate = ExtensionActionDelegate(
        runtimeProvider = runtimeProvider,
        isActiveTabPrivate = { tabManager.state.value.activeTab?.isPrivate == true },
        onOpenNewTabFromPopup = { uri -> tabManager.openNewTabForExternalSession(uri) },
        promptDelegate = promptDelegate,
        permissionDelegate = permissionDelegate,
    )

    private val autocompleteDelegate = BrowserAutocompleteDelegate(
        vault = passwordVault,
        scope = viewModelScope,
        isPasswordSavingEnabled = { preferencesFlow.value.passwordSavingEnabled },
        isActiveTabPrivate = { tabManager.state.value.activeTab?.isPrivate == true },
        onSaveFailed = { emitMessage(appContext.getString(R.string.snackbar_password_save_failed)) },
    )

    init {
        extensionManager = ExtensionManager(
            runtimeProvider = runtimeProvider,
            scope = viewModelScope,
            actionDelegate = extensionActionDelegate,
            onExtensionRequestedNewTab = { uri -> tabManager.openNewTabForExternalSession(uri) },
            activeSessionProvider = { tabManager.state.value.activeSession },
        )
        MemoryTrimDispatcher.register { level ->
            onTrimMemory(level)
        }
    }

    private val activeModal = MutableStateFlow(ActiveModal.NONE)
    private val isInstallingExtension = MutableStateFlow(false)
    private val isCheckingExtensionUpdates = MutableStateFlow(false)
    private val isShredding = MutableStateFlow(false)
    private val isWebAppMode = MutableStateFlow(false)
    private val webAppTitle = MutableStateFlow("")
    private val isDefaultBrowser = MutableStateFlow(DefaultBrowserHelper.isDefaultBrowser(appContext))

    private val _pendingCrashReport = MutableStateFlow<String?>(null)
    val pendingCrashReport: StateFlow<String?> = _pendingCrashReport.asStateFlow()

    private val _pendingIncognitoDownload = MutableStateFlow<PendingIncognitoDownload?>(null)
    val pendingIncognitoDownload: StateFlow<PendingIncognitoDownload?> =
        _pendingIncognitoDownload.asStateFlow()

    private val _isUpdatingExtractor = MutableStateFlow(false)
    val isUpdatingExtractor: StateFlow<Boolean> = _isUpdatingExtractor.asStateFlow()

    private val _engineStatus = MutableStateFlow("yt-dlp (Python 3.12)")
    val engineStatus: StateFlow<String> = _engineStatus.asStateFlow()

    private val _otaButtonLabel = MutableStateFlow("OTA Update")
    val otaButtonLabel: StateFlow<String> = _otaButtonLabel.asStateFlow()

    private val _otaUpdateStatus = MutableStateFlow<String?>(null)
    val otaUpdateStatus: StateFlow<String?> = _otaUpdateStatus.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _omniboxSuggestions = MutableStateFlow<List<OmniboxSuggestion>>(emptyList())
    val omniboxSuggestions: StateFlow<List<OmniboxSuggestion>> = _omniboxSuggestions.asStateFlow()
    private var suggestionJob: Job? = null

    // Ephemeral in-memory state for private-tab downloads so progress shows in-app without ever
    // writing private filenames or URLs to BrowserRepository's persistent download history.
    private val _privateDownloads = MutableStateFlow<List<DownloadRecord>>(emptyList())
    private val activePrivateDownloadJobs = CopyOnWriteArrayList<Job>()
    private val activePrivateDownloadIds = ConcurrentHashMap.newKeySet<String>()

    private val bookmarksFlow = bookmarkRepository.bookmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList(),
    )

    private data class CoreSlice(
        val tabs: TabsState,
        val prefs: PrivacyPreferences,
        val modal: ActiveModal,
        val isWebApp: Boolean,
        val webAppTitle: String,
        val isDefaultBrowser: Boolean,
    )

    private data class DataSlice(
        val bookmarks: List<BookmarkItem>,
        val history: List<HistoryEntry>,
        val downloads: List<DownloadRecord>,
        val savedLogins: List<SavedLogin>,
    )

    private data class ExtensionUiSlice(
        val installedExtensions: List<ManagedExtension>,
        val isInstallingExtension: Boolean,
        val isCheckingExtensionUpdates: Boolean,
        val isShredding: Boolean,
        val pendingExtensionPrompt: ExtensionPromptRequest?,
        val activeExtensionPopup: ActiveExtensionPopup?,
    )

    private val webAppFlagsFlow = combine(
        isWebAppMode,
        webAppTitle,
        isDefaultBrowser,
    ) { webApp, title, defaultBrowser ->
        Triple(webApp, title, defaultBrowser)
    }

    private val coreSliceFlow = combine(
        tabManager.state,
        preferencesFlow,
        activeModal,
        webAppFlagsFlow,
    ) { tabs, prefs, modal, webAppFlags ->
        CoreSlice(tabs, prefs, modal, webAppFlags.first, webAppFlags.second, webAppFlags.third)
    }

    private val dataSliceFlow = combine(
        bookmarksFlow,
        repository.history,
        repository.downloads,
        _privateDownloads,
        passwordVault.logins,
    ) { bookmarks, history, downloads, privateDownloads, savedLogins ->
        DataSlice(bookmarks, history, privateDownloads + downloads, savedLogins)
    }

    private val extensionFlagsFlow = combine(
        isInstallingExtension,
        isCheckingExtensionUpdates,
        isShredding,
    ) { installing, checking, shredding ->
        Triple(installing, checking, shredding)
    }

    private val extensionSliceFlow = combine(
        extensionManager.installedExtensions,
        extensionFlagsFlow,
        extensionManager.pendingPrompt,
        extensionManager.activePopup,
    ) { exts, flags, prompt, popup ->
        ExtensionUiSlice(
            installedExtensions = exts,
            isInstallingExtension = flags.first,
            isCheckingExtensionUpdates = flags.second,
            isShredding = flags.third,
            pendingExtensionPrompt = prompt,
            activeExtensionPopup = popup,
        )
    }

    val uiState: StateFlow<BrowserUiState> = combine(
        coreSliceFlow,
        dataSliceFlow,
        extensionSliceFlow,
        contextMenuRequest,
        passwordVault.vaultState,
    ) { core, data, extSlice, contextMenu, vaultState ->
        BrowserUiState(
            tabsState = core.tabs,
            preferences = core.prefs,
            activeModal = core.modal,
            bookmarks = data.bookmarks,
            history = data.history,
            downloads = data.downloads,
            savedLogins = data.savedLogins,
            vaultState = vaultState,
            installedExtensions = extSlice.installedExtensions,
            isInstallingExtension = extSlice.isInstallingExtension,
            isCheckingExtensionUpdates = extSlice.isCheckingExtensionUpdates,
            isShredding = extSlice.isShredding,
            isWebAppMode = core.isWebApp,
            webAppTitle = core.webAppTitle,
            isDefaultBrowser = core.isDefaultBrowser,
            pendingExtensionPrompt = extSlice.pendingExtensionPrompt,
            activeExtensionPopup = extSlice.activeExtensionPopup,
            contextMenuRequest = contextMenu,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BrowserUiState(
            tabsState = tabManager.state.value,
            preferences = preferencesFlow.value,
        ),
    )

    init {
        syncPreferencesWithRuntime()
    }

    /**
     * Runs once after the first UI frame commits (or on demand) so cold-start rendering isn't
     * blocked by GeckoRuntime creation, vault decryption, or history parsing.
     */
    fun onFirstFrameRendered() {
        if (firstFrameHandled) return
        firstFrameHandled = true
        ensureStartupDataLoadedAsync()
        tabManager.warmEngine()
        tabManager.state.value.activeSession?.let { session ->
            extensionManager.attachDelegatesForSession(session)
        }
    }

    private fun ensureEngineConfigured(): org.mozilla.geckoview.GeckoRuntime {
        val rt = GeckoRuntimeProvider.getOrCreate(appContext)
        if (!engineConfigured) {
            engineConfigured = true
            rt.autocompleteStorageDelegate = autocompleteDelegate
            GeckoRuntimeProvider.updateHttpsOnly(appContext, preferencesFlow.value.httpsOnlyEnabled)
            GeckoRuntimeProvider.updateDnsOverHttps(
                context = appContext,
                mode = preferencesFlow.value.dohMode,
                provider = preferencesFlow.value.dohProvider,
                customUrl = preferencesFlow.value.dohCustomUrl,
            )
            tabManager.applyTextSizeForActiveTab()
            DownloadForegroundService.registerCookieBridge { url ->
                tabManager.queryCookiesForUrl(url, isPrivate = false)
            }
            extensionManager.initialize()
            refreshInstalledExtensions()
        }
        return rt
    }

    private fun ensureStartupDataLoadedAsync() {
        if (startupDataLoaded) return
        viewModelScope.launch {
            startupDataMutex.withLock {
                if (startupDataLoaded) return@withLock
                // Wipe any private download files and temp yt-dlp cookies left behind by a prior crash.
                DownloadExecutor.clearPrivateDownloads(appContext)
                com.zaswix.browser.engine.YtDlpMediaEngine.cleanTempCookies(appContext)
                com.zaswix.browser.engine.ExtensionUpdateWorker.schedulePeriodicUpdates(appContext)
                passwordVault.loadAll()
                bookmarkRepository.migrateLegacyIfNeeded()
                repository.loadAll()
                DownloadExecutor.syncSystemDownloads(appContext, repository)
                withContext(Dispatchers.IO) {
                    _pendingCrashReport.value = CrashLogManager.readLatestCrashReport(appContext)
                    _engineStatus.value = com.zaswix.browser.engine.YtDlpMediaEngine.getEngineStatusLabel(appContext)
                }
                startupDataLoaded = true
                if (preferencesFlow.value.mediaDownloadButtonEnabled &&
                    com.zaswix.browser.engine.YtDlpMediaEngine.isOtaUpdateDue(appContext)
                ) {
                    viewModelScope.launch(Dispatchers.IO) {
                        runYtDlpOtaUpdate(userInitiated = false)
                    }
                }
            }
        }
    }

    fun onTrimMemory(level: Int) {
        clearOmniboxSuggestions()
        tabManager.trimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            mediaDetectionRepository.trimInactiveTabs(tabManager.state.value.activeTabId)
        }
    }

    private fun syncPreferencesWithRuntime() {
        // Observe each runtime-bound setting distinctly so unrelated preference writes (like
        // saving floating button position) never re-configure GeckoRuntime during scrolling/gestures.
        viewModelScope.launch {
            preferencesStore.preferencesFlow
                .map { it.httpsOnlyEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    GeckoRuntimeProvider.updateHttpsOnly(appContext, enabled)
                }
        }
        viewModelScope.launch {
            preferencesStore.preferencesFlow
                .map { Triple(it.dohMode, it.dohProvider, it.dohCustomUrl) }
                .distinctUntilChanged()
                .collect { (mode, provider, customUrl) ->
                    GeckoRuntimeProvider.updateDnsOverHttps(appContext, mode, provider, customUrl)
                }
        }
        viewModelScope.launch {
            preferencesStore.preferencesFlow
                .map { it.darkReaderEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    tabManager.setDarkReaderEnabled(enabled)
                }
        }
        viewModelScope.launch {
            preferencesStore.preferencesFlow
                .map { it.textSizePercent to it.siteSettingsByHost }
                .distinctUntilChanged()
                .collect {
                    tabManager.applyTextSizeForActiveTab()
                }
        }
        viewModelScope.launch {
            tabManager.state.collect { tabsState ->
                mozillaCore.syncTabs(tabsState)
            }
        }
        viewModelScope.launch {
            combine(_privateDownloads, repository.downloads) { privateList, persistentList ->
                privateList + persistentList
            }.collect { allDownloads ->
                mozillaCore.syncDownloads(allDownloads)
            }
        }
    }

    fun isActiveTabScrolledToTop(): Boolean = tabManager.isActiveTabScrolledToTop

    fun refreshDefaultBrowserStatus() {
        isDefaultBrowser.value = DefaultBrowserHelper.isDefaultBrowser(appContext)
    }

    fun exportEncryptedBackup(
        targetUri: Uri,
        passphrase: String,
        includePasswords: Boolean,
    ) {
        ensureStartupDataLoadedAsync()
        viewModelScope.launch {
            val result = EncryptedBackupManager.exportToUri(
                context = appContext,
                targetUri = targetUri,
                passphrase = passphrase,
                includePasswords = includePasswords,
                bookmarkRepository = bookmarkRepository,
                preferencesStore = preferencesStore,
                passwordVault = passwordVault,
            )
            result.fold(
                onSuccess = { summary ->
                    emitMessage(
                        appContext.getString(
                            R.string.snackbar_backup_exported,
                            summary.bookmarksCount,
                            summary.siteSettingsCount,
                            summary.loginsCount,
                        ),
                    )
                },
                onFailure = {
                    emitMessage(appContext.getString(R.string.snackbar_backup_export_failed))
                },
            )
        }
    }

    fun importEncryptedBackup(sourceUri: Uri, passphrase: String) {
        ensureStartupDataLoadedAsync()
        viewModelScope.launch {
            val result = EncryptedBackupManager.importFromUri(
                context = appContext,
                sourceUri = sourceUri,
                passphrase = passphrase,
                bookmarkRepository = bookmarkRepository,
                preferencesStore = preferencesStore,
                passwordVault = passwordVault,
            )
            result.fold(
                onSuccess = { summary ->
                    val message = if (summary.loginsSkippedVaultUnreadable) {
                        appContext.getString(
                            R.string.snackbar_backup_imported_vault_locked,
                            summary.bookmarksImported,
                        )
                    } else {
                        appContext.getString(
                            R.string.snackbar_backup_imported,
                            summary.bookmarksImported,
                            summary.siteSettingsRestored,
                            summary.loginsImported,
                        )
                    }
                    emitMessage(message)
                },
                onFailure = {
                    emitMessage(appContext.getString(R.string.snackbar_backup_import_failed))
                },
            )
        }
    }

    fun dismissCrashReport() {
        _pendingCrashReport.value = null
        viewModelScope.launch(Dispatchers.IO) {
            CrashLogManager.clearCrashLogs(appContext)
        }
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val resolved = IncomingIntentHelper.resolveIntent(
            intent = intent,
            searchEngine = preferencesFlow.value.searchEngine,
            ownPackageName = appContext.packageName,
        )
        if (resolved == null) {
            if (action == Intent.ACTION_VIEW ||
                action == Intent.ACTION_WEB_SEARCH ||
                action == Intent.ACTION_SEND
            ) {
                emitMessage(appContext.getString(R.string.snackbar_blocked_external_uri))
            }
            return
        }
        handleExternalUrl(
            url = resolved.url,
            standaloneWebApp = resolved.standaloneWebApp,
            appTitle = resolved.appTitle,
        )
    }

    fun handleExternalUrl(
        url: String,
        standaloneWebApp: Boolean = false,
        appTitle: String = "",
    ) {
        isWebAppMode.value = standaloneWebApp
        webAppTitle.value = if (standaloneWebApp) appTitle else ""
        val state = tabManager.state.value
        val activeTab = state.activeTab
        // Reuse only a lone un-navigated blank tab; whenever existing tabs are present, open a
        // new tab so incoming links never overwrite or drop the user's open tabs.
        if (!standaloneWebApp && state.tabs.size == 1 && activeTab != null && activeTab.isBlank) {
            tabManager.loadUrl(url)
        } else {
            tabManager.createNewTab(initialUrl = url, isPrivate = false)
        }
    }

    fun exitWebAppMode() {
        isWebAppMode.value = false
        webAppTitle.value = ""
    }

    fun exitFullScreen() {
        tabManager.exitFullScreen()
    }

    fun recoverCrashedTab() {
        tabManager.recoverCrashedTab()
    }

    fun dismissContextMenu() {
        contextMenuRequest.value = null
    }

    fun openLinkInNewTab(url: String) {
        contextMenuRequest.value = null
        val isPrivate = tabManager.state.value.activeTab?.isPrivate == true
        tabManager.createNewTab(initialUrl = url, isPrivate = isPrivate)
    }

    fun saveImageViaDownloadManager(imageUrl: String) {
        contextMenuRequest.value = null
        val activeTab = tabManager.state.value.activeTab
        val isPrivate = activeTab?.isPrivate == true
        val referer = activeTab?.url.orEmpty()
        if (isPrivate) {
            when (preferencesFlow.value.incognitoDownloadMode) {
                IncognitoDownloadMode.ASK -> {
                    val fileName = runCatching { Uri.parse(imageUrl).lastPathSegment }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: "image"
                    replacePendingIncognitoDownload(
                        PendingIncognitoDownload.Image(
                            imageUrl = imageUrl,
                            referer = referer,
                            displayFileName = fileName,
                        ),
                    )
                    return
                }
                IncognitoDownloadMode.PUBLIC -> {
                    executeImageDownload(imageUrl = imageUrl, referer = referer, cookieIsPrivate = true, savePrivately = false)
                    return
                }
                IncognitoDownloadMode.PRIVATE -> {
                    executeImageDownload(imageUrl = imageUrl, referer = referer, cookieIsPrivate = true, savePrivately = true)
                    return
                }
            }
        }
        executeImageDownload(imageUrl = imageUrl, referer = referer, cookieIsPrivate = false, savePrivately = false)
    }

    private fun executeImageDownload(
        imageUrl: String,
        referer: String,
        cookieIsPrivate: Boolean,
        savePrivately: Boolean,
    ) {
        val downloadId = UUID.randomUUID().toString()
        val task: suspend () -> Unit = {
            val cookie = tabManager.queryCookiesForUrl(imageUrl, cookieIsPrivate)
            val result = DownloadExecutor.enqueueImageDownload(
                context = appContext,
                imageUrl = imageUrl,
                repository = repository,
                cookie = cookie,
                referer = referer,
                isPrivate = savePrivately,
                downloadId = downloadId,
                onPrivateProgress = { record -> upsertPrivateDownload(record) },
            )
            result.fold(
                onSuccess = {
                    emitMessage(appContext.getString(R.string.snackbar_image_download_started))
                },
                onFailure = { error ->
                    if (error is CancellationException) return@fold
                    emitMessage(appContext.getString(R.string.snackbar_image_download_failed))
                },
            )
        }
        if (savePrivately) {
            launchDownloadTask(
                downloadId = downloadId,
                isPrivate = true,
                notificationTitle = "Image download",
                block = task,
            )
        } else {
            viewModelScope.launch { task() }
        }
    }

    fun onOmniboxQueryChanged(query: String) {
        suggestionJob?.cancel()
        val isPrivate = tabManager.state.value.activeTab?.isPrivate == true
        val suggestionsEnabled = preferencesFlow.value.searchSuggestionsEnabled
        val trimmed = query.trim()

        // Strictly disabled in Incognito mode or when turned off in Settings
        if (isPrivate || !suggestionsEnabled || trimmed.isEmpty()) {
            _omniboxSuggestions.value = emptyList()
            return
        }

        val localMatches = SearchSuggestionProvider.buildLocalSuggestions(
            query = trimmed,
            bookmarks = bookmarksFlow.value,
            history = repository.history.value,
        )
        _omniboxSuggestions.value = localMatches

        if (trimmed.length < 2) return

        val engine = preferencesFlow.value.searchEngine
        suggestionJob = viewModelScope.launch {
            delay(180L)
            if (tabManager.state.value.activeTab?.isPrivate == true ||
                !preferencesFlow.value.searchSuggestionsEnabled
            ) {
                _omniboxSuggestions.value = emptyList()
                return@launch
            }
            val remoteMatches = SearchSuggestionProvider.fetchRemoteSuggestions(
                query = trimmed,
                searchEngine = engine,
            )
            if (tabManager.state.value.activeTab?.isPrivate == true ||
                !preferencesFlow.value.searchSuggestionsEnabled
            ) {
                _omniboxSuggestions.value = emptyList()
                return@launch
            }
            val seenTitles = localMatches.map { it.title.lowercase() }.toHashSet()
            val dedupedRemote = remoteMatches.filter { seenTitles.add(it.title.lowercase()) }
            _omniboxSuggestions.value = localMatches + dedupedRemote
        }
    }

    fun clearOmniboxSuggestions() {
        suggestionJob?.cancel()
        suggestionJob = null
        _omniboxSuggestions.value = emptyList()
    }

    fun submitOmnibox(input: String) {
        clearOmniboxSuggestions()
        tabManager.loadInput(input, preferencesFlow.value.searchEngine)
    }

    fun loadUrl(url: String) {
        clearOmniboxSuggestions()
        tabManager.loadUrl(url)
    }

    fun openUrlFromSheet(url: String) {
        clearOmniboxSuggestions()
        dismissModal()
        tabManager.loadUrl(url)
    }

    fun goBack(): Boolean = tabManager.goBack()

    fun goForward(): Boolean = tabManager.goForward()

    fun reloadOrStop() {
        tabManager.reloadOrStop()
    }

    fun createNewTab(isPrivate: Boolean = false) {
        clearOmniboxSuggestions()
        isWebAppMode.value = false
        tabManager.createNewTab(isPrivate = isPrivate)
        dismissModal()
    }

    fun selectTab(tabId: String) {
        clearOmniboxSuggestions()
        tabManager.selectTab(tabId)
        dismissModal()
    }

    fun closeTab(tabId: String) {
        clearOmniboxSuggestions()
        tabManager.closeTab(tabId)
    }

    fun closeTabsByPrivacy(privateOnly: Boolean) {
        clearOmniboxSuggestions()
        val ids = tabManager.state.value.tabs
            .filter { it.isPrivate == privateOnly }
            .map { it.id }
        ids.forEach { tabManager.closeTab(it) }
    }

    fun createTabGroup(name: String, color: Long, initialTabId: String? = null) {
        tabManager.createGroup(name = name, color = color, initialTabId = initialTabId)
    }

    fun renameTabGroup(groupId: String, newName: String) {
        tabManager.renameGroup(groupId = groupId, newName = newName)
    }

    fun recolorTabGroup(groupId: String, newColor: Long) {
        tabManager.recolorGroup(groupId = groupId, newColor = newColor)
    }

    fun deleteTabGroup(groupId: String) {
        tabManager.deleteGroup(groupId)
    }

    fun toggleTabGroupCollapsed(groupId: String) {
        tabManager.toggleGroupCollapsed(groupId)
    }

    fun moveTabToGroup(tabId: String, groupId: String?) {
        tabManager.moveTabToGroup(tabId = tabId, groupId = groupId)
    }

    fun closeActiveTab() {
        val activeId = tabManager.state.value.activeTabId ?: return
        tabManager.closeTab(activeId)
    }

    fun closeActiveTabIfSecondary(): Boolean {
        val state = tabManager.state.value
        val activeId = state.activeTabId ?: return false
        if (state.tabs.size > 1) {
            tabManager.closeTab(activeId)
            return true
        }
        return false
    }

    fun toggleDesktopMode() {
        tabManager.toggleDesktopMode()
    }

    fun toggleViewSource() {
        val toggled = tabManager.toggleViewSource()
        if (!toggled) {
            emitMessage(appContext.getString(R.string.snackbar_view_source_unavailable))
        }
        dismissModal()
    }

    fun toggleDarkReader() {
        val next = !preferencesFlow.value.darkReaderEnabled
        viewModelScope.launch {
            preferencesStore.setDarkReaderEnabled(next)
        }
    }

    fun toggleReadingMode() {
        val toggled = tabManager.toggleReadingMode()
        if (!toggled) {
            emitMessage(appContext.getString(R.string.snackbar_page_required))
        }
        dismissModal()
    }

    fun openFindInPage() {
        dismissModal()
        if (!tabManager.openFindInPage()) {
            emitMessage(appContext.getString(R.string.snackbar_page_required))
        }
    }

    fun updateFindQuery(query: String) {
        tabManager.findInPage(query, backwards = false)
    }

    fun findNext(backwards: Boolean) {
        tabManager.findNextMatch(backwards = backwards)
    }

    fun closeFindInPage() {
        tabManager.clearFindInPage()
    }

    fun toggleBookmarkForCurrentTab() {
        val activeTab = tabManager.state.value.activeTab
        if (activeTab == null || activeTab.isBlank) {
            emitMessage(appContext.getString(R.string.snackbar_page_required))
            return
        }
        viewModelScope.launch {
            val added = bookmarkRepository.toggleBookmark(
                title = activeTab.title,
                url = activeTab.url,
            )
            emitMessage(
                appContext.getString(
                    if (added) R.string.snackbar_bookmark_added else R.string.snackbar_bookmark_removed,
                ),
            )
        }
    }

    fun removeBookmark(id: String) {
        viewModelScope.launch { bookmarkRepository.removeBookmark(id) }
    }

    fun exportBookmarksToUri(destinationUri: Uri) {
        viewModelScope.launch {
            val result = bookmarkRepository.exportToUri(destinationUri)
            result.fold(
                onSuccess = { count ->
                    emitMessage(appContext.getString(R.string.snackbar_bookmarks_exported, count))
                },
                onFailure = {
                    emitMessage(appContext.getString(R.string.snackbar_bookmarks_export_failed))
                },
            )
        }
    }

    fun importBookmarksFromUri(sourceUri: Uri) {
        viewModelScope.launch {
            val result = bookmarkRepository.importFromUri(sourceUri)
            result.fold(
                onSuccess = { count ->
                    if (count > 0) {
                        emitMessage(appContext.getString(R.string.snackbar_bookmarks_imported, count))
                    } else {
                        emitMessage(appContext.getString(R.string.snackbar_bookmarks_import_none))
                    }
                },
                onFailure = { error ->
                    val message = if (error is BookmarkRepository.FileTooLargeException) {
                        appContext.getString(R.string.snackbar_bookmarks_html_too_large)
                    } else {
                        appContext.getString(R.string.snackbar_bookmarks_import_failed)
                    }
                    emitMessage(message)
                },
            )
        }
    }

    fun exportBookmarksHtmlToUri(destinationUri: Uri) {
        viewModelScope.launch {
            val result = bookmarkRepository.exportHtmlToUri(destinationUri)
            result.fold(
                onSuccess = { count ->
                    emitMessage(appContext.getString(R.string.snackbar_bookmarks_exported, count))
                },
                onFailure = {
                    emitMessage(appContext.getString(R.string.snackbar_bookmarks_export_failed))
                },
            )
        }
    }

    fun importBookmarksHtmlFromUri(sourceUri: Uri) {
        viewModelScope.launch {
            val result = bookmarkRepository.importHtmlFromUri(sourceUri)
            result.fold(
                onSuccess = { summary ->
                    emitMessage(
                        appContext.getString(
                            R.string.snackbar_bookmarks_html_imported,
                            summary.imported,
                            summary.skipped,
                        ),
                    )
                },
                onFailure = { error ->
                    val message = if (error is BookmarkRepository.FileTooLargeException) {
                        appContext.getString(R.string.snackbar_bookmarks_html_too_large)
                    } else {
                        appContext.getString(R.string.snackbar_bookmarks_html_import_failed)
                    }
                    emitMessage(message)
                },
            )
        }
    }

    fun removeHistoryEntry(id: String) {
        viewModelScope.launch { repository.removeHistoryEntry(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            emitMessage(appContext.getString(R.string.snackbar_history_cleared))
        }
    }

    private fun startDownload(session: GeckoSession, response: WebResponse) {
        val isPrivate = session.settings.usePrivateMode
        if (isPrivate) {
            when (preferencesFlow.value.incognitoDownloadMode) {
                IncognitoDownloadMode.ASK -> {
                    replacePendingIncognitoDownload(
                        PendingIncognitoDownload.ExternalResponse(
                            session = session,
                            response = response,
                            displayFileName = DownloadExecutor.resolveSuggestedFileName(response),
                        ),
                    )
                    return
                }
                IncognitoDownloadMode.PUBLIC -> {
                    executeExternalResponseDownload(session, response, savePrivately = false)
                    return
                }
                IncognitoDownloadMode.PRIVATE -> {
                    executeExternalResponseDownload(session, response, savePrivately = true)
                    return
                }
            }
        }
        executeExternalResponseDownload(session, response, savePrivately = false)
    }

    private fun replacePendingIncognitoDownload(next: PendingIncognitoDownload?) {
        val previous = _pendingIncognitoDownload.value
        _pendingIncognitoDownload.value = next
        if (previous is PendingIncognitoDownload.ExternalResponse && previous !== next) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { previous.response.body?.close() }
            }
        }
    }

    private fun launchDownloadTask(
        downloadId: String,
        isPrivate: Boolean,
        notificationTitle: String,
        block: suspend () -> Unit,
    ) {
        if (isPrivate) {
            activePrivateDownloadIds.add(downloadId)
            val started = DownloadForegroundService.runBackgroundTask(
                context = appContext,
                taskId = downloadId,
                isPrivate = true,
                onCancel = {
                    activePrivateDownloadIds.remove(downloadId)
                    com.zaswix.browser.engine.YtDlpMediaEngine.cancelProcess(downloadId)
                    _privateDownloads.update { list ->
                        list.map { item ->
                            if (item.id == downloadId && item.status == DownloadStatus.DOWNLOADING) {
                                item.copy(
                                    status = DownloadStatus.CANCELLED,
                                    speedLabel = "",
                                    etaSeconds = -1L,
                                    downloadStage = "",
                                )
                            } else {
                                item
                            }
                        }
                    }
                },
                block = {
                    try {
                        block()
                    } finally {
                        activePrivateDownloadIds.remove(downloadId)
                    }
                },
            )
            if (started) return

            // Fallback if Android blocked foreground service start (e.g. strict background state).
            var job: Job? = null
            job = viewModelScope.launch {
                try {
                    block()
                } finally {
                    activePrivateDownloadIds.remove(downloadId)
                    job?.let { activePrivateDownloadJobs.remove(it) }
                }
            }
            activePrivateDownloadJobs.add(job)
            return
        }

        // Non-private downloads: run inside the foreground service so even blob:/data: streams
        // survive app backgrounding and screen-off Doze.
        val started = DownloadForegroundService.runBackgroundTask(
            context = appContext,
            taskId = downloadId,
            isPrivate = false,
            notificationTitle = notificationTitle,
            block = block,
        )
        if (!started) {
            viewModelScope.launch { block() }
        }
    }

    private fun executeExternalResponseDownload(
        session: GeckoSession,
        response: WebResponse,
        savePrivately: Boolean,
    ) {
        val suggestedName = DownloadExecutor.resolveSuggestedFileName(response)
        val parsedScheme = runCatching { Uri.parse(response.uri).scheme?.lowercase() }.getOrNull()
        val isHttp = parsedScheme == "http" || parsedScheme == "https"
        val downloadId = UUID.randomUUID().toString()

        if (!savePrivately && isHttp) {
            viewModelScope.launch {
                val result = DownloadExecutor.enqueueExternalResponse(
                    context = appContext,
                    session = session,
                    response = response,
                    repository = repository,
                    cookieProvider = { url, privateSession ->
                        tabManager.queryCookiesForUrl(url, privateSession)
                    },
                    savePrivately = false,
                    downloadId = downloadId,
                )
                result.fold(
                    onSuccess = { record ->
                        emitMessage(
                            appContext.getString(R.string.snackbar_download_enqueued, record.fileName),
                        )
                        if (record.systemDownloadId >= 0L) {
                            pollSystemDownloadStatus()
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) return@fold
                        val reason = error.localizedMessage ?: "Network error"
                        emitMessage(appContext.getString(R.string.snackbar_download_failed, reason))
                    },
                )
            }
            return
        }

        launchDownloadTask(
            downloadId = downloadId,
            isPrivate = savePrivately,
            notificationTitle = suggestedName,
        ) {
            val result = DownloadExecutor.enqueueExternalResponse(
                context = appContext,
                session = session,
                response = response,
                repository = repository,
                cookieProvider = { url, privateSession ->
                    tabManager.queryCookiesForUrl(url, privateSession)
                },
                savePrivately = savePrivately,
                downloadId = downloadId,
                onPrivateProgress = { record ->
                    upsertPrivateDownload(record)
                },
            )
            result.fold(
                onSuccess = { record ->
                    if (savePrivately) {
                        emitMessage(
                            appContext.getString(
                                R.string.snackbar_private_download_completed,
                                record.fileName,
                            ),
                        )
                    } else {
                        emitMessage(
                            appContext.getString(R.string.snackbar_download_enqueued, record.fileName),
                        )
                        if (record.systemDownloadId >= 0L) {
                            pollSystemDownloadStatus()
                        }
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) return@fold
                    val reason = error.localizedMessage ?: "Network error"
                    emitMessage(appContext.getString(R.string.snackbar_download_failed, reason))
                },
            )
        }
    }

    private fun upsertPrivateDownload(record: DownloadRecord) {
        // Ignore late progress callbacks if all private tabs have already been closed.
        if (tabManager.state.value.tabs.none { it.isPrivate }) return
        _privateDownloads.update { current ->
            val index = current.indexOfFirst { it.id == record.id }
            if (index >= 0) {
                current.toMutableList().apply { set(index, record) }
            } else {
                listOf(record) + current
            }
        }
    }

    private fun clearPrivateDownloadsSession() {
        val idsToCancel = activePrivateDownloadIds.toList()
        activePrivateDownloadIds.clear()
        idsToCancel.forEach { id ->
            DownloadForegroundService.cancel(appContext, id)
        }
        val jobsToCancel = activePrivateDownloadJobs.toList()
        activePrivateDownloadJobs.clear()
        jobsToCancel.forEach { it.cancel() }
        _privateDownloads.value = emptyList()
        viewModelScope.launch {
            // Join cancelled streams before wiping the directory so no open stream writes after deletion.
            jobsToCancel.forEach { runCatching { it.join() } }
            DownloadExecutor.clearPrivateDownloads(appContext)
        }
    }

    private fun pollSystemDownloadStatus() {
        viewModelScope.launch {
            repeat(10) {
                delay(1_500L)
                DownloadExecutor.syncSystemDownloads(appContext, repository)
            }
        }
    }

    fun openDownload(record: DownloadRecord) {
        val opened = DownloadExecutor.openDownloadedFile(appContext, record)
        if (!opened) {
            emitMessage(appContext.getString(R.string.snackbar_download_open_failed))
        }
    }

    fun shareDownload(record: DownloadRecord) {
        val shared = DownloadExecutor.shareDownloadedFile(appContext, record)
        if (!shared) {
            emitMessage(appContext.getString(R.string.snackbar_download_share_failed))
        }
    }

    fun pauseDownload(record: DownloadRecord) {
        if (record.isPrivate) return
        DownloadForegroundService.pause(appContext, record.id)
    }

    fun resumeDownload(record: DownloadRecord) {
        if (record.isPrivate) return
        viewModelScope.launch {
            // Refresh session cookie from Gecko runtime so auth-gated resumed transfers succeed
            // without ever persisting cookies on disk.
            val cookie = tabManager.queryCookiesForUrl(record.url, isPrivate = false)
            DownloadForegroundService.startOrResume(
                context = appContext,
                downloadId = record.id,
                cookie = cookie,
            )
        }
    }

    fun cancelDownload(record: DownloadRecord) {
        if (record.isPrivate) {
            activePrivateDownloadIds.remove(record.id)
            DownloadForegroundService.cancel(appContext, record.id)
            com.zaswix.browser.engine.YtDlpMediaEngine.cancelProcess(record.id)
            _privateDownloads.update { list ->
                list.map { item ->
                    if (item.id == record.id && item.status == DownloadStatus.DOWNLOADING) {
                        item.copy(
                            status = DownloadStatus.CANCELLED,
                            speedLabel = "",
                            etaSeconds = -1L,
                            downloadStage = "",
                        )
                    } else {
                        item
                    }
                }
            }
            viewModelScope.launch {
                DownloadExecutor.deletePrivateDownloadFile(appContext, record.fileName)
            }
            return
        }
        DownloadForegroundService.cancel(appContext, record.id)
    }

    fun retryDownload(record: DownloadRecord) {
        if (record.isPrivate) return
        viewModelScope.launch {
            val cookie = tabManager.queryCookiesForUrl(record.url, isPrivate = false)
            DownloadForegroundService.startOrResume(
                context = appContext,
                downloadId = record.id,
                cookie = cookie,
            )
        }
    }

    fun removeDownload(id: String) {
        val privateRecord = _privateDownloads.value.firstOrNull { it.id == id }
        if (privateRecord != null) {
            if (privateRecord.status == DownloadStatus.DOWNLOADING) {
                activePrivateDownloadIds.remove(id)
                DownloadForegroundService.cancel(appContext, id)
                com.zaswix.browser.engine.YtDlpMediaEngine.cancelProcess(id)
            }
            _privateDownloads.update { list -> list.filterNot { it.id == id } }
            viewModelScope.launch {
                DownloadExecutor.deletePrivateDownloadFile(appContext, privateRecord.fileName)
            }
            return
        }
        val normalRecord = repository.downloads.value.firstOrNull { it.id == id }
        if (normalRecord != null) {
            if (normalRecord.status == DownloadStatus.DOWNLOADING) {
                // Let DownloadForegroundService cancel and delete staging safely without racing active writers.
                DownloadForegroundService.cancel(appContext, id)
            } else if (normalRecord.tempFilePath.isNotBlank()) {
                val stagingDir = File(appContext.filesDir, "active_downloads")
                val target = File(normalRecord.tempFilePath)
                if (DownloadForegroundService.isPathInsideDir(stagingDir, target)) {
                    runCatching { target.deleteRecursively() }
                }
            }
        }
        viewModelScope.launch { repository.removeDownload(id) }
    }

    fun clearDownloads() {
        val finishedPrivate = _privateDownloads.value.filterNot { it.status == DownloadStatus.DOWNLOADING }
        _privateDownloads.update { list -> list.filter { it.status == DownloadStatus.DOWNLOADING } }
        viewModelScope.launch {
            finishedPrivate.forEach { record ->
                DownloadExecutor.deletePrivateDownloadFile(appContext, record.fileName)
            }
            repository.clearDownloads()
        }
    }

    fun requestInstallCurrentSiteAsApp() {
        val activeTab = tabManager.state.value.activeTab
        if (activeTab == null || activeTab.isBlank) {
            emitMessage(appContext.getString(R.string.snackbar_page_required))
            return
        }
        activeModal.value = ActiveModal.INSTALL_WEBAPP
    }

    fun confirmInstallSiteAsApp(customName: String) {
        val activeTab = tabManager.state.value.activeTab
        activeModal.value = ActiveModal.NONE
        if (activeTab == null || activeTab.isBlank) return

        val requested = WebAppShortcutHelper.pinWebsiteAsApp(
            context = appContext,
            title = customName.ifBlank { activeTab.title },
            url = activeTab.url,
        )
        emitMessage(
            appContext.getString(
                if (requested) R.string.snackbar_webapp_requested else R.string.snackbar_webapp_unsupported,
            ),
        )
    }

    fun openModal(modal: ActiveModal) {
        activeModal.value = modal
        ensureStartupDataLoadedAsync()
        if (modal == ActiveModal.SETTINGS || modal == ActiveModal.EXTENSIONS) {
            refreshDefaultBrowserStatus()
            refreshInstalledExtensions()
        } else if (modal == ActiveModal.DOWNLOADS) {
            viewModelScope.launch {
                DownloadExecutor.syncSystemDownloads(appContext, repository)
            }
        } else if (modal == ActiveModal.DETECTED_MEDIA) {
            tabManager.state.value.activeTabId?.let { tabId ->
                mediaDetectionRepository.enrichYtDlpForTab(tabId, appContext)
            }
        }
    }

    fun dismissModal() {
        activeModal.value = ActiveModal.NONE
    }

    fun selectSearchEngine(engine: SearchEngine) {
        viewModelScope.launch {
            preferencesStore.setSearchEngine(engine)
        }
    }

    fun setSearchSuggestionsEnabled(enabled: Boolean) {
        if (!enabled) {
            clearOmniboxSuggestions()
        }
        viewModelScope.launch {
            preferencesStore.setSearchSuggestionsEnabled(enabled)
        }
    }

    fun setHttpsOnlyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setHttpsOnlyEnabled(enabled)
        }
    }

    fun setDohEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setDohEnabled(enabled)
        }
    }

    fun setDohConfig(mode: DohMode, provider: DohProvider, customUrl: String) {
        viewModelScope.launch {
            preferencesStore.setDohConfig(mode, provider, customUrl)
        }
    }

    fun setPasswordSavingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setPasswordSavingEnabled(enabled)
        }
    }

    fun setMediaDownloadButtonEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setMediaDownloadButtonEnabled(enabled)
        }
    }

    fun setMediaButtonAfterPlaybackOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setMediaButtonAfterPlaybackOnly(enabled)
        }
    }

    fun setAutoplayPolicy(policy: com.zaswix.browser.data.AutoplayPolicy) {
        viewModelScope.launch {
            preferencesStore.setAutoplayPolicy(policy)
        }
    }

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setBackgroundPlaybackEnabled(enabled)
        }
    }

    fun setGlobalTextSizePercent(percent: Int) {
        viewModelScope.launch {
            preferencesStore.setTextSizePercent(percent)
            tabManager.applyTextSizeForActiveTab()
        }
    }

    fun setFirefoxUiEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setFirefoxUiEnabled(enabled)
        }
    }

    fun setToolbarAtTop(atTop: Boolean) {
        viewModelScope.launch {
            preferencesStore.setToolbarAtTop(atTop)
        }
    }

    fun setAdBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAdBlockerEnabled(enabled)
            tabManager.setAdBlockerEnabled(enabled)
        }
    }

    fun setOpenLinksInSameTab(sameTab: Boolean) {
        viewModelScope.launch {
            preferencesStore.setOpenLinksInSameTab(sameTab)
        }
    }

    fun setIncognitoDownloadMode(mode: IncognitoDownloadMode) {
        viewModelScope.launch {
            preferencesStore.setIncognitoDownloadMode(mode)
        }
    }

    fun resolvePendingIncognitoDownload(savePrivately: Boolean, rememberChoice: Boolean) {
        val pending = _pendingIncognitoDownload.value ?: return
        _pendingIncognitoDownload.value = null
        if (rememberChoice) {
            val mode = if (savePrivately) IncognitoDownloadMode.PRIVATE else IncognitoDownloadMode.PUBLIC
            setIncognitoDownloadMode(mode)
        }
        when (pending) {
            is PendingIncognitoDownload.ExternalResponse -> {
                executeExternalResponseDownload(pending.session, pending.response, savePrivately = savePrivately)
            }
            is PendingIncognitoDownload.Image -> {
                executeImageDownload(
                    imageUrl = pending.imageUrl,
                    referer = pending.referer,
                    cookieIsPrivate = true,
                    savePrivately = savePrivately,
                )
            }
            is PendingIncognitoDownload.DetectedMediaItem -> {
                executeDetectedMediaDownload(
                    media = pending.media,
                    variant = pending.variant,
                    ytDlpOptions = pending.ytDlpOptions,
                    savePrivately = savePrivately,
                )
            }
            is PendingIncognitoDownload.PagePdf -> {
                executeSaveActivePageAsPdf(savePrivately = savePrivately)
            }
        }
    }

    fun dismissPendingIncognitoDownload() {
        val pending = _pendingIncognitoDownload.value ?: return
        _pendingIncognitoDownload.value = null
        if (pending is PendingIncognitoDownload.ExternalResponse) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { pending.response.body?.close() }
            }
        }
    }

    fun savePrivateDownloadToPublic(record: DownloadRecord) {
        if (!record.isPrivate || record.status != DownloadStatus.COMPLETED) return
        viewModelScope.launch {
            val result = DownloadExecutor.savePrivateDownloadToPublicDownloads(
                context = appContext,
                record = record,
                repository = repository,
            )
            result.fold(
                onSuccess = { publicRecord ->
                    _privateDownloads.update { list -> list.filterNot { it.id == record.id } }
                    emitMessage(
                        appContext.getString(R.string.snackbar_download_saved_to_public, publicRecord.fileName),
                    )
                },
                onFailure = {
                    emitMessage(appContext.getString(R.string.snackbar_download_save_to_public_failed))
                },
            )
        }
    }

    fun toggleFirefoxUi() {
        setFirefoxUiEnabled(!preferencesFlow.value.firefoxUiEnabled)
    }

    fun setHomepageShortcutsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setHomepageShortcutsEnabled(enabled)
        }
    }

    fun setHomepageProtectionBadgeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setHomepageProtectionBadgeEnabled(enabled)
        }
    }

    fun addHomepageShortcut(title: String, rawUrl: String) {
        viewModelScope.launch {
            preferencesStore.addHomepageShortcut(title, rawUrl)
        }
    }

    fun removeHomepageShortcut(id: String) {
        viewModelScope.launch {
            preferencesStore.removeHomepageShortcut(id)
        }
    }

    fun resetHomepageShortcuts() {
        viewModelScope.launch {
            preferencesStore.resetHomepageShortcuts()
        }
    }

    fun saveActivePageAsPdf() {
        val activeTab = tabManager.state.value.activeTab ?: return
        if (activeTab.isBlank) return
        dismissModal()
        if (activeTab.isPrivate) {
            when (preferencesFlow.value.incognitoDownloadMode) {
                IncognitoDownloadMode.ASK -> {
                    replacePendingIncognitoDownload(
                        PendingIncognitoDownload.PagePdf(
                            title = activeTab.title,
                            pageUrl = activeTab.url,
                            displayFileName = "${activeTab.title.ifBlank { "page" }}.pdf",
                        ),
                    )
                    return
                }
                IncognitoDownloadMode.PUBLIC -> {
                    executeSaveActivePageAsPdf(savePrivately = false)
                    return
                }
                IncognitoDownloadMode.PRIVATE -> {
                    executeSaveActivePageAsPdf(savePrivately = true)
                    return
                }
            }
        }
        executeSaveActivePageAsPdf(savePrivately = false)
    }

    private fun executeSaveActivePageAsPdf(savePrivately: Boolean) {
        val activeTab = tabManager.state.value.activeTab ?: return
        if (activeTab.isBlank) return
        viewModelScope.launch {
            val streamResult = tabManager.saveActivePageAsPdf()
            val stream = streamResult.getOrNull()
            if (stream == null) {
                emitMessage(appContext.getString(R.string.snackbar_pdf_save_failed))
                return@launch
            }
            val savedResult = DownloadExecutor.savePdfStream(
                context = appContext,
                title = activeTab.title,
                pageUrl = activeTab.url,
                pdfStream = stream,
                isPrivate = savePrivately,
                repository = repository,
                onPrivateProgress = { record -> upsertPrivateDownload(record) },
            )
            savedResult.fold(
                onSuccess = { name ->
                    val res = if (savePrivately) {
                        R.string.snackbar_private_download_completed
                    } else {
                        R.string.snackbar_pdf_saved
                    }
                    emitMessage(appContext.getString(res, name))
                },
                onFailure = {
                    emitMessage(appContext.getString(R.string.snackbar_pdf_save_failed))
                },
            )
        }
    }

    fun onAppBackgrounded() {
        if (!preferencesFlow.value.backgroundPlaybackEnabled) {
            tabManager.pauseActiveMedia()
        }
    }

    fun saveMediaButtonPosition(snapRight: Boolean, verticalFraction: Float) {
        viewModelScope.launch {
            preferencesStore.setMediaButtonPosition(snapRight, verticalFraction)
        }
    }

    fun hideMediaButtonForCurrentSite() {
        val activeTab = tabManager.state.value.activeTab ?: return
        val host = BrowserPreferences.normalizeSiteHost(activeTab.url)
        if (host.isEmpty()) return
        viewModelScope.launch {
            preferencesStore.updateSiteSettings(activeTab.url) { it.copy(hideMediaDownloadButton = true) }
            emitMessage(appContext.getString(R.string.snackbar_media_button_hidden_site, host))
        }
    }

    fun updateYtDlpExtractor() {
        viewModelScope.launch {
            runYtDlpOtaUpdate(userInitiated = true)
        }
    }

    private suspend fun runYtDlpOtaUpdate(userInitiated: Boolean) {
        if (_isUpdatingExtractor.value) return
        _isUpdatingExtractor.value = true
        if (userInitiated) {
            _otaButtonLabel.value = appContext.getString(R.string.ota_update_checking_short)
            _otaUpdateStatus.value = appContext.getString(R.string.ota_update_checking_status)
        }
        try {
            val result = com.zaswix.browser.engine.YtDlpMediaEngine.updateExtractorResult(appContext)
            _engineStatus.value = com.zaswix.browser.engine.YtDlpMediaEngine.getEngineStatusLabel(appContext)
            val versionTag = result.version?.let { "v$it" }.orEmpty()

            when (result.outcome) {
                com.zaswix.browser.engine.YtDlpUpdateOutcome.UPDATED -> {
                    _otaButtonLabel.value = appContext.getString(R.string.ota_update_done_short)
                    _otaUpdateStatus.value = if (versionTag.isNotEmpty()) {
                        appContext.getString(R.string.ota_update_updated_status_version, versionTag)
                    } else {
                        appContext.getString(R.string.snackbar_extractor_updated)
                    }
                    if (activeModal.value == ActiveModal.DETECTED_MEDIA) {
                        tabManager.state.value.activeTabId?.let { tabId ->
                            mediaDetectionRepository.enrichYtDlpForTab(tabId, appContext, forceRetry = true)
                        }
                    }
                    if (userInitiated) {
                        emitMessage(_otaUpdateStatus.value ?: appContext.getString(R.string.snackbar_extractor_updated))
                    }
                }
                com.zaswix.browser.engine.YtDlpUpdateOutcome.ALREADY_UP_TO_DATE -> {
                    _otaButtonLabel.value = appContext.getString(R.string.ota_update_latest_short)
                    _otaUpdateStatus.value = if (versionTag.isNotEmpty()) {
                        appContext.getString(R.string.ota_update_latest_status_version, versionTag)
                    } else {
                        appContext.getString(R.string.snackbar_extractor_uptodate)
                    }
                    if (userInitiated) {
                        emitMessage(_otaUpdateStatus.value ?: appContext.getString(R.string.snackbar_extractor_uptodate))
                    }
                }
                com.zaswix.browser.engine.YtDlpUpdateOutcome.FAILED -> {
                    if (userInitiated) {
                        _otaButtonLabel.value = appContext.getString(R.string.ota_update_retry_short)
                        val detail = result.errorMessage.takeIf { it.isNotBlank() }
                        _otaUpdateStatus.value = if (detail != null) {
                            appContext.getString(R.string.ota_update_failed_status, detail)
                        } else {
                            appContext.getString(R.string.snackbar_extractor_update_failed)
                        }
                        emitMessage(appContext.getString(R.string.snackbar_extractor_update_failed))
                    }
                }
            }
        } finally {
            _isUpdatingExtractor.value = false
            if (userInitiated) {
                delay(3500L)
                _otaButtonLabel.value = appContext.getString(R.string.ota_update_button_label)
            } else if (_otaButtonLabel.value != appContext.getString(R.string.ota_update_button_label)) {
                delay(3500L)
                _otaButtonLabel.value = appContext.getString(R.string.ota_update_button_label)
            }
        }
    }

    fun refreshDetectedMediaMetadata() {
        val tabId = tabManager.state.value.activeTabId ?: return
        mediaDetectionRepository.enrichYtDlpForTab(tabId, appContext, forceRetry = true)
    }

    fun downloadDetectedMedia(
        media: DetectedMedia,
        variant: HlsVariant? = null,
        ytDlpOptions: com.zaswix.browser.engine.YtDlpDownloadOptions = com.zaswix.browser.engine.YtDlpDownloadOptions(),
    ) {
        if (!media.isDownloadable) return
        dismissModal()
        if (media.isPrivate) {
            when (preferencesFlow.value.incognitoDownloadMode) {
                IncognitoDownloadMode.ASK -> {
                    val label = media.title.ifBlank { variant?.label.orEmpty() }.ifBlank { "media" }
                    replacePendingIncognitoDownload(
                        PendingIncognitoDownload.DetectedMediaItem(
                            media = media,
                            variant = variant,
                            ytDlpOptions = ytDlpOptions,
                            displayFileName = label,
                        ),
                    )
                    return
                }
                IncognitoDownloadMode.PUBLIC -> {
                    executeDetectedMediaDownload(media, variant, ytDlpOptions, savePrivately = false)
                    return
                }
                IncognitoDownloadMode.PRIVATE -> {
                    executeDetectedMediaDownload(media, variant, ytDlpOptions, savePrivately = true)
                    return
                }
            }
        }
        executeDetectedMediaDownload(media, variant, ytDlpOptions, savePrivately = false)
    }

    private fun executeDetectedMediaDownload(
        media: DetectedMedia,
        variant: HlsVariant?,
        ytDlpOptions: com.zaswix.browser.engine.YtDlpDownloadOptions,
        savePrivately: Boolean,
    ) {
        val targetUrl = variant?.url ?: media.url
        val downloadId = UUID.randomUUID().toString()
        val task: suspend () -> Unit = {
            val cookie = tabManager.queryCookiesForUrl(targetUrl, media.isPrivate)
            val result = DownloadExecutor.enqueueDetectedMediaDownload(
                context = appContext,
                media = media,
                targetUrl = targetUrl,
                repository = repository,
                cookie = cookie,
                selectedVariant = variant,
                ytDlpOptions = ytDlpOptions,
                savePrivately = savePrivately,
                downloadId = downloadId,
                onPrivateProgress = { record ->
                    upsertPrivateDownload(record)
                },
            )
            result.fold(
                onSuccess = { name ->
                    val msgRes = if (savePrivately) {
                        R.string.snackbar_private_download_completed
                    } else {
                        R.string.snackbar_download_enqueued
                    }
                    emitMessage(appContext.getString(msgRes, name))
                },
                onFailure = { error ->
                    if (error is CancellationException) return@fold
                    val reason = error.localizedMessage ?: "Download failed"
                    emitMessage(appContext.getString(R.string.snackbar_download_failed, reason))
                },
            )
        }
        if (savePrivately) {
            launchDownloadTask(
                downloadId = downloadId,
                isPrivate = true,
                notificationTitle = media.title.ifBlank { "Media download" },
                block = task,
            )
        } else {
            viewModelScope.launch { task() }
        }
    }

    fun confirmLoginSave(username: String, password: String) {
        promptDelegate.confirmLoginSave(username, password)
    }

    fun dismissLoginSave() {
        promptDelegate.dismissLoginSave()
    }

    fun confirmLoginSelect(option: Autocomplete.LoginSelectOption) {
        promptDelegate.confirmLoginSelect(option)
    }

    fun dismissLoginSelect() {
        promptDelegate.dismissLoginSelect()
    }

    fun updateSavedLogin(id: String, username: String, password: String) {
        viewModelScope.launch {
            val result = passwordVault.updateLogin(id = id, username = username, password = password)
            if (result.isSuccess) {
                emitMessage(appContext.getString(R.string.snackbar_password_saved))
            } else {
                emitMessage(appContext.getString(R.string.snackbar_password_save_failed))
            }
        }
    }

    fun deleteSavedLogin(id: String) {
        viewModelScope.launch {
            val result = passwordVault.deleteLogin(id)
            if (result.isSuccess) {
                emitMessage(appContext.getString(R.string.snackbar_password_deleted))
            } else {
                emitMessage(appContext.getString(R.string.snackbar_password_save_failed))
            }
        }
    }

    fun retryLoadPasswordVault() {
        viewModelScope.launch {
            passwordVault.loadAll()
        }
    }

    fun resetPasswordVault() {
        viewModelScope.launch {
            val result = passwordVault.resetVault()
            if (result.isSuccess) {
                emitMessage(appContext.getString(R.string.snackbar_vault_reset))
            } else {
                emitMessage(appContext.getString(R.string.snackbar_password_save_failed))
            }
        }
    }

    fun updateActiveSiteSettings(transform: (SiteSettings) -> SiteSettings) {
        val activeTab = tabManager.state.value.activeTab ?: return
        if (activeTab.isBlank) return
        val current = preferencesFlow.value.siteSettingsFor(activeTab.url)
        val updated = transform(current)
        val needsReload = updated.javascriptEnabled != current.javascriptEnabled ||
            updated.desktopMode != current.desktopMode ||
            updated.trackingProtection != current.trackingProtection
        viewModelScope.launch {
            preferencesStore.updateSiteSettings(activeTab.url) { updated }
            tabManager.applySiteSettingsForActiveTab(updated, reload = needsReload)
        }
    }

    fun clearActiveSiteData() {
        val activeTab = tabManager.state.value.activeTab ?: return
        val host = BrowserPreferences.normalizeSiteHost(activeTab.url)
        if (host.isEmpty()) return
        dismissModal()
        viewModelScope.launch {
            val result = tabManager.clearSiteDataForHost(host)
            if (result.isSuccess) {
                emitMessage(appContext.getString(R.string.snackbar_site_data_cleared, host))
                tabManager.reloadOrStop()
            } else {
                emitMessage(appContext.getString(R.string.snackbar_site_data_clear_failed))
            }
        }
    }

    fun confirmShredSessionData() {
        if (isShredding.value) return
        viewModelScope.launch {
            clearOmniboxSuggestions()
            clearPrivateDownloadsSession()
            activeModal.value = ActiveModal.NONE
            contextMenuRequest.value = null
            extensionManager.closeActivePopup()
            isWebAppMode.value = false
            isShredding.value = true
            repository.clearHistory()
            repository.clearDownloads()
            withContext(Dispatchers.IO) {
                CrashLogManager.clearCrashLogs(appContext)
                com.zaswix.browser.engine.YtDlpMediaEngine.cleanTempCookies(appContext)
            }
            val result = tabManager.shredAllData()
            isShredding.value = false
            if (result.isSuccess) {
                emitMessage(appContext.getString(R.string.snackbar_shred_complete))
            } else {
                emitMessage(appContext.getString(R.string.snackbar_shred_failed))
            }
        }
    }

    fun openAmoStore() {
        dismissModal()
        extensionManager.closeActivePopup()
        isWebAppMode.value = false
        tabManager.createNewTab(
            initialUrl = ExtensionManager.AMO_ANDROID_HOME_URL,
            isPrivate = false,
        )
    }

    fun installExtensionFromAmo(xpiUri: String) {
        if (isInstallingExtension.value) return
        viewModelScope.launch {
            isInstallingExtension.value = true
            emitMessage(appContext.getString(R.string.snackbar_ext_installing_amo))
            val result = extensionManager.installFromUrl(
                uri = xpiUri,
                activeSession = tabManager.state.value.activeSession,
            )
            isInstallingExtension.value = false
            result.fold(
                onSuccess = { info ->
                    emitMessage(appContext.getString(R.string.snackbar_ext_installed, info.name))
                },
                onFailure = { error ->
                    val reason = error.localizedMessage ?: "Install cancelled"
                    emitMessage(appContext.getString(R.string.snackbar_ext_failed, reason))
                },
            )
        }
    }

    fun installExtensionFromUri(uri: Uri) {
        if (isInstallingExtension.value) return
        dismissModal()
        viewModelScope.launch {
            isInstallingExtension.value = true
            emitMessage(appContext.getString(R.string.snackbar_ext_installing))
            val result = extensionManager.installFromDocumentUri(
                context = appContext,
                documentUri = uri,
                activeSession = tabManager.state.value.activeSession,
            )
            isInstallingExtension.value = false
            result.fold(
                onSuccess = { info ->
                    emitMessage(appContext.getString(R.string.snackbar_ext_installed, info.name))
                },
                onFailure = { error ->
                    val reason = error.localizedMessage ?: "Invalid package"
                    emitMessage(appContext.getString(R.string.snackbar_ext_failed, reason))
                },
            )
        }
    }

    fun openExtensionPopup(ext: ManagedExtension) {
        dismissModal()
        val triggered = extensionManager.triggerExtensionAction(ext)
        if (!triggered) {
            val optionsUrl = ext.optionsPageUrl
            if (!optionsUrl.isNullOrBlank()) {
                openExtensionOptions(optionsUrl)
            } else {
                emitMessage(appContext.getString(R.string.snackbar_ext_no_popup))
            }
        }
    }

    fun openExtensionOptions(optionsUrl: String) {
        dismissModal()
        extensionManager.closeActivePopup()
        isWebAppMode.value = false
        val isPrivate = tabManager.state.value.activeTab?.isPrivate == true
        tabManager.createNewTab(initialUrl = optionsUrl, isPrivate = isPrivate)
    }

    fun closeExtensionPopup() {
        extensionManager.closeActivePopup()
    }

    fun respondToExtensionPrompt(allow: Boolean) {
        extensionManager.respondToPrompt(allow)
    }

    fun checkForExtensionUpdates() {
        if (isCheckingExtensionUpdates.value) return
        viewModelScope.launch {
            isCheckingExtensionUpdates.value = true
            try {
                val summary = extensionManager.checkForUpdates(tabManager.state.value.activeSession)
                val message = when {
                    summary.checkedCount == 0 ->
                        appContext.getString(R.string.snackbar_ext_updates_none_installed)
                    summary.updatedCount > 0 ->
                        appContext.getString(R.string.snackbar_ext_updates_applied, summary.updatedCount)
                    summary.failedCount > 0 ->
                        appContext.getString(R.string.snackbar_ext_updates_failed, summary.failedCount)
                    else ->
                        appContext.getString(R.string.snackbar_ext_updates_up_to_date)
                }
                emitMessage(message)
            } finally {
                isCheckingExtensionUpdates.value = false
            }
        }
    }

    fun setExtensionEnabled(info: ManagedExtension, enabled: Boolean) {
        viewModelScope.launch {
            val result = extensionManager.setExtensionEnabled(
                extension = info.extension,
                enabled = enabled,
                activeSession = tabManager.state.value.activeSession,
            )
            if (result.isFailure) {
                emitMessage(appContext.getString(R.string.snackbar_ext_toggle_failed))
            }
        }
    }

    fun setExtensionAllowedInPrivateBrowsing(info: ManagedExtension, allowed: Boolean) {
        viewModelScope.launch {
            val result = extensionManager.setAllowedInPrivateBrowsing(
                extension = info.extension,
                allowed = allowed,
                activeSession = tabManager.state.value.activeSession,
            )
            if (result.isFailure) {
                emitMessage(appContext.getString(R.string.snackbar_ext_private_toggle_failed))
            }
        }
    }

    fun uninstallExtension(info: ManagedExtension) {
        viewModelScope.launch {
            val result = extensionManager.uninstall(
                extension = info.extension,
                activeSession = tabManager.state.value.activeSession,
            )
            if (result.isSuccess) {
                emitMessage(appContext.getString(R.string.snackbar_ext_removed, info.name))
            }
        }
    }

    fun refreshInstalledExtensions() {
        viewModelScope.launch {
            extensionManager.refreshInstalledExtensions(tabManager.state.value.activeSession)
        }
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    override fun onCleared() {
        MemoryTrimDispatcher.unregister()
        clearOmniboxSuggestions()
        extensionManager.release()
        promptDelegate.dismissAll()
        permissionDelegate.rejectAllPending()
        tabManager.releaseActiveSession()
        MediaPlaybackService.stop(appContext)
        super.onCleared()
    }
}
