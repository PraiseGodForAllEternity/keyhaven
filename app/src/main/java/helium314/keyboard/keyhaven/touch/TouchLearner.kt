// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.touch

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

/**
 * Connects the [TouchModel] to the keyboard: learns from committed words and stores the model.
 *
 * A committed word's taps are held back until the next word is committed, so an autocorrection you
 * undo with backspace is never learned.
 */
object TouchLearner {
    private const val TAG = "KeyhavenTouchLearner"
    private const val FILE_NAME = "keyhaven_touch_model.json"
    const val PREF_LEARN_TOUCH = "keyhaven_learn_touch"
    const val DEFAULT_LEARN_TOUCH = true
    /** Publish (and save) after this many learned words. */
    private const val WORDS_PER_PUBLISH = 20

    val model = TouchModel()

    private class Sample(val modelKey: String, val code: Int, val dx: Float, val dy: Float)

    private var pending: List<Sample>? = null
    private var wordsSincePublish = 0
    private var loaded = false
    private var dirty = false
    private val io = Executors.newSingleThreadExecutor()
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), MapSerializer(Int.serializer(), TouchModel.KeyStats.serializer()))

    /** Identifies one keyboard geometry: layout and orientation (and split / one-handed modes). */
    fun modelKey(keyboard: Keyboard): String {
        val id = keyboard.mId
        val orientation = if (Resources.getSystem().configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) "land" else "port"
        val mode = when {
            id.isSplitLayout -> "split"
            id.oneHandedModeEnabled -> "onehand"
            else -> "full"
        }
        return "${id.subtype.mainLayoutName}|$orientation|$mode"
    }

    fun isEnabled(context: Context) = context.prefs().getBoolean(PREF_LEARN_TOUCH, DEFAULT_LEARN_TOUCH)

    /** Loads the saved model. Fails quietly before the phone is first unlocked; then it retries later. */
    fun ensureLoaded(context: Context) {
        if (loaded) return
        try {
            val f = File(context.filesDir, FILE_NAME)
            if (f.exists()) model.restore(json.decodeFromString(serializer, f.readText()))
            loaded = true
        } catch (e: Exception) {
            Log.w(TAG, "could not load touch model", e)
        }
    }

    /**
     * Called when a word is committed, before the composer is reset.
     * [typedWord] is what the taps produced, [committedWord] is what ended up in the text.
     */
    fun onWordCommitted(
        context: Context, typedWord: String, committedWord: String, pointers: InputPointers,
        isBatchMode: Boolean, isResumed: Boolean, noLearning: Boolean,
    ) {
        flushPending()
        if (noLearning || isBatchMode || isResumed || !isEnabled(context)) return
        val keyboard = KeyboardSwitcher.getInstance().keyboard ?: return
        if (!keyboard.mId.element.isAlphabet) return
        ensureLoaded(context)
        val typed = StringUtils.toCodePointArray(typedWord) // String.codePoints() needs API 24
        val committed = StringUtils.toCodePointArray(committedWord)
        // only simple cases: one tap per letter, same length, so taps line up with intended letters
        if (typed.isEmpty() || typed.size != committed.size || pointers.pointerSize < typed.size) return
        val xs = pointers.xCoordinates
        val ys = pointers.yCoordinates
        val modelKey = modelKey(keyboard)
        val samples = ArrayList<Sample>(typed.size)
        for (i in typed.indices) {
            val intended = committed[i]
            if (!Character.isLetter(intended)) continue
            val x = xs[i]
            val y = ys[i]
            if (!Constants.isValidCoordinate(x) || !Constants.isValidCoordinate(y)) continue
            val key = findKey(keyboard, intended) ?: continue
            val hit = key.hitBox
            if (hit.width() <= 0 || hit.height() <= 0) continue
            val dx = (x - hit.exactCenterX()) / hit.width()
            val dy = (y - hit.exactCenterY()) / hit.height()
            samples.add(Sample(modelKey, Character.toLowerCase(intended), dx, dy))
        }
        if (samples.isNotEmpty()) pending = samples
    }

    private fun findKey(keyboard: Keyboard, codePoint: Int) =
        keyboard.getKey(codePoint)
            ?: keyboard.getKey(Character.toLowerCase(codePoint))
            ?: keyboard.getKey(Character.toUpperCase(codePoint))

    /** The last word's autocorrection was undone: forget its taps. */
    fun dropPending() { pending = null }

    private fun flushPending() {
        val samples = pending ?: return
        pending = null
        samples.forEach { model.record(it.modelKey, it.code, it.dx, it.dy) }
        dirty = true
        wordsSincePublish++
        if (wordsSincePublish >= WORDS_PER_PUBLISH) {
            wordsSincePublish = 0
            model.publish()
        }
    }

    /** Keyboard was hidden: learn the last word, publish and save. */
    fun onKeyboardHidden(context: Context) {
        flushPending()
        if (!dirty) return
        ensureLoaded(context)
        if (!loaded) return // storage not available yet (phone not unlocked); never overwrite saved data
        dirty = false
        wordsSincePublish = 0
        model.publish()
        val data = model.snapshot()
        val dir = context.filesDir
        io.execute {
            try {
                File(dir, FILE_NAME).writeText(json.encodeToString(serializer, data))
            } catch (e: Exception) {
                Log.w(TAG, "could not save touch model", e)
            }
        }
    }

    fun reset(context: Context) {
        pending = null
        wordsSincePublish = 0
        dirty = false
        model.clear()
        val dir = context.filesDir
        io.execute { File(dir, FILE_NAME).delete() }
    }
}
