package com.example.util

import java.text.Normalizer

object SearchUtils {

    /**
     * Normalizes text for search by:
     * - Converting to lowercase
     * - Mapping Romanian comma-below & cedilla letters: ș/ş -> s, ț/ţ -> t
     * - Mapping Romanian & Latin vowels: ă, â, á, à, ä, ã -> a; î, í, ï -> i; é, è, ê, ë -> e, etc.
     * - Stripping remaining combining diacritical marks via Unicode NFD
     */
    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val folded = text.lowercase()
            .replace('ș', 's')
            .replace('ş', 's')
            .replace('ț', 't')
            .replace('ţ', 't')
            .replace('ă', 'a')
            .replace('â', 'a')
            .replace('î', 'i')

        val decomposed = Normalizer.normalize(folded, Normalizer.Form.NFD)
        return decomposed.replace(Regex("""\p{M}"""), "")
    }

    /**
     * Returns true if [target] contains [query] after case and diacritics normalization.
     * If [query] is blank, returns true.
     */
    fun matches(target: String, query: String): Boolean {
        if (query.isBlank()) return true
        val normTarget = normalize(target)
        val normQuery = normalize(query.trim())
        return normTarget.contains(normQuery)
    }

    /**
     * Checks if any of the provided [targets] match the [query].
     */
    fun matchesAny(query: String, vararg targets: String): Boolean {
        if (query.isBlank()) return true
        val normQuery = normalize(query.trim())
        return targets.any { normalize(it).contains(normQuery) }
    }
}
