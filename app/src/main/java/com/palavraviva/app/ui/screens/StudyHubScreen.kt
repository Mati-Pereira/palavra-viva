package com.palavraviva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.palavraviva.app.PalavraVivaApp
import com.palavraviva.app.data.local.StudyText
import com.palavraviva.app.data.local.StudyTextKind
import com.palavraviva.app.data.local.VerseSearchResult
import com.palavraviva.app.data.repositories.CommentaryItem
import com.palavraviva.app.ui.Routes
import com.palavraviva.app.ui.common.CommentaryCard
import com.palavraviva.app.ui.common.DictionaryCard
import com.palavraviva.app.ui.common.EmptyHint
import com.palavraviva.app.ui.common.StudyTextCard
import com.palavraviva.app.ui.common.StudyTextEditor
import com.palavraviva.app.ui.common.formatPassageLabel
import com.palavraviva.app.ui.common.readableGold
import com.palavraviva.app.ui.common.searchOnWeb
import com.palavraviva.app.ui.viewmodels.BookmarkItemUi
import com.palavraviva.app.ui.viewmodels.HighlightItemUi
import com.palavraviva.app.ui.viewmodels.NoteItemUi
import com.palavraviva.app.ui.viewmodels.StudyHubSection
import com.palavraviva.app.ui.viewmodels.StudyHubTab
import com.palavraviva.app.ui.viewmodels.StudyHubUiState
import com.palavraviva.app.ui.viewmodels.StudyHubViewModel

/**
 * Central de Estudos 100% offline:
 * 1. Buscar (versículos da Bíblia e comentários de estudo)
 * 2. Dicionário bíblico (~1.100 verbetes)
 * 3. Biblioteca pessoal (comentários, citações e textos do usuário)
 * 4. Caderno (notas, destaques e marcadores com texto do versículo)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyHubScreen(nav: NavController) {
    val vm: StudyHubViewModel = viewModel {
        StudyHubViewModel(
            PalavraVivaApp.bibleRepository,
            PalavraVivaApp.highlightRepository,
            PalavraVivaApp.studyRepository,
            PalavraVivaApp.libraryRepository,
        )
    }
    val state by vm.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(StudyHubTab.SEARCH.ordinal) }

    // Atalhos da tela inicial podem pedir abertura direta em uma seção específica.
    val pendingTab by StudyHubSection.pending.collectAsState()
    LaunchedEffect(pendingTab) {
        pendingTab?.let { tab ->
            selectedTab = tab.ordinal
            StudyHubSection.consume()
        }
    }

    // "new" para criar; "edit:<id>" para editar um texto salvo (sobrevive à rotação).
    var editorTarget by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 8.dp),
        ) {
            Text("Estudo", style = MaterialTheme.typography.titleLarge)
            Text(
                "Busca bíblica, dicionário, sua biblioteca e caderno offline",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            StudyHubTab.entries.forEachIndexed { index, tab ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(tab.label, maxLines = 1) },
                )
            }
        }

        when (StudyHubTab.entries[selectedTab]) {
            StudyHubTab.SEARCH -> SearchSection(
                state = state,
                onQueryChange = vm::onSearchQueryChange,
                onOpenVerse = { bookId, chapter, verse ->
                    nav.navigate(Routes.reader(bookId, chapter, verse))
                },
            )

            StudyHubTab.DICTIONARY -> DictionarySection(
                state = state,
                onQueryChange = vm::onDictionaryQueryChange,
                onCategorySelect = vm::onDictionaryCategorySelect,
            )

            StudyHubTab.LIBRARY -> LibrarySection(
                state = state,
                onQueryChange = vm::onLibraryQueryChange,
                onKindSelect = vm::onLibraryKindSelect,
                onAddClick = { editorTarget = "new" },
                onEditClick = { text -> editorTarget = "edit:${text.id}" },
            )

            StudyHubTab.NOTEBOOK -> NotebookSection(
                state = state,
                onOpenVerse = { bookId, chapter, verse ->
                    nav.navigate(Routes.reader(bookId, chapter, verse))
                },
            )
        }
    }

    val target = editorTarget
    if (target != null) {
        val editing = when {
            target == "new" -> StudyText(
                id = 0L,
                kind = (state.libraryKind ?: StudyTextKind.COMMENTARY).name,
                title = "",
                author = null,
                source = null,
                body = "",
                bookId = null,
                chapter = null,
                verseStart = null,
                verseEnd = null,
                createdAt = 0L,
                editedAt = 0L,
            )
            target.startsWith("edit:") -> {
                val id = target.removePrefix("edit:").toLongOrNull()
                state.allLibraryTexts.firstOrNull { it.id == id }
            }
            else -> null
        }

        if (editing != null) {
            val passageLabel = formatPassageLabel(
                editing.bookId,
                editing.chapter,
                editing.verseStart,
                editing.verseEnd,
                state.bookNames,
            )
            StudyTextEditor(
                initial = editing,
                passageLabel = passageLabel,
                onSave = { updated ->
                    vm.saveLibraryText(updated)
                    editorTarget = null
                },
                onDelete = if (editing.id != 0L) {
                    {
                        vm.deleteLibraryText(editing.id)
                        editorTarget = null
                    }
                } else {
                    null
                },
                onDismiss = { editorTarget = null },
            )
        }
    }
}

@Composable
private fun SearchSection(
    state: StudyHubUiState,
    onQueryChange: (String) -> Unit,
    onOpenVerse: (bookId: String, chapter: Int, verse: Int?) -> Unit,
) {
    val context = LocalContext.current
    var scopeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Versículos, 1 = Comentários
    val hasQuery = state.searchQuery.trim().length >= 2

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChange,
            placeholder = { Text("Buscar versículos ou comentários (ex.: graça, pastor)") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Limpar busca")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                val label = if (hasQuery && !state.searching) {
                    val suffix = if (state.verseResults.size >= 80) "+" else ""
                    "Versículos (${state.verseResults.size}$suffix)"
                } else {
                    "Versículos"
                }
                FilterChip(
                    selected = scopeTab == 0,
                    onClick = { scopeTab = 0 },
                    label = { Text(label) },
                )
            }
            item {
                val label = if (hasQuery && !state.searching) {
                    val suffix = if (state.commentaryResults.size >= 60) "+" else ""
                    "Comentários (${state.commentaryResults.size}$suffix)"
                } else {
                    "Comentários"
                }
                FilterChip(
                    selected = scopeTab == 1,
                    onClick = { scopeTab = 1 },
                    label = { Text(label) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            state.searching -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            !hasQuery -> EmptyHint(
                title = "Busca 100% offline",
                subtitle = "Digite ao menos 2 letras para procurar em todos os versículos da Bíblia e nos comentários de estudo.",
            )

            scopeTab == 0 -> VerseSearchResultsList(
                query = state.searchQuery.trim(),
                results = state.verseResults,
                onOpenVerse = onOpenVerse,
                onWebSearch = { searchOnWeb(context, "${state.searchQuery.trim()} versículo bíblia") },
            )

            else -> CommentarySearchResultsList(
                query = state.searchQuery.trim(),
                results = state.commentaryResults,
                bookNames = state.bookNames,
                onOpenVerse = onOpenVerse,
                onWebSearch = { searchOnWeb(context, "${state.searchQuery.trim()} comentário bíblico") },
            )
        }
    }
}

@Composable
private fun VerseSearchResultsList(
    query: String,
    results: List<VerseSearchResult>,
    onOpenVerse: (bookId: String, chapter: Int, verse: Int?) -> Unit,
    onWebSearch: () -> Unit,
) {
    if (results.isEmpty()) {
        EmptyHint(
            title = "Nenhum versículo encontrado",
            subtitle = "Tente outra palavra ou procure por \"$query\" na internet.",
            action = { WebSearchButton(onClick = onWebSearch) },
        )
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        items(
            items = results,
            key = { "${it.bookId}:${it.chapter}:${it.verse}" },
        ) { item ->
            Card(
                onClick = { onOpenVerse(item.bookId, item.chapter, item.verse) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${item.bookName} ${item.chapter}:${item.verse}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                lineHeight = 23.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Abrir versículo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentarySearchResultsList(
    query: String,
    results: List<CommentaryItem>,
    bookNames: Map<String, String>,
    onOpenVerse: (bookId: String, chapter: Int, verse: Int?) -> Unit,
    onWebSearch: () -> Unit,
) {
    if (results.isEmpty()) {
        EmptyHint(
            title = "Nenhum comentário encontrado",
            subtitle = "Tente outro termo ou pesquise \"$query\" na internet.",
            action = { WebSearchButton(onClick = onWebSearch) },
        )
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        items(
            items = results,
            key = { it.commentary.id },
        ) { item ->
            val c = item.commentary
            val passageLabel = formatPassageLabel(
                bookId = c.bookId,
                chapter = c.chapter,
                verseStart = c.verseStart.takeIf { it > 0 },
                verseEnd = c.verseEnd.takeIf { it > 0 },
                bookNames = bookNames,
            )
            CommentaryCard(
                item = item,
                passageLabel = passageLabel,
                onClick = { onOpenVerse(c.bookId, c.chapter, c.verseStart.takeIf { it > 0 }) },
            )
        }
    }
}

@Composable
private fun DictionarySection(
    state: StudyHubUiState,
    onQueryChange: (String) -> Unit,
    onCategorySelect: (String?) -> Unit,
) {
    val context = LocalContext.current
    val trimmedQuery = state.dictionaryQuery.trim()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.dictionaryQuery,
            onValueChange = onQueryChange,
            placeholder = { Text("Buscar termo no dicionário (ex.: graça, fariseu)") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (state.dictionaryQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Limpar busca do dicionário")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.dictionaryCategories.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "__all__") {
                    FilterChip(
                        selected = state.dictionaryCategory == null,
                        onClick = { onCategorySelect(null) },
                        label = { Text("Todos") },
                    )
                }
                items(state.dictionaryCategories, key = { it }) { category ->
                    FilterChip(
                        selected = state.dictionaryCategory == category,
                        onClick = {
                            onCategorySelect(if (state.dictionaryCategory == category) null else category)
                        },
                        label = { Text(category) },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            state.dictionaryLoading && state.dictionaryEntries.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            state.dictionaryEntries.isEmpty() -> EmptyHint(
                title = "Nenhum verbete encontrado",
                subtitle = if (trimmedQuery.isNotEmpty()) {
                    "Não encontramos \"$trimmedQuery\" no dicionário offline. Você pode pesquisar na internet."
                } else {
                    "Limpe o filtro de categoria para ver todos os verbetes do dicionário."
                },
                action = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.dictionaryCategory != null) {
                            OutlinedButton(
                                onClick = { onCategorySelect(null) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Ver todas as categorias")
                            }
                        }
                        if (trimmedQuery.isNotEmpty()) {
                            WebSearchButton(
                                onClick = { searchOnWeb(context, "$trimmedQuery significado bíblico") },
                            )
                        }
                    }
                },
            )

            else -> {
                Text(
                    text = "${state.dictionaryEntries.size} ${if (state.dictionaryEntries.size == 1) "verbete" else "verbetes"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(
                        items = state.dictionaryEntries,
                        key = { it.entryKey },
                    ) { entry ->
                        DictionaryCard(entry = entry)
                    }
                    if (trimmedQuery.length >= 2) {
                        item(key = "__web_search__") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                WebSearchButton(
                                    label = "Pesquisar \"$trimmedQuery\" na internet",
                                    onClick = { searchOnWeb(context, "$trimmedQuery significado bíblico") },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySection(
    state: StudyHubUiState,
    onQueryChange: (String) -> Unit,
    onKindSelect: (StudyTextKind?) -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (StudyText) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.libraryQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Buscar título, texto, autor ou fonte…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.libraryQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Limpar busca da biblioteca")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "__all__") {
                    FilterChip(
                        selected = state.libraryKind == null,
                        onClick = { onKindSelect(null) },
                        label = { Text("Todos (${state.allLibraryTexts.size})") },
                    )
                }
                items(StudyTextKind.entries, key = { it.name }) { kind ->
                    val count = state.allLibraryTexts.count { it.kindType == kind }
                    FilterChip(
                        selected = state.libraryKind == kind,
                        onClick = { onKindSelect(if (state.libraryKind == kind) null else kind) },
                        label = { Text("${kind.label} ($count)") },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            when {
                state.allLibraryTexts.isEmpty() -> EmptyHint(
                    title = "Sua biblioteca pessoal",
                    subtitle = "Guarde seus próprios comentários, citações de outros autores e textos importantes — tudo offline.",
                    action = {
                        Button(
                            onClick = onAddClick,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Adicionar texto")
                        }
                    },
                )

                state.libraryTexts.isEmpty() -> EmptyHint(
                    title = "Nenhum texto neste filtro",
                    subtitle = "Limpe a busca ou troque o tipo para ver seus textos salvos.",
                    action = {
                        OutlinedButton(
                            onClick = {
                                onQueryChange("")
                                onKindSelect(null)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Limpar filtros")
                        }
                    },
                )

                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(state.libraryTexts, key = { it.id }) { text ->
                        val passageLabel = formatPassageLabel(
                            text.bookId,
                            text.chapter,
                            text.verseStart,
                            text.verseEnd,
                            state.bookNames,
                        )
                        StudyTextCard(
                            text = text,
                            passageLabel = passageLabel,
                            onClick = { onEditClick(text) },
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAddClick,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Novo texto") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }
}

@Composable
private fun NotebookSection(
    state: StudyHubUiState,
    onOpenVerse: (bookId: String, chapter: Int, verse: Int) -> Unit,
) {
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0 = Notas, 1 = Destaques, 2 = Marcadores

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = filter == 0,
                    onClick = { filter = 0 },
                    label = { Text("Notas (${state.notes.size})") },
                )
            }
            item {
                FilterChip(
                    selected = filter == 1,
                    onClick = { filter = 1 },
                    label = { Text("Destaques (${state.highlights.size})") },
                )
            }
            item {
                FilterChip(
                    selected = filter == 2,
                    onClick = { filter = 2 },
                    label = { Text("Marcadores (${state.bookmarks.size})") },
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (filter) {
            0 -> {
                if (state.notes.isEmpty()) {
                    EmptyHint(
                        title = "Sem notas ainda",
                        subtitle = "Toque em qualquer versículo durante a leitura para escrever suas anotações pessoais.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        items(state.notes, key = { it.note.id }) { item ->
                            NoteNotebookCard(
                                item = item,
                                onClick = {
                                    onOpenVerse(item.note.bookId, item.note.chapter, item.note.verse)
                                },
                            )
                        }
                    }
                }
            }

            1 -> {
                if (state.highlights.isEmpty()) {
                    EmptyHint(
                        title = "Sem destaques ainda",
                        subtitle = "Toque em um versículo na Bíblia e escolha uma cor para destacá-lo.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        items(
                            items = state.highlights,
                            key = { "${it.highlight.bookId}:${it.highlight.chapter}:${it.highlight.verse}" },
                        ) { item ->
                            HighlightNotebookCard(
                                item = item,
                                onClick = {
                                    onOpenVerse(
                                        item.highlight.bookId,
                                        item.highlight.chapter,
                                        item.highlight.verse,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            else -> {
                if (state.bookmarks.isEmpty()) {
                    EmptyHint(
                        title = "Sem marcadores ainda",
                        subtitle = "Salve seus versículos favoritos no leitor para encontrá-los rapidamente aqui.",
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        items(
                            items = state.bookmarks,
                            key = { "${it.bookmark.bookId}:${it.bookmark.chapter}:${it.bookmark.verse}" },
                        ) { item ->
                            BookmarkNotebookCard(
                                item = item,
                                onClick = {
                                    onOpenVerse(
                                        item.bookmark.bookId,
                                        item.bookmark.chapter,
                                        item.bookmark.verse,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteNotebookCard(
    item: NoteItemUi,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.reference,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Abrir versículo",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.note.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.verseText.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "\u201c${item.verseText}\u201d",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontStyle = FontStyle.Italic,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HighlightNotebookCard(
    item: HighlightItemUi,
    onClick: () -> Unit,
) {
    val swatch = Color(item.highlight.color.toInt())
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(swatch, RoundedCornerShape(99.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.reference,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (item.verseText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.verseText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Abrir versículo destacado",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun BookmarkNotebookCard(
    item: BookmarkItemUi,
    onClick: () -> Unit,
) {
    val gold = readableGold()
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Bookmark,
                contentDescription = null,
                tint = gold,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.reference,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!item.bookmark.label.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.bookmark.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = gold,
                    )
                }
                if (item.verseText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.verseText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Abrir versículo marcado",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
        }
    }
}

@Composable
private fun WebSearchButton(
    onClick: () -> Unit,
    label: String = "Pesquisar na internet",
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
