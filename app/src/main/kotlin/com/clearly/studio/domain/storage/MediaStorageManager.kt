package com.clearly.studio.domain.storage

import com.clearly.studio.domain.model.RecordingType

data class PreparedMediaOutput(
    val contentUri: String,
    val filePath: String?,
    val displayName: String,
    val mimeType: String
)

data class MediaFileCheck(
    val exists: Boolean,
    val sizeBytes: Long
)

interface MediaStorageManager {
    fun hasEnoughStorage(minBytes: Long = MIN_REQUIRED_BYTES): Boolean
    fun getAvailableStorageBytes(): Long
    fun createMediaOutput(type: RecordingType, baseName: String): PreparedMediaOutput?
    fun finalizeMediaOutput(output: PreparedMediaOutput, type: RecordingType): MediaFileCheck
    fun checkMedia(contentUri: String, filePath: String?): MediaFileCheck
    fun deleteMedia(contentUri: String, filePath: String?): Boolean
    fun getAudioDirectoryDisplay(): String
    fun getVideoDirectoryDisplay(): String

    companion object {
        const val MIN_REQUIRED_BYTES = 10L * 1024L * 1024L // 10 MB minimum free space
    }
}
