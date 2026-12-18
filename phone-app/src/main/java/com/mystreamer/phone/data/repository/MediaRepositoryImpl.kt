package com.mystreamer.phone.data.repository

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.mystreamer.phone.data.model.VideoFile
import com.mystreamer.phone.util.FileUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class MediaRepositoryImpl @Inject constructor(@ApplicationContext private val context: Context) : MediaRepository {
    override suspend fun scan(): List<VideoFile> = withContext(Dispatchers.IO) {
        // Each collection is queried separately: granting video does not imply granting audio.
        val results = mutableListOf<VideoFile>()
        for (audio in listOf(false, true)) {
            val collection = if (audio) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val columns = mutableListOf(
                MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED,
                if (audio) MediaStore.Audio.AudioColumns.DURATION else MediaStore.Video.VideoColumns.DURATION,
            )
            if (Build.VERSION.SDK_INT >= 29) columns += MediaStore.MediaColumns.RELATIVE_PATH
            else columns += MediaStore.MediaColumns.DATA
            try {
                context.contentResolver.query(collection, columns.toTypedArray(), null, null, null)?.use { cursor ->
                    fun index(name: String) = cursor.getColumnIndexOrThrow(name)
                    val idCol = index(MediaStore.MediaColumns._ID)
                    val nameCol = index(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeCol = index(MediaStore.MediaColumns.SIZE)
                    val dateCol = index(MediaStore.MediaColumns.DATE_MODIFIED)
                    val durationCol = index(if (audio) MediaStore.Audio.AudioColumns.DURATION else MediaStore.Video.VideoColumns.DURATION)
                    val pathCol = index(if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val title = cursor.getString(nameCol) ?: continue
                        // MIME alone is insufficient: .m4a can be reported as audio/mp4.
                        if (!FileUtils.isMp4File(title)) continue
                        val path = cursor.getString(pathCol).orEmpty().trimEnd('/')
                        val folder = if (Build.VERSION.SDK_INT >= 29) path.substringAfterLast('/') else path.substringBeforeLast('/', "").substringAfterLast('/')
                        results += VideoFile(id, ContentUris.withAppendedId(collection, id), title,
                            cursor.getLong(durationCol).coerceAtLeast(0), cursor.getLong(sizeCol).coerceAtLeast(0),
                            cursor.getLong(dateCol), folder.ifBlank { if (audio) "Audio" else "Videos" },
                            FileUtils.mp4MimeType(audio), audio)
                    }
                }
            } catch (_: SecurityException) {
                // Partial media permissions are supported. The other collection may still be readable.
            }
        }
        results.sortedByDescending { it.dateModified }
    }
}
