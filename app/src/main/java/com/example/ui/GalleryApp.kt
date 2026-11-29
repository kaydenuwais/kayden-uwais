package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import com.example.R
import com.example.data.MediaAccessState
import com.example.data.MediaPermissions
import com.example.ui.components.AlbumsGridScreen
import com.example.ui.components.MediaGridScreen
import com.example.ui.components.MediaInfoSheet
import com.example.ui.components.OneUiNavigationBar
import com.example.ui.components.OneUiNavigationRail
import com.example.ui.components.OneUiPinnedTopBar
import com.example.ui.components.OneUiSelectionActionBar
import com.example.ui.components.PermissionScreen
import com.example.ui.components.rememberHeaderCollapseProgress
import com.example.ui.viewer.MediaViewerOverlay

@Composable
fun GalleryApp(
    viewModel: GalleryViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var hasRequestedPermissions by rememberSaveable { mutableStateOf(false) }

    val imageLoader = remember(context.applicationContext) {
        ImageLoader.Builder(context.applicationContext)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasRequestedPermissions = true
        viewModel.refreshPermissionsAndMedia()
    }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onDeleteConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndMedia()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is GalleryEvent.LaunchDeleteConsent -> {
                    val req = IntentSenderRequest.Builder(event.request.intentSender).build()
                    deleteConsentLauncher.launch(req)
                }
                is GalleryEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    if (uiState.accessState == MediaAccessState.NONE) {
        val showSettingsFallback = hasRequestedPermissions &&
            !MediaPermissions.shouldShowRationale(activity)
        PermissionScreen(
            showSettingsFallback = showSettingsFallback,
            onRequestPermission = {
                permissionLauncher.launch(MediaPermissions.requiredPermissions())
            },
            onOpenSettings = {
                MediaPermissions.openAppSettings(context)
            }
        )
        return
    }

    val picturesGridState = rememberLazyGridState()
    val albumsGridState = rememberLazyGridState()
    val albumDetailGridState = rememberLazyGridState()

    // Back handlers for nested UI states
    if (uiState.viewerState == null && uiState.isSelectionMode) {
        BackHandler { viewModel.clearSelection() }
    } else if (uiState.viewerState == null && uiState.selectedAlbum != null) {
        BackHandler { viewModel.closeAlbum() }
    } else if (uiState.viewerState == null && uiState.activeTab == GalleryTab.ALBUMS) {
        BackHandler { viewModel.selectTab(GalleryTab.PICTURES) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && !uiState.isSelectionMode) {
                OneUiNavigationRail(
                    activeTab = uiState.activeTab,
                    onSelectTab = viewModel::selectTab
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    AnimatedContent(
                        targetState = uiState.isSelectionMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "bottomBarTransition"
                    ) { selecting ->
                        if (selecting) {
                            OneUiSelectionActionBar(
                                onShareClick = viewModel::shareSelected,
                                onDeleteClick = viewModel::requestDeleteSelected
                            )
                        } else if (!useRail) {
                            OneUiNavigationBar(
                                activeTab = uiState.activeTab,
                                onSelectTab = viewModel::selectTab
                            )
                        }
                    }
                }
            ) { innerPadding ->
                val contentBottomPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())

                val isAlbumDetail = uiState.selectedAlbum != null
                val activeGridState = when {
                    isAlbumDetail -> albumDetailGridState
                    uiState.activeTab == GalleryTab.PICTURES -> picturesGridState
                    else -> albumsGridState
                }
                val collapseProgress = rememberHeaderCollapseProgress(activeGridState)

                val topTitle = when {
                    isAlbumDetail -> uiState.selectedAlbum!!.name
                    uiState.activeTab == GalleryTab.PICTURES -> stringResource(R.string.pictures_header)
                    else -> stringResource(R.string.albums_header)
                }

                val currentScopeItems = if (isAlbumDetail) uiState.albumMedia else uiState.filteredMedia
                val showGridControls = isAlbumDetail || uiState.activeTab == GalleryTab.PICTURES

                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        isAlbumDetail -> {
                            val album = uiState.selectedAlbum!!
                            MediaGridScreen(
                                title = album.name,
                                subtitle = formatCountSummary(
                                    photos = uiState.albumMedia.count { !it.isVideo },
                                    videos = uiState.albumMedia.count { it.isVideo }
                                ),
                                sections = uiState.albumSections,
                                allScopeItems = uiState.albumMedia,
                                gridColumns = uiState.gridColumns,
                                gridState = albumDetailGridState,
                                collapseProgress = collapseProgress,
                                imageLoader = imageLoader,
                                isLoading = uiState.isLoading,
                                accessState = uiState.accessState,
                                selectedIds = uiState.selectedIds,
                                bottomPadding = contentBottomPadding,
                                onGridColumnsChanged = viewModel::setGridColumns,
                                onManageAccessClick = {
                                    permissionLauncher.launch(MediaPermissions.requiredPermissions())
                                },
                                onItemClick = { item ->
                                    if (uiState.isSelectionMode) {
                                        viewModel.toggleSelection(item.id)
                                    } else {
                                        viewModel.openViewer(item, uiState.albumMedia)
                                    }
                                },
                                onItemLongClick = { item ->
                                    viewModel.enterSelectionWith(item.id)
                                }
                            )
                        }

                        uiState.activeTab == GalleryTab.PICTURES -> {
                            MediaGridScreen(
                                title = stringResource(R.string.pictures_header),
                                subtitle = formatCountSummary(
                                    photos = uiState.photoCount,
                                    videos = uiState.videoCount
                                ),
                                sections = uiState.pictureSections,
                                allScopeItems = uiState.filteredMedia,
                                gridColumns = uiState.gridColumns,
                                gridState = picturesGridState,
                                collapseProgress = collapseProgress,
                                imageLoader = imageLoader,
                                isLoading = uiState.isLoading,
                                accessState = uiState.accessState,
                                selectedIds = uiState.selectedIds,
                                bottomPadding = contentBottomPadding,
                                activeFilter = uiState.mediaFilter,
                                onFilterSelected = viewModel::setMediaFilter,
                                onGridColumnsChanged = viewModel::setGridColumns,
                                onManageAccessClick = {
                                    permissionLauncher.launch(MediaPermissions.requiredPermissions())
                                },
                                onItemClick = { item ->
                                    if (uiState.isSelectionMode) {
                                        viewModel.toggleSelection(item.id)
                                    } else {
                                        viewModel.openViewer(item, uiState.filteredMedia)
                                    }
                                },
                                onItemLongClick = { item ->
                                    viewModel.enterSelectionWith(item.id)
                                }
                            )
                        }

                        else -> {
                            AlbumsGridScreen(
                                title = stringResource(R.string.albums_header),
                                subtitle = "${uiState.albums.size} albums · ${uiState.allMedia.size} items",
                                albums = uiState.albums,
                                albumGridColumns = uiState.albumGridColumns,
                                gridState = albumsGridState,
                                collapseProgress = collapseProgress,
                                imageLoader = imageLoader,
                                isLoading = uiState.isLoading,
                                accessState = uiState.accessState,
                                bottomPadding = contentBottomPadding,
                                onAlbumColumnsChanged = viewModel::setAlbumGridColumns,
                                onManageAccessClick = {
                                    permissionLauncher.launch(MediaPermissions.requiredPermissions())
                                },
                                onAlbumClick = viewModel::openAlbum
                            )
                        }
                    }

                    OneUiPinnedTopBar(
                        title = topTitle,
                        collapseProgress = collapseProgress,
                        isSelectionMode = uiState.isSelectionMode,
                        selectedCount = uiState.selectedIds.size,
                        showBackButton = isAlbumDetail,
                        showGridToggle = true,
                        gridColumns = if (showGridControls) uiState.gridColumns else uiState.albumGridColumns,
                        showSelectAction = showGridControls && currentScopeItems.isNotEmpty(),
                        onBackClick = viewModel::closeAlbum,
                        onGridCycleClick = if (showGridControls) {
                            viewModel::cycleGridColumns
                        } else {
                            viewModel::cycleAlbumGridColumns
                        },
                        onEnterSelectionClick = {
                            currentScopeItems.firstOrNull()?.let { first ->
                                viewModel.enterSelectionWith(first.id)
                            }
                        },
                        onSelectAllClick = viewModel::selectAllInCurrentScope,
                        onCancelSelectionClick = viewModel::clearSelection
                    )
                }
            }
        }

        // Full-screen pinch-to-zoom & Media3 video viewer overlay
        AnimatedVisibility(
            visible = uiState.viewerState != null,
            enter = fadeIn() + scaleIn(initialScale = 0.96f),
            exit = fadeOut() + scaleOut(targetScale = 0.96f)
        ) {
            uiState.viewerState?.let { viewer ->
                MediaViewerOverlay(
                    items = viewer.items,
                    initialIndex = viewer.initialIndex,
                    imageLoader = imageLoader,
                    onClose = viewModel::closeViewer,
                    onPageChanged = viewModel::updateViewerIndex,
                    onShare = { item -> viewModel.shareItems(listOf(item)) },
                    onDelete = { item -> viewModel.requestDelete(listOf(item)) },
                    onShowInfo = viewModel::showInfoSheet
                )
            }
        }

        // Info details bottom sheet
        uiState.infoSheetItem?.let { item ->
            MediaInfoSheet(
                item = item,
                onDismiss = viewModel::dismissInfoSheet
            )
        }

        // Pre-Android 11 confirmation dialog (Android 11+ uses native MediaStore system dialog)
        uiState.pendingLegacyDeleteItems?.let { itemsToDelete ->
            AlertDialog(
                onDismissRequest = viewModel::dismissLegacyDeleteConfirmation,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                title = {
                    Text(
                        text = stringResource(R.string.delete_confirm_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    val message = if (itemsToDelete.size == 1) {
                        stringResource(R.string.delete_confirm_single)
                    } else {
                        stringResource(R.string.delete_confirm_multi, itemsToDelete.size)
                    }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmLegacyDelete) {
                        Text(
                            text = stringResource(R.string.delete_action),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissLegacyDeleteConfirmation) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    }
}

private fun formatCountSummary(photos: Int, videos: Int): String {
    val parts = buildList {
        if (photos > 0 || videos == 0) {
            add(if (photos == 1) "1 photo" else "$photos photos")
        }
        if (videos > 0) {
            add(if (videos == 1) "1 video" else "$videos videos")
        }
    }
    return parts.joinToString(" · ")
}
