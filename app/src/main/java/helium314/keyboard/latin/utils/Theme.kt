// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.edit
import helium314.keyboard.latin.R

/**
 * Keyhaven app colors: a choice of palettes (Midnight periwinkle by default), each with a dark look
 * (the default) and a light look. Only the app's own screens use these; the keyboard has its own themes.
 */
object KeyhavenAppTheme {
    const val PREF_LIGHT = "keyhaven_app_light"
    const val PREF_PALETTE = "keyhaven_app_palette"
    const val DEFAULT_PALETTE = "periwinkle"

    /** The colors of one look: page, cards, icon tiles, lines, text, muted text, accent and text on the accent. */
    class Look(val bg: Long, val card: Long, val tile: Long, val line: Long, val text: Long, val muted: Long,
               val accent: Long, val onAccent: Long)

    class Palette(val id: String, val nameRes: Int, val dark: Look, val light: Look)

    val PALETTES = listOf(
        Palette("periwinkle", R.string.app_palette_periwinkle,
            Look(0xFF0F1220, 0xFF1A1E30, 0xFF242A45, 0xFF2C3250, 0xFFEEF0FA, 0xFF8D93AE, 0xFF8EA2FF, 0xFF0F1220),
            Look(0xFFF3F4FA, 0xFFFFFFFF, 0xFFE6E9FA, 0xFFD8DBEA, 0xFF12152A, 0xFF5D637E, 0xFF4A5BD6, 0xFFFFFFFF)),
        Palette("mint", R.string.app_palette_mint,
            Look(0xFF101211, 0xFF1B1E1D, 0xFF22302A, 0xFF2A2F2D, 0xFFEDF2EF, 0xFF8A938F, 0xFF5EE3B4, 0xFF0B1A14),
            Look(0xFFF2F6F4, 0xFFFFFFFF, 0xFFDDF3EA, 0xFFD6E1DC, 0xFF0F1A15, 0xFF5A6B64, 0xFF0E8A63, 0xFFFFFFFF)),
        Palette("rose", R.string.app_palette_rose,
            Look(0xFF141016, 0xFF211A24, 0xFF33222C, 0xFF33293A, 0xFFF5EEF4, 0xFF9C8FA0, 0xFFF2A6C4, 0xFF2A1220),
            Look(0xFFF8F2F6, 0xFFFFFFFF, 0xFFF7DFEA, 0xFFE8D9E2, 0xFF241520, 0xFF7A6475, 0xFFB23A6E, 0xFFFFFFFF)),
        Palette("coral", R.string.app_palette_coral,
            Look(0xFF141211, 0xFF211E1C, 0xFF33241E, 0xFF332E2A, 0xFFF5F1EE, 0xFF9A928C, 0xFFFF8A65, 0xFF2A1006),
            Look(0xFFF8F4F1, 0xFFFFFFFF, 0xFFFBE3DA, 0xFFE8DDD6, 0xFF221A16, 0xFF7A6D66, 0xFFC2502A, 0xFFFFFFFF)),
        Palette("sky", R.string.app_palette_sky,
            Look(0xFF0E1418, 0xFF182128, 0xFF1D3140, 0xFF26343E, 0xFFEAF2F7, 0xFF8796A1, 0xFF6CC4FF, 0xFF05223A),
            Look(0xFFF1F5F8, 0xFFFFFFFF, 0xFFDCEDF9, 0xFFD5E0E7, 0xFF0F1A21, 0xFF5B6B76, 0xFF1F7BC2, 0xFFFFFFFF)),
        Palette("mono", R.string.app_palette_mono,
            Look(0xFF000000, 0xFF141414, 0xFF262626, 0xFF2A2A2A, 0xFFFFFFFF, 0xFF8C8C8C, 0xFFFFFFFF, 0xFF000000),
            Look(0xFFF5F5F5, 0xFFFFFFFF, 0xFFE8E8E8, 0xFFDDDDDD, 0xFF000000, 0xFF666666, 0xFF111111, 0xFFFFFFFF)),
    )

    /** current choices, as state so every open screen switches at once */
    val light = mutableStateOf<Boolean?>(null)
    val palette = mutableStateOf<String?>(null)

    fun isLight(context: Context): Boolean =
        light.value ?: context.prefs().getBoolean(PREF_LIGHT, false).also { light.value = it }

    fun setLight(context: Context, value: Boolean) {
        context.prefs().edit { putBoolean(PREF_LIGHT, value) }
        light.value = value
    }

    fun paletteId(context: Context): String =
        palette.value ?: (context.prefs().getString(PREF_PALETTE, DEFAULT_PALETTE) ?: DEFAULT_PALETTE).also { palette.value = it }

    fun setPalette(context: Context, id: String) {
        context.prefs().edit { putString(PREF_PALETTE, id) }
        palette.value = id
    }

    fun find(id: String?) = PALETTES.firstOrNull { it.id == id } ?: PALETTES.first()

    fun scheme(p: Palette, dark: Boolean): ColorScheme {
        val l = if (dark) p.dark else p.light
        val bg = Color(l.bg); val card = Color(l.card); val tile = Color(l.tile); val line = Color(l.line)
        val text = Color(l.text); val muted = Color(l.muted); val accent = Color(l.accent); val onAccent = Color(l.onAccent)
        return if (dark) darkColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = tile, onPrimaryContainer = accent,
            secondary = accent, onSecondary = onAccent,
            secondaryContainer = tile, onSecondaryContainer = accent,
            tertiary = accent, onTertiary = onAccent,
            tertiaryContainer = tile, onTertiaryContainer = accent,
            background = bg, onBackground = text,
            surface = bg, onSurface = text,
            surfaceVariant = tile, onSurfaceVariant = muted,
            surfaceContainerLowest = bg, surfaceContainerLow = bg,
            surfaceContainer = card, surfaceContainerHigh = card, surfaceContainerHighest = tile,
            surfaceBright = tile, surfaceDim = bg,
            inverseSurface = text, inverseOnSurface = bg, inversePrimary = accent,
            outline = line, outlineVariant = line,
        ) else lightColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = tile, onPrimaryContainer = accent,
            secondary = accent, onSecondary = onAccent,
            secondaryContainer = tile, onSecondaryContainer = accent,
            tertiary = accent, onTertiary = onAccent,
            tertiaryContainer = tile, onTertiaryContainer = accent,
            background = bg, onBackground = text,
            surface = bg, onSurface = text,
            surfaceVariant = tile, onSurfaceVariant = muted,
            surfaceContainerLowest = card, surfaceContainerLow = bg,
            surfaceContainer = card, surfaceContainerHigh = card, surfaceContainerHighest = tile,
            surfaceBright = card, surfaceDim = line,
            inverseSurface = text, inverseOnSurface = bg, inversePrimary = accent,
            outline = line, outlineVariant = line,
        )
    }
}

@Composable
fun Theme(dark: Boolean? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val light by KeyhavenAppTheme.light
    val paletteId by KeyhavenAppTheme.palette
    val isDark = dark ?: !(light ?: KeyhavenAppTheme.isLight(context))
    val palette = KeyhavenAppTheme.find(paletteId ?: KeyhavenAppTheme.paletteId(context))
    val material3 = Typography()
    MaterialTheme(
        colorScheme = KeyhavenAppTheme.scheme(palette, isDark),
        typography = Typography(
            titleLarge = material3.titleLarge.copy(fontWeight = FontWeight.Bold),
            titleMedium = material3.titleMedium.copy(fontWeight = FontWeight.Bold),
            titleSmall = material3.titleSmall.copy(fontWeight = FontWeight.Bold)
        ),
        content = content
    )
}

const val previewDark = true
