// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyhaven.settings.KeyhavenNavRow
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs
import java.io.File

/** classic HeliBoard color themes shown in the gallery (the rest are in Appearance) */
private val CLASSIC = listOf(KeyboardTheme.THEME_DYNAMIC, KeyboardTheme.THEME_LIGHT, KeyboardTheme.THEME_DARK, KeyboardTheme.THEME_BLACK)

/** Theme gallery: live previews of every theme; tap to use, pencil to make your own version. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemesScreen(onClickBack: () -> Unit, onEdit: (String) -> Unit, onMoreOptions: () -> Unit, onFeel: () -> Unit, onAppThemes: () -> Unit,
                 onFonts: () -> Unit = {}) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    // refresh after coming back from the editor
    var version by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { version++; onPauseOrDispose { } }
    // which slot taps apply to: both, or only the day or night theme
    var slot by remember { mutableStateOf(KeyhavenThemes.Slot.BOTH) }
    var selected by remember(version, slot) { mutableStateOf(KeyhavenThemes.selectedName(prefs, slot) ?: Defaults.PREF_THEME_COLORS) }
    val userThemes = remember(version) { KeyhavenThemes.userThemes(prefs) }
    // import a shared theme file
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val t = ThemeFiles.import(ctx, uri)
        android.widget.Toast.makeText(ctx, if (t != null) ctx.getString(R.string.theme_imported, t.name)
            else ctx.getString(R.string.theme_import_failed), android.widget.Toast.LENGTH_LONG).show()
        version++
    }
    val classic = remember { CLASSIC.filter { it != KeyboardTheme.THEME_DYNAMIC || android.os.Build.VERSION.SDK_INT >= 31 }
        .map { classicAsTheme(ctx, it) } }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TopAppBar(
            title = { Text(stringResource(R.string.themes_title)) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onClickBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                }
            },
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(stringResource(R.string.themes_apply_to), style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        listOf(KeyhavenThemes.Slot.BOTH to R.string.themes_apply_both, KeyhavenThemes.Slot.DAY to R.string.themes_apply_day,
                            KeyhavenThemes.Slot.NIGHT to R.string.themes_apply_night).forEach { (s, label) ->
                            FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(stringResource(label)) })
                        }
                    }
                    if (slot != KeyhavenThemes.Slot.BOTH) Text(stringResource(R.string.themes_day_night_detail),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp))
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                KeyhavenNavRow(R.drawable.ic_settings_preferences, stringResource(R.string.feel_title), stringResource(R.string.feel_detail),
                    MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, onFeel)
                KeyhavenNavRow(R.drawable.ic_kh_font, stringResource(R.string.font_title), stringResource(R.string.font_row_detail),
                    MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, onFonts)
                KeyhavenNavRow(R.drawable.ic_settings_toolbar, stringResource(R.string.themes_per_app), stringResource(R.string.themes_per_app_detail),
                    MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, onAppThemes)
                }
            }
            header(ctx.getString(R.string.themes_yours))
            item { CreateCard { onEdit(EDIT_NEW) } }
            item { ImportCard { importer.launch(arrayOf("*/*")) } }
            items(userThemes, key = { it.id }) { t ->
                ThemeCard(t, loadImage(ctx, t), KeyhavenThemes.PREFIX + t.id == selected,
                    onClick = { KeyhavenThemes.apply(ctx, t, slot); selected = KeyhavenThemes.PREFIX + t.id },
                    onEdit = { onEdit(t.id) })
            }
            KeyhavenThemes.CATEGORIES.forEach { (title, ids) ->
                header(ctx.getString(title))
                items(ids.mapNotNull { id -> KeyhavenThemes.BUILT_IN.firstOrNull { it.id == id } }, key = { it.id }) { t ->
                ThemeCard(t, null, KeyhavenThemes.PREFIX + t.id == selected,
                    onClick = { KeyhavenThemes.apply(ctx, t, slot); selected = KeyhavenThemes.PREFIX + t.id },
                    onEdit = { onEdit(EDIT_COPY_PREFIX + t.id) })
                }
            }
            header(ctx.getString(R.string.themes_classic))
            items(classic, key = { "classic_" + it.id }) { t ->
                ThemeCard(t, null, t.id == selected,
                    onClick = { KeyhavenThemes.applyClassic(ctx, t.id, slot); selected = t.id }, onEdit = null)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                KeyhavenNavRow(R.drawable.ic_settings_appearance, stringResource(R.string.themes_more_options),
                    stringResource(R.string.themes_more_options_detail),
                    MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, onMoreOptions)
            }
        }
    }
}

/** editor argument for a new theme */
const val EDIT_NEW = "new"
/** editor argument prefix for a copy of a built-in theme */
const val EDIT_COPY_PREFIX = "copy_"

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.header(text: String) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp))
    }
}

@Composable
private fun ThemeCard(theme: KeyhavenTheme, image: Bitmap?, selected: Boolean, onClick: () -> Unit, onEdit: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Box {
            ThemePreview(theme, image, Modifier.fillMaxWidth().aspectRatio(ThemeImage.ASPECT).clip(RoundedCornerShape(16.dp))
                .border(if (selected) BorderStroke(3.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant), RoundedCornerShape(16.dp)))
            if (selected) {
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).background(colors.primary, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("✓", color = colors.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Text(theme.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            if (onEdit != null) {
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.theme_customize), Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun CreateCard(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(ThemeImage.ASPECT).clip(RoundedCornerShape(16.dp))
            .background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
            Text("+", fontSize = 40.sp, color = colors.onSecondaryContainer)
        }
        Text(stringResource(R.string.theme_create), style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp))
    }
}

fun loadImage(context: Context, theme: KeyhavenTheme): Bitmap? =
    if (theme.bgType != KeyhavenTheme.BG_IMAGE) null
    else theme.imageFile?.let { BitmapFactory.decodeFile(File(ThemeImage.dir(context), it).path) }

/** A classic HeliBoard color theme as a Keyhaven theme, only for drawing its preview. */
/** classic theme as a preview theme (shared with the per-app picker) */
internal fun classicPreview(context: Context, name: String): KeyhavenTheme? = runCatching { classicAsTheme(context, name) }.getOrNull()

private fun classicAsTheme(context: Context, name: String): KeyhavenTheme {
    val prefs = context.prefs()
    val style = prefs.getString(Settings.PREF_THEME_STYLE, Defaults.PREF_THEME_STYLE)!!
    val c = KeyboardTheme.getThemeColors(name, style, context, prefs, false)
    return KeyhavenTheme(
        id = name,
        name = name.getStringResourceOrName("theme_name_", context),
        bg = c.get(ColorType.MAIN_BACKGROUND),
        key = c.get(ColorType.KEY_BACKGROUND),
        functional = c.get(ColorType.FUNCTIONAL_KEY_BACKGROUND),
        accent = c.get(ColorType.ACTION_KEY_BACKGROUND),
        text = c.get(ColorType.KEY_TEXT),
        radiusDp = if (style == KeyboardTheme.STYLE_ROUNDED) 12f else 5f,
    )
}

@Composable
private fun ImportCard(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(ThemeImage.ASPECT).clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(2.dp, colors.outline), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Text("⇣", fontSize = 36.sp, color = colors.onSurfaceVariant)
        }
        Text(stringResource(R.string.theme_import), style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp))
    }
}
