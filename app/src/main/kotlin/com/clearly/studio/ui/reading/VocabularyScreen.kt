package com.clearly.studio.ui.reading

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.R
import com.clearly.studio.data.plugin.AnkiAndBackupService
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.VocabularyItem
import com.clearly.studio.ui.common.ConfirmDeleteDialog
import com.clearly.studio.ui.common.EmptyStateView
import com.clearly.studio.ui.common.formatDateOnly
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VocabularyScreen(
    viewModel: VocabularyViewModel,
    ankiExportEnabled: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val enabledLanguages by com.clearly.studio.domain.language.LanguageRegistry.enabledReadingLanguages.collectAsStateWithLifecycle()
    var deletingTarget by remember { mutableStateOf<VocabularyItem?>(null) }
    var showFlashcards by remember { mutableStateOf(false) }

    val ankiExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/tab-separated-values")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val tsv = AnkiAndBackupService.exportVocabularyToAnkiTsv(state.items)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(tsv) }
            }.onSuccess {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.plugin_anki_exported, state.items.size)
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.vocab_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (ankiExportEnabled && state.items.isNotEmpty()) {
                        IconButton(onClick = { showFlashcards = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Style,
                                contentDescription = stringResource(R.string.plugin_anki_flashcards)
                            )
                        }
                        IconButton(onClick = { ankiExportLauncher.launch("clearly_vocabulary_anki.tsv") }) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = stringResource(R.string.plugin_anki_export)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    placeholder = { Text(stringResource(R.string.vocab_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = state.selectedLanguage == null,
                        onClick = { viewModel.setLanguageFilter(null) },
                        label = { Text(stringResource(R.string.vocab_filter_all)) }
                    )
                    enabledLanguages.forEach { lang ->
                        FilterChip(
                            selected = state.selectedLanguage == lang,
                            onClick = { viewModel.setLanguageFilter(lang) },
                            label = { Text(lang.nativeName) }
                        )
                    }
                }
            }

            if (state.items.isEmpty()) {
                item {
                    EmptyStateView(
                        title = stringResource(R.string.vocab_empty_title),
                        subtitle = stringResource(R.string.vocab_empty_subtitle)
                    )
                }
            } else {
                items(state.items, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = item.word,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                item.reading?.takeIf { it.isNotBlank() && it != item.word }?.let { r ->
                                    Text(
                                        text = r,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.meaning,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val meta = buildList {
                                add(item.language.nativeName)
                                item.partOfSpeech?.let { add(it) }
                                add(formatDateOnly(item.savedAtMs))
                            }.joinToString(" · ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            item.passageTitle?.let { sourceTitle ->
                                Text(
                                    text = stringResource(R.string.vocab_from_passage, sourceTitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { deletingTarget = item }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 0.5.dp
                    )
                }
            }
        }
    }

    deletingTarget?.let { target ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.vocab_delete_title),
            message = stringResource(R.string.vocab_delete_message, target.word),
            onConfirm = {
                viewModel.deleteWord(target.id)
                deletingTarget = null
            },
            onDismiss = { deletingTarget = null }
        )
    }

    if (showFlashcards && state.items.isNotEmpty()) {
        var index by remember { mutableIntStateOf(0) }
        var revealed by remember { mutableStateOf(false) }
        val card = state.items[index.coerceIn(0, state.items.lastIndex)]

        AlertDialog(
            onDismissRequest = { showFlashcards = false },
            title = { Text("${stringResource(R.string.plugin_anki_flashcards)} (${index + 1}/${state.items.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = card.word,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (revealed) {
                        card.reading?.takeIf { it.isNotBlank() && it != card.word }?.let { r ->
                            Text(
                                text = r,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = card.meaning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        OutlinedButton(onClick = { revealed = true }) {
                            Text(stringResource(R.string.plugin_anki_reveal))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        revealed = false
                        index = (index + 1) % state.items.size
                    }
                ) {
                    Text(stringResource(R.string.plugin_anki_next))
                }
            },
            dismissButton = {
                TextButton(onClick = { showFlashcards = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}
