package com.zaswix.browser.ui.components

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaswix.browser.R
import com.zaswix.browser.data.DownloadRecord
import com.zaswix.browser.data.DownloadStatus
import com.zaswix.browser.data.HomepageShortcut
import com.zaswix.browser.data.PrivacyPreferences
import com.zaswix.browser.data.TabGroup
import com.zaswix.browser.engine.BrowserTab
import com.zaswix.browser.model.OmniboxInputParser
import com.zaswix.browser.mozilla.DownloadExtraMetadata
import com.zaswix.browser.mozilla.MozillaComponentsCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import mozilla.components.browser.state.state.content.DownloadState
import mozilla.components.lib.state.ext.flow

internal val FenixBgDark = Color(0xFF1C1B22)
internal val FenixSurfaceDark = Color(0xFF2B2A33)
internal val FenixSurfaceRaised = Color(0xFF383744)
internal val FenixBorderDark = Color(0xFF424151)
internal val FenixTextPrimary = Color(0xFFFBFBFE)
internal val FenixTextSecondary = Color(0xFFB5B4C2)
internal val FenixAccentViolet = Color(0xFF9059FF)
internal val FenixAccentVioletSoft = Color(0xFFAB71FF)
internal val FenixAccentOrange = Color(0xFFFF984F)

private val FallbackTileColors = listOf(
    Color(0xFF00838F),
    Color(0xFF5E35B1),
    Color(0xFF1E88E5),
    Color(0xFF2E7D32),
    Color(0xFFD84315),
    Color(0xFFAD1457),
)

/**
 * Loads real website favicons via Mozilla [MozillaComponentsCore.icons] (`BrowserIcons`)
 * and automatically falls back to a crisp letter/monogram badge while offline or loading.
 */
@Composable
fun SiteFavicon(
    mozillaCore: MozillaComponentsCore?,
    url: String,
    label: String,
    isPrivate: Boolean = false,
    size: Dp = 32.dp,
    cornerRadius: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    var iconBitmap by remember(url, isPrivate) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(mozillaCore, url, isPrivate) {
        iconBitmap = null
        if (mozillaCore == null || url.isBlank() || url.equals(OmniboxInputParser.BLANK_URL, ignoreCase = true)) {
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val request = MozillaComponentsCore.buildIconRequest(url = url, isPrivate = isPrivate)
                mozillaCore.icons.loadIcon(request).await()
            }.getOrNull()
        }
        if (loaded != null && loaded.bitmap.width > 0 && loaded.bitmap.height > 0) {
            iconBitmap = loaded.bitmap.asImageBitmap()
        }
    }

    val host = remember(url) { OmniboxInputParser.extractDisplayHost(url) }
    val initialChar = remember(label, host) {
        (label.trim().firstOrNull() ?: host.firstOrNull() ?: 'W').uppercaseChar().toString()
    }
    val tileColor = remember(host, label) {
        val hash = (host.ifBlank { label }).hashCode().let { if (it < 0) -it else it }
        FallbackTileColors[hash % FallbackTileColors.size]
    }

    val bitmap = iconBitmap
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius)),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(tileColor),
        ) {
            Text(
                text = initialChar,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.46f).sp,
            )
        }
    }
}

/**
 * Stylized Fox emblem for Fenix-style headers and cards.
 */
@Composable
fun FenixFoxEmblem(
    isPrivate: Boolean = false,
    modifier: Modifier = Modifier.size(34.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)
        val r = minOf(w, h) / 2f

        // Outer swirl globe
        drawCircle(
            brush = Brush.linearGradient(
                colors = if (isPrivate) {
                    listOf(Color(0xFF9059FF), Color(0xFF4F288C))
                } else {
                    listOf(Color(0xFFFFBD4F), Color(0xFFFF4F5E), Color(0xFF9059FF))
                },
            ),
            radius = r,
            center = center,
        )

        // Inner crescent highlight
        drawCircle(
            color = if (isPrivate) Color(0xFF281947) else Color(0xFF3E1F75),
            radius = r * 0.42f,
            center = Offset(center.x - r * 0.08f, center.y + r * 0.06f),
        )

        // Fox ear / flame sweep
        val earPath = Path().apply {
            moveTo(center.x - r * 0.15f, center.y - r * 0.72f)
            lineTo(center.x + r * 0.25f, center.y - r * 0.92f)
            lineTo(center.x + r * 0.45f, center.y - r * 0.20f)
            close()
        }
        drawPath(
            path = earPath,
            color = if (isPrivate) Color(0xFFC5A8FF) else Color(0xFFFFD567),
        )
    }
}

/**
 * Vector illustration for the Fenix empty Downloads screen ("No downloads yet").
 */
@Composable
fun FenixDownloadsEmptyIllustration(
    modifier: Modifier = Modifier.size(164.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Box back flap
        drawRoundRect(
            color = Color(0xFFE6C85C),
            topLeft = Offset(w * 0.16f, h * 0.56f),
            size = Size(w * 0.68f, h * 0.28f),
            cornerRadius = CornerRadius(10f, 10f),
        )

        // Cute orange fox body peeking from box
        val tailPath = Path().apply {
            moveTo(w * 0.72f, h * 0.62f)
            cubicTo(w * 0.94f, h * 0.50f, w * 0.96f, h * 0.22f, w * 0.78f, h * 0.16f)
            cubicTo(w * 0.66f, h * 0.26f, w * 0.64f, h * 0.46f, w * 0.66f, h * 0.62f)
            close()
        }
        drawPath(tailPath, color = Color(0xFFF58220))

        // White tail tip
        val tailTip = Path().apply {
            moveTo(w * 0.80f, h * 0.17f)
            cubicTo(w * 0.88f, h * 0.21f, w * 0.89f, h * 0.30f, w * 0.82f, h * 0.34f)
            cubicTo(w * 0.76f, h * 0.28f, w * 0.75f, h * 0.22f, w * 0.80f, h * 0.17f)
            close()
        }
        drawPath(tailTip, color = Color(0xFFFFF7E8))

        // Fox torso & head
        drawCircle(
            color = Color(0xFFF58220),
            radius = w * 0.20f,
            center = Offset(w * 0.44f, h * 0.46f),
        )

        // Left & right fox ears
        val leftEar = Path().apply {
            moveTo(w * 0.26f, h * 0.42f)
            lineTo(w * 0.25f, h * 0.24f)
            lineTo(w * 0.39f, h * 0.34f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(w * 0.46f, h * 0.34f)
            lineTo(w * 0.57f, h * 0.23f)
            lineTo(w * 0.58f, h * 0.42f)
            close()
        }
        drawPath(leftEar, color = Color(0xFFF58220))
        drawPath(rightEar, color = Color(0xFFF58220))

        // Cream cheeks
        drawOval(
            color = Color(0xFFFFF3DF),
            topLeft = Offset(w * 0.29f, h * 0.45f),
            size = Size(w * 0.28f, h * 0.17f),
        )

        // Happy closed eyes + tiny nose
        drawArc(
            color = Color(0xFF2B221E),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.33f, h * 0.42f),
            size = Size(w * 0.06f, h * 0.04f),
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
        drawArc(
            color = Color(0xFF2B221E),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.47f, h * 0.42f),
            size = Size(w * 0.06f, h * 0.04f),
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
        drawCircle(
            color = Color(0xFF2B221E),
            radius = w * 0.024f,
            center = Offset(w * 0.43f, h * 0.50f),
        )

        // Box front rim
        drawRoundRect(
            color = Color(0xFFF6DF85),
            topLeft = Offset(w * 0.16f, h * 0.62f),
            size = Size(w * 0.68f, h * 0.24f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            color = Color(0xFFD5B142),
            topLeft = Offset(w * 0.16f, h * 0.62f),
            size = Size(w * 0.68f, h * 0.24f),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 3f),
        )

        // Little paws resting on rim
        drawOval(
            color = Color(0xFFFFF3DF),
            topLeft = Offset(w * 0.28f, h * 0.59f),
            size = Size(w * 0.10f, h * 0.08f),
        )
        drawOval(
            color = Color(0xFFF58220),
            topLeft = Offset(w * 0.44f, h * 0.60f),
            size = Size(w * 0.10f, h * 0.07f),
        )
    }
}

/**
 * Playful bottom-left fox-with-glow-wand vector illustration shown on the Fenix Start Page.
 */
@Composable
fun FenixHomeBottomIllustration(
    modifier: Modifier = Modifier.size(160.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Ambient glow shadow under fox
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x5540C4FF), Color.Transparent),
                center = Offset(w * 0.44f, h * 0.90f),
                radius = w * 0.34f,
            ),
            topLeft = Offset(w * 0.10f, h * 0.80f),
            size = Size(w * 0.68f, h * 0.18f),
        )

        // Fox tail
        val tail = Path().apply {
            moveTo(w * 0.26f, h * 0.64f)
            cubicTo(w * 0.06f, h * 0.66f, w * 0.02f, h * 0.78f, w * 0.08f, h * 0.86f)
            cubicTo(w * 0.18f, h * 0.82f, w * 0.28f, h * 0.74f, w * 0.34f, h * 0.66f)
            close()
        }
        drawPath(
            path = tail,
            brush = Brush.linearGradient(listOf(Color(0xFFFF6E40), Color(0xFFC2185B))),
        )

        // Fox torso + legs
        val body = Path().apply {
            moveTo(w * 0.28f, h * 0.62f)
            cubicTo(w * 0.36f, h * 0.44f, w * 0.56f, h * 0.38f, w * 0.66f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.74f)
            lineTo(w * 0.34f, h * 0.76f)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.linearGradient(listOf(Color(0xFFFFB74D), Color(0xFFFF5722))),
        )

        // Fox head & ears
        drawCircle(
            brush = Brush.linearGradient(listOf(Color(0xFFFFCC80), Color(0xFFFF7043))),
            radius = w * 0.11f,
            center = Offset(w * 0.55f, h * 0.38f),
        )
        val ear1 = Path().apply {
            moveTo(w * 0.47f, h * 0.32f)
            lineTo(w * 0.48f, h * 0.21f)
            lineTo(w * 0.56f, h * 0.29f)
            close()
        }
        drawPath(ear1, color = Color(0xFFFF8A65))

        // Glowing light wand held in paw
        drawLine(
            brush = Brush.linearGradient(listOf(Color(0xFF90CAF9), Color(0xFFE0F7FA))),
            start = Offset(w * 0.68f, h * 0.42f),
            end = Offset(w * 0.86f, h * 0.08f),
            strokeWidth = 9f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFFFFFFFF),
            start = Offset(w * 0.71f, h * 0.37f),
            end = Offset(w * 0.86f, h * 0.08f),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF454454),
            start = Offset(w * 0.65f, h * 0.48f),
            end = Offset(w * 0.69f, h * 0.40f),
            strokeWidth = 11f,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Fenix-style 3-Dot Bottom Sheet Menu matching the modern Firefox Android menu redesign.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FenixMenuBottomSheet(
    activeTab: BrowserTab?,
    isDefaultBrowser: Boolean,
    isBookmarked: Boolean,
    isDarkReaderEnabled: Boolean,
    isFirefoxUiEnabled: Boolean,
    extensionCount: Int,
    downloadCount: Int,
    onDismiss: () -> Unit,
    onSetDefaultBrowser: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShareUrl: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPasswords: () -> Unit,
    onOpenCustomiseHomepage: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleReadingMode: () -> Unit,
    onToggleDarkReader: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onSaveAsPdf: () -> Unit,
    onToggleFirefoxUi: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promoDismissed by remember { mutableStateOf(false) }
    val hasActivePage = activeTab != null && !activeTab.isBlank

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FenixBgDark,
        contentColor = FenixTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!promoDismissed) {
                Surface(
                    onClick = {
                        onDismiss()
                        if (!isDefaultBrowser) onSetDefaultBrowser()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = FenixSurfaceDark,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(
                                    if (isDefaultBrowser) {
                                        R.string.fenix_menu_default_active_title
                                    } else {
                                        R.string.fenix_menu_default_title
                                    },
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                fontStyle = FontStyle.Italic,
                                color = FenixTextPrimary,
                            )
                            Text(
                                text = stringResource(
                                    if (isDefaultBrowser) {
                                        R.string.fenix_menu_default_active_subtitle
                                    } else {
                                        R.string.fenix_menu_default_subtitle
                                    },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = FenixTextSecondary,
                            )
                        }
                        FenixFoxEmblem(isPrivate = activeTab?.isPrivate == true, modifier = Modifier.size(38.dp))
                        IconButton(
                            onClick = { promoDismissed = true },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.dialog_cancel),
                                tint = FenixTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (hasActivePage) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = FenixSurfaceDark,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { onDismiss(); onBack() },
                                enabled = activeTab?.canGoBack == true,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = if (activeTab?.canGoBack == true) FenixTextPrimary else FenixTextSecondary.copy(alpha = 0.4f),
                                )
                            }
                            IconButton(
                                onClick = { onDismiss(); onForward() },
                                enabled = activeTab?.canGoForward == true,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = stringResource(R.string.cd_forward),
                                    tint = if (activeTab?.canGoForward == true) FenixTextPrimary else FenixTextSecondary.copy(alpha = 0.4f),
                                )
                            }
                            IconButton(onClick = { onDismiss(); onReloadOrStop() }) {
                                Icon(
                                    imageVector = if (activeTab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = stringResource(
                                        if (activeTab?.isLoading == true) R.string.tools_stop else R.string.tools_reload,
                                    ),
                                    tint = FenixTextPrimary,
                                )
                            }
                            IconButton(onClick = { onDismiss(); onToggleBookmark() }) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = stringResource(R.string.cd_bookmark_star_add),
                                    tint = if (isBookmarked) FenixAccentVioletSoft else FenixTextPrimary,
                                )
                            }
                            IconButton(onClick = { onDismiss(); onShareUrl() }) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.tools_share_url),
                                    tint = FenixTextPrimary,
                                )
                            }
                        }

                        HorizontalDivider(color = FenixBgDark, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FenixQuickPageChip(
                                label = stringResource(R.string.tools_desktop_site),
                                icon = Icons.Rounded.DesktopWindows,
                                selected = activeTab?.isDesktopMode == true,
                                onClick = { onDismiss(); onToggleDesktopMode() },
                                modifier = Modifier.weight(1f),
                            )
                            FenixQuickPageChip(
                                label = stringResource(R.string.tools_find_in_page),
                                icon = Icons.Rounded.FindInPage,
                                selected = false,
                                onClick = { onDismiss(); onOpenFindInPage() },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FenixQuickPageChip(
                                label = stringResource(R.string.tools_reading_mode),
                                icon = Icons.Rounded.MenuBook,
                                selected = activeTab?.isReadingMode == true,
                                onClick = { onDismiss(); onToggleReadingMode() },
                                modifier = Modifier.weight(1f),
                            )
                            FenixQuickPageChip(
                                label = stringResource(R.string.tools_save_as_pdf),
                                icon = Icons.Rounded.PictureAsPdf,
                                selected = false,
                                onClick = { onDismiss(); onSaveAsPdf() },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Extensions standalone card
            Surface(
                onClick = { onDismiss(); onOpenExtensions() },
                shape = RoundedCornerShape(16.dp),
                color = FenixSurfaceDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fenix_menu_extensions"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Extension,
                        contentDescription = null,
                        tint = FenixTextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = if (extensionCount > 0) {
                            "${stringResource(R.string.tools_extensions)} ($extensionCount)"
                        } else {
                            stringResource(R.string.tools_extensions)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontStyle = FontStyle.Italic,
                        color = FenixTextPrimary,
                    )
                }
            }

            // 4-column Library Tile Grid (History, Bookmarks, Downloads, Passwords)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FenixLibraryTile(
                    icon = Icons.Rounded.History,
                    label = stringResource(R.string.tools_history),
                    onClick = { onDismiss(); onOpenHistory() },
                    modifier = Modifier.weight(1f),
                )
                FenixLibraryTile(
                    icon = Icons.Rounded.Bookmarks,
                    label = stringResource(R.string.tools_bookmarks),
                    onClick = { onDismiss(); onOpenBookmarks() },
                    modifier = Modifier.weight(1f),
                )
                FenixLibraryTile(
                    icon = Icons.Rounded.Download,
                    label = if (downloadCount > 0) {
                        "${stringResource(R.string.tools_downloads)} ($downloadCount)"
                    } else {
                        stringResource(R.string.tools_downloads)
                    },
                    onClick = { onDismiss(); onOpenDownloads() },
                    modifier = Modifier.weight(1f).testTag("fenix_menu_downloads"),
                )
                FenixLibraryTile(
                    icon = Icons.Rounded.Key,
                    label = stringResource(R.string.fenix_menu_passwords),
                    onClick = { onDismiss(); onOpenPasswords() },
                    modifier = Modifier.weight(1f),
                )
            }

            // Grouped bottom actions: Dark Reader, Firefox UI Mode toggle, Customise homepage, Settings
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = FenixSurfaceDark,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); onOpenCustomiseHomepage() }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, tint = FenixTextPrimary, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.fenix_menu_customise_home),
                            style = MaterialTheme.typography.titleMedium,
                            fontStyle = FontStyle.Italic,
                            color = FenixTextPrimary,
                        )
                    }

                    HorizontalDivider(color = FenixBgDark, thickness = 1.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleDarkReader() }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = FenixTextPrimary, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.tools_dark_reader),
                            style = MaterialTheme.typography.titleMedium,
                            fontStyle = FontStyle.Italic,
                            color = FenixTextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = isDarkReaderEnabled,
                            onCheckedChange = { onToggleDarkReader() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = FenixAccentViolet,
                            ),
                        )
                    }

                    HorizontalDivider(color = FenixBgDark, thickness = 1.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleFirefoxUi(!isFirefoxUiEnabled) }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = FenixTextPrimary, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.tools_firefox_ui_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontStyle = FontStyle.Italic,
                            color = FenixTextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = isFirefoxUiEnabled,
                            onCheckedChange = { checked ->
                                onDismiss()
                                onToggleFirefoxUi(checked)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = FenixAccentViolet,
                            ),
                        )
                    }

                    HorizontalDivider(color = FenixBgDark, thickness = 1.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); onOpenSettings() }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = FenixTextPrimary, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.tools_settings),
                            style = MaterialTheme.typography.titleMedium,
                            fontStyle = FontStyle.Italic,
                            color = FenixTextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FenixLibraryTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = FenixSurfaceDark,
        modifier = modifier.height(74.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = FenixTextPrimary, modifier = Modifier.size(22.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = FenixTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FenixQuickPageChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) FenixAccentViolet.copy(alpha = 0.24f) else FenixBgDark,
        border = BorderStroke(1.dp, if (selected) FenixAccentViolet else FenixBorderDark),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) FenixAccentVioletSoft else FenixTextSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = FenixTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Customise Homepage bottom sheet allowing users to toggle Shortcuts, toggle the Protection Pill,
 * and add/remove/reset pinned homepage shortcuts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomiseHomepageSheet(
    mozillaCore: MozillaComponentsCore?,
    preferences: PrivacyPreferences,
    onDismiss: () -> Unit,
    onToggleShortcuts: (Boolean) -> Unit,
    onToggleProtectionBadge: (Boolean) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onRemoveShortcut: (String) -> Unit,
    onResetShortcuts: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FenixBgDark,
        contentColor = FenixTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.fenix_customise_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = FenixTextPrimary,
                )
                TextButton(onClick = onResetShortcuts) {
                    Text(
                        text = stringResource(R.string.fenix_customise_reset_defaults),
                        color = FenixAccentVioletSoft,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = FenixSurfaceDark,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleShortcuts(!preferences.homepageShortcutsEnabled) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.fenix_customise_shortcuts),
                                style = MaterialTheme.typography.titleSmall,
                                color = FenixTextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.fenix_customise_shortcuts_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = FenixTextSecondary,
                            )
                        }
                        Switch(
                            checked = preferences.homepageShortcutsEnabled,
                            onCheckedChange = onToggleShortcuts,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = FenixAccentViolet,
                            ),
                        )
                    }

                    HorizontalDivider(color = FenixBgDark, thickness = 1.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleProtectionBadge(!preferences.homepageProtectionBadgeEnabled) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.fenix_customise_protection),
                                style = MaterialTheme.typography.titleSmall,
                                color = FenixTextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.fenix_customise_protection_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = FenixTextSecondary,
                            )
                        }
                        Switch(
                            checked = preferences.homepageProtectionBadgeEnabled,
                            onCheckedChange = onToggleProtectionBadge,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = FenixAccentViolet,
                            ),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = FenixSurfaceDark,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.fenix_customise_add_shortcut),
                        style = MaterialTheme.typography.labelLarge,
                        color = FenixTextPrimary,
                    )
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.fenix_customise_shortcut_title)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FenixAccentViolet,
                            unfocusedBorderColor = FenixBorderDark,
                            focusedTextColor = FenixTextPrimary,
                            unfocusedTextColor = FenixTextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.fenix_customise_shortcut_url)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FenixAccentViolet,
                            unfocusedBorderColor = FenixBorderDark,
                            focusedTextColor = FenixTextPrimary,
                            unfocusedTextColor = FenixTextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            if (newUrl.isNotBlank()) {
                                onAddShortcut(newTitle, newUrl)
                                newTitle = ""
                                newUrl = ""
                            }
                        },
                        enabled = newUrl.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FenixAccentViolet,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.fenix_customise_add_shortcut))
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(preferences.homepageShortcuts, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FenixSurfaceDark,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SiteFavicon(
                                mozillaCore = mozillaCore,
                                url = item.url,
                                label = item.title,
                                size = 32.dp,
                                cornerRadius = 8.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FenixTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = OmniboxInputParser.extractDisplayHost(item.url).ifEmpty { item.url },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FenixTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onRemoveShortcut(item.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_delete_download),
                                    tint = FenixTextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Fenix Downloads UI backed by Mozilla [mozilla.components.browser.state.store.BrowserStore].
 */
@Composable
fun FenixDownloadsScreen(
    mozillaCore: MozillaComponentsCore,
    downloads: List<DownloadRecord>,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDownload: (DownloadRecord) -> Unit,
    onShareDownload: (DownloadRecord) -> Unit,
    onSaveToPublic: (DownloadRecord) -> Unit = {},
    onPauseDownload: (DownloadRecord) -> Unit,
    onResumeDownload: (DownloadRecord) -> Unit,
    onCancelDownload: (DownloadRecord) -> Unit,
    onRetryDownload: (DownloadRecord) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearCompleted: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val storeDownloads by remember(mozillaCore) {
        mozillaCore.store.flow().map { state ->
            state.downloads.values.sortedByDescending { it.createdTime }
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val extrasById by mozillaCore.downloadExtras.collectAsStateWithLifecycle()
    val recordsById = remember(downloads) { downloads.associateBy { it.id } }

    Surface(
        color = FenixBgDark,
        contentColor = FenixTextPrimary,
        modifier = Modifier
            .fillMaxSize()
            .testTag("fenix_downloads_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = FenixTextPrimary,
                    )
                }
                Text(
                    text = stringResource(R.string.fenix_downloads_header),
                    style = MaterialTheme.typography.titleLarge,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold,
                    color = FenixTextPrimary,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
                if (storeDownloads.isNotEmpty()) {
                    IconButton(
                        onClick = onClearCompleted,
                        modifier = Modifier.testTag("downloads_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.downloads_clear),
                            tint = FenixTextSecondary,
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.tools_settings),
                        tint = FenixTextPrimary,
                    )
                }
            }

            if (storeDownloads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FenixDownloadsEmptyIllustration(modifier = Modifier.size(164.dp))
                        Text(
                            text = stringResource(R.string.fenix_downloads_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold,
                            color = FenixTextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.fenix_downloads_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = FenixTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("downloads_list"),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        FenixDownloadRowCard(
                            state = state,
                            extra = extra,
                            context = context,
                            onOpen = { onOpenDownload(record) },
                            onShare = { onShareDownload(record) },
                            onSaveToPublic = { onSaveToPublic(record) },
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
private fun FenixDownloadRowCard(
    state: DownloadState,
    extra: DownloadExtraMetadata,
    context: android.content.Context,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveToPublic: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val totalBytes = state.contentLength ?: -1L
    val sizeText = when {
        state.status == DownloadState.Status.DOWNLOADING || state.status == DownloadState.Status.PAUSED -> {
            val parts = mutableListOf<String>()
            if (extra.downloadStage.isNotBlank()) parts.add(extra.downloadStage)
            if (extra.progressPercent in 0..100) parts.add("${extra.progressPercent}%")
            when {
                state.currentBytesCopied > 0L && totalBytes > 0L ->
                    parts.add(
                        "${Formatter.formatShortFileSize(context, state.currentBytesCopied)} / ${Formatter.formatShortFileSize(context, totalBytes)}",
                    )
                state.currentBytesCopied > 0L ->
                    parts.add(Formatter.formatShortFileSize(context, state.currentBytesCopied))
                totalBytes > 0L ->
                    parts.add(Formatter.formatShortFileSize(context, totalBytes))
            }
            if (extra.speedLabel.isNotBlank()) parts.add(extra.speedLabel)
            if (extra.etaSeconds > 0L) {
                val mins = extra.etaSeconds / 60L
                val secs = extra.etaSeconds % 60L
                parts.add("ETA " + if (mins > 0L) "${mins}m ${secs}s" else "${secs}s")
            }
            parts.joinToString(" • ")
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
        shape = RoundedCornerShape(14.dp),
        color = FenixSurfaceDark,
        border = BorderStroke(1.dp, FenixBorderDark),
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
                Surface(
                    shape = CircleShape,
                    color = FenixAccentViolet.copy(alpha = 0.16f),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = FenixAccentVioletSoft,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = state.fileName ?: state.url,
                        style = MaterialTheme.typography.titleSmall,
                        color = FenixTextPrimary,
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
                            else -> FenixAccentOrange
                        }
                        Text(
                            text = state.status.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                        )
                        if (state.private) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = FenixAccentViolet.copy(alpha = 0.22f),
                            ) {
                                Text(
                                    text = stringResource(R.string.fenix_downloads_private_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FenixAccentVioletSoft,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (engineTag != null) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = FenixAccentOrange.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = engineTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FenixAccentOrange,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (sizeText.isNotEmpty()) {
                            Text(
                                text = sizeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = FenixTextSecondary,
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
                        color = FenixAccentViolet,
                        trackColor = FenixBorderDark,
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                    )
                } else if (state.status == DownloadState.Status.DOWNLOADING) {
                    LinearProgressIndicator(
                        color = FenixAccentViolet,
                        trackColor = FenixBorderDark,
                        modifier = Modifier.fillMaxWidth().height(3.dp),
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
                                Icon(Icons.Rounded.Pause, stringResource(R.string.cd_pause_download), tint = FenixTextPrimary)
                            }
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_cancel_download), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    DownloadState.Status.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Rounded.PlayArrow, stringResource(R.string.cd_resume_download), tint = FenixAccentVioletSoft)
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_cancel_download), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    DownloadState.Status.FAILED, DownloadState.Status.CANCELLED -> {
                        if (!state.private) {
                            IconButton(onClick = onRetry) {
                                Icon(Icons.Rounded.Refresh, stringResource(R.string.cd_retry_download), tint = FenixAccentVioletSoft)
                            }
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.cd_delete_download), tint = FenixTextSecondary)
                        }
                    }
                    DownloadState.Status.COMPLETED -> {
                        if (state.private) {
                            IconButton(
                                onClick = onSaveToPublic,
                                modifier = Modifier.testTag("save_public_download_${state.id}"),
                            ) {
                                Icon(
                                    Icons.Rounded.SaveAlt,
                                    stringResource(R.string.cd_save_download_to_public),
                                    tint = FenixAccentVioletSoft,
                                )
                            }
                        }
                        IconButton(onClick = onOpen) {
                            Icon(Icons.Rounded.OpenInNew, stringResource(R.string.cd_open_download), tint = FenixTextPrimary)
                        }
                        IconButton(onClick = onShare) {
                            Icon(Icons.Rounded.Share, stringResource(R.string.cd_share_download), tint = FenixTextPrimary)
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.cd_delete_download), tint = FenixTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Fenix Tabs Tray matching the Firefox Android Tabs UI (Private / Normal / Collections / Local Sync,
 * 2-column tab preview cards with purple active border, bottom Search+Menu pill, and purple `+` FAB).
 */
@Composable
fun FenixTabsScreen(
    mozillaCore: MozillaComponentsCore?,
    tabs: List<BrowserTab>,
    groups: List<TabGroup>,
    activeTabId: String?,
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onCloseAllInSection: (privateOnly: Boolean) -> Unit,
    onRequestShredData: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val initialTabIndex = if (tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true) 0 else 1
    var selectedSection by remember { mutableIntStateOf(initialTabIndex) }
    var isSearchingTabs by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }

    val normalTabs = remember(tabs) { tabs.filterNot { it.isPrivate } }
    val privateTabs = remember(tabs) { tabs.filter { it.isPrivate } }
    val baseTabs = if (selectedSection == 0) privateTabs else normalTabs
    val filteredTabs = remember(baseTabs, searchQuery, isSearchingTabs) {
        val q = searchQuery.trim()
        if (!isSearchingTabs || q.isEmpty()) {
            baseTabs
        } else {
            baseTabs.filter {
                it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true)
            }
        }
    }

    val containerBg = if (selectedSection == 0) Color(0xFF1D132B) else FenixBgDark

    Surface(
        color = containerBg,
        contentColor = FenixTextPrimary,
        modifier = Modifier
            .fillMaxSize()
            .testTag("fenix_tabs_screen"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 4-Tab Fenix Top Header Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FenixTrayHeaderTab(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = stringResource(R.string.firefox_tabs_private, privateTabs.size),
                            tint = if (selectedSection == 0) FenixTextPrimary else FenixTextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    FenixTrayHeaderTab(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        modifier = Modifier.weight(1f),
                    ) {
                        FenixTabCountBadge(
                            count = normalTabs.size,
                            tint = if (selectedSection == 1) FenixTextPrimary else FenixTextSecondary,
                        )
                    }
                    FenixTrayHeaderTab(
                        selected = selectedSection == 2,
                        onClick = { selectedSection = 2 },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = stringResource(R.string.fenix_tabs_collections_title),
                            tint = if (selectedSection == 2) FenixTextPrimary else FenixTextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    FenixTrayHeaderTab(
                        selected = selectedSection == 3,
                        onClick = { selectedSection = 3 },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = stringResource(R.string.fenix_tabs_synced_title),
                            tint = if (selectedSection == 3) FenixTextPrimary else FenixTextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                HorizontalDivider(color = FenixBorderDark.copy(alpha = 0.6f), thickness = 0.5.dp)

                if (isSearchingTabs && (selectedSection == 0 || selectedSection == 1)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.fenix_tabs_search_hint),
                                color = FenixTextSecondary,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = FenixTextSecondary)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    isSearchingTabs = false
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_url),
                                    tint = FenixTextSecondary,
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FenixAccentViolet,
                            unfocusedBorderColor = FenixBorderDark,
                            focusedTextColor = FenixTextPrimary,
                            unfocusedTextColor = FenixTextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }

                when (selectedSection) {
                    0, 1 -> {
                        if (filteredTabs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Text(
                                        text = if (selectedSection == 0) {
                                            "No private tabs open"
                                        } else {
                                            "No open tabs"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FenixTextSecondary,
                                    )
                                    FenixProtectedPill()
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                contentPadding = PaddingValues(top = 14.dp, bottom = 96.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(filteredTabs, key = { it.id }) { tab ->
                                    FenixTabPreviewCard(
                                        mozillaCore = mozillaCore,
                                        tab = tab,
                                        isSelected = tab.id == activeTabId,
                                        onSelect = { onSelectTab(tab.id) },
                                        onClose = { onCloseTab(tab.id) },
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.fenix_tabs_collections_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = FenixTextPrimary,
                            )
                            if (groups.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = FenixSurfaceDark,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.fenix_tabs_collections_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FenixTextSecondary,
                                        modifier = Modifier.padding(18.dp),
                                    )
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 84.dp),
                                ) {
                                    items(groups, key = { it.id }) { group ->
                                        val memberTabs = normalTabs.filter { it.groupId == group.id }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = FenixSurfaceDark,
                                            border = BorderStroke(1.dp, Color(group.color).copy(alpha = 0.65f)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = "${group.name} (${memberTabs.size})",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = FenixTextPrimary,
                                                )
                                                memberTabs.forEach { member ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { onSelectTab(member.id) }
                                                            .padding(vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        SiteFavicon(
                                                            mozillaCore = mozillaCore,
                                                            url = member.url,
                                                            label = member.title,
                                                            size = 18.dp,
                                                            cornerRadius = 4.dp,
                                                        )
                                                        Text(
                                                            text = member.title.ifBlank { member.url },
                                                            style = MaterialTheme.typography.bodySmall,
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
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = FenixSurfaceDark,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = FenixAccentVioletSoft,
                                        modifier = Modifier.size(34.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.fenix_tabs_synced_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FenixTextPrimary,
                                    )
                                    Text(
                                        text = stringResource(R.string.fenix_tabs_synced_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FenixTextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                    OutlinedButton(
                                        onClick = onRequestShredData,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteSweep,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.tabs_sheet_shred),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom floating Search + Menu pill & Purple + FAB (Screenshot 4)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = FenixSurfaceDark,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                if (selectedSection != 0 && selectedSection != 1) selectedSection = 1
                                isSearchingTabs = !isSearchingTabs
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.fenix_tabs_search_hint),
                                tint = FenixTextPrimary,
                            )
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_tools_menu),
                                    tint = FenixTextPrimary,
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tabs_sheet_new_tab)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onNewTab()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tabs_sheet_new_incognito)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onNewIncognitoTab()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.fenix_tabs_close_all)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onCloseAllInSection(selectedSection == 0)
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.tabs_sheet_shred),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onRequestShredData()
                                    },
                                )
                            }
                        }
                    }
                }

                FloatingActionButton(
                    onClick = if (selectedSection == 0) onNewIncognitoTab else onNewTab,
                    containerColor = FenixAccentViolet,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(54.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(
                            if (selectedSection == 0) R.string.tabs_sheet_new_incognito else R.string.tabs_sheet_new_tab,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun FenixTrayHeaderTab(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.align(Alignment.Center)) {
            content()
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(28.dp)
                    .height(3.dp)
                    .background(FenixTextPrimary, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)),
            )
        }
    }
}

@Composable
internal fun FenixTabCountBadge(
    count: Int,
    tint: Color = FenixTextPrimary,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(22.dp)
            .border(width = 1.8.dp, color = tint, shape = RoundedCornerShape(5.dp)),
    ) {
        Text(
            text = if (count > 99) "∞" else count.toString(),
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun FenixProtectedPill(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = FenixSurfaceDark,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = FenixAccentVioletSoft,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.fenix_protected_badge),
                style = MaterialTheme.typography.labelLarge,
                fontStyle = FontStyle.Italic,
                color = FenixTextPrimary,
            )
        }
    }
}

@Composable
private fun FenixTabPreviewCard(
    mozillaCore: MozillaComponentsCore?,
    tab: BrowserTab,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val host = remember(tab.url, tab.isBlank) {
        if (tab.isBlank) "Home" else OmniboxInputParser.extractDisplayHost(tab.url).ifEmpty { tab.url }
    }
    val cardTitle = tab.title.ifBlank {
        if (tab.isBlank) stringResource(R.string.tab_new_title) else host
    }
    val borderColor = if (isSelected) FenixAccentViolet else FenixBorderDark
    val borderWidth = if (isSelected) 2.dp else 1.dp

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF15141A),
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(228.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Card Top Header (Favicon + Title + Close X)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FenixSurfaceDark)
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (tab.isBlank) {
                    FenixFoxEmblem(isPrivate = tab.isPrivate, modifier = Modifier.size(16.dp))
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
                    fontStyle = FontStyle.Italic,
                    color = FenixTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_tab),
                        tint = FenixTextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Styled Page Thumbnail Preview
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = if (tab.isPrivate) {
                                listOf(Color(0xFF1E142C), Color(0xFF14111A))
                            } else {
                                listOf(Color(0xFF1E1D24), Color(0xFF141319))
                            },
                        ),
                    )
                    .padding(12.dp),
            ) {
                if (tab.isBlank) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FenixFoxEmblem(isPrivate = tab.isPrivate, modifier = Modifier.size(38.dp))
                        Text(
                            text = if (tab.isPrivate) "Private Home" else stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelSmall,
                            color = FenixTextSecondary,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SiteFavicon(
                                mozillaCore = mozillaCore,
                                url = tab.url,
                                label = cardTitle,
                                isPrivate = tab.isPrivate,
                                size = 26.dp,
                                cornerRadius = 6.dp,
                            )
                            Text(
                                text = host,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF8AB4F8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = cardTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = FenixTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        HorizontalDivider(color = FenixBorderDark.copy(alpha = 0.45f), thickness = 1.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(8.dp)
                                .background(FenixSurfaceRaised.copy(alpha = 0.6f), RoundedCornerShape(4.dp)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.60f)
                                .height(8.dp)
                                .background(FenixSurfaceRaised.copy(alpha = 0.4f), RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }
    }
}
