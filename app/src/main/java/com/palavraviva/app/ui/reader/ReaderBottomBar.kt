package com.palavraviva.app.ui.reader

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ReaderBottomBar(
    hasPrevious: Boolean,
    hasNext: Boolean,
    isRead: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onMarkRead: () -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, enabled = hasPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Capítulo anterior")
        }
        TextButton(onClick = onMarkRead, modifier = Modifier.weight(1f, fill = false)) {
            Icon(if (isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle, null)
            Spacer(Modifier.width(8.dp))
            Text(if (isRead) "Capítulo lido" else "Marcar como lido")
        }
        IconButton(onClick = onNext, enabled = hasNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo capítulo")
        }
    }
}
