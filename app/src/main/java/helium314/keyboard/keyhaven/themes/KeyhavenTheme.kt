// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyhaven.feel.KeyEffects
import helium314.keyboard.keyhaven.feel.SoundPacks
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.common.DefaultColors
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * A Keyhaven theme: only colors, shapes and (optionally) a picture. Never code, so a theme can't do anything
 * but change how the keyboard looks. Stored as JSON on the phone.
 */
@Serializable
data class KeyhavenTheme(
    val id: String,
    val name: String,
    /** [BG_SOLID], [BG_GRADIENT] or [BG_IMAGE] */
    val bgType: String = BG_SOLID,
    val bg: Int,
    /** second gradient color */
    val bg2: Int = bg,
    /** gradient direction in degrees, multiple of 45 (0 = left to right, 90 = bottom to top, 270 = top to bottom) */
    val gradientAngle: Int = 270,
    /** picture file name in [ThemeImage.dir], already cropped, blurred and dimmed */
    val imageFile: String? = null,
    val key: Int,
    val functional: Int = key,
    /** 0 (invisible keys) to 255 (solid) */
    val keyAlpha: Int = 255,
    val accent: Int,
    val text: Int,
    val hint: Int? = null,
    val radiusDp: Float = 8f,
    /** [STYLE_FILLED], [STYLE_OUTLINE] or [STYLE_GLOW] */
    val keyStyle: String = STYLE_FILLED,
    /** outline / glow color, defaults to the accent */
    val lineColor: Int? = null,
    /** bold letters on the keys */
    val boldLetters: Boolean = false,
    /** key press effect that goes with this theme (KeyEffects id), or null to keep the current one */
    val effect: String? = null,
    /** sound pack that goes with this theme (SoundPacks id), used only if key sounds are on */
    val sound: String? = null,
) {
    val outline get() = lineColor ?: accent

    companion object {
        const val BG_SOLID = "solid"
        const val BG_GRADIENT = "gradient"
        const val BG_IMAGE = "image"
        const val STYLE_FILLED = "filled"
        const val STYLE_OUTLINE = "outline"
        const val STYLE_GLOW = "glow"
    }
}

object KeyhavenThemes {
    /** prefix for Keyhaven theme names in the theme color settings, so they work with day/night like other themes */
    const val PREFIX = "kh_"
    private const val PREF_USER_THEMES = "keyhaven_user_themes"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val listSerializer = ListSerializer(KeyhavenTheme.serializer())

    /** "#rrggbb" to an opaque color int (no Android calls, so it also works in unit tests) */
    private fun c(hex: String) = (0xFF000000 or hex.removePrefix("#").toLong(16)).toInt()
    private fun w(alpha: Int) = (alpha shl 24) or 0xFFFFFF
    private fun b(alpha: Int) = alpha shl 24

    /** curated themes shown in the gallery */
    val BUILT_IN: List<KeyhavenTheme> by lazy { listOf(
        KeyhavenTheme("aurora", "Aurora", KeyhavenTheme.BG_GRADIENT, c("#0f2027"), c("#2c5364"), 45,
            key = w(0x26), keyAlpha = 255, accent = c("#4ade80"), text = c("#ffffff"), radiusDp = 10f, effect = "ripple"),
        KeyhavenTheme("sunset", "Sunset", KeyhavenTheme.BG_GRADIENT, c("#ff7e5f"), c("#feb47b"), 45,
            key = w(0x40), accent = c("#d9480f"), text = c("#ffffff"), radiusDp = 10f),
        KeyhavenTheme("ocean", "Ocean Deep", KeyhavenTheme.BG_GRADIENT, c("#000428"), c("#004e92"), 90,
            key = w(0x22), accent = c("#38bdf8"), text = c("#ffffff"), radiusDp = 10f, effect = "ripple"),
        KeyhavenTheme("neon", "Neon Night", KeyhavenTheme.BG_SOLID, c("#0a0a12"),
            key = c("#0a0a12"), keyAlpha = 0, accent = c("#ff00e6"), text = c("#e0fbff"), radiusDp = 10f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = c("#00f0ff"), effect = "glow"),
        KeyhavenTheme("synthwave", "Synthwave", KeyhavenTheme.BG_GRADIENT, c("#2b1055"), c("#d53369"), 90,
            key = c("#2b1055"), keyAlpha = 0x55, accent = c("#01cdfe"), text = c("#ffffff"), radiusDp = 10f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = c("#ff71ce"), effect = "glow", sound = "retro"),
        KeyhavenTheme("cyberpunk", "Cyberpunk", KeyhavenTheme.BG_SOLID, c("#0d0221"),
            key = c("#0d0221"), keyAlpha = 0, accent = c("#00f0ff"), text = c("#fcee0a"), radiusDp = 3f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = c("#fcee0a"), effect = "sparks", sound = "retro"),
        KeyhavenTheme("matrix", "Matrix", KeyhavenTheme.BG_SOLID, c("#000000"),
            key = c("#001a08"), keyAlpha = 0xCC, accent = c("#00ff41"), text = c("#00ff41"), radiusDp = 4f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#0a7a2a"), effect = "sparks", sound = "retro"),
        KeyhavenTheme("amber", "Retro Terminal", KeyhavenTheme.BG_SOLID, c("#1a1200"),
            key = c("#1a1200"), keyAlpha = 0, accent = c("#ffb000"), text = c("#ffb000"), radiusDp = 2f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#7a5500"), sound = "retro"),
        KeyhavenTheme("amoled", "AMOLED", KeyhavenTheme.BG_SOLID, c("#000000"),
            key = c("#121212"), functional = c("#1f1f1f"), accent = c("#8ab4f8"), text = c("#ffffff"), radiusDp = 8f),
        KeyhavenTheme("graphite", "Graphite Pill", KeyhavenTheme.BG_SOLID, c("#1f1f23"),
            key = c("#2c2c31"), functional = c("#3a3a42"), accent = c("#a8c7fa"), text = c("#f5f5f5"), radiusDp = 24f, sound = "mechanical"),
        KeyhavenTheme("glass", "Glass", KeyhavenTheme.BG_GRADIENT, c("#232526"), c("#414345"), 45,
            key = w(0x1A), accent = c("#90caf9"), text = c("#ffffff"), radiusDp = 12f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = w(0x33), effect = "ripple", sound = "soft"),
        KeyhavenTheme("paper", "Paper", KeyhavenTheme.BG_SOLID, c("#f4f1ea"),
            key = c("#fffdf8"), accent = c("#2b2b2b"), text = c("#1a1a1a"), radiusDp = 6f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#2b2b2b"), sound = "typewriter"),
        KeyhavenTheme("arctic", "Arctic", KeyhavenTheme.BG_GRADIENT, c("#dfe9f7"), c("#ffffff"), 90,
            key = c("#ffffff"), functional = c("#e3ecf9"), accent = c("#3b82f6"), text = c("#1e3a5f"), radiusDp = 10f),
        KeyhavenTheme("mint", "Mint", KeyhavenTheme.BG_GRADIENT, c("#d4fc79"), c("#96e6a1"), 45,
            key = w(0xB3), accent = c("#2e7d32"), text = c("#1f3d2b"), radiusDp = 12f),
        KeyhavenTheme("lavender", "Lavender", KeyhavenTheme.BG_GRADIENT, c("#e0c3fc"), c("#8ec5fc"), 45,
            key = w(0x99), accent = c("#7c4dff"), text = c("#2d2350"), radiusDp = 12f),
        KeyhavenTheme("blossom", "Cherry Blossom", KeyhavenTheme.BG_GRADIENT, c("#fbc2eb"), c("#a6c1ee"), 90,
            key = w(0x99), accent = c("#ec4899"), text = c("#4a2c40"), radiusDp = 14f, effect = "pop", sound = "bubble"),
        KeyhavenTheme("candy", "Candy", KeyhavenTheme.BG_GRADIENT, c("#ff9a9e"), c("#fad0c4"), 45,
            key = w(0xB3), accent = c("#ff6f91"), text = c("#5a2a35"), radiusDp = 24f, effect = "pop", sound = "bubble"),
        KeyhavenTheme("peach", "Peach", KeyhavenTheme.BG_SOLID, c("#ffe5d9"),
            key = c("#fff4ee"), functional = c("#ffd0bd"), accent = c("#ff8a65"), text = c("#5c3d2e"), radiusDp = 14f),
        KeyhavenTheme("forest", "Forest", KeyhavenTheme.BG_GRADIENT, c("#134e5e"), c("#71b280"), 90,
            key = b(0x33), accent = c("#a5d6a7"), text = c("#ffffff"), radiusDp = 10f),
        KeyhavenTheme("coffee", "Coffee", KeyhavenTheme.BG_SOLID, c("#3e2723"),
            key = c("#4e342e"), functional = c("#5d4037"), accent = c("#ffab40"), text = c("#ffe0b2"), radiusDp = 8f, sound = "mechanical"),
    ) }

    fun userThemes(prefs: SharedPreferences): List<KeyhavenTheme> =
        prefs.getString(PREF_USER_THEMES, null)?.let { runCatching { json.decodeFromString(listSerializer, it) }.getOrNull() }
            ?: emptyList()

    fun saveUserTheme(prefs: SharedPreferences, theme: KeyhavenTheme) {
        val list = userThemes(prefs).filter { it.id != theme.id } + theme
        prefs.edit { putString(PREF_USER_THEMES, json.encodeToString(listSerializer, list)) }
    }

    fun deleteUserTheme(context: Context, theme: KeyhavenTheme) {
        val prefs = context.prefs()
        prefs.edit { putString(PREF_USER_THEMES, json.encodeToString(listSerializer, userThemes(prefs).filter { it.id != theme.id })) }
        theme.imageFile?.let { File(ThemeImage.dir(context), it).delete() }
        if (selectedId(prefs) == theme.id) applyClassic(context, KeyboardTheme.THEME_DYNAMIC)
    }

    fun find(prefs: SharedPreferences, id: String): KeyhavenTheme? =
        BUILT_IN.firstOrNull { it.id == id } ?: userThemes(prefs).firstOrNull { it.id == id }

    /** id of the Keyhaven theme in use (day), or null if a classic theme is used */
    fun selectedId(prefs: SharedPreferences): String? =
        prefs.getString(Settings.PREF_THEME_COLORS, null)?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)

    fun selectedName(prefs: SharedPreferences): String? = prefs.getString(Settings.PREF_THEME_COLORS, null)

    /** Uses [theme] for day and night. Keyhaven themes draw their own key shapes, which need key borders on. */
    fun apply(context: Context, theme: KeyhavenTheme) {
        val prefs = context.prefs()
        prefs.edit {
            putString(Settings.PREF_THEME_COLORS, PREFIX + theme.id)
            putString(Settings.PREF_THEME_COLORS_NIGHT, PREFIX + theme.id)
            putBoolean(Settings.PREF_THEME_KEY_BORDERS, true)
            // the theme's key press effect and sound (sound only if key sounds are already on)
            theme.effect?.let { putString(KeyEffects.PREF, it) }
            if (theme.sound != null && prefs.getBoolean(Settings.PREF_SOUND_ON, false)) putString(SoundPacks.PREF, theme.sound)
        }
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    /** Uses one of HeliBoard's classic color themes for day and night. */
    fun applyClassic(context: Context, name: String) {
        context.prefs().edit {
            putString(Settings.PREF_THEME_COLORS, name)
            putString(Settings.PREF_THEME_COLORS_NIGHT, name)
        }
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    fun newId() = "user_" + System.currentTimeMillis().toString(36)

    fun backgroundDrawable(context: Context, theme: KeyhavenTheme): Drawable? = when (theme.bgType) {
        KeyhavenTheme.BG_GRADIENT -> GradientDrawable(orientation(theme.gradientAngle), intArrayOf(theme.bg, theme.bg2))
        KeyhavenTheme.BG_IMAGE -> theme.imageFile?.let { name ->
            BitmapFactory.decodeFile(File(ThemeImage.dir(context), name).path)?.let { BitmapDrawable(context.resources, it) }
        }
        else -> null
    }

    fun orientation(angle: Int): GradientDrawable.Orientation = when (((angle % 360) + 360) % 360) {
        0 -> GradientDrawable.Orientation.LEFT_RIGHT
        45 -> GradientDrawable.Orientation.BL_TR
        90 -> GradientDrawable.Orientation.BOTTOM_TOP
        135 -> GradientDrawable.Orientation.BR_TL
        180 -> GradientDrawable.Orientation.RIGHT_LEFT
        225 -> GradientDrawable.Orientation.TR_BL
        315 -> GradientDrawable.Orientation.TL_BR
        else -> GradientDrawable.Orientation.TOP_BOTTOM
    }

    /** key fill with the theme's transparency applied */
    fun withAlpha(color: Int, alpha: Int): Int = ((((color ushr 24) * alpha) / 255) shl 24) or (color and 0xFFFFFF)

    /** Colors for the keyboard: HeliBoard's DefaultColors for everything, plus Keyhaven key shapes. */
    fun colors(context: Context, theme: KeyhavenTheme, themeStyle: String): Colors {
        val keyFill = withAlpha(theme.key, theme.keyAlpha)
        val functionalFill = withAlpha(theme.functional, theme.keyAlpha)
        val base = DefaultColors(
            themeStyle, true, theme.accent, theme.bg, keyFill, functionalFill, keyFill,
            theme.text, theme.hint ?: withAlpha(theme.text, 0x99),
            keyboardBackground = backgroundDrawable(context, theme),
        )
        return KeyhavenColors(theme, base, context.resources.displayMetrics.density)
    }
}
