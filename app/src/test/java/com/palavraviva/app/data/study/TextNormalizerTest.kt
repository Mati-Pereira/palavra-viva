package com.palavraviva.app.data.study

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {
    @Test fun removesAccentsAndTokenizesPunctuation() {
        assertEquals("oracao e fe", TextNormalizer.normalize("  ORAÇÃO e FE\u0301  "))
        assertEquals(listOf("joao", "3", "16", "deu", "lhes"), TextNormalizer.tokens("João 3:16 — deu-lhes!"))
        assertEquals(emptyList<String>(), TextNormalizer.tokens(" \n.?!"))
    }

    @Test fun escapesLiteralSqlWildcards() {
        assertEquals("%fe\\_10\\%\\\\%", TextNormalizer.likePattern(" FÉ_10%\\ "))
    }
}
