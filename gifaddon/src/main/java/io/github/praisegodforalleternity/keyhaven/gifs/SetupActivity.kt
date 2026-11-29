// SPDX-License-Identifier: GPL-3.0-only
package io.github.praisegodforalleternity.keyhaven.gifs

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread

/** Setup screen: enter the KLIPY key, pick a content filter, test the connection. */
class SetupActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(16)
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
        column.addView(text(R.string.setup_key_label, 17f))
        val keyField = EditText(this).apply {
            // visible-password type: keyboards (including Keyhaven) don't learn from or suggest in it
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            setSingleLine()
            setText(AddonPrefs.apiKey(this@SetupActivity).orEmpty())
        }
        column.addView(keyField, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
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

        status = text(R.string.setup_privacy, 14f)
        column.addView(Button(this).apply {
            setText(R.string.setup_save)
            setOnClickListener {
                val key = keyField.text.toString().trim()
                if (key.isEmpty()) { status.setText(R.string.setup_no_key); return@setOnClickListener }
                val filter = AddonPrefs.FILTERS.getOrElse(group.checkedRadioButtonId - 1000) { "medium" }
                AddonPrefs.save(this@SetupActivity, key, filter)
                test(key, filter)
            }
        })
        column.addView(status)
        column.addView(text(R.string.setup_privacy, 13f))

        setContentView(ScrollView(this).apply { addView(column) })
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
