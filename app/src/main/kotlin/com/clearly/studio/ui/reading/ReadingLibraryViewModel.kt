package com.clearly.studio.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.domain.model.PassageSource
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.repository.ReadingRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReadingLibraryUiState(
    val passages: List<ReadingPassage> = emptyList(),
    val searchQuery: String = "",
    val bookmarkedOnly: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingLibraryViewModel(
    private val readingRepository: ReadingRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val bookmarkedOnly = MutableStateFlow(false)

    val uiState: StateFlow<ReadingLibraryUiState> = combine(searchQuery, bookmarkedOnly) { q, b -> q to b }
        .flatMapLatest { (q, b) -> readingRepository.observePassages(q, b) }
        .combine(combine(searchQuery, bookmarkedOnly) { q, b -> q to b }) { list, meta ->
            ReadingLibraryUiState(
                passages = list,
                searchQuery = meta.first,
                bookmarkedOnly = meta.second
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReadingLibraryUiState()
        )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setBookmarkedOnly(only: Boolean) {
        bookmarkedOnly.value = only
    }

    fun renamePassage(id: Long, newTitle: String) {
        viewModelScope.launch {
            readingRepository.renamePassage(id, newTitle)
        }
    }

    fun toggleBookmark(passage: ReadingPassage) {
        viewModelScope.launch {
            readingRepository.toggleBookmark(passage.id, !passage.isBookmarked)
        }
    }

    fun deletePassage(id: Long) {
        viewModelScope.launch {
            readingRepository.deletePassage(id)
        }
    }

    suspend fun findDuplicatePassage(
        title: String,
        content: String,
        language: ReadingLanguage
    ): ReadingPassage? = readingRepository.findDuplicatePassage(title, content, language)

    suspend fun saveCustomPassage(
        title: String,
        content: String,
        language: ReadingLanguage,
        level: ProficiencyLevel
    ): Long {
        val now = System.currentTimeMillis()
        val passage = ReadingPassage(
            title = title.trim(),
            content = content.trimEnd(),
            language = language,
            proficiencyLevel = level,
            source = PassageSource.CUSTOM,
            createdAtMs = now,
            updatedAtMs = now
        )
        return readingRepository.insertPassage(passage)
    }
}
