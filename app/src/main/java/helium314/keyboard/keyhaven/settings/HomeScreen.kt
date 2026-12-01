// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import helium314.keyboard.latin.utils.KeyhavenAppTheme
import helium314.keyboard.latin.utils.prefs
import androidx.core.content.edit
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import helium314.keyboard.keyhaven.gifs.GifAddonClient
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.settings.SettingsActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Keyhaven's settings home: status, a place to try the keyboard, the everyday switches, and a short
 * list of plain-language sections. Every other option lives under "All settings".
 */
@Composable
fun HomeScreen(
    onClickBack: () -> Unit,
    onClickLook: () -> Unit,
    onClickTyping: () -> Unit,
    onClickTypingTest: () -> Unit,
    onClickToolbar: () -> Unit,
    onClickLanguages: () -> Unit,
    onClickPrivacy: () -> Unit,
    onClickCode: () -> Unit,
    onClickAllSettings: () -> Unit,
    onClickAppColors: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val imm = remember { ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager }
    var isActive by remember { mutableStateOf(true) }
    var gifStatus by remember { mutableStateOf<GifAddonClient.Status?>(null) }
    var tryText by rememberSaveable { mutableStateOf("") }
    val prefs = remember { ctx.prefs() }
    var statusHidden by remember { mutableStateOf(prefs.getBoolean(PREF_STATUS_HIDDEN, false)) }

    // re-check when coming back, e.g. after switching keyboards or setting up the GIF add-on
    var resumes by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        isActive = UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm)
        resumes++
        onPauseOrDispose { }
    }
    LaunchedEffect(resumes) { gifStatus = withContext(Dispatchers.IO) { GifAddonClient.status(ctx) } }
    // the system keyboard picker ("Switch keyboard") is a dialog: the screen isn't paused, it only loses
    // focus, so also re-check when focus comes back. The new keyboard is applied a moment after the
    // dialog closes, so check once more shortly after.
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) {
        if (!windowFocused) return@LaunchedEffect
        isActive = UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm)
        delay(500)
        isActive = UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm)
    }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        // header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 16.dp, bottom = 8.dp)) {
            IconButton(onClick = onClickBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
            }
            // the real app icon: keycap foreground on the icon's near-black, showing its middle like a launcher does
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF121110)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(66.dp))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(stringResource(R.string.english_ime_name), style = MaterialTheme.typography.headlineSmall, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            // status at a glance: tap to show or hide the status card
            IconButton(onClick = { statusHidden = !statusHidden; prefs.edit { putBoolean(PREF_STATUS_HIDDEN, statusHidden) } }) {
                Icon(painterResource(if (isActive) R.drawable.ic_kh_shield else R.drawable.ic_kh_shield_off),
                    stringResource(if (isActive) R.string.home_status_on else R.string.home_status_off),
                    tint = if (isActive) colors.primary else colors.error)
            }
            IconButton(onClick = onClickAllSettings) {
                Icon(painterResource(R.drawable.sym_keyboard_search_lxx), stringResource(R.string.home_all_settings))
            }
            val light = KeyhavenAppTheme.light.value ?: KeyhavenAppTheme.isLight(ctx)
            IconButton(onClick = { KeyhavenAppTheme.setLight(ctx, !light) }) {
                Icon(painterResource(if (light) R.drawable.ic_kh_moon else R.drawable.ic_kh_sun),
                    stringResource(if (light) R.string.home_dark_look else R.string.home_light_look), tint = colors.primary)
            }
        }

        // status (can be closed; the shield in the header still shows it and brings it back)
        val closeStatus = { statusHidden = true; prefs.edit { putBoolean(PREF_STATUS_HIDDEN, true) } }
        if (statusHidden) Unit
        else if (isActive) {
            KeyhavenCard {
                Row(Modifier.padding(start = 18.dp, end = 4.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_kh_shield), null, Modifier.size(22.dp), tint = colors.primary)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(stringResource(R.string.home_status_on), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.home_status_on_detail), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    IconButton(onClick = closeStatus, modifier = Modifier.align(Alignment.Top)) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.home_status_close), tint = colors.onSurfaceVariant)
                    }
                }
            }
        } else {
            KeyhavenCard(containerColor = colors.errorContainer) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.home_status_off), style = MaterialTheme.typography.titleMedium, color = colors.onErrorContainer,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = closeStatus) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.home_status_close), tint = colors.onErrorContainer)
                        }
                    }
                    Text(stringResource(R.string.home_status_off_detail), style = MaterialTheme.typography.bodyMedium, color = colors.onErrorContainer)
                    FilledTonalButton(onClick = { imm.showInputMethodPicker() }, modifier = Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.home_switch_keyboard))
                    }
                }
            }
        }

        // try it: the real keyboard is the best preview of every setting
        OutlinedTextField(
            value = tryText, onValueChange = { tryText = it },
            placeholder = { Text(stringResource(R.string.home_try_it)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = true),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )

        // everyday switches (the real settings, so they save and apply exactly like elsewhere)
        KeyhavenSectionLabel(stringResource(R.string.home_quick_settings))
        KeyhavenCard {
            listOf(Settings.PREF_VIBRATE_ON, Settings.PREF_AUTO_CORRECTION, Settings.PREF_THEME_KEY_BORDERS,
                Settings.PREF_SHOW_NUMBER_ROW, Settings.PREF_THEME_DAY_NIGHT
            ).forEach { SettingsActivity.settingsContainer[it]?.Preference() }
        }

        KeyhavenSectionLabel(stringResource(R.string.home_sections))
        KeyhavenCard {
            KeyhavenNavRow(R.drawable.ic_settings_appearance, stringResource(R.string.home_look), stringResource(R.string.home_look_detail),
                colors.tertiaryContainer, colors.onTertiaryContainer, onClickLook)
            KeyhavenNavRow(R.drawable.ic_kh_app_colors, stringResource(R.string.app_colors_title), stringResource(R.string.app_colors_row_detail),
                colors.tertiaryContainer, colors.onTertiaryContainer, onClickAppColors)
            KeyhavenNavRow(R.drawable.ic_settings_correction, stringResource(R.string.home_typing), stringResource(R.string.home_typing_detail),
                colors.secondaryContainer, colors.onSecondaryContainer, onClickTyping)
            KeyhavenNavRow(R.drawable.ic_autocorrect, stringResource(R.string.typing_test_title), stringResource(R.string.home_typing_test_detail),
                colors.secondaryContainer, colors.onSecondaryContainer, onClickTypingTest)
            KeyhavenNavRow(R.drawable.ic_settings_toolbar, stringResource(R.string.home_toolbar), stringResource(R.string.home_toolbar_detail),
                colors.primaryContainer, colors.onPrimaryContainer, onClickToolbar)
            KeyhavenNavRow(R.drawable.ic_gif, stringResource(R.string.home_gifs), gifStatus?.let { stringResource(gifStatusText(it)) },
                colors.primaryContainer, colors.onPrimaryContainer) { openGifAddon(ctx, gifStatus) }
            KeyhavenNavRow(R.drawable.ic_code, stringResource(R.string.code_settings_title), stringResource(R.string.code_settings_detail),
                colors.tertiaryContainer, colors.onTertiaryContainer, onClickCode)
            KeyhavenNavRow(R.drawable.ic_settings_languages, stringResource(R.string.home_languages), null,
                colors.tertiaryContainer, colors.onTertiaryContainer, onClickLanguages)
            KeyhavenNavRow(R.drawable.sym_keyboard_incognito_lxx, stringResource(R.string.home_privacy), stringResource(R.string.home_privacy_detail),
                colors.secondaryContainer, colors.onSecondaryContainer, onClickPrivacy)
        }
        KeyhavenCard {
            KeyhavenNavRow(R.drawable.ic_settings_advanced, stringResource(R.string.home_all_settings), stringResource(R.string.home_all_settings_detail),
                colors.surfaceVariant, colors.onSurfaceVariant, onClickAllSettings)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** the status card on the home screen was closed (the shield in the header brings it back) */
private const val PREF_STATUS_HIDDEN = "keyhaven_home_status_hidden"

private fun gifStatusText(status: GifAddonClient.Status) = when (status) {
    GifAddonClient.Status.READY -> R.string.home_gifs_ready
    GifAddonClient.Status.NOT_CONFIGURED -> R.string.home_gifs_setup
    GifAddonClient.Status.NOT_INSTALLED -> R.string.home_gifs_missing
    GifAddonClient.Status.WRONG_SIGNATURE -> R.string.home_gifs_mismatch
}

/** Opens the add-on's setup, or the download page if it isn't installed (in the browser; the keyboard stays offline). */
private fun openGifAddon(context: Context, status: GifAddonClient.Status?) {
    val intent = if (status == GifAddonClient.Status.NOT_INSTALLED || status == null)
        Intent(Intent.ACTION_VIEW, Uri.parse(GifAddonClient.DOWNLOAD_PAGE))
    else
        Intent(GifAddonClient.SETUP_ACTION).setPackage(GifAddonClient.ADDON_PACKAGE)
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
