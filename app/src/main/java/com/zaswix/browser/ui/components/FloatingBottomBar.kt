package com.zaswix.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zaswix.browser.R
import com.zaswix.browser.engine.BrowserTab
import com.zaswix.browser.engine.OmniboxSuggestion
import com.zaswix.browser.engine.SuggestionKind
import com.zaswix.browser.model.OmniboxInputParser

/**
 * High-contrast, unclipped edge-to-edge loading progress bar shared by both Zaswix UI and Firefox UI.
 * Displays an animated shimmer sweep while connecting (low progress) and smooth determinate progress
 * up to 100%, ensuring loading feedback is always clearly visible on dark toolbars.
 */
@Composable
fun BrowserPageProgressBar(
    isLoading: Boolean,
    progress: Int,
    isFirefoxUi: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val showBar = isLoading
    val targetFraction = (progress.coerceIn(0, 100) / 100f).coerceIn(0.08f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = if (showBar) targetFraction else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "page_load_fraction",
    )

    val trackColor = if (isFirefoxUi) Color(0xFF2E2D38) else Color(0xFF23232A)
    val fillColors = if (isFirefoxUi) {
        listOf(Color(0xFF9059FF), Color(0xFFFF984F))
    } else {
        listOf(Color(0xFF38BDF8), Color(0xFFE0F2FE))
    }

    AnimatedVisibility(
        visible = showBar,
        enter = fadeIn(animationSpec = tween(100)),
        exit = fadeOut(animationSpec = tween(220)),
    ) {
        val shimmerTransition = rememberInfiniteTransition(label = "page_load_shimmer")
        val shimmerPhase by shimmerTransition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "page_load_shimmer_phase",
        )
        Canvas(
            modifier = modifier
                .fillMaxWidth()
                .height(3.5.dp)
                .testTag("page_load_progress"),
        ) {
            drawRect(color = trackColor)
            val fillWidth = (size.width * animatedFraction).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = fillColors,
                        startX = 0f,
                        endX = fillWidth.coerceAtLeast(1f),
                    ),
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, size.height),
                )
            }
            if (progress <= 25) {
                val pulseWidth = size.width * 0.28f
                val pulseStart = size.width * shimmerPhase - pulseWidth / 2f
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                        startX = pulseStart,
                        endX = pulseStart + pulseWidth,
                    ),
                    topLeft = Offset(pulseStart.coerceIn(0f, size.width), 0f),
                    size = Size(
                        width = pulseWidth.coerceAtMost(
                            (size.width - pulseStart.coerceAtLeast(0f)).coerceAtLeast(0f),
                        ),
                        height = size.height,
                    ),
                )
            }
        }
    }
}

@Composable
fun FloatingBottomBar(
    activeTab: BrowserTab?,
    tabCount: Int,
    extensionCount: Int,
    isBookmarked: Boolean,
    isEditingUrl: Boolean,
    suggestions: List<OmniboxSuggestion>,
    onEditingUrlChanged: (Boolean) -> Unit,
    onQueryChanged: (String) -> Unit,
    onSelectSuggestion: (OmniboxSuggestion) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onSubmitUrl: (String) -> Unit,
    onOpenSiteSettings: () -> Unit,
    onToggleReadingMode: () -> Unit = {},
    onToggleBookmark: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenTools: () -> Unit,
    modifier: Modifier = Modifier,
    isTopToolbar: Boolean = true,
    showInlineSuggestions: Boolean = true,
    insertedSuggestion: Pair<Int, String>? = null,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val currentUrl = activeTab?.url.orEmpty()
    val displayHost = remember(currentUrl) { OmniboxInputParser.extractDisplayHost(currentUrl) }
    val isPrivate = activeTab?.isPrivate == true
    val isLoading = activeTab != null && !activeTab.isBlank && activeTab.isLoading

    var urlFieldValue by remember { mutableStateOf(TextFieldValue("")) }

    // Key strictly on isEditingUrl (not currentUrl) so background URL updates mid-typing never
    // reset urlFieldValue or clear active search suggestions.
    LaunchedEffect(isEditingUrl) {
        if (isEditingUrl) {
            val editableText = if (activeTab == null || activeTab.isBlank) "" else currentUrl
            urlFieldValue = TextFieldValue(
                text = editableText,
                selection = TextRange(0, editableText.length),
            )
            onQueryChanged("")
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            onQueryChanged("")
            keyboardController?.hide()
        }
    }

    LaunchedEffect(insertedSuggestion?.first) {
        val text = insertedSuggestion?.second ?: return@LaunchedEffect
        urlFieldValue = TextFieldValue(
            text = text,
            selection = TextRange(text.length),
        )
        onQueryChanged(text)
    }

    val toolbarCard: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("floating_bottom_bar"),
                shape = MaterialTheme.shapes.extraLarge,
                color = if (isPrivate) {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(
                    width = if (isPrivate) 1.5.dp else 1.dp,
                    color = if (isPrivate) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            ) {
                if (isEditingUrl) {
                    OmniboxEditingRow(
                        value = urlFieldValue,
                        isPrivate = isPrivate,
                        onValueChange = { nextValue ->
                            val textChanged = nextValue.text != urlFieldValue.text
                            urlFieldValue = nextValue
                            if (textChanged) {
                                onQueryChanged(nextValue.text)
                            }
                        },
                        focusRequester = focusRequester,
                        onSubmit = {
                            val submitted = urlFieldValue.text.trim()
                            onEditingUrlChanged(false)
                            if (submitted.isNotEmpty()) {
                                onSubmitUrl(submitted)
                            }
                        },
                        onClearOrDismiss = {
                            if (urlFieldValue.text.isNotEmpty()) {
                                urlFieldValue = TextFieldValue("")
                                onQueryChanged("")
                            } else {
                                onEditingUrlChanged(false)
                            }
                        },
                    )
                } else {
                    NavigationDockRow(
                        activeTab = activeTab,
                        displayHost = displayHost,
                        tabCount = tabCount,
                        extensionCount = extensionCount,
                        isBookmarked = isBookmarked,
                        onBack = onBack,
                        onForward = onForward,
                        onTapOmnibox = { onEditingUrlChanged(true) },
                        onOpenSiteSettings = onOpenSiteSettings,
                        onToggleReadingMode = onToggleReadingMode,
                        onToggleBookmark = onToggleBookmark,
                        onOpenExtensions = onOpenExtensions,
                        onOpenTabs = onOpenTabs,
                        onOpenTools = onOpenTools,
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (!isTopToolbar) {
            if (showInlineSuggestions) {
                AnimatedVisibility(
                    visible = isEditingUrl && !isPrivate && suggestions.isNotEmpty(),
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    OmniboxSuggestionsCard(
                        suggestions = suggestions,
                        onSelectSuggestion = onSelectSuggestion,
                        onInsertSuggestion = { insertText ->
                            urlFieldValue = TextFieldValue(
                                text = insertText,
                                selection = TextRange(insertText.length),
                            )
                            onQueryChanged(insertText)
                        },
                    )
                }
            }
            BrowserPageProgressBar(
                isLoading = isLoading,
                progress = activeTab?.progress ?: 0,
                isFirefoxUi = false,
            )
            toolbarCard()
        } else {
            toolbarCard()
            BrowserPageProgressBar(
                isLoading = isLoading,
                progress = activeTab?.progress ?: 0,
                isFirefoxUi = false,
            )
            if (showInlineSuggestions) {
                AnimatedVisibility(
                    visible = isEditingUrl && !isPrivate && suggestions.isNotEmpty(),
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    OmniboxSuggestionsCard(
                        suggestions = suggestions,
                        onSelectSuggestion = onSelectSuggestion,
                        onInsertSuggestion = { insertText ->
                            urlFieldValue = TextFieldValue(
                                text = insertText,
                                selection = TextRange(insertText.length),
                            )
                            onQueryChanged(insertText)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun OmniboxSuggestionsCard(
    suggestions: List<OmniboxSuggestion>,
    onSelectSuggestion: (OmniboxSuggestion) -> Unit,
    onInsertSuggestion: (String) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 264.dp)
            .testTag("omnibox_suggestions_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(
                items = suggestions,
                key = { _, item -> item.id },
            ) { index, suggestion ->
                val leadingIcon = when (suggestion.kind) {
                    SuggestionKind.BOOKMARK -> Icons.Rounded.Star
                    SuggestionKind.HISTORY -> Icons.Rounded.History
                    SuggestionKind.WEB_SEARCH -> Icons.Rounded.Search
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onSelectSuggestion(suggestion) }
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("suggestion_row_${suggestion.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = suggestion.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!suggestion.subtitle.isNullOrBlank()) {
                            Text(
                                text = suggestion.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { onInsertSuggestion(suggestion.insertText) },
                        modifier = Modifier.testTag("insert_suggestion_${suggestion.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NorthWest,
                            contentDescription = stringResource(R.string.cd_insert_suggestion),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (index < suggestions.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        thickness = 0.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun OmniboxEditingRow(
    value: TextFieldValue,
    isPrivate: Boolean,
    onValueChange: (TextFieldValue) -> Unit,
    focusRequester: FocusRequester,
    onSubmit: () -> Unit,
    onClearOrDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = if (isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Search,
            contentDescription = stringResource(
                if (isPrivate) R.string.cd_incognito_active else R.string.cd_search_icon,
            ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 8.dp)
                .size(18.dp),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.text.isEmpty()) {
                Text(
                    text = stringResource(
                        if (isPrivate) R.string.omnibox_incognito_placeholder else R.string.omnibox_placeholder,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.labelMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(
                    onGo = { onSubmit() },
                    onDone = { onSubmit() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("omnibox_text_input"),
            )
        }

        IconButton(
            onClick = onClearOrDismiss,
            modifier = Modifier.testTag("omnibox_clear_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_clear_url),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }

        IconButton(
            onClick = onSubmit,
            modifier = Modifier.testTag("omnibox_go_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.cd_submit_url),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NavigationDockRow(
    activeTab: BrowserTab?,
    displayHost: String,
    tabCount: Int,
    extensionCount: Int,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onTapOmnibox: () -> Unit,
    onOpenSiteSettings: () -> Unit,
    onToggleReadingMode: () -> Unit = {},
    onToggleBookmark: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenTools: () -> Unit,
) {
    val canGoBack = activeTab?.canGoBack == true
    val canGoForward = activeTab?.canGoForward == true
    val isPrivate = activeTab?.isPrivate == true

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            enabled = canGoBack,
            modifier = Modifier.testTag("nav_back_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.ArrowBackIosNew,
                contentDescription = stringResource(R.string.cd_back),
                tint = if (canGoBack) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                },
                modifier = Modifier.size(18.dp),
            )
        }

        IconButton(
            onClick = onForward,
            enabled = canGoForward,
            modifier = Modifier.testTag("nav_forward_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.ArrowForwardIos,
                contentDescription = stringResource(R.string.cd_forward),
                tint = if (canGoForward) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                },
                modifier = Modifier.size(18.dp),
            )
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clickable(onClick = onTapOmnibox)
                .testTag("omnibox_display_pill"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val hasActiveWebPage = activeTab != null && !activeTab.isBlank
                val leadingIcon = when {
                    isPrivate -> Icons.Rounded.VisibilityOff
                    !hasActiveWebPage -> Icons.Rounded.Search
                    activeTab!!.isViewSource -> Icons.Rounded.Code
                    activeTab.isReadingMode -> Icons.Rounded.MenuBook
                    activeTab.isSecure -> Icons.Rounded.Lock
                    else -> Icons.Rounded.LockOpen
                }
                val leadingCd = when {
                    hasActiveWebPage -> stringResource(R.string.cd_open_site_settings)
                    isPrivate -> stringResource(R.string.cd_incognito_active)
                    else -> stringResource(R.string.cd_search_icon)
                }
                if (hasActiveWebPage) {
                    // Dedicated clickable lock/security button opens per-site settings without
                    // focusing the omnibox text editor.
                    IconButton(
                        onClick = onOpenSiteSettings,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("omnibox_site_settings_button"),
                    ) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = leadingCd,
                            tint = if (isPrivate) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = leadingCd,
                        tint = if (isPrivate) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .padding(start = 8.dp, end = 4.dp)
                            .size(15.dp),
                    )
                }
                val placeholderText = stringResource(
                    if (isPrivate) R.string.omnibox_incognito_placeholder else R.string.omnibox_placeholder,
                )
                Text(
                    text = displayHost.ifEmpty { placeholderText },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (displayHost.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (activeTab != null && !activeTab.isBlank && (activeTab.isReadable || activeTab.isReadingMode)) {
                    IconButton(
                        onClick = onToggleReadingMode,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("omnibox_reader_mode_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = stringResource(R.string.cd_reader_mode_toggle),
                            tint = if (activeTab.isReadingMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                if (activeTab != null && !activeTab.isBlank) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("omnibox_bookmark_star_button"),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = stringResource(
                                if (isBookmarked) R.string.cd_bookmark_star_saved else R.string.cd_bookmark_star_add,
                            ),
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }

        if (extensionCount > 0) {
            IconButton(
                onClick = onOpenExtensions,
                modifier = Modifier.testTag("omnibox_extensions_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = stringResource(R.string.cd_extensions_button),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        IconButton(
            onClick = onOpenTabs,
            modifier = Modifier.testTag("tab_counter_button"),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.size(width = 26.dp, height = 24.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (tabCount > 99) "99+" else tabCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        IconButton(
            onClick = onOpenTools,
            modifier = Modifier.testTag("tools_menu_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.cd_tools_menu),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}
