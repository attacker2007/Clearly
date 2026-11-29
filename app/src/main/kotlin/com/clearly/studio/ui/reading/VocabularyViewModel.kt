package com.clearly.studio.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.VocabularyItem
import com.clearly.studio.domain.repository.VocabularyRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VocabularyUiState(
    val items: List<VocabularyItem> = emptyList(),
    val selectedLanguage: ReadingLanguage? = null,
    val searchQuery: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class VocabularyViewModel(
    private val vocabularyRepository: VocabularyRepository
) : ViewModel() {

    private val selectedLanguage = MutableStateFlow<ReadingLanguage?>(null)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<VocabularyUiState> = combine(selectedLanguage, searchQuery) { lang, q -> lang to q }
        .flatMapLatest { (lang, q) -> vocabularyRepository.observeVocabulary(lang, q) }
        .combine(combine(selectedLanguage, searchQuery) { lang, q -> lang to q }) { list, meta ->
            VocabularyUiState(
                items = list,
                selectedLanguage = meta.first,
                searchQuery = meta.second
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VocabularyUiState()
        )

    fun setLanguageFilter(language: ReadingLanguage?) {
        selectedLanguage.value = language
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun deleteWord(id: Long) {
        viewModelScope.launch {
            vocabularyRepository.deleteWord(id)
        }
    }
}
