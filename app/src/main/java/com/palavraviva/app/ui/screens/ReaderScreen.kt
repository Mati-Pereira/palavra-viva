package com.palavraviva.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.palavraviva.app.data.prefs.ReadingPosition
import com.palavraviva.app.data.prefs.ReadingPrefs
import com.palavraviva.app.data.study.BibleReference
import com.palavraviva.app.ui.Routes
import com.palavraviva.app.ui.reader.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    book: String,
    chapter: Int,
    nav: NavController,
    initialVerse: Int? = null,
    isTab: Boolean = false,
) {
    val vm: ReaderViewModel = viewModel(factory = ReaderViewModel.factory(book, chapter))
    val state by vm.uiState.collectAsState()
    val books by vm.books.collectAsState()
    val verseStudy by vm.verseStudyState.collectAsState()
    val chapterStudy by vm.chapterStudyState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fontSize by remember(context) { ReadingPrefs.fontSize(context) }.collectAsState(ReadingPrefs.DEFAULT_FONT_SIZE)
    var picking by rememberSaveable { mutableStateOf(false) }
    val current = state.book
    val title = "${current?.name ?: book} ${state.chapter}"
    var pendingVerse by rememberSaveable { mutableStateOf(initialVerse) }
    var pendingChapter by rememberSaveable { mutableStateOf<String?>(null) }
    val chapterKey = "${current?.bookId}:${state.chapter}"

    val list = key(chapterKey) { rememberLazyListState() }
    var flashing by remember(chapterKey) { mutableStateOf<Int?>(null) }

    // Reabre o painel (e o texto em edição) se o sistema encerrar o app em segundo plano.
    var studyKey by rememberSaveable { mutableStateOf<String?>(null) }
    var studyRestored by remember { mutableStateOf(false) }
    LaunchedEffect(state.versesLoaded, verseStudy.verse) {
        val open = verseStudy.verse
        when {
            open != null -> {
                studyKey = "${open.bookId}:${open.chapter}:${open.verse}"
                studyRestored = true
            }
            studyRestored -> studyKey = null
            state.versesLoaded -> {
                studyRestored = true
                state.verses.find { "${it.bookId}:${it.chapter}:${it.verse}" == studyKey }?.let(vm::openVerseStudy)
            }
        }
    }

    if (isTab) LaunchedEffect(Unit) { vm.syncTo(book, chapter) }

    fun open(target: BibleReference) {
        picking = false
        if (!isTab && target.book != current) {
            vm.closeVerseStudy()
            nav.navigate(Routes.reader(target.book.bookId, target.chapter, target.verse))
        } else {
            pendingVerse = target.verse ?: 0
            pendingChapter = "${target.book.bookId}:${target.chapter}"
            vm.goTo(target.book, target.chapter)
        }
    }

    LaunchedEffect(chapterKey, state.exactMatch) {
        if (current != null && state.exactMatch) {
            ReadingPrefs.setPosition(context, ReadingPosition(current.bookId, state.chapter))
        }
    }

    LaunchedEffect(chapterKey, state.exactMatch, state.versesLoaded, pendingVerse, pendingChapter) {
        val verse = pendingVerse ?: return@LaunchedEffect
        if (!state.exactMatch || !state.versesLoaded || state.verses.isEmpty()) return@LaunchedEffect
        if (pendingChapter != null && pendingChapter != chapterKey) return@LaunchedEffect
        val index = state.verses.indexOfFirst { it.verse == verse }
        list.scrollToItem(index.coerceAtLeast(0))
        pendingVerse = null
        pendingChapter = null
        flashing = if (index >= 0) verse else null
    }

    LaunchedEffect(flashing) {
        if (flashing != null) {
            delay(1500)
            flashing = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isTab) {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                }
            }
            Row(
                Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                    .clickable(enabled = books.isNotEmpty(), onClickLabel = "Escolher livro e capítulo") { picking = true }
                    .heightIn(min = 48.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = vm::openChapterStudy, enabled = state.verses.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, "Estudo do capítulo")
            }
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                Icon(Icons.Default.Settings, "Ajustes de leitura")
            }
        }

        when {
            !state.resolving && current == null -> BibleNotAvailableNotice(Modifier.weight(1f), vm::retry)
            current == null || !state.versesLoaded -> Box(
                Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = list,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (state.verses.isEmpty()) item { EmptyChapterNotice() }
                    items(state.verses, key = { it.verse }) { verse ->
                        VerseRow(
                            number = verse.verse,
                            text = verse.text,
                            highlightColor = highlightColorOf(state.highlightFor(verse.verse)),
                            isBookmarked = state.isBookmarked(verse.verse),
                            hasNote = state.noteFor(verse.verse) != null,
                            hasLibraryText = state.hasLibraryText(verse.verse),
                            fontSize = fontSize,
                            flashing = verse.verse == flashing,
                            onClick = { vm.openVerseStudy(verse) },
                        )
                    }
                }
                val index = books.indexOf(current)
                val previous = books.getOrNull(index - 1)
                val next = if (index >= 0) books.getOrNull(index + 1) else null
                ReaderBottomBar(
                    hasPrevious = state.chapter > 1 || previous != null,
                    hasNext = state.chapter < state.chapterCount || next != null,
                    isRead = state.isChapterRead,
                    onPrevious = {
                        if (state.chapter > 1) open(BibleReference(current, state.chapter - 1))
                        else if (previous != null) scope.launch {
                            open(BibleReference(previous, vm.chapterCountOf(previous.bookId)))
                        }
                    },
                    onNext = {
                        if (state.chapter < state.chapterCount) open(BibleReference(current, state.chapter + 1))
                        else if (next != null) open(BibleReference(next, 1))
                    },
                    onMarkRead = vm::markChapterAsRead,
                )
            }
        }
    }

    if (picking && current != null) {
        PassagePicker(books, current, state.chapter, vm::chapterCountOf, vm::hasVerse, ::open) { picking = false }
    }
    val studied = verseStudy.verse
    if (current != null && studied != null) {
        // A chave impede que um rascunho restaurado caia em outro versículo.
        key(studied.bookId, studied.chapter, studied.verse) {
            VerseStudySheet(vm, state, verseStudy, current.name, fontSize) { target ->
                books.find { it.bookId == target.bookId }?.let {
                    open(BibleReference(it, target.chapter, target.verseStart))
                }
            }
        }
    }
    if (chapterStudy.visible) {
        ChapterStudySheet(title, chapterStudy, vm::closeChapterStudy)
    }
}

/** Fallback quando a Bíblia ainda não foi importada (primeiro start). */
@Composable
private fun BibleNotAvailableNotice(modifier: Modifier = Modifier, onRetry: () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "A Bíblia ainda não foi carregada",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "O texto bíblico é importado automaticamente no primeiro início do aplicativo. " +
                "Esta tela é atualizada sozinha assim que a importação terminar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = onRetry) { Text("Tentar novamente") }
    }
}

/** Capítulo sem versículos registrados (dados incompletos). */
@Composable
private fun EmptyChapterNotice(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Nada por aqui.", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Este capítulo não possui versículos registrados.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
