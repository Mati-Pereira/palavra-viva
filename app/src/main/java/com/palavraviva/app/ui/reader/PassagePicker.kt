package com.palavraviva.app.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.palavraviva.app.data.local.Book
import com.palavraviva.app.data.study.BibleReference
import com.palavraviva.app.data.study.BibleReferenceParser
import com.palavraviva.app.data.study.TextNormalizer
import com.palavraviva.app.ui.common.EmptyHint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PassagePicker(
    books: List<Book>,
    current: Book,
    chapter: Int,
    chapterCountOf: suspend (String) -> Int,
    hasVerse: suspend (String, Int, Int) -> Boolean,
    onOpen: (BibleReference) -> Unit,
    onDismiss: () -> Unit,
) {
    var testament by rememberSaveable { mutableStateOf(current.testament) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val selected = books.find { it.bookId == selectedId }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxHeight(0.92f).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (selected != null) {
                    IconButton(onClick = { selectedId = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar aos livros")
                    }
                }
                Text(
                    selected?.name ?: "Escolher passagem",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Fechar") }
            }
            if (selected != null) {
                val count by produceState<Int?>(null, selected) { value = chapterCountOf(selected.bookId) }
                Text("Capítulo", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
                when (val total = count) {
                    null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    0 -> Text("Nenhum capítulo disponível.")
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(56.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(total) { index ->
                            val number = index + 1
                            val active = current == selected && chapter == number
                            Surface(
                                onClick = { onOpen(BibleReference(selected, number)) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = MaterialTheme.shapes.medium,
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                contentColor = if (active) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.primary,
                            ) {
                                Box(contentAlignment = Alignment.Center) { Text(number.toString()) }
                            }
                        }
                    }
                }
            } else {
                val focus = LocalFocusManager.current
                val target = remember(query, books) { BibleReferenceParser.parse(query, books) }
                val valid by key(target) {
                    produceState<Boolean?>(null) {
                        if (target != null) {
                            val id = target.book.bookId
                            value = target.chapter <= chapterCountOf(id) &&
                                (target.verse == null || hasVerse(id, target.chapter, target.verse))
                        }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    label = { Text("Livro ou referência") },
                    placeholder = { Text("Ex.: João, Jo 3:16, 1 Co 13") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Limpar busca") }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        focus.clearFocus()
                        if (target != null && valid == true) onOpen(target)
                    }),
                )
                if (target != null) {
                    val label = "${target.book.name} ${target.chapter}" + (target.verse?.let { ":$it" } ?: "")
                    when (valid) {
                        null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        false -> Text("Passagem não encontrada em ${target.book.name}.", color = MaterialTheme.colorScheme.error)
                        true -> Button(onClick = { onOpen(target) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("Ir para $label")
                        }
                    }
                } else if (query.isBlank()) {
                    TabRow(selectedTabIndex = if (testament == "AT") 0 else 1) {
                        listOf("AT", "NT").forEach { id ->
                            Tab(
                                selected = id == testament,
                                onClick = { testament = id },
                                text = { Text(if (id == "AT") "Antigo (AT)" else "Novo (NT)") },
                            )
                        }
                    }
                }
                val filtered = remember(books, query, testament) {
                    val filter = TextNormalizer.normalize(query).replace(" ", "")
                    val match = target?.book ?: BibleReferenceParser.findBook(query, books)
                    when {
                        query.isBlank() -> books.filter { it.testament == testament }
                        target != null -> listOf(target.book)
                        else -> books.filter {
                            it == match || filter in TextNormalizer.normalize(it.name).replace(" ", "") || filter in it.bookId
                        }.sortedByDescending { it == match }
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyHint("Nenhum livro encontrado", "Digite o nome do livro ou uma passagem como Sl 23.")
                }
                key(testament, query) {
                    LazyColumn {
                        items(filtered, key = { it.bookId }) { book ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    focus.clearFocus()
                                    selectedId = book.bookId
                                }.heightIn(min = 52.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(book.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                if (query.isNotBlank()) Text(book.testament, style = MaterialTheme.typography.labelMedium)
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                            }
                        }
                    }
                }
            }
        }
    }
}
