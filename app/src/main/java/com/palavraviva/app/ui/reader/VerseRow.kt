package com.palavraviva.app.ui.reader

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palavraviva.app.ui.common.readableGold

/**
 * Linha de um versículo: número discreto, texto serifado, fundo colorido quando
 * destacado e ícones laterais para marcador e nota. Tap e long-press abrem o
 * painel de ações.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VerseRow(
    number: Int,
    text: String,
    highlightColor: Color?,
    isBookmarked: Boolean,
    hasNote: Boolean,
    hasLibraryText: Boolean,
    fontSize: Float,
    flashing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gold = readableGold()
    val highlightBackground by animateColorAsState(
        if (flashing) MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f)
        else highlightColor?.copy(alpha = 0.24f) ?: Color.Transparent,
        label = "Destaque do versículo",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(highlightBackground)
            .combinedClickable(
                onClickLabel = "Abrir ações e estudo do versículo $number",
                onClick = onClick,
                onLongClick = onClick,
            )
            .semantics { if (highlightColor != null) stateDescription = "Com destaque" }
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        // Coluna lateral: número + indicadores de marcador/nota
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(28.dp),
        ) {
            Text(
                "$number",
                color = gold,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 7.dp),
            )
            if (isBookmarked) {
                Icon(
                    Icons.Filled.Bookmark,
                    contentDescription = "Versículo marcado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(13.dp),
                )
            }
            if (hasNote) {
                Icon(
                    Icons.AutoMirrored.Filled.StickyNote2,
                    contentDescription = "Versículo com nota",
                    tint = gold,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .size(13.dp),
                )
            }
            if (hasLibraryText) {
                Icon(
                    Icons.AutoMirrored.Filled.LibraryBooks,
                    contentDescription = "Versículo com texto da biblioteca",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 3.dp).size(13.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        ScriptureText(text, fontSize)
    }
}

@Composable
internal fun ScriptureText(text: String, fontSize: Float) {
    val style = MaterialTheme.typography.bodyLarge
    Text(
        text,
        style = style,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * style.lineHeight.value / style.fontSize.value).sp,
    )
}
