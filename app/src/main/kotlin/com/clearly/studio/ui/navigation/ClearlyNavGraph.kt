package com.clearly.studio.ui.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.clearly.studio.R
import com.clearly.studio.di.AppContainer
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.plugin.PluginIds
import com.clearly.studio.ui.reading.AddCustomPassageScreen
import com.clearly.studio.ui.reading.GeneratePassageScreen
import com.clearly.studio.ui.reading.GeneratePassageViewModel
import com.clearly.studio.ui.reading.PassageReaderScreen
import com.clearly.studio.ui.reading.PassageReaderViewModel
import com.clearly.studio.ui.reading.ReadingLibraryViewModel
import com.clearly.studio.ui.reading.ReadingScreen
import com.clearly.studio.ui.reading.VocabularyScreen
import com.clearly.studio.ui.reading.VocabularyViewModel
import com.clearly.studio.ui.settings.PluginManagerScreen
import com.clearly.studio.ui.settings.SettingsScreen
import com.clearly.studio.ui.settings.SettingsViewModel
import com.clearly.studio.ui.speaking.AudioRecorderScreen
import com.clearly.studio.ui.speaking.MediaPlayerScreen
import com.clearly.studio.ui.speaking.SpeakingGuidanceViewModel
import com.clearly.studio.ui.speaking.SpeakingScreen
import com.clearly.studio.ui.speaking.SpeakingViewModel
import com.clearly.studio.ui.speaking.VideoRecorderScreen

object Routes {
    const val SPEAKING = "speaking"
    const val READING = "reading"
    const val SETTINGS = "settings"
    const val PLUGINS = "settings/plugins?category={category}"
    const val AUDIO_RECORDER = "speaking/audio"
    const val VIDEO_RECORDER = "speaking/video?passageId={passageId}"
    const val MEDIA_PLAYER = "speaking/player/{recordingId}"
    const val GENERATE_PASSAGE = "reading/generate"
    const val ADD_CUSTOM_PASSAGE = "reading/custom"
    const val VOCABULARY = "reading/vocabulary"
    const val PASSAGE_READER = "reading/passage/{passageId}"

    fun videoRecorder(passageId: Long? = null) =
        if (passageId != null) "speaking/video?passageId=$passageId" else "speaking/video?passageId=-1"

    fun mediaPlayer(recordingId: Long) = "speaking/player/$recordingId"
    fun passageReader(passageId: Long) = "reading/passage/$passageId"
    fun plugins(category: String? = null) =
        if (!category.isNullOrBlank()) "settings/plugins?category=$category" else "settings/plugins?category="
}

@Composable
fun ClearlyNavGraph(
    container: AppContainer,
    settings: AppSettings
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val enabledPlugins by container.pluginManager.enabledPluginIds.collectAsStateWithLifecycle()
    val speakingGuidanceViewModel: SpeakingGuidanceViewModel = viewModel(
        factory = simpleFactory {
            SpeakingGuidanceViewModel(
                generationProvider = container.contentGenerationProvider,
                settingsRepository = container.settingsRepository
            )
        }
    )

    val showTopLevelNav = currentRoute == Routes.SPEAKING || currentRoute == Routes.READING
    val useNavigationRail = LocalConfiguration.current.screenWidthDp >= 600

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showTopLevelNav && !useNavigationRail) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = currentRoute == Routes.SPEAKING,
                        onClick = { navigateTopLevel(Routes.SPEAKING) },
                        icon = { Icon(Icons.Outlined.Mic, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_speaking)) }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.READING,
                        onClick = { navigateTopLevel(Routes.READING) },
                        icon = { Icon(Icons.Outlined.AutoStories, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_reading)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showTopLevelNav && useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationRailItem(
                        selected = currentRoute == Routes.SPEAKING,
                        onClick = { navigateTopLevel(Routes.SPEAKING) },
                        icon = { Icon(Icons.Outlined.Mic, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_speaking)) }
                    )
                    NavigationRailItem(
                        selected = currentRoute == Routes.READING,
                        onClick = { navigateTopLevel(Routes.READING) },
                        icon = { Icon(Icons.Outlined.AutoStories, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_reading)) }
                    )
                }
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            NavHost(
                navController = navController,
                startDestination = Routes.SPEAKING,
                modifier = Modifier.weight(1f)
            ) {
            composable(Routes.SPEAKING) {
                val vm: SpeakingViewModel = viewModel(
                    factory = simpleFactory {
                        SpeakingViewModel(container.recordingRepository, container.mediaStorageManager)
                    }
                )
                SpeakingScreen(
                    viewModel = vm,
                    guidanceViewModel = speakingGuidanceViewModel,
                    onOpenAudioRecorder = { navController.navigate(Routes.AUDIO_RECORDER) },
                    onOpenVideoRecorder = { navController.navigate(Routes.videoRecorder()) },
                    onOpenPlayer = { id -> navController.navigate(Routes.mediaPlayer(id)) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }

            composable(Routes.AUDIO_RECORDER) {
                AudioRecorderScreen(
                    guidanceViewModel = speakingGuidanceViewModel,
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.VIDEO_RECORDER,
                arguments = listOf(
                    navArgument("passageId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val passageId = entry.arguments?.getLong("passageId") ?: -1L
                var linkedPassage by remember(passageId) { mutableStateOf<ReadingPassage?>(null) }
                LaunchedEffect(passageId) {
                    linkedPassage = if (passageId > 0L) {
                        container.readingRepository.getPassage(passageId)
                    } else {
                        null
                    }
                }
                val vm: SpeakingViewModel = viewModel(
                    factory = simpleFactory {
                        SpeakingViewModel(container.recordingRepository, container.mediaStorageManager)
                    }
                )
                VideoRecorderScreen(
                    speakingViewModel = vm,
                    initialQuality = settings.videoQuality,
                    passage = linkedPassage,
                    guidanceViewModel = if (passageId <= 0L) speakingGuidanceViewModel else null,
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.MEDIA_PLAYER,
                arguments = listOf(navArgument("recordingId") { type = NavType.LongType })
            ) { entry ->
                val recordingId = entry.arguments?.getLong("recordingId") ?: return@composable
                val vm: SpeakingViewModel = viewModel(
                    factory = simpleFactory {
                        SpeakingViewModel(container.recordingRepository, container.mediaStorageManager)
                    }
                )
                MediaPlayerScreen(
                    recordingId = recordingId,
                    viewModel = vm,
                    shadowingSpeedEnabled = PluginIds.SHADOWING_TTS in enabledPlugins,
                    onOpenPassage = { pId -> navController.navigate(Routes.passageReader(pId)) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.READING) {
                val vm: ReadingLibraryViewModel = viewModel(
                    factory = simpleFactory {
                        ReadingLibraryViewModel(container.readingRepository)
                    }
                )
                val streakState by container.streakTracker.state.collectAsStateWithLifecycle()
                ReadingScreen(
                    viewModel = vm,
                    streakSnapshot = if (PluginIds.STREAK_TRACKER in enabledPlugins) streakState else null,
                    onLogPracticeToday = { container.streakTracker.recordPracticeToday() },
                    onOpenGenerate = { navController.navigate(Routes.GENERATE_PASSAGE) },
                    onOpenAddCustom = { navController.navigate(Routes.ADD_CUSTOM_PASSAGE) },
                    onOpenVocabulary = { navController.navigate(Routes.VOCABULARY) },
                    onOpenPassage = { id ->
                        if (PluginIds.STREAK_TRACKER in enabledPlugins) {
                            container.streakTracker.recordPracticeToday()
                        }
                        navController.navigate(Routes.passageReader(id))
                    },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }

            composable(Routes.GENERATE_PASSAGE) {
                val vm: GeneratePassageViewModel = viewModel(
                    factory = simpleFactory {
                        GeneratePassageViewModel(
                            generationProvider = container.contentGenerationProvider,
                            readingRepository = container.readingRepository,
                            settingsRepository = container.settingsRepository
                        )
                    }
                )
                GeneratePassageScreen(
                    viewModel = vm,
                    onGenerated = { passageId ->
                        navController.navigate(Routes.passageReader(passageId)) {
                            popUpTo(Routes.GENERATE_PASSAGE) { inclusive = true }
                        }
                    },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.ADD_CUSTOM_PASSAGE) {
                val vm: ReadingLibraryViewModel = viewModel(
                    factory = simpleFactory {
                        ReadingLibraryViewModel(container.readingRepository)
                    }
                )
                AddCustomPassageScreen(
                    viewModel = vm,
                    defaultLanguage = settings.defaultLanguage,
                    webArticleExtractor = if (PluginIds.ARTICLE_IMPORTER in enabledPlugins) {
                        container.webArticleExtractor
                    } else {
                        null
                    },
                    onSaved = { passageId ->
                        navController.navigate(Routes.passageReader(passageId)) {
                            popUpTo(Routes.ADD_CUSTOM_PASSAGE) { inclusive = true }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.VOCABULARY) {
                val vm: VocabularyViewModel = viewModel(
                    factory = simpleFactory {
                        VocabularyViewModel(container.vocabularyRepository)
                    }
                )
                VocabularyScreen(
                    viewModel = vm,
                    ankiExportEnabled = PluginIds.ANKI_EXPORT in enabledPlugins,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.PASSAGE_READER,
                arguments = listOf(navArgument("passageId") { type = NavType.LongType })
            ) { entry ->
                val passageId = entry.arguments?.getLong("passageId") ?: return@composable
                val vm: PassageReaderViewModel = viewModel(
                    factory = simpleFactory {
                        PassageReaderViewModel(
                            readingRepository = container.readingRepository,
                            recordingRepository = container.recordingRepository,
                            dictionaryRepository = container.dictionaryRepository,
                            vocabularyRepository = container.vocabularyRepository,
                            settingsRepository = container.settingsRepository,
                            textTokenizer = container.textTokenizer,
                            fullTextTranslationService = container.fullTextTranslationService
                        )
                    }
                )
                PassageReaderScreen(
                    passageId = passageId,
                    viewModel = vm,
                    ttsReadAloudEnabled = PluginIds.SHADOWING_TTS in enabledPlugins,
                    fullTextTranslatorEnabled = PluginIds.FULL_TEXT_TRANSLATOR in enabledPlugins,
                    onRecordVideo = { pId -> navController.navigate(Routes.videoRecorder(pId)) },
                    onPlayRecording = { rId -> navController.navigate(Routes.mediaPlayer(rId)) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(
                    factory = simpleFactory {
                        SettingsViewModel(
                            settingsRepository = container.settingsRepository,
                            dictionaryRepository = container.dictionaryRepository,
                            pluginRegistry = container.pluginRegistry
                        )
                    }
                )
                SettingsScreen(
                    viewModel = vm,
                    onOpenPlugins = { cat -> navController.navigate(Routes.plugins(cat)) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.PLUGINS,
                arguments = listOf(
                    navArgument("category") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { entry ->
                val initialCategory = entry.arguments?.getString("category")?.ifBlank { null }
                PluginManagerScreen(
                    pluginManager = container.pluginManager,
                    readingRepository = container.readingRepository,
                    vocabularyRepository = container.vocabularyRepository,
                    json = container.json,
                    defaultLanguage = settings.defaultLanguage,
                    initialCategory = initialCategory,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        }
    }
}

private inline fun <reified VM : ViewModel> simpleFactory(crossinline creator: () -> VM) =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = creator() as T
    }
