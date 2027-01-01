package app.aemu.ui

import java.util.Locale

/**
 * Case-insensitive multi-word search matching for VM settings. Every whitespace-separated word in the query must
 * appear in at least one of the item's searchable texts (title, subtitle, category name, or keywords). Hyphens
 * are also collapsed as a fallback so queries like "wifi" match "Wi-Fi" and "v-sync" matches "VSync".
 */
internal object VmSettingsSearch {
    private val WHITESPACE = Regex("\\s+")

    fun terms(query: String, locale: Locale = Locale.getDefault()): List<String> =
        query.trim().lowercase(locale).split(WHITESPACE).filter { it.isNotEmpty() }

    fun matches(terms: List<String>, vararg texts: String?, locale: Locale = Locale.getDefault()): Boolean {
        if (terms.isEmpty()) return true
        val haystack = buildString {
            for (text in texts) {
                if (!text.isNullOrBlank()) {
                    append(text.lowercase(locale))
                    append('\n')
                }
            }
        }
        if (haystack.isEmpty()) return false
        var compactHaystack: String? = null
        return terms.all { word ->
            if (word in haystack) return@all true
            val compactWord = word.replace("-", "")
            if (compactWord.isEmpty()) return@all false
            val collapsed = compactHaystack ?: haystack.replace("-", "").also { compactHaystack = it }
            compactWord in collapsed
        }
    }

    fun matches(query: String, vararg texts: String?, locale: Locale = Locale.getDefault()): Boolean =
        matches(terms(query, locale), *texts, locale = locale)
}
