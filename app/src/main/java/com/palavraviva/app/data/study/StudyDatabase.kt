package com.palavraviva.app.data.study

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

/** Obra de onde vem o conteúdo (autor e licença são exibidos nos Ajustes). */
@Entity(tableName = "StudySource")
data class StudySource(
    @PrimaryKey val sourceId: String,
    val title: String,
    val author: String,
    val license: String,
    val url: String,
    val kind: String,
)

/** Comentário sobre um trecho; `verseStart == 0` é a introdução do capítulo. */
@Entity(tableName = "Commentary", indices = [Index("bookId", "chapter")])
data class Commentary(
    @PrimaryKey val id: Long,
    val sourceId: String,
    val bookId: String,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int,
    val label: String,
    val quote: String?,
    val body: String,
    val searchText: String,
)

@Entity(tableName = "StudyQuestion", indices = [Index("bookId", "chapter")])
data class StudyQuestion(
    @PrimaryKey val id: Long,
    val bookId: String,
    val chapter: Int,
    val verse: Int,
    val question: String,
    val answer: String,
)

/** [refs] é compacto: "jr:51:15;pv:8:22-30" (ver [CrossRefTarget.parse]). */
@Entity(tableName = "CrossReference", primaryKeys = ["bookId", "chapter", "verse"])
data class CrossReference(
    val bookId: String,
    val chapter: Int,
    val verse: Int,
    val refs: String,
)

@Entity(tableName = "DictionaryEntry")
data class DictionaryEntry(
    @PrimaryKey val entryKey: String,
    val sourceId: String,
    val term: String,
    val category: String,
    val originalWord: String?,
    val summary: String,
    val body: String,
    val aliases: String,
    val searchText: String,
)

@Dao
interface StudyDao {

    @Query("SELECT * FROM StudySource")
    suspend fun sources(): List<StudySource>

    @Query(
        "SELECT * FROM Commentary WHERE bookId = :bookId AND chapter = :chapter " +
            "ORDER BY verseStart, sourceId DESC, id",
    )
    suspend fun commentaries(bookId: String, chapter: Int): List<Commentary>

    @Query(
        "SELECT * FROM Commentary WHERE bookId = :bookId AND chapter = :chapter " +
            "AND :verse BETWEEN verseStart AND verseEnd ORDER BY sourceId DESC, verseEnd - verseStart, id",
    )
    suspend fun commentariesFor(bookId: String, chapter: Int, verse: Int): List<Commentary>

    @Query("SELECT * FROM Commentary WHERE searchText LIKE :pattern ESCAPE '\\' ORDER BY id LIMIT :limit")
    suspend fun searchCommentaries(pattern: String, limit: Int): List<Commentary>

    @Query("SELECT * FROM StudyQuestion WHERE bookId = :bookId AND chapter = :chapter ORDER BY verse, id")
    suspend fun questions(bookId: String, chapter: Int): List<StudyQuestion>

    @Query("SELECT refs FROM CrossReference WHERE bookId = :bookId AND chapter = :chapter AND verse = :verse")
    suspend fun crossReferences(bookId: String, chapter: Int, verse: Int): String?

    @Query("SELECT * FROM DictionaryEntry")
    suspend fun dictionary(): List<DictionaryEntry>
}

/**
 * Conteúdo de estudo embutido no APK (somente leitura), gerado por
 * `tools/study/build_study_db.py`. Fica separado do banco do usuário: ao
 * atualizar o conteúdo, suba [CONTENT_VERSION] junto com o `user_version` do
 * arquivo e a cópia nova substitui a antiga sem tocar em notas e destaques.
 */
@Database(
    entities = [
        StudySource::class,
        Commentary::class,
        StudyQuestion::class,
        CrossReference::class,
        DictionaryEntry::class,
    ],
    version = StudyDatabase.CONTENT_VERSION,
    exportSchema = false,
)
abstract class StudyDatabase : RoomDatabase() {

    abstract fun studyDao(): StudyDao

    companion object {
        const val CONTENT_VERSION = 1

        fun build(context: Context): StudyDatabase =
            Room.databaseBuilder(context.applicationContext, StudyDatabase::class.java, "study_content.db")
                .createFromAsset("study/study.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
