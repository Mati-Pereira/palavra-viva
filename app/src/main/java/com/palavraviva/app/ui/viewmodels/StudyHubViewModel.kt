package com.palavraviva.app.ui.viewmodels

import com.palavraviva.app.PalavraVivaApp
import kotlinx.coroutines.flow.map
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.palavraviva.app.data.local.Bookmark
import com.palavraviva.app.data.local.Highlight
import com.palavraviva.app.data.local.Note
import com.palavraviva.app.data.local.StudyText
import com.palavraviva.app.data.local.StudyTextKind
import com.palavraviva.app.data.local.VerseSearchResult
import com.palavraviva.app.data.repositories.BibleRepository
import com.palavraviva.app.data.repositories.CommentaryItem
import com.palavraviva.app.data.repositories.HighlightRepository
import com.palavraviva.app.data.repositories.LibraryRepository
import com.palavraviva.app.data.repositories.StudyRepository
import com.palavraviva.app.data.study.DictionaryEntry
import com.palavraviva.app.data.study.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class NoteItemUi(
    val note: Note,
    val reference: String,
    val verseText: String,
)

data class HighlightItemUi(
    val highlight: Highlight,
    val reference: String,
    val verseText: String,
)

data class BookmarkItemUi(
    val bookmark: Bookmark,
    val reference: String,
    val verseText: String,
)

/** Estado unificado da aba Estudo (Buscar · Dicionário · Biblioteca · Caderno). */
data class StudyHubUiState(
    val searchQuery: String = "",
    val searching: Boolean = false,
    val verseResults: List<VerseSearchResult> = emptyList(),
    val commentaryResults: List<CommentaryItem> = emptyList(),
    val dictionaryQuery: String = "",
    val dictionaryCategory: String? = null,
    val dictionaryLoading: Boolean = true,
    val dictionaryCategories: List<String> = emptyList(),
    val dictionaryEntries: List<DictionaryEntry> = emptyList(),
    val libraryQuery: String = "",
    val libraryKind: StudyTextKind? = null,
    val allLibraryTexts: List<StudyText> = emptyList(),
    val libraryTexts: List<StudyText> = emptyList(),
    val notes: List<NoteItemUi> = emptyList(),
    val highlights: List<HighlightItemUi> = emptyList(),
    val bookmarks: List<BookmarkItemUi> = emptyList(),
    val bookNames: Map<String, String> = emptyMap(),
) {
    fun bookName(bookId: String): String = bookNames[bookId] ?: bookId.uppercase()
}

/** O SQLite recusa padrões LIKE enormes; ninguém digita mais que isso. */
private const val MAX_QUERY = 200

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class StudyHubViewModel(
    private val bible: BibleRepository,
    highlights: HighlightRepository,
    private val study: StudyRepository,
    private val library: LibraryRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _searching = MutableStateFlow(false)

    private val _dictionaryQuery = MutableStateFlow("")
    private val _dictionaryCategory = MutableStateFlow<String?>(null)
    private val _dictionaryLoading = MutableStateFlow(true)

    private val _libraryQuery = MutableStateFlow("")
    private val _libraryKind = MutableStateFlow<StudyTextKind?>(null)

    private val chapterCacheLock = Mutex()
    private val chapterCache = mutableMapOf<Pair<String, Int>, Map<Int, String>>()

    private val bookNamesFlow: Flow<Map<String, String>> = bible.books()
        .mapLatest { list -> list.associate { it.bookId to it.name } }

    // Busca em paralelo em versículos e comentários (sem travar a UI).
    private val searchBundleFlow: Flow<Pair<List<VerseSearchResult>, List<CommentaryItem>>> =
        // O total de livros refaz a busca enquanto a primeira importação avança.
        combine(_searchQuery, bible.books().map { it.size }.distinctUntilChanged()) { query, _ -> query }
        .debounce(240)
        .mapLatest { query ->
            val trimmed = query.trim()
            if (TextNormalizer.normalize(trimmed).length < 2) {
                _searching.value = false
                emptyList<VerseSearchResult>() to emptyList()
            } else {
                _searching.value = true
                try {
                    coroutineScope {
                        val verses = async { bible.searchVerses(trimmed) }
                        val commentaries = async(Dispatchers.IO) { study.searchCommentaries(trimmed) }
                        verses.await() to commentaries.await()
                    }
                } finally {
                    _searching.value = false
                }
            }
        }
        .onStart { emit(emptyList<VerseSearchResult>() to emptyList()) }

    // Categorias mais populosas primeiro (Palavras, Nomes e lugares, Conceitos...).
    private val dictionaryCategoriesFlow: Flow<List<String>> = flow {
        val entries = study.searchDictionary("")
        val categories = entries
            .map { it.category.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { TextNormalizer.normalize(it.key) })
            .map { it.key }
        emit(categories)
    }.flowOn(Dispatchers.Default)

    private val dictionaryMatchesFlow: Flow<List<DictionaryEntry>> = _dictionaryQuery
        .debounce(160)
        .distinctUntilChanged()
        .mapLatest { query ->
            _dictionaryLoading.value = true
            try {
                study.searchDictionary(query)
            } finally {
                _dictionaryLoading.value = false
            }
        }
        .onStart { emit(emptyList()) }

    private val dictionaryEntriesFlow: Flow<List<DictionaryEntry>> = combine(
        dictionaryMatchesFlow,
        _dictionaryCategory,
    ) { entries, category ->
        if (category == null) entries else entries.filter { it.category == category }
    }.flowOn(Dispatchers.Default)

    private val libraryBundleFlow: Flow<LibraryBundle> = combine(
        library.all(),
        _libraryQuery,
        _libraryKind,
        bookNamesFlow,
    ) { all, query, kind, names ->
        val q = TextNormalizer.normalize(query)
        val filtered = all.filter { item ->
            val matchesKind = kind == null || item.kindType == kind
            if (!matchesKind) return@filter false
            if (q.isEmpty()) return@filter true
            val bookName = item.bookId?.let { names[it] }.orEmpty()
            q in TextNormalizer.normalize(item.title) ||
                q in TextNormalizer.normalize(item.body) ||
                q in TextNormalizer.normalize(item.author.orEmpty()) ||
                q in TextNormalizer.normalize(item.source.orEmpty()) ||
                q in TextNormalizer.normalize(bookName)
        }
        LibraryBundle(all = all, filtered = filtered)
    }.flowOn(Dispatchers.Default)

    private val notebookFlow: Flow<NotebookBundle> = combine(
        highlights.allNotes(),
        highlights.allHighlights(),
        highlights.bookmarks(),
        bookNamesFlow,
    ) { notes, allHighlights, bookmarks, names ->
        val chaptersNeeded = buildSet {
            notes.forEach { add(it.bookId to it.chapter) }
            allHighlights.forEach { add(it.bookId to it.chapter) }
            bookmarks.forEach { add(it.bookId to it.chapter) }
        }
        val versesByChapter = loadChapters(chaptersNeeded)

        NotebookBundle(
            notes = notes.map { note ->
                val bookName = names[note.bookId] ?: note.bookId.uppercase()
                NoteItemUi(
                    note = note,
                    reference = "$bookName ${note.chapter}:${note.verse}",
                    verseText = versesByChapter[note.bookId to note.chapter]?.get(note.verse).orEmpty(),
                )
            },
            highlights = allHighlights.map { hl ->
                val bookName = names[hl.bookId] ?: hl.bookId.uppercase()
                HighlightItemUi(
                    highlight = hl,
                    reference = "$bookName ${hl.chapter}:${hl.verse}",
                    verseText = versesByChapter[hl.bookId to hl.chapter]?.get(hl.verse).orEmpty(),
                )
            },
            bookmarks = bookmarks.map { bm ->
                val bookName = names[bm.bookId] ?: bm.bookId.uppercase()
                BookmarkItemUi(
                    bookmark = bm,
                    reference = "$bookName ${bm.chapter}:${bm.verse}",
                    verseText = versesByChapter[bm.bookId to bm.chapter]?.get(bm.verse).orEmpty(),
                )
            },
            bookNames = names,
        )
    }

    private val searchStateFlow = combine(_searchQuery, _searching, searchBundleFlow) { q, loading, pair ->
        SearchBundle(q, loading, pair.first, pair.second)
    }

    private val dictionaryStateFlow = combine(
        _dictionaryQuery,
        _dictionaryCategory,
        _dictionaryLoading,
        dictionaryCategoriesFlow.onStart { emit(emptyList()) },
        dictionaryEntriesFlow,
    ) { q, cat, loading, categories, entries ->
        DictionaryBundle(q, cat, loading, categories, entries)
    }

    private val libraryStateFlow = combine(
        _libraryQuery,
        _libraryKind,
        libraryBundleFlow,
    ) { q, kind, bundle ->
        LibraryStateBundle(q, kind, bundle.all, bundle.filtered)
    }

    val uiState: StateFlow<StudyHubUiState> = combine(
        searchStateFlow,
        dictionaryStateFlow,
        libraryStateFlow,
        notebookFlow,
    ) { search, dict, lib, notebook ->
        StudyHubUiState(
            searchQuery = search.query,
            searching = search.searching,
            verseResults = search.verses,
            commentaryResults = search.commentaries,
            dictionaryQuery = dict.query,
            dictionaryCategory = dict.category,
            dictionaryLoading = dict.loading,
            dictionaryCategories = dict.categories,
            dictionaryEntries = dict.entries,
            libraryQuery = lib.query,
            libraryKind = lib.kind,
            allLibraryTexts = lib.all,
            libraryTexts = lib.filtered,
            notes = notebook.notes,
            highlights = notebook.highlights,
            bookmarks = notebook.bookmarks,
            bookNames = notebook.bookNames,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudyHubUiState(),
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query.take(MAX_QUERY)
    }

    fun onDictionaryQueryChange(query: String) {
        _dictionaryQuery.value = query
    }

    fun onDictionaryCategorySelect(category: String?) {
        _dictionaryCategory.value = category
    }

    fun onLibraryQueryChange(query: String) {
        _libraryQuery.value = query
    }

    fun onLibraryKindSelect(kind: StudyTextKind?) {
        _libraryKind.value = kind
    }

    fun saveLibraryText(text: StudyText) {
        PalavraVivaApp.applicationScope.launch {
            library.save(text)
        }
    }

    fun deleteLibraryText(id: Long) {
        PalavraVivaApp.applicationScope.launch {
            library.delete(id)
        }
    }

    /** Busca em cache os versículos dos capítulos presentes no Caderno. */
    private suspend fun loadChapters(
        keys: Set<Pair<String, Int>>,
    ): Map<Pair<String, Int>, Map<Int, String>> = withContext(Dispatchers.IO) {
        val result = mutableMapOf<Pair<String, Int>, Map<Int, String>>()
        val missing = chapterCacheLock.withLock {
            keys.filter { key ->
                val cached = chapterCache[key]
                if (cached != null) {
                    result[key] = cached
                    false
                } else {
                    true
                }
            }
        }
        if (missing.isNotEmpty()) {
            val loaded = missing.associateWith { (bookId, chapter) ->
                bible.versesOnce(bookId, chapter).associate { it.verse to it.text }
            }
            chapterCacheLock.withLock {
                loaded.forEach { (key, map) ->
                    // Não guarda capítulo vazio caso a importação inicial ainda não tenha terminado.
                    if (map.isNotEmpty()) chapterCache[key] = map
                    result[key] = map
                }
            }
        }
        result
    }

    private data class SearchBundle(
        val query: String,
        val searching: Boolean,
        val verses: List<VerseSearchResult>,
        val commentaries: List<CommentaryItem>,
    )

    private data class DictionaryBundle(
        val query: String,
        val category: String?,
        val loading: Boolean,
        val categories: List<String>,
        val entries: List<DictionaryEntry>,
    )

    private data class LibraryBundle(
        val all: List<StudyText>,
        val filtered: List<StudyText>,
    )

    private data class LibraryStateBundle(
        val query: String,
        val kind: StudyTextKind?,
        val all: List<StudyText>,
        val filtered: List<StudyText>,
    )

    private data class NotebookBundle(
        val notes: List<NoteItemUi>,
        val highlights: List<HighlightItemUi>,
        val bookmarks: List<BookmarkItemUi>,
        val bookNames: Map<String, String>,
    )
}
