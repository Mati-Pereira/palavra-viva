package com.palavraviva.app.data.study

import com.palavraviva.app.data.local.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BibleReferenceParserTest {
    private val books = listOf(
        Book("gn", "Gênesis", "AT", 1),
        Book("js", "Josué", "AT", 6),
        Book("jz", "Juízes", "AT", 7),
        Book("job", "Jó", "AT", 18),
        Book("sl", "Salmos", "AT", 19),
        Book("pv", "Provérbios", "AT", 20),
        Book("jl", "Joel", "AT", 29),
        Book("jn", "Jonas", "AT", 32),
        Book("jo", "João", "NT", 43),
        Book("1co", "1 Coríntios", "NT", 46),
        Book("1jo", "1 João", "NT", 62),
        Book("jd", "Judas", "NT", 65),
    )

    @Test fun parsesNamesIdsPrefixesAndAbbreviations() {
        for (book in books) {
            val expected = BibleReference(book, 1)
            assertEquals(expected, BibleReferenceParser.parse(book.bookId + " 1", books))
            assertEquals(expected, BibleReferenceParser.parse(book.name + " 1", books))
        }
        assertPassage("  jo 3:16  ", "jo", 3, 16)
        assertPassage("1 co 13", "1co", 13)
        assertPassage("1ª Cor. 13, 4", "1co", 13, 4)
        assertPassage("I Coríntios 13:4", "1co", 13, 4)
        assertPassage("I Jo. 4:8", "1jo", 4, 8)
        assertPassage("1Corintios13:8", "1co", 13, 8)
        assertPassage("Sl 23", "sl", 23)
        assertPassage("GENE 2", "gn", 2)
        assertPassage("Pr. 3:5", "pv", 3, 5)
    }

    @Test fun distinguishesSimilarBookNamesBeforeRemovingAccents() {
        assertPassage("JÓ 2:3", "job", 2, 3)
        assertPassage("Jo\u0301 2:3", "job", 2, 3)
        assertPassage("Jo3 : 16", "jo", 3, 16)
        assertPassage("JOAO 3", "jo", 3)
        assertPassage("1Jo 4", "1jo", 4)
        assertPassage("Jn 1", "jn", 1)
        assertPassage("Jd 1", "jd", 1)
        assertPassage("Jz 1", "jz", 1)
        assertPassage("Jl 1", "jl", 1)
        assertNull(BibleReferenceParser.parse("jo 1", books.filterNot { it.bookId == "jo" }))
    }

    @Test fun rejectsAmbiguousIncompleteAndInvalidPassages() {
        listOf("", "J 1", "Ju 1", "Jo", "1 João", "3:16", "Jo 0", "Jo 1:0", "Jo 2:", "Jo -1",
            "Jo 3:1-2", "Jo 3:xyz", "Jo 2147483648", "Jo 3:2147483648", "Outro 4").forEach {
            assertNull(it, BibleReferenceParser.parse(it, books))
        }
    }

    private fun assertPassage(input: String, id: String, chapter: Int, verse: Int? = null) {
        val expected = BibleReference(books.single { it.bookId == id }, chapter, verse)
        assertEquals(input, expected, BibleReferenceParser.parse(input, books))
    }
}
