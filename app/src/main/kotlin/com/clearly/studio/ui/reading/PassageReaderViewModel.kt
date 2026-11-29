package com.clearly.studio.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.data.ai.TextSanitizer
import com.clearly.studio.data.plugin.FullTextTranslationResult
import com.clearly.studio.data.plugin.FullTextTranslationService
import com.clearly.studio.data.tokenizer.JapaneseDisplayMode
import com.clearly.studio.data.tokenizer.JapaneseScriptHelper
import com.clearly.studio.data.tokenizer.PassageTextTokenizer
import com.clearly.studio.data.tokenizer.RubySegment
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.ReadingLanguage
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
    val selectedEntryIndex: Int = 0,
    val isSavedToVocab: Boolean = false
)

enum class PassageTranslationViewMode {
    ORIGINAL,
    PARALLEL,
    TRANSLATED_ONLY
}

data class PassageReaderUiState(
    val passage: ReadingPassage? = null,
    val rawParagraphs: List<String> = emptyList(),
    val paragraphs: List<List<TextToken>> = emptyList(),
    val rubyParagraphs: List<List<RubySegment>> = emptyList(),
    val japaneseDisplayMode: JapaneseDisplayMode = JapaneseDisplayMode.WITH_FURIGANA,
    val translatedParagraphs: List<String> = emptyList(),
    val isTranslatingPassage: Boolean = false,
    val translationViewMode: PassageTranslationViewMode = PassageTranslationViewMode.ORIGINAL,
    val translationError: String? = null,
    val passageRecordings: List<Recording> = emptyList(),
    val lookup: LookupUiState = LookupUiState()
)

class PassageReaderViewModel(
    private val readingRepository: ReadingRepository,
    private val recordingRepository: RecordingRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val settingsRepository: SettingsRepository,
    private val textTokenizer: PassageTextTokenizer,
    private val fullTextTranslationService: FullTextTranslationService? = null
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
            readingRepository.observePassage(passageId).collect { rawPassage ->
                val passage = rawPassage?.let { p ->
                    p.copy(
                        title = TextSanitizer.sanitizeGeneratedText(p.title),
                        content = TextSanitizer.sanitizeGeneratedText(p.content)
                    )
                }
                val mode = _uiState.value.japaneseDisplayMode
                val rawParagraphs = passage?.content
                    ?.split(Regex("\\r?\\n\\s*\\r?\\n"))
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?: emptyList()

                val rubyParagraphs = if (passage?.language == ReadingLanguage.JAPANESE) {
                    rawParagraphs.map { JapaneseScriptHelper.parseToRubySegments(it) }
                } else {
                    emptyList()
                }

                val tokenizedParagraphs = buildParagraphTokens(passage, rawParagraphs, rubyParagraphs, mode)
                _uiState.update {
                    it.copy(
                        passage = passage,
                        rawParagraphs = rawParagraphs,
                        paragraphs = tokenizedParagraphs,
                        rubyParagraphs = rubyParagraphs
                    )
                }
            }
        }
    }

    fun setJapaneseDisplayMode(mode: JapaneseDisplayMode) {
        _uiState.update { state ->
            val updatedParagraphs = buildParagraphTokens(
                passage = state.passage,
                rawParagraphs = state.rawParagraphs,
                rubyParagraphs = state.rubyParagraphs,
                mode = mode
            )
            state.copy(
                japaneseDisplayMode = mode,
                paragraphs = updatedParagraphs
            )
        }
    }

    private fun buildParagraphTokens(
        passage: ReadingPassage?,
        rawParagraphs: List<String>,
        rubyParagraphs: List<List<RubySegment>>,
        mode: JapaneseDisplayMode
    ): List<List<TextToken>> {
        if (passage == null) return emptyList()
        return if (passage.language == ReadingLanguage.JAPANESE) {
            rubyParagraphs.map { segs -> JapaneseScriptHelper.convertSegmentsToTokens(segs, mode) }
        } else {
            rawParagraphs.map { para -> textTokenizer.tokenizeParagraph(para, passage.language) }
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

    fun lookupWordOrPhrase(rawQuery: String, contextSnippet: String? = null) {
        val passage = _uiState.value.passage ?: return
        val cleaned = rawQuery.trim()
        if (cleaned.isEmpty()) return

        val effectiveContext = contextSnippet
            ?: "${passage.title} ${passage.topic.orEmpty()} ${passage.content.take(500)}"

        _uiState.update {
            it.copy(
                lookup = LookupUiState(
                    isVisible = true,
                    query = cleaned,
                    isLoading = true,
                    result = null,
                    selectedEntryIndex = 0,
                    isSavedToVocab = false
                )
            )
        }

        viewModelScope.launch {
            val currentSettings = settingsRepository.settings.first()
            val result = dictionaryRepository.lookup(
                word = cleaned,
                language = passage.language,
                allowOnline = currentSettings.enableOnlineDictionaryFallback,
                contextSnippet = effectiveContext,
                enabledProviderIds = currentSettings.enabledDictionaryIds,
                defaultProviderId = currentSettings.defaultDictionaryId,
                targetLanguage = currentSettings.mainLanguage
            )
            val headword = (result as? DictionaryLookupResult.Found)?.entry?.headword ?: cleaned
            val alreadySaved = vocabularyRepository.isWordSaved(headword, passage.language)

            _uiState.update {
                it.copy(
                    lookup = LookupUiState(
                        isVisible = true,
                        query = cleaned,
                        isLoading = false,
                        result = result,
                        selectedEntryIndex = 0,
                        isSavedToVocab = alreadySaved
                    )
                )
            }
        }
    }

    fun selectDictionaryTab(index: Int) {
        val found = _uiState.value.lookup.result as? DictionaryLookupResult.Found ?: return
        val safeIndex = index.coerceIn(0, (found.allEntries.size - 1).coerceAtLeast(0))
        _uiState.update {
            it.copy(lookup = it.lookup.copy(selectedEntryIndex = safeIndex))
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

    fun translateFullPassage() {
        val state = _uiState.value
        val passage = state.passage ?: return
        val service = fullTextTranslationService ?: return
        if (state.isTranslatingPassage) return

        // If already translated, cycle or show Parallel view immediately
        if (state.translatedParagraphs.isNotEmpty()) {
            val nextMode = when (state.translationViewMode) {
                PassageTranslationViewMode.ORIGINAL -> PassageTranslationViewMode.PARALLEL
                PassageTranslationViewMode.PARALLEL -> PassageTranslationViewMode.TRANSLATED_ONLY
                PassageTranslationViewMode.TRANSLATED_ONLY -> PassageTranslationViewMode.ORIGINAL
            }
            _uiState.update { it.copy(translationViewMode = nextMode, translationError = null) }
            return
        }

        _uiState.update { it.copy(isTranslatingPassage = true, translationError = null) }
        viewModelScope.launch {
            val targetLang = settingsRepository.settings.first().mainLanguage
            when (val res = service.translateParagraphs(state.rawParagraphs, passage.language, targetLang)) {
                is FullTextTranslationResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isTranslatingPassage = false,
                            translatedParagraphs = res.translatedParagraphs,
                            translationViewMode = PassageTranslationViewMode.PARALLEL,
                            translationError = null
                        )
                    }
                }
                is FullTextTranslationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isTranslatingPassage = false,
                            translationError = res.message
                        )
                    }
                }
            }
        }
    }

    fun setTranslationViewMode(mode: PassageTranslationViewMode) {
        _uiState.update { it.copy(translationViewMode = mode) }
    }

    fun clearTranslationError() {
        _uiState.update { it.copy(translationError = null) }
    }

    fun dismissLookup() {
        _uiState.update {
            it.copy(lookup = it.lookup.copy(isVisible = false))
        }
    }
}
