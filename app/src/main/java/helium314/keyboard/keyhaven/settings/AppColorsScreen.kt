// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.KeyhavenAppTheme

/** Colors of the Keyhaven app itself (not the keyboard): Midnight periwinkle by default, or one of the app themes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppColorsScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val selectedState by KeyhavenAppTheme.palette
    val lightState by KeyhavenAppTheme.light
    val selected = selectedState ?: KeyhavenAppTheme.paletteId(ctx)
    val light = lightState ?: KeyhavenAppTheme.isLight(ctx)

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TopAppBar(
            title = { Text(stringResource(R.string.app_colors_title)) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onClickBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                }
            },
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.app_colors_detail), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp))
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !light, onClick = { KeyhavenAppTheme.setLight(ctx, false) },
                    label = { Text(stringResource(R.string.home_dark_look)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_kh_moon), null, Modifier.size(16.dp)) })
                FilterChip(selected = light, onClick = { KeyhavenAppTheme.setLight(ctx, true) },
                    label = { Text(stringResource(R.string.home_light_look)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_kh_sun), null, Modifier.size(16.dp)) })
            }

            val default = KeyhavenAppTheme.PALETTES.first { it.id == KeyhavenAppTheme.DEFAULT_PALETTE }
            KeyhavenSectionLabel(stringResource(R.string.app_colors_default))
            KeyhavenCard { PaletteRow(default, selected == default.id, light) { KeyhavenAppTheme.setPalette(ctx, default.id) } }

            KeyhavenSectionLabel(stringResource(R.string.app_colors_themes))
            KeyhavenCard {
                KeyhavenAppTheme.PALETTES.filter { it.id != default.id }.forEach { p ->
                    PaletteRow(p, selected == p.id, light) { KeyhavenAppTheme.setPalette(ctx, p.id) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** One palette: a small picture of the app in its colors, its name, and a radio button. */
@Composable
private fun PaletteRow(p: KeyhavenAppTheme.Palette, selected: Boolean, light: Boolean, onClick: () -> Unit) {
    val l = if (light) p.light else p.dark
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        // mini app: page, a card with an accent switch, and an accent dot
        Box(Modifier.size(width = 64.dp, height = 44.dp).clip(RoundedCornerShape(10.dp)).background(Color(l.bg))
            .border(1.dp, Color(l.line), RoundedCornerShape(10.dp))) {
            Column(Modifier.padding(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(l.accent)))
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.size(width = 26.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(Color(l.text)))
                }
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(Color(l.card)).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(l.muted)))
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.size(width = 12.dp, height = 7.dp).clip(RoundedCornerShape(4.dp)).background(Color(l.accent)))
                }
            }
        }
        Text(stringResource(p.nameRes), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 14.dp))
        RadioButton(selected = selected, onClick = onClick)
    }
}
