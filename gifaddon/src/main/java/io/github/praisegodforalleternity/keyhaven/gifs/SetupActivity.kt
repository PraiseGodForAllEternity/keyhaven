// SPDX-License-Identifier: GPL-3.0-only
package io.github.praisegodforalleternity.keyhaven.gifs

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread

/** Setup screen: optional own KLIPY key (hidden by default), content filter, connection test. */
class SetupActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(16)
        val hasBuiltIn = AddonPrefs.builtInKey != null
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        fun text(res: Int, sizeSp: Float = 15f) = TextView(this).apply {
            setText(res)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setPadding(0, dp(6), 0, dp(6))
        }

        column.addView(text(R.string.setup_title, 22f))
        column.addView(text(R.string.setup_intro))
        if (hasBuiltIn) column.addView(text(R.string.setup_built_in))
        column.addView(text(if (hasBuiltIn) R.string.setup_key_label_optional else R.string.setup_key_label, 17f))

        // The key is hidden like a password; the eye button shows it. The built-in key is never shown.
        val keyField = EditText(this).apply {
            // password type: keyboards (including Keyhaven) don't learn from or suggest in it
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine()
            setText(AddonPrefs.userKey(this@SetupActivity).orEmpty())
            if (hasBuiltIn) setHint(R.string.setup_key_hint_optional)
        }
        var visible = false
        val eye = Button(this).apply {
            setText(R.string.setup_show_key)
            setOnClickListener {
                visible = !visible
                keyField.transformationMethod = if (visible) null else PasswordTransformationMethod.getInstance()
                keyField.setSelection(keyField.text.length)
                setText(if (visible) R.string.setup_hide_key else R.string.setup_show_key)
            }
        }
        val keyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(keyField, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(eye, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        column.addView(keyRow, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        column.addView(text(R.string.setup_key_help, 13f))
        column.addView(Button(this).apply {
            setText(R.string.setup_open_klipy)
            setOnClickListener {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://klipy.com/developers"))) }
            }
        })

        column.addView(text(R.string.setup_filter_label, 17f))
        val labels = listOf(R.string.setup_filter_off, R.string.setup_filter_low, R.string.setup_filter_medium, R.string.setup_filter_high)
        val group = RadioGroup(this)
        val current = AddonPrefs.contentFilter(this)
        AddonPrefs.FILTERS.forEachIndexed { i, f ->
            group.addView(RadioButton(this).apply {
                id = 1000 + i
                setText(labels[i])
                isChecked = f == current
            })
        }
        column.addView(group)

        // result of "Save and test"; empty until then (the privacy note is shown below it once)
        status = text(R.string.setup_privacy, 14f).apply { text = "" }
        column.addView(Button(this).apply {
            setText(R.string.setup_save)
            setOnClickListener {
                val typed = keyField.text.toString().trim()
                if (typed.isEmpty() && !hasBuiltIn) { status.setText(R.string.setup_no_key); return@setOnClickListener }
                val filter = AddonPrefs.FILTERS.getOrElse(group.checkedRadioButtonId - 1000) { "medium" }
                AddonPrefs.save(this@SetupActivity, typed, filter)
                test(AddonPrefs.apiKey(this@SetupActivity) ?: return@setOnClickListener, filter)
            }
        })
        column.addView(status)
        column.addView(text(R.string.setup_privacy, 13f))

        // The screen has its own title, so no action bar. On Android 15+ apps draw behind the system bars,
        // so pad the content to keep it clear of the status and navigation bars.
        actionBar?.hide()
        // dark status bar icons on the light background (light mode only)
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (!night && Build.VERSION.SDK_INT >= 23) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            clipToPadding = false
            addView(column)
        })
    }

    private fun test(key: String, filter: String) {
        status.setText(R.string.setup_testing)
        val main = Handler(Looper.getMainLooper())
        thread {
            val error = try {
                KlipyClient(key, filter).trending(1)
                null
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            }
            main.post {
                if (error == null) status.setText(R.string.setup_ok)
                else status.text = getString(R.string.setup_error, error)
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
