package com.clearly.studio.ui.speaking

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording as CameraRecording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.R
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.model.RecorderStatus
import com.clearly.studio.domain.model.VideoQualityPreset
import com.clearly.studio.ui.common.formatDuration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoRecorderScreen(
    speakingViewModel: SpeakingViewModel,
    initialQuality: VideoQualityPreset,
    passage: ReadingPassage? = null,
    guidanceViewModel: SpeakingGuidanceViewModel? = null,
    onOpenSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val emptyGuidanceFlow = remember { MutableStateFlow(SpeakingGuidanceUiState()) }
    val guidanceState by (guidanceViewModel?.uiState ?: emptyGuidanceFlow).collectAsStateWithLifecycle()
    val canShowGuidance = passage == null && guidanceViewModel != null
    var showGuidancePanel by remember(canShowGuidance) {
        mutableStateOf(canShowGuidance && guidanceState.guidance != null)
    }

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = results[Manifest.permission.CAMERA] == true &&
            results[Manifest.permission.RECORD_AUDIO] == true
    }

    var useFrontCamera by remember { mutableStateOf(true) }
    var qualityPreset by remember { mutableStateOf(initialQuality) }
    var recorderStatus by remember { mutableStateOf(RecorderStatus.IDLE) }
    var durationMs by remember { mutableLongStateOf(0L) }

    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<CameraRecording?>(null) }
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(hasPermissions, useFrontCamera, qualityPreset) {
        if (!hasPermissions) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val quality = when (qualityPreset) {
                    VideoQualityPreset.STANDARD -> Quality.HD
                    VideoQualityPreset.HIGH -> Quality.FHD
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(quality))
                    .build()
                val capture = VideoCapture.withOutput(recorder)
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                videoCapture = capture
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.video_recorder_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (canShowGuidance && hasPermissions) {
                        IconButton(onClick = { showGuidancePanel = !showGuidancePanel }) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = stringResource(R.string.speaking_guidance_toggle),
                                tint = if (showGuidancePanel) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    LocalContentColor.current
                                }
                            )
                        }
                    }
                    if (recorderStatus == RecorderStatus.IDLE && hasPermissions) {
                        TextButton(
                            onClick = {
                                qualityPreset = if (qualityPreset == VideoQualityPreset.STANDARD) {
                                    VideoQualityPreset.HIGH
                                } else {
                                    VideoQualityPreset.STANDARD
                                }
                            }
                        ) {
                            Text(
                                text = if (qualityPreset == VideoQualityPreset.STANDARD) {
                                    stringResource(R.string.video_quality_standard)
                                } else {
                                    stringResource(R.string.video_quality_high)
                                }
                            )
                        }
                        IconButton(onClick = { useFrontCamera = !useFrontCamera }) {
                            Icon(
                                imageVector = Icons.Outlined.Cameraswitch,
                                contentDescription = stringResource(R.string.video_flip_camera)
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
        if (!hasPermissions) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.video_permission_rationale),
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(
                            when {
                                passage != null -> 0.45f
                                canShowGuidance && showGuidancePanel -> 0.50f
                                else -> 1f
                            }
                        )
                ) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (recorderStatus != RecorderStatus.IDLE) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                        ) {
                            Text(
                                text = formatDuration(durationMs),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (recorderStatus == RecorderStatus.RECORDING) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (passage != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.55f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = passage.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = passage.content,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 17.sp,
                                lineHeight = 27.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                } else if (canShowGuidance && showGuidancePanel) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.50f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        SpeakingGuidanceVideoSheetContent(
                            viewModel = guidanceViewModel,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                        .padding(vertical = 16.dp, horizontal = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (recorderStatus) {
                        RecorderStatus.IDLE -> {
                            Button(
                                onClick = {
                                    if (!speakingViewModel.hasEnoughStorage()) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                context.getString(R.string.speaking_low_storage)
                                            )
                                        }
                                        return@Button
                                    }
                                    val capture = videoCapture ?: return@Button
                                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    val activeGuidance = if (canShowGuidance && showGuidancePanel) {
                                        guidanceState.guidance
                                    } else {
                                        null
                                    }
                                    val displayTitle = when {
                                        passage != null -> "Read · ${passage.title}"
                                        activeGuidance != null -> activeGuidance.title
                                        else -> "Video · ${
                                            SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
                                        }"
                                    }
                                    var fallbackFilePath: String? = null

                                    val pending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        val values = ContentValues().apply {
                                            put(MediaStore.MediaColumns.DISPLAY_NAME, "Video_$timestamp.mp4")
                                            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                                            put(
                                                MediaStore.Video.Media.RELATIVE_PATH,
                                                "${Environment.DIRECTORY_MOVIES}/Clearly/Speaking/Video"
                                            )
                                        }
                                        val options = MediaStoreOutputOptions.Builder(
                                            context.contentResolver,
                                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                                        ).setContentValues(values).build()
                                        capture.output.prepareRecording(context, options)
                                    } else {
                                        val dir = File(
                                            context.getExternalFilesDir(null) ?: context.filesDir,
                                            "Speaking/Video"
                                        ).apply { mkdirs() }
                                        val file = File(dir, "Video_$timestamp.mp4")
                                        fallbackFilePath = file.absolutePath
                                        val options = FileOutputOptions.Builder(file).build()
                                        capture.output.prepareRecording(context, options)
                                    }

                                    try {
                                        activeRecording = pending
                                            .withAudioEnabled()
                                            .start(ContextCompat.getMainExecutor(context)) { event ->
                                                when (event) {
                                                    is VideoRecordEvent.Start -> {
                                                        recorderStatus = RecorderStatus.RECORDING
                                                        durationMs = 0L
                                                    }
                                                    is VideoRecordEvent.Pause -> {
                                                        recorderStatus = RecorderStatus.PAUSED
                                                    }
                                                    is VideoRecordEvent.Resume -> {
                                                        recorderStatus = RecorderStatus.RECORDING
                                                    }
                                                    is VideoRecordEvent.Status -> {
                                                        durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                                                    }
                                                    is VideoRecordEvent.Finalize -> {
                                                        recorderStatus = RecorderStatus.IDLE
                                                        activeRecording = null
                                                        if (!event.hasError()) {
                                                            val outputUri = event.outputResults.outputUri.toString()
                                                            val recordedDuration =
                                                                event.recordingStats.recordedDurationNanos / 1_000_000L
                                                            scope.launch {
                                                                val saved = speakingViewModel.saveVideoRecording(
                                                                    name = displayTitle,
                                                                    contentUri = outputUri,
                                                                    filePath = fallbackFilePath,
                                                                    durationMs = recordedDuration,
                                                                    passageId = passage?.id,
                                                                    passageTitle = passage?.title
                                                                )
                                                                if (saved != null) {
                                                                    snackbarHostState.showSnackbar(
                                                                        context.getString(
                                                                            R.string.speaking_saved_message,
                                                                            saved.name
                                                                        )
                                                                    )
                                                                } else {
                                                                    snackbarHostState.showSnackbar(
                                                                        context.getString(R.string.speaking_save_failed)
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(
                                                                    context.getString(R.string.video_error_start)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                    } catch (_: SecurityException) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                context.getString(R.string.video_permission_rationale)
                                            )
                                        }
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FiberManualRecord,
                                    contentDescription = stringResource(R.string.audio_action_start),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        RecorderStatus.RECORDING -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                FilledTonalButton(onClick = { activeRecording?.pause() }) {
                                    Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.audio_action_pause))
                                }
                                Button(
                                    onClick = { activeRecording?.stop() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.audio_action_stop_save))
                                }
                            }
                        }

                        RecorderStatus.PAUSED -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                FilledTonalButton(onClick = { activeRecording?.resume() }) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.audio_action_resume))
                                }
                                Button(
                                    onClick = { activeRecording?.stop() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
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
