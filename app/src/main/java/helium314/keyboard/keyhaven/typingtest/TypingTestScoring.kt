// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.typingtest

import kotlinx.serialization.Serializable
import kotlin.math.max

/**
 * Scoring for the Keyhaven typing test.
 *
 * Measures follow common text-entry research practice (Soukoreff & MacKenzie):
 * - WPM: ((characters typed - 1) / seconds) * 60 / 5, timed from the first to the last change.
 * - Error rate: minimum string distance (edit distance) between the phrase and what was submitted,
 *   divided by the longer of the two. These are the errors left in the text ("uncorrected").
 * - Corrections: how much fixing happened along the way (deleted characters, and replacements, which
 *   is what autocorrect and tapping a suggestion look like from the app's side).
 */

/** One edit to the text field, classified by comparing the text before and after. */
enum class EditKind { INSERT, DELETE, REPLACE, NONE }

data class Edit(val kind: EditKind, val removed: Int, val inserted: Int)

/** Classify a change from [old] to [new] by trimming their common start and end. */
fun classifyEdit(old: String, new: String): Edit {
    if (old == new) return Edit(EditKind.NONE, 0, 0)
    var prefix = 0
    val minLen = minOf(old.length, new.length)
    while (prefix < minLen && old[prefix] == new[prefix]) prefix++
    var suffix = 0
    while (suffix < minLen - prefix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
    val removed = old.length - prefix - suffix
    val inserted = new.length - prefix - suffix
    val kind = when {
        removed == 0 -> EditKind.INSERT
        inserted == 0 -> EditKind.DELETE
        else -> EditKind.REPLACE
    }
    return Edit(kind, removed, inserted)
}

/** Levenshtein distance: the fewest single-character insertions, deletions or substitutions from [a] to [b]. */
fun editDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    var prev = IntArray(b.length + 1) { it }
    var cur = IntArray(b.length + 1)
    for (i in 1..a.length) {
        cur[0] = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
        }
        val tmp = prev; prev = cur; cur = tmp
    }
    return prev[b.length]
}

/** Normalizes text the way a person would judge it: trims ends and collapses repeated spaces. */
fun normalizeForScoring(text: String): String = text.trim().replace(Regex("\\s+"), " ")

/**
 * Collects edits while one phrase is being typed. Feed it every text change via [onTextChanged],
 * with a timestamp in milliseconds, then call [finish].
 */
class TrialRecorder(private val phrase: String) {
    private var lastText = ""
    private var firstChangeAt = -1L
    private var lastChangeAt = -1L
    private var deletedChars = 0
    private var deleteEvents = 0
    private var replaceEvents = 0
    private var insertedChars = 0

    val started get() = firstChangeAt >= 0

    fun onTextChanged(text: String, timeMillis: Long) {
        val edit = classifyEdit(lastText, text)
        if (edit.kind == EditKind.NONE) return
        if (firstChangeAt < 0) firstChangeAt = timeMillis
        lastChangeAt = timeMillis
        when (edit.kind) {
            EditKind.INSERT -> insertedChars += edit.inserted
            EditKind.DELETE -> { deletedChars += edit.removed; deleteEvents++ }
            EditKind.REPLACE -> { replaceEvents++; insertedChars += edit.inserted }
            EditKind.NONE -> Unit
        }
        lastText = text
    }

    fun finish(keyboard: String, finishedAt: Long): TrialResult {
        val typed = normalizeForScoring(lastText)
        val target = normalizeForScoring(phrase)
        val seconds = if (firstChangeAt >= 0) (lastChangeAt - firstChangeAt) / 1000.0 else 0.0
        val wpm = if (seconds > 0 && typed.length > 1) ((typed.length - 1) / seconds) * 60.0 / 5.0 else 0.0
        val distance = editDistance(target, typed)
        val longer = max(target.length, typed.length)
        val errorRate = if (longer == 0) 0.0 else distance.toDouble() / longer
        return TrialResult(
            timestamp = finishedAt,
            keyboard = keyboard,
            phrase = target,
            typed = typed,
            seconds = seconds,
            wpm = wpm,
            errorRate = errorRate,
            wrongChars = distance,
            deletedChars = deletedChars,
            deleteEvents = deleteEvents,
            replacements = replaceEvents,
            exactMatch = distance == 0,
        )
    }
}

@Serializable
data class TrialResult(
    val timestamp: Long,
    /** Name of the keyboard that was active, for example "Gboard" or "Keyhaven". */
    val keyboard: String,
    val phrase: String,
    val typed: String,
    val seconds: Double,
    val wpm: Double,
    /** Share of characters still wrong at the end, 0.0 to 1.0. */
    val errorRate: Double,
    val wrongChars: Int,
    val deletedChars: Int,
    val deleteEvents: Int,
    /** Multi-character replacements: autocorrect or a tapped suggestion. */
    val replacements: Int,
    val exactMatch: Boolean,
)

/** Averages for one keyboard across all its trials. */
data class KeyboardSummary(
    val keyboard: String,
    val trials: Int,
    val avgWpm: Double,
    val avgErrorRate: Double,
    val exactPhrases: Double,
    val avgDeletedChars: Double,
    val avgReplacements: Double,
)

fun summarize(results: List<TrialResult>): List<KeyboardSummary> =
    results.groupBy { it.keyboard }.map { (keyboard, trials) ->
        KeyboardSummary(
            keyboard = keyboard,
            trials = trials.size,
            avgWpm = trials.map { it.wpm }.average(),
            avgErrorRate = trials.map { it.errorRate }.average(),
            exactPhrases = trials.count { it.exactMatch }.toDouble() / trials.size,
            avgDeletedChars = trials.map { it.deletedChars.toDouble() }.average(),
            avgReplacements = trials.map { it.replacements.toDouble() }.average(),
        )
    }.sortedByDescending { it.trials }

private fun csvField(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

fun toCsv(results: List<TrialResult>): String = buildString {
    appendLine("timestamp,keyboard,phrase,typed,seconds,wpm,error_rate,wrong_chars,deleted_chars,delete_events,replacements,exact")
    for (r in results) {
        appendLine(listOf(
            r.timestamp.toString(), csvField(r.keyboard), csvField(r.phrase), csvField(r.typed),
            "%.2f".format(java.util.Locale.ROOT, r.seconds), "%.1f".format(java.util.Locale.ROOT, r.wpm),
            "%.4f".format(java.util.Locale.ROOT, r.errorRate), r.wrongChars.toString(), r.deletedChars.toString(),
            r.deleteEvents.toString(), r.replacements.toString(), r.exactMatch.toString(),
        ).joinToString(","))
    }
}
