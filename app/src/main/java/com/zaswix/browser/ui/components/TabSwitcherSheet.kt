package com.zaswix.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zaswix.browser.R
import com.zaswix.browser.data.TabGroup
import com.zaswix.browser.data.TabGroupColor
import com.zaswix.browser.engine.BrowserTab
import com.zaswix.browser.model.OmniboxInputParser
import com.zaswix.browser.mozilla.MozillaComponentsCore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherSheet(
    tabs: List<BrowserTab>,
    groups: List<TabGroup> = emptyList(),
    activeTabId: String?,
    mozillaCore: MozillaComponentsCore? = null,
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onRequestShredData: () -> Unit,
    onCreateGroup: (name: String, color: Long, initialTabId: String?) -> Unit = { _, _, _ -> },
    onRenameGroup: (groupId: String, newName: String) -> Unit = { _, _ -> },
    onRecolorGroup: (groupId: String, newColor: Long) -> Unit = { _, _ -> },
    onDeleteGroup: (groupId: String) -> Unit = {},
    onToggleGroupCollapsed: (groupId: String) -> Unit = {},
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit = { _, _ -> },
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var createGroupTargetTabId by remember { mutableStateOf<String?>(null) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<TabGroup?>(null) }

    val validGroupIds = remember(groups) { groups.mapTo(HashSet()) { it.id } }
    val ungroupedTabs = remember(tabs, validGroupIds) {
        tabs.filter { it.isPrivate || it.groupId == null || !validGroupIds.contains(it.groupId) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tabs_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = tabs.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            createGroupTargetTabId = null
                            showCreateGroupDialog = true
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("tabs_new_group_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.tabs_new_group),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }

                    IconButton(
                        onClick = onRequestShredData,
                        modifier = Modifier.testTag("tabs_shred_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.tabs_sheet_shred),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onNewTab,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tabs_new_tab_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.tabs_sheet_new_tab),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }

                OutlinedButton(
                    onClick = onNewIncognitoTab,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tabs_new_incognito_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.tabs_sheet_new_incognito),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 540.dp)
                    .testTag("tab_switcher_list"),
                contentPadding = PaddingValues(top = 2.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                groups.forEach { group ->
                    val memberTabs = tabs.filter { !it.isPrivate && it.groupId == group.id }
                    item(
                        key = "group_header_${group.id}",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        TabGroupHeaderCard(
                            group = group,
                            tabCount = memberTabs.size,
                            onToggleCollapse = { onToggleGroupCollapsed(group.id) },
                            onEditGroup = { editingGroup = group },
                            onDeleteGroup = { onDeleteGroup(group.id) },
                        )
                    }
                    if (!group.collapsed) {
                        items(items = memberTabs, key = { it.id }) { tab ->
                            TabGridCard(
                                mozillaCore = mozillaCore,
                                tab = tab,
                                isActive = tab.id == activeTabId,
                                groups = groups,
                                accentColor = Color(group.color),
                                onSelect = { onSelectTab(tab.id) },
                                onClose = { onCloseTab(tab.id) },
                                onMoveToGroup = { targetGroupId ->
                                    onMoveTabToGroup(tab.id, targetGroupId)
                                },
                                onCreateNewGroupForTab = {
                                    createGroupTargetTabId = tab.id
                                    showCreateGroupDialog = true
                                },
                            )
                        }
                    }
                }

                items(items = ungroupedTabs, key = { it.id }) { tab ->
                    TabGridCard(
                        mozillaCore = mozillaCore,
                        tab = tab,
                        isActive = tab.id == activeTabId,
                        groups = groups,
                        accentColor = null,
                        onSelect = { onSelectTab(tab.id) },
                        onClose = { onCloseTab(tab.id) },
                        onMoveToGroup = { targetGroupId ->
                            onMoveTabToGroup(tab.id, targetGroupId)
                        },
                        onCreateNewGroupForTab = {
                            createGroupTargetTabId = tab.id
                            showCreateGroupDialog = true
                        },
                    )
                }
            }
        }
    }

    if (showCreateGroupDialog) {
        TabGroupEditorDialog(
            title = stringResource(R.string.tabs_group_create_title),
            confirmLabel = stringResource(R.string.tabs_group_create_cta),
            initialName = "",
            initialColor = TabGroupColor.BLUE.argbHex,
            onDismiss = {
                showCreateGroupDialog = false
                createGroupTargetTabId = null
            },
            onConfirm = { name, color ->
                onCreateGroup(name, color, createGroupTargetTabId)
                showCreateGroupDialog = false
                createGroupTargetTabId = null
            },
        )
    }

    val currentEditGroup = editingGroup
    if (currentEditGroup != null) {
        TabGroupEditorDialog(
            title = stringResource(R.string.tabs_group_edit_title),
            confirmLabel = stringResource(R.string.tabs_group_save_cta),
            initialName = currentEditGroup.name,
            initialColor = currentEditGroup.color,
            onDismiss = { editingGroup = null },
            onConfirm = { name, color ->
                onRenameGroup(currentEditGroup.id, name)
                onRecolorGroup(currentEditGroup.id, color)
                editingGroup = null
            },
        )
    }
}

@Composable
private fun TabGroupHeaderCard(
    group: TabGroup,
    tabCount: Int,
    onToggleCollapse: () -> Unit,
    onEditGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val groupColor = Color(group.color)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, groupColor.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onToggleCollapse)
            .testTag("tab_group_header_${group.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(groupColor),
            )
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = tabCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            IconButton(
                onClick = onToggleCollapse,
                modifier = Modifier.testTag("toggle_group_${group.id}"),
            ) {
                Icon(
                    imageVector = if (group.collapsed) {
                        Icons.Rounded.ExpandMore
                    } else {
                        Icons.Rounded.ExpandLess
                    },
                    contentDescription = stringResource(R.string.cd_toggle_group),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("group_options_${group.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_group_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tabs_group_rename)) },
                        onClick = {
                            showMenu = false
                            onEditGroup()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tabs_group_recolor)) },
                        onClick = {
                            showMenu = false
                            onEditGroup()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.tabs_group_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDeleteGroup()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabGridCard(
    mozillaCore: MozillaComponentsCore?,
    tab: BrowserTab,
    isActive: Boolean,
    groups: List<TabGroup>,
    accentColor: Color?,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onMoveToGroup: (String?) -> Unit,
    onCreateNewGroupForTab: () -> Unit,
) {
    var showLongPressMenu by remember { mutableStateOf(false) }
    val defaultTitle = stringResource(
        if (tab.isPrivate) R.string.tab_incognito_title else R.string.tab_new_title,
    )
    val hostText = remember(tab.url, tab.isBlank) {
        if (tab.isBlank) defaultTitle else OmniboxInputParser.extractDisplayHost(tab.url).ifEmpty { tab.url }
    }
    val cardTitle = tab.title.ifBlank { defaultTitle }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (tab.isPrivate) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            border = BorderStroke(
                width = if (isActive) 2.dp else 1.dp,
                color = when {
                    isActive -> MaterialTheme.colorScheme.onSurface
                    accentColor != null -> accentColor.copy(alpha = 0.7f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = onSelect,
                    onLongClick = { showLongPressMenu = true },
                )
                .testTag("tab_card_${tab.id}"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Card Top Header (Favicon + Title + Close X) matching Firefox grid cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isActive) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        )
                        .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (tab.isBlank) {
                        Icon(
                            imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (tab.isPrivate) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        SiteFavicon(
                            mozillaCore = mozillaCore,
                            url = tab.url,
                            label = cardTitle,
                            isPrivate = tab.isPrivate,
                            size = 16.dp,
                            cornerRadius = 4.dp,
                        )
                    }
                    Text(
                        text = cardTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("close_tab_${tab.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_tab),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                // Styled Page Thumbnail Preview
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (tab.isBlank) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (tab.isPrivate) R.string.tabs_badge_incognito else R.string.start_page_brand,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SiteFavicon(
                                    mozillaCore = mozillaCore,
                                    url = tab.url,
                                    label = cardTitle,
                                    isPrivate = tab.isPrivate,
                                    size = 22.dp,
                                    cornerRadius = 5.dp,
                                )
                                Text(
                                    text = hostText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = cardTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                thickness = 1.dp,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .height(7.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                        RoundedCornerShape(4.dp),
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(7.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                        RoundedCornerShape(4.dp),
                                    ),
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TabBadge(
                            text = stringResource(
                                if (isActive && !tab.isHibernated) {
                                    R.string.tabs_status_active
                                } else {
                                    R.string.tabs_status_hibernated
                                },
                            ),
                            emphasized = isActive && !tab.isHibernated,
                        )
                        if (tab.isPrivate) {
                            TabBadge(
                                text = stringResource(R.string.tabs_badge_incognito),
                                emphasized = false,
                            )
                        } else if (tab.isDesktopMode) {
                            TabBadge(
                                text = stringResource(R.string.tabs_badge_desktop),
                                emphasized = false,
                            )
                        } else if (tab.isReadingMode) {
                            TabBadge(
                                text = stringResource(R.string.tabs_badge_reader),
                                emphasized = false,
                            )
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showLongPressMenu,
            onDismissRequest = { showLongPressMenu = false },
        ) {
            if (!tab.isPrivate) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tabs_move_to_new_group)) },
                    onClick = {
                        showLongPressMenu = false
                        onCreateNewGroupForTab()
                    },
                )
                groups.filter { it.id != tab.groupId }.forEach { targetGroup ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(targetGroup.color)),
                            )
                        },
                        text = {
                            Text(stringResource(R.string.tabs_move_to_group, targetGroup.name))
                        },
                        onClick = {
                            showLongPressMenu = false
                            onMoveToGroup(targetGroup.id)
                        },
                    )
                }
                if (tab.groupId != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tabs_remove_from_group)) },
                        onClick = {
                            showLongPressMenu = false
                            onMoveToGroup(null)
                        },
                    )
                }
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.cd_close_tab)) },
                onClick = {
                    showLongPressMenu = false
                    onClose()
                },
            )
        }
    }
}

@Composable
private fun TabGroupEditorDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialColor: Long,
    onDismiss: () -> Unit,
    onConfirm: (name: String, color: Long) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColor) { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.tabs_group_name_label)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tab_group_name_input"),
                )
                Text(
                    text = stringResource(R.string.tabs_group_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TabGroupColor.entries.forEach { preset ->
                        val isSelected = selectedColor == preset.argbHex
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(preset.argbHex))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { selectedColor = preset.argbHex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = preset.displayName,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim().ifEmpty { "Group" }, selectedColor) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("confirm_tab_group_button"),
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.dialog_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun TabBadge(
    text: String,
    emphasized: Boolean,
) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (emphasized) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
