package com.clearly.studio.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.data.tokenizer.PassageTextTokenizer
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.TextToken
import com.clearly.studio.domain.model.VocabularyItem
import com.clearly.studio.domain.repository.DictionaryRepository
import com.clearly.studio.domain.repository.ReadingRepository
import com.clearly.studio.domain.repository.RecordingRepository
import com.clearly.studio.domain.repository.SettingsRepository
import com.clearly.studio.domain.repository.VocabularyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LookupUiState(
    val isVisible: Boolean = false,
    val query: String = "",
    val isLoading: Boolean = false,
    val result: DictionaryLookupResult? = null,
    val isSavedToVocab: Boolean = false
)

data class PassageReaderUiState(
    val passage: ReadingPassage? = null,
    val paragraphs: List<List<TextToken>> = emptyList(),
    val passageRecordings: List<Recording> = emptyList(),
    val lookup: LookupUiState = LookupUiState()
)

class PassageReaderViewModel(
    private val readingRepository: ReadingRepository,
    private val recordingRepository: RecordingRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val settingsRepository: SettingsRepository,
    private val textTokenizer: PassageTextTokenizer
) : ViewModel() {

    private val _uiState = MutableStateFlow(PassageReaderUiState())
    val uiState: StateFlow<PassageReaderUiState> = _uiState.asStateFlow()

    val settings = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = com.clearly.studio.domain.model.AppSettings()
    )

    private var loadedPassageId: Long = -1L

    fun loadPassage(passageId: Long) {
        if (loadedPassageId == passageId && _uiState.value.passage != null) return
        loadedPassageId = passageId
        viewModelScope.launch {
            recordingRepository.observeRecordingsForPassage(passageId).collect { recs ->
                _uiState.update { it.copy(passageRecordings = recs) }
            }
        }
        viewModelScope.launch {
            readingRepository.markOpened(passageId)
            readingRepository.observePassage(passageId).collect { passage ->
                val tokenizedParagraphs = if (passage != null) {
                    passage.content
                        .split(Regex("\\r?\\n\\s*\\r?\\n"))
                        .map { para -> textTokenizer.tokenizeParagraph(para.trim(), passage.language) }
                        .filter { it.isNotEmpty() }
                } else {
                    emptyList()
                }
                _uiState.update {
                    it.copy(
                        passage = passage,
                        paragraphs = tokenizedParagraphs
                    )
                }
            }
        }
    }

    fun persistScrollPosition(scrollPosition: Int) {
        val id = _uiState.value.passage?.id ?: return
        viewModelScope.launch {
            readingRepository.updateReadingPosition(id, scrollPosition)
        }
    }

    fun toggleBookmark() {
        val passage = _uiState.value.passage ?: return
        viewModelScope.launch {
            readingRepository.toggleBookmark(passage.id, !passage.isBookmarked)
        }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch {
            settingsRepository.setReaderFontSize(sizeSp)
        }
    }

    fun setLineHeight(multiplier: Float) {
        viewModelScope.launch {
            settingsRepository.setReaderLineHeight(multiplier)
        }
    }

    fun lookupWordOrPhrase(rawQuery: String) {
        val passage = _uiState.value.passage ?: return
        val cleaned = rawQuery.trim()
        if (cleaned.isEmpty()) return

        _uiState.update {
            it.copy(
                lookup = LookupUiState(
                    isVisible = true,
                    query = cleaned,
                    isLoading = true,
                    result = null,
                    isSavedToVocab = false
                )
            )
        }

        viewModelScope.launch {
            val allowOnline = settingsRepository.settings.first().enableOnlineDictionaryFallback
            val result = dictionaryRepository.lookup(cleaned, passage.language, allowOnline)
            val headword = (result as? DictionaryLookupResult.Found)?.entry?.headword ?: cleaned
            val alreadySaved = vocabularyRepository.isWordSaved(headword, passage.language)

            _uiState.update {
                it.copy(
                    lookup = LookupUiState(
                        isVisible = true,
                        query = cleaned,
                        isLoading = false,
                        result = result,
                        isSavedToVocab = alreadySaved
                    )
                )
            }
        }
    }

    fun saveCurrentEntryToVocabulary(entry: DictionaryEntry) {
        val passage = _uiState.value.passage
        val primarySense = entry.senses.firstOrNull()
        val meaning = primarySense?.definition ?: entry.query
        viewModelScope.launch {
            vocabularyRepository.saveWord(
                VocabularyItem(
                    word = entry.headword,
                    reading = entry.readingKana ?: entry.phonetic,
                    meaning = meaning,
                    partOfSpeech = primarySense?.partOfSpeech?.ifBlank { null },
                    language = entry.language,
                    passageId = passage?.id,
                    passageTitle = passage?.title,
                    savedAtMs = System.currentTimeMillis()
                )
            )
            _uiState.update {
                it.copy(lookup = it.lookup.copy(isSavedToVocab = true))
            }
        }
    }

    fun dismissLookup() {
        _uiState.update {
            it.copy(lookup = it.lookup.copy(isVisible = false))
        }
    }
}
