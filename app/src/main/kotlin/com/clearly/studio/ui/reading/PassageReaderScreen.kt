package com.clearly.studio.ui.reading

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.R
import com.clearly.studio.data.tokenizer.JapaneseDisplayMode
import com.clearly.studio.data.tokenizer.JapaneseScriptHelper
import com.clearly.studio.data.tokenizer.RubySegment
import com.clearly.studio.domain.model.AudioRecordingState
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.RecorderStatus
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.domain.model.TextToken
import com.clearly.studio.service.AudioRecordingService
import com.clearly.studio.ui.common.formatDateTime
import com.clearly.studio.ui.common.formatDuration
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class, ExperimentalLayoutApi::class)
@Composable
fun PassageReaderScreen(
    passageId: Long,
    viewModel: PassageReaderViewModel,
    ttsReadAloudEnabled: Boolean = false,
    fullTextTranslatorEnabled: Boolean = false,
    onRecordVideo: (Long) -> Unit,
    onPlayRecording: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(passageId) {
        viewModel.loadPassage(passageId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var showChrome by remember { mutableStateOf(true) }
    var showTypographySheet by remember { mutableStateOf(false) }
    var showPhraseLookupDialog by remember { mutableStateOf(false) }
    var showRecordingsSheet by remember { mutableStateOf(false) }
    var showAudioRecorderBar by remember { mutableStateOf(false) }
    var showTtsControlsBar by remember { mutableStateOf(false) }
    var restoredScroll by remember(passageId) { mutableStateOf(false) }
    var isTtsSpeaking by remember { mutableStateOf(false) }
    var isTtsFinished by remember { mutableStateOf(false) }
    var ttsParagraphIndex by remember(passageId) { mutableIntStateOf(0) }
    var ttsSpeechRate by remember { mutableFloatStateOf(1.0f) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val speakParagraphAt: (Int) -> Unit = remember(state.rawParagraphs, state.passage, ttsEngine, ttsSpeechRate) {
        { index ->
            val engine = ttsEngine
            val passage = state.passage
            val paras = state.rawParagraphs
            if (engine != null && passage != null && paras.isNotEmpty() && index in paras.indices) {
                val locale = when (passage.language) {
                    ReadingLanguage.JAPANESE -> Locale.JAPANESE
                    ReadingLanguage.ARABIC -> Locale.forLanguageTag("ar")
                    ReadingLanguage.SPANISH -> Locale.forLanguageTag("es")
                    ReadingLanguage.FRENCH -> Locale.FRENCH
                    ReadingLanguage.ENGLISH -> Locale.ENGLISH
                }
                engine.language = locale
                engine.setSpeechRate(ttsSpeechRate)
                val cleanText = JapaneseScriptHelper.stripFurigana(paras[index])
                ttsParagraphIndex = index
                isTtsFinished = false
                isTtsSpeaking = true
                engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "para_$index")
            }
        }
    }

    DisposableEffect(ttsReadAloudEnabled, context) {
        if (ttsReadAloudEnabled) {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsEngine = engine
                }
            }
        }
        onDispose {
            ttsEngine?.stop()
            ttsEngine?.shutdown()
            ttsEngine = null
            isTtsSpeaking = false
            isTtsFinished = false
        }
    }

    DisposableEffect(ttsEngine, state.rawParagraphs, ttsSpeechRate) {
        ttsEngine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post {
                    isTtsSpeaking = true
                    isTtsFinished = false
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    val doneIndex = utteranceId?.removePrefix("para_")?.toIntOrNull() ?: ttsParagraphIndex
                    val nextIndex = doneIndex + 1
                    if (nextIndex < state.rawParagraphs.size) {
                        speakParagraphAt(nextIndex)
                    } else {
                        isTtsSpeaking = false
                        isTtsFinished = true
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    isTtsSpeaking = false
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    isTtsSpeaking = false
                }
            }
        })
        onDispose {
            ttsEngine?.setOnUtteranceProgressListener(null)
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true
        if (hasAudioPermission) {
            showAudioRecorderBar = true
        }
    }

    var boundService by remember { mutableStateOf<AudioRecordingService?>(null) }

    DisposableEffect(context) {
        val intent = Intent(context, AudioRecordingService::class.java)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                boundService = (service as? AudioRecordingService.LocalBinder)?.getService()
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

    LaunchedEffect(recorderState.status) {
        if (recorderState.status != RecorderStatus.IDLE) {
            showAudioRecorderBar = true
        }
    }

    val scrollState = rememberScrollState()

    LaunchedEffect(state.passage?.id, state.paragraphs.size) {
        val passage = state.passage
        if (passage != null && !restoredScroll && state.paragraphs.isNotEmpty()) {
            restoredScroll = true
            if (passage.scrollPosition > 0) {
                scrollState.scrollTo(passage.scrollPosition)
            }
        }
    }

    LaunchedEffect(scrollState, state.passage?.id) {
        snapshotFlow { scrollState.value }
            .distinctUntilChanged()
            .debounce(500L)
            .collect { pos ->
                if (restoredScroll) {
                    viewModel.persistScrollPosition(pos)
                }
            }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (restoredScroll) {
                viewModel.persistScrollPosition(scrollState.value)
            }
        }
    }

    LaunchedEffect(state.translationError) {
        state.translationError?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearTranslationError()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = state.passage?.title.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (hasAudioPermission) {
                                    showAudioRecorderBar = !showAudioRecorderBar
                                } else {
                                    val perms = buildList {
                                        add(Manifest.permission.RECORD_AUDIO)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }.toTypedArray()
                                    audioPermissionLauncher.launch(perms)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = stringResource(R.string.reader_record_audio),
                                tint = if (recorderState.status == RecorderStatus.RECORDING) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(onClick = { onRecordVideo(passageId) }) {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = stringResource(R.string.reader_record_video)
                            )
                        }
                        IconButton(onClick = { showTypographySheet = true }) {
                            Icon(
                                imageVector = Icons.Outlined.FormatSize,
                                contentDescription = stringResource(R.string.reader_typography)
                            )
                        }
                        IconButton(onClick = viewModel::toggleBookmark) {
                            Icon(
                                imageVector = if (state.passage?.isBookmarked == true) {
                                    Icons.Outlined.Bookmark
                                } else {
                                    Icons.Outlined.BookmarkBorder
                                },
                                contentDescription = stringResource(
                                    if (state.passage?.isBookmarked == true) {
                                        R.string.reading_unbookmark
                                    } else {
                                        R.string.reading_bookmark
                                    }
                                )
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        bottomBar = {
            Column {
                if (showTtsControlsBar && ttsReadAloudEnabled && state.rawParagraphs.isNotEmpty()) {
                    DockedTtsPlayerBar(
                        isSpeaking = isTtsSpeaking,
                        isFinished = isTtsFinished,
                        currentParagraph = ttsParagraphIndex + 1,
                        totalParagraphs = state.rawParagraphs.size,
                        speechRate = ttsSpeechRate,
                        onPrevious = {
                            val prev = (ttsParagraphIndex - 1).coerceAtLeast(0)
                            speakParagraphAt(prev)
                        },
                        onPlayPause = {
                            if (isTtsSpeaking) {
                                ttsEngine?.stop()
                                isTtsSpeaking = false
                            } else {
                                val startIdx = if (isTtsFinished) 0 else ttsParagraphIndex.coerceIn(0, state.rawParagraphs.lastIndex)
                                speakParagraphAt(startIdx)
                            }
                        },
                        onNext = {
                            val next = (ttsParagraphIndex + 1).coerceAtMost(state.rawParagraphs.lastIndex)
                            speakParagraphAt(next)
                        },
                        onCycleSpeed = {
                            val rates = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                            val nextRate = rates[(rates.indexOf(ttsSpeechRate) + 1) % rates.size]
                            ttsSpeechRate = nextRate
                            if (isTtsSpeaking) {
                                speakParagraphAt(ttsParagraphIndex)
                            }
                        },
                        onClose = {
                            ttsEngine?.stop()
                            isTtsSpeaking = false
                            isTtsFinished = false
                            showTtsControlsBar = false
                        }
                    )
                }
                if (showAudioRecorderBar && state.passage != null) {
                    val passage = state.passage!!
                    DockedAudioReadAloudBar(
                        recorderState = recorderState,
                        onStart = {
                            context.startService(Intent(context, AudioRecordingService::class.java))
                            boundService?.startRecording()
                        },
                        onPause = { boundService?.pauseRecording() },
                        onResume = { boundService?.resumeRecording() },
                        onStopSave = {
                            scope.launch {
                                val saved = boundService?.stopAndSave(
                                    passageId = passage.id,
                                    passageTitle = passage.title
                                )
                                if (saved != null) {
                                    showAudioRecorderBar = false
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.speaking_saved_message, saved.name)
                                    )
                                } else {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.speaking_save_failed)
                                    )
                                }
                            }
                        },
                        onClose = { showAudioRecorderBar = false }
                    )
                }
            }
        }
    ) { innerPadding ->
        val passage = state.passage
        if (passage == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { showChrome = !showChrome })
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(
                        text = passage.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${passage.language.nativeName} · ${passage.proficiencyLevel.displayLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AssistChip(
                            onClick = { showPhraseLookupDialog = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.reader_phrase_lookup),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                        AssistChip(
                            onClick = { showRecordingsSheet = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.GraphicEq,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(
                                        R.string.reader_recordings_count,
                                        state.passageRecordings.size
                                    ),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                        if (ttsReadAloudEnabled) {
                            AssistChip(
                                onClick = {
                                    showTtsControlsBar = true
                                    if (isTtsSpeaking) {
                                        ttsEngine?.stop()
                                        isTtsSpeaking = false
                                    } else {
                                        val startIdx = if (isTtsFinished) 0 else ttsParagraphIndex.coerceIn(0, (state.rawParagraphs.size - 1).coerceAtLeast(0))
                                        speakParagraphAt(startIdx)
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isTtsSpeaking) Icons.Outlined.Pause else Icons.AutoMirrored.Outlined.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = when {
                                            isTtsSpeaking -> stringResource(R.string.player_pause)
                                            isTtsFinished -> stringResource(R.string.plugin_tts_finished)
                                            else -> stringResource(R.string.plugin_tts_listen)
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                        if (fullTextTranslatorEnabled) {
                            AssistChip(
                                onClick = { viewModel.translateFullPassage() },
                                enabled = !state.isTranslatingPassage,
                                leadingIcon = {
                                    if (state.isTranslatingPassage) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 1.8.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Translate,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(
                                            if (state.isTranslatingPassage) {
                                                R.string.plugin_full_translate_loading
                                            } else {
                                                R.string.plugin_full_translate_action
                                            }
                                        ),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    if (state.translatedParagraphs.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = state.translationViewMode == PassageTranslationViewMode.ORIGINAL,
                                onClick = { viewModel.setTranslationViewMode(PassageTranslationViewMode.ORIGINAL) },
                                label = { Text(stringResource(R.string.plugin_full_translate_mode_original), style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = state.translationViewMode == PassageTranslationViewMode.PARALLEL,
                                onClick = { viewModel.setTranslationViewMode(PassageTranslationViewMode.PARALLEL) },
                                label = { Text(stringResource(R.string.plugin_full_translate_mode_parallel), style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = state.translationViewMode == PassageTranslationViewMode.TRANSLATED_ONLY,
                                onClick = { viewModel.setTranslationViewMode(PassageTranslationViewMode.TRANSLATED_ONLY) },
                                label = { Text(stringResource(R.string.plugin_full_translate_mode_translated), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 0.5.dp
                    )

                    if (passage.language == ReadingLanguage.JAPANESE) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            JapaneseScriptModeChip(
                                selected = state.japaneseDisplayMode == JapaneseDisplayMode.WITH_FURIGANA,
                                label = stringResource(R.string.reader_ja_mode_furigana),
                                onClick = { viewModel.setJapaneseDisplayMode(JapaneseDisplayMode.WITH_FURIGANA) }
                            )
                            JapaneseScriptModeChip(
                                selected = state.japaneseDisplayMode == JapaneseDisplayMode.STANDARD,
                                label = stringResource(R.string.reader_ja_mode_kanji),
                                onClick = { viewModel.setJapaneseDisplayMode(JapaneseDisplayMode.STANDARD) }
                            )
                            JapaneseScriptModeChip(
                                selected = state.japaneseDisplayMode == JapaneseDisplayMode.HIRAGANA,
                                label = stringResource(R.string.reader_ja_mode_hiragana),
                                onClick = { viewModel.setJapaneseDisplayMode(JapaneseDisplayMode.HIRAGANA) }
                            )
                            JapaneseScriptModeChip(
                                selected = state.japaneseDisplayMode == JapaneseDisplayMode.KATAKANA,
                                label = stringResource(R.string.reader_ja_mode_katakana),
                                onClick = { viewModel.setJapaneseDisplayMode(JapaneseDisplayMode.KATAKANA) }
                            )
                            JapaneseScriptModeChip(
                                selected = state.japaneseDisplayMode == JapaneseDisplayMode.ROMAJI,
                                label = stringResource(R.string.reader_ja_mode_romaji),
                                onClick = { viewModel.setJapaneseDisplayMode(JapaneseDisplayMode.ROMAJI) }
                            )
                        }
                    }

                    if (state.translationViewMode == PassageTranslationViewMode.TRANSLATED_ONLY &&
                        state.translatedParagraphs.isNotEmpty()
                    ) {
                        state.translatedParagraphs.forEach { translatedPara ->
                            Text(
                                text = translatedPara,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = settings.readerFontSizeSp.sp,
                                    lineHeight = (settings.readerFontSizeSp * settings.readerLineHeightMultiplier).sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            )
                        }
                    } else if (passage.language == ReadingLanguage.JAPANESE &&
                        state.japaneseDisplayMode == JapaneseDisplayMode.WITH_FURIGANA
                    ) {
                        state.rubyParagraphs.forEachIndexed { index, segments ->
                            val paraContext = state.rawParagraphs.getOrNull(index)
                            RubyParagraphText(
                                segments = segments,
                                fontSizeSp = settings.readerFontSizeSp,
                                onWordTap = { word -> viewModel.lookupWordOrPhrase(word, paraContext) },
                                onNonWordTap = { showChrome = !showChrome }
                            )
                            if (state.translationViewMode == PassageTranslationViewMode.PARALLEL) {
                                state.translatedParagraphs.getOrNull(index)?.takeIf { it.isNotBlank() }?.let { tr ->
                                    TranslatedParagraphCallout(text = tr, fontSizeSp = settings.readerFontSizeSp)
                                }
                            }
                        }
                    } else {
                        val contentDirection = if (passage.language.isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            state.paragraphs.forEachIndexed { index, tokens ->
                                val paraContext = state.rawParagraphs.getOrNull(index)
                                CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                                    TokenizedParagraphText(
                                        tokens = tokens,
                                        fontSizeSp = settings.readerFontSizeSp,
                                        lineHeightMultiplier = settings.readerLineHeightMultiplier,
                                        onWordTap = { word -> viewModel.lookupWordOrPhrase(word, paraContext) },
                                        onNonWordTap = { showChrome = !showChrome }
                                    )
                                }
                                if (state.translationViewMode == PassageTranslationViewMode.PARALLEL) {
                                    state.translatedParagraphs.getOrNull(index)?.takeIf { it.isNotBlank() }?.let { tr ->
                                        TranslatedParagraphCallout(text = tr, fontSizeSp = settings.readerFontSizeSp)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(64.dp))
                }
            }
        }
    }

    if (showRecordingsSheet) {
        PassageRecordingsBottomSheet(
            recordings = state.passageRecordings,
            onPlay = { rec ->
                showRecordingsSheet = false
                onPlayRecording(rec.id)
            },
            onDismiss = { showRecordingsSheet = false }
        )
    }

    if (showTypographySheet) {
        ModalBottomSheet(
            onDismissRequest = { showTypographySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.reader_typography),
                    style = MaterialTheme.typography.titleMedium
                )
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.reader_font_size), style = MaterialTheme.typography.bodyMedium)
                        Text("${settings.readerFontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = settings.readerFontSizeSp,
                        onValueChange = viewModel::setFontSize,
                        valueRange = 14f..28f
                    )
                }
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.reader_line_spacing), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = String.format("%.2fx", settings.readerLineHeightMultiplier),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Slider(
                        value = settings.readerLineHeightMultiplier,
                        onValueChange = viewModel::setLineHeight,
                        valueRange = 1.25f..2.15f
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPhraseLookupDialog) {
        var phrase by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showPhraseLookupDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.reader_phrase_lookup),
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    placeholder = { Text(stringResource(R.string.reader_phrase_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        showPhraseLookupDialog = false
                        viewModel.lookupWordOrPhrase(phrase)
                    },
                    enabled = phrase.trim().isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.cd_search))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (state.lookup.isVisible) {
        DictionaryBottomSheet(
            lookup = state.lookup,
            onSelectTab = viewModel::selectDictionaryTab,
            onSaveVocabulary = viewModel::saveCurrentEntryToVocabulary,
            onLookupRelated = { word -> viewModel.lookupWordOrPhrase(word) },
            onDismiss = viewModel::dismissLookup
        )
    }
}

@Composable
private fun DockedTtsPlayerBar(
    isSpeaking: Boolean,
    isFinished: Boolean,
    currentParagraph: Int,
    totalParagraphs: Int,
    speechRate: Float,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleSpeed: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFinished) {
                        stringResource(R.string.plugin_tts_finished)
                    } else {
                        stringResource(R.string.plugin_tts_progress, currentParagraph, totalParagraphs)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isFinished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${speechRate}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onPrevious,
                    enabled = currentParagraph > 1
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SkipPrevious,
                        contentDescription = stringResource(R.string.plugin_tts_prev)
                    )
                }
                FilledTonalButton(
                    onClick = onPlayPause,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(if (isSpeaking) R.string.player_pause else R.string.player_play),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    enabled = currentParagraph < totalParagraphs
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SkipNext,
                        contentDescription = stringResource(R.string.plugin_tts_next)
                    )
                }
                AssistChip(
                    onClick = onCycleSpeed,
                    label = { Text("${speechRate}x", style = MaterialTheme.typography.labelSmall) }
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_close)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockedAudioReadAloudBar(
    recorderState: AudioRecordingState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopSave: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(R.string.reader_recording_bar_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDuration(recorderState.elapsedMs),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (recorderState.status == RecorderStatus.RECORDING) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (recorderState.status) {
                    RecorderStatus.IDLE -> {
                        Button(onClick = onStart, shape = CircleShape) {
                            Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.audio_action_start))
                        }
                        IconButton(onClick = onClose) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.action_close)
                            )
                        }
                    }

                    RecorderStatus.RECORDING -> {
                        FilledTonalButton(onClick = onPause) {
                            Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = onStopSave,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_save))
                        }
                    }

                    RecorderStatus.PAUSED -> {
                        FilledTonalButton(onClick = onResume) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = onStopSave,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PassageRecordingsBottomSheet(
    recordings: List<Recording>,
    onPlay: (Recording) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.reader_recordings_title),
                style = MaterialTheme.typography.titleMedium
            )
            if (recordings.isEmpty()) {
                Text(
                    text = stringResource(R.string.reader_recordings_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                recordings.forEach { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlay(rec) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (rec.type == RecordingType.AUDIO) {
                                Icons.Outlined.Mic
                            } else {
                                Icons.Outlined.Videocam
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatDuration(rec.durationMs)} · ${formatDateTime(rec.createdAtMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(R.string.player_play),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TranslatedParagraphCallout(
    text: String,
    fontSizeSp: Float
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = (fontSizeSp * 0.88f).coerceIn(13f, 22f).sp,
                lineHeight = (fontSizeSp * 1.35f).sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun JapaneseScriptModeChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, style = MaterialTheme.typography.labelSmall) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RubyParagraphText(
    segments: List<RubySegment>,
    fontSizeSp: Float,
    onWordTap: (String) -> Unit,
    onNonWordTap: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        segments.forEach { seg ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(enabled = seg.isLookupEligible) {
                        if (seg.isLookupEligible) onWordTap(seg.lookupText) else onNonWordTap()
                    }
                    .padding(horizontal = if (seg.reading != null) 1.dp else 0.dp)
            ) {
                Text(
                    text = seg.reading.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = (fontSizeSp * 0.52f).coerceIn(9f, 14f).sp,
                        lineHeight = (fontSizeSp * 0.62f).coerceIn(11f, 16f).sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = seg.base,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.3f).sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                )
            }
        }
    }
}

@Composable
private fun TokenizedParagraphText(
    tokens: List<TextToken>,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    onWordTap: (String) -> Unit,
    onNonWordTap: () -> Unit
) {
    val annotated: AnnotatedString = remember(tokens) {
        buildAnnotatedString {
            tokens.forEach { token ->
                val start = length
                append(token.text)
                if (token.isLookupEligible) {
                    addStringAnnotation(
                        tag = "WORD",
                        annotation = token.lookupWord,
                        start = start,
                        end = length
                    )
                }
            }
        }
    }

    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
            color = MaterialTheme.colorScheme.onBackground
        ),
        onTextLayout = { layoutResult = it },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(annotated) {
                detectTapGestures(
                    onTap = { offset ->
                        val layout = layoutResult ?: return@detectTapGestures
                        val charOffset = layout.getOffsetForPosition(offset)
                        val hit = annotated
                            .getStringAnnotations(tag = "WORD", start = charOffset, end = charOffset)
                            .firstOrNull()
                        if (hit != null && hit.item.isNotBlank()) {
                            onWordTap(hit.item)
                        } else {
                            onNonWordTap()
                        }
                    }
                )
            }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DictionaryBottomSheet(
    lookup: LookupUiState,
    onSelectTab: (Int) -> Unit,
    onSaveVocabulary: (DictionaryEntry) -> Unit,
    onLookupRelated: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                lookup.isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 20.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "${stringResource(R.string.dictionary_looking_up)} ${lookup.query}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                lookup.result is DictionaryLookupResult.Found -> {
                    val allEntries = lookup.result.allEntries
                    val activeIndex = lookup.selectedEntryIndex.coerceIn(0, (allEntries.size - 1).coerceAtLeast(0))
                    val entry = allEntries[activeIndex]

                    if (allEntries.size > 1) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allEntries.forEachIndexed { idx, candidate ->
                                FilterChip(
                                    selected = idx == activeIndex,
                                    onClick = { onSelectTab(idx) },
                                    label = {
                                        Text(
                                            text = candidate.providerName ?: sourceLabel(candidate.source),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                    }

                    lookup.result.translation?.let { translation ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.dictionary_translation_label,
                                        translation.targetLanguage.nativeName
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = translation.translatedText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.headword,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val subtitle = buildList {
                                entry.readingKana?.takeIf { it.isNotBlank() && it != entry.headword }?.let { kana ->
                                    add(kana)
                                    val romaji = JapaneseScriptHelper.kanaToRomaji(kana).trim()
                                    if (romaji.isNotBlank()) add(romaji)
                                }
                                entry.phonetic?.takeIf { it.isNotBlank() }?.let { add(it) }
                            }.joinToString(" · ")
                            if (subtitle.isNotEmpty()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            entry.kanjiInfo?.let { kanji ->
                                Text(
                                    text = kanji,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = entry.providerName ?: sourceLabel(entry.source),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    entry.senses.forEachIndexed { index, sense ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (sense.partOfSpeech.isNotBlank()) {
                                Text(
                                    text = sense.partOfSpeech,
                                    style = MaterialTheme.typography.labelMedium.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${index + 1}. ${sense.definition}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            sense.example?.takeIf { it.isNotBlank() }?.let { ex ->
                                Text(
                                    text = "“$ex”",
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (sense.synonyms.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.dictionary_synonyms),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sense.synonyms.forEach { syn ->
                                        AssistChip(
                                            onClick = { onLookupRelated(syn) },
                                            label = { Text(syn, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                            if (sense.antonyms.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.dictionary_antonyms),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sense.antonyms.forEach { ant ->
                                        AssistChip(
                                            onClick = { onLookupRelated(ant) },
                                            label = { Text(ant, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    if (lookup.isSavedToVocab) {
                        FilledTonalButton(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.dictionary_saved_vocab))
                        }
                    } else {
                        Button(
                            onClick = { onSaveVocabulary(entry) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.dictionary_save_vocab))
                        }
                    }
                }

                lookup.result is DictionaryLookupResult.NotFound -> {
                    Text(
                        text = stringResource(R.string.dictionary_not_found, lookup.query),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    if (!lookup.result.searchedOnline) {
                        Text(
                            text = stringResource(R.string.dictionary_offline_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                lookup.result is DictionaryLookupResult.Error -> {
                    Text(
                        text = lookup.result.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun sourceLabel(source: DictionarySource): String = when (source) {
    DictionarySource.OFFLINE_CACHE -> stringResource(R.string.dictionary_source_cache)
    DictionarySource.OFFLINE_STARTER -> stringResource(R.string.dictionary_source_starter)
    DictionarySource.OFFLINE_ABBREVIATIONS -> stringResource(R.string.dictionary_source_abbreviations)
    DictionarySource.ONLINE_FREE_DICTIONARY -> stringResource(R.string.dictionary_source_online_en)
    DictionarySource.ONLINE_JISHO -> stringResource(R.string.dictionary_source_online_ja)
    DictionarySource.ONLINE_WIKTIONARY -> stringResource(R.string.dictionary_source_wiktionary)
    DictionarySource.ONLINE_TRANSLATION -> stringResource(R.string.dictionary_source_translation)
    DictionarySource.PLUGIN -> stringResource(R.string.dictionary_source_plugin)
}
