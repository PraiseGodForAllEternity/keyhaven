// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.themes

import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import helium314.keyboard.keyhaven.feel.FontChoices
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import helium314.keyboard.keyboard.KeyboardSwitcher
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.keyhaven.feel.KeyEffects
import helium314.keyboard.keyhaven.feel.SoundPacks
import helium314.keyboard.keyhaven.settings.KeyhavenCard
import helium314.keyboard.keyhaven.settings.KeyhavenSectionLabel
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.dialogs.ColorPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** popular one-tap colors in the color picker: neutrals, then around the color wheel, then neon favorites */
private val POPULAR_COLORS = listOf(
    0xFF000000, 0xFF121212, 0xFF2B2D42, 0xFF5F6368, 0xFFB0B3B8, 0xFFF5F0E6, 0xFFFFFFFF,
    0xFFE53935, 0xFFFF6F61, 0xFFFB8C00, 0xFFFFC107, 0xFFD4AF37, 0xFF8BC34A, 0xFF43A047, 0xFF3EB489,
    0xFF009688, 0xFF4FC3F7, 0xFF1E88E5, 0xFF1A237E, 0xFF5C6BC0, 0xFF8E24AA, 0xFFB39DDB, 0xFFEC407A, 0xFFF8BBD0,
    0xFF39FF14, 0xFF00F0FF, 0xFFFF2E88, 0xFFFFE600,
).map { it.toInt() }

/** accent colors for "Match my accent" */
private val MATCH_ACCENTS = listOf(0xFF8EA2FF, 0xFF64B5F6, 0xFF4FD1C5, 0xFF5EE3B4, 0xFFA3E635, 0xFFFFD166, 0xFFFF9F43,
    0xFFFF6B6B, 0xFFF472B6, 0xFFC084FC).map { it.toInt() }

/** gradient directions offered in the editor (Android gradient angle to a small arrow) */
private val DIRECTIONS = listOf(270 to "↓", 315 to "↘", 0 to "→", 45 to "↗")

/**
 * Theme editor with a live preview: background (color, gradient or picture with crop position, blur and
 * darkening), key color and transparency, corner roundness, key style (filled, outline, glow), text and accent.
 * [editArg] is [EDIT_NEW], [EDIT_COPY_PREFIX] + a built-in theme id, or a user theme id.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ThemeEditorScreen(editArg: String, onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val existing = remember { KeyhavenThemes.userThemes(prefs).firstOrNull { it.id == editArg } }
    var theme by remember {
        mutableStateOf(when {
            existing != null -> existing
            editArg.startsWith(EDIT_COPY_PREFIX) -> KeyhavenThemes.find(prefs, editArg.removePrefix(EDIT_COPY_PREFIX))
                ?.let { it.copy(id = KeyhavenThemes.newId(), name = ctx.getString(R.string.theme_copy_name, it.name)) }
            else -> null
        } ?: KeyhavenTheme(KeyhavenThemes.newId(), ctx.getString(R.string.theme_new_name), KeyhavenTheme.BG_GRADIENT,
            bg = 0xFF1e3c72.toInt(), bg2 = 0xFF2a5298.toInt(), key = 0x33FFFFFF, accent = 0xFF64b5f6.toInt(),
            text = 0xFFFFFFFF.toInt(), radiusDp = 12f))
    }
    // the theme as it was when opened: "Default" in the color picker goes back to these colors
    val original = remember { theme }
    // undo: snapshots of the theme, taken once a change settles (so dragging a slider is one step)
    val history = remember { androidx.compose.runtime.mutableStateListOf(theme) }
    var restoring by remember { mutableStateOf(false) }
    LaunchedEffect(theme) {
        if (restoring) { restoring = false; return@LaunchedEffect }
        kotlinx.coroutines.delay(400)
        if (history.last() != theme) { history.add(theme); if (history.size > 60) history.removeAt(0) }
    }
    fun undo() {
        if (theme == history.last() && history.size > 1) history.removeAt(history.lastIndex)
        restoring = true
        theme = history.last()
    }
    val canUndo = history.size > 1 || theme != history.last()
    // hold the compare button to see the theme as it was when opened
    var comparing by remember { mutableStateOf(false) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    // set the theme's colors from a newly picked picture, once it has been processed
    var autoColors by remember { mutableStateOf(false) }
    // picture editing: the chosen source picture and how it's cut, blurred and darkened
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var position by remember { mutableStateOf(0.5f) }
    var blur by remember { mutableStateOf(0f) }
    var dim by remember { mutableStateOf(0.25f) }
    var preview by remember { mutableStateOf(if (existing != null) loadImage(ctx, existing) else null) }
    var colorDialog by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var fontDialog by remember { mutableStateOf(false) }

    // save the theme as a file anywhere (works even without apps to share to)
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream") /* keeps the .keyhaven-theme name as is */) { uri ->
        if (uri != null && existing != null) android.widget.Toast.makeText(ctx,
            if (ThemeFiles.saveTo(ctx, existing, uri)) R.string.theme_saved_file else R.string.theme_import_failed,
            android.widget.Toast.LENGTH_SHORT).show()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            source = ThemeImage.load(ctx, uri)
            if (source != null) { theme = theme.copy(bgType = KeyhavenTheme.BG_IMAGE); autoColors = true }
        }
    }
    LaunchedEffect(source, position, blur, dim) {
        val src = source ?: return@LaunchedEffect
        preview = withContext(Dispatchers.Default) { ThemeImage.process(src, position, blur, dim, outWidth = 540) }
        if (autoColors) { autoColors = false; preview?.let { theme = ThemeColorTools.fromPicture(theme, it) } }
    }

    fun save() {
        var t = theme
        val src = source
        if (t.bgType == KeyhavenTheme.BG_IMAGE && src != null) {
            val processed = ThemeImage.process(src, position, blur, dim)
            t = t.copy(imageFile = ThemeImage.save(ctx, processed, t.id), bg = ThemeImage.averageColor(processed))
        }
        if (t.bgType == KeyhavenTheme.BG_IMAGE && t.imageFile == null) t = t.copy(bgType = KeyhavenTheme.BG_SOLID)
        KeyhavenThemes.saveUserTheme(prefs, t)
        KeyhavenThemes.apply(ctx, t)
        onClickBack()
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        TopAppBar(
            title = { Text(stringResource(if (existing != null) R.string.theme_edit else R.string.theme_create)) },
            windowInsets = WindowInsets(0),
            navigationIcon = {
                IconButton(onClick = onClickBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                }
            },
            actions = {
                IconButton(onClick = ::undo, enabled = canUndo) {
                    Icon(painterResource(R.drawable.ic_kh_undo), stringResource(R.string.theme_undo))
                }
                // press and hold to see the original
                Box(Modifier.size(48.dp).pointerInput(Unit) {
                    detectTapGestures(onPress = { comparing = true; tryAwaitRelease(); comparing = false })
                }, contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_kh_compare), stringResource(R.string.theme_compare),
                        tint = if (comparing) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                }
                TextButton(onClick = ::save) { Text(stringResource(R.string.theme_save)) }
            },
        )
        // live preview stays on top while scrolling the controls; while typing, the real keyboard is the preview
        // the preview can be typed on: keys press, with the theme's effect, sound and font; letters show below it
        var previewText by remember { mutableStateOf("") }
        if (!WindowInsets.isImeVisible) Box {
            ThemePreview(if (comparing) original else theme, preview, Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                .aspectRatio(ThemeImage.ASPECT).clip(RoundedCornerShape(18.dp)), animate = true) { typed ->
                previewText = when (typed) {
                    PREVIEW_DELETE -> previewText.dropLast(1)
                    PREVIEW_ENTER -> ""
                    else -> (previewText + typed).takeLast(40)
                }
            }
            if (comparing) Text(stringResource(R.string.theme_original), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(start = 26.dp, top = 14.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
        }
        if (!WindowInsets.isImeVisible) {
            val font = remember(theme.font) {
                helium314.keyboard.keyhaven.feel.KeyFonts.typeface(ctx, theme.font ?: helium314.keyboard.keyhaven.feel.KeyFonts.selected(prefs))
                    ?.let { androidx.compose.ui.text.font.FontFamily(it) }
            }
            if (previewText.isEmpty()) Text(stringResource(R.string.theme_tap_preview), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
            // what was typed on the preview, in the theme's font
            else Text(previewText + "|", style = MaterialTheme.typography.bodyLarge, fontFamily = font, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.align(Alignment.CenterHorizontally))
        }

        // try it: while the editor is open, the real keyboard wears the edited theme, with its effect and sound
        var tryText by remember { mutableStateOf("") }
        OutlinedTextField(
            value = tryText, onValueChange = { tryText = it },
            placeholder = { Text(stringResource(R.string.theme_try_keyboard)) }, singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        // only while this screen is on screen: leaving with Home or switching apps puts the real theme back,
        // so other apps never get the unsaved one
        val current by androidx.compose.runtime.rememberUpdatedState(theme to preview)
        var onScreen by remember { mutableStateOf(false) }
        fun showLive() {
            val (t, p) = current
            KeyhavenThemes.livePreviewImage = if (t.bgType == KeyhavenTheme.BG_IMAGE) p else null
            KeyhavenThemes.livePreview = t
            KeyboardSwitcher.getInstance().reloadThemeInPlace()
        }
        androidx.lifecycle.compose.LifecycleStartEffect(Unit) {
            onScreen = true
            showLive()
            onStopOrDispose {
                onScreen = false
                KeyhavenThemes.livePreview = null
                KeyhavenThemes.livePreviewImage = null
                KeyboardSwitcher.getInstance().reloadThemeInPlace()
            }
        }
        LaunchedEffect(theme, preview) {
            kotlinx.coroutines.delay(250) // wait for the color picker or slider to settle
            if (onScreen) showLive()
        }

        // tabs keep each part short, with the preview always in view
        val tabs = listOf(R.string.theme_tab_quick, R.string.theme_background, R.string.theme_keys,
            R.string.theme_tab_text, R.string.theme_tab_motion)
        androidx.compose.material3.PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background) {
            tabs.forEachIndexed { i, res ->
                androidx.compose.material3.Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(res)) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Column(Modifier.verticalScroll(rememberScrollState())) {
          if (tab == 0) {
            OutlinedTextField(theme.name, { theme = theme.copy(name = it.take(40)) },
                label = { Text(stringResource(R.string.theme_name)) }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))

            // shuffle: random good-looking colors and shapes, one tap at a time (undo goes back)
            KeyhavenCard {
                Row(Modifier.fillMaxWidth().clickable { theme = ThemeColorTools.shuffle(theme) }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_kh_shuffle), null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(stringResource(R.string.theme_shuffle), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.theme_shuffle_detail), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // a full matching set from one color
            KeyhavenSectionLabel(stringResource(R.string.theme_match))
            Text(stringResource(R.string.theme_match_detail), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 28.dp, vertical = 2.dp))
            KeyhavenCard {
                var darkSet by remember { mutableStateOf(!ThemeColorTools.isLight(theme.bg)) }
                ChipRow(listOf("dark" to stringResource(R.string.home_dark_look), "light" to stringResource(R.string.home_light_look)),
                    if (darkSet) "dark" else "light") {
                    darkSet = it == "dark"
                    theme = ThemeColorTools.matchAccent(theme, theme.accent, darkSet)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MATCH_ACCENTS.forEach { c ->
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                            .border(if (c == theme.accent) 3.dp else 1.dp,
                                if (c == theme.accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { theme = ThemeColorTools.matchAccent(theme, c, darkSet) })
                    }
                }
            }

            // colors that suit the background picture
            if (theme.bgType == KeyhavenTheme.BG_IMAGE && preview != null) KeyhavenCard {
                Row(Modifier.fillMaxWidth().clickable { preview?.let { theme = ThemeColorTools.fromPicture(theme, it) } }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_settings_appearance), null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(stringResource(R.string.theme_from_picture), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.theme_from_picture_detail), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
          }
          if (tab == 1) {
            KeyhavenSectionLabel(stringResource(R.string.theme_background))
            KeyhavenCard {
                ChipRow(listOf(
                    KeyhavenTheme.BG_SOLID to stringResource(R.string.theme_bg_solid),
                    KeyhavenTheme.BG_GRADIENT to stringResource(R.string.theme_bg_gradient),
                    KeyhavenTheme.BG_IMAGE to stringResource(R.string.theme_bg_picture),
                ), theme.bgType) { type ->
                    if (type == KeyhavenTheme.BG_IMAGE && source == null && theme.imageFile == null) picker.launch("image/*")
                    else theme = theme.copy(bgType = type)
                }
                when (theme.bgType) {
                    KeyhavenTheme.BG_SOLID -> ColorRow(stringResource(R.string.theme_color_background), theme.bg) { colorDialog = "bg" to theme.bg }
                    KeyhavenTheme.BG_GRADIENT -> {
                        ColorRow(stringResource(R.string.theme_color_gradient_1), theme.bg) { colorDialog = "bg" to theme.bg }
                        ColorRow(stringResource(R.string.theme_color_gradient_2), theme.bg2) { colorDialog = "bg2" to theme.bg2 }
                        ChipRow(DIRECTIONS.map { it.first.toString() to it.second }, theme.gradientAngle.toString()) {
                            theme = theme.copy(gradientAngle = it.toInt())
                        }
                    }
                    KeyhavenTheme.BG_IMAGE -> {
                        OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Text(stringResource(R.string.theme_choose_picture))
                        }
                        if (source != null) {
                            SliderRow(stringResource(R.string.theme_picture_position), position) { position = it }
                            SliderRow(stringResource(R.string.theme_picture_blur), blur) { blur = it }
                            SliderRow(stringResource(R.string.theme_picture_darken), dim) { dim = it }
                        }
                    }
                }
            }

            // a picture: offer its colors right here too
            if (theme.bgType == KeyhavenTheme.BG_IMAGE && preview != null)
                TextButton(onClick = { preview?.let { theme = ThemeColorTools.fromPicture(theme, it) } },
                    modifier = Modifier.padding(horizontal = 16.dp)) { Text(stringResource(R.string.theme_from_picture)) }
          }
          if (tab == 2) {
            KeyhavenSectionLabel(stringResource(R.string.theme_keys))
            KeyhavenCard {
                ChipRow(listOf(
                    KeyhavenTheme.STYLE_FILLED to stringResource(R.string.theme_style_filled),
                    KeyhavenTheme.STYLE_OUTLINE to stringResource(R.string.theme_style_outline),
                    KeyhavenTheme.STYLE_GLOW to stringResource(R.string.theme_style_glow),
                ), theme.keyStyle) { theme = theme.copy(keyStyle = it) }
                // border design: how the key edges are drawn
                Text(stringResource(R.string.theme_border), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
                ChipRow(KeyhavenTheme.BORDERS.map { it.first to stringResource(it.second) }, theme.border ?: KeyhavenTheme.BORDER_SOLID) {
                    theme = theme.copy(border = it.takeIf { b -> b != KeyhavenTheme.BORDER_SOLID })
                }
                ColorRow(stringResource(R.string.theme_color_keys), theme.key) { colorDialog = "key" to theme.key }
                ColorRow(stringResource(R.string.theme_color_functional), theme.functional) { colorDialog = "functional" to theme.functional }
                val border = theme.border ?: KeyhavenTheme.BORDER_SOLID
                val hasLine = border != KeyhavenTheme.BORDER_NONE &&
                    (theme.keyStyle != KeyhavenTheme.STYLE_FILLED || KeyhavenTheme.borderNeedsLine(border))
                if (hasLine || border == KeyhavenTheme.BORDER_PUDDING)
                    ColorRow(stringResource(R.string.theme_color_outline), theme.outline) { colorDialog = "line" to theme.outline }
                if (hasLine)
                    SliderRow(stringResource(R.string.theme_border_width), (theme.borderWidth - 0.5f) / 5.5f) {
                        theme = theme.copy(borderWidth = 0.5f + it * 5.5f)
                    }
                if (theme.keyStyle == KeyhavenTheme.STYLE_GLOW || theme.keyStyle == KeyhavenTheme.STYLE_RAINBOW)
                    SliderRow(stringResource(R.string.theme_glow_strength), theme.glowStrength / 3f) { theme = theme.copy(glowStrength = it * 3f) }
                SliderRow(stringResource(R.string.theme_key_opacity), theme.keyAlpha / 255f) { theme = theme.copy(keyAlpha = (it * 255).toInt()) }
                if (border != KeyhavenTheme.BORDER_CIRCLE)
                    SliderRow(stringResource(R.string.theme_key_roundness), theme.radiusDp / 24f) { theme = theme.copy(radiusDp = it * 24f) }
                // spacing: 0 = keys touching, middle = normal, right = roomy
                SliderRow(stringResource(R.string.theme_gap_x), theme.gapX / 3f) { theme = theme.copy(gapX = it * 3f) }
                SliderRow(stringResource(R.string.theme_gap_y), theme.gapY / 3f) { theme = theme.copy(gapY = it * 3f) }
            }

          }
          if (tab == 3) {
            KeyhavenSectionLabel(stringResource(R.string.theme_text_and_accent))
            KeyhavenCard {
                ColorRow(stringResource(R.string.theme_color_text), theme.text) { colorDialog = "text" to theme.text }
                ColorRow(stringResource(R.string.theme_color_hint), theme.hint ?: KeyhavenThemes.withAlpha(theme.text, 0x99)) {
                    colorDialog = "hint" to (theme.hint ?: KeyhavenThemes.withAlpha(theme.text, 0x99))
                }
                SwitchRow(stringResource(R.string.theme_bold_letters), theme.boldLetters) { theme = theme.copy(boldLetters = it) }
                // key font that comes with this theme
                val fontName = theme.font?.let { id -> if (id == helium314.keyboard.keyhaven.feel.KeyFonts.DEFAULT)
                    stringResource(R.string.font_default) else helium314.keyboard.keyhaven.feel.KeyFonts.byId(id)?.name }
                    ?: stringResource(R.string.font_keep)
                Row(Modifier.fillMaxWidth().clickable { fontDialog = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.font_title), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(fontName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                ColorRow(stringResource(R.string.theme_color_accent), theme.accent) { colorDialog = "accent" to theme.accent }
            }

          }
          if (tab == 4) {
            KeyhavenSectionLabel(stringResource(R.string.theme_animation))
            Text(stringResource(R.string.theme_animation_detail), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 28.dp, vertical = 2.dp))
            KeyhavenCard {
                ChipRow(ThemeAnimation.KINDS.map { it.first to stringResource(it.second) }, theme.animation ?: ThemeAnimation.NONE) {
                    theme = theme.copy(animation = it.takeIf { k -> k != ThemeAnimation.NONE })
                }
            }

            KeyhavenSectionLabel(stringResource(R.string.theme_feel))
            KeyhavenCard {
                ChipRow(listOf("" to stringResource(R.string.theme_feel_keep)) +
                    KeyEffects.STYLES.map { it.id to stringResource(it.nameRes) }, theme.effect ?: "") {
                    theme = theme.copy(effect = it.ifEmpty { null })
                }
                ChipRow(listOf("" to stringResource(R.string.theme_feel_keep)) +
                    SoundPacks.PACKS.map { it.id to stringResource(it.nameRes) }, theme.sound ?: "") {
                    theme = theme.copy(sound = it.ifEmpty { null })
                    if (it.isNotEmpty()) SoundPacks.preview(ctx, it)
                }
            }
          }

            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = ::save) { Text(stringResource(R.string.theme_save_and_use)) }
                if (existing != null) OutlinedButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.theme_delete)) }
            }
            // share with friends: through an app, or as a file
            if (existing != null) Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { ThemeFiles.share(ctx, existing) }) { Text(stringResource(R.string.theme_share)) }
                OutlinedButton(onClick = { saver.launch(ThemeFiles.fileName(existing)) }) { Text(stringResource(R.string.theme_save_file)) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    colorDialog?.let { (which, initial) ->
        ColorPickerDialog(
            onDismissRequest = { colorDialog = null },
            initialColor = initial,
            title = stringResource(R.string.theme_pick_color),
            showDefault = true,
            onDefault = {
                theme = when (which) {
                    "bg" -> theme.copy(bg = original.bg)
                    "bg2" -> theme.copy(bg2 = original.bg2)
                    "key" -> theme.copy(key = original.key)
                    "functional" -> theme.copy(functional = original.functional)
                    "line" -> theme.copy(lineColor = original.lineColor)
                    "text" -> theme.copy(text = original.text)
                    "hint" -> theme.copy(hint = original.hint)
                    else -> theme.copy(accent = original.accent)
                }
                colorDialog = null
            },
            themeColors = listOfNotNull(theme.bg, theme.bg2, theme.key or 0xFF000000.toInt(), theme.functional or 0xFF000000.toInt(),
                theme.accent, theme.text, theme.lineColor, theme.hint),
            presets = POPULAR_COLORS,
            onConfirmed = { c ->
                theme = when (which) {
                    "bg" -> theme.copy(bg = c)
                    "bg2" -> theme.copy(bg2 = c)
                    "key" -> theme.copy(key = c)
                    "functional" -> theme.copy(functional = c)
                    "line" -> theme.copy(lineColor = c)
                    "text" -> theme.copy(text = c)
                    "hint" -> theme.copy(hint = c)
                    else -> theme.copy(accent = c)
                }
                colorDialog = null
            },
        )
    }
    if (fontDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { fontDialog = false },
            confirmButton = { TextButton(onClick = { fontDialog = false }) { Text(stringResource(android.R.string.ok)) } },
            title = { Text(stringResource(R.string.font_title)) },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    FontChoices(theme.font ?: "", includeOwnFile = false, hasOwnFile = false,
                        keepLabel = stringResource(R.string.font_keep)) { id -> theme = theme.copy(font = id.ifEmpty { null }) }
                }
            },
        )
    }
    if (confirmDelete && existing != null) {
        ConfirmationDialog(
            onDismissRequest = { confirmDelete = false },
            onConfirmed = { KeyhavenThemes.deleteUserTheme(ctx, existing); onClickBack() },
            content = { Text(stringResource(R.string.theme_delete_confirm, existing.name)) },
        )
    }
}

@Composable
private fun ChipRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) -> FilterChip(selected = id == selected, onClick = { onSelect(id) }, label = { Text(label) }) }
    }
}

@Composable
private fun ColorRow(title: String, color: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Box(Modifier.size(28.dp).clip(CircleShape).background(checker()).background(Color(color))
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
    }
}

/** light grey behind color swatches so see-through colors are visible */
@Composable
private fun checker() = MaterialTheme.colorScheme.surfaceVariant

@Composable
private fun SliderRow(title: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 18.dp, vertical = 2.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Slider(value = value.coerceIn(0f, 1f), onValueChange = onChange)
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange)
    }
}
