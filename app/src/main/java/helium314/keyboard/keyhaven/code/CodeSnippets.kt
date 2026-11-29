// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.code

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Code snippets for Code mode, grouped by language. Stored on the phone only, editable in
 * Keyhaven settings. In a snippet, "$0" marks where the cursor ends up after inserting it.
 */
object CodeSnippets {
    const val PREF = "keyhaven_code_snippets"
    const val PREF_LANGUAGE = "keyhaven_code_snippet_language"
    const val CURSOR = "$0"

    data class Language(val id: String, val label: String)

    val LANGUAGES = listOf(
        Language("python", "Python"),
        Language("js", "JavaScript"),
        Language("kotlin", "Kotlin / Java"),
        Language("bash", "Bash"),
        Language("html", "HTML"),
    )

    val DEFAULTS: Map<String, List<String>> = mapOf(
        "python" to listOf(
            "def $0():", "if $0:", "elif $0:", "else:", "for i in range($0):", "for $0 in :", "while $0:",
            "class $0:", "print($0)", "return $0", "import $0", "from $0 import ",
            "try:\n    $0\nexcept Exception as e:\n    print(e)", "with open($0) as f:", "lambda x: $0",
            "if __name__ == \"__main__\":\n    $0", "self.$0", "f\"$0\"",
        ),
        "js" to listOf(
            "function $0() {\n}", "const $0 = ", "let $0 = ", "($0) => {}", "console.log($0);", "return $0;",
            "if ($0) {\n}", "else {\n    $0\n}", "for (let i = 0; i < $0; i++) {\n}", "for (const $0 of ) {\n}",
            "async ", "await $0", "import $0 from '';", "export default $0", "try {\n    $0\n} catch (e) {\n    console.error(e);\n}",
            "document.querySelector('$0')", "`\${$0}`", "=== ",
        ),
        "kotlin" to listOf(
            "fun $0() {\n}", "val $0 = ", "var $0 = ", "if ($0) {\n}", "when ($0) {\n    else -> {}\n}",
            "for (i in $0) {\n}", "println($0)", "return $0", "class $0 {\n}", "data class $0()", "?.let { $0 }",
            "listOf($0)", "mapOf($0)", "\"\${$0}\"", "public static void main(String[] args) {\n    $0\n}",
            "System.out.println($0);", "private ", "@Override\n",
        ),
        "bash" to listOf(
            "#!/bin/bash\n", "if [ $0 ]; then\nfi", "for f in $0; do\ndone", "while $0; do\ndone", "echo \"$0\"",
            "\$($0)", "\${$0}", "| grep $0", "&& ", "|| ", "> /dev/null 2>&1", "2>&1 | tee $0", "sudo ",
            "chmod +x $0", "cd ", "ls -la", "export $0=", "function $0() {\n}",
        ),
        "html" to listOf(
            "<div>$0</div>", "<p>$0</p>", "<span>$0</span>", "<a href=\"$0\"></a>", "<img src=\"$0\" alt=\"\">",
            "<ul>\n    <li>$0</li>\n</ul>", "<li>$0</li>", "<h1>$0</h1>", "<button>$0</button>",
            "<input type=\"$0\">", "class=\"$0\"", "id=\"$0\"", "<!-- $0 -->", "<script>$0</script>",
            "<style>$0</style>", "<br>",
            "<!DOCTYPE html>\n<html>\n<head>\n    <title>$0</title>\n</head>\n<body>\n</body>\n</html>",
        ),
    )

    private val serializer = MapSerializer(String.serializer(), ListSerializer(String.serializer()))
    private val json = Json { ignoreUnknownKeys = true }

    /** All snippets: the saved ones, or the defaults for languages never edited. */
    fun load(prefs: SharedPreferences): Map<String, List<String>> {
        val saved = prefs.getString(PREF, null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }
            ?: emptyMap()
        return LANGUAGES.associate { it.id to (saved[it.id] ?: DEFAULTS[it.id].orEmpty()) }
    }

    fun save(prefs: SharedPreferences, language: String, snippets: List<String>) {
        val all = load(prefs).toMutableMap()
        all[language] = snippets
        prefs.edit { putString(PREF, json.encodeToString(serializer, all)) }
    }

    fun reset(prefs: SharedPreferences, language: String) = save(prefs, language, DEFAULTS[language].orEmpty())

    fun selectedLanguage(prefs: SharedPreferences): String =
        prefs.getString(PREF_LANGUAGE, null)?.takeIf { id -> LANGUAGES.any { it.id == id } } ?: LANGUAGES.first().id

    fun selectLanguage(prefs: SharedPreferences, id: String) = prefs.edit { putString(PREF_LANGUAGE, id) }

    /** How a snippet looks on a tile: the cursor spot shown as "…", line breaks as a return arrow. */
    fun preview(snippet: String): String = snippet.replaceFirst(CURSOR, "…").trimEnd('\n').replace("\n", " ⏎ ")

    /**
     * Prepares [snippet] for inserting after [textBeforeCursor]: lines after the first get the current
     * line's indentation, and the first "$0" is removed.
     * Returns the text to insert and how many characters the cursor must move back after inserting it.
     */
    fun prepare(snippet: String, textBeforeCursor: CharSequence?): Pair<String, Int> {
        val currentLine = textBeforeCursor?.toString()?.substringAfterLast('\n').orEmpty()
        val indent = currentLine.takeWhile { it == ' ' || it == '\t' }
        val indented = if (indent.isEmpty()) snippet else snippet.replace("\n", "\n$indent")
        val marker = indented.indexOf(CURSOR)
        if (marker < 0) return indented to 0
        val text = indented.removeRange(marker, marker + CURSOR.length)
        return text to (text.length - marker)
    }
}
