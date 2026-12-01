// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import helium314.keyboard.keyhaven.feel.KeyEffects
import helium314.keyboard.keyhaven.feel.SoundPacks
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Themes as files (.keyhaven-theme) to share with friends. A file holds only the theme's settings and,
 * for picture themes, the picture. On import every value is checked and limited, and the picture is
 * decoded and saved again, so a file can never carry anything but a look.
 */
object ThemeFiles {
    const val EXTENSION = "keyhaven-theme"
    private const val FORMAT = "keyhaven-theme"
    private const val MAX_FILE_BYTES = 12 * 1024 * 1024
    private const val MAX_IMAGE_SIDE = 4096
    /** imported pictures are kept at about this size, like pictures picked in the editor */
    private const val KEEP_IMAGE_SIDE = 1600

    @Serializable
    private data class ThemeFile(val format: String, val version: Int, val theme: KeyhavenTheme, val image: String? = null)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    /** the file contents for [theme] (settings plus the picture, if any) */
    private fun encode(context: Context, theme: KeyhavenTheme): String {
        val image = theme.imageFile?.let { File(ThemeImage.dir(context), it) }?.takeIf { it.isFile }
            ?.let { Base64.encodeToString(it.readBytes(), Base64.NO_WRAP) }
        return json.encodeToString(ThemeFile.serializer(), ThemeFile(FORMAT, 1, theme.copy(imageFile = null), image))
    }

    /** file name suggested when saving [theme] */
    fun fileName(theme: KeyhavenTheme) = safeName(theme.name) + "." + EXTENSION

    /** Saves [theme] to a file the user picked. Returns true if it worked. */
    fun saveTo(context: Context, theme: KeyhavenTheme, uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(encode(context, theme).toByteArray()) } != null
    }.getOrDefault(false)

    /** Writes [theme] to a file and opens the Android share sheet for it. */
    fun share(context: Context, theme: KeyhavenTheme) {
        val content = encode(context, theme)
        val dir = File(context.cacheDir, "themes_share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, safeName(theme.name) + "." + EXTENSION)
        file.writeText(content)
        val uri = FileProvider.getUriForFile(context, context.getString(R.string.clipboard_provider_authority), file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.theme_share_subject, theme.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Reads a theme file and adds it to your themes. Returns the added theme, or null if the file isn't a theme. */
    fun import(context: Context, uri: Uri): KeyhavenTheme? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_FILE_BYTES) return null
            }
            out.toByteArray()
        } ?: return null
        val file = json.decodeFromString(ThemeFile.serializer(), bytes.decodeToString())
        if (file.format != FORMAT) return null
        var theme = sanitize(file.theme, KeyhavenThemes.newId())
        if (theme.bgType == KeyhavenTheme.BG_IMAGE) {
            val raw = file.image?.let { Base64.decode(it, Base64.DEFAULT) }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            raw?.let { BitmapFactory.decodeByteArray(it, 0, it.size, bounds) }
            // shrink big pictures: the keyboard keeps the picture in memory while it's showing
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= KEEP_IMAGE_SIDE) sample *= 2
            val bitmap = if (raw != null && bounds.outWidth in 1..MAX_IMAGE_SIDE && bounds.outHeight in 1..MAX_IMAGE_SIDE)
                BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample }) else null
            theme = if (bitmap != null) theme.copy(imageFile = ThemeImage.save(context, bitmap, theme.id))
                else theme.copy(bgType = KeyhavenTheme.BG_SOLID, imageFile = null)
        }
        KeyhavenThemes.saveUserTheme(context.prefs(), theme)
        theme
    }.getOrNull()

    /** Keeps only valid values, so a theme file from anywhere can't break the keyboard. */
    fun sanitize(t: KeyhavenTheme, newId: String): KeyhavenTheme = t.copy(
        id = newId,
        name = t.name.filter { !it.isISOControl() }.trim().take(40).ifEmpty { "Theme" },
        bgType = t.bgType.takeIf { it in setOf(KeyhavenTheme.BG_SOLID, KeyhavenTheme.BG_GRADIENT, KeyhavenTheme.BG_IMAGE) }
            ?: KeyhavenTheme.BG_SOLID,
        gradientAngle = ((t.gradientAngle / 45) * 45).mod(360),
        imageFile = null,
        keyAlpha = t.keyAlpha.coerceIn(0, 255),
        radiusDp = if (t.radiusDp.isNaN()) 8f else t.radiusDp.coerceIn(0f, 30f),
        keyStyle = t.keyStyle.takeIf { it in setOf(KeyhavenTheme.STYLE_FILLED, KeyhavenTheme.STYLE_OUTLINE,
            KeyhavenTheme.STYLE_GLOW, KeyhavenTheme.STYLE_RAINBOW) } ?: KeyhavenTheme.STYLE_FILLED,
        effect = t.effect?.takeIf { e -> KeyEffects.STYLES.any { it.id == e } },
        sound = t.sound?.takeIf { s -> s == SoundPacks.SYSTEM || SoundPacks.PACKS.any { it.id == s } },
        animation = t.animation?.takeIf { a -> ThemeAnimation.KINDS.any { it.first == a } },
        font = t.font?.takeIf { helium314.keyboard.keyhaven.feel.KeyFonts.isKnown(it) },
        border = t.border?.takeIf { b -> KeyhavenTheme.BORDERS.any { it.first == b } },
        borderWidth = if (t.borderWidth.isNaN()) 1.5f else t.borderWidth.coerceIn(0.5f, 6f),
        glowStrength = if (t.glowStrength.isNaN()) 1f else t.glowStrength.coerceIn(0f, 3f),
        gapX = if (t.gapX.isNaN()) 1f else t.gapX.coerceIn(0f, 3f),
        gapY = if (t.gapY.isNaN()) 1f else t.gapY.coerceIn(0f, 3f),
    )

    private fun safeName(name: String) = name.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("").take(30)
        .ifEmpty { "theme" }
}
