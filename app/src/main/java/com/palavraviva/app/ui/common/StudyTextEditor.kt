package com.palavraviva.app.ui.common

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.palavraviva.app.PalavraVivaApp
import com.palavraviva.app.data.local.Book
import com.palavraviva.app.data.local.StudyText
import com.palavraviva.app.data.local.StudyTextKind
import com.palavraviva.app.data.study.TextNormalizer

/**
 * Editor de tela cheia para criar (id = 0) ou editar um texto da biblioteca.
 * [passageLabel] descreve a passagem já vinculada em [initial] ("João 3:16").
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudyTextEditor(
    initial: StudyText,
    passageLabel: String?,
    onSave: (StudyText) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val gold = readableGold()
    val booksFlow = remember { PalavraVivaApp.bibleRepository.books() }
    val books by booksFlow.collectAsState(initial = emptyList())
    val bookNames = remember(books) { books.associate { it.bookId to it.name } }

    var kindName by rememberSaveable(initial.id) { mutableStateOf(initial.kindType.name) }
    var title by rememberSaveable(initial.id) { mutableStateOf(initial.title) }
    val context = LocalContext.current
    var body by rememberSaveable(initial.id, saver = remember(context) { draftSaver(context) }) {
        mutableStateOf(initial.body)
    }
    var author by rememberSaveable(initial.id) { mutableStateOf(initial.author.orEmpty()) }
    var source by rememberSaveable(initial.id) { mutableStateOf(initial.source.orEmpty()) }

    var bookId by rememberSaveable(initial.id) { mutableStateOf(initial.bookId) }
    var chapter by rememberSaveable(initial.id) { mutableStateOf(initial.chapter) }
    var verseStart by rememberSaveable(initial.id) { mutableStateOf(initial.verseStart) }
    var verseEnd by rememberSaveable(initial.id) { mutableStateOf(initial.verseEnd) }

    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showPassagePicker by rememberSaveable { mutableStateOf(false) }

    val selectedKind = StudyTextKind.fromName(kindName)
    val canSave = body.isNotBlank()

    val hasChanges = kindName != initial.kindType.name ||
        title.trim() != initial.title.trim() ||
        body.trim() != initial.body.trim() ||
        author.trim() != initial.author.orEmpty().trim() ||
        source.trim() != initial.source.orEmpty().trim() ||
        bookId != initial.bookId ||
        chapter != initial.chapter ||
        verseStart != initial.verseStart ||
        verseEnd != initial.verseEnd

    fun requestClose() {
        if (hasChanges) showDiscardDialog = true else onDismiss()
    }

    val currentPassageLabel = remember(
        bookId, chapter, verseStart, verseEnd, bookNames, initial, passageLabel,
    ) {
        val unchangedPassage = bookId == initial.bookId &&
            chapter == initial.chapter &&
            verseStart == initial.verseStart &&
            verseEnd == initial.verseEnd
        if (unchangedPassage && !passageLabel.isNullOrBlank()) {
            passageLabel
        } else {
            formatPassageLabel(bookId, chapter, verseStart, verseEnd, bookNames)
        }
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding(),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        navigationIcon = {
                            IconButton(onClick = ::requestClose) {
                                Icon(Icons.Filled.Close, contentDescription = "Fechar editor")
                            }
                        },
                        title = {
                            Text(
                                text = if (initial.id == 0L) "Novo texto" else "Editar texto",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        actions = {
                            if (onDelete != null) {
                                IconButton(onClick = { showDeleteDialog = true }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Excluir texto",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    val cleanBody = body.trim()
                                    val resolvedTitle = title.trim().ifBlank { fallbackTitle(cleanBody) }
                                    onSave(
                                        initial.copy(
                                            kind = selectedKind.name,
                                            title = resolvedTitle,
                                            author = author.trim().ifBlank { null },
                                            source = source.trim().ifBlank { null },
                                            body = cleanBody,
                                            bookId = bookId,
                                            chapter = chapter,
                                            verseStart = verseStart,
                                            verseEnd = verseEnd,
                                        ),
                                    )
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text("Salvar", fontWeight = FontWeight.Bold)
                            }
                        },
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Tipo de registro
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "TIPO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StudyTextKind.entries.forEach { kind ->
                                FilterChip(
                                    selected = selectedKind == kind,
                                    onClick = { kindName = kind.name },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = iconForKind(kind),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    label = { Text(kind.label) },
                                )
                            }
                        }
                    }

                    // Título (opcional; usa o início do texto se ficar vazio)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Título (opcional)") },
                        placeholder = {
                            Text(
                                when (selectedKind) {
                                    StudyTextKind.COMMENTARY -> "Ex.: A graça que transforma"
                                    StudyTextKind.QUOTE -> "Ex.: Sobre a humildade"
                                    StudyTextKind.TEXT -> "Ex.: Esboço de estudo"
                                },
                            )
                        },
                        supportingText = { Text("Se ficar em branco, usamos as primeiras palavras do texto.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Corpo do texto (obrigatório)
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(MAX_TEXT_CHARS) },
                        label = {
                            Text(
                                when (selectedKind) {
                                    StudyTextKind.COMMENTARY -> "Comentário"
                                    StudyTextKind.QUOTE -> "Citação"
                                    StudyTextKind.TEXT -> "Texto"
                                },
                            )
                        },
                        placeholder = {
                            Text(
                                when (selectedKind) {
                                    StudyTextKind.COMMENTARY -> "Escreva suas observações, contexto ou aplicação…"
                                    StudyTextKind.QUOTE -> "Transcreva a citação de outro autor…"
                                    StudyTextKind.TEXT -> "Guarde aqui um trecho, resumo ou oração…"
                                },
                            )
                        },
                        minLines = 5,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Autor e fonte — destacados quando é Citação de autor
                    if (selectedKind == StudyTextKind.QUOTE) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, gold.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "AUTORIA DA CITAÇÃO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = gold,
                                )
                                AuthorAndSourceFields(
                                    author = author,
                                    source = source,
                                    onAuthorChange = { author = it },
                                    onSourceChange = { source = it },
                                    emphasised = true,
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "AUTOR E FONTE (OPCIONAL)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            AuthorAndSourceFields(
                                author = author,
                                source = source,
                                onAuthorChange = { author = it },
                                onSourceChange = { source = it },
                                emphasised = false,
                            )
                        }
                    }

                    // Passagem bíblica vinculada
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "PASSAGEM BÍBLICA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = if (currentPassageLabel != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = currentPassageLabel ?: "Nenhuma passagem vinculada",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (currentPassageLabel != null) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { showPassagePicker = true },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(if (currentPassageLabel == null) "Vincular passagem" else "Alterar passagem")
                                }
                                if (currentPassageLabel != null) {
                                    TextButton(
                                        onClick = {
                                            bookId = null
                                            chapter = null
                                            verseStart = null
                                            verseEnd = null
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Remover", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Descartar alterações?") },
            text = { Text("Você tem alterações não salvas neste texto. Deseja sair mesmo assim?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    },
                ) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Continuar editando")
                }
            },
        )
    }

    if (showDeleteDialog && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Excluir texto?") },
            text = { Text("Este texto será removido da sua biblioteca pessoal. Esta ação não pode ser desfeita.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (showPassagePicker) {
        PassagePickerDialog(
            books = books,
            initialBookId = bookId,
            initialChapter = chapter,
            initialVerseStart = verseStart,
            initialVerseEnd = verseEnd,
            onConfirm = { pickedBook, pickedChapter, pickedStart, pickedEnd ->
                bookId = pickedBook
                chapter = pickedChapter
                verseStart = pickedStart
                verseEnd = pickedEnd
                showPassagePicker = false
            },
            onDismiss = { showPassagePicker = false },
        )
    }
}

@Composable
private fun AuthorAndSourceFields(
    author: String,
    source: String,
    onAuthorChange: (String) -> Unit,
    onSourceChange: (String) -> Unit,
    emphasised: Boolean,
) {
    OutlinedTextField(
        value = author,
        onValueChange = onAuthorChange,
        label = { Text(if (emphasised) "Autor" else "Autor (opcional)") },
        placeholder = { Text("Ex.: C. S. Lewis, Agostinho, Spurgeon") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = source,
        onValueChange = onSourceChange,
        label = { Text(if (emphasised) "Fonte ou obra" else "Fonte ou obra (opcional)") },
        placeholder = { Text("Ex.: Cristianismo Puro e Simples, cap. 4") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassagePickerDialog(
    books: List<Book>,
    initialBookId: String?,
    initialChapter: Int?,
    initialVerseStart: Int?,
    initialVerseEnd: Int?,
    onConfirm: (bookId: String, chapter: Int, verseStart: Int?, verseEnd: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    // 0 = escolher livro, 1 = escolher capítulo e versículos
    var step by rememberSaveable { mutableIntStateOf(if (initialBookId != null) 1 else 0) }
    var search by rememberSaveable { mutableStateOf("") }
    var testament by rememberSaveable { mutableStateOf("TODOS") }
    var pickedBookId by rememberSaveable { mutableStateOf(initialBookId) }
    var pickedChapter by rememberSaveable { mutableIntStateOf(initialChapter ?: 1) }
    var wholeChapter by rememberSaveable { mutableStateOf(initialVerseStart == null) }
    var startInput by rememberSaveable { mutableStateOf(initialVerseStart?.toString().orEmpty()) }
    var endInput by rememberSaveable {
        mutableStateOf(
            if (initialVerseEnd != null && initialVerseEnd != initialVerseStart) initialVerseEnd.toString() else "",
        )
    }

    var chapterCount by remember { mutableIntStateOf(1) }
    var maxVerse by remember { mutableIntStateOf(0) }

    LaunchedEffect(pickedBookId) {
        val id = pickedBookId ?: return@LaunchedEffect
        val count = PalavraVivaApp.bibleRepository.chapterCount(id).coerceAtLeast(1)
        chapterCount = count
        if (pickedChapter > count) pickedChapter = 1
    }

    LaunchedEffect(pickedBookId, pickedChapter) {
        val id = pickedBookId ?: return@LaunchedEffect
        val verses = PalavraVivaApp.bibleRepository.versesOnce(id, pickedChapter)
        maxVerse = verses.maxOfOrNull { it.verse } ?: 0
    }

    val pickedBook = remember(books, pickedBookId) { books.firstOrNull { it.bookId == pickedBookId } }
    val filteredBooks = remember(books, search, testament) {
        val q = TextNormalizer.normalize(search)
        books.filter { book ->
            (testament == "TODOS" || book.testament == testament) &&
                (q.isEmpty() || q in TextNormalizer.normalize(book.name))
        }
    }

    val parsedStart = startInput.toIntOrNull()?.takeIf { it >= 1 && (maxVerse == 0 || it <= maxVerse) }
    val parsedEndRaw = endInput.toIntOrNull()
    val parsedEnd = when {
        endInput.isBlank() -> parsedStart
        parsedEndRaw != null && parsedStart != null && parsedEndRaw >= parsedStart &&
            (maxVerse == 0 || parsedEndRaw <= maxVerse) -> parsedEndRaw
        else -> null
    }
    val verseInputValid = wholeChapter || (parsedStart != null && (endInput.isBlank() || parsedEnd != null))

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (step == 0) "Escolher livro" else (pickedBook?.name ?: "Escolher passagem"),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (step == 1) {
                        TextButton(
                            onClick = { step = 0 },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Trocar livro")
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (step == 0) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Filtrar livro (ex.: Salmos, João)") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(onClick = { search = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Limpar filtro")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("TODOS" to "Todos", "AT" to "Antigo", "NT" to "Novo").forEach { (key, label) ->
                            FilterChip(
                                selected = testament == key,
                                onClick = { testament = key },
                                label = { Text(label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (books.isEmpty()) {
                        Text(
                            text = "Carregando livros da Bíblia…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .heightIn(max = 340.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(filteredBooks, key = { it.bookId }) { book ->
                                val selected = book.bookId == pickedBookId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            if (pickedBookId != book.bookId) {
                                                pickedBookId = book.bookId
                                                pickedChapter = 1
                                                wholeChapter = true
                                                startInput = ""
                                                endInput = ""
                                            }
                                            step = 1
                                        }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = book.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 15.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = book.testament,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "CAPÍTULO (1 A $chapterCount)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            (1..chapterCount).forEach { ch ->
                                val selected = ch == pickedChapter
                                Surface(
                                    onClick = {
                                        pickedChapter = ch
                                        startInput = ""
                                        endInput = ""
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.background
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    ),
                                    modifier = Modifier
                                        .size(48.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = ch.toString(),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "VERSÍCULOS (OPCIONAL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = wholeChapter,
                                onClick = { wholeChapter = true },
                                label = { Text("Capítulo inteiro") },
                            )
                            FilterChip(
                                selected = !wholeChapter,
                                onClick = { wholeChapter = false },
                                label = { Text("Versículos específicos") },
                            )
                        }

                        if (!wholeChapter) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = startInput,
                                    onValueChange = { value ->
                                        startInput = value.filter { it.isDigit() }.take(3)
                                    },
                                    label = { Text("Do versículo") },
                                    placeholder = { Text("1") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = startInput.isNotBlank() && parsedStart == null,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = endInput,
                                    onValueChange = { value ->
                                        endInput = value.filter { it.isDigit() }.take(3)
                                    },
                                    label = { Text("Até (opcional)") },
                                    placeholder = { Text(startInput.ifBlank { "1" }) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = endInput.isNotBlank() && parsedEnd == null,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (maxVerse > 0) {
                                Text(
                                    text = "Este capítulo tem versículos de 1 a $maxVerse.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancelar")
                    }
                    if (step == 1) {
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val id = pickedBookId ?: return@Button
                                if (wholeChapter) {
                                    onConfirm(id, pickedChapter, null, null)
                                } else if (parsedStart != null) {
                                    onConfirm(id, pickedChapter, parsedStart, parsedEnd?.takeIf { it > parsedStart })
                                }
                            },
                            enabled = pickedBookId != null && verseInputValid,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Confirmar")
                        }
                    }
                }
            }
        }
    }
}

/** Gera título curto a partir das primeiras palavras do texto quando o usuário deixa o título vazio. */
private fun fallbackTitle(body: String): String {
    val cleaned = body.trim().replace(Regex("\\s+"), " ")
    if (cleaned.length <= 48) return cleaned
    val cut = cleaned.take(48)
    val lastSpace = cut.lastIndexOf(' ')
    return (if (lastSpace >= 20) cut.take(lastSpace) else cut)
        .trimEnd(',', '.', ';', ':', '—', '-') + "…"
}
