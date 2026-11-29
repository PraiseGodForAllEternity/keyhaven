// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.keyhaven.touch.TouchLearner
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.screens.KEYHAVEN_RESET_TOUCH

/** Plain-language privacy overview, with the settings that control what Keyhaven learns and uses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(onClickBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
        TopAppBar(
            title = { Text(stringResource(R.string.home_privacy)) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onClickBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                }
            },
        )
        KeyhavenCard(containerColor = colors.primaryContainer) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text(stringResource(R.string.privacy_summary_title), style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
                Text(stringResource(R.string.privacy_summary), style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer,
                    modifier = Modifier.padding(top = 4.dp))
            }
        }

        KeyhavenSectionLabel(stringResource(R.string.privacy_learning))
        Text(stringResource(R.string.privacy_learning_detail), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp))
        KeyhavenCard {
            listOf(Settings.PREF_ALWAYS_INCOGNITO_MODE, TouchLearner.PREF_LEARN_TOUCH, KEYHAVEN_RESET_TOUCH,
                Settings.PREF_KEY_USE_PERSONALIZED_DICTS, SettingsWithoutKey.EDIT_PERSONAL_DICTIONARY,
            ).forEach { SettingsActivity.settingsContainer[it]?.Preference() }
        }

        KeyhavenSectionLabel(stringResource(R.string.privacy_permissions))
        KeyhavenCard {
            listOf(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME,
                Settings.PREF_USE_CONTACTS, Settings.PREF_USE_APPS,
            ).forEach { SettingsActivity.settingsContainer[it]?.Preference() }
        }
        Spacer(Modifier.height(24.dp))
    }
}
