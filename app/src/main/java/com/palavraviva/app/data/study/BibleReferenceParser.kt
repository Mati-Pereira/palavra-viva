package com.palavraviva.app.data.study

import com.palavraviva.app.data.local.Book
import java.text.Normalizer

data class BibleReference(val book: Book, val chapter: Int, val verse: Int? = null)

object BibleReferenceParser {
    private val reference = Regex("""((?:[1-3][ºª.]?\s*)?\p{L}[\p{L}\s.]*)(\d+)(?:\s*[:,]\s*(\d+))?""")
    private val roman = Regex("""^([iI]{1,3})[.\s]+(?=\p{L})""")
    private val separators = Regex("""[.\sºª]+""")
    private val aliases = mapOf(
        "jb" to "job", "slm" to "sl", "ps" to "sl", "pr" to "pv",
        "canticos" to "ct", "canticodoscanticos" to "ct", "ezq" to "ez",
        "fl" to "fp", "flp" to "fp", "fil" to "fp", "flm" to "fm",
        "1pd" to "1pe", "2pd" to "2pe", "1cor" to "1co", "2cor" to "2co",
        "1tes" to "1ts", "2tes" to "2ts", "1tim" to "1tm", "2tim" to "2tm",
    )

    fun parse(input: String, books: List<Book>): BibleReference? {
        val match = reference.matchEntire(Normalizer.normalize(input.trim(), Normalizer.Form.NFC)) ?: return null
        val (name, chapterText, verseText) = match.destructured
        val chapter = chapterText.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val verse = if (verseText.isEmpty()) null else verseText.toIntOrNull()?.takeIf { it > 0 } ?: return null
        return BibleReference(findBook(name, books) ?: return null, chapter, verse)
    }

    fun findBook(input: String, books: List<Book>): Book? {
        val name = Normalizer.normalize(input.trim(), Normalizer.Form.NFC)
            .replace(roman) { it.groupValues[1].length.toString() }
            .replace(separators, "")
        // "Jo" é o evangelho, mas "Jó" é o livro do Antigo Testamento.
        if (name.equals("jó", ignoreCase = true)) return books.find { it.bookId == "job" }
        if (name.equals("jo", ignoreCase = true)) return books.find { it.bookId == "jo" }
        val key = TextNormalizer.normalize(name)
        if (key.isEmpty() || key.none(Char::isLetter)) return null
        books.find { it.bookId == key }?.let { return it }
        aliases[key]?.let { id -> return books.find { it.bookId == id } }
        return books.singleOrNull { TextNormalizer.normalize(it.name).replace(separators, "").startsWith(key) }
    }
}
