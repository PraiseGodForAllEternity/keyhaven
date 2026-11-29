// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyhaven.settings.KeyhavenCard
import helium314.keyboard.keyhaven.settings.KeyhavenSectionLabel
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.dialogs.ConfirmationDialog

/** Keyhaven settings for Code mode: coding apps, auto-closing brackets, and the snippet editor. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeModeScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val colors = MaterialTheme.colorScheme

    var autoApps by remember { mutableStateOf(CodeMode.autoAppsEnabled(prefs)) }
    var extraApps by remember { mutableStateOf(prefs.getString(CodeMode.PREF_EXTRA_APPS, "").orEmpty()) }
    var autoClose by remember { mutableStateOf(prefs.getBoolean(CodeMode.PREF_AUTO_CLOSE, true)) }
    var language by remember { mutableStateOf(CodeSnippets.selectedLanguage(prefs)) }
    var snippets by remember(language) { mutableStateOf(CodeSnippets.load(prefs)[language].orEmpty()) }
    var editing by remember { mutableStateOf<Int?>(null) } // index, or -1 for a new snippet
    var confirmReset by remember { mutableStateOf(false) }
    val languageLabel = CodeSnippets.LANGUAGES.first { it.id == language }.label

    fun saveSnippets(list: List<String>) {
        snippets = list
        CodeSnippets.save(prefs, language, list)
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding().verticalScroll(rememberScrollState())) {
        TopAppBar(
            title = { Text(stringResource(R.string.code_settings_title)) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onClickBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                }
            },
        )

        KeyhavenCard {
            SwitchRow(stringResource(R.string.code_auto_apps), stringResource(R.string.code_auto_apps_summary), autoApps) {
                autoApps = it
                prefs.edit { putBoolean(CodeMode.PREF_AUTO_APPS, it) }
            }
            if (autoApps) {
                Text(stringResource(R.string.code_known_apps, CodeMode.KNOWN_APPS.values.distinct().joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                OutlinedTextField(
                    value = extraApps,
                    onValueChange = {
                        extraApps = it
                        prefs.edit { putString(CodeMode.PREF_EXTRA_APPS, it) }
                    },
                    label = { Text(stringResource(R.string.code_extra_apps)) },
                    supportingText = { Text(stringResource(R.string.code_extra_apps_summary)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            SwitchRow(stringResource(R.string.code_auto_close), stringResource(R.string.code_auto_close_summary), autoClose) {
                autoClose = it
                prefs.edit { putBoolean(CodeMode.PREF_AUTO_CLOSE, it) }
                KeyboardSwitcher.getInstance().setThemeNeedsReload() // settings are re-read
            }
        }

        KeyhavenSectionLabel(stringResource(R.string.code_snippets_title))
        Text(stringResource(R.string.code_snippets_help), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CodeSnippets.LANGUAGES.forEach { lang ->
                FilterChip(
                    selected = lang.id == language,
                    onClick = { language = lang.id; CodeSnippets.selectLanguage(prefs, lang.id) },
                    label = { Text(lang.label) },
                )
            }
        }
        KeyhavenCard {
            snippets.forEachIndexed { i, snippet ->
                Text(
                    CodeSnippets.preview(snippet),
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().clickable { editing = i }.padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
            TextButton(onClick = { editing = -1 }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.code_snippet_add))
            }
        }
        TextButton(onClick = { confirmReset = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.code_snippets_reset, languageLabel))
        }
        Spacer(Modifier.height(24.dp))
    }

    editing?.let { index ->
        SnippetEditDialog(
            initial = if (index >= 0) snippets.getOrElse(index) { "" } else "",
            canDelete = index >= 0,
            onDismiss = { editing = null },
            onSave = { text ->
                val list = snippets.toMutableList()
                if (text.isNotBlank()) { if (index >= 0) list[index] = text else list.add(text) }
                saveSnippets(list)
                editing = null
            },
            onDelete = {
                saveSnippets(snippets.filterIndexed { i, _ -> i != index })
                editing = null
            },
        )
    }
    if (confirmReset) {
        ConfirmationDialog(
            onDismissRequest = { confirmReset = false },
            onConfirmed = {
                CodeSnippets.reset(prefs, language)
                snippets = CodeSnippets.load(prefs)[language].orEmpty()
                confirmReset = false
            },
            content = { Text(stringResource(R.string.code_snippets_reset_confirm, languageLabel)) },
        )
    }
}

@Composable
private fun SwitchRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SnippetEditDialog(initial: String, canDelete: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit, onDelete: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (canDelete) R.string.code_snippet_edit else R.string.code_snippet_add)) },
        text = {
            Column {
                Text(stringResource(R.string.code_snippet_marker_help), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = {
            Row {
                if (canDelete) TextButton(onClick = onDelete) { Text(stringResource(R.string.code_snippet_delete)) }
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}
