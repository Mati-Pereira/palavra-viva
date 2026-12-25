package com.palavraviva.app.data.repositories

import com.palavraviva.app.data.local.AppDatabase
import com.palavraviva.app.data.local.Bookmark
import com.palavraviva.app.data.local.Highlight
import com.palavraviva.app.data.local.Note
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Destaques, marcadores e notas do leitor. */
class HighlightRepository(private val database: AppDatabase) {

    private val highlightDao = database.highlightDao()
    private val bookmarkDao = database.bookmarkDao()
    private val noteDao = database.noteDao()

    // --- Destaques ---

    fun highlights(bookId: String, chapter: Int): Flow<List<Highlight>> =
        highlightDao.highlights(bookId, chapter)

    fun allHighlights(): Flow<List<Highlight>> = highlightDao.allHighlights()

    suspend fun addHighlight(highlight: Highlight) =
        highlightDao.insert(highlight)

    suspend fun removeHighlight(bookId: String, chapter: Int, verse: Int) =
        highlightDao.delete(bookId, chapter, verse)

    // --- Marcadores ---

    fun bookmarks(): Flow<List<Bookmark>> = bookmarkDao.bookmarks()

    fun bookmarksFor(bookId: String, chapter: Int): Flow<List<Bookmark>> =
        bookmarkDao.bookmarksFor(bookId, chapter)

    suspend fun addBookmark(bookmark: Bookmark) =
        bookmarkDao.insert(bookmark)

    suspend fun removeBookmark(bookId: String, chapter: Int, verse: Int) =
        bookmarkDao.delete(bookId, chapter, verse)

    // --- Notas ---

    fun notesFor(bookId: String, chapter: Int): Flow<List<Note>> =
        noteDao.notesFor(bookId, chapter)

    fun allNotes(): Flow<List<Note>> = noteDao.allNotes()

    private val noteLock = Mutex()

    /**
     * Grava a única nota do versículo; texto em branco a exclui. A nota atual é
     * lida do banco, em fila, para gravações seguidas não criarem duplicatas.
     */
    suspend fun saveNote(bookId: String, chapter: Int, verse: Int, text: String) = noteLock.withLock {
        val existing = noteDao.notesFor(bookId, chapter).first().firstOrNull { it.verse == verse }
        val trimmed = text.trim()
        when {
            trimmed.isNotEmpty() -> {
                noteDao.insert(Note(existing?.id ?: 0L, bookId, chapter, verse, trimmed, System.currentTimeMillis()))
            }
            existing != null -> noteDao.delete(existing.id)
        }
    }
}
