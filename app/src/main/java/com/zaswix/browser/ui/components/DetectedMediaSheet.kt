package com.zaswix.browser.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zaswix.browser.R
import com.zaswix.browser.data.DetectedMedia
import com.zaswix.browser.data.DetectedMediaType
import com.zaswix.browser.data.HlsVariant
import com.zaswix.browser.engine.YtDlpDownloadOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Draggable edge-snapping floating media download button rendered over the GeckoView viewport.
 * Semi-transparent when idle; spins smoothly like a refresh indicator during yt-dlp metadata extraction;
 * tap opens DetectedMediaSheet, long-press hides for the current site.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingMediaDownloadButton(
    downloadableCount: Int,
    snapRight: Boolean,
    verticalFraction: Float,
    onPositionChanged: (snapRight: Boolean, verticalFraction: Float) -> Unit,
    onClick: () -> Unit,
    onLongPressHideForSite: () -> Unit,
    modifier: Modifier = Modifier,
    isExtracting: Boolean = false,
) {
    val density = LocalDensity.current
    val buttonSizeDp = 52.dp
    val edgeMarginDp = 12.dp

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val buttonSizePx = with(density) { buttonSizeDp.toPx() }
        val edgeMarginPx = with(density) { edgeMarginDp.toPx() }
        val bottomDockClearancePx = with(density) { 16.dp.toPx() }

        val minX = edgeMarginPx
        val maxX = (widthPx - buttonSizePx - edgeMarginPx).coerceAtLeast(minX)
        val minY = edgeMarginPx
        val maxY = (heightPx - buttonSizePx - bottomDockClearancePx).coerceAtLeast(minY)

        var isDragging by remember { mutableStateOf(false) }
        var dragX by remember { mutableFloatStateOf(if (snapRight) maxX else minX) }
        var dragY by remember { mutableFloatStateOf(minY + (maxY - minY) * verticalFraction.coerceIn(0f, 1f)) }

        LaunchedEffect(snapRight, verticalFraction, widthPx, heightPx) {
            if (!isDragging) {
                dragX = if (snapRight) maxX else minX
                dragY = minY + (maxY - minY) * verticalFraction.coerceIn(0f, 1f)
            }
        }

        val targetX = if (isDragging) dragX else if (snapRight) maxX else minX
        val animatedX by animateFloatAsState(targetValue = targetX, label = "media_fab_snap_x")
        val animatedY by animateFloatAsState(targetValue = dragY, label = "media_fab_snap_y")

        val idleAlpha = if (isDragging || isExtracting) 1f else 0.72f

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = animatedX.roundToInt(),
                        y = animatedY.coerceIn(minY, maxY).roundToInt(),
                    )
                }
                .size(buttonSizeDp)
                .alpha(idleAlpha)
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragX = (dragX + dragAmount.x).coerceIn(minX, maxX)
                            dragY = (dragY + dragAmount.y).coerceIn(minY, maxY)
                        },
                        onDragEnd = {
                            val centerX = dragX + buttonSizePx / 2f
                            val nextSnapRight = centerX >= widthPx / 2f
                            val nextFraction = if (maxY > minY) {
                                ((dragY - minY) / (maxY - minY)).coerceIn(0.12f, 0.85f)
                            } else {
                                0.72f
                            }
                            dragX = if (nextSnapRight) maxX else minX
                            isDragging = false
                            onPositionChanged(nextSnapRight, nextFraction)
                        },
                        onDragCancel = { isDragging = false },
                    )
                }
                .testTag("floating_media_download_button"),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongPressHideForSite,
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isExtracting) {
                        val spinTransition = rememberInfiniteTransition(label = "media_fab_spin")
                        val spinAngle by spinTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 900, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart,
                            ),
                            label = "media_fab_spin_angle",
                        )
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxSize().padding(3.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.detected_media_loading_qualities),
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(spinAngle),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.cd_floating_media_download),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            if (downloadableCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (downloadableCount > 9) "9+" else downloadableCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetectedMediaSheet(
    items: List<DetectedMedia>,
    onDismiss: () -> Unit,
    onDownloadMedia: (DetectedMedia, HlsVariant?, YtDlpDownloadOptions) -> Unit,
    onCopyLink: (String) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    engineStatus: String = "yt-dlp (Python 3.12)",
    otaButtonLabel: String = "OTA Update",
    otaUpdateStatus: String? = null,
    isUpdatingExtractor: Boolean = false,
    onOtaUpdate: () -> Unit = {},
    onRefreshMetadata: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasYtDlpMedia = remember(items) { items.any { it.mediaType == DetectedMediaType.YTDLP } }
    val isExtractingAny = remember(items) { items.any { it.isEnrichingFormats } }
    val refreshTransition = rememberInfiniteTransition(label = "sheet_refresh_spin")
    val refreshAngle by refreshTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheet_refresh_spin_angle",
    )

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.detected_media_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (hasYtDlpMedia) {
                    IconButton(
                        onClick = onRefreshMetadata,
                        enabled = !isExtractingAny,
                        modifier = Modifier.testTag("detected_media_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.detected_media_refresh),
                            tint = if (isExtractingAny) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = if (isExtractingAny) {
                                Modifier.rotate(refreshAngle)
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }

            if (isExtractingAny) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }

            if (hasYtDlpMedia) {
                YtDlpOtaCard(
                    engineStatus = engineStatus,
                    otaButtonLabel = otaButtonLabel,
                    otaUpdateStatus = otaUpdateStatus,
                    isUpdatingExtractor = isUpdatingExtractor,
                    onOtaUpdate = onOtaUpdate,
                    compact = true,
                    testTagPrefix = "detected_media_ota",
                )
            }

            if (items.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.detected_media_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .testTag("detected_media_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items = items, key = { it.id }) { media ->
                        DetectedMediaRow(
                            media = media,
                            onDownload = { variant, options -> onDownloadMedia(media, variant, options) },
                            onCopyLink = { onCopyLink(media.url) },
                            onOpenInNewTab = { onOpenInNewTab(media.url) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectedMediaRow(
    media: DetectedMedia,
    onDownload: (HlsVariant?, YtDlpDownloadOptions) -> Unit,
    onCopyLink: () -> Unit,
    onOpenInNewTab: () -> Unit,
) {
    val context = LocalContext.current
    var selectedVariant by remember(media.id, media.hlsVariants) {
        mutableStateOf(media.hlsVariants.firstOrNull())
    }
    var showQualityMenu by remember { mutableStateOf(false) }

    // YTDLnis-inspired multi-audio dubbed tracks state (defaults to Original / first track).
    var selectedAudioLangs by remember(media.id, media.availableAudioTracks) {
        val defaultLang = media.availableAudioTracks.firstOrNull { it.isDefault }?.languageCode
            ?: media.availableAudioTracks.firstOrNull()?.languageCode
        mutableStateOf(if (defaultLang != null) setOf(defaultLang) else emptySet())
    }
    val hasMultiAudio = media.availableAudioTracks.size >= 2
    val selectedAudioTracks = remember(media.availableAudioTracks, selectedAudioLangs) {
        media.availableAudioTracks.filter { selectedAudioLangs.contains(it.languageCode) }
    }

    // YTDLnis-inspired extraction options (CC subtitles, thumbnail embed, clip trim range).
    var includeSubtitles by remember(media.id) { mutableStateOf(false) }
    var selectedSubtitleLang by remember(media.id) { mutableStateOf("en,.*-orig") }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var embedThumbnail by remember(media.id) { mutableStateOf(true) }
    var trimEnabled by remember(media.id) { mutableStateOf(false) }
    var forceKeyframes by remember(media.id) { mutableStateOf(false) }

    val durationFloat = media.durationSeconds.toFloat().let { if (it > 1f) it else 0f }
    var trimStartSec by remember(media.id, durationFloat) { mutableFloatStateOf(0f) }
    var trimEndSec by remember(media.id, durationFloat) {
        mutableFloatStateOf(if (durationFloat > 1f) durationFloat else 30f)
    }
    var startInputText by remember(media.id, durationFloat) { mutableStateOf("00:00") }
    var endInputText by remember(media.id, durationFloat) {
        mutableStateOf(formatDurationSeconds(if (durationFloat > 1f) durationFloat.toDouble() else 30.0))
    }

    val isAudioSelection = selectedVariant?.audioFormat?.isNotBlank() == true
    val isYtDlp = media.mediaType == DetectedMediaType.YTDLP

    val clipDurationSec = (trimEndSec - trimStartSec).coerceAtLeast(0f)
    val isPartialTrim = trimEnabled && clipDurationSec >= 1f &&
        (trimStartSec > 0.5f || (durationFloat > 1f && trimEndSec < durationFloat - 0.5f) || durationFloat <= 1f)

    val rawSelectedBytes = when {
        hasMultiAudio && isAudioSelection -> {
            selectedAudioTracks.firstOrNull()?.sizeBytes?.takeIf { it > 0L }
                ?: selectedVariant?.estimatedSizeBytes?.takeIf { it > 0L }
                ?: media.contentLength.takeIf { it > 0L }
                ?: -1L
        }
        hasMultiAudio && !isAudioSelection -> {
            val baseBytes = selectedVariant?.estimatedSizeBytes?.takeIf { it > 0L }
                ?: media.contentLength.takeIf { it > 0L }
                ?: -1L
            val extraAudioBytes = selectedAudioTracks.drop(1).sumOf { it.sizeBytes.coerceAtLeast(0L) }
            if (baseBytes > 0L) baseBytes + extraAudioBytes else -1L
        }
        else -> {
            selectedVariant?.estimatedSizeBytes?.takeIf { it > 0L }
                ?: media.contentLength.takeIf { it > 0L }
                ?: -1L
        }
    }
    val effectiveSizeBytes = if (rawSelectedBytes > 0L && isPartialTrim && durationFloat > 1f) {
        ((rawSelectedBytes.toDouble() * (clipDurationSec / durationFloat).coerceIn(0.02f, 1f))).toLong()
    } else {
        rawSelectedBytes
    }

    val metaLabel = remember(effectiveSizeBytes, media.durationSeconds, isPartialTrim, clipDurationSec) {
        val parts = mutableListOf<String>()
        if (effectiveSizeBytes > 0L) {
            val prefix = if (isPartialTrim) "Clip ~" else ""
            parts.add("$prefix${Formatter.formatShortFileSize(context, effectiveSizeBytes)}")
        }
        if (isPartialTrim && clipDurationSec > 0f) {
            parts.add(formatDurationSeconds(clipDurationSec.toDouble()))
        } else if (media.durationSeconds > 0.0) {
            parts.add(formatDurationSeconds(media.durationSeconds))
        }
        if (parts.isEmpty()) {
            context.getString(R.string.detected_media_size_unknown)
        } else {
            parts.joinToString("  •  ")
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detected_media_item_${media.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaPosterThumbnail(
                    posterUrl = media.poster,
                    isAudio = media.mediaType == DetectedMediaType.MP3 || media.mediaType == DetectedMediaType.AUDIO,
                    durationLabel = if (media.durationSeconds > 0.0) formatDurationSeconds(media.durationSeconds) else "",
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = media.mediaType.chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = metaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (media.drm) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.detected_media_protected),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            } else {
                if (media.hlsVariants.isNotEmpty()) {
                    if (media.isEnrichingFormats) {
                        Text(
                            text = stringResource(R.string.detected_media_loading_qualities),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else if (media.enrichmentError.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.detected_media_enrichment_hint, media.enrichmentError),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box {
                        OutlinedButton(
                            onClick = { showQualityMenu = true },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${stringResource(R.string.detected_media_quality_label)}: ${selectedVariant?.label.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = showQualityMenu,
                            onDismissRequest = { showQualityMenu = false },
                        ) {
                            media.hlsVariants.forEach { variant ->
                                DropdownMenuItem(
                                    text = { Text(variant.label) },
                                    onClick = {
                                        selectedVariant = variant
                                        showQualityMenu = false
                                    },
                                )
                            }
                        }
                    }
                }

                if (isYtDlp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isAudioSelection) {
                            FilterChip(
                                selected = includeSubtitles,
                                onClick = { includeSubtitles = !includeSubtitles },
                                label = {
                                    Text(
                                        text = stringResource(R.string.detected_media_cc_label),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ClosedCaption,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                        FilterChip(
                            selected = embedThumbnail,
                            onClick = { embedThumbnail = !embedThumbnail },
                            label = {
                                Text(
                                    text = stringResource(R.string.detected_media_thumb_label),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                        FilterChip(
                            selected = trimEnabled,
                            onClick = { trimEnabled = !trimEnabled },
                            label = {
                                Text(
                                    text = stringResource(R.string.detected_media_trim_label),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCut,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }

                    AnimatedVisibility(visible = includeSubtitles && !isAudioSelection) {
                        val subtitleOptions = remember(media.availableSubtitles) {
                            buildList {
                                add("en,.*-orig" to context.getString(R.string.detected_media_cc_auto))
                                add("all" to context.getString(R.string.detected_media_cc_all))
                                media.availableSubtitles.forEach { code ->
                                    add(code to code.uppercase(Locale.US))
                                }
                            }.distinctBy { it.first }
                        }
                        val activeLabel = subtitleOptions.firstOrNull { it.first == selectedSubtitleLang }?.second
                            ?: selectedSubtitleLang
                        Box {
                            OutlinedButton(
                                onClick = { showSubtitleMenu = true },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "CC Language: $activeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(
                                expanded = showSubtitleMenu,
                                onDismissRequest = { showSubtitleMenu = false },
                            ) {
                                subtitleOptions.forEach { (code, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            selectedSubtitleLang = code
                                            showSubtitleMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = isYtDlp && hasMultiAudio) {
                        val effectiveSelected = if (isAudioSelection) {
                            selectedAudioTracks.take(1)
                        } else {
                            selectedAudioTracks
                        }
                        val allSelected = !isAudioSelection &&
                            effectiveSelected.size == media.availableAudioTracks.size
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detected_media_audio_tracks_card"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (isAudioSelection) {
                                            stringResource(R.string.detected_media_audio_tracks_single)
                                        } else {
                                            stringResource(R.string.detected_media_audio_tracks_title, effectiveSelected.size)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!isAudioSelection) {
                                        FilterChip(
                                            selected = allSelected,
                                            onClick = {
                                                selectedAudioLangs = if (allSelected) {
                                                    val def = media.availableAudioTracks.firstOrNull { it.isDefault }?.languageCode
                                                        ?: media.availableAudioTracks.first().languageCode
                                                    setOf(def)
                                                } else {
                                                    media.availableAudioTracks.mapTo(linkedSetOf()) { it.languageCode }
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.detected_media_audio_tracks_all),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                            modifier = Modifier.testTag("detected_media_audio_all_chip"),
                                        )
                                    }
                                }
                                if (!isAudioSelection) {
                                    Text(
                                        text = stringResource(R.string.detected_media_audio_tracks_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    media.availableAudioTracks.forEach { track ->
                                        val isPicked = if (isAudioSelection) {
                                            effectiveSelected.firstOrNull()?.languageCode == track.languageCode
                                        } else {
                                            selectedAudioLangs.contains(track.languageCode)
                                        }
                                        val sizeHint = if (track.sizeBytes > 0L) {
                                            " • ${Formatter.formatShortFileSize(context, track.sizeBytes)}"
                                        } else {
                                            ""
                                        }
                                        FilterChip(
                                            selected = isPicked,
                                            onClick = {
                                                selectedAudioLangs = if (isAudioSelection) {
                                                    setOf(track.languageCode)
                                                } else {
                                                    val next = selectedAudioLangs.toMutableSet()
                                                    if (next.contains(track.languageCode)) {
                                                        if (next.size > 1) {
                                                            next.remove(track.languageCode)
                                                        }
                                                    } else {
                                                        next.add(track.languageCode)
                                                    }
                                                    next
                                                }
                                            },
                                            leadingIcon = if (isPicked) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            label = {
                                                Text(
                                                    text = "${track.label}$sizeHint",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.testTag("audio_track_chip_${track.languageCode}"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = trimEnabled) {
                        TrimVideoSectionCard(
                            posterUrl = media.poster,
                            durationSeconds = durationFloat,
                            trimStartSec = trimStartSec,
                            trimEndSec = trimEndSec,
                            startInputText = startInputText,
                            endInputText = endInputText,
                            estimatedClipBytes = effectiveSizeBytes,
                            forceKeyframes = forceKeyframes,
                            onRangeChanged = { newStart, newEnd ->
                                trimStartSec = newStart
                                trimEndSec = newEnd
                                startInputText = formatDurationSeconds(newStart.toDouble())
                                endInputText = formatDurationSeconds(newEnd.toDouble())
                            },
                            onStartTextChanged = { txt ->
                                startInputText = txt
                                parseTimeInputSeconds(txt)?.let { parsed ->
                                    trimStartSec = parsed.coerceAtLeast(0f).coerceAtMost((trimEndSec - 1f).coerceAtLeast(0f))
                                }
                            },
                            onEndTextChanged = { txt ->
                                endInputText = txt
                                parseTimeInputSeconds(txt)?.let { parsed ->
                                    val maxCap = if (durationFloat > 1f) durationFloat else 86400f
                                    trimEndSec = parsed.coerceIn((trimStartSec + 1f), maxCap)
                                }
                            },
                            onToggleForceKeyframes = { forceKeyframes = it },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val sectionRange = if (isPartialTrim) {
                                "${formatDurationSeconds(trimStartSec.toDouble())}-${formatDurationSeconds(trimEndSec.toDouble())}"
                            } else {
                                ""
                            }
                            val audioTrackSelectors = if (hasMultiAudio) {
                                val tracksToUse = if (isAudioSelection) {
                                    selectedAudioTracks.take(1)
                                } else {
                                    selectedAudioTracks
                                }
                                tracksToUse.map { it.formatSelector }
                            } else {
                                emptyList()
                            }
                            onDownload(
                                selectedVariant,
                                YtDlpDownloadOptions(
                                    includeSubtitles = includeSubtitles && !isAudioSelection,
                                    subtitleLanguages = selectedSubtitleLang,
                                    embedThumbnail = embedThumbnail,
                                    downloadSections = sectionRange,
                                    forceKeyframesAtCuts = forceKeyframes,
                                    audioTrackSelectors = audioTrackSelectors,
                                ),
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isPartialTrim) {
                                "${stringResource(R.string.detected_media_download)} (${formatDurationSeconds(clipDurationSec.toDouble())})"
                            } else {
                                stringResource(R.string.detected_media_download)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }

                    OutlinedButton(
                        onClick = onCopyLink,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.detected_media_copy_link),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenInNewTab,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.detected_media_open_tab),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrimVideoSectionCard(
    posterUrl: String,
    durationSeconds: Float,
    trimStartSec: Float,
    trimEndSec: Float,
    startInputText: String,
    endInputText: String,
    estimatedClipBytes: Long,
    forceKeyframes: Boolean,
    onRangeChanged: (Float, Float) -> Unit,
    onStartTextChanged: (String) -> Unit,
    onEndTextChanged: (String) -> Unit,
    onToggleForceKeyframes: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val bitmap by rememberRemoteBitmap(posterUrl)

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                            ),
                        ),
                )
                val clipSec = (trimEndSec - trimStartSec).coerceAtLeast(0f).toDouble()
                val sizeTag = if (estimatedClipBytes > 0L) {
                    " • ~${Formatter.formatShortFileSize(context, estimatedClipBytes)}"
                } else {
                    ""
                }
                Text(
                    text = "${formatDurationSeconds(trimStartSec.toDouble())} → ${formatDurationSeconds(trimEndSec.toDouble())} (${formatDurationSeconds(clipSec)})$sizeTag",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }

            if (durationSeconds > 1f) {
                RangeSlider(
                    value = trimStartSec.coerceIn(0f, durationSeconds)..trimEndSec.coerceIn(0f, durationSeconds),
                    onValueChange = { range ->
                        val nextStart = range.start.coerceAtMost((range.endInclusive - 1f).coerceAtLeast(0f))
                        val nextEnd = range.endInclusive.coerceAtLeast((nextStart + 1f).coerceAtMost(durationSeconds))
                        onRangeChanged(nextStart, nextEnd)
                    },
                    valueRange = 0f..durationSeconds,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = startInputText,
                    onValueChange = onStartTextChanged,
                    label = { Text("Start (MM:SS)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = endInputText,
                    onValueChange = onEndTextChanged,
                    label = { Text("End (MM:SS)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.detected_media_trim_exact),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Switch(
                    checked = forceKeyframes,
                    onCheckedChange = onToggleForceKeyframes,
                )
            }
        }
    }
}

@Composable
private fun rememberRemoteBitmap(posterUrl: String) =
    produceState<Bitmap?>(initialValue = null, key1 = posterUrl) {
        value = if (posterUrl.startsWith("http://", ignoreCase = true) ||
            posterUrl.startsWith("https://", ignoreCase = true)
        ) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(posterUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5_000
                        readTimeout = 5_000
                    }
                    try {
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { stream ->
                                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                BitmapFactory.decodeStream(stream, null, opts)
                            }
                        } else {
                            null
                        }
                    } finally {
                        runCatching { conn.disconnect() }
                    }
                }.getOrNull()
            }
        } else {
            null
        }
    }

@Composable
private fun MediaPosterThumbnail(
    posterUrl: String,
    isAudio: Boolean,
    durationLabel: String = "",
) {
    val bitmap by rememberRemoteBitmap(posterUrl)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(96.dp)
            .height(58.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isAudio) Icons.Rounded.AudioFile else Icons.Rounded.VideoFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (durationLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp),
                ) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

private fun parseTimeInputSeconds(raw: String): Float? {
    val parts = raw.trim().split(':').mapNotNull { it.toFloatOrNull() }
    return when (parts.size) {
        1 -> parts[0]
        2 -> parts[0] * 60f + parts[1]
        3 -> parts[0] * 3600f + parts[1] * 60f + parts[2]
        else -> null
    }
}

private fun formatDurationSeconds(seconds: Double): String {
    val total = seconds.roundToInt().coerceAtLeast(0)
    val hrs = total / 3600
    val mins = (total % 3600) / 60
    val secs = total % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
