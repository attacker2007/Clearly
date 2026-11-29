package com.clearly.studio.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.net.toUri
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.domain.storage.MediaFileCheck
import com.clearly.studio.domain.storage.MediaStorageManager
import com.clearly.studio.domain.storage.PreparedMediaOutput
import java.io.File

class AndroidMediaStorageManager(
    private val context: Context
) : MediaStorageManager {

    private val resolver = context.contentResolver

    override fun hasEnoughStorage(minBytes: Long): Boolean =
        getAvailableStorageBytes() >= minBytes

    override fun getAvailableStorageBytes(): Long {
        val targetDir = context.getExternalFilesDir(null) ?: context.filesDir
        return runCatching {
            val stat = StatFs(targetDir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    override fun createMediaOutput(type: RecordingType, baseName: String): PreparedMediaOutput? {
        val sanitized = baseName.replace(Regex("[^a-zA-Z0-9._\\-\\s]"), "_").trim().ifBlank { "Recording" }
        val extension = if (type == RecordingType.AUDIO) "m4a" else "mp4"
        val mimeType = if (type == RecordingType.AUDIO) "audio/mp4" else "video/mp4"
        val fileName = "$sanitized.$extension"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            createMediaStoreEntry(type, fileName, mimeType)
        } else {
            createLegacyAppFile(type, fileName, mimeType)
        }
    }

    private fun createMediaStoreEntry(
        type: RecordingType,
        fileName: String,
        mimeType: String
    ): PreparedMediaOutput? {
        val collection = if (type == RecordingType.AUDIO) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }

        val relativePath = if (type == RecordingType.AUDIO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "${Environment.DIRECTORY_RECORDINGS}/Clearly/Speaking/Audio"
            } else {
                "${Environment.DIRECTORY_MUSIC}/Clearly/Speaking/Audio"
            }
        } else {
            "${Environment.DIRECTORY_MOVIES}/Clearly/Speaking/Video"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
        return PreparedMediaOutput(
            contentUri = uri.toString(),
            filePath = null,
            displayName = fileName,
            mimeType = mimeType
        )
    }

    private fun createLegacyAppFile(
        type: RecordingType,
        fileName: String,
        mimeType: String
    ): PreparedMediaOutput? {
        val subPath = if (type == RecordingType.AUDIO) "Speaking/Audio" else "Speaking/Video"
        val root = context.getExternalFilesDir(null) ?: context.filesDir
        val dir = File(root, subPath)
        if (!dir.exists() && !dir.mkdirs()) return null
        val file = File(dir, fileName)
        return PreparedMediaOutput(
            contentUri = Uri.fromFile(file).toString(),
            filePath = file.absolutePath,
            displayName = fileName,
            mimeType = mimeType
        )
    }

    override fun finalizeMediaOutput(output: PreparedMediaOutput, type: RecordingType): MediaFileCheck {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && output.contentUri.startsWith("content://")) {
            val uri = output.contentUri.toUri()
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            runCatching { resolver.update(uri, values, null, null) }
        }
        return checkMedia(output.contentUri, output.filePath)
    }

    override fun checkMedia(contentUri: String, filePath: String?): MediaFileCheck {
        if (!filePath.isNullOrBlank()) {
            val file = File(filePath)
            if (file.exists() && file.length() > 0L) {
                return MediaFileCheck(exists = true, sizeBytes = file.length())
            }
        }
        val uri = runCatching { contentUri.toUri() }.getOrNull() ?: return MediaFileCheck(false, 0L)
        return runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                val len = afd.length.takeIf { it > 0L } ?: afd.parcelFileDescriptor.statSize.coerceAtLeast(0L)
                MediaFileCheck(exists = len > 0L, sizeBytes = len)
            } ?: MediaFileCheck(false, 0L)
        }.getOrDefault(MediaFileCheck(false, 0L))
    }

    override fun deleteMedia(contentUri: String, filePath: String?): Boolean {
        var deleted = false
        if (!filePath.isNullOrBlank()) {
            val file = File(filePath)
            if (file.exists()) {
                deleted = file.delete()
            }
        }
        if (!deleted && contentUri.startsWith("content://")) {
            deleted = runCatching {
                resolver.delete(contentUri.toUri(), null, null) > 0
            }.getOrDefault(false)
        }
        return deleted
    }

    override fun getAudioDirectoryDisplay(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "Recordings/Clearly/Speaking/Audio"
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Music/Clearly/Speaking/Audio"
        } else {
            "Clearly/Speaking/Audio"
        }

    override fun getVideoDirectoryDisplay(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Movies/Clearly/Speaking/Video"
        } else {
            "Clearly/Speaking/Video"
        }
}
