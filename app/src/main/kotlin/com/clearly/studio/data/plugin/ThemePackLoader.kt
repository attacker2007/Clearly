package com.clearly.studio.data.plugin

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.clearly.studio.ui.theme.ClearlyThemePalette
import com.clearly.studio.ui.theme.DarkError
import com.clearly.studio.ui.theme.DarkOnError
import com.clearly.studio.ui.theme.LightError
import com.clearly.studio.ui.theme.LightOnError
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class ThemePackJson(
    val packVersion: String = "1.0.0",
    val palettes: List<ThemePaletteJson> = emptyList()
)

@Serializable
private data class ThemePaletteJson(
    val id: String,
    val displayName: String,
    val light: ThemeColorsJson,
    val dark: ThemeColorsJson
)

@Serializable
private data class ThemeColorsJson(
    val primary: String,
    val onPrimary: String,
    val primaryContainer: String,
    val onPrimaryContainer: String,
    val secondary: String,
    val onSecondary: String,
    val background: String,
    val onBackground: String,
    val surface: String,
    val onSurface: String,
    val surfaceVariant: String,
    val onSurfaceVariant: String,
    val outline: String
)

object ThemePackLoader {
    fun parsePalettes(rawJson: String, json: Json): List<ClearlyThemePalette> {
        val pack = runCatching { json.decodeFromString<ThemePackJson>(rawJson) }.getOrNull()
            ?: return emptyList()
        return pack.palettes.mapNotNull { item ->
            runCatching {
                ClearlyThemePalette(
                    id = item.id,
                    displayName = item.displayName,
                    lightColors = lightColorScheme(
                        primary = parseHex(item.light.primary),
                        onPrimary = parseHex(item.light.onPrimary),
                        primaryContainer = parseHex(item.light.primaryContainer),
                        onPrimaryContainer = parseHex(item.light.onPrimaryContainer),
                        secondary = parseHex(item.light.secondary),
                        onSecondary = parseHex(item.light.onSecondary),
                        background = parseHex(item.light.background),
                        onBackground = parseHex(item.light.onBackground),
                        surface = parseHex(item.light.surface),
                        onSurface = parseHex(item.light.onSurface),
                        surfaceVariant = parseHex(item.light.surfaceVariant),
                        onSurfaceVariant = parseHex(item.light.onSurfaceVariant),
                        outline = parseHex(item.light.outline),
                        outlineVariant = parseHex(item.light.outline),
                        error = LightError,
                        onError = LightOnError
                    ),
                    darkColors = darkColorScheme(
                        primary = parseHex(item.dark.primary),
                        onPrimary = parseHex(item.dark.onPrimary),
                        primaryContainer = parseHex(item.dark.primaryContainer),
                        onPrimaryContainer = parseHex(item.dark.onPrimaryContainer),
                        secondary = parseHex(item.dark.secondary),
                        onSecondary = parseHex(item.dark.onSecondary),
                        background = parseHex(item.dark.background),
                        onBackground = parseHex(item.dark.onBackground),
                        surface = parseHex(item.dark.surface),
                        onSurface = parseHex(item.dark.onSurface),
                        surfaceVariant = parseHex(item.dark.surfaceVariant),
                        onSurfaceVariant = parseHex(item.dark.onSurfaceVariant),
                        outline = parseHex(item.dark.outline),
                        outlineVariant = parseHex(item.dark.outline),
                        error = DarkError,
                        onError = DarkOnError
                    )
                )
            }.getOrNull()
        }
    }

    internal fun parseHex(hex: String): Color {
        val cleaned = hex.trim().removePrefix("#")
        val value = cleaned.toLong(16)
        return when (cleaned.length) {
            6 -> Color((0xFF000000L or value).toInt())
            8 -> Color(value.toInt())
            else -> Color(0xFF284B63)
        }
    }
}
