// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.drawable.DrawableCompat
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.getCodeForToolbarKey
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs

/**
 * Gboard-style tools menu: the grid button opens a panel of big tiles over the keyboard
 * (Settings, Code mode, Clipboard, GIFs, ...). Tiles are the enabled toolbar keys, so the Toolbar
 * settings decide what appears; Settings and Code mode are always there.
 */
object ToolsPanel {
    private var popup: PopupWindow? = null

    val isShowing get() = popup?.isShowing == true

    fun dismiss() {
        popup?.dismiss()
        popup = null
    }

    /** Opens the panel over the keyboard, or closes it if it's open. [onCode] runs the tile's action. */
    fun toggle(context: Context, onCode: (Int) -> Unit) {
        if (isShowing) { dismiss(); return }
        SnippetPanel.dismiss()
        val anchor = KeyboardSwitcher.getInstance().visibleKeyboardView ?: return
        if (anchor.width == 0 || anchor.height == 0 || anchor.windowToken == null) return
        val content = buildContent(anchor.context, anchor.height, onCode)
        popup = PopupWindow(content, anchor.width, anchor.height, false).apply {
            isClippingEnabled = false
            isOutsideTouchable = false
            setOnDismissListener { popup = null }
            // cover the keyboard exactly
            showAsDropDown(anchor, 0, -anchor.height, Gravity.NO_GRAVITY)
        }
    }

    private fun tiles(context: Context): List<ToolbarKey> {
        val enabled = getEnabledToolbarKeys(context.prefs()).filter { it != ToolbarKey.CLOSE_HISTORY }
        // Settings and Code mode always first, then the rest in the user's toolbar order
        // while Code mode is on, Snippets comes right after it
        val code = if (CodeMode.isOn(context.prefs())) listOf(ToolbarKey.CODE, ToolbarKey.SNIPPETS) else listOf(ToolbarKey.CODE)
        return (listOf(ToolbarKey.SETTINGS) + code + enabled).distinct()
    }

    private fun isActive(key: ToolbarKey, context: Context): Boolean {
        val sv = Settings.getValues() ?: return false
        return when (key) {
            ToolbarKey.CODE -> CodeMode.isOn(context.prefs())
            ToolbarKey.INCOGNITO -> context.prefs().getBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, Defaults.PREF_ALWAYS_INCOGNITO_MODE)
            ToolbarKey.ONE_HANDED -> sv.mOneHandedModeEnabled
            ToolbarKey.SPLIT -> sv.mIsSplitKeyboardEnabled
            ToolbarKey.AUTOCORRECT -> sv.mAutoCorrectionEnabledPerUserSettings
            else -> false
        }
    }

    private fun buildContent(context: Context, panelHeight: Int, onCode: (Int) -> Unit): View {
        val colors = Settings.getValues().mColors
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val columns = 4
        val keys = tiles(context)
        val rows = (keys.size + columns - 1) / columns
        val pad = dp(8)
        // tiles fill the keyboard height for up to 3 rows; more rows scroll
        val tileHeight = ((panelHeight - 2 * pad) / maxOf(3, minOf(rows, 3)) - pad).coerceAtLeast(dp(56))

        val grid = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, 0)
        }
        keys.chunked(columns).forEach { rowKeys ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            rowKeys.forEach { key -> row.addView(tile(context, key, onCode), tileParams(tileHeight, pad)) }
            // keep tile widths equal in the last row
            repeat(columns - rowKeys.size) { row.addView(View(context), tileParams(tileHeight, pad)) }
            grid.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = pad })
        }
        return ScrollView(context).apply {
            setBackgroundColor(colors.get(ColorType.MAIN_BACKGROUND))
            addView(grid)
        }
    }

    private fun tileParams(height: Int, pad: Int) =
        LinearLayout.LayoutParams(0, height, 1f).apply { marginStart = pad / 2; marginEnd = pad / 2 }

    private fun tile(context: Context, key: ToolbarKey, onCode: (Int) -> Unit): View {
        val colors = Settings.getValues().mColors
        val active = isActive(key, context)
        val fg = if (active) colors.get(ColorType.ACTION_KEY_ICON) else colors.get(ColorType.KEY_TEXT)
        val density = context.resources.displayMetrics.density
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 16 * density
                setColor(if (active) colors.get(ColorType.ACTION_KEY_BACKGROUND) else colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND))
            }
            val icon = KeyboardIconsSet.instance.getNewDrawable(key.name, context)?.mutate()
            if (icon != null) {
                DrawableCompat.setTint(icon, fg)
                addView(ImageView(context).apply { setImageDrawable(icon) },
                    LinearLayout.LayoutParams((26 * density).toInt(), (26 * density).toInt()))
            }
            val label = key.name.lowercase().getStringResourceOrName("", context)
            addView(TextView(context).apply {
                text = label
                setTextColor(fg)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, (4 * density).toInt(), 0, 0)
            })
            contentDescription = label
            isClickable = true
            setOnClickListener {
                AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_PRESS)
                dismiss()
                onCode(getCodeForToolbarKey(key))
            }
        }
    }
}
