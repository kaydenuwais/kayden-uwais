package com.example.ui

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.DeleteOutcome
import com.example.data.MediaAccessState
import com.example.data.MediaAlbum
import com.example.data.MediaFilter
import com.example.data.MediaItem
import com.example.data.MediaPermissions
import com.example.data.MediaSection
import com.example.data.MediaStoreRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GalleryTab {
    PICTURES,
    ALBUMS
}

data class ViewerState(
    val items: List<MediaItem>,
    val initialIndex: Int
)

data class PendingIntentSenderDelete(
    val intentSender: IntentSender,
    val retryAfterConsent: Boolean,
    val pendingUris: List<Uri>,
    val totalRequestedCount: Int
)

data class GalleryUiState(
    val accessState: MediaAccessState = MediaAccessState.NONE,
    val isLoading: Boolean = false,
    val activeTab: GalleryTab = GalleryTab.PICTURES,
    val mediaFilter: MediaFilter = MediaFilter.ALL,
    val gridColumns: Int = 3,
    val albumGridColumns: Int = 3,
    val allMedia: List<MediaItem> = emptyList(),
    val filteredMedia: List<MediaItem> = emptyList(),
    val pictureSections: List<MediaSection> = emptyList(),
    val albums: List<MediaAlbum> = emptyList(),
    val selectedAlbum: MediaAlbum? = null,
    val albumMedia: List<MediaItem> = emptyList(),
    val albumSections: List<MediaSection> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val viewerState: ViewerState? = null,
    val infoSheetItem: MediaItem? = null,
    val pendingLegacyDeleteItems: List<MediaItem>? = null
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val photoCount: Int get() = allMedia.count { !it.isVideo }
    val videoCount: Int get() = allMedia.count { it.isVideo }
}

sealed interface GalleryEvent {
    data class LaunchDeleteConsent(val request: PendingIntentSenderDelete) : GalleryEvent
    data class ShowMessage(val message: String) : GalleryEvent
}

@OptIn(FlowPreview::class)
class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MediaStoreRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GalleryEvent>()
    val events: SharedFlow<GalleryEvent> = _events.asSharedFlow()

    private var observingMedia = false
    private var activeConsentRequest: PendingIntentSenderDelete? = null

    init {
        refreshPermissionsAndMedia()
    }

    fun refreshPermissionsAndMedia() {
        val context = getApplication<Application>()
        val access = MediaPermissions.checkAccessState(context)
        _uiState.update { it.copy(accessState = access) }

        if (access != MediaAccessState.NONE) {
            startMediaObserverIfNeeded()
            loadMedia()
        } else {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    allMedia = emptyList(),
                    filteredMedia = emptyList(),
                    pictureSections = emptyList(),
                    albums = emptyList(),
                    selectedAlbum = null,
                    albumMedia = emptyList(),
                    albumSections = emptyList(),
                    selectedIds = emptySet(),
                    viewerState = null
                )
            }
        }
    }

    private fun startMediaObserverIfNeeded() {
        if (observingMedia) return
        observingMedia = true
        viewModelScope.launch {
            repository.observeMediaChanges()
                .debounce(350L)
                .collect {
                    if (_uiState.value.accessState != MediaAccessState.NONE) {
                        loadMedia(showSpinner = false)
                    }
                }
        }
    }

    fun loadMedia(showSpinner: Boolean = _uiState.value.allMedia.isEmpty()) {
        viewModelScope.launch {
            if (showSpinner) {
                _uiState.update { it.copy(isLoading = true) }
            }
            val items = repository.loadAllMedia()
            val videosLabel = getApplication<Application>().getString(R.string.album_all_videos)
            val albums = repository.buildAlbums(items, videosLabel)

            _uiState.update { current ->
                val filtered = applyFilter(items, current.mediaFilter)
                val pictureSections = repository.groupIntoSections(filtered)

                val updatedSelectedAlbum = current.selectedAlbum?.let { prev ->
                    albums.find { it.id == prev.id }
                }
                val albumMedia = if (updatedSelectedAlbum != null) {
                    mediaForAlbum(items, updatedSelectedAlbum)
                } else {
                    emptyList()
                }
                val albumSections = repository.groupIntoSections(albumMedia)

                val validIds = items.mapTo(HashSet()) { it.id }
                val cleanedSelection = current.selectedIds.intersect(validIds)

                val updatedViewer = current.viewerState?.let { viewer ->
                    val remaining = viewer.items.mapNotNull { old ->
                        items.find { it.id == old.id }
                    }
                    if (remaining.isEmpty()) {
                        null
                    } else {
                        ViewerState(
                            items = remaining,
                            initialIndex = viewer.initialIndex.coerceIn(0, remaining.lastIndex)
                        )
                    }
                }

                current.copy(
                    isLoading = false,
                    allMedia = items,
                    filteredMedia = filtered,
                    pictureSections = pictureSections,
                    albums = albums,
                    selectedAlbum = updatedSelectedAlbum,
                    albumMedia = albumMedia,
                    albumSections = albumSections,
                    selectedIds = cleanedSelection,
                    viewerState = updatedViewer
                )
            }
        }
    }

    fun selectTab(tab: GalleryTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                selectedAlbum = if (tab == GalleryTab.PICTURES) null else it.selectedAlbum,
                selectedIds = emptySet()
            )
        }
    }

    fun setMediaFilter(filter: MediaFilter) {
        _uiState.update { current ->
            val filtered = applyFilter(current.allMedia, filter)
            current.copy(
                mediaFilter = filter,
                filteredMedia = filtered,
                pictureSections = repository.groupIntoSections(filtered),
                selectedIds = emptySet()
            )
        }
    }

    fun setGridColumns(columns: Int) {
        val clamped = columns.coerceIn(3, 6)
        _uiState.update { it.copy(gridColumns = clamped) }
    }

    fun cycleGridColumns() {
        _uiState.update { current ->
            val next = when (current.gridColumns) {
                3 -> 4
                4 -> 5
                5 -> 6
                else -> 3
            }
            current.copy(gridColumns = next)
        }
    }

    fun setAlbumGridColumns(columns: Int) {
        val clamped = columns.coerceIn(3, 5)
        _uiState.update { it.copy(albumGridColumns = clamped) }
    }

    fun cycleAlbumGridColumns() {
        _uiState.update { current ->
            val next = when (current.albumGridColumns) {
                3 -> 4
                4 -> 5
                else -> 3
            }
            current.copy(albumGridColumns = next)
        }
    }

    fun openAlbum(album: MediaAlbum) {
        _uiState.update { current ->
            val items = mediaForAlbum(current.allMedia, album)
            current.copy(
                selectedAlbum = album,
                albumMedia = items,
                albumSections = repository.groupIntoSections(items),
                selectedIds = emptySet()
            )
        }
    }

    fun closeAlbum() {
        _uiState.update {
            it.copy(
                selectedAlbum = null,
                albumMedia = emptyList(),
                albumSections = emptyList(),
                selectedIds = emptySet()
            )
        }
    }

    fun openViewer(item: MediaItem, scopeItems: List<MediaItem>) {
        val index = scopeItems.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
        _uiState.update {
            it.copy(viewerState = ViewerState(items = scopeItems, initialIndex = index))
        }
    }

    fun updateViewerIndex(index: Int) {
        _uiState.update { current ->
            val viewer = current.viewerState ?: return@update current
            current.copy(
                viewerState = viewer.copy(
                    initialIndex = index.coerceIn(0, (viewer.items.size - 1).coerceAtLeast(0))
                )
            )
        }
    }

    fun closeViewer() {
        _uiState.update { it.copy(viewerState = null, infoSheetItem = null) }
    }

    fun toggleSelection(itemId: Long) {
        _uiState.update { current ->
            val updated = current.selectedIds.toMutableSet()
            if (!updated.add(itemId)) {
                updated.remove(itemId)
            }
            current.copy(selectedIds = updated)
        }
    }

    fun enterSelectionWith(itemId: Long) {
        _uiState.update { current ->
            current.copy(selectedIds = current.selectedIds + itemId)
        }
    }

    fun selectAllInCurrentScope() {
        _uiState.update { current ->
            val scope = if (current.selectedAlbum != null) current.albumMedia else current.filteredMedia
            current.copy(selectedIds = scope.mapTo(HashSet()) { it.id })
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun showInfoSheet(item: MediaItem) {
        _uiState.update { it.copy(infoSheetItem = item) }
    }

    fun dismissInfoSheet() {
        _uiState.update { it.copy(infoSheetItem = null) }
    }

    fun shareItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val app = getApplication<Application>()
        val ok = repository.shareMedia(items, app.getString(R.string.share_chooser_title))
        if (!ok) {
            viewModelScope.launch {
                _events.emit(GalleryEvent.ShowMessage(app.getString(R.string.msg_share_failed)))
            }
        }
    }

    fun shareSelected() {
        val items = currentSelectedItems()
        shareItems(items)
    }

    fun requestDeleteSelected() {
        val items = currentSelectedItems()
        if (items.isNotEmpty()) {
            requestDelete(items)
        }
    }

    fun requestDelete(items: List<MediaItem>) {
        if (items.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+ shows the system MediaStore confirmation dialog directly
            executeDelete(items)
        } else {
            _uiState.update { it.copy(pendingLegacyDeleteItems = items) }
        }
    }

    fun dismissLegacyDeleteConfirmation() {
        _uiState.update { it.copy(pendingLegacyDeleteItems = null) }
    }

    fun confirmLegacyDelete() {
        val items = _uiState.value.pendingLegacyDeleteItems ?: return
        _uiState.update { it.copy(pendingLegacyDeleteItems = null) }
        executeDelete(items)
    }

    private fun executeDelete(items: List<MediaItem>) {
        viewModelScope.launch {
            handleDeleteOutcome(repository.deleteMedia(items), totalRequested = items.size)
        }
    }

    fun onDeleteConsentResult(granted: Boolean) {
        val pending = activeConsentRequest
        activeConsentRequest = null
        val app = getApplication<Application>()

        if (!granted || pending == null) {
            viewModelScope.launch {
                _events.emit(GalleryEvent.ShowMessage(app.getString(R.string.msg_delete_cancelled)))
            }
            return
        }

        viewModelScope.launch {
            if (pending.retryAfterConsent) {
                handleDeleteOutcome(
                    outcome = repository.deleteUrisDirectly(pending.pendingUris),
                    totalRequested = pending.totalRequestedCount
                )
            } else {
                _uiState.update { it.copy(selectedIds = emptySet()) }
                loadMedia(showSpinner = false)
                val msg = if (pending.totalRequestedCount == 1) {
                    app.getString(R.string.msg_deleted_single)
                } else {
                    app.getString(R.string.msg_deleted_multi, pending.totalRequestedCount)
                }
                _events.emit(GalleryEvent.ShowMessage(msg))
            }
        }
    }

    private suspend fun handleDeleteOutcome(outcome: DeleteOutcome, totalRequested: Int) {
        val app = getApplication<Application>()
        when (outcome) {
            is DeleteOutcome.Deleted -> {
                _uiState.update { it.copy(selectedIds = emptySet()) }
                loadMedia(showSpinner = false)
                val msg = if (outcome.count <= 1) {
                    app.getString(R.string.msg_deleted_single)
                } else {
                    app.getString(R.string.msg_deleted_multi, outcome.count)
                }
                _events.emit(GalleryEvent.ShowMessage(msg))
            }
            is DeleteOutcome.RequiresUserConsent -> {
                val req = PendingIntentSenderDelete(
                    intentSender = outcome.intentSender,
                    retryAfterConsent = outcome.retryAfterConsent,
                    pendingUris = outcome.pendingUris,
                    totalRequestedCount = totalRequested
                )
                activeConsentRequest = req
                _events.emit(GalleryEvent.LaunchDeleteConsent(req))
            }
            is DeleteOutcome.Failed -> {
                _events.emit(GalleryEvent.ShowMessage(outcome.reason))
            }
        }
    }

    private fun currentSelectedItems(): List<MediaItem> {
        val ids = _uiState.value.selectedIds
        if (ids.isEmpty()) return emptyList()
        return _uiState.value.allMedia.filter { it.id in ids }
    }

    private fun applyFilter(items: List<MediaItem>, filter: MediaFilter): List<MediaItem> = when (filter) {
        MediaFilter.ALL -> items
        MediaFilter.PHOTOS -> items.filter { !it.isVideo }
        MediaFilter.VIDEOS -> items.filter { it.isVideo }
    }

    private fun mediaForAlbum(items: List<MediaItem>, album: MediaAlbum): List<MediaItem> {
        return if (album.isVirtualVideos) {
            items.filter { it.isVideo }
        } else {
            items.filter { it.bucketId == album.id }
        }
    }
}
