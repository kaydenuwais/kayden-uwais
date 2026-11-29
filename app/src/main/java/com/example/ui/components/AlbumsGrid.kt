package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.MediaAccessState
import com.example.data.MediaAlbum

@Composable
fun AlbumsGridScreen(
    title: String,
    subtitle: String,
    albums: List<MediaAlbum>,
    albumGridColumns: Int,
    gridState: LazyGridState,
    collapseProgress: Float,
    imageLoader: ImageLoader,
    isLoading: Boolean,
    accessState: MediaAccessState,
    bottomPadding: PaddingValues,
    onAlbumColumnsChanged: (Int) -> Unit,
    onManageAccessClick: () -> Unit,
    onAlbumClick: (MediaAlbum) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetPinchScale by remember { mutableFloatStateOf(1f) }
    val animatedPinchScale by animateFloatAsState(
        targetValue = targetPinchScale,
        animationSpec = spring(stiffness = 650f),
        label = "albumPinchScale"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val minAdaptiveColumns = when {
            maxWidth >= 840.dp -> 5
            maxWidth >= 600.dp -> 4
            else -> 3
        }
        val maxAdaptiveColumns = (minAdaptiveColumns + 2).coerceAtMost(6)
        val effectiveColumns = albumGridColumns.coerceIn(minAdaptiveColumns, maxAdaptiveColumns)

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(effectiveColumns),
            modifier = Modifier
                .fillMaxSize()
                .pinchToZoomGrid(
                    currentColumns = effectiveColumns,
                    minColumns = minAdaptiveColumns,
                    maxColumns = maxAdaptiveColumns,
                    onColumnsChanged = onAlbumColumnsChanged,
                    onLiveScaleChanged = { targetPinchScale = it }
                )
                .testTag("albums_grid"),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(if (effectiveColumns >= 5) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "albums_header", span = { GridItemSpan(maxLineSpan) }) {
                OneUiExpandedHeader(
                    title = title,
                    subtitle = subtitle,
                    collapseProgress = collapseProgress,
                    accessState = accessState,
                    onManageAccessClick = onManageAccessClick
                )
            }

            if (isLoading && albums.isEmpty()) {
                item(key = "albums_loading", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else if (albums.isEmpty()) {
                item(key = "albums_empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyGalleryState(
                        title = stringResource(R.string.empty_albums_title),
                        subtitle = stringResource(R.string.empty_albums_subtitle)
                    )
                }
            } else {
                items(
                    items = albums,
                    key = { it.id }
                ) { album ->
                    AlbumCard(
                        album = album,
                        imageLoader = imageLoader,
                        zoomScale = animatedPinchScale,
                        compactMode = effectiveColumns >= 5,
                        onClick = { onAlbumClick(album) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumCard(
    album: MediaAlbum,
    imageLoader: ImageLoader,
    zoomScale: Float,
    compactMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(if (compactMode) 12.dp else 16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .scale(zoomScale)
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("album_card_${album.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(cardShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(album.coverUri)
                    .crossfade(true)
                    .size(360)
                    .build(),
                imageLoader = imageLoader,
                contentDescription = "${album.name} ${stringResource(R.string.cd_album_cover)}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.55f)
                            )
                        )
                    )
            )

            if (album.isVirtualVideos || album.videoCount > 0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        if (!album.isVirtualVideos && !compactMode) {
                            Text(
                                text = album.videoCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = album.name,
            style = if (compactMode) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = album.itemCount.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
