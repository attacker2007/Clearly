package com.clearly.studio.ui.reading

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudQueue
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.R
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingLength
import com.clearly.studio.domain.provider.GenerationErrorReason

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeneratePassageScreen(
    viewModel: GeneratePassageViewModel,
    onGenerated: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val enabledLanguages by com.clearly.studio.domain.language.LanguageRegistry.enabledReadingLanguages.collectAsStateWithLifecycle()

    LaunchedEffect(state.generatedPassageId) {
        state.generatedPassageId?.let { id ->
            viewModel.consumeGeneratedNavigation()
            onGenerated(id)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.generate_title)) },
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
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.generate_online_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!state.isAiConfigured) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.generate_not_configured),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onOpenSettings) {
                            Text(stringResource(R.string.action_open_settings))
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.generate_language),
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                enabledLanguages.forEach { lang ->
                    FilterChip(
                        selected = state.language == lang,
                        onClick = { viewModel.selectLanguage(lang) },
                        label = { Text(lang.nativeName) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.generate_level),
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProficiencyLevel.forLanguage(state.language).forEach { level ->
                    FilterChip(
                        selected = state.level == level,
                        onClick = { viewModel.selectLevel(level) },
                        label = { Text(level.displayLabel) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.generate_length),
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingLength.entries.forEach { len ->
                    val label = when (len) {
                        ReadingLength.SHORT -> stringResource(R.string.generate_length_short)
                        ReadingLength.MEDIUM -> stringResource(R.string.generate_length_medium)
                        ReadingLength.LONG -> stringResource(R.string.generate_length_long)
                    }
                    FilterChip(
                        selected = state.length == len,
                        onClick = { viewModel.selectLength(len) },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.generate_topic_label),
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.savedTopics.forEach { saved ->
                    val displayLabel = if (saved.equals(AppSettings.DEFAULT_TOPIC, ignoreCase = true)) {
                        stringResource(R.string.topic_general)
                    } else {
                        saved
                    }
                    FilterChip(
                        selected = state.topic.trim().equals(saved, ignoreCase = true) ||
                            state.topic.trim().equals(displayLabel, ignoreCase = true),
                        onClick = { viewModel.setTopic(saved) },
                        label = { Text(displayLabel) },
                        trailingIcon = if (state.savedTopics.size > 1) {
                            {
                                IconButton(
                                    onClick = { viewModel.removeSavedTopic(saved) },
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.generate_remove_topic),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        } else {
                            null
                        }
                    )
                }
            }

            val canSaveTopic = state.topic.trim().isNotEmpty() &&
                state.savedTopics.none { it.equals(state.topic.trim(), ignoreCase = true) }

            OutlinedTextField(
                value = state.topic,
                onValueChange = viewModel::setTopic,
                label = { Text(stringResource(R.string.generate_custom_subject_label)) },
                placeholder = { Text(stringResource(R.string.generate_custom_topic_hint)) },
                singleLine = true,
                trailingIcon = {
                    if (canSaveTopic) {
                        IconButton(onClick = viewModel::saveCurrentTopic) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.generate_save_topic)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (canSaveTopic) {
                OutlinedButton(onClick = viewModel::saveCurrentTopic) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.generate_save_topic))
                }
            }

            state.errorReason?.let { reason ->
                val message = when (reason) {
                    GenerationErrorReason.NOT_CONFIGURED -> stringResource(R.string.generate_not_configured)
                    GenerationErrorReason.OFFLINE -> stringResource(R.string.generate_error_offline)
                    GenerationErrorReason.UNAUTHORIZED -> stringResource(R.string.generate_error_unauthorized)
                    GenerationErrorReason.QUOTA_EXCEEDED -> stringResource(R.string.generate_error_quota)
                    GenerationErrorReason.TIMEOUT -> stringResource(R.string.generate_error_timeout)
                    GenerationErrorReason.INVALID_RESPONSE,
                    GenerationErrorReason.NETWORK_ERROR -> stringResource(R.string.generate_error_generic)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(onClick = viewModel::generate) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }

            Button(
                onClick = viewModel::generate,
                enabled = !state.isLoading && state.topic.trim().isNotEmpty() && state.isAiConfigured,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.generate_loading))
                } else {
                    Text(stringResource(R.string.generate_button))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
