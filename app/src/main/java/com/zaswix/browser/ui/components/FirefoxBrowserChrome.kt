package com.zaswix.browser.ui.components

import android.view.ContextThemeWrapper
import android.view.ViewGroup
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zaswix.browser.R
import com.zaswix.browser.data.BookmarkItem
import com.zaswix.browser.data.HomepageShortcut
import com.zaswix.browser.data.PrivacyPreferences
import com.zaswix.browser.engine.BrowserTab
import com.zaswix.browser.engine.OmniboxSuggestion
import com.zaswix.browser.engine.SuggestionKind
import com.zaswix.browser.model.OmniboxInputParser
import com.zaswix.browser.model.SearchEngine
import com.zaswix.browser.mozilla.MozillaComponentsCore
import mozilla.components.browser.toolbar.BrowserToolbar
import mozilla.components.browser.toolbar.display.DisplayToolbar
import mozilla.components.concept.toolbar.Toolbar
import mozilla.components.feature.tabs.toolbar.TabCounterToolbarButton
import mozilla.components.feature.toolbar.ToolbarAutocompleteFeature
import mozilla.components.ui.icons.R as mozacIconsR

private data class StartShortcutTile(
    val id: String,
    val title: String,
    val url: String,
    val isPinned: Boolean,
)

/**
 * Firefox UI Toolbar powered by Mozilla Android Components ([BrowserToolbar],
 * [TabCounterToolbarButton], and [ToolbarAutocompleteFeature]), with the 3-dot action
 * opening [FenixMenuBottomSheet].
 */
@Composable
fun FirefoxToolbarBar(
    mozillaCore: MozillaComponentsCore,
    activeTab: BrowserTab?,
    suggestions: List<OmniboxSuggestion>,
    isEditingUrl: Boolean,
    editTriggerToken: Int,
    onEditingUrlChanged: (Boolean) -> Unit,
    onQueryChanged: (String) -> Unit,
    onSelectSuggestion: (OmniboxSuggestion) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onOpenTabs: () -> Unit,
    onOpenFenixMenu: () -> Unit,
    modifier: Modifier = Modifier,
    isTopToolbar: Boolean = true,
    showInlineSuggestions: Boolean = true,
    insertedSuggestion: Pair<Int, String>? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val themedContext = remember(context) {
        ContextThemeWrapper(context, R.style.Theme_ZaswixFirefoxToolbar)
    }

    val toolbarRef = remember { mutableStateOf<BrowserToolbar?>(null) }

    val activeUrl = activeTab?.url.orEmpty()
    val hasActivePage = activeTab != null && !activeTab.isBlank
    val isPrivate = activeTab?.isPrivate == true
    val isLoading = activeTab != null && !activeTab.isBlank && activeTab.isLoading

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

    LaunchedEffect(insertedSuggestion?.first) {
        val text = insertedSuggestion?.second ?: return@LaunchedEffect
        toolbarRef.value?.edit?.updateUrl(text, shouldAutoComplete = false)
        onQueryChanged(text)
    }

    val suggestionsBlock: @Composable () -> Unit = {
        if (showInlineSuggestions && isEditingUrl && suggestions.isNotEmpty()) {
            FirefoxOmniboxSuggestionsCard(
                suggestions = suggestions,
                onSelectSuggestion = { item ->
                    toolbarRef.value?.displayMode()
                    onSelectSuggestion(item)
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isPrivate) Color(0xFF251A36) else FenixBgDark),
    ) {
        if (!isTopToolbar) {
            suggestionsBlock()
            BrowserPageProgressBar(
                isLoading = isLoading,
                progress = activeTab?.progress ?: 0,
                isFirefoxUi = true,
            )
            HorizontalDivider(color = Color(0xFF34333F), thickness = 0.5.dp)
        }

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

                    AppCompatResources.getDrawable(
                        themedContext,
                        mozacIconsR.drawable.mozac_ic_app_menu_24,
                    )?.let { menuDrawable ->
                        addBrowserAction(
                            BrowserToolbar.Button(
                                imageDrawable = menuDrawable,
                                contentDescription = context.getString(R.string.cd_tools_menu),
                                iconTintColorResource = R.color.firefox_icons,
                                listener = onOpenFenixMenu,
                            ),
                        )
                    }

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
                if (isEditingUrl) {
                    toolbar.post { toolbar.editMode(Toolbar.CursorPlacement.ALL) }
                }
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
                toolbar.displayProgress(0)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("firefox_browser_toolbar"),
        )

        if (isTopToolbar) {
            HorizontalDivider(color = Color(0xFF34333F), thickness = 0.5.dp)
            BrowserPageProgressBar(
                isLoading = isLoading,
                progress = activeTab?.progress ?: 0,
                isFirefoxUi = true,
            )
            suggestionsBlock()
        }
    }
}

@Composable
internal fun FirefoxOmniboxSuggestionsCard(
    suggestions: List<OmniboxSuggestion>,
    onSelectSuggestion: (OmniboxSuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = FenixSurfaceDark,
        border = BorderStroke(0.5.dp, FenixBorderDark),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .testTag("firefox_omnibox_suggestions"),
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(suggestions, key = { "${it.kind}_${it.actionValue}_${it.title}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSuggestion(item) }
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
                        tint = FenixAccentOrange,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FenixTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = item.subtitle
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = FenixTextSecondary,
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
 * Fenix-style Home Screen matching Firefox Android:
 * Top search pill bar with Search Engine selector, Tab counter & 3-Dot menu; Private Mode mask toggle;
 * Brand header; 5-column circular shortcuts grid with real favicons; "Show all"; "You're protected" pill;
 * and bottom-left decorative fox artwork.
 */
@Composable
fun FirefoxStartPage(
    mozillaCore: MozillaComponentsCore,
    preferences: PrivacyPreferences,
    bookmarks: List<BookmarkItem>,
    tabCount: Int,
    isPrivateTab: Boolean,
    onTapSearch: () -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onOpenUrl: (String) -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEngineMenu by remember { mutableStateOf(false) }
    var showAllShortcuts by remember { mutableStateOf(false) }

    val allShortcuts = remember(preferences.homepageShortcuts, bookmarks) {
        buildMergedShortcuts(preferences.homepageShortcuts, bookmarks)
    }
    val visibleShortcuts = remember(allShortcuts, showAllShortcuts) {
        if (showAllShortcuts || allShortcuts.size <= 10) {
            allShortcuts
        } else {
            allShortcuts.take(10)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isPrivateTab) {
                        listOf(Color(0xFF1E132D), Color(0xFF14111A))
                    } else {
                        listOf(FenixBgDark, Color(0xFF16151B))
                    },
                ),
            ),
    ) {
        // Decorative bottom-left fox illustration behind scrollable content
        if (!isPrivateTab) {
            FenixHomeBottomIllustration(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 14.dp)
                    .size(168.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Fenix Search Pill Bar + Tab Counter + 3-Dot Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = onTapSearch,
                    shape = RoundedCornerShape(26.dp),
                    color = if (isPrivateTab) Color(0xFF2B1E3E) else FenixSurfaceDark,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("firefox_home_search_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 6.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box {
                            Surface(
                                onClick = { showEngineMenu = true },
                                shape = RoundedCornerShape(20.dp),
                                color = FenixBgDark,
                                modifier = Modifier.height(36.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    SearchEngineBadge(engine = preferences.searchEngine)
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = FenixTextSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showEngineMenu,
                                onDismissRequest = { showEngineMenu = false },
                            ) {
                                SearchEngine.entries.forEach { engine ->
                                    DropdownMenuItem(
                                        text = { Text(engine.displayName) },
                                        onClick = {
                                            showEngineMenu = false
                                            onSelectSearchEngine(engine)
                                        },
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.fenix_search_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            fontStyle = FontStyle.Italic,
                            color = FenixTextSecondary,
                            modifier = Modifier.weight(1f),
                        )

                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = FenixTextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onOpenTabs,
                    modifier = Modifier.testTag("firefox_home_tab_counter"),
                ) {
                    FenixTabCountBadge(count = tabCount)
                }

                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("firefox_home_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_tools_menu),
                        tint = FenixTextPrimary,
                    )
                }
            }

            // Right-aligned Private Browsing Mask Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, end = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Surface(
                    onClick = onNewPrivateTab,
                    shape = CircleShape,
                    color = if (isPrivateTab) FenixAccentViolet.copy(alpha = 0.25f) else Color.Transparent,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = stringResource(R.string.fenix_private_mode_toggle),
                            tint = if (isPrivateTab) FenixAccentVioletSoft else FenixTextPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Centered Brand Emblem + Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FenixFoxEmblem(isPrivate = isPrivateTab, modifier = Modifier.size(34.dp))
                Text(
                    text = if (isPrivateTab) {
                        "${stringResource(R.string.app_name)} Private"
                    } else {
                        stringResource(R.string.app_name)
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = FenixTextPrimary,
                )
            }

            Spacer(Modifier.height(22.dp))

            // 5-Column Circular Shortcuts Grid with Real Favicons
            if (preferences.homepageShortcutsEnabled && visibleShortcuts.isNotEmpty()) {
                val rows = remember(visibleShortcuts) { visibleShortcuts.chunked(5) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowItems.forEach { shortcut ->
                                FenixShortcutItem(
                                    mozillaCore = mozillaCore,
                                    shortcut = shortcut,
                                    isPrivate = isPrivateTab,
                                    onClick = { onOpenUrl(shortcut.url) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(5 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (allShortcuts.size > 10) {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showAllShortcuts = !showAllShortcuts }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (showAllShortcuts) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = FenixTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(
                                if (showAllShortcuts) R.string.fenix_show_less else R.string.fenix_show_all,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontStyle = FontStyle.Italic,
                            color = FenixTextPrimary,
                        )
                    }
                }
            }

            if (preferences.homepageProtectionBadgeEnabled) {
                Spacer(Modifier.height(20.dp))
                FenixProtectedPill()
            }

            Spacer(Modifier.height(140.dp))
        }
    }
}

@Composable
private fun FenixShortcutItem(
    mozillaCore: MozillaComponentsCore,
    shortcut: StartShortcutTile,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = shortcut.title.ifBlank { OmniboxInputParser.extractDisplayHost(shortcut.url) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Surface(
                shape = CircleShape,
                color = if (isPrivate) Color(0xFF2E2242) else FenixSurfaceDark,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SiteFavicon(
                        mozillaCore = mozillaCore,
                        url = shortcut.url,
                        label = label,
                        isPrivate = isPrivate,
                        size = 30.dp,
                        cornerRadius = 8.dp,
                    )
                }
            }
            if (shortcut.isPinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(FenixTextPrimary),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontStyle = FontStyle.Italic,
            color = FenixTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun SearchEngineBadge(engine: SearchEngine) {
    val (letter, color) = when (engine) {
        SearchEngine.GOOGLE -> "G" to Color(0xFF4285F4)
        SearchEngine.DUCKDUCKGO -> "D" to Color(0xFFDE5833)
        SearchEngine.BRAVE -> "B" to Color(0xFFFB542B)
        SearchEngine.STARTPAGE -> "S" to Color(0xFF6573FF)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f)),
    ) {
        Text(
            text = letter,
            color = color,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
        )
    }
}

private fun buildMergedShortcuts(
    pinned: List<HomepageShortcut>,
    bookmarks: List<BookmarkItem>,
): List<StartShortcutTile> {
    val seenUrls = HashSet<String>()
    return buildList {
        pinned.forEach { item ->
            val key = item.url.trim().lowercase()
            if (seenUrls.add(key)) {
                add(StartShortcutTile(id = item.id, title = item.title, url = item.url, isPinned = true))
            }
        }
        bookmarks.forEach { bm ->
            val key = bm.url.trim().lowercase()
            if (seenUrls.add(key)) {
                add(StartShortcutTile(id = "bm_${bm.id}", title = bm.title, url = bm.url, isPinned = false))
            }
        }
    }
}
