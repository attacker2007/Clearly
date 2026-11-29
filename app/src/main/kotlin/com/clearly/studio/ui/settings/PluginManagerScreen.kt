package com.clearly.studio.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.clearly.studio.data.plugin.AnkiAndBackupService.toDomain
import com.clearly.studio.data.plugin.BackupParseOutcome
import com.clearly.studio.data.plugin.PluginManager
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.plugin.ManagedPluginState
import com.clearly.studio.domain.plugin.PluginIds
import com.clearly.studio.domain.repository.ReadingRepository
import com.clearly.studio.domain.repository.VocabularyRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginManagerScreen(
    pluginManager: PluginManager,
    readingRepository: ReadingRepository,
    vocabularyRepository: VocabularyRepository,
    json: Json,
    defaultLanguage: ReadingLanguage,
    initialCategory: String? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val plugins by pluginManager.plugins.collectAsStateWithLifecycle()
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var isUpdatingAll by remember { mutableStateOf(false) }
    var busyPluginId by remember { mutableStateOf<String?>(null) }
    var showAddUrlDialog by remember { mutableStateOf(false) }
    var communityUrlInput by remember { mutableStateOf("") }
    var restoreReportDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Automatically check online catalog & manifests for updates when opening Plugin Manager
    LaunchedEffect(Unit) {
        isCheckingUpdates = true
        runCatching { pluginManager.checkForUpdates() }
        isCheckingUpdates = false
    }

    val availableUpdateCount = remember(plugins) { plugins.count { it.hasUpdate } }

    val categories = remember(plugins) {
        plugins.map { it.manifest.category }.distinct()
    }
    val filteredPlugins = remember(plugins, selectedCategory) {
        if (selectedCategory == null) {
            plugins
        } else {
            plugins.filter { it.manifest.category.equals(selectedCategory, ignoreCase = true) }
        }
    }

    val glossaryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!content.isNullOrBlank()) {
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "custom_glossary.txt"
                    val count = pluginManager.importCustomGlossary(fileName, content, defaultLanguage)
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.plugin_glossary_imported, count)
                    )
                }
            }
        }
    }

    val backupExportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val passages = readingRepository.observePassages().first()
                val vocab = vocabularyRepository.observeVocabulary().first()
                val backupText = AnkiAndBackupService.exportBackupJson(
                    passages = passages,
                    vocabulary = vocab,
                    installedPlugins = pluginManager.installedRecords(),
                    json = json
                )
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(backupText) }
                }.onSuccess {
                    snackbarHostState.showSnackbar(context.getString(R.string.plugin_backup_exported))
                }
            }
        }
    }

    val backupImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (raw == null) {
                    restoreReportDialog = context.getString(R.string.plugin_backup_error_title) to
                        context.getString(R.string.plugin_backup_unreadable)
                    return@launch
                }
                when (val outcome = AnkiAndBackupService.parseAndValidateBackup(raw, json)) {
                    is BackupParseOutcome.Error -> {
                        restoreReportDialog = context.getString(R.string.plugin_backup_error_title) to
                            outcome.reason
                    }
                    is BackupParseOutcome.Success -> {
                        val archive = outcome.archive
                        var importedPassages = 0
                        var skippedPassages = 0
                        archive.passages.forEach { dto ->
                            val domain = dto.toDomain()
                            val existing = readingRepository.findDuplicatePassage(
                                domain.title,
                                domain.content,
                                domain.language
                            )
                            if (existing == null) {
                                readingRepository.insertPassage(domain)
                                importedPassages++
                            } else {
                                skippedPassages++
                            }
                        }
                        var importedVocab = 0
                        archive.vocabulary.forEach { dto ->
                            val domain = dto.toDomain()
                            if (!vocabularyRepository.isWordSaved(domain.word, domain.language)) {
                                vocabularyRepository.saveWord(domain)
                                importedVocab++
                            }
                        }
                        if (archive.installedPlugins.isNotEmpty()) {
                            pluginManager.restoreInstalledPlugins(archive.installedPlugins)
                        }
                        val summary = context.getString(
                            R.string.plugin_backup_restored_dedup,
                            importedPassages,
                            skippedPassages,
                            importedVocab
                        )
                        if (outcome.warnings.isNotEmpty()) {
                            val details = buildString {
                                appendLine(summary)
                                appendLine()
                                appendLine(context.getString(R.string.plugin_backup_warnings_header))
                                outcome.warnings.forEach { w -> appendLine("• $w") }
                            }.trim()
                            restoreReportDialog = context.getString(R.string.plugin_backup_restored_with_warnings) to details
                        } else {
                            snackbarHostState.showSnackbar(summary)
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.plugins_manager_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showAddUrlDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.AddLink,
                            contentDescription = stringResource(R.string.plugins_add_url)
                        )
                    }
                    IconButton(
                        enabled = !isCheckingUpdates,
                        onClick = {
                            isCheckingUpdates = true
                            scope.launch {
                                val count = pluginManager.checkForUpdates()
                                isCheckingUpdates = false
                                snackbarHostState.showSnackbar(
                                    if (count > 0) {
                                        context.getString(R.string.plugins_updates_found, count)
                                    } else {
                                        context.getString(R.string.plugins_up_to_date)
                                    }
                                )
                            }
                        }
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.plugins_check_updates)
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.plugins_manager_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (availableUpdateCount > 0) {
                item {
                    Button(
                        enabled = !isUpdatingAll,
                        onClick = {
                            isUpdatingAll = true
                            scope.launch {
                                val updated = pluginManager.updateAllAvailable()
                                isUpdatingAll = false
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.plugins_updated_all_toast, updated)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.plugins_update_all, availableUpdateCount))
                    }
                }
            }

            if (categories.isNotEmpty()) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(stringResource(R.string.reading_filter_all)) }
                        )
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory.equals(cat, ignoreCase = true),
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }

            items(filteredPlugins, key = { it.id }) { item ->
                PluginCard(
                    plugin = item,
                    isBusy = busyPluginId == item.id,
                    onInstallOrUpdate = {
                        busyPluginId = item.id
                        scope.launch {
                            val res = pluginManager.installOrUpdate(item.id)
                            busyPluginId = null
                            res.onSuccess { rec ->
                                snackbarHostState.showSnackbar(
                                    context.getString(
                                        R.string.plugins_installed_toast,
                                        rec.manifest.name,
                                        rec.installedVersion
                                    )
                                )
                            }
                        }
                    },
                    onToggleEnabled = { enabled ->
                        scope.launch { pluginManager.setEnabled(item.id, enabled) }
                    },
                    onUninstall = {
                        scope.launch {
                            pluginManager.uninstall(item.id)
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.plugins_uninstalled_toast, item.manifest.name)
                            )
                        }
                    },
                    extraActions = {
                        if (item.isEnabled && item.id == PluginIds.YOMITAN_IMPORTER) {
                            OutlinedButton(
                                onClick = { glossaryPicker.launch(arrayOf("*/*")) }
                            ) {
                                Text(stringResource(R.string.plugin_glossary_import_action))
                            }
                        }
                        if (item.isEnabled && item.id == PluginIds.LOCAL_BACKUP) {
                            OutlinedButton(
                                onClick = { backupExportPicker.launch("clearly_backup.json") }
                            ) {
                                Text(stringResource(R.string.plugin_backup_export_action))
                            }
                            OutlinedButton(
                                onClick = { backupImportPicker.launch(arrayOf("application/json", "*/*")) }
                            ) {
                                Text(stringResource(R.string.plugin_backup_import_action))
                            }
                        }
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showAddUrlDialog) {
        AlertDialog(
            onDismissRequest = { showAddUrlDialog = false },
            title = { Text(stringResource(R.string.plugins_add_url)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.plugins_add_url_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = communityUrlInput,
                        onValueChange = { communityUrlInput = it },
                        placeholder = { Text("https://.../plugin.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = communityUrlInput.isNotBlank(),
                    onClick = {
                        val url = communityUrlInput
                        showAddUrlDialog = false
                        communityUrlInput = ""
                        scope.launch {
                            val res = pluginManager.addCommunityUrl(url)
                            snackbarHostState.showSnackbar(
                                res.getOrElse { it.localizedMessage ?: "Failed to add URL" }
                            )
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUrlDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    restoreReportDialog?.let { (dialogTitle, dialogBody) ->
        AlertDialog(
            onDismissRequest = { restoreReportDialog = null },
            title = { Text(dialogTitle) },
            text = { Text(dialogBody, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { restoreReportDialog = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PluginCard(
    plugin: ManagedPluginState,
    isBusy: Boolean,
    onInstallOrUpdate: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onUninstall: () -> Unit,
    extraActions: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = plugin.manifest.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val versionMeta = if (plugin.installedVersion != null) {
                        "v${plugin.installedVersion} · ${plugin.manifest.author} · ${plugin.manifest.category}"
                    } else {
                        "v${plugin.availableVersion} · ${plugin.manifest.author} · ${plugin.manifest.category}"
                    }
                    Text(
                        text = versionMeta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (plugin.isInstalled) {
                    Switch(
                        checked = plugin.isEnabled,
                        onCheckedChange = onToggleEnabled
                    )
                }
            }

            Text(
                text = plugin.manifest.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!plugin.isInstalled) {
                    Button(
                        enabled = !isBusy,
                        onClick = onInstallOrUpdate
                    ) {
                        Text(stringResource(R.string.plugins_install))
                    }
                } else {
                    if (plugin.hasUpdate) {
                        FilledTonalButton(
                            enabled = !isBusy,
                            onClick = onInstallOrUpdate
                        ) {
                            Text(stringResource(R.string.plugins_update_to, plugin.availableVersion))
                        }
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = onUninstall
                    ) {
                        Text(stringResource(R.string.plugins_uninstall))
                    }
                }
                extraActions()
            }
        }
    }
}
