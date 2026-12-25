package com.palavraviva.app.data.study

import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryMatcherTest {
    private val heart = entry("Coração")
    private val faith = entry("Fé")
    private val spirit = entry("Espírito Santo", "Consolador, Espírito de Deus")
    private val matcher = DictionaryMatcher(listOf(heart, faith, spirit))

    @Test fun findsWholeWordsOnlyRegardlessOfCaseAndPlural() {
        assertEquals(listOf(heart, faith), matcher.findIn("CORAÇÕES cheios de fé!"))
        assertEquals(emptyList<DictionaryEntry>(), matcher.findIn("Desfez a decoração no café."))
    }

    @Test fun matchesContiguousPhrasesAndDeduplicatesAliases() {
        assertEquals(listOf(spirit), matcher.findIn("O ESPÍRITO SANTO, o Consolador e o Espírito de Deus"))
        assertEquals(listOf(spirit), matcher.findIn("Espírito de Deus"))
        assertEquals(emptyList<DictionaryEntry>(), matcher.findIn("Espírito muito santo. Espírito de"))
    }

    @Test fun recognizesAlternativeTermsAndListsCommonWordsLast() {
        val word = entry("Caminho", category = DictionaryMatcher.COMMON_WORDS)
        val term = entry("Discípulo / Aprendiz (aluno)")
        assertEquals(listOf(term, word), DictionaryMatcher(listOf(word, term)).findIn("Caminhos do aprendiz"))
    }

    @Test fun lookalikeWordsDoNotOpenUnrelatedEntries() {
        val paran = entry("Parã", category = DictionaryMatcher.PROPER_NAMES)
        val god = entry("Deus")
        val evil = entry("mal")
        val matcher = DictionaryMatcher(listOf(paran, god, evil))
        assertEquals(emptyList<DictionaryEntry>(), matcher.findIn("Para que? Ele deu mais, para todos."))
        assertEquals(listOf(paran), matcher.findIn("No deserto de Parã"))
    }

    @Test fun properNamesRequireCapitalLetter() {
        val eve = entry("Rosa", category = DictionaryMatcher.PROPER_NAMES)
        assertEquals(emptyList<DictionaryEntry>(), DictionaryMatcher(listOf(eve)).findIn("a rosa do campo"))
    }

    @Test fun ownTermWinsOverAliasAndFunctionWordsAreIgnored() {
        val god = entry("Deus")
        val idol = entry("Falso deus", "deus estrangeiro,deus")
        val inChrist = entry("Em Cristo", "no Senhor,nEle")
        val matcher = DictionaryMatcher(listOf(idol, god, inChrist))
        assertEquals(listOf(god), matcher.findIn("Deus deu, para que todo o que nele crê"))
        assertEquals(listOf(idol), matcher.findIn("Não sigas um falso deus").filter { it != god })
        assertEquals(listOf(inChrist), matcher.findIn("firmes em Cristo"))
    }

    private fun entry(term: String, aliases: String = "", category: String = "Conceitos") =
        DictionaryEntry(term, "teste", term, category, null, "", "", aliases, "")
}
