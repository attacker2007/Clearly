package com.clearly.studio.ui.reading

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.R
import com.clearly.studio.data.plugin.WebArticleExtractor
import com.clearly.studio.domain.language.LanguageRegistry
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddCustomPassageScreen(
    viewModel: ReadingLibraryViewModel,
    defaultLanguage: ReadingLanguage,
    webArticleExtractor: WebArticleExtractor? = null,
    onSaved: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val enabledLanguages by LanguageRegistry.enabledReadingLanguages.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var language by remember { mutableStateOf(defaultLanguage) }
    var level by remember(language) { mutableStateOf(ProficiencyLevel.defaultFor(language)) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var isFetchingUrl by remember { mutableStateOf(false) }
    var duplicateMatch by remember { mutableStateOf<com.clearly.studio.domain.model.ReadingPassage?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    content = text
                    if (title.isBlank()) {
                        title = uri.lastPathSegment
                            ?.substringAfterLast('/')
                            ?.substringBeforeLast('.')
                            .orEmpty()
                    }
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.custom_passage_import_error)
                        )
                    }
                }
            }.onFailure {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.custom_passage_import_error)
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
                title = { Text(stringResource(R.string.custom_passage_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedButton(
                onClick = { filePicker.launch(arrayOf("text/plain")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(stringResource(R.string.custom_passage_import_txt))
            }

            if (webArticleExtractor != null) {
                OutlinedButton(
                    onClick = { showUrlDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Language, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(stringResource(R.string.plugin_article_import_button))
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.reading_title_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(R.string.custom_passage_language),
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                enabledLanguages.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = {
                            language = lang
                            level = ProficiencyLevel.defaultFor(lang)
                        },
                        label = { Text(lang.nativeName) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.custom_passage_level),
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProficiencyLevel.forLanguage(language).forEach { candidate ->
                    FilterChip(
                        selected = level == candidate,
                        onClick = { level = candidate },
                        label = { Text(candidate.displayLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text(stringResource(R.string.custom_passage_content_label)) },
                placeholder = { Text(stringResource(R.string.custom_passage_content_hint)) },
                minLines = 8,
                maxLines = 20,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (title.isBlank() || content.isBlank()) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.custom_passage_validation_error)
                            )
                        }
                    } else {
                        scope.launch {
                            val existing = viewModel.findDuplicatePassage(title, content, language)
                            if (existing != null) {
                                duplicateMatch = existing
                            } else {
                                val id = viewModel.saveCustomPassage(title, content, language, level)
                                onSaved(id)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.custom_passage_save))
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showUrlDialog && webArticleExtractor != null) {
        AlertDialog(
            onDismissRequest = { if (!isFetchingUrl) showUrlDialog = false },
            title = { Text(stringResource(R.string.plugin_article_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://example.com/article") },
                        singleLine = true,
                        enabled = !isFetchingUrl,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isFetchingUrl) {
                        CircularProgressIndicator()
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isFetchingUrl && urlInput.isNotBlank(),
                    onClick = {
                        isFetchingUrl = true
                        scope.launch {
                            val article = webArticleExtractor.fetchArticle(urlInput)
                            isFetchingUrl = false
                            if (article != null) {
                                title = article.title
                                content = article.content
                                showUrlDialog = false
                                urlInput = ""
                            } else {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.plugin_article_import_failed)
                                )
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.plugin_article_import_action))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isFetchingUrl,
                    onClick = { showUrlDialog = false }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    duplicateMatch?.let { existing ->
        AlertDialog(
            onDismissRequest = { duplicateMatch = null },
            title = { Text(stringResource(R.string.import_duplicate_title)) },
            text = {
                Text(stringResource(R.string.import_duplicate_message, existing.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        duplicateMatch = null
                        onSaved(existing.id)
                    }
                ) {
                    Text(stringResource(R.string.import_duplicate_open_existing))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        duplicateMatch = null
                        scope.launch {
                            val id = viewModel.saveCustomPassage(title, content, language, level)
                            onSaved(id)
                        }
                    }
                ) {
                    Text(stringResource(R.string.import_duplicate_save_anyway))
                }
            }
        )
    }
}
