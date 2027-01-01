package com.clearly.studio.domain.model

enum class RecordingType {
    AUDIO,
    VIDEO
}

enum class VideoQualityPreset(val labelKey: String) {
    STANDARD("720p"),
    HIGH("1080p")
}

enum class RecordingSortOrder {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC
}

data class Recording(
    val id: Long = 0L,
    val name: String,
    val type: RecordingType,
    val contentUri: String,
    val filePath: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long = createdAtMs,
    val mimeType: String,
    val passageId: Long? = null,
    val passageTitle: String? = null,
    val syncState: SyncState = SyncState.LOCAL_ONLY,
    val remoteId: String? = null
)

enum class RecorderStatus {
    IDLE,
    RECORDING,
    PAUSED
}

data class AudioRecordingState(
    val status: RecorderStatus = RecorderStatus.IDLE,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val currentFileUri: String? = null,
    val interruptedReason: String? = null,
    val errorMessage: String? = null
)

data class SpeakingGuidance(
    val title: String,
    val prompt: String,
    val talkingPoints: List<String>,
    val language: ReadingLanguage,
    val proficiencyLevel: ProficiencyLevel,
    val topicInput: String? = null
)
