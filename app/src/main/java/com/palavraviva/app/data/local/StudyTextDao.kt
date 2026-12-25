package com.palavraviva.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyTextDao {

    @Upsert
    suspend fun upsert(text: StudyText): Long

    @Query("DELETE FROM StudyText WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM StudyText WHERE id = :id")
    suspend fun byId(id: Long): StudyText?

    @Query("SELECT * FROM StudyText ORDER BY editedAt DESC")
    fun observeAll(): Flow<List<StudyText>>

    @Query("SELECT * FROM StudyText WHERE bookId = :bookId AND chapter = :chapter ORDER BY verseStart, createdAt")
    fun observeForChapter(bookId: String, chapter: Int): Flow<List<StudyText>>
}
