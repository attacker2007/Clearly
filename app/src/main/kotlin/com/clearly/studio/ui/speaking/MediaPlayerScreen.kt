package com.clearly.studio.ui.speaking

import android.content.ComponentName
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.clearly.studio.R
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.service.AudioPlaybackService
import com.clearly.studio.ui.common.formatDateTime
import com.clearly.studio.ui.common.formatDuration
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPlayerScreen(
    recordingId: Long,
    viewModel: SpeakingViewModel,
    shadowingSpeedEnabled: Boolean = false,
    onOpenPassage: (Long) -> Unit = {},
    onBack: () -> Unit
) {
    LaunchedEffect(recordingId) {
        viewModel.loadRecording(recordingId)
    }

    val recording by viewModel.selectedRecording.collectAsStateWithLifecycle()
    var navigatingToPassage by remember { mutableStateOf(false) }
    var stopPlaybackAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val handleExit: () -> Unit = {
        navigatingToPassage = false
        stopPlaybackAction?.invoke()
        onBack()
    }

    BackHandler(onBack = handleExit)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = recording?.name ?: stringResource(R.string.player_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = handleExit) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    recording?.passageId?.let { linkedPassageId ->
                        TextButton(
                            onClick = {
                                navigatingToPassage = true
                                onOpenPassage(linkedPassageId)
                            }
                        ) {
                            Text(stringResource(R.string.player_view_passage))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        val current = recording
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.player_file_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (current.type == RecordingType.AUDIO) {
            AudioPlaybackContent(
                recording = current,
                shadowingSpeedEnabled = shadowingSpeedEnabled,
                preserveSessionOnDispose = { navigatingToPassage },
                onRegisterStopAction = { stopPlaybackAction = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            VideoPlaybackContent(
                recording = current,
                onRegisterStopAction = { stopPlaybackAction = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}

@Composable
private fun AudioPlaybackContent(
    recording: Recording,
    shadowingSpeedEnabled: Boolean,
    preserveSessionOnDispose: () -> Boolean,
    onRegisterStopAction: ((() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackSpeed by rememberSaveable(recording.id) { mutableStateOf(1.0f) }
    var savedPositionMs by rememberSaveable(recording.id) { mutableLongStateOf(0L) }
    var hasInitialized by rememberSaveable(recording.id) { mutableStateOf(false) }
    var positionMs by remember(recording.id) { mutableLongStateOf(savedPositionMs) }
    var durationMs by remember(recording.id) { mutableLongStateOf(recording.durationMs.coerceAtLeast(1000L)) }

    // Pause playback when the app goes to background
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                controller?.let { ctrl ->
                    savedPositionMs = ctrl.currentPosition.coerceAtLeast(0L)
                    if (ctrl.isPlaying) {
                        ctrl.pause()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(recording.id) {
        val token = SessionToken(context, ComponentName(context, AudioPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val mediaId = recording.id.toString()
        var playerListener: Player.Listener? = null

        future.addListener({
            runCatching {
                val ctrl = future.get()
                controller = ctrl
                onRegisterStopAction {
                    savedPositionMs = 0L
                    ctrl.pause()
                    ctrl.stop()
                    ctrl.clearMediaItems()
                }

                val sameItemLoaded = ctrl.currentMediaItem?.mediaId == mediaId &&
                    ctrl.playbackState != Player.STATE_IDLE

                if (!sameItemLoaded) {
                    val mediaItem = MediaItem.Builder()
                        .setMediaId(mediaId)
                        .setUri(recording.contentUri.toUri())
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(recording.name)
                                .build()
                        )
                        .build()
                    ctrl.setMediaItem(mediaItem, savedPositionMs.coerceAtLeast(0L))
                    ctrl.prepare()
                    if (!hasInitialized) {
                        hasInitialized = true
                        ctrl.play()
                    }
                } else {
                    if (savedPositionMs > 0L && ctrl.currentPosition == 0L) {
                        ctrl.seekTo(savedPositionMs)
                    }
                    hasInitialized = true
                }

                positionMs = ctrl.currentPosition.coerceAtLeast(savedPositionMs)
                val d = ctrl.duration
                if (d > 0L) durationMs = d
                isPlaying = ctrl.isPlaying

                val listener = object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                    }
                }
                playerListener = listener
                ctrl.addListener(listener)
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            controller?.let { ctrl ->
                savedPositionMs = ctrl.currentPosition.coerceAtLeast(0L)
                playerListener?.let { ctrl.removeListener(it) }
                if (preserveSessionOnDispose()) {
                    // Navigating to linked passage: pause cleanly and keep position for return
                    if (ctrl.isPlaying) {
                        ctrl.pause()
                    }
                } else {
                    // Exiting player screen: stop audio so it never keeps playing in background
                    ctrl.pause()
                    ctrl.stop()
                    ctrl.clearMediaItems()
                }
            }
            onRegisterStopAction(null)
            MediaController.releaseFuture(future)
            controller = null
        }
    }

    LaunchedEffect(controller) {
        while (true) {
            controller?.let { ctrl ->
                val currentPos = ctrl.currentPosition.coerceAtLeast(0L)
                positionMs = currentPos
                savedPositionMs = currentPos
                val d = ctrl.duration
                if (d > 0L) durationMs = d
                isPlaying = ctrl.isPlaying
            }
            delay(250L)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
        Icon(
            imageVector = Icons.Outlined.Mic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = recording.name,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = formatDateTime(recording.createdAtMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(36.dp))

        Slider(
            value = positionMs.coerceIn(0L, durationMs).toFloat(),
            onValueChange = { newPos ->
                val target = newPos.toLong()
                positionMs = target
                savedPositionMs = target
                controller?.seekTo(target)
            },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(positionMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(28.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val target = (positionMs - 10_000L).coerceAtLeast(0L)
                    positionMs = target
                    savedPositionMs = target
                    controller?.seekTo(target)
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Replay10,
                    contentDescription = stringResource(R.string.player_rewind_10),
                    modifier = Modifier.size(32.dp)
                )
            }
            Button(
                onClick = {
                    controller?.let { ctrl ->
                        if (ctrl.isPlaying) {
                            ctrl.pause()
                        } else {
                            if (ctrl.playbackState == Player.STATE_ENDED) {
                                ctrl.seekTo(0L)
                            }
                            ctrl.play()
                        }
                    }
                },
                shape = CircleShape,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.player_pause else R.string.player_play
                    ),
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(
                onClick = {
                    val target = (positionMs + 10_000L).coerceAtMost(durationMs)
                    positionMs = target
                    savedPositionMs = target
                    controller?.seekTo(target)
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Forward10,
                    contentDescription = stringResource(R.string.player_forward_10),
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        if (shadowingSpeedEnabled) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                    FilterChip(
                        selected = playbackSpeed == speed,
                        onClick = {
                            playbackSpeed = speed
                            controller?.setPlaybackSpeed(speed)
                        },
                        label = { Text("${speed}x") }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun VideoPlaybackContent(
    recording: Recording,
    onRegisterStopAction: ((() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var savedPositionMs by rememberSaveable(recording.id) { mutableLongStateOf(0L) }
    var hasInitialized by rememberSaveable(recording.id) { mutableStateOf(false) }

    val player = remember(recording.id) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(recording.contentUri.toUri()), savedPositionMs)
            prepare()
            playWhenReady = !hasInitialized
            hasInitialized = true
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                savedPositionMs = player.currentPosition.coerceAtLeast(0L)
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(player) {
        onRegisterStopAction {
            savedPositionMs = 0L
            player.pause()
            player.stop()
        }
        onDispose {
            savedPositionMs = player.currentPosition.coerceAtLeast(0L)
            onRegisterStopAction(null)
            player.release()
        }
    }

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = formatDateTime(recording.createdAtMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}
