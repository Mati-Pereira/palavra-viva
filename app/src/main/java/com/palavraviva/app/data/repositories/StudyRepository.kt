package com.palavraviva.app.data.repositories

import com.palavraviva.app.data.local.AppDatabase
import com.palavraviva.app.data.study.Commentary
import com.palavraviva.app.data.study.CrossRefTarget
import com.palavraviva.app.data.study.DictionaryEntry
import com.palavraviva.app.data.study.DictionaryMatcher
import com.palavraviva.app.data.study.StudyDatabase
import com.palavraviva.app.data.study.StudyQuestion
import com.palavraviva.app.data.study.StudySource
import com.palavraviva.app.data.study.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Comentário com o nome da obra já resolvido. */
data class CommentaryItem(val commentary: Commentary, val source: StudySource?)

/** Referência cruzada com nome do livro e texto, pronta para exibir. */
data class CrossReferenceItem(val target: CrossRefTarget, val label: String, val text: String)

data class VerseStudyContent(
    val commentaries: List<CommentaryItem> = emptyList(),
    val crossReferences: List<CrossReferenceItem> = emptyList(),
    val dictionary: List<DictionaryEntry> = emptyList(),
    val questions: List<StudyQuestion> = emptyList(),
)

data class ChapterStudyContent(
    val commentaries: List<CommentaryItem> = emptyList(),
    val questions: List<StudyQuestion> = emptyList(),
)

/** Conteúdo de estudo 100% offline, lido do banco embutido no aplicativo. */
class StudyRepository(studyDatabase: StudyDatabase, appDatabase: AppDatabase) {

    private val dao = studyDatabase.studyDao()
    private val bookDao = appDatabase.bookDao()
    private val verseDao = appDatabase.verseDao()

    private class Dictionary(val entries: List<DictionaryEntry>, val matcher: DictionaryMatcher)

    private val lock = Mutex()
    private var dictionary: Dictionary? = null
    private var sources: Map<String, StudySource>? = null

    private suspend fun dictionary(): Dictionary = lock.withLock {
        dictionary ?: dao.dictionary()
            .sortedBy { TextNormalizer.normalize(it.term) }
            .let { Dictionary(it, DictionaryMatcher(it)) }
            .also { dictionary = it }
    }

    private suspend fun sourceMap(): Map<String, StudySource> = lock.withLock {
        sources ?: dao.sources().associateBy { it.sourceId }.also { sources = it }
    }

    suspend fun sources(): List<StudySource> = sourceMap().values.toList()

    suspend fun verseStudy(bookId: String, chapter: Int, verse: Int, text: String): VerseStudyContent =
        withContext(Dispatchers.Default) {
            val sources = sourceMap()
            VerseStudyContent(
                commentaries = dao.commentariesFor(bookId, chapter, verse)
                    .map { CommentaryItem(it, sources[it.sourceId]) },
                crossReferences = resolve(dao.crossReferences(bookId, chapter, verse)),
                dictionary = dictionary().matcher.findIn(text),
                questions = dao.questions(bookId, chapter).filter { it.verse == verse },
            )
        }

    suspend fun chapterStudy(bookId: String, chapter: Int): ChapterStudyContent {
        val sources = sourceMap()
        return ChapterStudyContent(
            commentaries = dao.commentaries(bookId, chapter).map { CommentaryItem(it, sources[it.sourceId]) },
            questions = dao.questions(bookId, chapter),
        )
    }

    /** Dicionário filtrado: termos que começam com a busca vêm primeiro. */
    suspend fun searchDictionary(query: String): List<DictionaryEntry> = withContext(Dispatchers.Default) {
        val all = dictionary().entries
        val q = TextNormalizer.normalize(query)
        if (q.isEmpty()) return@withContext all
        all.filter { q in it.searchText }.sortedBy { entry ->
            val term = TextNormalizer.normalize(entry.term)
            when {
                term == q -> 0
                term.startsWith(q) -> 1
                q in term -> 2
                else -> 3
            }
        }
    }

    suspend fun searchCommentaries(query: String, limit: Int = 60): List<CommentaryItem> {
        if (TextNormalizer.normalize(query).length < 2) return emptyList()
        val sources = sourceMap()
        return dao.searchCommentaries(TextNormalizer.likePattern(query), limit)
            .map { CommentaryItem(it, sources[it.sourceId]) }
    }

    private suspend fun resolve(packed: String?): List<CrossReferenceItem> {
        if (packed.isNullOrBlank()) return emptyList()
        val names = bookDao.allBooks().associate { it.bookId to it.name }
        return CrossRefTarget.parse(packed).mapNotNull { target ->
            val name = names[target.bookId] ?: return@mapNotNull null
            val verses = verseDao.range(target.bookId, target.chapter, target.verseStart, target.verseEnd)
            if (verses.isEmpty()) return@mapNotNull null
            val suffix = if (target.verseEnd > target.verseStart) "–${target.verseEnd}" else ""
            CrossReferenceItem(
                target = target,
                label = "$name ${target.chapter}:${target.verseStart}$suffix",
                text = verses.joinToString(" ") { it.text },
            )
        }
    }
}
