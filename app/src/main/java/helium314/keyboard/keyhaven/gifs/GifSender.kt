// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.gifs

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Log
import java.io.File

/**
 * Receives the GIF picked in [GifPickerActivity] and puts it into the app the user was typing in,
 * the same way Gboard does (Android's "commit content" for keyboards). If that app doesn't take
 * GIFs from keyboards, the GIF's link is copied instead.
 */
class GifSender(private val latinIME: LatinIME) : BroadcastReceiver() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_GIF_SELECTED) return
        val path = intent.getStringExtra(EXTRA_PATH) ?: return
        val file = File(path)
        // only files we wrote ourselves
        if (file.parentFile?.canonicalPath != GifAddonClient.sentDir(context).canonicalPath || !file.exists()) return
        tryCommit(file, intent.getStringExtra(EXTRA_URL), attempt = 0)
    }

    /** Waits until the keyboard is connected to the original app again (the picker has closed). */
    private fun tryCommit(file: File, url: String?, attempt: Int) {
        val editorInfo = latinIME.currentInputEditorInfo
        val connection = latinIME.currentInputConnection
        val ready = editorInfo != null && connection != null && editorInfo.packageName != latinIME.packageName
        if (!ready) {
            if (attempt < MAX_ATTEMPTS) handler.postDelayed({ tryCommit(file, url, attempt + 1) }, RETRY_MS)
            else Log.w(TAG, "no target app to send the GIF to")
            return
        }
        val acceptsGif = EditorInfoCompat.getContentMimeTypes(editorInfo).any { ClipDescription.compareMimeTypes("image/gif", it) }
        var sent = false
        if (acceptsGif) {
            try {
                val uri = FileProvider.getUriForFile(latinIME, latinIME.getString(R.string.clipboard_provider_authority), file)
                val info = InputContentInfoCompat(uri, ClipDescription("GIF", arrayOf("image/gif")), url?.let(Uri::parse))
                sent = InputConnectionCompat.commitContent(connection, editorInfo, info,
                    InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
            } catch (e: Exception) {
                Log.w(TAG, "commitContent failed", e)
            }
        }
        if (!sent && url != null) {
            val clipboard = latinIME.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("GIF", url))
            Toast.makeText(latinIME, R.string.gif_link_copied, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val TAG = "KeyhavenGifSender"
        const val ACTION_GIF_SELECTED = "helium314.keyboard.keyhaven.GIF_SELECTED"
        private const val EXTRA_PATH = "path"
        private const val EXTRA_URL = "url"
        private const val MAX_ATTEMPTS = 20
        private const val RETRY_MS = 100L

        fun resultIntent(context: Context, file: File, url: String?): Intent =
            Intent(ACTION_GIF_SELECTED).setPackage(context.packageName)
                .putExtra(EXTRA_PATH, file.absolutePath)
                .putExtra(EXTRA_URL, url)
    }
}
