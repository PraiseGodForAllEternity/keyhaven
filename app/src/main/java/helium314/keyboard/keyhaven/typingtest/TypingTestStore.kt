// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.typingtest

import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import helium314.keyboard.latin.utils.Log
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Stores typing test results in the app's private storage. Nothing here ever leaves the phone
 * unless you share the CSV yourself.
 */
object TypingTestStore {
    private const val TAG = "TypingTestStore"
    private const val FILE_NAME = "typing_test_results.json"
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(TrialResult.serializer())

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun load(context: Context): List<TrialResult> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return try {
            json.decodeFromString(listSerializer, f.readText())
        } catch (e: Exception) {
            Log.w(TAG, "could not read typing test results", e)
            emptyList()
        }
    }

    @Synchronized
    fun add(context: Context, result: TrialResult) {
        val all = load(context) + result
        file(context).writeText(json.encodeToString(listSerializer, all))
    }

    @Synchronized
    fun clear(context: Context) {
        file(context).delete()
    }

    /**
     * Name of the keyboard currently selected on the phone, for example "Gboard".
     * Only looks at keyboards you have turned on; reads no other data.
     */
    fun currentKeyboardName(context: Context): String {
        val id = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?: return "Unknown keyboard"
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager // class overload needs API 23
        val info = imm?.enabledInputMethodList?.firstOrNull { it.id == id }
        val label = info?.loadLabel(context.packageManager)?.toString()
        return label?.takeIf { it.isNotBlank() } ?: id.substringBefore('/')
    }
}
