// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.getCodeForToolbarKey
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsActivity2
import helium314.keyboard.settings.SettingsDestination

/**
 * Gboard-style tools menu: the grid button opens a panel over the keyboard with wide rounded tiles,
 * two per row and six per page (swipe for more). The grid button turns into an X to close it, and the
 * pencil button opens the toolbar settings to choose which tiles appear.
 * Tiles are the enabled toolbar keys; Settings and Code mode are always there.
 */
object ToolsPanel {
    private const val COLUMNS = 2
    private const val ROWS = 3
    private const val PER_PAGE = COLUMNS * ROWS

    /** tiles that open a screen or panel get a ">" like in Gboard */
    private val OPENS_SOMETHING = setOf(ToolbarKey.SETTINGS, ToolbarKey.CLIPBOARD, ToolbarKey.GIF, ToolbarKey.EMOJI,
        ToolbarKey.SNIPPETS, ToolbarKey.NUMPAD)

    private var popup: PopupWindow? = null
    private var lastPage = 0

    /** told when the panel opens or closes (the strip shows an X while it's open) */
    var onShownChanged: ((Boolean) -> Unit)? = null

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
        // the keyboard view reserves room for the navigation bar at the bottom; keep the panel above it
        val height = anchor.height - anchor.paddingBottom
        val content = buildContent(anchor.context, context, height, onCode)
        popup = PopupWindow(content, anchor.width, height, false).apply {
            isClippingEnabled = false
            isOutsideTouchable = false
            setOnDismissListener { popup = null; onShownChanged?.invoke(false) }
            // cover exactly the keys, leaving the strip (with its X) visible above
            val loc = IntArray(2)
            anchor.getLocationInWindow(loc)
            showAtLocation(anchor, Gravity.NO_GRAVITY, loc[0], loc[1])
        }
        onShownChanged?.invoke(true)
    }

    private fun tiles(context: Context): List<ToolbarKey> {
        val enabled = getEnabledToolbarKeys(context.prefs()).filter { it != ToolbarKey.CLOSE_HISTORY }
        // while Code mode is on, Snippets comes right after it
        val code = if (CodeMode.isOn(context.prefs())) listOf(ToolbarKey.CODE, ToolbarKey.SNIPPETS) else listOf(ToolbarKey.CODE)
        return (listOf(ToolbarKey.SETTINGS) + code + listOf(ToolbarKey.SOUND) + enabled).distinct()
    }

    private fun isActive(key: ToolbarKey, context: Context): Boolean {
        val sv = Settings.getValues() ?: return false
        return when (key) {
            ToolbarKey.CODE -> CodeMode.isOn(context.prefs())
            ToolbarKey.SOUND -> context.prefs().getBoolean(Settings.PREF_SOUND_ON, Defaults.PREF_SOUND_ON)
            ToolbarKey.INCOGNITO -> context.prefs().getBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, Defaults.PREF_ALWAYS_INCOGNITO_MODE)
            ToolbarKey.ONE_HANDED -> sv.mOneHandedModeEnabled
            ToolbarKey.SPLIT -> sv.mIsSplitKeyboardEnabled
            ToolbarKey.AUTOCORRECT -> sv.mAutoCorrectionEnabledPerUserSettings
            else -> false
        }
    }

    private fun buildContent(context: Context, ime: Context, panelHeight: Int, onCode: (Int) -> Unit): View {
        val colors = Settings.getValues().mColors
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val pages = tiles(context).chunked(PER_PAGE)
        val barHeight = dp(48)
        val pad = dp(10)
        // fixed-size tiles like Gboard, even when the keyboard is taller (Code mode)
        val tileHeight = ((panelHeight - barHeight - pad) / ROWS - pad).coerceIn(dp(44), dp(60))
        val textColor = colors.get(ColorType.KEY_TEXT)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colors.get(ColorType.MAIN_BACKGROUND))
        }
        val pager = ViewPager2(context).apply {
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun getItemCount() = pages.size
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val frame = FrameLayout(parent.context).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    }
                    return object : RecyclerView.ViewHolder(frame) {}
                }
                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    val frame = holder.itemView as FrameLayout
                    frame.removeAllViews()
                    frame.addView(page(context, pages[position], tileHeight, pad, onCode))
                }
            }
        }
        root.addView(pager, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // bottom bar: page dots in the middle, pencil (choose tiles) on the right
        val bar = FrameLayout(context)
        val dots = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun updateDots(selected: Int) {
            dots.removeAllViews()
            if (pages.size < 2) return
            repeat(pages.size) { i ->
                dots.addView(View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(textColor)
                    }
                    alpha = if (i == selected) 1f else 0.35f
                }, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginStart = dp(4); marginEnd = dp(4) })
            }
        }
        bar.addView(dots, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
        // when there's no suggestion strip (Code mode), the panel needs its own X to close it
        if (Settings.getValues().mToolbarMode == ToolbarMode.HIDDEN) {
            val close = KeyboardIconsSet.instance.getNewDrawable(ToolbarKey.CLOSE_HISTORY.name, context)?.mutate()
                ?.also { DrawableCompat.setTint(it, textColor) }
            bar.addView(ImageView(context).apply {
                setImageDrawable(close)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(8), dp(6), dp(8), dp(6))
                contentDescription = context.getString(android.R.string.cancel)
                setOnClickListener { feedback(this); dismiss() }
            }, FrameLayout.LayoutParams(dp(56), dp(40), Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = dp(8) })
        }
        val pencil = ContextCompat.getDrawable(context, R.drawable.ic_edit)?.mutate()?.also { DrawableCompat.setTint(it, textColor) }
        bar.addView(ImageView(context).apply {
            setImageDrawable(pencil)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = 20 * density
                setStroke(dp(1), textColor)
                setColor(Color.TRANSPARENT)
            }
            contentDescription = context.getString(R.string.toolbar_keys)
            setOnClickListener { feedback(this); dismiss(); openToolbarSettings(ime) }
        }, FrameLayout.LayoutParams(dp(64), dp(34), Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = dp(14) })
        root.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barHeight))

        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) { lastPage = position; updateDots(position) }
        })
        pager.setCurrentItem(lastPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0)), false)
        updateDots(pager.currentItem)
        dots.post { updateDots(pager.currentItem) }
        return root
    }

    private fun page(context: Context, keys: List<ToolbarKey>, tileHeight: Int, pad: Int, onCode: (Int) -> Unit): View {
        val grid = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setPadding(pad, pad, pad, 0)
        }
        keys.chunked(COLUMNS).forEach { rowKeys ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            rowKeys.forEach { key -> row.addView(tile(context, key, tileHeight, onCode), tileParams(tileHeight, pad)) }
            // keep tile widths equal in the last row
            repeat(COLUMNS - rowKeys.size) { row.addView(View(context), tileParams(tileHeight, pad)) }
            grid.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = pad })
        }
        return grid
    }

    private fun tileParams(height: Int, pad: Int) =
        LinearLayout.LayoutParams(0, height, 1f).apply { marginStart = pad / 2; marginEnd = pad / 2 }

    private fun tile(context: Context, key: ToolbarKey, height: Int, onCode: (Int) -> Unit): View {
        val colors = Settings.getValues().mColors
        val active = isActive(key, context)
        // on the accent-colored active tile, use black or white, whichever reads better (some themes' icon color matches the accent)
        val fg = if (active) {
            if (androidx.core.graphics.ColorUtils.calculateLuminance(colors.get(ColorType.ACTION_KEY_BACKGROUND)) > 0.4)
                android.graphics.Color.BLACK else android.graphics.Color.WHITE
        } else colors.get(ColorType.KEY_TEXT)
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val label = key.name.lowercase().getStringResourceOrName("", context)
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(14), 0)
            background = GradientDrawable().apply {
                cornerRadius = height / 2f // pill, like Gboard
                setColor(if (active) colors.get(ColorType.ACTION_KEY_BACKGROUND) else colors.get(ColorType.KEY_BACKGROUND))
            }
            val icon = KeyboardIconsSet.instance.getNewDrawable(key.name, context)?.mutate()
            if (icon != null) {
                DrawableCompat.setTint(icon, fg)
                addView(ImageView(context).apply { setImageDrawable(icon) }, LinearLayout.LayoutParams(dp(26), dp(26)))
            }
            addView(TextView(context).apply {
                text = label
                setTextColor(fg)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(14), 0, dp(6), 0)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (key in OPENS_SOMETHING) {
                val chevron = ContextCompat.getDrawable(context, R.drawable.ic_arrow_right)?.mutate()
                if (chevron != null) {
                    DrawableCompat.setTint(chevron, fg)
                    addView(ImageView(context).apply { setImageDrawable(chevron) }, LinearLayout.LayoutParams(dp(20), dp(20)))
                }
            }
            contentDescription = label
            isClickable = true
            setOnClickListener {
                feedback(this)
                dismiss()
                onCode(getCodeForToolbarKey(key))
            }
        }
    }

    private fun feedback(view: View) =
        AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, view, HapticEvent.KEY_PRESS)

    /** Opens Keyhaven settings on the toolbar screen, where the tiles are chosen and ordered. */
    private fun openToolbarSettings(ime: Context) {
        (ime as? LatinIME)?.requestHideSelf(0)
        ime.startActivity(Intent(ime, SettingsActivity2::class.java)
            .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsDestination.Toolbar)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }
}
