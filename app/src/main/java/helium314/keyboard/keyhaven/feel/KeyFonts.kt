// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.feel

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import java.io.File

/**
 * Fonts for the letters on the keys: the phone's own fonts, about 40 free fonts that ship with Keyhaven
 * (assets/fonts, licenses in assets/fonts/licenses), or a font file the user picked.
 * The choice is a keyboard setting; a theme can bring its own font, which is set when the theme is used.
 */
object KeyFonts {
    const val PREF = "keyhaven_key_font"
    const val DEFAULT = "default"
    /** the user's own font file (HeliBoard's custom font) */
    const val CUSTOM = "custom"

    /** a family name for the phone's own fonts, or a file in assets/fonts */
    class Font(val id: String, val name: String, val category: Int, val family: String? = null, val style: Int = Typeface.NORMAL,
               val asset: String? = null)

    private fun sys(id: String, name: String, family: String, style: Int = Typeface.NORMAL) = Font(id, name, R.string.font_cat_phone, family, style)
    private fun file(id: String, name: String, cat: Int) = Font(id, name, cat, asset = "fonts/kh_font_$id.ttf")

    val FONTS: List<Font> = listOf(
        sys("sys_light", "Light", "sans-serif-light"),
        sys("sys_medium", "Medium", "sans-serif-medium"),
        sys("sys_bold", "Bold", "sans-serif", Typeface.BOLD),
        sys("sys_condensed", "Condensed", "sans-serif-condensed"),
        sys("sys_serif", "Serif", "serif"),
        sys("sys_mono", "Monospace", "monospace"),
        sys("sys_casual", "Casual", "casual"),
        sys("sys_cursive", "Cursive", "cursive"),
        sys("sys_smallcaps", "Small caps", "sans-serif-smallcaps"),

        file("nunito", "Nunito", R.string.font_cat_rounded),
        file("fredoka", "Fredoka", R.string.font_cat_rounded),
        file("quicksand", "Quicksand", R.string.font_cat_rounded),
        file("comfortaa", "Comfortaa", R.string.font_cat_rounded),
        file("varelaround", "Varela Round", R.string.font_cat_rounded),

        file("figtree", "Figtree", R.string.font_cat_modern),
        file("poppins", "Poppins", R.string.font_cat_modern),
        file("montserrat", "Montserrat", R.string.font_cat_modern),
        file("lexend", "Lexend", R.string.font_cat_modern),
        file("manrope", "Manrope", R.string.font_cat_modern),
        file("dmsans", "DM Sans", R.string.font_cat_modern),
        file("outfit", "Outfit", R.string.font_cat_modern),
        file("plusjakartasans", "Plus Jakarta Sans", R.string.font_cat_modern),

        file("caveat", "Caveat", R.string.font_cat_handwriting),
        file("patrickhand", "Patrick Hand", R.string.font_cat_handwriting),
        file("indieflower", "Indie Flower", R.string.font_cat_handwriting),
        file("kalam", "Kalam", R.string.font_cat_handwriting),
        file("shadowsintolight", "Shadows Into Light", R.string.font_cat_handwriting),

        file("pacifico", "Pacifico", R.string.font_cat_script),
        file("dancingscript", "Dancing Script", R.string.font_cat_script),
        file("lobster", "Lobster", R.string.font_cat_script),
        file("satisfy", "Satisfy", R.string.font_cat_script),

        file("pressstart2p", "Press Start 2P", R.string.font_cat_retro),
        file("vt323", "VT323", R.string.font_cat_retro),
        file("silkscreen", "Silkscreen", R.string.font_cat_retro),

        file("spacemono", "Space Mono", R.string.font_cat_tech),
        file("jetbrainsmono", "JetBrains Mono", R.string.font_cat_tech),
        file("firacode", "Fira Code", R.string.font_cat_tech),
        file("orbitron", "Orbitron", R.string.font_cat_tech),
        file("audiowide", "Audiowide", R.string.font_cat_tech),

        file("bungee", "Bungee", R.string.font_cat_fun),
        file("righteous", "Righteous", R.string.font_cat_fun),
        file("bangers", "Bangers", R.string.font_cat_fun),
        file("permanentmarker", "Permanent Marker", R.string.font_cat_fun),
        file("comicneue", "Comic Neue", R.string.font_cat_fun),

        file("playfairdisplay", "Playfair Display", R.string.font_cat_elegant),
        file("lora", "Lora", R.string.font_cat_elegant),
        file("librebaskerville", "Libre Baskerville", R.string.font_cat_elegant),
        file("cinzel", "Cinzel", R.string.font_cat_elegant),
        file("crimsontext", "Crimson Text", R.string.font_cat_elegant),
    )

    /** ids a theme (or a shared theme file) may carry: not the user's own file, which stays on this phone */
    fun isKnown(id: String?) = id == DEFAULT || FONTS.any { it.id == id }

    fun byId(id: String?) = FONTS.firstOrNull { it.id == id }

    fun selected(prefs: SharedPreferences): String = prefs.getString(PREF, DEFAULT) ?: DEFAULT

    fun select(context: Context, id: String) = context.prefs().edit().putString(PREF, id).apply()

    /** the chosen font, kept here so drawing keys doesn't read the settings each time; refreshed when settings load */
    @Volatile private var chosen: String = DEFAULT
    fun refresh(prefs: SharedPreferences) { chosen = selected(prefs) }

    /** the font to use now: the edited theme's while trying it in the theme editor, else the chosen one */
    fun activeId(): String = helium314.keyboard.keyhaven.themes.KeyhavenThemes.livePreview?.font ?: chosen

    private val cache = HashMap<String, Typeface?>()

    /**
     * The typeface for [id], or null for the keyboard's normal font. For [DEFAULT], the user's own font
     * file is still used if one was loaded (as before fonts could be chosen here).
     */
    @Synchronized
    fun typeface(context: Context, id: String): Typeface? = cache.getOrPut(id) {
        runCatching {
            when (id) {
                DEFAULT, CUSTOM -> Settings.getCustomFontFile(context).takeIf(File::isFile)?.let(Typeface::createFromFile)
                else -> byId(id)?.let { f ->
                    if (f.asset == null) Typeface.create(f.family, f.style)
                    // fonts with adjustable weight start at their thinnest; use regular weight (ignored by fixed-weight fonts)
                    else if (android.os.Build.VERSION.SDK_INT >= 26)
                        Typeface.Builder(context.assets, f.asset).setFontVariationSettings("'wght' 400").build()
                    else Typeface.createFromAsset(context.assets, f.asset)
                }
            }
        }.getOrNull()
    }

    /** forget loaded fonts, e.g. after the user picked a new font file */
    @Synchronized
    fun clearCache() = cache.clear()

    fun hasCustomFile(context: Context) = Settings.getCustomFontFile(context).isFile
}
