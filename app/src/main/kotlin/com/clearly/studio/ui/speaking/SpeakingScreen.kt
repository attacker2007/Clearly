package com.clearly.studio.ui.speaking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.R
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingSortOrder
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.ui.common.ConfirmDeleteDialog
import com.clearly.studio.ui.common.EmptyStateView
import com.clearly.studio.ui.common.RenameDialog
import com.clearly.studio.ui.common.formatDateTime
import com.clearly.studio.ui.common.formatDuration
import com.clearly.studio.ui.common.formatFileSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakingScreen(
    viewModel: SpeakingViewModel,
    guidanceViewModel: SpeakingGuidanceViewModel,
    onOpenAudioRecorder: () -> Unit,
    onOpenVideoRecorder: () -> Unit,
    onOpenPlayer: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var renamingTarget by remember { mutableStateOf<Recording?>(null) }
    var deletingTarget by remember { mutableStateOf<Recording?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.speaking_title),
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_settings)
                        )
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudioActionTile(
                        title = stringResource(R.string.speaking_record_audio),
                        icon = Icons.Outlined.Mic,
                        onClick = onOpenAudioRecorder,
                        modifier = Modifier.weight(1f)
                    )
                    StudioActionTile(
                        title = stringResource(R.string.speaking_record_video),
                        icon = Icons.Outlined.Videocam,
                        onClick = onOpenVideoRecorder,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SpeakingGuidanceCard(
                    viewModel = guidanceViewModel,
                    onOpenSettings = onOpenSettings
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.speaking_library_heading),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    placeholder = { Text(stringResource(R.string.speaking_search_hint)) },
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SortChip(
                        label = stringResource(R.string.speaking_sort_newest),
                        selected = state.sortOrder == RecordingSortOrder.DATE_DESC,
                        onClick = { viewModel.setSortOrder(RecordingSortOrder.DATE_DESC) }
                    )
                    SortChip(
                        label = stringResource(R.string.speaking_sort_oldest),
                        selected = state.sortOrder == RecordingSortOrder.DATE_ASC,
                        onClick = { viewModel.setSortOrder(RecordingSortOrder.DATE_ASC) }
                    )
                    SortChip(
                        label = stringResource(R.string.speaking_sort_name),
                        selected = state.sortOrder == RecordingSortOrder.NAME_ASC,
                        onClick = { viewModel.setSortOrder(RecordingSortOrder.NAME_ASC) }
                    )
                }
            }

            if (state.recordings.isEmpty()) {
                item {
                    EmptyStateView(
                        title = stringResource(R.string.speaking_empty_title),
                        subtitle = stringResource(R.string.speaking_empty_subtitle)
                    )
                }
            } else {
                items(state.recordings, key = { it.id }) { recording ->
                    val isMissing = recording.id in state.missingRecordingIds
                    RecordingRow(
                        recording = recording,
                        isMissing = isMissing,
                        onClick = { onOpenPlayer(recording.id) },
                        onRename = { renamingTarget = recording },
                        onDelete = { deletingTarget = recording }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 0.5.dp
                    )
                }
            }
        }
    }

    renamingTarget?.let { target ->
        RenameDialog(
            title = stringResource(R.string.speaking_rename_title),
            label = stringResource(R.string.speaking_name_label),
            initialValue = target.name,
            onConfirm = { newName ->
                viewModel.renameRecording(target.id, newName)
                renamingTarget = null
            },
            onDismiss = { renamingTarget = null }
        )
    }

    deletingTarget?.let { target ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.speaking_delete_title),
            message = stringResource(R.string.speaking_delete_message, target.name),
            onConfirm = {
                viewModel.deleteRecording(target)
                deletingTarget = null
            },
            onDismiss = { deletingTarget = null }
        )
    }
}

@Composable
private fun StudioActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SortChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
    )
}

@Composable
private fun RecordingRow(
    recording: Recording,
    isMissing: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (recording.type == RecordingType.AUDIO) {
                Icons.Outlined.Mic
            } else {
                Icons.Outlined.Videocam
            },
            contentDescription = null,
            tint = if (isMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = recording.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val typeLabel = if (recording.type == RecordingType.AUDIO) {
                stringResource(R.string.speaking_type_audio)
            } else {
                stringResource(R.string.speaking_type_video)
            }
            Text(
                text = "$typeLabel · ${formatDuration(recording.durationMs)} · ${formatFileSize(recording.sizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDateTime(recording.createdAtMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            recording.passageTitle?.takeIf { it.isNotBlank() }?.let { linkedTitle ->
                Text(
                    text = stringResource(R.string.speaking_from_passage, linkedTitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isMissing) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.speaking_missing_file),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_rename)) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}
