package com.palavraviva.app.ui.reader

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.palavraviva.app.data.study.StudyQuestion
import com.palavraviva.app.ui.common.CommentaryCard
import com.palavraviva.app.ui.common.EmptyHint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterStudySheet(
    title: String,
    state: ChapterStudyUiState,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SheetHeading("Estudo do capítulo", title, onDismiss)
        val (intro, comments) = remember(state.content) {
            state.content.commentaries.partition { it.commentary.verseStart == 0 }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.loading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else {
                if (intro.isNotEmpty()) {
                    item { StudyHeading("Introdução") }
                    items(intro, key = { it.commentary.id }) { CommentaryCard(it) }
                }
                if (comments.isEmpty()) {
                    item {
                        EmptyHint(
                            "Sem comentários por versículo",
                            "O acervo não traz comentários para os versículos deste capítulo. " +
                                "Toque em um versículo no leitor para consultar Referências, Dicionário ou Meus textos.",
                        )
                    }
                } else {
                    item { StudyHeading("Comentários") }
                    items(comments, key = { it.commentary.id }) { item ->
                        val comment = item.commentary
                        val end = if (comment.verseEnd > comment.verseStart) "–${comment.verseEnd}" else ""
                        CommentaryCard(item, passageLabel = "$title:${comment.verseStart}$end")
                    }
                }
                questions(state.content.questions)
            }
        }
    }
}

@Composable
internal fun SheetHeading(label: String, title: String, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Fechar") }
    }
}

@Composable
private fun StudyHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

internal fun LazyListScope.questions(questions: List<StudyQuestion>) {
    if (questions.isEmpty()) return
    item { StudyHeading("Perguntas para refletir") }
    items(questions, key = { "question-${it.id}" }) { question ->
        var expanded by rememberSaveable { mutableStateOf(false) }
        OutlinedCard(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth().semantics {
                stateDescription = if (expanded) "Resposta visível" else "Resposta oculta"
            },
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "v. ${question.verse} · ${question.question}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        if (expanded) "Ocultar resposta" else "Ver resposta",
                    )
                }
                if (expanded) {
                    Spacer(Modifier.height(8.dp))
                    Text(question.answer, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
