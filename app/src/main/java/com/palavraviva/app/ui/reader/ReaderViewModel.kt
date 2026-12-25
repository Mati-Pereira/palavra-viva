package com.palavraviva.app.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.palavraviva.app.PalavraVivaApp
import com.palavraviva.app.data.local.Book
import com.palavraviva.app.data.local.Bookmark
import com.palavraviva.app.data.local.Highlight
import com.palavraviva.app.data.local.Note
import com.palavraviva.app.data.local.StudyText
import com.palavraviva.app.data.local.Verse
import com.palavraviva.app.data.repositories.ChapterStudyContent
import com.palavraviva.app.data.repositories.VerseStudyContent
import com.palavraviva.app.data.study.TextNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Estado imutável consumido pela tela de leitura. */
data class ReaderUiState(
    val resolving: Boolean = true,       // aguardando a primeira resposta do banco
    val dbEmpty: Boolean = false,       // banco sem livros (importação pendente)
    val book: Book? = null,
    val exactMatch: Boolean = false,
    val chapter: Int = 1,
    val chapterCount: Int = 0,
    val verses: List<Verse> = emptyList(),
    val versesLoaded: Boolean = false,  // capítulo já respondeu (evita "vazio" falso)
    val highlights: List<Highlight> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val notes: List<Note> = emptyList(),
    val libraryTexts: List<StudyText> = emptyList(),
    val isChapterRead: Boolean = false,
) {
    val isReady: Boolean get() = book != null

    fun highlightFor(verseNumber: Int): Highlight? = highlights.firstOrNull { it.verse == verseNumber }

    fun isBookmarked(verseNumber: Int): Boolean = bookmarks.any { it.verse == verseNumber }

    fun noteFor(verseNumber: Int): Note? = notes.firstOrNull { it.verse == verseNumber }

    /** Textos da biblioteca pessoal ligados ao versículo (ou ao capítulo inteiro). */
    fun libraryFor(verseNumber: Int): List<StudyText> = libraryTexts.filter { it.covers(verseNumber) }

    /** true quando há texto pessoal ligado especificamente a este versículo. */
    fun hasLibraryText(verseNumber: Int): Boolean =
        libraryTexts.any { it.verseStart != null && it.covers(verseNumber) }
}

/** Painel de estudo de um versículo (tudo vem do banco embutido). */
data class VerseStudyUiState(
    val verse: Verse? = null,
    val loading: Boolean = false,
    val content: VerseStudyContent = VerseStudyContent(),
)

/** Painel de estudo do capítulo inteiro. */
data class ChapterStudyUiState(
    val visible: Boolean = false,
    val loading: Boolean = false,
    val content: ChapterStudyContent = ChapterStudyContent(),
)

private data class ChapterKey(val bookId: String, val chapter: Int)

private data class ChapterContent(
    val key: ChapterKey,
    val verses: List<Verse>,
    val highlights: List<Highlight>,
    val bookmarks: List<Bookmark>,
    val notes: List<Note>,
    val library: List<StudyText>,
    val isRead: Boolean,
)

private data class ReaderMeta(
    val book: Book? = null,
    val chapterCount: Int = 0,
    val chapter: Int = 1,
    val exactMatch: Boolean = false,
)

/**
 * ViewModel da tela de leitura (Tópico 6): versículos reais, destaque,
 * marcadores, notas e progresso de leitura.
 *
 * O parâmetro de navegação pode ser um bookId ("gn") ou um nome ("João"),
 * conforme as rotas atuais — [resolveBook] aceita ambos.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModel(
    private val bookInput: String,
    startChapter: Int,
) : ViewModel() {

    private val bibleRepository get() = PalavraVivaApp.bibleRepository
    private val progressRepository get() = PalavraVivaApp.progressRepository
    private val highlightRepository get() = PalavraVivaApp.highlightRepository
    private val studyRepository get() = PalavraVivaApp.studyRepository
    private val libraryRepository get() = PalavraVivaApp.libraryRepository

    private val meta = MutableStateFlow(ReaderMeta())
    private val _dbChecked = MutableStateFlow(false)
    private var resolveJob: Job? = null
    private var verseStudyJob: Job? = null
    private var chapterStudyJob: Job? = null

    private val _verseStudyState = MutableStateFlow(VerseStudyUiState())
    val verseStudyState: StateFlow<VerseStudyUiState> = _verseStudyState.asStateFlow()

    private val _chapterStudyState = MutableStateFlow(ChapterStudyUiState())
    val chapterStudyState: StateFlow<ChapterStudyUiState> = _chapterStudyState.asStateFlow()

    /** Livros disponíveis, para o seletor de livro e capítulo. */
    val books: StateFlow<List<Book>> = bibleRepository.books()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Contador de retomadas da resolução após exceção (limitado a 5). */
    private var resolveAttempts = 0

    /** Capítulo pedido na rota, preservado caso o livro exato chegue depois. */
    private val requestedChapter = startChapter.coerceAtLeast(1)

    /** Chave do capítulo atual (nula até o livro ser resolvido). */
    private val chapterKey: Flow<ChapterKey?> =
        meta.map { position -> position.book?.let { ChapterKey(it.bookId, position.chapter) } }
            .distinctUntilChanged()

    /** Conteúdo reativo do capítulo: versículos, anotações e leitura. */
    private val contentFlow: Flow<ChapterContent?> = chapterKey.flatMapLatest { key ->
        if (key == null) {
            flowOf(null)
        } else {
            combine(
                bibleRepository.verses(key.bookId, key.chapter),
                highlightRepository.highlights(key.bookId, key.chapter),
                highlightRepository.bookmarksFor(key.bookId, key.chapter),
                highlightRepository.notesFor(key.bookId, key.chapter),
                libraryRepository.forChapter(key.bookId, key.chapter),
                progressRepository.readChapters().map { reads ->
                    reads.any { it.bookId == key.bookId && it.chapter == key.chapter }
                },
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                ChapterContent(
                    key = key,
                    verses = values[0] as List<Verse>,
                    highlights = values[1] as List<Highlight>,
                    bookmarks = values[2] as List<Bookmark>,
                    notes = values[3] as List<Note>,
                    library = values[4] as List<StudyText>,
                    isRead = values[5] as Boolean,
                )
            }
        }
    }

    val uiState: StateFlow<ReaderUiState> = combine(meta, _dbChecked, contentFlow) { position, dbChecked, loaded ->
        // Uma consulta do capítulo anterior ainda pode estar em trânsito.
        val content = loaded?.takeIf { it.key.bookId == position.book?.bookId && it.key.chapter == position.chapter }
        ReaderUiState(
            resolving = !dbChecked,
            dbEmpty = dbChecked && position.book == null,
            book = position.book,
            chapter = position.chapter,
            chapterCount = position.chapterCount,
            verses = content?.verses.orEmpty(),
            exactMatch = position.exactMatch,
            versesLoaded = content != null,
            highlights = content?.highlights.orEmpty(),
            bookmarks = content?.bookmarks.orEmpty(),
            notes = content?.notes.orEmpty(),
            libraryTexts = content?.library.orEmpty(),
            isChapterRead = content?.isRead == true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderUiState())

    init {
        startResolving()
    }

    // ---------------------------------------------------------------- ações

    /** Alternar destaque: tocar na cor atual remove; outra cor substitui. */
    fun toggleHighlight(verseNumber: Int, colorArgb: Int) {
        val key = currentKey() ?: return
        viewModelScope.launch {
            val current = uiState.value.highlightFor(verseNumber)
            when {
                current == null -> highlightRepository.addHighlight(
                    Highlight(key.bookId, key.chapter, verseNumber, colorArgb.toLong(), System.currentTimeMillis()),
                )
                current.color == colorArgb.toLong() ->
                    highlightRepository.removeHighlight(key.bookId, key.chapter, verseNumber)
                else -> {
                    highlightRepository.removeHighlight(key.bookId, key.chapter, verseNumber)
                    highlightRepository.addHighlight(
                        Highlight(key.bookId, key.chapter, verseNumber, colorArgb.toLong(), System.currentTimeMillis()),
                    )
                }
            }
        }
    }

    fun toggleBookmark(verseNumber: Int) {
        val key = currentKey() ?: return
        viewModelScope.launch {
            if (uiState.value.isBookmarked(verseNumber)) {
                highlightRepository.removeBookmark(key.bookId, key.chapter, verseNumber)
            } else {
                highlightRepository.addBookmark(
                    Bookmark(key.bookId, key.chapter, verseNumber, null, System.currentTimeMillis()),
                )
            }
        }
    }

    fun saveBookmarkLabel(verseNumber: Int, label: String) {
        val existing = uiState.value.bookmarks.firstOrNull { it.verse == verseNumber } ?: return
        viewModelScope.launch {
            highlightRepository.addBookmark(
                Bookmark(
                    bookId = existing.bookId,
                    chapter = existing.chapter,
                    verse = existing.verse,
                    label = label.trim().ifEmpty { null },
                    createdAt = existing.createdAt,
                ),
            )
        }
    }

    /**
     * Salva a nota do próprio [verse] (e não do capítulo em tela, que pode já
     * ter mudado); texto vazio a exclui. Termina mesmo se a tela fechar.
     */
    fun saveNote(verse: Verse, text: String) {
        // UNDISPATCHED: entra na fila na ordem em que foi chamado.
        PalavraVivaApp.applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            highlightRepository.saveNote(verse.bookId, verse.chapter, verse.verse, text)
        }
    }

    fun deleteNote(verse: Verse) = saveNote(verse, "")

    /** Marca o capítulo atual como lido e alimenta o streak diário. */
    fun markChapterAsRead() {
        val key = currentKey() ?: return
        viewModelScope.launch {
            progressRepository.markChapterRead(key.bookId, key.chapter)
            progressRepository.markTodayStreak()
        }
    }

    fun previousChapter() = goToChapter(meta.value.chapter - 1)

    fun nextChapter() = goToChapter(meta.value.chapter + 1)

    private fun goToChapter(target: Int) {
        val book = meta.value.book ?: return
        goTo(book, target)
    }

    fun goTo(book: Book, chapter: Int) {
        closeVerseStudy()
        closeChapterStudy()
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch { selectBook(book, chapter, exactMatch = true) }
    }

    /** Aba Bíblia reaberta: acompanha a última posição lida em outras telas. */
    fun syncTo(bookId: String, chapter: Int) {
        val current = meta.value
        if (!current.exactMatch || (current.book?.bookId == bookId && current.chapter == chapter)) return
        viewModelScope.launch { bibleRepository.book(bookId)?.let { goTo(it, chapter) } }
    }

    private suspend fun selectBook(book: Book, chapter: Int, exactMatch: Boolean) {
        val count = if (book == meta.value.book) meta.value.chapterCount else chapterCountOf(book.bookId)
        meta.value = ReaderMeta(book, count, chapter.coerceIn(1, count.coerceAtLeast(1)), exactMatch)
    }

    /** Total de capítulos de um livro (seletor de livro e capítulo). */
    suspend fun chapterCountOf(bookId: String): Int = bibleRepository.chapterCount(bookId)

    suspend fun hasVerse(bookId: String, chapter: Int, verse: Int): Boolean =
        bibleRepository.versesOnce(bookId, chapter).any { it.verse == verse }

    // ------------------------------------------------------------- estudo

    fun openVerseStudy(verse: Verse) {
        verseStudyJob?.cancel()
        _verseStudyState.value = VerseStudyUiState(verse = verse, loading = true)
        verseStudyJob = viewModelScope.launch {
            val content = studyRepository.verseStudy(verse.bookId, verse.chapter, verse.verse, verse.text)
            _verseStudyState.value = VerseStudyUiState(verse = verse, content = content)
        }
    }

    fun closeVerseStudy() {
        verseStudyJob?.cancel()
        _verseStudyState.value = VerseStudyUiState()
    }

    fun openChapterStudy() {
        val key = currentKey() ?: return
        chapterStudyJob?.cancel()
        _chapterStudyState.value = ChapterStudyUiState(visible = true, loading = true)
        chapterStudyJob = viewModelScope.launch {
            val content = studyRepository.chapterStudy(key.bookId, key.chapter)
            _chapterStudyState.value = ChapterStudyUiState(visible = true, content = content)
        }
    }

    fun closeChapterStudy() {
        chapterStudyJob?.cancel()
        _chapterStudyState.value = ChapterStudyUiState()
    }

    // -------------------------------------------------- biblioteca pessoal

    fun saveLibraryText(text: StudyText) {
        PalavraVivaApp.applicationScope.launch { libraryRepository.save(text) }
    }

    fun deleteLibraryText(id: Long) {
        PalavraVivaApp.applicationScope.launch { libraryRepository.delete(id) }
    }

    /** Reexecuta a resolução do livro (usado pelo fallback de banco vazio). */
    fun retry() {
        if (meta.value.book != null) return
        _dbChecked.value = false
        startResolving()
    }

    // -------------------------------------------------------- resolução

    /**
     * Observa a lista de livros continuamente: resolve o parâmetro recebido e
     * reage caso a importação da Bíblia termine depois da tela estar aberta.
     */
    private fun startResolving() {
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            try {
                bibleRepository.books().collect { all ->
                    if (!meta.value.exactMatch) {
                        val exact = findExactBook(all)
                        if (exact != null) {
                            resolveAttempts = 0
                            closeVerseStudy()
                            closeChapterStudy()
                            selectBook(exact, requestedChapter, exactMatch = true)
                        } else if (meta.value.book == null && all.size >= BIBLE_BOOKS) {
                            resolveBook(all)?.let { selectBook(it, requestedChapter, exactMatch = false) }
                        }
                    }
                    _dbChecked.value = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _dbChecked.value = true // banco inacessível → fallback com retry
                // Exceção com um fallback provisório na tela: sem isso, o livro
                // exato jamais seria aplicado. Tenta retomar a resolução (com
                // limite para não gerar loop infinito num banco quebrado).
                if (meta.value.book != null && !meta.value.exactMatch && resolveAttempts < 5) {
                    resolveAttempts++
                    delay(1_000)
                    startResolving()
                }
            }
        }
    }

    /** Livro que casa o parâmetro recebido exatamente (bookId ou nome normalizado). */
    private fun findExactBook(all: List<Book>): Book? {
        val input = TextNormalizer.normalize(bookInput)
        if (bookInput.trim().equals("jo", ignoreCase = true)) return all.find { it.bookId == "jo" }
        return all.firstOrNull { it.bookId.equals(bookInput.trim(), ignoreCase = true) }
            ?: all.firstOrNull { TextNormalizer.normalize(it.name) == input }
    }

    /**
     * Fallback para um parâmetro desconhecido, só com a Bíblia toda importada:
     * trocar de livro no meio da importação fecharia uma nota em edição.
     */
    private fun resolveBook(all: List<Book>): Book? {
        if (all.isEmpty()) return null
        val input = TextNormalizer.normalize(bookInput)
        return all.firstOrNull { TextNormalizer.normalize(it.name).startsWith(input) }
            ?: all.firstOrNull()
    }

    private fun currentKey(): ChapterKey? =
        meta.value.run { book?.let { ChapterKey(it.bookId, chapter) } }

    companion object {
        private const val BIBLE_BOOKS = 66

        /** Fábrica da tela: cada entrada de navegação cria o seu ViewModel. */
        fun factory(bookInput: String, chapter: Int): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ReaderViewModel(bookInput, chapter) }
            }
    }
}
