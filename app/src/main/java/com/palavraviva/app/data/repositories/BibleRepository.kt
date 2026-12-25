package com.palavraviva.app.data.repositories

import com.palavraviva.app.data.local.AppDatabase
import com.palavraviva.app.data.local.Book
import com.palavraviva.app.data.local.Verse
import com.palavraviva.app.data.local.VerseSearchResult
import com.palavraviva.app.data.study.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Acesso de leitura ao texto bíblico. */
class BibleRepository(private val database: AppDatabase) {

    private val bookDao = database.bookDao()
    private val verseDao = database.verseDao()

    /** Livros em ordem canônica, reativo a mudanças do banco. */
    fun books(): Flow<List<Book>> = bookDao.books()

    suspend fun book(bookId: String): Book? = bookDao.book(bookId)

    fun verses(bookId: String, chapter: Int): Flow<List<Verse>> =
        verseDao.verses(bookId, chapter)

    suspend fun versesOnce(bookId: String, chapter: Int): List<Verse> =
        verseDao.versesOnce(bookId, chapter)

    suspend fun chapterCount(bookId: String): Int = verseDao.chapterCount(bookId)

    private class SearchIndex(val verses: List<VerseSearchResult>, val normalized: List<String>)

    private val searchLock = Mutex()
    private var searchIndex: SearchIndex? = null

    /**
     * Busca sem diferenciar acentos, maiúsculas nem pontuação ("tiago servo"
     * encontra "Tiago, servo"). A frase exata vem antes das palavras soltas.
     */
    suspend fun searchVerses(query: String, limit: Int = 80): List<VerseSearchResult> {
        val words = TextNormalizer.tokens(query)
        val phrase = words.joinToString(" ")
        if (phrase.length < 2) return emptyList()
        return withContext(Dispatchers.Default) {
            val index = searchLock.withLock {
                // Refaz se a importação inicial ainda estava em andamento.
                searchIndex?.takeIf { it.verses.size == verseDao.canonicalCount() }
                    ?: verseDao.allForSearch()
                        .let { all -> SearchIndex(all, all.map { TextNormalizer.tokens(it.text).joinToString(" ") }) }
                        .also { searchIndex = it }
            }
            val (exact, others) = index.normalized.indices
                .filter { i -> words.all { it in index.normalized[i] } }
                .partition { i -> phrase in index.normalized[i] }
            (exact + others).take(limit).map { index.verses[it] }
        }
    }

    /**
     * Versículo do dia — determinístico pela data: um hash simples do dia do
     * ano (com o ano, para variar entre anos) é usado como índice no total de
     * versículos, na ordenação canônica. Retorna null se o banco estiver vazio.
     */
    suspend fun verseOfTheDay(): Verse? {
        val total = verseDao.canonicalCount()
        if (total == 0) return null
        val today = LocalDate.now()
        val position = (today.year * 366 + today.dayOfYear) % total
        // Versículos vazios por design (ex.: At 28:29) caem no seguinte.
        return verseDao.verseAtPosition(position)?.takeIf { it.text.isNotBlank() }
            ?: verseDao.verseAtPosition((position + 1) % total)
    }
}
