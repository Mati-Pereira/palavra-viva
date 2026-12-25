package com.palavraviva.app.ui.reader

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.palavraviva.app.data.local.Verse

@Composable
internal fun VerseActions(
    verse: Verse,
    reference: String,
    reader: ReaderUiState,
    vm: ReaderViewModel,
    onNote: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val number = verse.verse
    val highlight = reader.highlightFor(number)?.color?.toInt()
    val bookmark = reader.bookmarks.find { it.verse == number }
    val hasNote = reader.noteFor(number) != null
    val passage = "${verse.text}\n$reference · Bíblia Livre"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Destaque", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        HighlightPalette.forEach { option ->
            val selected = highlight == option.argb
            IconToggleButton(
                checked = selected,
                onCheckedChange = { vm.toggleHighlight(number, option.argb) },
                modifier = Modifier.semantics {
                    contentDescription = if (selected) "Remover destaque ${option.label}" else "Destacar em ${option.label}"
                },
            ) {
                Box(
                    Modifier.size(32.dp).background(option.color, CircleShape)
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = if (option.color.luminance() > 0.4f) Color.Black else Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        QuickAction(
            if (bookmark == null) Icons.Outlined.BookmarkBorder else Icons.Filled.Bookmark,
            if (bookmark == null) "Marcar" else "Desmarcar",
        ) { vm.toggleBookmark(number) }
        QuickAction(if (hasNote) Icons.AutoMirrored.Filled.StickyNote2 else Icons.AutoMirrored.Outlined.StickyNote2, "Nota", onNote)
        QuickAction(Icons.Default.ContentCopy, "Copiar") {
            clipboard.setText(AnnotatedString(passage))
            if (android.os.Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Versículo copiado", Toast.LENGTH_SHORT).show()
        }
        QuickAction(Icons.Default.Share, "Compartilhar") {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, passage)
            }
            context.startActivity(Intent.createChooser(share, "Compartilhar versículo"))
        }
    }
    if (bookmark != null) {
        var label by rememberSaveable(bookmark.createdAt) { mutableStateOf(bookmark.label.orEmpty()) }
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Etiqueta do marcador (opcional)") },
            trailingIcon = {
                if (label.trim() != bookmark.label.orEmpty()) {
                    IconButton(onClick = { vm.saveBookmarkLabel(number, label) }) {
                        Icon(Icons.Filled.Check, "Salvar etiqueta")
                    }
                }
            },
        )
    }
}

@Composable
private fun RowScope.QuickAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        contentPadding = PaddingValues(vertical = 6.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
