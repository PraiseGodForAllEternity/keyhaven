// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyhaven.settings.KeyhavenCard
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs

private data class AppInfo(val packageName: String, val label: String)

/** Set a different theme for chosen apps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppThemesScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    var version by remember { mutableIntStateOf(0) }
    val rules = remember(version) { AppThemes.load(prefs).toList().sortedBy { appLabel(ctx, it.first) } }
    var pickApp by remember { mutableStateOf(false) }
    var pickThemeFor by remember { mutableStateOf<AppInfo?>(null) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TopAppBar(
            title = { Text(stringResource(R.string.themes_per_app)) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onClickBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                }
            },
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            KeyhavenCard {
                if (rules.isEmpty()) Text(stringResource(R.string.app_themes_empty), style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(18.dp))
                rules.forEach { (pkg, themeName) ->
                    Row(Modifier.fillMaxWidth().clickable { pickThemeFor = AppInfo(pkg, appLabel(ctx, pkg)) }
                        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(ctx, pkg)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(appLabel(ctx, pkg), style = MaterialTheme.typography.bodyLarge)
                            Text(themeLabel(ctx, themeName), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = {
                            AppThemes.set(prefs, pkg, null)
                            KeyboardSwitcher.getInstance().markThemeOutdated()
                            version++
                        }) { Text(stringResource(R.string.app_themes_remove)) }
                    }
                }
            }
            Button(onClick = { pickApp = true }, modifier = Modifier.padding(16.dp)) { Text(stringResource(R.string.app_themes_add)) }
        }
    }

    if (pickApp) AppPickerDialog(ctx, onDismiss = { pickApp = false }) { pickApp = false; pickThemeFor = it }
    pickThemeFor?.let { app ->
        ThemePickerDialog(ctx, app.label, onDismiss = { pickThemeFor = null }) { themeName ->
            AppThemes.set(prefs, app.packageName, themeName)
            KeyboardSwitcher.getInstance().markThemeOutdated()
            pickThemeFor = null
            version++
        }
    }
}

@Composable
private fun AppIcon(ctx: Context, pkg: String) {
    val bitmap = remember(pkg) {
        runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    if (bitmap != null) Image(bitmap, null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
    else androidx.compose.foundation.layout.Spacer(Modifier.width(36.dp))
}

@Composable
private fun AppPickerDialog(ctx: Context, onDismiss: () -> Unit, onPick: (AppInfo) -> Unit) {
    val apps = remember { launchableApps(ctx) }
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_themes_pick_app)) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true, label = { Text(stringResource(R.string.app_themes_search)) },
                    modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 400.dp).padding(top = 8.dp)) {
                    items(apps.filter { query.isBlank() || it.label.contains(query, true) }, key = { it.packageName }) { app ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(app) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(ctx, app.packageName)
                            Text(app.label, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun ThemePickerDialog(ctx: Context, appName: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val themes = remember { allThemes(ctx) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_themes_pick_theme, appName)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                items(themes, key = { it.first }) { (name, theme) ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(name) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        ThemePreview(theme, loadImage(ctx, theme), Modifier.width(84.dp).aspectRatio(ThemeImage.ASPECT)
                            .clip(RoundedCornerShape(8.dp)))
                        Text(theme.name, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** apps with a launcher icon (the ones people type in), by name */
private fun launchableApps(ctx: Context): List<AppInfo> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

private fun appLabel(ctx: Context, pkg: String): String =
    runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

/** every theme the per-app picker offers: yours, Keyhaven's and the main classic ones, as (theme setting name, theme) */
private fun allThemes(ctx: Context): List<Pair<String, KeyhavenTheme>> {
    val prefs = ctx.prefs()
    val keyhaven = (KeyhavenThemes.userThemes(prefs) + KeyhavenThemes.BUILT_IN).map { KeyhavenThemes.PREFIX + it.id to it }
    val classic = listOf(KeyboardTheme.THEME_LIGHT, KeyboardTheme.THEME_DARK, KeyboardTheme.THEME_BLACK).map { name ->
        name to KeyhavenTheme(name, name.getStringResourceOrName("theme_name_", ctx), bg = 0, key = 0, accent = 0, text = 0)
            .let { classicPreview(ctx, name) ?: it }
    }
    return keyhaven + classic
}

private fun themeLabel(ctx: Context, themeName: String): String =
    if (themeName.startsWith(KeyhavenThemes.PREFIX))
        KeyhavenThemes.find(ctx.prefs(), themeName.removePrefix(KeyhavenThemes.PREFIX))?.name ?: themeName
    else themeName.getStringResourceOrName("theme_name_", ctx)
