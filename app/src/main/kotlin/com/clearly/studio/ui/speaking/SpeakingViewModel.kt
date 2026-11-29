package com.clearly.studio.ui.speaking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingSortOrder
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.domain.repository.RecordingRepository
import com.clearly.studio.domain.storage.MediaStorageManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SpeakingUiState(
    val recordings: List<Recording> = emptyList(),
    val missingRecordingIds: Set<Long> = emptySet(),
    val searchQuery: String = "",
    val sortOrder: RecordingSortOrder = RecordingSortOrder.DATE_DESC
)

@OptIn(ExperimentalCoroutinesApi::class)
class SpeakingViewModel(
    private val recordingRepository: RecordingRepository,
    private val mediaStorageManager: MediaStorageManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(RecordingSortOrder.DATE_DESC)
    private val missingIds = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<SpeakingUiState> = combine(searchQuery, sortOrder) { q, s -> q to s }
        .flatMapLatest { (q, s) -> recordingRepository.observeRecordings(q, s) }
        .combine(combine(searchQuery, sortOrder, missingIds) { q, s, m -> Triple(q, s, m) }) { list, meta ->
            verifyMissingAsync(list)
            SpeakingUiState(
                recordings = list,
                missingRecordingIds = meta.third,
                searchQuery = meta.first,
                sortOrder = meta.second
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SpeakingUiState()
        )

    private val _selectedRecording = MutableStateFlow<Recording?>(null)
    val selectedRecording: StateFlow<Recording?> = _selectedRecording.asStateFlow()

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSortOrder(order: RecordingSortOrder) {
        sortOrder.value = order
    }

    fun renameRecording(id: Long, newName: String) {
        viewModelScope.launch {
            recordingRepository.renameRecording(id, newName)
        }
    }

    fun deleteRecording(recording: Recording) {
        viewModelScope.launch {
            recordingRepository.deleteRecording(recording)
        }
    }

    fun loadRecording(id: Long) {
        viewModelScope.launch {
            _selectedRecording.value = recordingRepository.getRecording(id)
        }
    }

    suspend fun saveVideoRecording(
        name: String,
        contentUri: String,
        filePath: String?,
        durationMs: Long,
        passageId: Long? = null,
        passageTitle: String? = null
    ): Recording? {
        val check = mediaStorageManager.checkMedia(contentUri, filePath)
        if (!check.exists || check.sizeBytes <= 0L) return null
        val now = System.currentTimeMillis()
        val recording = Recording(
            name = name,
            type = RecordingType.VIDEO,
            contentUri = contentUri,
            filePath = filePath,
            durationMs = durationMs.coerceAtLeast(1000L),
            sizeBytes = check.sizeBytes,
            createdAtMs = now,
            updatedAtMs = now,
            mimeType = "video/mp4",
            passageId = passageId,
            passageTitle = passageTitle
        )
        val id = recordingRepository.insertRecording(recording)
        return recording.copy(id = id)
    }

    fun hasEnoughStorage(): Boolean = mediaStorageManager.hasEnoughStorage()

    private fun verifyMissingAsync(list: List<Recording>) {
        viewModelScope.launch {
            val missing = list.filter { !recordingRepository.verifyMediaExists(it) }
                .map { it.id }
                .toSet()
            if (missing != missingIds.value) {
                missingIds.value = missing
            }
        }
    }
}
