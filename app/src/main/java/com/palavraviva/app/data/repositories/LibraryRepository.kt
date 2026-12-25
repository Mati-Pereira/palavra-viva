package com.palavraviva.app.data.repositories

import com.palavraviva.app.data.local.AppDatabase
import com.palavraviva.app.data.local.StudyText
import kotlinx.coroutines.flow.Flow

/** Biblioteca pessoal: comentários, citações de autores e textos importantes. */
class LibraryRepository(database: AppDatabase) {

    private val dao = database.studyTextDao()

    fun all(): Flow<List<StudyText>> = dao.observeAll()

    fun forChapter(bookId: String, chapter: Int): Flow<List<StudyText>> =
        dao.observeForChapter(bookId, chapter)

    suspend fun byId(id: Long): StudyText? = dao.byId(id)

    /** Insere (id = 0) ou atualiza; preserva a data de criação. */
    suspend fun save(text: StudyText) {
        val now = System.currentTimeMillis()
        dao.upsert(text.copy(createdAt = if (text.id == 0L) now else text.createdAt, editedAt = now))
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
