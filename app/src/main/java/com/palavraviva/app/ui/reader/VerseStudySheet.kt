package com.palavraviva.app.ui.reader

import kotlinx.coroutines.delay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.palavraviva.app.data.local.StudyText
import com.palavraviva.app.data.local.StudyTextKind
import com.palavraviva.app.data.study.CrossRefTarget
import com.palavraviva.app.ui.common.*
import kotlinx.coroutines.launch

private const val MAX_NOTE_CHARS = 50_000

private enum class StudyTab(val title: String) {
    COMMENTS("Comentários"), PERSONAL("Meus textos"), REFERENCES("Referências"), DICTIONARY("Dicionário")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun VerseStudySheet(
    vm: ReaderViewModel,
    reader: ReaderUiState,
    study: VerseStudyUiState,
    bookName: String,
    fontSize: Float,
    onOpenReference: (CrossRefTarget) -> Unit,
) {
    val verse = study.verse ?: return
    val number = verse.verse
    val reference = "$bookName ${verse.chapter}:$number"
    val content = study.content
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val focus = LocalFocusManager.current
    val note = reader.noteFor(number)
    val texts = reader.libraryFor(number)
    var tab by rememberSaveable { mutableStateOf(StudyTab.COMMENTS) }
    var focusNote by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    fun saveNote() {
        val changed = draft ?: return
        if (changed.trim() != note?.text.orEmpty()) vm.saveNote(verse, changed)
    }

    // Salva durante a digitação e ao sair: a nota sobrevive a rotação e a encerramento.
    val latestSave by rememberUpdatedState { saveNote() }
    LaunchedEffect(draft) {
        if (draft != null) {
            delay(600)
            latestSave()
        }
    }
    DisposableEffect(Unit) { onDispose { latestSave() } }

    fun close() {
        saveNote()
        vm.closeVerseStudy()
    }

    fun selectTab(selected: StudyTab, editNote: Boolean = false) {
        focus.clearFocus()
        tab = selected
        focusNote = editNote
        scope.launch { list.scrollToItem(1) }
    }

    fun label(text: StudyText) = formatPassageLabel(
        text.bookId, text.chapter, text.verseStart, text.verseEnd, mapOf(verse.bookId to bookName),
    )

    ModalBottomSheet(
        onDismissRequest = ::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SheetHeading("Estudo do versículo", reference, ::close)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    ScriptureText(verse.text, fontSize)
                    VerseActions(verse, reference, reader, vm) { selectTab(StudyTab.PERSONAL, editNote = true) }
                }
            }
            stickyHeader {
                ScrollableTabRow(
                    selectedTabIndex = tab.ordinal,
                    edgePadding = 0.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    StudyTab.entries.forEach { section ->
                        val count = when (section) {
                            StudyTab.COMMENTS -> content.commentaries.size
                            StudyTab.REFERENCES -> content.crossReferences.size
                            StudyTab.DICTIONARY -> content.dictionary.size
                            StudyTab.PERSONAL -> texts.size + if (note == null) 0 else 1
                        }
                        val suffix = if (study.loading && section != StudyTab.PERSONAL) "" else " ($count)"
                        Tab(
                            selected = tab == section,
                            onClick = { selectTab(section) },
                            text = { Text(section.title + suffix) },
                        )
                    }
                }
            }
            if (study.loading && tab != StudyTab.PERSONAL) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else when (tab) {
                StudyTab.COMMENTS -> {
                    if (content.commentaries.isEmpty()) {
                        item {
                            EmptyHint(
                                "Sem comentários para este versículo",
                                "O acervo não inclui um comentário para esta passagem. " +
                                    "Consulte Referências e Dicionário ou registre uma reflexão em Meus textos.",
                            )
                        }
                    }
                    items(content.commentaries, key = { it.commentary.id }) { CommentaryCard(it) }
                    questions(content.questions)
                }
                StudyTab.REFERENCES -> {
                    if (content.crossReferences.isEmpty()) {
                        item { EmptyHint("Sem referências cruzadas", "O acervo não indica passagens relacionadas a este versículo.") }
                    }
                    items(content.crossReferences) { item ->
                        OutlinedCard(
                            onClick = {
                                saveNote()
                                onOpenReference(item.target)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Abrir passagem")
                                }
                                ScriptureText(item.text, fontSize)
                            }
                        }
                    }
                }
                StudyTab.DICTIONARY -> {
                    if (content.dictionary.isEmpty()) {
                        item { EmptyHint("Nenhum verbete encontrado", "O dicionário não identificou termos neste versículo.") }
                    }
                    items(content.dictionary, key = { it.entryKey }) { DictionaryCard(it) }
                }
                StudyTab.PERSONAL -> {
                    item(key = "note") {
                        val requester = remember { FocusRequester() }
                        LaunchedEffect(focusNote) {
                            if (focusNote) {
                                requester.requestFocus()
                                focusNote = false
                            }
                        }
                        Column {
                            OutlinedTextField(
                                value = draft ?: note?.text.orEmpty(),
                                onValueChange = { draft = it.take(MAX_NOTE_CHARS) },
                                modifier = Modifier.fillMaxWidth().focusRequester(requester),
                                label = { Text("Minha nota") },
                                minLines = 2,
                                maxLines = 6,
                                supportingText = { Text("A nota é salva automaticamente.") },
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (note != null) {
                                    TextButton(onClick = {
                                        draft = null
                                        vm.deleteNote(verse)
                                    }) { Text("Excluir nota") }
                                }
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = { editingId = 0L },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Adicionar texto")
                        }
                    }
                    if (texts.isEmpty()) {
                        item { EmptyHint("Nenhum texto vinculado", "Adicione um comentário, uma citação ou um texto importante.") }
                    }
                    items(texts, key = { "text-${it.id}" }) { text ->
                        StudyTextCard(text, label(text), onClick = { editingId = text.id })
                    }
                }
            }
        }
        HorizontalDivider()
        TextButton(
            onClick = { searchOnWeb(context, "$reference comentário bíblico") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Filled.Public, null)
            Spacer(Modifier.width(8.dp))
            Text("Pesquisar na internet")
        }
    }

    editingId?.let { id ->
        val initial = if (id == 0L) {
            StudyText(
                kind = StudyTextKind.COMMENTARY.name,
                title = "", author = null, source = null, body = "",
                bookId = verse.bookId, chapter = verse.chapter, verseStart = number, verseEnd = null,
                createdAt = 0, editedAt = 0,
            )
        } else texts.find { it.id == id } ?: return@let
        StudyTextEditor(
            initial = initial,
            passageLabel = label(initial),
            onSave = { vm.saveLibraryText(it); editingId = null },
            onDelete = if (id == 0L) null else ({ vm.deleteLibraryText(id); editingId = null }),
            onDismiss = { editingId = null },
        )
    }
}
