package com.palavraviva.app.data.study

import java.text.Normalizer
import java.util.Locale

/**
 * Encontra verbetes do dicionário dentro de um versículo, no singular ou no
 * plural. Os acentos contam ("para" não é "Parã"), e nomes próprios só casam
 * com palavra em maiúscula. O índice é montado uma vez por primeira palavra.
 */
class DictionaryMatcher(entries: List<DictionaryEntry>) {

    private class Phrase(val tokens: List<String>, val entry: DictionaryEntry, val isTerm: Boolean)

    private val index: Map<String, List<Phrase>> = entries
        .flatMap { entry ->
            val terms = entry.term.split('/', ',').map(::keys)
            val aliases = entry.aliases.split(',').map(::keys) - terms.toSet()
            terms.distinct().map { Phrase(it, entry, isTerm = true) } +
                aliases.distinct().map { Phrase(it, entry, isTerm = false) }
        }
        .filter { it.tokens.isNotEmpty() && it.tokens.any { word -> word.length > 1 && word !in FUNCTION_WORDS } }
        .groupBy { it.tokens.first() }

    /** Verbetes presentes em [text]: conceitos primeiro, palavras comuns por último. */
    fun findIn(text: String): List<DictionaryEntry> {
        val words = words(text)
        val forms = words.map { forms(it.lowercase(Locale.ROOT)) }
        val found = LinkedHashMap<String, DictionaryEntry>()
        forms.forEachIndexed { i, options ->
            val matches = options.flatMap { index[it].orEmpty() }.filter { phrase ->
                i + phrase.tokens.size <= forms.size &&
                    phrase.tokens.withIndex().all { (offset, token) -> token in forms[i + offset] } &&
                    (phrase.entry.category != PROPER_NAMES || words[i].first().isUpperCase())
            }
            matches.groupBy { it.tokens.size }.values.forEach { sameWords ->
                // "Deus" abre o verbete Deus, e não outro que só o cita como sinônimo.
                val terms = sameWords.filter { it.isTerm }
                terms.ifEmpty { sameWords }.forEach { found.putIfAbsent(it.entry.entryKey, it.entry) }
            }
        }
        return found.values.sortedBy { if (it.category == COMMON_WORDS) 1 else 0 }
    }

    private fun keys(name: String): List<String> =
        words(name.substringBefore('(')).map { it.lowercase(Locale.ROOT) }

    companion object {
        const val COMMON_WORDS = "Palavras"
        const val PROPER_NAMES = "Nomes e lugares"

        private val nonWord = Regex("[^\\p{L}\\p{N}]+")

        private val FUNCTION_WORDS = setOf(
            "ele", "ela", "nele", "nela", "dele", "dela", "eu", "tu", "vós", "nós", "que", "para", "por",
            "com", "sem", "como", "em", "no", "na", "do", "da", "de", "ao", "um", "uma", "se", "seu", "sua",
            "este", "esta", "esse", "essa", "isto", "isso", "não", "mais", "ma", "ser", "é", "foi",
        )

        private fun words(value: String): List<String> =
            Normalizer.normalize(value, Normalizer.Form.NFC).split(nonWord).filter { it.isNotEmpty() }

        /**
         * A própria palavra e seus possíveis singulares ("corações" → "coração").
         * Só se aplica ao versículo: reduzir também o verbete faria "deu" casar com "Deus".
         */
        private fun forms(word: String): Set<String> = buildSet {
            add(word)
            if (word.length <= 3) return@buildSet
            if (word.endsWith("s")) add(word.dropLast(1))
            if (word.endsWith("es")) add(word.dropLast(2))
            if (word.endsWith("ões") || word.endsWith("ães")) add(word.dropLast(3) + "ão")
            if (word.endsWith("ns")) add(word.dropLast(2) + "m")
            if (word.length > 4 && word.endsWith("ais")) add(word.dropLast(2) + "l")
        }
    }
}
