package com.clearly.studio

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.domain.language.LanguageRegistry
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.ui.navigation.ClearlyNavGraph
import com.clearly.studio.ui.theme.ClearlyTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ClearlyApplication).container

        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current

            val localizedContext = remember(settings.uiLanguageTag, baseConfig) {
                if (settings.uiLanguageTag == LanguageRegistry.SYSTEM_UI_LANGUAGE_TAG || settings.uiLanguageTag.isBlank()) {
                    baseContext
                } else {
                    val locale = Locale.forLanguageTag(settings.uiLanguageTag)
                    val config = Configuration(baseConfig).apply { setLocale(locale) }
                    baseContext.createConfigurationContext(config)
                }
            }

            val layoutDirection = remember(settings.uiLanguageTag, baseConfig) {
                val isRtl = if (settings.uiLanguageTag == LanguageRegistry.SYSTEM_UI_LANGUAGE_TAG || settings.uiLanguageTag.isBlank()) {
                    baseConfig.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
                } else {
                    LanguageRegistry.isRtlLanguageTag(settings.uiLanguageTag)
                }
                if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides layoutDirection
            ) {
                ClearlyTheme(
                    themeMode = settings.themeMode,
                    paletteId = settings.themePaletteId
                ) {
                    ClearlyNavGraph(
                        container = container,
                        settings = settings
                    )
                }
            }
        }
    }
}
