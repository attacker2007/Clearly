package com.clearly.studio.ui.speaking

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.R
import com.clearly.studio.domain.model.AudioRecordingState
import com.clearly.studio.domain.model.RecorderStatus
import com.clearly.studio.service.AudioRecordingService
import com.clearly.studio.ui.common.formatDuration
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioRecorderScreen(
    guidanceViewModel: SpeakingGuidanceViewModel,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val guidanceState by guidanceViewModel.uiState.collectAsStateWithLifecycle()

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true
    }

    var boundService by remember { mutableStateOf<AudioRecordingService?>(null) }
    var recordingName by remember { mutableStateOf("") }

    DisposableEffect(context) {
        val intent = Intent(context, AudioRecordingService::class.java)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val localBinder = service as? AudioRecordingService.LocalBinder
                boundService = localBinder?.getService()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                boundService = null
            }
        }
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        onDispose {
            runCatching { context.unbindService(connection) }
        }
    }

    val recorderState by (boundService?.state?.collectAsState()
        ?: remember { mutableStateOf(AudioRecordingState()) })

    LaunchedEffect(recorderState.errorMessage) {
        recorderState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            boundService?.clearError()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.audio_recorder_title)) },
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
        if (!hasAudioPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.audio_permission_rationale),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            val perms = buildList {
                                add(Manifest.permission.RECORD_AUDIO)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }.toTypedArray()
                            permissionLauncher.launch(perms)
                        }
                    ) {
                        Text(stringResource(R.string.action_grant_permission))
                    }
                    OutlinedButton(
                        onClick = {
                            val uri = Uri.fromParts("package", context.packageName, null)
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
                        }
                    ) {
                        Text(stringResource(R.string.action_open_settings))
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                OutlinedTextField(
                    value = recordingName,
                    onValueChange = { recordingName = it },
                    label = { Text(stringResource(R.string.speaking_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SpeakingGuidanceRecorderPanel(
                    viewModel = guidanceViewModel,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val statusLabel = when (recorderState.status) {
                        RecorderStatus.IDLE -> stringResource(R.string.audio_status_ready)
                        RecorderStatus.RECORDING -> stringResource(R.string.audio_status_recording)
                        RecorderStatus.PAUSED -> stringResource(R.string.audio_status_paused)
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (recorderState.status == RecorderStatus.RECORDING) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = formatDuration(recorderState.elapsedMs),
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Light,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    AudioWaveformIndicator(
                        amplitudes = recorderState.amplitudes,
                        isActive = recorderState.status == RecorderStatus.RECORDING,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                    )
                    recorderState.interruptedReason?.let { reason ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    when (recorderState.status) {
                        RecorderStatus.IDLE -> {
                            Button(
                                onClick = {
                                    val serviceIntent = Intent(context, AudioRecordingService::class.java)
                                    context.startService(serviceIntent)
                                    boundService?.startRecording()
                                },
                                shape = CircleShape,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.audio_action_start),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        RecorderStatus.RECORDING -> {
                            FilledTonalButton(
                                onClick = { boundService?.pauseRecording() }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.audio_action_pause))
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        val finalName = recordingName.trim().ifEmpty { guidanceState.guidance?.title.orEmpty() }
                                        val saved = boundService?.stopAndSave(finalName)
                                        if (saved != null) {
                                            recordingName = ""
                                            snackbarHostState.showSnackbar(
                                                context.getString(R.string.speaking_saved_message, saved.name)
                                            )
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.audio_action_stop_save))
                            }
                        }

                        RecorderStatus.PAUSED -> {
                            FilledTonalButton(
                                onClick = { boundService?.resumeRecording() }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.audio_action_resume))
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        val finalName = recordingName.trim().ifEmpty { guidanceState.guidance?.title.orEmpty() }
                                        val saved = boundService?.stopAndSave(finalName)
                                        if (saved != null) {
                                            recordingName = ""
                                            snackbarHostState.showSnackbar(
                                                context.getString(R.string.speaking_saved_message, saved.name)
                                            )
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.audio_action_stop_save))
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun AudioWaveformIndicator(
    amplitudes: List<Float>,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val idleColor = MaterialTheme.colorScheme.outline

    Canvas(modifier = modifier) {
        val barCount = 48
        val barWidth = size.width / (barCount * 1.8f)
        val gap = barWidth * 0.8f
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val sampleIndex = amplitudes.size - barCount + i
            val level = if (sampleIndex >= 0) amplitudes[sampleIndex] else 0.08f
            val barHeight = (size.height * level).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = if (isActive && sampleIndex >= 0) activeColor else idleColor,
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
