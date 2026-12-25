package com.palavraviva.app.ui.common

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.palavraviva.app.data.local.StudyText
import com.palavraviva.app.data.local.StudyTextKind
import com.palavraviva.app.data.repositories.CommentaryItem
import com.palavraviva.app.data.study.DictionaryEntry
import com.palavraviva.app.ui.theme.GoldTextDark

/** Dourado legível sobre a superfície atual (claro, sépia ou escuro). */
@Composable
internal fun readableGold(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        MaterialTheme.colorScheme.secondary
    } else {
        GoldTextDark
    }

/** Formata a referência bíblica de uma passagem opcional ("João 3", "João 3:16–18"). */
internal fun formatPassageLabel(
    bookId: String?,
    chapter: Int?,
    verseStart: Int?,
    verseEnd: Int?,
    bookNames: Map<String, String>,
): String? {
    if (bookId.isNullOrBlank() || chapter == null) return null
    val bookName = bookNames[bookId] ?: bookId.uppercase()
    val verseSuffix = when {
        verseStart == null -> ""
        verseEnd != null && verseEnd > verseStart -> ":$verseStart–$verseEnd"
        else -> ":$verseStart"
    }
    return "$bookName $chapter$verseSuffix"
}

/** Comentário com trecho citado, texto recolhível e o nome da obra. */
@Composable
fun CommentaryCard(
    item: CommentaryItem,
    modifier: Modifier = Modifier,
    passageLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val gold = readableGold()
    val commentary = item.commentary
    val formattedVerseLabel = remember(commentary.label) {
        val raw = commentary.label.trim()
        when {
            raw.isEmpty() -> null
            raw.first().isDigit() -> if ('–' in raw || '-' in raw) "vv. $raw" else "v. $raw"
            else -> raw
        }
    }
    var expanded by rememberSaveable(commentary.id) { mutableStateOf(false) }
    var hasOverflow by remember(commentary.id) { mutableStateOf(false) }

    val cardModifier = modifier
        .fillMaxWidth()
        .animateContentSize()
    val cardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

    val content: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp)) {
            // Cabeçalho: passagem (se informada) ou rótulo dos versículos
            if (!passageLabel.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = passageLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    if (onClick != null) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Abrir passagem",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            } else if (formattedVerseLabel != null) {
                Text(
                    text = formattedVerseLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = gold,
                )
                Spacer(Modifier.height(6.dp))
            }

            // Frase citada do texto bíblico, quando existir
            if (!commentary.quote.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(bottom = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(gold, RoundedCornerShape(99.dp)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "\u201c${commentary.quote.trim()}\u201d",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontStyle = FontStyle.Italic,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Text(
                text = commentary.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layout ->
                    if (!expanded) {
                        hasOverflow = layout.hasVisualOverflow
                    }
                },
            )

            if (hasOverflow || expanded) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (expanded) "Mostrar menos" else "Ler mais",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            val metaParts = buildList {
                item.source?.title?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (formattedVerseLabel != null && !passageLabel.isNullOrBlank()) {
                    add(formattedVerseLabel)
                }
            }
            if (metaParts.isNotEmpty()) {
                Spacer(Modifier.height(if (hasOverflow || expanded) 2.dp else 10.dp))
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = cardModifier,
            shape = RoundedCornerShape(16.dp),
            colors = cardColors,
            border = cardBorder,
        ) { content() }
    } else {
        Card(
            modifier = cardModifier,
            shape = RoundedCornerShape(16.dp),
            colors = cardColors,
            border = cardBorder,
        ) { content() }
    }
}

/** Verbete recolhível, com botão "Pesquisar na internet". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictionaryCard(
    entry: DictionaryEntry,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
) {
    val context = LocalContext.current
    val gold = readableGold()
    var expanded by rememberSaveable(entry.entryKey) { mutableStateOf(initiallyExpanded) }

    Card(
        onClick = { expanded = !expanded },
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) gold.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.term,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Recolher verbete" else "Expandir verbete",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val hasCategory = entry.category.isNotBlank()
            val hasOriginal = !entry.originalWord.isNullOrBlank()
            if (hasCategory || hasOriginal) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasCategory) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.align(Alignment.CenterVertically),
                        ) {
                            Text(
                                text = entry.category,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (hasOriginal) {
                        Text(
                            text = entry.originalWord.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                            ),
                            color = gold,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = entry.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (expanded) {
                val showBody = entry.body.isNotBlank() && entry.body.trim() != entry.summary.trim()
                if (showBody) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { searchOnWeb(context, "${entry.term} significado bíblico") },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Pesquisar na internet")
                }
            }
        }
    }
}

/** Texto da biblioteca pessoal: tipo, título, autor/fonte e prévia. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyTextCard(
    text: StudyText,
    passageLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gold = readableGold()
    val kind = text.kindType

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(16.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (kind == StudyTextKind.QUOTE) {
                        gold.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    },
                    modifier = Modifier.align(Alignment.CenterVertically),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = iconForKind(kind),
                            contentDescription = null,
                            tint = if (kind == StudyTextKind.QUOTE) gold else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = kind.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (kind == StudyTextKind.QUOTE) gold else MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (!passageLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.align(Alignment.CenterVertically),
                    ) {
                        Text(
                            text = passageLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            // Texto curto sem título próprio: o título automático é o próprio texto.
            if (text.title != text.body) {
                Text(
                    text = text.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
            }

            if (text.body.isNotBlank()) {
                if (kind == StudyTextKind.QUOTE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(gold, RoundedCornerShape(99.dp)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = text.body,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontStyle = FontStyle.Italic,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = text.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val attribution = listOfNotNull(
                text.author?.trim()?.takeIf { it.isNotEmpty() },
                text.source?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
            if (attribution.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "— $attribution",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (kind == StudyTextKind.QUOTE) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (kind == StudyTextKind.QUOTE) gold else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Estado vazio com orientação do que fazer. */
@Composable
fun EmptyHint(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

internal fun iconForKind(kind: StudyTextKind): ImageVector = when (kind) {
    StudyTextKind.COMMENTARY -> Icons.Outlined.EditNote
    StudyTextKind.QUOTE -> Icons.Filled.FormatQuote
    StudyTextKind.TEXT -> Icons.AutoMirrored.Outlined.Article
}
