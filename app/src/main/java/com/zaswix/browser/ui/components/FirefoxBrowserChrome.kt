package com.zaswix.browser.ui.components

import android.text.format.Formatter
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaswix.browser.R
import com.zaswix.browser.data.BookmarkItem
import com.zaswix.browser.data.DownloadRecord
import com.zaswix.browser.data.DownloadStatus
import com.zaswix.browser.engine.BrowserTab
import com.zaswix.browser.engine.OmniboxSuggestion
import com.zaswix.browser.engine.SuggestionKind
import com.zaswix.browser.model.OmniboxInputParser
import com.zaswix.browser.mozilla.DownloadExtraMetadata
import com.zaswix.browser.mozilla.MozillaComponentsCore
import kotlinx.coroutines.flow.map
import mozilla.components.browser.menu2.BrowserMenuController
import mozilla.components.browser.state.state.content.DownloadState
import mozilla.components.browser.toolbar.BrowserToolbar
import mozilla.components.browser.toolbar.display.DisplayToolbar
import mozilla.components.concept.menu.candidate.CompoundMenuCandidate
import mozilla.components.concept.menu.candidate.ContainerStyle
import mozilla.components.concept.menu.candidate.DrawableMenuIcon
import mozilla.components.concept.menu.candidate.MenuCandidate
import mozilla.components.concept.menu.candidate.RowMenuCandidate
import mozilla.components.concept.menu.candidate.SmallMenuCandidate
import mozilla.components.concept.menu.candidate.TextMenuCandidate
import mozilla.components.concept.toolbar.Toolbar
import mozilla.components.feature.tabs.toolbar.TabCounterToolbarButton
import mozilla.components.feature.toolbar.ToolbarAutocompleteFeature
import mozilla.components.lib.state.ext.flow
import mozilla.components.ui.icons.R as mozacIconsR

private val FirefoxBgDark = Color(0xFF1C1B22)
private val FirefoxCardDark = Color(0xFF2B2A33)
private val FirefoxAccentOrange = Color(0xFFFF984F)
private val FirefoxAccentViolet = Color(0xFF8B6BFF)

/**
 * Firefox UI Toolbar powered by Mozilla Android Components ([BrowserToolbar],
 * [BrowserMenuController], [TabCounterToolbarButton], and [ToolbarAutocompleteFeature]).
 */
@Composable
fun FirefoxToolbarBar(
    mozillaCore: MozillaComponentsCore,
    activeTab: BrowserTab?,
    isDarkReaderEnabled: Boolean,
    isBookmarked: Boolean,
    extensionCount: Int,
    suggestions: List<OmniboxSuggestion>,
    isEditingUrl: Boolean,
    editTriggerToken: Int,
    onEditingUrlChanged: (Boolean) -> Unit,
    onQueryChanged: (String) -> Unit,
    onSelectSuggestion: (OmniboxSuggestion) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleDarkReader: () -> Unit,
    onToggleReadingMode: () -> Unit,
    onSaveAsPdf: () -> Unit,
    onShareUrl: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTabs: () -> Unit,
    onToggleFirefoxUi: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val themedContext = remember(context) {
        ContextThemeWrapper(context, R.style.Theme_ZaswixFirefoxToolbar)
    }

    val menuController = remember(themedContext) { BrowserMenuController() }
    val toolbarRef = remember { mutableStateOf<BrowserToolbar?>(null) }

    val activeUrl = activeTab?.url.orEmpty()
    val hasActivePage = activeTab != null && !activeTab.isBlank
    val isPrivate = activeTab?.isPrivate == true

    // Keep Mozilla BrowserMenuController candidates synchronized with active tab state.
    LaunchedEffect(
        activeTab?.id,
        activeTab?.isLoading,
        activeTab?.canGoBack,
        activeTab?.canGoForward,
        activeTab?.isDesktopMode,
        activeTab?.isReadingMode,
        isDarkReaderEnabled,
        isBookmarked,
        extensionCount,
    ) {
        val tint = ContextCompat.getColor(themedContext, R.color.firefox_icons)
        val rowActions = RowMenuCandidate(
            listOf(
                SmallMenuCandidate(
                    contentDescription = context.getString(R.string.cd_back),
                    icon = DrawableMenuIcon(themedContext, mozacIconsR.drawable.mozac_ic_back_24, tint = tint),
                    containerStyle = ContainerStyle(isEnabled = activeTab?.canGoBack == true),
                    onClick = onBack,
                ),
                SmallMenuCandidate(
                    contentDescription = context.getString(R.string.cd_forward),
                    icon = DrawableMenuIcon(themedContext, mozacIconsR.drawable.mozac_ic_forward_24, tint = tint),
                    containerStyle = ContainerStyle(isEnabled = activeTab?.canGoForward == true),
                    onClick = onForward,
                ),
                SmallMenuCandidate(
                    contentDescription = context.getString(
                        if (activeTab?.isLoading == true) R.string.tools_stop else R.string.tools_reload,
                    ),
                    icon = DrawableMenuIcon(
                        themedContext,
                        if (activeTab?.isLoading == true) {
                            mozacIconsR.drawable.mozac_ic_cross_24
                        } else {
                            mozacIconsR.drawable.mozac_ic_arrow_clockwise_24
                        },
                        tint = tint,
                    ),
                    onClick = onReloadOrStop,
                ),
            ),
        )

        val candidates: List<MenuCandidate> = buildList {
            add(rowActions)
            add(TextMenuCandidate(text = context.getString(R.string.tools_new_tab), onClick = onNewTab))
            add(TextMenuCandidate(text = context.getString(R.string.firefox_home_private_action), onClick = onNewIncognitoTab))
            add(TextMenuCandidate(text = context.getString(R.string.tools_bookmarks), onClick = onOpenBookmarks))
            add(TextMenuCandidate(text = context.getString(R.string.tools_history), onClick = onOpenHistory))
            add(TextMenuCandidate(text = context.getString(R.string.firefox_downloads_title), onClick = onOpenDownloads))
            add(
                TextMenuCandidate(
                    text = if (extensionCount > 0) {
                        "${context.getString(R.string.tools_extensions)} ($extensionCount)"
                    } else {
                        context.getString(R.string.tools_extensions)
                    },
                    onClick = onOpenExtensions,
                ),
            )
            if (hasActivePage) {
                add(
                    TextMenuCandidate(
                        text = if (isBookmarked) {
                            context.getString(R.string.cd_bookmark_star_saved)
                        } else {
                            context.getString(R.string.cd_bookmark_star_add)
                        },
                        onClick = onToggleBookmark,
                    ),
                )
                add(TextMenuCandidate(text = context.getString(R.string.tools_find_in_page), onClick = onOpenFindInPage))
                add(
                    CompoundMenuCandidate(
                        text = context.getString(R.string.tools_desktop_site),
                        isChecked = activeTab?.isDesktopMode == true,
                        end = CompoundMenuCandidate.ButtonType.SWITCH,
                    ) { _ ->
                        onToggleDesktopMode()
                    },
                )
                add(
                    CompoundMenuCandidate(
                        text = context.getString(R.string.tools_reading_mode),
                        isChecked = activeTab?.isReadingMode == true,
                        end = CompoundMenuCandidate.ButtonType.SWITCH,
                    ) { _ ->
                        onToggleReadingMode()
                    },
                )
                add(TextMenuCandidate(text = context.getString(R.string.tools_save_as_pdf), onClick = onSaveAsPdf))
                add(TextMenuCandidate(text = context.getString(R.string.tools_share_url), onClick = onShareUrl))
            }
            add(
                CompoundMenuCandidate(
                    text = context.getString(R.string.tools_dark_reader),
                    isChecked = isDarkReaderEnabled,
                    end = CompoundMenuCandidate.ButtonType.SWITCH,
                ) { _ ->
                    onToggleDarkReader()
                },
            )
            add(
                CompoundMenuCandidate(
                    text = context.getString(R.string.tools_firefox_ui_title),
                    isChecked = true,
                    end = CompoundMenuCandidate.ButtonType.SWITCH,
                ) { checked ->
                    onToggleFirefoxUi(checked)
                },
            )
            add(TextMenuCandidate(text = context.getString(R.string.tools_settings), onClick = onOpenSettings))
        }
        menuController.submitList(candidates)
    }

    // Trigger toolbar edit mode externally (e.g., from Start Page search bar or back press)
    LaunchedEffect(editTriggerToken) {
        if (editTriggerToken > 0) {
            toolbarRef.value?.editMode(Toolbar.CursorPlacement.ALL)
        }
    }

    LaunchedEffect(isEditingUrl) {
        if (!isEditingUrl) {
            toolbarRef.value?.displayMode()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isPrivate) Color(0xFF251A36) else FirefoxBgDark)
            .navigationBarsPadding(),
    ) {
        if (isEditingUrl && suggestions.isNotEmpty()) {
            Surface(
                color = FirefoxCardDark,
                border = BorderStroke(0.5.dp, Color(0xFF3E3D4A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .testTag("firefox_omnibox_suggestions"),
            ) {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(suggestions, key = { "${it.kind}_${it.actionValue}_${it.title}" }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    toolbarRef.value?.displayMode()
                                    onSelectSuggestion(item)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = when (item.kind) {
                                    SuggestionKind.WEB_SEARCH -> Icons.Rounded.Search
                                    SuggestionKind.HISTORY -> Icons.Rounded.History
                                    SuggestionKind.BOOKMARK -> Icons.Rounded.NorthWest
                                },
                                contentDescription = null,
                                tint = FirefoxAccentOrange,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitle = item.subtitle
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB3B2BF),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0xFF34333F), thickness = 0.5.dp)

        AndroidView(
            factory = {
                val toolbar = BrowserToolbar(themedContext).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (56 * themedContext.resources.displayMetrics.density).toInt(),
                    )
                    setBackgroundColor(
                        if (isPrivate) 0xFF251A36.toInt() else 0xFF1C1B22.toInt(),
                    )
                    display.indicators = listOf(
                        DisplayToolbar.Indicators.SECURITY,
                        DisplayToolbar.Indicators.TRACKING_PROTECTION,
                    )
                    display.displayIndicatorSeparator = true
                    display.menuController = menuController
                    display.hint = context.getString(R.string.firefox_toolbar_hint)
                    display.setUrlBackground(
                        AppCompatResources.getDrawable(themedContext, R.drawable.firefox_url_background),
                    )
                    edit.hint = context.getString(R.string.firefox_toolbar_hint)

                    ToolbarAutocompleteFeature(this).apply {
                        updateAutocompleteProviders(listOf(mozillaCore.shippedDomainsProvider))
                    }

                    addBrowserAction(
                        TabCounterToolbarButton(
                            lifecycleOwner = lifecycleOwner,
                            showTabs = onOpenTabs,
                            store = mozillaCore.store,
                        ),
                    )

                    setOnUrlCommitListener { query ->
                        onEditingUrlChanged(false)
                        onSubmitUrl(query)
                        true
                    }

                    setOnEditListener(
                        object : Toolbar.OnEditListener {
                            override fun onStartEditing() {
                                onEditingUrlChanged(true)
                                val editable = if (hasActivePage) activeUrl else ""
                                edit.updateUrl(editable, shouldAutoComplete = false)
                                onQueryChanged("")
                            }

                            override fun onCancelEditing(): Boolean {
                                onEditingUrlChanged(false)
                                return true
                            }

                            override fun onStopEditing() {
                                onEditingUrlChanged(false)
                            }

                            override fun onTextChanged(text: String) {
                                onQueryChanged(text)
                            }

                            override fun onInputCleared() {
                                onQueryChanged("")
                            }
                        },
                    )
                }
                toolbarRef.value = toolbar
                toolbar
            },
            update = { toolbar ->
                toolbar.setBackgroundColor(
                    if (isPrivate) 0xFF251A36.toInt() else 0xFF1C1B22.toInt(),
                )
                toolbar.private = isPrivate
                if (!isEditingUrl) {
                    toolbar.url = if (hasActivePage) activeUrl else ""
                }
                toolbar.siteInfo = if (activeTab?.isSecure == true) {
                    Toolbar.SiteInfo.SECURE
                } else {
                    Toolbar.SiteInfo.INSECURE
                }
                toolbar.siteTrackingProtection = Toolbar.SiteTrackingProtection.ON_NO_TRACKERS_BLOCKED
                toolbar.displayProgress(if (activeTab?.isLoading == true) activeTab.progress.coerceIn(1, 100) else 0)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("firefox_browser_toolbar"),
        )
    }
}

/**
 * Firefox UI home screen shown on blank tabs when Firefox UI Mode is enabled.
 */
@Composable
fun FirefoxStartPage(
    bookmarks: List<BookmarkItem>,
    isPrivateTab: Boolean,
    downloadCount: Int,
    onTapSearch: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenExtensions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isPrivateTab) {
                        listOf(Color(0xFF1D132B), Color(0xFF14111A))
                    } else {
                        listOf(Color(0xFF1C1B22), Color(0xFF14131A))
                    },
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = FirefoxAccentOrange.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, FirefoxAccentOrange.copy(alpha = 0.55f)),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPrivateTab) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                        contentDescription = null,
                        tint = if (isPrivateTab) FirefoxAccentViolet else FirefoxAccentOrange,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column {
                Text(
                    text = if (isPrivateTab) "Zaswix Private" else "Zaswix Firefox UI",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.firefox_home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB3B2BF),
                )
            }
        }

        // Firefox-style search prompt card
        Surface(
            onClick = onTapSearch,
            shape = RoundedCornerShape(14.dp),
            color = FirefoxCardDark,
            border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("firefox_home_search_card"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = FirefoxAccentOrange,
                )
                Text(
                    text = stringResource(R.string.firefox_toolbar_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFB3B2BF),
                )
            }
        }

        // Quick action chips (Private Tab, Firefox Download Manager, Extensions)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Surface(
                    onClick = onOpenDownloads,
                    shape = RoundedCornerShape(12.dp),
                    color = FirefoxCardDark,
                    border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Download, null, tint = FirefoxAccentOrange, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (downloadCount > 0) {
                                "${stringResource(R.string.firefox_home_downloads_action)} ($downloadCount)"
                            } else {
                                stringResource(R.string.firefox_home_downloads_action)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
            item {
                Surface(
                    onClick = onNewPrivateTab,
                    shape = RoundedCornerShape(12.dp),
                    color = FirefoxCardDark,
                    border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, null, tint = FirefoxAccentViolet, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.firefox_home_private_action),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
            item {
                Surface(
                    onClick = onOpenExtensions,
                    shape = RoundedCornerShape(12.dp),
                    color = FirefoxCardDark,
                    border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Extension, null, tint = Color(0xFF7BE0AD), modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.tools_extensions),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        val quickSites = remember(bookmarks) {
            if (bookmarks.isNotEmpty()) {
                bookmarks.take(8).map { it.title to it.url }
            } else {
                listOf(
                    "YouTube" to "https://m.youtube.com",
                    "DuckDuckGo" to "https://duckduckgo.com",
                    "Wikipedia" to "https://en.m.wikipedia.org",
                    "GitHub" to "https://github.com",
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.firefox_home_shortcuts).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFB3B2BF),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(quickSites, key = { it.second }) { (label, url) ->
                    Surface(
                        onClick = { onOpenUrl(url) },
                        shape = RoundedCornerShape(14.dp),
                        color = FirefoxCardDark,
                        border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
                        modifier = Modifier.size(width = 112.dp, height = 84.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = FirefoxAccentOrange,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = label.ifBlank { OmniboxInputParser.extractDisplayHost(url) },
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Firefox-style Tabs Tray sheet showing normal vs private tabs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirefoxTabsTraySheet(
    tabs: List<BrowserTab>,
    activeTabId: String?,
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onRequestShredData: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialPrivate = tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true
    var showPrivateSection by remember { mutableStateOf(initialPrivate) }

    val normalTabs = remember(tabs) { tabs.filterNot { it.isPrivate } }
    val privateTabs = remember(tabs) { tabs.filter { it.isPrivate } }
    val displayed = if (showPrivateSection) privateTabs else normalTabs

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FirefoxBgDark,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.firefox_tabs_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                IconButton(onClick = onRequestShredData) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.tabs_sheet_shred),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { showPrivateSection = false },
                    shape = RoundedCornerShape(10.dp),
                    color = if (!showPrivateSection) FirefoxAccentOrange.copy(alpha = 0.2f) else FirefoxCardDark,
                    border = BorderStroke(
                        1.dp,
                        if (!showPrivateSection) FirefoxAccentOrange else Color(0xFF3E3D4A),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.firefox_tabs_normal, normalTabs.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 14.dp),
                    )
                }
                Surface(
                    onClick = { showPrivateSection = true },
                    shape = RoundedCornerShape(10.dp),
                    color = if (showPrivateSection) FirefoxAccentViolet.copy(alpha = 0.25f) else FirefoxCardDark,
                    border = BorderStroke(
                        1.dp,
                        if (showPrivateSection) FirefoxAccentViolet else Color(0xFF3E3D4A),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.firefox_tabs_private, privateTabs.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 14.dp),
                    )
                }
            }

            if (displayed.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FirefoxCardDark,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (showPrivateSection) {
                            "No private tabs open"
                        } else {
                            "No open tabs"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB3B2BF),
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(displayed, key = { it.id }) { tab ->
                        val selected = tab.id == activeTabId
                        Surface(
                            onClick = { onSelectTab(tab.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = FirefoxCardDark,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) {
                                    if (tab.isPrivate) FirefoxAccentViolet else FirefoxAccentOrange
                                } else {
                                    Color(0xFF3E3D4A)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tab.title.ifBlank { stringResource(R.string.tab_new_title) },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (tab.isBlank) {
                                            "about:blank"
                                        } else {
                                            OmniboxInputParser.extractDisplayHost(tab.url).ifEmpty { tab.url }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFB3B2BF),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onCloseTab(tab.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_tab), tint = Color(0xFFB3B2BF))
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = if (showPrivateSection) onNewIncognitoTab else onNewTab,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showPrivateSection) FirefoxAccentViolet else FirefoxAccentOrange,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = stringResource(
                            if (showPrivateSection) R.string.tabs_sheet_new_incognito else R.string.tabs_sheet_new_tab,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Unified Firefox Download Manager backed by Mozilla [mozilla.components.browser.state.store.BrowserStore]
 * (`BrowserState.downloads`). Every browser download, HLS stream, and yt-dlp + FFmpeg
 * download appears here automatically with live progress and actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirefoxDownloadsSheet(
    mozillaCore: MozillaComponentsCore,
    downloads: List<DownloadRecord>,
    onDismiss: () -> Unit,
    onOpenDownload: (DownloadRecord) -> Unit,
    onShareDownload: (DownloadRecord) -> Unit,
    onPauseDownload: (DownloadRecord) -> Unit,
    onResumeDownload: (DownloadRecord) -> Unit,
    onCancelDownload: (DownloadRecord) -> Unit,
    onRetryDownload: (DownloadRecord) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearCompleted: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    val storeDownloads by remember(mozillaCore) {
        mozillaCore.store.flow().map { state ->
            state.downloads.values.sortedByDescending { it.createdTime }
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val extrasById by mozillaCore.downloadExtras.collectAsStateWithLifecycle()
    val recordsById = remember(downloads) { downloads.associateBy { it.id } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FirefoxBgDark,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.firefox_downloads_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.firefox_downloads_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB3B2BF),
                    )
                }
                if (storeDownloads.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearCompleted,
                        border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("downloads_clear_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.downloads_clear),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFD6D5E0),
                        )
                    }
                }
            }

            if (storeDownloads.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FirefoxCardDark,
                    border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Download, null, tint = FirefoxAccentOrange, modifier = Modifier.size(30.dp))
                        Text(
                            text = stringResource(R.string.downloads_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB3B2BF),
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .testTag("downloads_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items = storeDownloads, key = { it.id }) { state ->
                        val extra = extrasById[state.id] ?: DownloadExtraMetadata()
                        val record = recordsById[state.id] ?: DownloadRecord(
                            id = state.id,
                            fileName = state.fileName ?: "download",
                            url = state.url,
                            mimeType = state.contentType ?: "application/octet-stream",
                            contentUri = extra.contentUri,
                            tempFilePath = extra.tempFilePath,
                            bytesDownloaded = state.currentBytesCopied,
                            totalBytes = state.contentLength ?: -1L,
                            status = when (state.status) {
                                DownloadState.Status.DOWNLOADING, DownloadState.Status.INITIATED -> DownloadStatus.DOWNLOADING
                                DownloadState.Status.PAUSED -> DownloadStatus.PAUSED
                                DownloadState.Status.COMPLETED -> DownloadStatus.COMPLETED
                                DownloadState.Status.FAILED -> DownloadStatus.FAILED
                                DownloadState.Status.CANCELLED -> DownloadStatus.CANCELLED
                            },
                            isPrivate = state.private,
                            streamType = extra.streamType,
                            progressPercent = extra.progressPercent,
                            errorMessage = extra.errorMessage,
                        )
                        FirefoxDownloadItemCard(
                            state = state,
                            extra = extra,
                            context = context,
                            onOpen = { onOpenDownload(record) },
                            onShare = { onShareDownload(record) },
                            onPause = { onPauseDownload(record) },
                            onResume = { onResumeDownload(record) },
                            onCancel = { onCancelDownload(record) },
                            onRetry = { onRetryDownload(record) },
                            onRemove = { onRemoveDownload(state.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FirefoxDownloadItemCard(
    state: DownloadState,
    extra: DownloadExtraMetadata,
    context: android.content.Context,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val totalBytes = state.contentLength ?: -1L
    val sizeText = when {
        (state.status == DownloadState.Status.DOWNLOADING || state.status == DownloadState.Status.PAUSED) &&
            state.currentBytesCopied > 0L && totalBytes > 0L ->
            "${Formatter.formatShortFileSize(context, state.currentBytesCopied)} / ${Formatter.formatShortFileSize(context, totalBytes)}"
        extra.progressPercent in 0..100 &&
            (state.status == DownloadState.Status.DOWNLOADING || state.status == DownloadState.Status.PAUSED) -> {
            val bytesStr = if (state.currentBytesCopied > 0L) {
                " (${Formatter.formatShortFileSize(context, state.currentBytesCopied)})"
            } else {
                ""
            }
            "${extra.progressPercent}%$bytesStr"
        }
        state.currentBytesCopied > 0L -> Formatter.formatShortFileSize(context, state.currentBytesCopied)
        totalBytes > 0L -> Formatter.formatShortFileSize(context, totalBytes)
        else -> ""
    }

    val engineTag = when (extra.streamType) {
        "ytdlp" -> "yt-dlp + FFmpeg"
        "hls" -> "HLS"
        else -> null
    }

    Surface(
        onClick = { if (state.status == DownloadState.Status.COMPLETED) onOpen() },
        shape = RoundedCornerShape(12.dp),
        color = FirefoxCardDark,
        border = BorderStroke(1.dp, Color(0xFF3E3D4A)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_item_${state.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = FirefoxAccentOrange,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = state.fileName ?: state.url,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val badgeColor = when (state.status) {
                            DownloadState.Status.COMPLETED -> Color(0xFF7BE0AD)
                            DownloadState.Status.FAILED, DownloadState.Status.CANCELLED -> MaterialTheme.colorScheme.error
                            else -> FirefoxAccentOrange
                        }
                        Text(
                            text = state.status.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                        )
                        if (engineTag != null) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = FirefoxAccentOrange.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = engineTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FirefoxAccentOrange,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (sizeText.isNotEmpty()) {
                            Text(
                                text = sizeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB3B2BF),
                            )
                        }
                    }
                }
            }

            if (state.status == DownloadState.Status.DOWNLOADING || state.status == DownloadState.Status.PAUSED) {
                val fraction = when {
                    totalBytes > 0L -> (state.currentBytesCopied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                    extra.progressPercent in 0..100 -> (extra.progressPercent / 100f).coerceIn(0f, 1f)
                    else -> null
                }
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = FirefoxAccentOrange,
                        trackColor = Color(0xFF3E3D4A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                    )
                } else if (state.status == DownloadState.Status.DOWNLOADING) {
                    LinearProgressIndicator(
                        color = FirefoxAccentOrange,
                        trackColor = Color(0xFF3E3D4A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                    )
                }
            }

            if (extra.errorMessage.isNotBlank() && state.status != DownloadState.Status.COMPLETED) {
                Text(
                    text = extra.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (state.status) {
                    DownloadState.Status.DOWNLOADING, DownloadState.Status.INITIATED -> {
                        if (!state.private) {
                            IconButton(onClick = onPause) {
                                Icon(Icons.Rounded.Pause, stringResource(R.string.cd_pause_download), tint = Color.White)
                            }
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_cancel_download), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    DownloadState.Status.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Rounded.PlayArrow, stringResource(R.string.cd_resume_download), tint = FirefoxAccentOrange)
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_cancel_download), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    DownloadState.Status.FAILED, DownloadState.Status.CANCELLED -> {
                        IconButton(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, stringResource(R.string.cd_retry_download), tint = FirefoxAccentOrange)
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.cd_delete_download), tint = Color(0xFFB3B2BF))
                        }
                    }
                    DownloadState.Status.COMPLETED -> {
                        IconButton(onClick = onOpen) {
                            Icon(Icons.Rounded.OpenInNew, stringResource(R.string.cd_open_download), tint = Color.White)
                        }
                        if (!state.private) {
                            IconButton(onClick = onShare) {
                                Icon(Icons.Rounded.Share, stringResource(R.string.cd_share_download), tint = Color.White)
                            }
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.cd_delete_download), tint = Color(0xFFB3B2BF))
                        }
                    }
                }
            }
        }
    }
}
