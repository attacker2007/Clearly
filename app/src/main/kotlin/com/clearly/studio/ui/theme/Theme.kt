package com.clearly.studio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.clearly.studio.domain.model.ThemeMode

@Composable
fun ClearlyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    paletteId: String = ThemeRegistry.DEFAULT_PALETTE_ID,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = ThemeRegistry.get(paletteId)

    MaterialTheme(
        colorScheme = if (useDark) palette.darkColors else palette.lightColors,
        typography = ClearlyTypography,
        content = content
    )
}
