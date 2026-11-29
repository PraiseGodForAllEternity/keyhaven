// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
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
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsActivity2
import helium314.keyboard.settings.SettingsDestination

/**
 * Snippet panel for Code mode: covers the keyboard with language tabs and snippet tiles.
 * Tapping a tile inserts the snippet and closes the panel.
 */
object SnippetPanel {
    fun interface Inserter { fun insert(snippet: String) }

    private var popup: PopupWindow? = null

    val isShowing get() = popup?.isShowing == true

    fun dismiss() {
        popup?.dismiss()
        popup = null
    }

    fun toggle(context: Context, inserter: Inserter) {
        if (isShowing) { dismiss(); return }
        ToolsPanel.dismiss()
        val anchor = KeyboardSwitcher.getInstance().visibleKeyboardView ?: return
        if (anchor.width == 0 || anchor.height == 0 || anchor.windowToken == null) return
        val holder = LinearLayout(anchor.context)
        popup = PopupWindow(holder, anchor.width, anchor.height, false).apply {
            isClippingEnabled = false
            isOutsideTouchable = false
            setOnDismissListener { popup = null }
            showAsDropDown(anchor, 0, -anchor.height, Gravity.NO_GRAVITY)
        }
        fill(holder, context, inserter)
    }

    private fun fill(holder: LinearLayout, ime: Context, inserter: Inserter) {
        val context = holder.context
        val colors = Settings.getValues().mColors
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val prefs = context.prefs()
        val language = CodeSnippets.selectedLanguage(prefs)
        val snippets = CodeSnippets.load(prefs)[language].orEmpty()
        val keyText = colors.get(ColorType.KEY_TEXT)

        holder.removeAllViews()
        holder.orientation = LinearLayout.VERTICAL
        holder.setBackgroundColor(colors.get(ColorType.MAIN_BACKGROUND))

        // header: language tabs, edit, close
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(2))
        }
        val tabs = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        CodeSnippets.LANGUAGES.forEach { lang ->
            val selected = lang.id == language
            tabs.addView(TextView(context).apply {
                text = lang.label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(if (selected) colors.get(ColorType.ACTION_KEY_ICON) else keyText)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = 20 * density
                    setColor(if (selected) colors.get(ColorType.ACTION_KEY_BACKGROUND) else colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND))
                }
                setOnClickListener {
                    feedback(this)
                    CodeSnippets.selectLanguage(prefs, lang.id)
                    fill(holder, ime, inserter)
                }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) })
        }
        header.addView(HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabs)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(TextView(context).apply {
            setText(R.string.code_snippets_edit_button)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(keyText)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { feedback(this); dismiss(); openSettings(ime) }
        })
        val closeIcon = KeyboardIconsSet.instance.getNewDrawable(ToolbarKey.CLOSE_HISTORY.name, context)?.mutate()
        header.addView(ImageView(context).apply {
            closeIcon?.let { DrawableCompat.setTint(it, keyText); setImageDrawable(it) }
            contentDescription = context.getString(android.R.string.cancel)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { feedback(this); dismiss() }
        }, LinearLayout.LayoutParams(dp(44), dp(40)))
        holder.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // snippet tiles, 2 per row
        val grid = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(6))
        }
        if (snippets.isEmpty()) {
            grid.addView(TextView(context).apply {
                setText(R.string.code_snippets_empty)
                setTextColor(keyText)
                setPadding(dp(12), dp(16), dp(12), dp(16))
            })
        }
        snippets.chunked(2).forEach { pair ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { snippet -> row.addView(tile(context, snippet, inserter), tileParams(dp(48), dp(6))) }
            if (pair.size == 1) row.addView(View(context), tileParams(dp(48), dp(6)))
            grid.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(6) })
        }
        holder.addView(ScrollView(context).apply { addView(grid) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    private fun tileParams(height: Int, pad: Int) =
        LinearLayout.LayoutParams(0, height, 1f).apply { marginStart = pad / 2; marginEnd = pad / 2 }

    private fun tile(context: Context, snippet: String, inserter: Inserter): View {
        val colors = Settings.getValues().mColors
        val density = context.resources.displayMetrics.density
        return TextView(context).apply {
            text = CodeSnippets.preview(snippet)
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(colors.get(ColorType.KEY_TEXT))
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
            background = GradientDrawable().apply {
                cornerRadius = 12 * density
                setColor(colors.get(ColorType.KEY_BACKGROUND))
            }
            contentDescription = text
            setOnClickListener {
                feedback(this)
                dismiss()
                inserter.insert(snippet)
            }
        }
    }

    private fun feedback(view: View) =
        AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, view, HapticEvent.KEY_PRESS)

    /** Opens Keyhaven settings on the Code mode screen. */
    private fun openSettings(ime: Context) {
        (ime as? LatinIME)?.requestHideSelf(0)
        ime.startActivity(Intent(ime, SettingsActivity2::class.java)
            .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsDestination.CodeMode)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }
}
