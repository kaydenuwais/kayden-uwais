package com.example.data

import android.app.RecoverableSecurityException
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MediaStoreRepository(private val context: Context) {

    private val contentResolver: ContentResolver = context.contentResolver

    fun observeMediaChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        try {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        } catch (_: SecurityException) {
            // Safe fallback if permissions are not yet granted
        }
        awaitClose {
            contentResolver.unregisterContentObserver(observer)
        }
    }

    suspend fun loadAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val images = queryImages()
        val videos = queryVideos()
        (images + videos).sortedByDescending { it.timestampMillis }
    }

    private fun queryImages(): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.DATE_TAKEN)
            add(MediaStore.Images.Media.DATE_ADDED)
            add(MediaStore.Images.Media.MIME_TYPE)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            add(MediaStore.Images.Media.BUCKET_ID)
            add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = buildMediaSelection(
            isPendingCol = MediaStore.Images.Media.IS_PENDING,
            isTrashedCol = MediaStore.Images.Media.IS_TRASHED
        )

        try {
            contentResolver.query(
                collection,
                projection,
                selection,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val takenIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                val addedIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
                val widthIdx = cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
                val heightIdx = cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)
                val bucketIdIdx = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
                val bucketNameIdx = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val pathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val dateTaken = if (takenIdx >= 0) cursor.getLong(takenIdx) else 0L
                    val dateAddedSec = if (addedIdx >= 0) cursor.getLong(addedIdx) else 0L
                    val timestamp = if (dateTaken > 0L) dateTaken else dateAddedSec * 1000L
                    val bucketName = if (bucketNameIdx >= 0) {
                        cursor.getString(bucketNameIdx)?.takeIf { it.isNotBlank() } ?: "Device Storage"
                    } else {
                        "Device Storage"
                    }
                    val folderPath = if (pathIdx >= 0) {
                        cursor.getString(pathIdx)?.trimEnd('/') ?: bucketName
                    } else {
                        bucketName
                    }

                    items.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            type = MediaType.IMAGE,
                            displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else "Image",
                            timestampMillis = timestamp,
                            mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "image/*" else "image/*",
                            sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L,
                            width = if (widthIdx >= 0) cursor.getInt(widthIdx) else 0,
                            height = if (heightIdx >= 0) cursor.getInt(heightIdx) else 0,
                            durationMillis = 0L,
                            bucketId = if (bucketIdIdx >= 0) cursor.getLong(bucketIdIdx) else 0L,
                            bucketName = bucketName,
                            folderPath = folderPath
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }
        return items
    }

    private fun queryVideos(): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DATE_TAKEN)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = buildMediaSelection(
            isPendingCol = MediaStore.Video.Media.IS_PENDING,
            isTrashedCol = MediaStore.Video.Media.IS_TRASHED
        )

        try {
            contentResolver.query(
                collection,
                projection,
                selection,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val takenIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_TAKEN)
                val addedIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val widthIdx = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightIdx = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val durationIdx = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val bucketIdIdx = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameIdx = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val pathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val dateTaken = if (takenIdx >= 0) cursor.getLong(takenIdx) else 0L
                    val dateAddedSec = if (addedIdx >= 0) cursor.getLong(addedIdx) else 0L
                    val timestamp = if (dateTaken > 0L) dateTaken else dateAddedSec * 1000L
                    val bucketName = if (bucketNameIdx >= 0) {
                        cursor.getString(bucketNameIdx)?.takeIf { it.isNotBlank() } ?: "Device Storage"
                    } else {
                        "Device Storage"
                    }
                    val folderPath = if (pathIdx >= 0) {
                        cursor.getString(pathIdx)?.trimEnd('/') ?: bucketName
                    } else {
                        bucketName
                    }

                    // Offset video id sign/range? MediaStore IDs can technically collide between
                    // images and videos tables in rare OEM ROMs, so use negative id for video
                    // UI keys while keeping the exact content Uri for MediaStore operations.
                    items.add(
                        MediaItem(
                            id = -id - 1L,
                            uri = uri,
                            type = MediaType.VIDEO,
                            displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else "Video",
                            timestampMillis = timestamp,
                            mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "video/*" else "video/*",
                            sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L,
                            width = if (widthIdx >= 0) cursor.getInt(widthIdx) else 0,
                            height = if (heightIdx >= 0) cursor.getInt(heightIdx) else 0,
                            durationMillis = if (durationIdx >= 0) cursor.getLong(durationIdx) else 0L,
                            bucketId = if (bucketIdIdx >= 0) cursor.getLong(bucketIdIdx) else 0L,
                            bucketName = bucketName,
                            folderPath = folderPath
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }
        return items
    }

    private fun buildMediaSelection(isPendingCol: String, isTrashedCol: String): String? {
        val clauses = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            clauses.add("$isPendingCol = 0")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            clauses.add("$isTrashedCol = 0")
        }
        return if (clauses.isEmpty()) null else clauses.joinToString(" AND ")
    }

    fun groupIntoSections(items: List<MediaItem>): List<MediaSection> {
        if (items.isEmpty()) return emptyList()

        val nowCal = Calendar.getInstance()
        val currentYear = nowCal.get(Calendar.YEAR)
        val todayDay = nowCal.get(Calendar.DAY_OF_YEAR)

        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayYear = yesterdayCal.get(Calendar.YEAR)
        val yesterdayDay = yesterdayCal.get(Calendar.DAY_OF_YEAR)

        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sameYearFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val fullDateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

        val cal = Calendar.getInstance()
        val grouped = LinkedHashMap<String, Pair<String, MutableList<MediaItem>>>()

        for (item in items) {
            val date = Date(item.timestampMillis)
            cal.time = date
            val year = cal.get(Calendar.YEAR)
            val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
            val key = keyFmt.format(date)

            val label = when {
                item.timestampMillis <= 0L -> "Earlier"
                year == currentYear && dayOfYear == todayDay -> "Today"
                year == yesterdayYear && dayOfYear == yesterdayDay -> "Yesterday"
                year == currentYear -> sameYearFmt.format(date)
                else -> fullDateFmt.format(date)
            }

            val entry = grouped.getOrPut(key) { label to mutableListOf() }
            entry.second.add(item)
        }

        return grouped.entries.map { (key, value) ->
            MediaSection(key = key, title = value.first, items = value.second)
        }
    }

    fun buildAlbums(items: List<MediaItem>, videosAlbumLabel: String): List<MediaAlbum> {
        if (items.isEmpty()) return emptyList()

        val result = mutableListOf<MediaAlbum>()

        val videos = items.filter { it.isVideo }
        if (videos.isNotEmpty()) {
            val latestVideo = videos.first()
            result.add(
                MediaAlbum(
                    id = VIRTUAL_VIDEOS_ALBUM_ID,
                    name = videosAlbumLabel,
                    coverUri = latestVideo.uri,
                    coverType = MediaType.VIDEO,
                    itemCount = videos.size,
                    videoCount = videos.size,
                    latestTimestampMillis = latestVideo.timestampMillis,
                    isVirtualVideos = true
                )
            )
        }

        val byBucket = items.groupBy { it.bucketId }
        val folderAlbums = byBucket.entries.map { (bucketId, bucketItems) ->
            val cover = bucketItems.first()
            MediaAlbum(
                id = bucketId,
                name = cover.bucketName,
                coverUri = cover.uri,
                coverType = cover.type,
                itemCount = bucketItems.size,
                videoCount = bucketItems.count { it.isVideo },
                latestTimestampMillis = cover.timestampMillis,
                isVirtualVideos = false
            )
        }.sortedWith(
            compareByDescending<MediaAlbum> { priorityAlbumRank(it.name) }
                .thenByDescending { it.latestTimestampMillis }
        )

        result.addAll(folderAlbums)
        return result
    }

    private fun priorityAlbumRank(name: String): Int = when (name.lowercase(Locale.US)) {
        "camera", "dcim" -> 4
        "screenshots" -> 3
        "pictures" -> 2
        "download", "downloads" -> 1
        else -> 0
    }

    suspend fun deleteMedia(items: List<MediaItem>): DeleteOutcome = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext DeleteOutcome.Deleted(0)
        val uris = items.map { it.uri }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return@withContext try {
                val pendingIntent = MediaStore.createDeleteRequest(contentResolver, uris)
                DeleteOutcome.RequiresUserConsent(
                    intentSender = pendingIntent.intentSender,
                    retryAfterConsent = false,
                    pendingUris = uris
                )
            } catch (e: Exception) {
                DeleteOutcome.Failed(e.localizedMessage ?: "Delete request failed")
            }
        }

        var deletedCount = 0
        for (index in uris.indices) {
            val uri = uris[index]
            try {
                val rows = contentResolver.delete(uri, null, null)
                if (rows > 0) deletedCount++
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    val remaining = uris.subList(index, uris.size)
                    return@withContext DeleteOutcome.RequiresUserConsent(
                        intentSender = e.userAction.actionIntent.intentSender,
                        retryAfterConsent = true,
                        pendingUris = remaining
                    )
                }
                return@withContext DeleteOutcome.Failed(e.localizedMessage ?: "Permission denied")
            } catch (e: Exception) {
                return@withContext DeleteOutcome.Failed(e.localizedMessage ?: "Delete failed")
            }
        }
        DeleteOutcome.Deleted(deletedCount)
    }

    suspend fun deleteUrisDirectly(uris: List<Uri>): DeleteOutcome = withContext(Dispatchers.IO) {
        var deletedCount = 0
        for (index in uris.indices) {
            val uri = uris[index]
            try {
                val rows = contentResolver.delete(uri, null, null)
                if (rows > 0) deletedCount++
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    val remaining = uris.subList(index, uris.size)
                    return@withContext DeleteOutcome.RequiresUserConsent(
                        intentSender = e.userAction.actionIntent.intentSender,
                        retryAfterConsent = true,
                        pendingUris = remaining
                    )
                }
                return@withContext DeleteOutcome.Failed(e.localizedMessage ?: "Permission denied")
            } catch (e: Exception) {
                return@withContext DeleteOutcome.Failed(e.localizedMessage ?: "Delete failed")
            }
        }
        DeleteOutcome.Deleted(deletedCount)
    }

    fun shareMedia(items: List<MediaItem>, chooserTitle: String): Boolean {
        if (items.isEmpty()) return false
        val shareIntent = if (items.size == 1) {
            val item = items.first()
            val mime = item.mimeType.ifBlank {
                if (item.isVideo) "video/*" else "image/*"
            }
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, item.uri)
                clipData = ClipData.newUri(contentResolver, item.displayName, item.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val hasImages = items.any { !it.isVideo }
            val hasVideos = items.any { it.isVideo }
            val mime = when {
                hasImages && hasVideos -> "*/*"
                hasVideos -> "video/*"
                else -> "image/*"
            }
            val uris = ArrayList(items.map { it.uri })
            val clip = ClipData.newUri(contentResolver, items.first().displayName, items.first().uri).apply {
                for (i in 1 until items.size) {
                    addItem(ClipData.Item(items[i].uri))
                }
            }
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    companion object {
        const val VIRTUAL_VIDEOS_ALBUM_ID = Long.MIN_VALUE + 42L
    }
}

fun formatDuration(durationMillis: Long): String {
    if (durationMillis <= 0L) return "0:00"
    val totalSeconds = durationMillis / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.getDefault(), "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.getDefault(), "%.1f MB", mb)
        else -> String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    }
}

fun formatDateTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Unknown date"
    val fmt = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
    return fmt.format(Date(timestampMillis))
}

fun formatShortDate(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return fmt.format(Date(timestampMillis))
}

fun formatTimeOnly(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    return fmt.format(Date(timestampMillis))
}
