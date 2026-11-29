package com.clearly.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.ui.navigation.ClearlyNavGraph
import com.clearly.studio.ui.theme.ClearlyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ClearlyApplication).container

        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            ClearlyTheme(themeMode = settings.themeMode) {
                ClearlyNavGraph(
                    container = container,
                    settings = settings
                )
            }
        }
    }
}
