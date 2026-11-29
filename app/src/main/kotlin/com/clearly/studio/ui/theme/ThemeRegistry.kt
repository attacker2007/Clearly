package com.clearly.studio.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Defines a complete Light + Dark theme palette for Clearly.
 * Register a new palette with [ThemeRegistry.register] (or via a [com.clearly.studio.domain.plugin.ClearlyPlugin])
 * to make it immediately selectable in Settings.
 */
data class ClearlyThemePalette(
    val id: String,
    val displayName: String,
    val lightColors: ColorScheme,
    val darkColors: ColorScheme
)

object ThemeRegistry {
    const val DEFAULT_PALETTE_ID = "studio"

    private val palettes = LinkedHashMap<String, ClearlyThemePalette>()

    init {
        register(
            ClearlyThemePalette(
                id = DEFAULT_PALETTE_ID,
                displayName = "Editorial Studio",
                lightColors = lightColorScheme(
                    primary = LightPrimary,
                    onPrimary = LightOnPrimary,
                    primaryContainer = LightPrimaryContainer,
                    onPrimaryContainer = LightOnPrimaryContainer,
                    secondary = LightSecondary,
                    onSecondary = LightOnSecondary,
                    background = LightBackground,
                    onBackground = LightOnBackground,
                    surface = LightSurface,
                    onSurface = LightOnSurface,
                    surfaceVariant = LightSurfaceVariant,
                    onSurfaceVariant = LightOnSurfaceVariant,
                    outline = LightOutline,
                    outlineVariant = LightOutline,
                    error = LightError,
                    onError = LightOnError
                ),
                darkColors = darkColorScheme(
                    primary = DarkPrimary,
                    onPrimary = DarkOnPrimary,
                    primaryContainer = DarkPrimaryContainer,
                    onPrimaryContainer = DarkOnPrimaryContainer,
                    secondary = DarkSecondary,
                    onSecondary = DarkOnSecondary,
                    background = DarkBackground,
                    onBackground = DarkOnBackground,
                    surface = DarkSurface,
                    onSurface = DarkOnSurface,
                    surfaceVariant = DarkSurfaceVariant,
                    onSurfaceVariant = DarkOnSurfaceVariant,
                    outline = DarkOutline,
                    outlineVariant = DarkOutline,
                    error = DarkError,
                    onError = DarkOnError
                )
            )
        )

        register(
            ClearlyThemePalette(
                id = "sepia",
                displayName = "Warm Sepia",
                lightColors = lightColorScheme(
                    primary = Color(0xFF7A4E2D),
                    onPrimary = Color(0xFFFFFFFF),
                    primaryContainer = Color(0xFFF3E2D2),
                    onPrimaryContainer = Color(0xFF3A200E),
                    secondary = Color(0xFF6B5B4D),
                    onSecondary = Color(0xFFFFFFFF),
                    background = Color(0xFFF6EFE2),
                    onBackground = Color(0xFF2B2118),
                    surface = Color(0xFFFCF8F0),
                    onSurface = Color(0xFF2B2118),
                    surfaceVariant = Color(0xFFECE2D0),
                    onSurfaceVariant = Color(0xFF645648),
                    outline = Color(0xFFD9CCBA),
                    outlineVariant = Color(0xFFD9CCBA),
                    error = LightError,
                    onError = LightOnError
                ),
                darkColors = darkColorScheme(
                    primary = Color(0xFFD9A679),
                    onPrimary = Color(0xFF2E1A0B),
                    primaryContainer = Color(0xFF472C17),
                    onPrimaryContainer = Color(0xFFF5DFC9),
                    secondary = Color(0xFFBBA794),
                    onSecondary = Color(0xFF261D15),
                    background = Color(0xFF1A1612),
                    onBackground = Color(0xFFEDE4D8),
                    surface = Color(0xFF231E18),
                    onSurface = Color(0xFFEDE4D8),
                    surfaceVariant = Color(0xFF2E2720),
                    onSurfaceVariant = Color(0xFFB5A89A),
                    outline = Color(0xFF3F362D),
                    outlineVariant = Color(0xFF3F362D),
                    error = DarkError,
                    onError = DarkOnError
                )
            )
        )

        register(
            ClearlyThemePalette(
                id = "sage",
                displayName = "Quiet Sage",
                lightColors = lightColorScheme(
                    primary = Color(0xFF2F5D4E),
                    onPrimary = Color(0xFFFFFFFF),
                    primaryContainer = Color(0xFFDCEEE6),
                    onPrimaryContainer = Color(0xFF132E25),
                    secondary = Color(0xFF556B62),
                    onSecondary = Color(0xFFFFFFFF),
                    background = Color(0xFFF6F9F7),
                    onBackground = Color(0xFF161D1A),
                    surface = Color(0xFFFFFFFF),
                    onSurface = Color(0xFF18201C),
                    surfaceVariant = Color(0xFFEAF0EC),
                    onSurfaceVariant = Color(0xFF54635C),
                    outline = Color(0xFFD6E0DA),
                    outlineVariant = Color(0xFFD6E0DA),
                    error = LightError,
                    onError = LightOnError
                ),
                darkColors = darkColorScheme(
                    primary = Color(0xFF88C4AE),
                    onPrimary = Color(0xFF0E2920),
                    primaryContainer = Color(0xFF1E4236),
                    onPrimaryContainer = Color(0xFFD2F0E4),
                    secondary = Color(0xFF9BB4A9),
                    onSecondary = Color(0xFF16241E),
                    background = Color(0xFF111614),
                    onBackground = Color(0xFFE6EFEA),
                    surface = Color(0xFF18201D),
                    onSurface = Color(0xFFE6EFEA),
                    surfaceVariant = Color(0xFF212B27),
                    onSurfaceVariant = Color(0xFF99ABA3),
                    outline = Color(0xFF2E3B36),
                    outlineVariant = Color(0xFF2E3B36),
                    error = DarkError,
                    onError = DarkOnError
                )
            )
        )
    }

    fun register(palette: ClearlyThemePalette) {
        palettes[palette.id] = palette
    }

    fun unregister(id: String) {
        if (id != DEFAULT_PALETTE_ID) {
            palettes.remove(id)
        }
    }

    fun get(id: String): ClearlyThemePalette =
        palettes[id] ?: palettes.getValue(DEFAULT_PALETTE_ID)

    fun all(): List<ClearlyThemePalette> = palettes.values.toList()
}
