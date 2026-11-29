package com.clearly.studio.ui.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.BuildConfig
import com.clearly.studio.R
import com.clearly.studio.domain.language.LanguageRegistry
import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AiProviderType
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ThemeMode
import com.clearly.studio.domain.model.VideoQualityPreset
import com.clearly.studio.ui.common.formatFileSize
import com.clearly.studio.ui.theme.ThemeRegistry
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenPlugins: (String?) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val storage by viewModel.storageSummary.collectAsStateWithLifecycle()
    val enabledReadingLanguages by LanguageRegistry.enabledReadingLanguages.collectAsStateWithLifecycle()
    val enabledUiLanguages by LanguageRegistry.enabledUiLanguages.collectAsStateWithLifecycle()

    var providerType by remember(settings.aiConfig.providerType) { mutableStateOf(settings.aiConfig.providerType) }
    var apiKeyInput by remember(settings.aiConfig.apiKey) { mutableStateOf(settings.aiConfig.apiKey) }
    var modelInput by remember(settings.aiConfig.modelName) { mutableStateOf(settings.aiConfig.modelName) }
    var proxyInput by remember(settings.aiConfig.customProxyUrl) { mutableStateOf(settings.aiConfig.customProxyUrl) }
    var openAiBaseUrlInput by remember(settings.aiConfig.openAiBaseUrl) { mutableStateOf(settings.aiConfig.openAiBaseUrl) }
    var openAiApiKeyInput by remember(settings.aiConfig.openAiApiKey) { mutableStateOf(settings.aiConfig.openAiApiKey) }
    var openAiModelInput by remember(settings.aiConfig.openAiModelName) { mutableStateOf(settings.aiConfig.openAiModelName) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageSummary()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Appearance & App Language
            SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                        label = { Text(stringResource(R.string.settings_theme_system)) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                        label = { Text(stringResource(R.string.settings_theme_light)) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                        label = { Text(stringResource(R.string.settings_theme_dark)) }
                    )
                }

                Text(stringResource(R.string.settings_theme_palette), style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeRegistry.all().forEach { palette ->
                        FilterChip(
                            selected = settings.themePaletteId == palette.id,
                            onClick = { viewModel.setThemePaletteId(palette.id) },
                            label = { Text(palette.displayName) }
                        )
                    }
                }

                Text(stringResource(R.string.settings_ui_language), style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    enabledUiLanguages.forEach { option ->
                        val label = if (option.tag == LanguageRegistry.SYSTEM_UI_LANGUAGE_TAG) {
                            stringResource(R.string.settings_theme_system)
                        } else {
                            option.nativeLabel
                        }
                        FilterChip(
                            selected = settings.uiLanguageTag == option.tag,
                            onClick = { viewModel.setUiLanguageTag(option.tag) },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { onOpenPlugins("LANGUAGE") },
                        label = { Text(stringResource(R.string.settings_more_languages)) }
                    )
                }
            }

            // Reading defaults & dictionary
            SettingsSection(title = stringResource(R.string.settings_section_reading)) {
                Text(stringResource(R.string.settings_default_language), style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    enabledReadingLanguages.forEach { lang ->
                        FilterChip(
                            selected = settings.defaultLanguage == lang,
                            onClick = { viewModel.setDefaultLanguage(lang) },
                            label = { Text(lang.nativeName) }
                        )
                    }
                }

                Text(stringResource(R.string.settings_main_language), style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = stringResource(R.string.settings_main_language_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    enabledReadingLanguages.forEach { lang ->
                        FilterChip(
                            selected = settings.mainLanguage == lang,
                            onClick = { viewModel.setMainLanguage(lang) },
                            label = { Text(lang.nativeName) }
                        )
                    }
                }

                Text(stringResource(R.string.settings_default_level), style = MaterialTheme.typography.bodyMedium)
                val activeLevel = settings.defaultProficiencyFor(settings.defaultLanguage)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ProficiencyLevel.forLanguage(settings.defaultLanguage).forEach { level ->
                        FilterChip(
                            selected = activeLevel == level,
                            onClick = { viewModel.setDefaultProficiency(level) },
                            label = { Text(level.displayLabel) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.settings_online_dictionary),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(R.string.settings_online_dictionary_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.enableOnlineDictionaryFallback,
                        onCheckedChange = viewModel::setOnlineDictionaryFallback
                    )
                }

                if (viewModel.availableDictionaries.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_dictionaries_active),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(R.string.settings_dictionaries_active_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        viewModel.availableDictionaries.forEach { provider ->
                            FilterChip(
                                selected = provider.id in settings.enabledDictionaryIds,
                                onClick = { viewModel.toggleDictionaryEnabled(provider.id) },
                                label = { Text(provider.displayName) }
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.settings_dictionary_default),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        viewModel.availableDictionaries
                            .filter { it.id in settings.enabledDictionaryIds }
                            .forEach { provider ->
                                FilterChip(
                                    selected = settings.defaultDictionaryId == provider.id,
                                    onClick = { viewModel.setDefaultDictionary(provider.id) },
                                    label = { Text(provider.displayName) }
                                )
                            }
                    }
                }
            }

            // Recording preferences
            SettingsSection(title = stringResource(R.string.settings_section_recording)) {
                Text(stringResource(R.string.settings_video_quality), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.videoQuality == VideoQualityPreset.STANDARD,
                        onClick = { viewModel.setVideoQuality(VideoQualityPreset.STANDARD) },
                        label = { Text(stringResource(R.string.video_quality_standard)) }
                    )
                    FilterChip(
                        selected = settings.videoQuality == VideoQualityPreset.HIGH,
                        onClick = { viewModel.setVideoQuality(VideoQualityPreset.HIGH) },
                        label = { Text(stringResource(R.string.video_quality_high)) }
                    )
                }
            }

            // AI Provider
            SettingsSection(title = stringResource(R.string.settings_section_ai)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = stringResource(R.string.settings_ai_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Text(stringResource(R.string.settings_ai_provider), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = providerType == AiProviderType.GEMINI,
                        onClick = { providerType = AiProviderType.GEMINI },
                        label = { Text(stringResource(R.string.settings_ai_provider_gemini)) }
                    )
                    FilterChip(
                        selected = providerType == AiProviderType.OPENAI_COMPATIBLE,
                        onClick = { providerType = AiProviderType.OPENAI_COMPATIBLE },
                        label = { Text(stringResource(R.string.settings_ai_provider_openai)) }
                    )
                }

                if (providerType == AiProviderType.GEMINI) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text(stringResource(R.string.settings_ai_api_key)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text(stringResource(R.string.settings_ai_model)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = proxyInput,
                        onValueChange = { proxyInput = it },
                        label = { Text(stringResource(R.string.settings_ai_proxy_url)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                openAiBaseUrlInput = AiProviderConfig.DEFAULT_OPENAI_BASE_URL
                                if (openAiModelInput.isBlank() || openAiModelInput == "gpt-4o-mini") {
                                    openAiModelInput = AiProviderConfig.DEFAULT_OPENAI_MODEL
                                }
                            }
                        ) {
                            Text(stringResource(R.string.settings_ai_preset_openrouter))
                        }
                        OutlinedButton(
                            onClick = {
                                openAiBaseUrlInput = AiProviderConfig.OPENAI_OFFICIAL_BASE_URL
                                if (openAiModelInput.isBlank() || openAiModelInput == AiProviderConfig.DEFAULT_OPENAI_MODEL) {
                                    openAiModelInput = "gpt-4o-mini"
                                }
                            }
                        ) {
                            Text(stringResource(R.string.settings_ai_preset_openai))
                        }
                    }
                    OutlinedTextField(
                        value = openAiBaseUrlInput,
                        onValueChange = { openAiBaseUrlInput = it },
                        label = { Text(stringResource(R.string.settings_ai_openai_base_url)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = openAiApiKeyInput,
                        onValueChange = { openAiApiKeyInput = it },
                        label = { Text(stringResource(R.string.settings_ai_openai_api_key)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = openAiModelInput,
                        onValueChange = { openAiModelInput = it },
                        label = { Text(stringResource(R.string.settings_ai_openai_model)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = {
                        viewModel.saveAiConfig(
                            AiProviderConfig(
                                providerType = providerType,
                                apiKey = apiKeyInput,
                                modelName = modelInput,
                                customProxyUrl = proxyInput,
                                openAiBaseUrl = openAiBaseUrlInput,
                                openAiApiKey = openAiApiKeyInput,
                                openAiModelName = openAiModelInput
                            )
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.settings_ai_saved)
                            )
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            // Local storage
            SettingsSection(title = stringResource(R.string.settings_section_storage)) {
                Text(
                    text = stringResource(
                        R.string.settings_storage_recordings,
                        storage.audioCount,
                        storage.videoCount,
                        formatFileSize(storage.totalMediaBytes)
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(
                        R.string.settings_storage_reading,
                        storage.passageCount,
                        storage.vocabularyCount
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.settings_storage_cache, storage.cachedDictionaryCount),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(
                        R.string.settings_storage_free,
                        formatFileSize(storage.availableStorageBytes)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.settings_storage_paths,
                        storage.audioLocationDisplay,
                        storage.videoLocationDisplay
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (storage.cachedDictionaryCount > 0) {
                    OutlinedButton(onClick = viewModel::clearDictionaryCache) {
                        Text(stringResource(R.string.settings_clear_dict_cache))
                    }
                }
            }

            // Plugins & Extensions
            SettingsSection(title = stringResource(R.string.settings_section_plugins)) {
                Text(
                    text = stringResource(R.string.settings_plugins_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { onOpenPlugins(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_manage_plugins))
                }
                viewModel.installedPlugins.forEach { plugin ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${plugin.name} · v${plugin.version}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = plugin.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // About
            SettingsSection(title = stringResource(R.string.settings_section_about)) {
                Text(
                    text = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.settings_about_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        content()
        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
    }
}
