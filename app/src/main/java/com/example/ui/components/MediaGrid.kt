package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.MediaAccessState
import com.example.data.MediaFilter
import com.example.data.MediaItem
import com.example.data.MediaSection
import com.example.data.formatDuration

@Composable
fun MediaGridScreen(
    title: String,
    subtitle: String,
    sections: List<MediaSection>,
    allScopeItems: List<MediaItem>,
    gridColumns: Int,
    gridState: LazyGridState,
    collapseProgress: Float,
    imageLoader: ImageLoader,
    isLoading: Boolean,
    accessState: MediaAccessState,
    selectedIds: Set<Long>,
    bottomPadding: PaddingValues,
    activeFilter: MediaFilter? = null,
    onFilterSelected: ((MediaFilter) -> Unit)? = null,
    onGridColumnsChanged: (Int) -> Unit,
    onManageAccessClick: () -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    val tileCorner = if (gridColumns >= 5) 4.dp else 8.dp
    val gridSpacing = if (gridColumns >= 5) 2.dp else 3.dp

    var targetPinchScale by remember { mutableFloatStateOf(1f) }
    val animatedPinchScale by animateFloatAsState(
        targetValue = targetPinchScale,
        animationSpec = spring(stiffness = 650f),
        label = "gridPinchScale"
    )

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(gridColumns),
        modifier = modifier
            .fillMaxSize()
            .pinchToZoomGrid(
                currentColumns = gridColumns,
                minColumns = 3,
                maxColumns = 6,
                onColumnsChanged = onGridColumnsChanged,
                onLiveScaleChanged = { targetPinchScale = it }
            )
            .testTag("media_grid"),
        contentPadding = PaddingValues(
            start = 4.dp,
            end = 4.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
        verticalArrangement = Arrangement.spacedBy(gridSpacing)
    ) {
        item(key = "header_block", span = { GridItemSpan(maxLineSpan) }) {
            OneUiExpandedHeader(
                title = title,
                subtitle = subtitle,
                collapseProgress = collapseProgress,
                accessState = accessState,
                onManageAccessClick = onManageAccessClick,
                activeFilter = activeFilter,
                onFilterSelected = onFilterSelected
            )
        }

        if (isLoading && allScopeItems.isEmpty()) {
            item(key = "loading_block", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (sections.isEmpty()) {
            item(key = "empty_block", span = { GridItemSpan(maxLineSpan) }) {
                EmptyGalleryState(
                    title = stringResource(R.string.empty_pictures_title),
                    subtitle = stringResource(R.string.empty_pictures_subtitle)
                )
            }
        } else {
            sections.forEach { section ->
                item(
                    key = "section_${section.key}",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = section.items.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(
                    items = section.items,
                    key = { it.id }
                ) { item ->
                    val isSelected = item.id in selectedIds
                    MediaGridTile(
                        item = item,
                        imageLoader = imageLoader,
                        cornerDp = tileCorner,
                        compactOverlay = gridColumns >= 5,
                        zoomTileScale = animatedPinchScale,
                        isSelectionMode = isSelectionMode,
                        isSelected = isSelected,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridTile(
    item: MediaItem,
    imageLoader: ImageLoader,
    cornerDp: androidx.compose.ui.unit.Dp,
    compactOverlay: Boolean,
    zoomTileScale: Float,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "tileScale"
    )
    val combinedScale = (selectionScale * zoomTileScale).coerceIn(0.75f, 1.0f)

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "tileBorder"
    )

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .scale(zoomTileScale)
            .clip(RoundedCornerShape(cornerDp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .testTag("media_tile_${item.id}")
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(item.uri)
                .crossfade(true)
                .size(360)
                .build(),
            imageLoader = imageLoader,
            contentDescription = item.displayName.ifBlank { stringResource(R.string.cd_media_thumbnail) },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(combinedScale / zoomTileScale.coerceAtLeast(0.01f))
                .clip(RoundedCornerShape(cornerDp))
                .then(
                    if (isSelected) {
                        Modifier.border(2.dp, borderColor, RoundedCornerShape(cornerDp))
                    } else {
                        Modifier
                    }
                )
        )

        if (item.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
                    .padding(horizontal = if (compactOverlay) 4.dp else 6.dp, vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (compactOverlay) 12.dp else 14.dp)
                    )
                    if (!compactOverlay && item.durationMillis > 0L) {
                        Text(
                            text = formatDuration(item.durationMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        if (isSelectionMode) {
            val badgeSize = if (compactOverlay) 18.dp else 22.dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(if (compactOverlay) 4.dp else 6.dp)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else Color.Black.copy(alpha = 0.45f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(if (compactOverlay) 11.dp else 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyGalleryState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
