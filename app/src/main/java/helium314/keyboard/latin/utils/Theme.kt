// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.Context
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

/** Keyhaven app look: black and gold, dark by default (light is a choice on the home screen). */
object KeyhavenAppTheme {
    const val PREF_LIGHT = "keyhaven_app_light"

    /** current choice, as state so every open screen switches at once */
    val light = mutableStateOf<Boolean?>(null)

    fun isLight(context: Context): Boolean =
        light.value ?: context.prefs().getBoolean(PREF_LIGHT, false).also { light.value = it }

    fun setLight(context: Context, value: Boolean) {
        context.prefs().edit { putBoolean(PREF_LIGHT, value) }
        light.value = value
    }

    private val GOLD = Color(0xFFD4AF37)
    private val GOLD_SOFT = Color(0xFFE6C463)
    private val GOLD_DEEP = Color(0xFF9A7414)

    val Dark = darkColorScheme(
        primary = GOLD, onPrimary = Color.Black,
        primaryContainer = Color(0xFF262626), onPrimaryContainer = GOLD_SOFT,
        secondary = GOLD_SOFT, onSecondary = Color.Black,
        secondaryContainer = Color(0xFF262626), onSecondaryContainer = GOLD_SOFT,
        tertiary = GOLD_SOFT, onTertiary = Color.Black,
        tertiaryContainer = Color(0xFF262626), onTertiaryContainer = GOLD_SOFT,
        background = Color.Black, onBackground = Color.White,
        surface = Color.Black, onSurface = Color.White,
        surfaceVariant = Color(0xFF262626), onSurfaceVariant = Color(0xFFA3A3A3),
        surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0D0D0D),
        surfaceContainer = Color(0xFF121212), surfaceContainerHigh = Color(0xFF161616),
        surfaceContainerHighest = Color(0xFF222222),
        surfaceBright = Color(0xFF2A2A2A), surfaceDim = Color.Black,
        inverseSurface = Color(0xFFF4F3F0), inverseOnSurface = Color(0xFF111111), inversePrimary = GOLD_DEEP,
        outline = Color(0xFF3A3A3A), outlineVariant = Color(0xFF262626),
    )

    val Light = lightColorScheme(
        primary = GOLD_DEEP, onPrimary = Color.White,
        primaryContainer = Color(0xFFF1ECE0), onPrimaryContainer = GOLD_DEEP,
        secondary = GOLD_DEEP, onSecondary = Color.White,
        secondaryContainer = Color(0xFFF1ECE0), onSecondaryContainer = GOLD_DEEP,
        tertiary = GOLD_DEEP, onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF1ECE0), onTertiaryContainer = GOLD_DEEP,
        background = Color(0xFFF4F3F0), onBackground = Color(0xFF111111),
        surface = Color(0xFFF4F3F0), onSurface = Color(0xFF111111),
        surfaceVariant = Color(0xFFECECEC), onSurfaceVariant = Color(0xFF666666),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFAF8),
        surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color(0xFFECECEC),
        surfaceBright = Color.White, surfaceDim = Color(0xFFE6E4DF),
        inverseSurface = Color(0xFF161616), inverseOnSurface = Color.White, inversePrimary = GOLD,
        outline = Color(0xFFD0D0D0), outlineVariant = Color(0xFFE5E5E5),
    )
}

@Composable
fun Theme(dark: Boolean? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val light by KeyhavenAppTheme.light
    val isDark = dark ?: !(light ?: KeyhavenAppTheme.isLight(context))
    val material3 = Typography()
    MaterialTheme(
        colorScheme = if (isDark) KeyhavenAppTheme.Dark else KeyhavenAppTheme.Light,
        typography = Typography(
            titleLarge = material3.titleLarge.copy(fontWeight = FontWeight.Bold),
            titleMedium = material3.titleMedium.copy(fontWeight = FontWeight.Bold),
            titleSmall = material3.titleSmall.copy(fontWeight = FontWeight.Bold)
        ),
        content = content
    )
}

const val previewDark = true
