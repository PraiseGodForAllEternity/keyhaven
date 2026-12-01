// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.feel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyhaven.settings.KeyhavenCard
import helium314.keyboard.keyhaven.settings.KeyhavenSectionLabel
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsWithoutKey

/** Choosing the font of the letters on the keys, with a box to try it on the real keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontsScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    var selected by remember { mutableStateOf(KeyFonts.selected(ctx.prefs())) }
    var hasOwnFile by remember { mutableStateOf(KeyFonts.hasCustomFile(ctx)) }
    var tryText by remember { mutableStateOf("") }
    // the own-font setting below loads a file; notice it when coming back to this screen
    LifecycleResumeEffect(Unit) { hasOwnFile = KeyFonts.hasCustomFile(ctx); onPauseOrDispose { } }

    fun choose(id: String) {
        selected = id
        KeyFonts.select(ctx, id)
        KeyboardSwitcher.getInstance().reloadThemeInPlace() // redraw the keys in the new font
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        TopAppBar(
            title = { Text(stringResource(R.string.font_title)) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onClickBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                }
            },
        )
        OutlinedTextField(
            value = tryText, onValueChange = { tryText = it },
            placeholder = { Text(stringResource(R.string.home_try_it)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            FontChoices(selected, includeOwnFile = true, hasOwnFile = hasOwnFile, onSelect = ::choose)

            KeyhavenSectionLabel(stringResource(R.string.font_own_file))
            Text(stringResource(R.string.font_own_file_detail), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 28.dp, vertical = 2.dp))
            KeyhavenCard { SettingsActivity.settingsContainer[SettingsWithoutKey.CUSTOM_FONT]?.Preference() }
            Text(stringResource(R.string.font_licenses), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp))
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * All fonts, grouped by style, each shown in its own font. [selected] is a KeyFonts id, or "" for
 * "keep mine" when [keepLabel] is given (the theme editor uses that).
 */
@Composable
fun ColumnScope.FontChoices(selected: String, includeOwnFile: Boolean, hasOwnFile: Boolean, keepLabel: String? = null,
                            onSelect: (String) -> Unit) {
    val ctx = LocalContext.current
    KeyhavenCard {
        if (keepLabel != null) FontRow(keepLabel, null, selected == "") { onSelect("") }
        FontRow(stringResource(R.string.font_default), FontFamily.Default, selected == KeyFonts.DEFAULT) { onSelect(KeyFonts.DEFAULT) }
        if (includeOwnFile && hasOwnFile) {
            val own = remember(hasOwnFile) { KeyFonts.typeface(ctx, KeyFonts.CUSTOM)?.let { FontFamily(it) } }
            FontRow(stringResource(R.string.font_own), own, selected == KeyFonts.CUSTOM) { onSelect(KeyFonts.CUSTOM) }
        }
    }
    KeyFonts.FONTS.groupBy { it.category }.forEach { (category, fonts) ->
        KeyhavenSectionLabel(stringResource(category))
        KeyhavenCard {
            fonts.forEach { f ->
                val family = remember(f.id) { KeyFonts.typeface(ctx, f.id)?.let { FontFamily(it) } ?: FontFamily.Default }
                FontRow(f.name, family, selected == f.id) { onSelect(f.id) }
            }
        }
    }
}

@Composable
private fun FontRow(name: String, family: FontFamily?, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontFamily = family)
            if (family != null)
                Text(stringResource(R.string.font_sample), fontFamily = family, fontSize = 15.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

