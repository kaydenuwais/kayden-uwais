package com.example.data

import android.net.Uri
import android.os.Build

enum class MediaType {
    IMAGE,
    VIDEO
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val type: MediaType,
    val displayName: String,
    val timestampMillis: Long,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val bucketId: Long,
    val bucketName: String,
    val folderPath: String
) {
    val isVideo: Boolean get() = type == MediaType.VIDEO
}

data class MediaSection(
    val key: String,
    val title: String,
    val items: List<MediaItem>
)

data class MediaAlbum(
    val id: Long,
    val name: String,
    val coverUri: Uri,
    val coverType: MediaType,
    val itemCount: Int,
    val videoCount: Int,
    val latestTimestampMillis: Long,
    val isVirtualVideos: Boolean = false
)

enum class MediaAccessState {
    NONE,
    PARTIAL,
    FULL
}

enum class MediaFilter {
    ALL,
    PHOTOS,
    VIDEOS
}

sealed interface DeleteOutcome {
    data class Deleted(val count: Int) : DeleteOutcome
    data class RequiresUserConsent(
        val intentSender: android.content.IntentSender,
        val retryAfterConsent: Boolean = false,
        val pendingUris: List<Uri> = emptyList()
    ) : DeleteOutcome
    data class Failed(val reason: String) : DeleteOutcome
}

fun supportsScopedMediaPermissions(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
