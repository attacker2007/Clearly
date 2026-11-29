package com.clearly.studio.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.clearly.studio.ClearlyApplication
import com.clearly.studio.MainActivity
import com.clearly.studio.R
import com.clearly.studio.domain.model.AudioRecordingState
import com.clearly.studio.domain.model.RecorderStatus
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.domain.storage.PreparedMediaOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AudioRecordingService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): AudioRecordingService = this@AudioRecordingService
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudioRecordingState())
    val state: StateFlow<AudioRecordingState> = _state.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var activeDescriptor: ParcelFileDescriptor? = null
    private var preparedOutput: PreparedMediaOutput? = null
    private var timerJob: Job? = null
    private var accumulatedMs: Long = 0L
    private var segmentStartElapsedMs: Long = 0L

    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
        ) {
            if (_state.value.status == RecorderStatus.RECORDING) {
                pauseRecording(interrupted = true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        ensureNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_NOT_STICKY
    }

    fun startRecording(): Boolean {
        if (_state.value.status != RecorderStatus.IDLE) return false
        val app = application as ClearlyApplication
        val storage = app.container.mediaStorageManager

        if (!storage.hasEnoughStorage()) {
            _state.update { it.copy(errorMessage = getString(R.string.speaking_low_storage)) }
            return false
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val output = storage.createMediaOutput(RecordingType.AUDIO, "Voice_$timestamp")
        if (output == null) {
            _state.update { it.copy(errorMessage = getString(R.string.speaking_save_failed)) }
            return false
        }

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return try {
            requestAudioFocus()
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(128_000)
            recorder.setAudioSamplingRate(44_100)

            if (output.filePath != null) {
                recorder.setOutputFile(output.filePath)
            } else {
                val pfd = contentResolver.openFileDescriptor(output.contentUri.toUri(), "w")
                    ?: throw IllegalStateException("Cannot open MediaStore descriptor")
                activeDescriptor = pfd
                recorder.setOutputFile(pfd.fileDescriptor)
            }

            recorder.prepare()
            recorder.start()

            mediaRecorder = recorder
            preparedOutput = output
            accumulatedMs = 0L
            segmentStartElapsedMs = SystemClock.elapsedRealtime()

            startForegroundWithType(buildNotification(paused = false))
            _state.value = AudioRecordingState(
                status = RecorderStatus.RECORDING,
                elapsedMs = 0L,
                amplitudes = emptyList(),
                currentFileUri = output.contentUri
            )
            startMeteringLoop()
            true
        } catch (e: Exception) {
            runCatching { recorder.release() }
            cleanupFailedRecording(output)
            _state.update {
                it.copy(
                    status = RecorderStatus.IDLE,
                    errorMessage = e.localizedMessage ?: getString(R.string.speaking_save_failed)
                )
            }
            false
        }
    }

    fun pauseRecording(interrupted: Boolean = false) {
        if (_state.value.status != RecorderStatus.RECORDING) return
        val recorder = mediaRecorder ?: return
        runCatching {
            recorder.pause()
            accumulatedMs += (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
            timerJob?.cancel()
            _state.update {
                it.copy(
                    status = RecorderStatus.PAUSED,
                    elapsedMs = accumulatedMs,
                    interruptedReason = if (interrupted) getString(R.string.audio_interrupted_focus) else null
                )
            }
            updateNotification(paused = true)
        }
    }

    fun resumeRecording() {
        if (_state.value.status != RecorderStatus.PAUSED) return
        val recorder = mediaRecorder ?: return
        runCatching {
            requestAudioFocus()
            recorder.resume()
            segmentStartElapsedMs = SystemClock.elapsedRealtime()
            _state.update {
                it.copy(
                    status = RecorderStatus.RECORDING,
                    interruptedReason = null
                )
            }
            updateNotification(paused = false)
            startMeteringLoop()
        }
    }

    suspend fun stopAndSave(
        customName: String? = null,
        passageId: Long? = null,
        passageTitle: String? = null
    ): Recording? {
        val currentStatus = _state.value.status
        if (currentStatus == RecorderStatus.IDLE) return null

        val output = preparedOutput
        val recorder = mediaRecorder
        val totalDuration = if (currentStatus == RecorderStatus.RECORDING) {
            accumulatedMs + (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
        } else {
            accumulatedMs
        }

        timerJob?.cancel()
        mediaRecorder = null
        preparedOutput = null

        var stopSucceeded = false
        try {
            recorder?.stop()
            stopSucceeded = true
        } catch (_: RuntimeException) {
            stopSucceeded = false
        } finally {
            runCatching { recorder?.release() }
            runCatching { activeDescriptor?.close() }
            activeDescriptor = null
            abandonAudioFocus()
            stopForeground(STOP_FOREGROUND_REMOVE)
        }

        _state.value = AudioRecordingState(status = RecorderStatus.IDLE)

        if (!stopSucceeded || output == null) {
            if (output != null) cleanupFailedRecording(output)
            _state.update { it.copy(errorMessage = getString(R.string.speaking_save_failed)) }
            return null
        }

        val app = application as ClearlyApplication
        val storage = app.container.mediaStorageManager
        val check = storage.finalizeMediaOutput(output, RecordingType.AUDIO)
        if (!check.exists || check.sizeBytes <= 0L) {
            storage.deleteMedia(output.contentUri, output.filePath)
            _state.update { it.copy(errorMessage = getString(R.string.speaking_save_failed)) }
            return null
        }

        val defaultName = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
        val finalName = customName?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (!passageTitle.isNullOrBlank()) "Read · $passageTitle" else "Audio · $defaultName"
        val now = System.currentTimeMillis()
        val recording = Recording(
            name = finalName,
            type = RecordingType.AUDIO,
            contentUri = output.contentUri,
            filePath = output.filePath,
            durationMs = totalDuration.coerceAtLeast(1000L),
            sizeBytes = check.sizeBytes,
            createdAtMs = now,
            updatedAtMs = now,
            mimeType = output.mimeType,
            passageId = passageId,
            passageTitle = passageTitle
        )
        val id = app.container.recordingRepository.insertRecording(recording)
        return recording.copy(id = id)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null, interruptedReason = null) }
    }

    private fun startMeteringLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && _state.value.status == RecorderStatus.RECORDING) {
                val elapsed = accumulatedMs + (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
                val rawAmp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (rawAmp / 32767f).coerceIn(0.05f, 1f)
                _state.update { current ->
                    val nextBars = (current.amplitudes + normalized).takeLast(48)
                    current.copy(elapsedMs = elapsed, amplitudes = nextBars)
                }
                delay(100L)
            }
        }
    }

    private fun cleanupFailedRecording(output: PreparedMediaOutput) {
        runCatching { activeDescriptor?.close() }
        activeDescriptor = null
        abandonAudioFocus()
        val app = application as ClearlyApplication
        app.container.mediaStorageManager.deleteMedia(output.contentUri, output.filePath)
    }

    private fun requestAudioFocus() {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = request
        audioManager.requestAudioFocus(request)
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.audio_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(paused: Boolean): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(
                getString(if (paused) R.string.audio_notification_paused else R.string.audio_notification_title)
            )
            .setContentText(getString(R.string.audio_notification_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(paused: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(paused))
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Safely finalize if the user swipes the app away during a recording
        if (_state.value.status != RecorderStatus.IDLE) {
            serviceScope.launch {
                stopAndSave()
                stopSelf()
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        timerJob?.cancel()
        runCatching { mediaRecorder?.release() }
        runCatching { activeDescriptor?.close() }
        abandonAudioFocus()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "clearly_audio_recording"
        private const val NOTIFICATION_ID = 2001
    }
}
