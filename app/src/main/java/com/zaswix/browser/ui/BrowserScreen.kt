package com.zaswix.browser.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaswix.browser.R
import com.zaswix.browser.data.BookmarkRepository
import com.zaswix.browser.data.DownloadRecord
import com.zaswix.browser.data.DownloadStatus
import com.zaswix.browser.engine.ActivePromptRequest
import com.zaswix.browser.engine.SuggestionKind
import com.zaswix.browser.engine.TabCrashState
import com.zaswix.browser.model.OmniboxInputParser
import com.zaswix.browser.ui.components.BookmarksSheet
import com.zaswix.browser.ui.components.ContextMenuSheet
import com.zaswix.browser.ui.components.CustomiseHomepageSheet
import com.zaswix.browser.ui.components.DetectedMediaSheet
import com.zaswix.browser.ui.components.ExportBackupPassphraseDialog
import com.zaswix.browser.ui.components.ExtensionPopupSheet
import com.zaswix.browser.ui.components.ExtensionPromptDialog
import com.zaswix.browser.ui.components.ImportBackupPassphraseDialog
import com.zaswix.browser.ui.components.ExtensionsSheet
import com.zaswix.browser.ui.components.FenixDownloadsScreen
import com.zaswix.browser.ui.components.FenixMenuBottomSheet
import com.zaswix.browser.ui.components.FenixTabsScreen
import com.zaswix.browser.ui.components.FindInPageBar
import com.zaswix.browser.ui.components.FirefoxOmniboxSuggestionsCard
import com.zaswix.browser.ui.components.FirefoxStartPage
import com.zaswix.browser.ui.components.FirefoxToolbarBar
import com.zaswix.browser.ui.components.FloatingBottomBar
import com.zaswix.browser.ui.components.FloatingMediaDownloadButton
import com.zaswix.browser.ui.components.GeckoWebView
import com.zaswix.browser.ui.components.HistorySheet
import com.zaswix.browser.ui.components.LoginAutofillSheet
import com.zaswix.browser.ui.components.LoginSaveBottomSheet
import com.zaswix.browser.ui.components.OmniboxSuggestionsCard
import com.zaswix.browser.ui.components.PopupBlockedBanner
import com.zaswix.browser.ui.components.SavedLoginsSheet
import com.zaswix.browser.ui.components.SettingsSheet
import com.zaswix.browser.ui.components.SitePermissionDialog
import com.zaswix.browser.ui.components.SiteSettingsSheet
import com.zaswix.browser.ui.components.StartPage
import com.zaswix.browser.ui.components.TabCrashRecoveryOverlay
import com.zaswix.browser.ui.components.TabSwitcherSheet
import com.zaswix.browser.ui.components.ToolsBottomSheet
import com.zaswix.browser.ui.components.WebPromptOverlay
import com.zaswix.browser.util.BiometricAuthDenyReason
import com.zaswix.browser.util.BiometricAuthHelper
import com.zaswix.browser.util.DefaultBrowserHelper

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detectedMediaByTab by viewModel.detectedMediaByTab.collectAsStateWithLifecycle()
    val playbackStartedTabs by viewModel.playbackStartedTabs.collectAsStateWithLifecycle()
    val pendingCrashReport by viewModel.pendingCrashReport.collectAsStateWithLifecycle()
    val pendingIncognitoDownload by viewModel.pendingIncognitoDownload.collectAsStateWithLifecycle()
    val isUpdatingExtractor by viewModel.isUpdatingExtractor.collectAsStateWithLifecycle()
    val engineStatus by viewModel.engineStatus.collectAsStateWithLifecycle()
    val otaButtonLabel by viewModel.otaButtonLabel.collectAsStateWithLifecycle()
    val otaUpdateStatus by viewModel.otaUpdateStatus.collectAsStateWithLifecycle()
    val omniboxSuggestions by viewModel.omniboxSuggestions.collectAsStateWithLifecycle()
    val activePrompt by viewModel.activePrompt.collectAsStateWithLifecycle()
    val pendingPopup by viewModel.pendingPopup.collectAsStateWithLifecycle()
    val pendingLoginSave by viewModel.pendingLoginSave.collectAsStateWithLifecycle()
    val pendingLoginSelect by viewModel.pendingLoginSelect.collectAsStateWithLifecycle()
    val pendingAndroidPermissions by viewModel.pendingAndroidPermissions.collectAsStateWithLifecycle()
    val pendingSitePermission by viewModel.pendingSitePermission.collectAsStateWithLifecycle()

    val activeTab = uiState.tabsState.activeTab
    val activeSession = uiState.tabsState.activeSession
    val findInPage = uiState.tabsState.findInPage
    val isFullScreen = uiState.tabsState.isFullScreen
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isEditingUrl by rememberSaveable { mutableStateOf(false) }
    var firefoxEditTriggerToken by remember { mutableIntStateOf(0) }
    var insertedSuggestionPair by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var showFenixMenu by remember { mutableStateOf(false) }
    val isFirefoxUi = uiState.preferences.firefoxUiEnabled
    val toolbarAtTop = uiState.preferences.toolbarAtTop
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Refresh default-browser role state whenever the user returns from system settings/role prompt.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDefaultBrowserStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshDefaultBrowserStatus()
    }

    // Fullscreen video orientation lock + immersive system bars controller
    DisposableEffect(activity, isFullScreen) {
        val window = activity?.window
        if (activity != null && window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullScreen) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            if (isFullScreen && activity != null && window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Document picker for local .xpi WebExtension packages
    val xpiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.installExtensionFromUri(uri)
        }
    }

    // SAF JSON export for bookmarks backup
    val bookmarksExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportBookmarksToUri(uri)
        }
    }

    // SAF JSON import for bookmarks restore ("Zaswix backup")
    val bookmarksImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importBookmarksFromUri(uri)
        }
    }

    // SAF Netscape HTML export for bookmarks portability across browsers
    val bookmarksHtmlExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportBookmarksHtmlToUri(uri)
        }
    }

    // SAF Netscape HTML import for bookmarks from Chrome/Firefox/other browsers
    val bookmarksHtmlImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importBookmarksHtmlFromUri(uri)
        }
    }

    // Encrypted backup export/import transient UI state (never persisted to disk)
    var showExportBackupDialog by remember { mutableStateOf(false) }

    val shouldProtectScreen = activeTab?.isPrivate == true ||
        uiState.activeModal == ActiveModal.PASSWORDS ||
        showExportBackupDialog ||
        pendingLoginSave != null ||
        pendingLoginSelect != null
    DisposableEffect(activity, shouldProtectScreen) {
        val window = activity?.window
        if (window != null) {
            if (shouldProtectScreen) {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose {
            if (shouldProtectScreen && window != null) {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingExportIncludePasswords by remember { mutableStateOf(true) }
    var pendingImportBackupUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val encryptedBackupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val pass = pendingExportPassphrase
        val includePwd = pendingExportIncludePasswords
        pendingExportPassphrase = null
        if (uri != null && !pass.isNullOrEmpty()) {
            viewModel.exportEncryptedBackup(uri, pass, includePwd)
        }
    }

    val encryptedBackupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportBackupUri = uri
        }
    }

    // Single file upload bridge for GeckoSession.PromptDelegate.onFilePrompt
    val singleFileUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        viewModel.promptDelegate.confirmFiles(
            context = context,
            uris = listOfNotNull(uri),
        )
    }

    // Multi-file upload bridge for GeckoSession.PromptDelegate.onFilePrompt
    val multiFileUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.promptDelegate.confirmFiles(
            context = context,
            uris = uris,
        )
    }

    // Trigger Android file picker whenever GeckoView requests an HTML file input upload
    LaunchedEffect(activePrompt) {
        val filePrompt = activePrompt as? ActivePromptRequest.FilePicker ?: return@LaunchedEffect
        val primaryMime = filePrompt.mimeTypes.firstOrNull().orEmpty().ifBlank { "*/*" }
        runCatching {
            if (filePrompt.isMultiple) {
                multiFileUploadLauncher.launch(filePrompt.mimeTypes.toTypedArray())
            } else {
                singleFileUploadLauncher.launch(primaryMime)
            }
        }.onFailure {
            viewModel.promptDelegate.confirmFiles(context, emptyList())
        }
    }

    // Android runtime permissions bridge for Camera, Microphone, and Location
    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        viewModel.permissionDelegate.onAndroidPermissionsResult(grants)
    }

    LaunchedEffect(pendingAndroidPermissions) {
        val request = pendingAndroidPermissions ?: return@LaunchedEffect
        runCatching {
            runtimePermissionLauncher.launch(request.permissions.toTypedArray())
        }.onFailure {
            viewModel.permissionDelegate.onAndroidPermissionsResult(emptyMap())
        }
    }

    val launchXpiPicker = {
        xpiPickerLauncher.launch(
            arrayOf(
                "application/x-xpinstall",
                "application/octet-stream",
                "application/zip",
                "*/*",
            ),
        )
    }

    // Predictive back gesture priority chain
    val shouldInterceptBack = isFullScreen ||
        showFenixMenu ||
        uiState.activeExtensionPopup != null ||
        findInPage.isVisible ||
        isEditingUrl ||
        uiState.contextMenuRequest != null ||
        uiState.activeModal != ActiveModal.NONE ||
        activeTab?.canGoBack == true ||
        uiState.isWebAppMode ||
        uiState.tabsState.tabs.size > 1

    BackHandler(enabled = shouldInterceptBack) {
        when {
            isFullScreen -> viewModel.exitFullScreen()
            showFenixMenu -> showFenixMenu = false
            uiState.activeExtensionPopup != null -> viewModel.closeExtensionPopup()
            findInPage.isVisible -> viewModel.closeFindInPage()
            isEditingUrl -> {
                isEditingUrl = false
                viewModel.clearOmniboxSuggestions()
            }
            uiState.contextMenuRequest != null -> viewModel.dismissContextMenu()
            uiState.activeModal != ActiveModal.NONE -> viewModel.dismissModal()
            viewModel.goBack() -> Unit
            uiState.isWebAppMode -> viewModel.exitWebAppMode()
            else -> viewModel.closeActiveTabIfSecondary()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val showWebViewport = activeTab != null && !activeTab.isBlank
        val showToolbar = !isFullScreen && !uiState.isWebAppMode && !findInPage.isVisible &&
            (!isFirefoxUi || showWebViewport || isEditingUrl)
        val shouldPadImeOnOuterColumn = !isFullScreen && !toolbarAtTop && isEditingUrl

        val viewportModifier = Modifier
            .fillMaxSize()
            .let { mod ->
                if (!isFullScreen) mod.statusBarsPadding().navigationBarsPadding() else mod
            }
            .let { mod ->
                if (shouldPadImeOnOuterColumn) mod.imePadding() else mod
            }

        val renderToolbar: @Composable () -> Unit = {
            if (isFirefoxUi) {
                FirefoxToolbarBar(
                    mozillaCore = viewModel.mozillaCore,
                    activeTab = activeTab,
                    suggestions = omniboxSuggestions,
                    isEditingUrl = isEditingUrl,
                    editTriggerToken = firefoxEditTriggerToken,
                    onEditingUrlChanged = { editing ->
                        isEditingUrl = editing
                        if (!editing) {
                            viewModel.clearOmniboxSuggestions()
                        }
                    },
                    onQueryChanged = { query -> viewModel.onOmniboxQueryChanged(query) },
                    onSelectSuggestion = { suggestion ->
                        isEditingUrl = false
                        viewModel.clearOmniboxSuggestions()
                        if (suggestion.kind == SuggestionKind.WEB_SEARCH) {
                            viewModel.submitOmnibox(suggestion.actionValue)
                        } else {
                            viewModel.loadUrl(suggestion.actionValue)
                        }
                    },
                    onSubmitUrl = { input -> viewModel.submitOmnibox(input) },
                    onOpenTabs = { viewModel.openModal(ActiveModal.TAB_SWITCHER) },
                    onOpenFenixMenu = { showFenixMenu = true },
                    isTopToolbar = toolbarAtTop,
                    showInlineSuggestions = false,
                    insertedSuggestion = insertedSuggestionPair,
                )
            } else {
                FloatingBottomBar(
                    activeTab = activeTab,
                    tabCount = uiState.tabsState.tabs.size,
                    extensionCount = uiState.installedExtensions.size,
                    isBookmarked = uiState.isCurrentPageBookmarked,
                    isEditingUrl = isEditingUrl,
                    suggestions = omniboxSuggestions,
                    onEditingUrlChanged = { editing ->
                        isEditingUrl = editing
                        if (!editing) {
                            viewModel.clearOmniboxSuggestions()
                        }
                    },
                    onQueryChanged = { query -> viewModel.onOmniboxQueryChanged(query) },
                    onSelectSuggestion = { suggestion ->
                        isEditingUrl = false
                        viewModel.clearOmniboxSuggestions()
                        if (suggestion.kind == SuggestionKind.WEB_SEARCH) {
                            viewModel.submitOmnibox(suggestion.actionValue)
                        } else {
                            viewModel.loadUrl(suggestion.actionValue)
                        }
                    },
                    onBack = { viewModel.goBack() },
                    onForward = { viewModel.goForward() },
                    onSubmitUrl = { input -> viewModel.submitOmnibox(input) },
                    onOpenSiteSettings = {
                        isEditingUrl = false
                        viewModel.clearOmniboxSuggestions()
                        viewModel.openModal(ActiveModal.SITE_SETTINGS)
                    },
                    onToggleReadingMode = { viewModel.toggleReadingMode() },
                    onToggleBookmark = { viewModel.toggleBookmarkForCurrentTab() },
                    onOpenExtensions = {
                        isEditingUrl = false
                        viewModel.clearOmniboxSuggestions()
                        viewModel.openModal(ActiveModal.EXTENSIONS)
                    },
                    onOpenTabs = {
                        isEditingUrl = false
                        viewModel.clearOmniboxSuggestions()
                        viewModel.openModal(ActiveModal.TAB_SWITCHER)
                    },
                    onOpenTools = {
                        isEditingUrl = false
                        viewModel.clearOmniboxSuggestions()
                        viewModel.openModal(ActiveModal.TOOLS)
                    },
                    isTopToolbar = toolbarAtTop,
                    showInlineSuggestions = false,
                    insertedSuggestion = insertedSuggestionPair,
                )
            }
        }

        Column(modifier = viewportModifier) {
            if (uiState.isWebAppMode && !isFullScreen && activeTab != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = uiState.webAppTitle.ifBlank {
                                activeTab.title.ifBlank { OmniboxInputParser.extractDisplayHost(activeTab.url) }
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { viewModel.reloadOrStop() },
                            modifier = Modifier.testTag("webapp_reload_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.tools_reload),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { viewModel.exitWebAppMode() },
                            modifier = Modifier.testTag("webapp_exit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = stringResource(R.string.webapp_exit_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else if (showToolbar && toolbarAtTop) {
                renderToolbar()
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (!showWebViewport) {
                    if (isFirefoxUi) {
                        FirefoxStartPage(
                            mozillaCore = viewModel.mozillaCore,
                            preferences = uiState.preferences,
                            bookmarks = uiState.bookmarks,
                            tabCount = uiState.tabsState.tabs.size,
                            isPrivateTab = activeTab?.isPrivate == true,
                            onTapSearch = {
                                isEditingUrl = true
                                firefoxEditTriggerToken += 1
                            },
                            onSelectSearchEngine = { engine -> viewModel.selectSearchEngine(engine) },
                            onOpenUrl = { url -> viewModel.loadUrl(url) },
                            onNewPrivateTab = {
                                val nextPrivate = !(activeTab?.isPrivate == true)
                                viewModel.createNewTab(isPrivate = nextPrivate)
                            },
                            onOpenTabs = { viewModel.openModal(ActiveModal.TAB_SWITCHER) },
                            onOpenMenu = { showFenixMenu = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        StartPage(
                            modifier = Modifier.fillMaxSize(),
                            mozillaCore = viewModel.mozillaCore,
                            shortcuts = uiState.preferences.homepageShortcuts,
                            showShortcuts = uiState.preferences.homepageShortcutsEnabled,
                            onOpenUrl = { url -> viewModel.loadUrl(url) },
                            onCustomiseHomepage = { viewModel.openModal(ActiveModal.CUSTOMIZE_HOME) },
                        )
                    }
                    if (!isFullScreen && activeTab != null && activeTab.crashState != TabCrashState.NONE) {
                        TabCrashRecoveryOverlay(
                            crashState = activeTab.crashState,
                            onReloadTab = { viewModel.recoverCrashedTab() },
                            onCloseTab = { viewModel.closeActiveTab() },
                        )
                    }
                } else {
                    // Stable keyed slot preserves the single GeckoView surface across fullscreen and WebApp transitions
                    androidx.compose.runtime.key("gecko_viewport_slot") {
                        Box(modifier = Modifier.fillMaxSize()) {
                            GeckoWebView(
                                session = activeSession,
                                isLoading = activeTab!!.isLoading,
                                canPullToRefresh = {
                                    !isFullScreen &&
                                        !activeTab.isBlank &&
                                        !activeTab.isReadingMode &&
                                        activeTab.crashState == TabCrashState.NONE &&
                                        viewModel.isActiveTabScrolledToTop()
                                },
                                onRefresh = { viewModel.reloadOrStop() },
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (!isFullScreen && activeTab.crashState != TabCrashState.NONE) {
                                TabCrashRecoveryOverlay(
                                    crashState = activeTab.crashState,
                                    onReloadTab = { viewModel.recoverCrashedTab() },
                                    onCloseTab = { viewModel.closeActiveTab() },
                                )
                            }

                            val tabMedia = detectedMediaByTab[activeTab.id].orEmpty()
                            val downloadableCount = tabMedia.count { it.isDownloadable }
                            val currentSiteSettings = uiState.preferences.siteSettingsFor(activeTab.url)
                            val playbackOk = !uiState.preferences.mediaButtonAfterPlaybackOnly ||
                                playbackStartedTabs.contains(activeTab.id)
                            val showMediaFab = !isFullScreen &&
                                !isEditingUrl &&
                                uiState.preferences.mediaDownloadButtonEnabled &&
                                !currentSiteSettings.hideMediaDownloadButton &&
                                downloadableCount > 0 &&
                                playbackOk

                            if (showMediaFab) {
                                val isExtractingMedia = tabMedia.any { it.isEnrichingFormats }
                                FloatingMediaDownloadButton(
                                    downloadableCount = downloadableCount,
                                    snapRight = uiState.preferences.mediaButtonSnapRight,
                                    verticalFraction = uiState.preferences.mediaButtonVerticalFraction,
                                    onPositionChanged = { snapRight, fraction ->
                                        viewModel.saveMediaButtonPosition(snapRight, fraction)
                                    },
                                    onClick = { viewModel.openModal(ActiveModal.DETECTED_MEDIA) },
                                    onLongPressHideForSite = { viewModel.hideMediaButtonForCurrentSite() },
                                    isExtracting = isExtractingMedia,
                                )
                            }
                        }
                    }
                }

                // Omnibox suggestions overlay anchored inside safe viewport without resizing GeckoWebView
                val showSuggestionsOverlay = !isFullScreen &&
                    !uiState.isWebAppMode &&
                    isEditingUrl &&
                    omniboxSuggestions.isNotEmpty() &&
                    activeTab?.isPrivate != true
                if (showSuggestionsOverlay) {
                    Box(
                        modifier = Modifier
                            .align(if (toolbarAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .let { mod -> if (toolbarAtTop) mod.imePadding() else mod }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        if (isFirefoxUi) {
                            FirefoxOmniboxSuggestionsCard(
                                suggestions = omniboxSuggestions,
                                onSelectSuggestion = { suggestion ->
                                    isEditingUrl = false
                                    viewModel.clearOmniboxSuggestions()
                                    if (suggestion.kind == SuggestionKind.WEB_SEARCH) {
                                        viewModel.submitOmnibox(suggestion.actionValue)
                                    } else {
                                        viewModel.loadUrl(suggestion.actionValue)
                                    }
                                },
                            )
                        } else {
                            OmniboxSuggestionsCard(
                                suggestions = omniboxSuggestions,
                                onSelectSuggestion = { suggestion ->
                                    isEditingUrl = false
                                    viewModel.clearOmniboxSuggestions()
                                    if (suggestion.kind == SuggestionKind.WEB_SEARCH) {
                                        viewModel.submitOmnibox(suggestion.actionValue)
                                    } else {
                                        viewModel.loadUrl(suggestion.actionValue)
                                    }
                                },
                                onInsertSuggestion = { insertText ->
                                    val nextToken = (insertedSuggestionPair?.first ?: 0) + 1
                                    insertedSuggestionPair = nextToken to insertText
                                },
                            )
                        }
                    }
                }

                if (!isFullScreen) {
                    // Stack download banner, popup banner, and snackbar vertically so they never overlap.
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val activeDownload = uiState.downloads.firstOrNull {
                            it.status == DownloadStatus.DOWNLOADING
                        }
                        if (activeDownload != null && pendingPopup == null) {
                            ActiveDownloadProgressBanner(
                                record = activeDownload,
                                onOpenDownloads = { viewModel.openModal(ActiveModal.DOWNLOADS) },
                            )
                        }

                        val popup = pendingPopup
                        if (popup != null) {
                            PopupBlockedBanner(
                                request = popup,
                                onAllow = { viewModel.promptDelegate.confirmPopup(allow = true) },
                                onBlock = { viewModel.promptDelegate.confirmPopup(allow = false) },
                            )
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = MaterialTheme.shapes.medium,
                            )
                        }
                    }
                }
            }

            if (showToolbar && !toolbarAtTop) {
                renderToolbar()
            }
        }

        if (!isFullScreen && !uiState.isWebAppMode && findInPage.isVisible) {
            FindInPageBar(
                state = findInPage,
                onQueryChange = { viewModel.updateFindQuery(it) },
                onPrevious = { viewModel.findNext(backwards = true) },
                onNext = { viewModel.findNext(backwards = false) },
                onClose = { viewModel.closeFindInPage() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        if (uiState.activeModal == ActiveModal.DOWNLOADS) {
            FenixDownloadsScreen(
                mozillaCore = viewModel.mozillaCore,
                downloads = uiState.downloads,
                onDismiss = { viewModel.dismissModal() },
                onOpenSettings = { viewModel.openModal(ActiveModal.SETTINGS) },
                onOpenDownload = { viewModel.openDownload(it) },
                onShareDownload = { viewModel.shareDownload(it) },
                onSaveToPublic = { viewModel.savePrivateDownloadToPublic(it) },
                onPauseDownload = { viewModel.pauseDownload(it) },
                onResumeDownload = { viewModel.resumeDownload(it) },
                onCancelDownload = { viewModel.cancelDownload(it) },
                onRetryDownload = { viewModel.retryDownload(it) },
                onRemoveDownload = { viewModel.removeDownload(it) },
                onClearCompleted = { viewModel.clearDownloads() },
            )
        } else if (uiState.activeModal == ActiveModal.TAB_SWITCHER && isFirefoxUi) {
            FenixTabsScreen(
                mozillaCore = viewModel.mozillaCore,
                tabs = uiState.tabsState.tabs,
                groups = uiState.tabsState.groups,
                activeTabId = uiState.tabsState.activeTabId,
                onDismiss = { viewModel.dismissModal() },
                onSelectTab = { viewModel.selectTab(it) },
                onCloseTab = { viewModel.closeTab(it) },
                onNewTab = { viewModel.createNewTab(isPrivate = false) },
                onNewIncognitoTab = { viewModel.createNewTab(isPrivate = true) },
                onCloseAllInSection = { privateOnly -> viewModel.closeTabsByPrivacy(privateOnly) },
                onRequestShredData = { viewModel.openModal(ActiveModal.SHRED_CONFIRM) },
            )
        }
    }

    // Web Prompts (Alert, Confirm, Text, HTTP Auth, <select> Choice Sheet)
    WebPromptOverlay(
        prompt = activePrompt,
        onConfirmAlert = { viewModel.promptDelegate.confirmAlert() },
        onConfirmButton = { positive -> viewModel.promptDelegate.confirmButton(positive) },
        onConfirmText = { value -> viewModel.promptDelegate.confirmText(value) },
        onConfirmAuth = { user, pass -> viewModel.promptDelegate.confirmAuth(user, pass) },
        onConfirmChoice = { ids -> viewModel.promptDelegate.confirmChoice(ids) },
        onDismiss = { viewModel.promptDelegate.dismissActivePrompt() },
    )

    // Site Permission Dialog (Camera, Microphone, Location, Notifications, Storage, Autoplay)
    val sitePermission = pendingSitePermission
    if (sitePermission != null) {
        SitePermissionDialog(
            request = sitePermission,
            onAllow = { viewModel.permissionDelegate.respondToSitePermission(allow = true) },
            onDeny = { viewModel.permissionDelegate.respondToSitePermission(allow = false) },
        )
    }

    // Long-press Link / Image Context Menu Sheet
    val contextMenu = uiState.contextMenuRequest
    if (contextMenu != null) {
        ContextMenuSheet(
            request = contextMenu,
            onDismiss = { viewModel.dismissContextMenu() },
            onOpenInNewTab = { url -> viewModel.openLinkInNewTab(url) },
            onCopyLink = { url ->
                copyTextToClipboard(context, url)
                viewModel.dismissContextMenu()
                viewModel.emitMessage(context.getString(R.string.snackbar_url_copied))
            },
            onShareLink = { url ->
                viewModel.dismissContextMenu()
                shareUrl(context, contextMenu.title.orEmpty(), url)
            },
            onSaveImage = { imageUrl -> viewModel.saveImageViaDownloadManager(imageUrl) },
        )
    }

    when (uiState.activeModal) {
        ActiveModal.TOOLS -> {
            ToolsBottomSheet(
                activeTab = activeTab,
                isCurrentPageBookmarked = uiState.isCurrentPageBookmarked,
                isDarkReaderEnabled = uiState.preferences.darkReaderEnabled,
                isFirefoxUiEnabled = uiState.preferences.firefoxUiEnabled,
                extensionCount = uiState.installedExtensions.size,
                onDismiss = { viewModel.dismissModal() },
                onReloadOrStop = { viewModel.reloadOrStop() },
                onNewTab = { viewModel.createNewTab(isPrivate = false) },
                onNewIncognitoTab = { viewModel.createNewTab(isPrivate = true) },
                onToggleBookmark = { viewModel.toggleBookmarkForCurrentTab() },
                onCopyUrl = {
                    val url = activeTab?.url.orEmpty()
                    if (url.isNotBlank() && activeTab?.isBlank == false) {
                        copyTextToClipboard(context, url)
                        viewModel.emitMessage(context.getString(R.string.snackbar_url_copied))
                    }
                },
                onShareUrl = {
                    val url = activeTab?.url.orEmpty()
                    if (url.isNotBlank() && activeTab?.isBlank == false) {
                        shareUrl(context, activeTab?.title.orEmpty(), url)
                    }
                },
                onOpenBookmarks = { viewModel.openModal(ActiveModal.BOOKMARKS) },
                onOpenHistory = { viewModel.openModal(ActiveModal.HISTORY) },
                onOpenDownloads = { viewModel.openModal(ActiveModal.DOWNLOADS) },
                onOpenExtensions = { viewModel.openModal(ActiveModal.EXTENSIONS) },
                onBrowseAmo = { viewModel.openAmoStore() },
                onOpenFindInPage = { viewModel.openFindInPage() },
                onToggleDarkReader = { viewModel.toggleDarkReader() },
                onToggleFirefoxUi = { enabled -> viewModel.setFirefoxUiEnabled(enabled) },
                onToggleReadingMode = { viewModel.toggleReadingMode() },
                onToggleDesktopMode = { viewModel.toggleDesktopMode() },
                onToggleViewSource = { viewModel.toggleViewSource() },
                onSaveAsPdf = { viewModel.saveActivePageAsPdf() },
                onInstallAsApp = { viewModel.requestInstallCurrentSiteAsApp() },
                onInstallExtension = { launchXpiPicker() },
                onOpenSettings = { viewModel.openModal(ActiveModal.SETTINGS) },
                onRequestShredData = { viewModel.openModal(ActiveModal.SHRED_CONFIRM) },
            )
        }

        ActiveModal.EXTENSIONS -> {
            ExtensionsSheet(
                extensions = uiState.installedExtensions,
                isInstallingExtension = uiState.isInstallingExtension,
                isCheckingUpdates = uiState.isCheckingExtensionUpdates,
                onDismiss = { viewModel.dismissModal() },
                onOpenPopup = { viewModel.openExtensionPopup(it) },
                onOpenOptions = { ext ->
                    ext.optionsPageUrl?.let { viewModel.openExtensionOptions(it) }
                },
                onToggleEnabled = { ext, enabled ->
                    viewModel.setExtensionEnabled(ext, enabled)
                },
                onTogglePrivateBrowsing = { ext, allowed ->
                    viewModel.setExtensionAllowedInPrivateBrowsing(ext, allowed)
                },
                onCheckForUpdates = { viewModel.checkForExtensionUpdates() },
                onInstallRecommended = { recommended ->
                    viewModel.installExtensionFromAmo(recommended.downloadUrl)
                },
                onUninstallExtension = { viewModel.uninstallExtension(it) },
                onBrowseAmo = { viewModel.openAmoStore() },
                onInstallLocalXpi = { launchXpiPicker() },
            )
        }

        ActiveModal.TAB_SWITCHER -> {
            if (!isFirefoxUi) {
                TabSwitcherSheet(
                    tabs = uiState.tabsState.tabs,
                    groups = uiState.tabsState.groups,
                    activeTabId = uiState.tabsState.activeTabId,
                    mozillaCore = viewModel.mozillaCore,
                    onDismiss = { viewModel.dismissModal() },
                    onSelectTab = { viewModel.selectTab(it) },
                    onCloseTab = { viewModel.closeTab(it) },
                    onNewTab = { viewModel.createNewTab(isPrivate = false) },
                    onNewIncognitoTab = { viewModel.createNewTab(isPrivate = true) },
                    onRequestShredData = { viewModel.openModal(ActiveModal.SHRED_CONFIRM) },
                    onCreateGroup = { name, color, initialTabId ->
                        viewModel.createTabGroup(name, color, initialTabId)
                    },
                    onRenameGroup = { groupId, newName ->
                        viewModel.renameTabGroup(groupId, newName)
                    },
                    onRecolorGroup = { groupId, newColor ->
                        viewModel.recolorTabGroup(groupId, newColor)
                    },
                    onDeleteGroup = { groupId ->
                        viewModel.deleteTabGroup(groupId)
                    },
                    onToggleGroupCollapsed = { groupId ->
                        viewModel.toggleTabGroupCollapsed(groupId)
                    },
                    onMoveTabToGroup = { tabId, groupId ->
                        viewModel.moveTabToGroup(tabId, groupId)
                    },
                )
            }
        }

        ActiveModal.BOOKMARKS -> {
            BookmarksSheet(
                bookmarks = uiState.bookmarks,
                onDismiss = { viewModel.dismissModal() },
                onOpenUrl = { viewModel.openUrlFromSheet(it) },
                onRemoveBookmark = { viewModel.removeBookmark(it) },
                onImportJson = {
                    bookmarksImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onExportJson = {
                    bookmarksExportLauncher.launch(BookmarkRepository.DEFAULT_EXPORT_FILENAME)
                },
                onImportHtml = {
                    bookmarksHtmlImportLauncher.launch(arrayOf("text/html", "application/xhtml+xml", "text/plain", "*/*"))
                },
                onExportHtml = {
                    bookmarksHtmlExportLauncher.launch(BookmarkRepository.DEFAULT_HTML_EXPORT_FILENAME)
                },
            )
        }

        ActiveModal.HISTORY -> {
            HistorySheet(
                history = uiState.history,
                onDismiss = { viewModel.dismissModal() },
                onOpenUrl = { viewModel.openUrlFromSheet(it) },
                onRemoveEntry = { viewModel.removeHistoryEntry(it) },
                onClearAll = { viewModel.clearHistory() },
            )
        }

        // Rendered full-screen inside BrowserScreen's root Box above
        ActiveModal.DOWNLOADS -> Unit

        ActiveModal.SETTINGS -> {
            SettingsSheet(
                preferences = uiState.preferences,
                installedExtensions = uiState.installedExtensions,
                savedLoginsCount = uiState.savedLogins.size,
                isDefaultBrowser = uiState.isDefaultBrowser,
                onDismiss = { viewModel.dismissModal() },
                onSetDefaultBrowser = {
                    val intent = DefaultBrowserHelper.createRequestDefaultBrowserIntent(context)
                    runCatching { defaultBrowserLauncher.launch(intent) }
                },
                onSelectSearchEngine = { viewModel.selectSearchEngine(it) },
                onToggleSearchSuggestions = { viewModel.setSearchSuggestionsEnabled(it) },
                onToggleHttpsOnly = { viewModel.setHttpsOnlyEnabled(it) },
                onToggleDoh = { viewModel.setDohEnabled(it) },
                onChangeDohConfig = { mode, provider, customUrl ->
                    viewModel.setDohConfig(mode, provider, customUrl)
                },
                onChangeGlobalTextSizePercent = { viewModel.setGlobalTextSizePercent(it) },
                onToggleFirefoxUi = { viewModel.setFirefoxUiEnabled(it) },
                onToggleToolbarAtTop = { viewModel.setToolbarAtTop(it) },
                onToggleAdBlocker = { viewModel.setAdBlockerEnabled(it) },
                onToggleOpenLinksInSameTab = { viewModel.setOpenLinksInSameTab(it) },
                onSelectIncognitoDownloadMode = { viewModel.setIncognitoDownloadMode(it) },
                onToggleMediaDownloadButton = { viewModel.setMediaDownloadButtonEnabled(it) },
                onToggleMediaAfterPlayback = { viewModel.setMediaButtonAfterPlaybackOnly(it) },
                onSelectAutoplayPolicy = { viewModel.setAutoplayPolicy(it) },
                onToggleBackgroundPlayback = { viewModel.setBackgroundPlaybackEnabled(it) },
                isUpdatingExtractor = isUpdatingExtractor,
                engineStatus = engineStatus,
                otaButtonLabel = otaButtonLabel,
                otaUpdateStatus = otaUpdateStatus,
                onUpdateYtDlpExtractor = { viewModel.updateYtDlpExtractor() },
                onExportEncryptedBackup = { showExportBackupDialog = true },
                onImportEncryptedBackup = { encryptedBackupImportLauncher.launch(arrayOf("*/*")) },
                onOpenPasswords = {
                    BiometricAuthHelper.authenticateForAutofill(
                        activity = activity as? FragmentActivity,
                        title = context.getString(R.string.password_biometric_title),
                        subtitle = context.getString(R.string.password_biometric_vault_subtitle),
                        onAuthenticated = { viewModel.openModal(ActiveModal.PASSWORDS) },
                        onDenied = { reason ->
                            when (reason) {
                                BiometricAuthDenyReason.USER_CANCELED -> Unit
                                BiometricAuthDenyReason.NOT_ENROLLED -> viewModel.emitMessage(
                                    context.getString(R.string.snackbar_password_auth_not_enrolled),
                                )
                                BiometricAuthDenyReason.NO_HARDWARE,
                                BiometricAuthDenyReason.ERROR -> viewModel.emitMessage(
                                    context.getString(R.string.snackbar_password_auth_failed),
                                )
                            }
                        },
                    )
                },
                onBrowseAmo = { viewModel.openAmoStore() },
                onInstallExtension = { launchXpiPicker() },
                onUninstallExtension = { viewModel.uninstallExtension(it) },
            )
        }

        ActiveModal.PASSWORDS -> {
            SavedLoginsSheet(
                logins = uiState.savedLogins,
                vaultState = uiState.vaultState,
                passwordSavingEnabled = uiState.preferences.passwordSavingEnabled,
                onTogglePasswordSaving = { viewModel.setPasswordSavingEnabled(it) },
                onUpdateLogin = { id, user, pass -> viewModel.updateSavedLogin(id, user, pass) },
                onDeleteLogin = { id -> viewModel.deleteSavedLogin(id) },
                onRetryVault = { viewModel.retryLoadPasswordVault() },
                onResetVault = { viewModel.resetPasswordVault() },
                onDismiss = { viewModel.dismissModal() },
            )
        }

        ActiveModal.SITE_SETTINGS -> {
            if (activeTab != null && !activeTab.isBlank) {
                val host = OmniboxInputParser.extractDisplayHost(activeTab.url)
                val siteSettings = uiState.preferences.siteSettingsFor(activeTab.url)
                SiteSettingsSheet(
                    host = host,
                    isSecure = activeTab.isSecure,
                    settings = siteSettings,
                    globalTextSizePercent = uiState.preferences.textSizePercent,
                    effectiveDesktopMode = siteSettings.desktopMode ?: activeTab.isDesktopMode,
                    onUpdateSettings = { transform -> viewModel.updateActiveSiteSettings(transform) },
                    onClearSiteData = { viewModel.clearActiveSiteData() },
                    onDismiss = { viewModel.dismissModal() },
                )
            }
        }

        ActiveModal.INSTALL_WEBAPP -> {
            val defaultName = activeTab?.title?.takeIf { it.isNotBlank() }
                ?: OmniboxInputParser.extractDisplayHost(activeTab?.url.orEmpty())
            var appName by remember(activeTab?.url) { mutableStateOf(defaultName) }

            AlertDialog(
                onDismissRequest = { viewModel.dismissModal() },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = { Text(text = stringResource(R.string.webapp_install_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = OmniboxInputParser.extractDisplayHost(activeTab?.url.orEmpty()),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = appName,
                            onValueChange = { appName = it },
                            singleLine = true,
                            label = { Text(text = stringResource(R.string.webapp_install_label)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                cursorColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("webapp_name_input"),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.confirmInstallSiteAsApp(appName) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("confirm_install_webapp_button"),
                    ) {
                        Text(text = stringResource(R.string.webapp_install_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { viewModel.dismissModal() },
                        modifier = Modifier.testTag("cancel_install_webapp_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_cancel),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        }

        ActiveModal.SHRED_CONFIRM -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissModal() },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = { Text(text = stringResource(R.string.dialog_shred_title)) },
                text = { Text(text = stringResource(R.string.dialog_shred_message)) },
                confirmButton = {
                    Button(
                        onClick = { viewModel.confirmShredSessionData() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier.testTag("confirm_shred_button"),
                    ) {
                        Text(text = stringResource(R.string.dialog_shred_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { viewModel.dismissModal() },
                        modifier = Modifier.testTag("cancel_shred_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_cancel),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        }

        ActiveModal.DETECTED_MEDIA -> {
            val activeMediaList = activeTab?.let { detectedMediaByTab[it.id] }.orEmpty()
            DetectedMediaSheet(
                items = activeMediaList,
                onDismiss = { viewModel.dismissModal() },
                onDownloadMedia = { media, variant, options ->
                    viewModel.downloadDetectedMedia(media, variant, options)
                },
                onCopyLink = { url ->
                    copyTextToClipboard(context, url)
                    viewModel.dismissModal()
                    viewModel.emitMessage(context.getString(R.string.snackbar_url_copied))
                },
                onOpenInNewTab = { url ->
                    viewModel.dismissModal()
                    viewModel.openLinkInNewTab(url)
                },
                engineStatus = engineStatus,
                otaButtonLabel = otaButtonLabel,
                otaUpdateStatus = otaUpdateStatus,
                isUpdatingExtractor = isUpdatingExtractor,
                onOtaUpdate = { viewModel.updateYtDlpExtractor() },
                onRefreshMetadata = { viewModel.refreshDetectedMediaMetadata() },
            )
        }

        ActiveModal.CUSTOMIZE_HOME -> {
            CustomiseHomepageSheet(
                mozillaCore = viewModel.mozillaCore,
                preferences = uiState.preferences,
                onDismiss = { viewModel.dismissModal() },
                onToggleShortcuts = { viewModel.setHomepageShortcutsEnabled(it) },
                onToggleProtectionBadge = { viewModel.setHomepageProtectionBadgeEnabled(it) },
                onAddShortcut = { title, url -> viewModel.addHomepageShortcut(title, url) },
                onRemoveShortcut = { id -> viewModel.removeHomepageShortcut(id) },
                onResetShortcuts = { viewModel.resetHomepageShortcuts() },
            )
        }

        ActiveModal.NONE -> Unit
    }

    if (showFenixMenu) {
        FenixMenuBottomSheet(
            activeTab = activeTab,
            isDefaultBrowser = uiState.isDefaultBrowser,
            isBookmarked = uiState.isCurrentPageBookmarked,
            isDarkReaderEnabled = uiState.preferences.darkReaderEnabled,
            isFirefoxUiEnabled = uiState.preferences.firefoxUiEnabled,
            extensionCount = uiState.installedExtensions.size,
            downloadCount = uiState.downloads.size,
            onDismiss = { showFenixMenu = false },
            onSetDefaultBrowser = {
                val intent = DefaultBrowserHelper.createRequestDefaultBrowserIntent(context)
                runCatching { defaultBrowserLauncher.launch(intent) }
            },
            onBack = { viewModel.goBack() },
            onForward = { viewModel.goForward() },
            onReloadOrStop = { viewModel.reloadOrStop() },
            onToggleBookmark = { viewModel.toggleBookmarkForCurrentTab() },
            onShareUrl = {
                val url = activeTab?.url.orEmpty()
                if (url.isNotBlank() && activeTab?.isBlank == false) {
                    shareUrl(context, activeTab.title.orEmpty(), url)
                }
            },
            onOpenExtensions = { viewModel.openModal(ActiveModal.EXTENSIONS) },
            onOpenHistory = { viewModel.openModal(ActiveModal.HISTORY) },
            onOpenBookmarks = { viewModel.openModal(ActiveModal.BOOKMARKS) },
            onOpenDownloads = { viewModel.openModal(ActiveModal.DOWNLOADS) },
            onOpenPasswords = { viewModel.openModal(ActiveModal.PASSWORDS) },
            onOpenCustomiseHomepage = { viewModel.openModal(ActiveModal.CUSTOMIZE_HOME) },
            onToggleDesktopMode = { viewModel.toggleDesktopMode() },
            onToggleReadingMode = { viewModel.toggleReadingMode() },
            onToggleDarkReader = { viewModel.toggleDarkReader() },
            onOpenFindInPage = { viewModel.openFindInPage() },
            onSaveAsPdf = { viewModel.saveActivePageAsPdf() },
            onToggleFirefoxUi = { enabled -> viewModel.setFirefoxUiEnabled(enabled) },
            onOpenSettings = { viewModel.openModal(ActiveModal.SETTINGS) },
        )
    }

    // Interactive WebExtension popup sheet (hosts GeckoView for uBlock Origin, etc.)
    val activeExtPopup = uiState.activeExtensionPopup
    if (activeExtPopup != null) {
        ExtensionPopupSheet(
            popup = activeExtPopup,
            onDismiss = { viewModel.closeExtensionPopup() },
            onOpenOptions = { optionsUrl -> viewModel.openExtensionOptions(optionsUrl) },
        )
    }

    // Incognito download destination choice dialog (Public Downloads vs Private session-only)
    val incognitoDownloadReq = pendingIncognitoDownload
    if (incognitoDownloadReq != null) {
        var rememberChoice by remember(incognitoDownloadReq) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingIncognitoDownload() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(text = stringResource(R.string.incognito_download_dialog_title))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            R.string.incognito_download_dialog_file,
                            incognitoDownloadReq.displayFileName,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                    Text(
                        text = stringResource(R.string.incognito_download_dialog_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { rememberChoice = !rememberChoice }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = rememberChoice,
                            onCheckedChange = { rememberChoice = it },
                        )
                        Text(
                            text = stringResource(R.string.incognito_download_dialog_remember),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.resolvePendingIncognitoDownload(
                                savePrivately = false,
                                rememberChoice = rememberChoice,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("incognito_download_public_btn"),
                    ) {
                        Text(text = stringResource(R.string.incognito_download_dialog_public))
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.resolvePendingIncognitoDownload(
                                savePrivately = true,
                                rememberChoice = rememberChoice,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("incognito_download_private_btn"),
                    ) {
                        Text(text = stringResource(R.string.incognito_download_dialog_private))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingIncognitoDownload() }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            },
        )
    }

    // Startup local crash report dialog (Share report / Dismiss -> deletes saved crash logs)
    val crashReport = pendingCrashReport
    if (!crashReport.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissCrashReport() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(text = stringResource(R.string.crash_dialog_title)) },
            text = { Text(text = stringResource(R.string.crash_dialog_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.crash_dialog_title))
                            putExtra(Intent.EXTRA_TEXT, crashReport)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(shareIntent, context.getString(R.string.crash_dialog_share)),
                            )
                        }
                        viewModel.dismissCrashReport()
                    },
                ) {
                    Text(text = stringResource(R.string.crash_dialog_share))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissCrashReport() }) {
                    Text(
                        text = stringResource(R.string.crash_dialog_dismiss),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    // WebExtension install, update, and optional permission approval dialog
    val extensionPrompt = uiState.pendingExtensionPrompt
    if (extensionPrompt != null) {
        ExtensionPromptDialog(
            prompt = extensionPrompt,
            onRespond = { allow -> viewModel.respondToExtensionPrompt(allow) },
        )
    }

    // Encrypted password save/update prompt (never triggered in Incognito or when saving is off)
    val loginSave = pendingLoginSave
    if (loginSave != null) {
        LoginSaveBottomSheet(
            request = loginSave,
            onSave = { username, password -> viewModel.confirmLoginSave(username, password) },
            onDismiss = { viewModel.dismissLoginSave() },
        )
    }

    // Biometric/device-credential gated password autofill picker
    val loginSelect = pendingLoginSelect
    if (loginSelect != null) {
        LoginAutofillSheet(
            request = loginSelect,
            onSelectOption = { option ->
                val host = OmniboxInputParser.extractDisplayHost(option.value.origin)
                    .ifBlank { option.value.origin }
                BiometricAuthHelper.authenticateForAutofill(
                    activity = activity as? FragmentActivity,
                    title = context.getString(R.string.password_biometric_title),
                    subtitle = context.getString(R.string.password_biometric_subtitle, host),
                    onAuthenticated = { viewModel.confirmLoginSelect(option) },
                    onDenied = { reason ->
                        when (reason) {
                            // Keep user-initiated cancellation silent so dismissing the prompt feels natural.
                            BiometricAuthDenyReason.USER_CANCELED -> Unit
                            BiometricAuthDenyReason.NOT_ENROLLED -> viewModel.emitMessage(
                                context.getString(R.string.snackbar_password_auth_not_enrolled),
                            )
                            BiometricAuthDenyReason.NO_HARDWARE,
                            BiometricAuthDenyReason.ERROR -> viewModel.emitMessage(
                                context.getString(R.string.snackbar_password_auth_failed),
                            )
                        }
                    },
                )
            },
            onDismiss = { viewModel.dismissLoginSelect() },
        )
    }

    if (showExportBackupDialog) {
        ExportBackupPassphraseDialog(
            savedLoginsCount = uiState.savedLogins.size,
            onDismiss = {
                showExportBackupDialog = false
                pendingExportPassphrase = null
            },
            onConfirm = { passphrase, includePasswords ->
                val launchExport = {
                    showExportBackupDialog = false
                    pendingExportPassphrase = passphrase
                    pendingExportIncludePasswords = includePasswords
                    val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                        .format(java.util.Date())
                    encryptedBackupExportLauncher.launch("zaswix-backup-$stamp.zsbk")
                }
                if (includePasswords) {
                    BiometricAuthHelper.authenticateForAutofill(
                        activity = activity as? FragmentActivity,
                        title = context.getString(R.string.password_biometric_title),
                        subtitle = context.getString(R.string.password_biometric_vault_subtitle),
                        onAuthenticated = launchExport,
                        onDenied = { reason ->
                            when (reason) {
                                BiometricAuthDenyReason.USER_CANCELED -> Unit
                                BiometricAuthDenyReason.NOT_ENROLLED -> viewModel.emitMessage(
                                    context.getString(R.string.snackbar_password_auth_not_enrolled),
                                )
                                BiometricAuthDenyReason.NO_HARDWARE,
                                BiometricAuthDenyReason.ERROR -> viewModel.emitMessage(
                                    context.getString(R.string.snackbar_password_auth_failed),
                                )
                            }
                        },
                    )
                } else {
                    launchExport()
                }
            },
        )
    }

    val importUri = pendingImportBackupUri
    if (importUri != null) {
        ImportBackupPassphraseDialog(
            onDismiss = { pendingImportBackupUri = null },
            onConfirm = { passphrase ->
                pendingImportBackupUri = null
                viewModel.importEncryptedBackup(importUri, passphrase)
            },
        )
    }
}

@Composable
private fun ActiveDownloadProgressBanner(
    record: DownloadRecord,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val progressLabel = remember(
        record.bytesDownloaded,
        record.totalBytes,
        record.progressPercent,
        record.speedLabel,
        record.etaSeconds,
        record.downloadStage,
    ) {
        val parts = mutableListOf<String>()
        if (record.downloadStage.isNotBlank()) {
            parts.add(record.downloadStage)
        }
        if (record.progressPercent in 0..100) {
            parts.add("${record.progressPercent}%")
        }
        when {
            record.bytesDownloaded > 0L && record.totalBytes > 0L -> {
                parts.add(
                    "${Formatter.formatShortFileSize(context, record.bytesDownloaded)} / " +
                        Formatter.formatShortFileSize(context, record.totalBytes),
                )
            }
            record.bytesDownloaded > 0L -> {
                parts.add(Formatter.formatShortFileSize(context, record.bytesDownloaded))
            }
        }
        if (record.speedLabel.isNotBlank()) {
            parts.add(record.speedLabel)
        }
        if (record.etaSeconds > 0L) {
            val mins = record.etaSeconds / 60L
            val secs = record.etaSeconds % 60L
            val etaStr = if (mins > 0L) "${mins}m ${secs}s" else "${secs}s"
            parts.add("ETA $etaStr")
        }
        if (parts.isEmpty()) context.getString(R.string.downloads_status_running) else parts.joinToString(" • ")
    }

    val prefixTag = if (record.isPrivate) "${stringResource(R.string.downloads_private_badge)}  |  " else ""
    val fraction = when {
        record.totalBytes > 0L -> (record.bytesDownloaded.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
        record.progressPercent in 0..100 -> (record.progressPercent / 100f).coerceIn(0f, 1f)
        else -> null
    }

    Surface(
        onClick = onOpenDownloads,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(
                if (record.isPrivate) "private_download_progress_banner" else "active_download_progress_banner",
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (record.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Download,
                    contentDescription = if (record.isPrivate) stringResource(R.string.cd_incognito_active) else null,
                    tint = if (record.isPrivate) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.fileName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$prefixTag$progressLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (fraction != null) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun copyTextToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
}

private fun shareUrl(context: Context, title: String, url: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(shareIntent, null))
}
