// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.feel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyhaven.settings.KeyhavenCard
import helium314.keyboard.keyhaven.settings.KeyhavenSectionLabel
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity

/** Key press sounds (sound packs) and visual effects, with a box to try them right away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeelScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    var sound by remember { mutableStateOf(SoundPacks.selected(prefs)) }
    var effect by remember { mutableStateOf(KeyEffects.selected(prefs)) }
    var tryText by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        TopAppBar(
            title = { Text(stringResource(R.string.feel_title)) },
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
            KeyhavenSectionLabel(stringResource(R.string.feel_effect))
            KeyhavenCard {
                KeyEffects.STYLES.forEach { style ->
                    Choice(stringResource(style.nameRes), null, effect == style.id) {
                        effect = style.id
                        prefs.edit { putString(KeyEffects.PREF, style.id) }
                        KeyboardSwitcher.getInstance().setThemeNeedsReload() // keyboard reads the style when it's set up
                    }
                }
            }

            KeyhavenSectionLabel(stringResource(R.string.feel_sound))
            Text(stringResource(R.string.feel_sound_detail), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp))
            // tell why nothing can be heard, instead of leaving people to guess
            var muted by remember { mutableStateOf(SoundPacks.mutedReason(ctx)) }
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { muted = SoundPacks.mutedReason(ctx); onPauseOrDispose { } }
            androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1500); muted = SoundPacks.mutedReason(ctx) } }
            muted?.let {
                KeyhavenCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                }
            }
            KeyhavenCard {
                Choice(stringResource(R.string.sound_system), null, sound == SoundPacks.SYSTEM) {
                    sound = SoundPacks.SYSTEM
                    SoundPacks.select(ctx, SoundPacks.SYSTEM)
                }
                SoundPacks.PACKS.forEach { pack ->
                    Choice(stringResource(pack.nameRes), stringResource(R.string.feel_tap_to_hear), sound == pack.id) {
                        sound = pack.id
                        SoundPacks.select(ctx, pack.id)
                        SoundPacks.preview(ctx, pack.id)
                    }
                }
            }

            KeyhavenSectionLabel(stringResource(R.string.feel_sound_and_vibration))
            KeyhavenCard {
                listOf(Settings.PREF_SOUND_ON, Settings.PREF_KEYPRESS_SOUND_VOLUME, Settings.PREF_VIBRATE_ON,
                    Settings.PREF_VIBRATION_DURATION_SETTINGS)
                    .forEach { SettingsActivity.settingsContainer[it]?.Preference() }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Choice(title: String, summary: String?, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.padding(start = 4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
