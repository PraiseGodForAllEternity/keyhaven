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
import helium314.keyboard.latin.R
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
    /** moving background (ThemeAnimation kind), or null for none */
    val animation: String? = null,
    /** key font that goes with this theme (KeyFonts id), or null to keep the current one */
    val font: String? = null,
    /** how the key edges are drawn: one of [BORDERS], null for a plain line */
    val border: String? = null,
    /** border line thickness in dp */
    val borderWidth: Float = 1.5f,
    /** glow spread, 0 (none) to 3 (strong); 1 is the normal glow */
    val glowStrength: Float = 1f,
    /** space between keys across a row and between rows: 1 is normal, 0 none, up to 3 */
    val gapX: Float = 1f,
    val gapY: Float = 1f,
) {
    val outline get() = lineColor ?: accent

    companion object {
        const val BG_SOLID = "solid"
        const val BG_GRADIENT = "gradient"
        const val BG_IMAGE = "image"
        const val STYLE_FILLED = "filled"
        const val STYLE_OUTLINE = "outline"
        const val STYLE_GLOW = "glow"
        /** glowing outlines in rainbow colors across the keyboard, like an RGB gaming keyboard */
        const val STYLE_RAINBOW = "rainbow"

        const val BORDER_SOLID = "solid"
        const val BORDER_DASHED = "dashed"
        const val BORDER_DOTTED = "dotted"
        const val BORDER_DOUBLE = "double"
        const val BORDER_THICK = "thick"
        const val BORDER_KEYCAP = "keycap"
        const val BORDER_BEVEL = "bevel"
        const val BORDER_UNDERLINE = "underline"
        const val BORDER_BRACKETS = "brackets"
        const val BORDER_GRADIENT = "gradient"
        const val BORDER_PIXEL = "pixel"
        const val BORDER_NONE = "none"
        const val BORDER_CIRCLE = "circle"
        const val BORDER_PUDDING = "pudding"

        /** border designs and their names, in the order the editor shows them */
        val BORDERS = listOf(
            BORDER_SOLID to helium314.keyboard.latin.R.string.border_solid,
            BORDER_NONE to helium314.keyboard.latin.R.string.border_none,
            BORDER_KEYCAP to helium314.keyboard.latin.R.string.border_keycap,
            BORDER_PUDDING to helium314.keyboard.latin.R.string.border_pudding,
            BORDER_CIRCLE to helium314.keyboard.latin.R.string.border_circle,
            BORDER_BEVEL to helium314.keyboard.latin.R.string.border_bevel,
            BORDER_DASHED to helium314.keyboard.latin.R.string.border_dashed,
            BORDER_DOTTED to helium314.keyboard.latin.R.string.border_dotted,
            BORDER_DOUBLE to helium314.keyboard.latin.R.string.border_double,
            BORDER_THICK to helium314.keyboard.latin.R.string.border_thick,
            BORDER_GRADIENT to helium314.keyboard.latin.R.string.border_gradient,
            BORDER_UNDERLINE to helium314.keyboard.latin.R.string.border_underline,
            BORDER_BRACKETS to helium314.keyboard.latin.R.string.border_brackets,
            BORDER_PIXEL to helium314.keyboard.latin.R.string.border_pixel,
        )

        /** designs that are drawn as a line, so even filled keys get one */
        fun borderNeedsLine(border: String) = border !in setOf(BORDER_SOLID, BORDER_KEYCAP, BORDER_BEVEL, BORDER_NONE, BORDER_CIRCLE, BORDER_PUDDING)
    }
}

object KeyhavenThemes {
    /**
     * The theme being edited, shown on the real keyboard while the editor is open (with its key effect and
     * sound), so changes can be tried by typing before saving. Null when not editing.
     */
    @Volatile var livePreview: KeyhavenTheme? = null
        set(value) { field = value; liveVersion++ }
    /** changes whenever [livePreview] does, so the keyboard can tell its look is out of date */
    @Volatile var liveVersion = 0
        private set
    /** the edited picture for [livePreview], before it is saved */
    @Volatile var livePreviewImage: android.graphics.Bitmap? = null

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
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#0a7a2a"), effect = "sparks", sound = "retro", font = "spacemono"),
        KeyhavenTheme("amber", "Retro Terminal", KeyhavenTheme.BG_SOLID, c("#1a1200"),
            key = c("#1a1200"), keyAlpha = 0, accent = c("#ffb000"), text = c("#ffb000"), radiusDp = 2f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#7a5500"), sound = "retro", font = "vt323", border = "dashed"),
        KeyhavenTheme("amoled", "AMOLED", KeyhavenTheme.BG_SOLID, c("#000000"),
            key = c("#121212"), functional = c("#1f1f1f"), accent = c("#8ab4f8"), text = c("#ffffff"), radiusDp = 8f),
        KeyhavenTheme("graphite", "Graphite Pill", KeyhavenTheme.BG_SOLID, c("#1f1f23"),
            key = c("#2c2c31"), functional = c("#3a3a42"), accent = c("#a8c7fa"), text = c("#f5f5f5"), radiusDp = 24f, sound = "mechanical"),
        KeyhavenTheme("glass", "Glass", KeyhavenTheme.BG_GRADIENT, c("#232526"), c("#414345"), 45,
            key = w(0x1A), accent = c("#90caf9"), text = c("#ffffff"), radiusDp = 12f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = w(0x33), effect = "ripple", sound = "soft", border = "bevel"),
        KeyhavenTheme("paper", "Paper", KeyhavenTheme.BG_SOLID, c("#f4f1ea"),
            key = c("#fffdf8"), accent = c("#2b2b2b"), text = c("#1a1a1a"), radiusDp = 6f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#2b2b2b"), sound = "typewriter", font = "crimsontext", border = "underline"),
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

        // developer color schemes (palettes are freely licensed: MIT for Catppuccin, Dracula, Nord, Gruvbox, Tokyo Night, Solarized)
        KeyhavenTheme("catppuccin_mocha", "Catppuccin Mocha", KeyhavenTheme.BG_SOLID, c("#1e1e2e"),
            key = c("#313244"), functional = c("#45475a"), accent = c("#cba6f7"), text = c("#cdd6f4"), hint = c("#f5c2e7"), radiusDp = 10f),
        KeyhavenTheme("catppuccin_latte", "Catppuccin Latte", KeyhavenTheme.BG_SOLID, c("#e6e9ef"),
            key = c("#eff1f5"), functional = c("#ccd0da"), accent = c("#8839ef"), text = c("#4c4f69"), hint = c("#ea76cb"), radiusDp = 10f),
        KeyhavenTheme("dracula", "Dracula", KeyhavenTheme.BG_SOLID, c("#21222c"),
            key = c("#282a36"), functional = c("#44475a"), accent = c("#ff79c6"), text = c("#f8f8f2"), hint = c("#bd93f9"), radiusDp = 8f),
        KeyhavenTheme("nord", "Nord", KeyhavenTheme.BG_SOLID, c("#2e3440"),
            key = c("#3b4252"), functional = c("#434c5e"), accent = c("#88c0d0"), text = c("#eceff4"), hint = c("#81a1c1"), radiusDp = 8f),
        KeyhavenTheme("gruvbox", "Gruvbox", KeyhavenTheme.BG_SOLID, c("#1d2021"),
            key = c("#3c3836"), functional = c("#504945"), accent = c("#fe8019"), text = c("#ebdbb2"), hint = c("#fabd2f"), radiusDp = 6f),
        KeyhavenTheme("tokyo_night", "Tokyo Night", KeyhavenTheme.BG_SOLID, c("#1a1b26"),
            key = c("#24283b"), functional = c("#2f3549"), accent = c("#7aa2f7"), text = c("#c0caf5"), hint = c("#bb9af7"), radiusDp = 8f),
        KeyhavenTheme("solarized", "Solarized", KeyhavenTheme.BG_SOLID, c("#002b36"),
            key = c("#073642"), functional = c("#0e4552"), accent = c("#b58900"), text = c("#93a1a1"), hint = c("#2aa198"), radiusDp = 6f),

        // inspired by famous keycap colorways (original takes on the color combinations)
        KeyhavenTheme("rose", "Rosé", KeyhavenTheme.BG_SOLID, c("#1b1a1c"),
            key = c("#2a2729"), functional = c("#3a3336"), accent = c("#e8a598"), text = c("#f1cfc7"), radiusDp = 8f, sound = "mechanical", border = "keycap"),
        KeyhavenTheme("botanical", "Botanical", KeyhavenTheme.BG_SOLID, c("#d9e2d1"),
            key = c("#f4f1e6"), functional = c("#a8bfa2"), accent = c("#4f6f52"), text = c("#34493a"), radiusDp = 8f, sound = "soft", border = "keycap"),
        KeyhavenTheme("laser", "Laser", KeyhavenTheme.BG_SOLID, c("#140b24"),
            key = c("#24123f"), functional = c("#341a5c"), accent = c("#ff2a6d"), text = c("#05d9e8"), hint = c("#ff2a6d"), radiusDp = 6f, sound = "mechanical", border = "keycap"),
        KeyhavenTheme("miami", "Miami", KeyhavenTheme.BG_SOLID, c("#f3ece6"),
            key = c("#ffffff"), functional = c("#4fd1c5"), accent = c("#ff6b9d"), text = c("#22333b"), radiusDp = 8f, sound = "mechanical", border = "keycap"),
        KeyhavenTheme("dolch", "Dolch", KeyhavenTheme.BG_SOLID, c("#242424"),
            key = c("#3a3a3a"), functional = c("#2e2e2e"), accent = c("#d23a35"), text = c("#e6e6e6"), radiusDp = 6f, sound = "mechanical", border = "keycap"),

        // trending looks
        KeyhavenTheme("aero", "Frutiger Aero", KeyhavenTheme.BG_GRADIENT, c("#6ec6ff"), c("#c4f5d2"), 270,
            key = w(0xA6), accent = c("#1e90ff"), text = c("#0b3a5c"), radiusDp = 16f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = w(0xE6), effect = "pop", sound = "bubble", border = "bevel"),
        KeyhavenTheme("y2k", "Y2K Chrome", KeyhavenTheme.BG_GRADIENT, c("#c9d6df"), c("#f5f7fa"), 45,
            key = w(0xCC), accent = c("#b56dff"), text = c("#2b2d42"), radiusDp = 20f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#9aaab8"), effect = "sparks", border = "double"),
        KeyhavenTheme("vaporwave", "Vaporwave", KeyhavenTheme.BG_GRADIENT, c("#ff71ce"), c("#01cdfe"), 90,
            key = w(0x33), accent = c("#fffb96"), text = c("#ffffff"), hint = c("#fffb96"), radiusDp = 6f, effect = "glow", border = "gradient"),
        KeyhavenTheme("pixel", "Pixel", KeyhavenTheme.BG_SOLID, c("#1d2b53"),
            key = c("#29366f"), functional = c("#7e2553"), accent = c("#ff004d"), text = c("#fff1e8"), hint = c("#ffec27"),
            radiusDp = 0f, boldLetters = true, sound = "retro", font = "silkscreen", border = "pixel"),
        KeyhavenTheme("rgb", "Rainbow RGB", KeyhavenTheme.BG_SOLID, c("#08080c"),
            key = c("#08080c"), keyAlpha = 0, accent = c("#ff3d7f"), text = c("#ffffff"), radiusDp = 8f,
            keyStyle = KeyhavenTheme.STYLE_RAINBOW, effect = "glow", sound = "mechanical"),
        KeyhavenTheme("eink", "E-ink", KeyhavenTheme.BG_SOLID, c("#f2f2ed"),
            key = c("#fbfbf8"), accent = c("#111111"), text = c("#111111"), hint = c("#555555"), radiusDp = 4f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = c("#111111"), effect = "none", border = "brackets"),

        // seasonal
        KeyhavenTheme("winter", "Winter", KeyhavenTheme.BG_GRADIENT, c("#a1c4fd"), c("#e8f4fd"), 270,
            key = w(0xA6), accent = c("#3b82f6"), text = c("#1b3a5c"), radiusDp = 12f, effect = "sparks", sound = "soft"),
        KeyhavenTheme("spooky", "Spooky", KeyhavenTheme.BG_SOLID, c("#140f1c"),
            key = c("#140f1c"), keyAlpha = 0x99, accent = c("#ff7518"), text = c("#f8e5c8"), hint = c("#9bdd3a"), radiusDp = 10f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = c("#ff7518"), effect = "sparks"),
        KeyhavenTheme("spring", "Spring", KeyhavenTheme.BG_GRADIENT, c("#fbd3e9"), c("#c3f0d4"), 45,
            key = w(0xA6), accent = c("#e75480"), text = c("#3d2a35"), radiusDp = 14f, effect = "pop"),
        KeyhavenTheme("summer", "Summer", KeyhavenTheme.BG_GRADIENT, c("#f6d365"), c("#fda085"), 45,
            key = w(0x66), accent = c("#e8590c"), text = c("#4a2c0f"), radiusDp = 14f, effect = "ripple"),

        // animated (moving backgrounds)
        KeyhavenTheme("snowfall", "Snowfall", KeyhavenTheme.BG_GRADIENT, c("#0b1d3a"), c("#2a4a7a"), 270,
            key = w(0x22), accent = c("#90caf9"), text = c("#ffffff"), radiusDp = 12f, effect = "sparks", sound = "soft",
            animation = "snow"),
        KeyhavenTheme("starry", "Starry Night", KeyhavenTheme.BG_GRADIENT, c("#020111"), c("#20124d"), 270,
            key = w(0x18), accent = c("#ffd166"), text = c("#f1f1ff"), radiusDp = 10f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = w(0x30), effect = "glow", animation = "stars"),
        KeyhavenTheme("rainy", "Rainy Day", KeyhavenTheme.BG_GRADIENT, c("#3a4750"), c("#606c76"), 270,
            key = w(0x26), accent = c("#a7c7e7"), text = c("#f2f5f7"), radiusDp = 10f, effect = "ripple", sound = "soft",
            animation = "rain"),
        KeyhavenTheme("bubbles", "Bubbles", KeyhavenTheme.BG_GRADIENT, c("#4facfe"), c("#00f2fe"), 270,
            key = w(0x55), accent = c("#0061ff"), text = c("#ffffff"), radiusDp = 18f, effect = "pop", sound = "bubble",
            animation = "bubbles", font = "fredoka"),
        KeyhavenTheme("fireflies", "Fireflies", KeyhavenTheme.BG_GRADIENT, c("#0b2015"), c("#16351f"), 270,
            key = b(0x33), accent = c("#d9f99d"), text = c("#ecfccb"), radiusDp = 10f, effect = "glow",
            animation = "fireflies"),
        KeyhavenTheme("lava", "Lava Lamp", KeyhavenTheme.BG_GRADIENT, c("#3a0ca3"), c("#f72585"), 45,
            key = w(0x26), accent = c("#ffbe0b"), text = c("#ffffff"), radiusDp = 16f, effect = "pop",
            animation = "flow"),
        KeyhavenTheme("sakura", "Sakura", KeyhavenTheme.BG_GRADIENT, c("#ffe4ec"), c("#fff5f8"), 270,
            key = w(0x99), accent = c("#f48fb1"), text = c("#5d2a3a"), radiusDp = 14f, effect = "hearts", sound = "crystal",
            animation = "sakura"),
        KeyhavenTheme("northern_lights", "Northern Lights", KeyhavenTheme.BG_GRADIENT, c("#01080f"), c("#0b2a3a"), 270,
            key = w(0x14), accent = c("#4ade80"), text = c("#e6fffa"), radiusDp = 10f,
            keyStyle = KeyhavenTheme.STYLE_OUTLINE, lineColor = w(0x28), effect = "rainbow", animation = "aurora"),
        KeyhavenTheme("digital_rain", "Digital Rain", KeyhavenTheme.BG_SOLID, c("#000000"),
            key = c("#001a00"), keyAlpha = 0xB3, accent = c("#00ff41"), text = c("#00ff41"), radiusDp = 4f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = c("#00ff41"), boldLetters = true, effect = "zap", sound = "clicky",
            animation = "matrix", font = "jetbrainsmono"),
        KeyhavenTheme("campfire", "Campfire", KeyhavenTheme.BG_GRADIENT, c("#120805"), c("#3a1206"), 270,
            key = b(0x55), accent = c("#ff8c1a"), text = c("#ffe8cc"), radiusDp = 10f, effect = "fire", sound = "wood",
            animation = "embers"),
        KeyhavenTheme("love", "Love Letters", KeyhavenTheme.BG_GRADIENT, c("#ff9a9e"), c("#fecfef"), 270,
            key = w(0x80), accent = c("#e11d48"), text = c("#4c0519"), radiusDp = 18f, effect = "hearts", sound = "bubble",
            animation = "hearts", font = "comfortaa"),
        KeyhavenTheme("ocean_waves", "Ocean Waves", KeyhavenTheme.BG_GRADIENT, c("#0f2027"), c("#2c5364"), 270,
            key = w(0x1f), accent = c("#4fd1c5"), text = c("#e6fffa"), radiusDp = 14f, effect = "bubbles",
            sound = "drop", animation = "waves"),
        KeyhavenTheme("galaxy", "Galaxy", KeyhavenTheme.BG_GRADIENT, c("#05030f"), c("#1a0b3b"), 270,
            key = w(0x14), accent = c("#b388ff"), text = c("#f3ecff"), radiusDp = 12f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = c("#7c4dff"), glowStrength = 0.8f, effect = "stars", sound = "kalimba",
            animation = "galaxy"),
        KeyhavenTheme("autumn", "Autumn Leaves", KeyhavenTheme.BG_GRADIENT, c("#3b2314"), c("#6b3a1e"), 270,
            key = w(0x1f), accent = c("#f4a261"), text = c("#fff3e6"), radiusDp = 12f, effect = "petals", sound = "wood",
            font = "patrickhand", animation = "leaves"),
        KeyhavenTheme("thunderstorm", "Thunderstorm", KeyhavenTheme.BG_GRADIENT, c("#141a24"), c("#2b3645"), 270,
            key = w(0x1a), accent = c("#9ad1ff"), text = c("#eef4fb"), radiusDp = 8f, effect = "zap", sound = "soft",
            animation = "storm"),
        KeyhavenTheme("retro_grid", "Retro Grid", KeyhavenTheme.BG_GRADIENT, c("#12002b"), c("#3d0a4f"), 270,
            key = c("#1b0638"), keyAlpha = 0xB3, accent = c("#ff2fd6"), text = c("#7df9ff"), radiusDp = 4f,
            keyStyle = KeyhavenTheme.STYLE_GLOW, lineColor = c("#ff2fd6"), effect = "shockwave", sound = "scifi",
            font = "audiowide", animation = "grid"),
        KeyhavenTheme("balloons", "Party Balloons", KeyhavenTheme.BG_GRADIENT, c("#fff1f6"), c("#e8f6ff"), 270,
            key = w(0xB3), accent = c("#ff5c8a"), text = c("#3a2440"), radiusDp = 18f, effect = "confetti", sound = "popcorn",
            font = "fredoka", border = "keycap", animation = "balloons"),
    ) }

    /** gallery groups: a title and the theme ids in it */
    val CATEGORIES: List<Pair<Int, List<String>>> = listOf(
        R.string.themes_cat_popular to listOf("aurora", "sunset", "ocean", "amoled", "graphite", "glass", "forest", "coffee", "arctic"),
        R.string.themes_cat_glow to listOf("neon", "synthwave", "cyberpunk", "rgb", "matrix", "amber"),
        R.string.themes_cat_soft to listOf("mint", "lavender", "blossom", "candy", "peach", "paper"),
        R.string.themes_cat_trending to listOf("aero", "y2k", "vaporwave", "pixel", "eink"),
        R.string.themes_cat_developer to listOf("catppuccin_mocha", "catppuccin_latte", "dracula", "nord", "gruvbox", "tokyo_night", "solarized"),
        R.string.themes_cat_keycaps to listOf("rose", "botanical", "laser", "miami", "dolch"),
        R.string.themes_cat_seasonal to listOf("winter", "spooky", "spring", "summer"),
        R.string.themes_cat_animated to listOf("snowfall", "starry", "rainy", "bubbles", "fireflies", "lava",
            "sakura", "northern_lights", "digital_rain", "campfire", "love", "ocean_waves",
            "galaxy", "autumn", "thunderstorm", "retro_grid", "balloons"),
    )

    fun userThemes(prefs: SharedPreferences): List<KeyhavenTheme> =
        prefs.getString(PREF_USER_THEMES, null)?.let { runCatching { json.decodeFromString(listSerializer, it) }.getOrNull() }
            // picture names are plain file names in the themes folder; never follow a path elsewhere (e.g. from a restored backup)
            ?.map { t -> t.imageFile?.let { name -> t.copy(imageFile = File(name).name.takeIf { n -> n.isNotEmpty() && n != ".." }) } ?: t }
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
    fun apply(context: Context, theme: KeyhavenTheme, slot: Slot = Slot.BOTH) {
        val prefs = context.prefs()
        prefs.edit {
            putSlot(slot, PREFIX + theme.id)
            putBoolean(Settings.PREF_THEME_KEY_BORDERS, true)
            // the theme's key press effect and sound (sound only if key sounds are already on)
            theme.effect?.let { putString(KeyEffects.PREF, it) }
            theme.font?.let { putString(helium314.keyboard.keyhaven.feel.KeyFonts.PREF, it) }
            if (theme.sound != null && prefs.getBoolean(Settings.PREF_SOUND_ON, false)) putString(SoundPacks.PREF, theme.sound)
        }
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    /** which theme setting a choice goes to: both, or only the day or night one (switches with dark mode) */
    enum class Slot { BOTH, DAY, NIGHT }

    private fun SharedPreferences.Editor.putSlot(slot: Slot, name: String) {
        if (slot != Slot.NIGHT) putString(Settings.PREF_THEME_COLORS, name)
        if (slot != Slot.DAY) putString(Settings.PREF_THEME_COLORS_NIGHT, name)
        // separate day and night themes only take effect with day/night switching on
        if (slot != Slot.BOTH) putBoolean(Settings.PREF_THEME_DAY_NIGHT, true)
    }

    /** theme name in use for [slot] (day for BOTH) */
    fun selectedName(prefs: SharedPreferences, slot: Slot): String? =
        prefs.getString(if (slot == Slot.NIGHT) Settings.PREF_THEME_COLORS_NIGHT else Settings.PREF_THEME_COLORS, null)

    /** Uses one of HeliBoard's classic color themes for day and night. */
    fun applyClassic(context: Context, name: String, slot: Slot = Slot.BOTH) {
        context.prefs().edit { putSlot(slot, name) }
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    fun newId() = "user_" + System.currentTimeMillis().toString(36)

    fun backgroundDrawable(context: Context, theme: KeyhavenTheme): Drawable? = when (theme.bgType) {
        KeyhavenTheme.BG_GRADIENT -> GradientDrawable(orientation(theme.gradientAngle), intArrayOf(theme.bg, theme.bg2))
        KeyhavenTheme.BG_IMAGE -> livePreviewImage?.takeIf { theme === livePreview }?.let { BitmapDrawable(context.resources, it) }
            ?: theme.imageFile?.let { name ->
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
            // animated themes need a see-through suggestion strip, which DefaultColors gives when there's a background drawable
            keyboardBackground = backgroundDrawable(context, theme)
                ?: if (isAnimated(theme)) android.graphics.drawable.ColorDrawable(theme.bg) else null,
        )
        return KeyhavenColors(theme, base, context.resources.displayMetrics.density)
    }

    fun isAnimated(theme: KeyhavenTheme) = theme.animation != null && theme.animation != ThemeAnimation.NONE

    /** the moving layer for [theme], or null */
    fun animationFor(theme: KeyhavenTheme): ThemeAnimation? =
        if (!isAnimated(theme)) null else ThemeAnimation(theme.animation!!, theme.accent, theme.bg, theme.bg2)
}
