package com.palavraviva.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.palavraviva.app.PalavraVivaApp
import com.palavraviva.app.data.prefs.ReadingPrefs
import com.palavraviva.app.ui.Routes
import com.palavraviva.app.ui.common.readableGold
import com.palavraviva.app.ui.theme.Gold
import com.palavraviva.app.ui.theme.GoldLight
import com.palavraviva.app.ui.theme.Indigo
import com.palavraviva.app.ui.theme.IndigoSoft
import com.palavraviva.app.ui.viewmodels.HomeViewModel
import com.palavraviva.app.ui.viewmodels.StudyHubSection
import com.palavraviva.app.ui.viewmodels.StudyHubTab
import com.palavraviva.app.ui.viewmodels.percentOf

@Composable
fun HomeScreen(nav: NavController) {
    val appContext = LocalContext.current.applicationContext
    val vm: HomeViewModel = viewModel {
        HomeViewModel(
            PalavraVivaApp.bibleRepository,
            PalavraVivaApp.planRepository,
            PalavraVivaApp.progressRepository,
            ReadingPrefs.position(appContext),
        )
    }
    val state by vm.uiState.collectAsState()
    val gold = readableGold()
    val cont = state.continueReading

    fun navigateToTab(route: String) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openStudySection(tab: StudyHubTab) {
        StudyHubSection.request(tab)
        navigateToTab(Routes.STUDY)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Palavra Viva",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                color = MaterialTheme.colorScheme.primary,
            )
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Ajustes",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(state.greeting, style = MaterialTheme.typography.titleLarge)
        Text(
            if (state.streak > 0) {
                "${state.streak} ${if (state.streak == 1) "dia" else "dias"} de sequência — continue assim!"
            } else {
                "Comece sua sequência hoje — leia um capítulo"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        // Card "Continuar leitura" (último capítulo aberto ou último marcado como lido)
        Card(
            onClick = {
                nav.navigate(
                    if (cont != null) Routes.reader(cont.bookId, cont.chapter) else Routes.reader("jo", 3),
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        ) {
            Box(
                Modifier
                    .background(Brush.linearGradient(listOf(Indigo, IndigoSoft)))
                    .padding(18.dp),
            ) {
                Column {
                    Text(
                        if (cont != null) "CONTINUAR LEITURA" else "COMEÇAR LEITURA",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldLight,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (cont != null) "${cont.bookName} ${cont.chapter}" else "João 3",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    if (cont != null) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { cont.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = Gold,
                            trackColor = Color.White.copy(alpha = 0.2f),
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Você parou no cap. ${cont.chapter}",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                            )
                            Text("Continuar →", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    } else {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Comece pelo Evangelho de João",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                            )
                            Text("Abrir →", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // Atalhos rápidos (Bíblia, Dicionário, Biblioteca, Planos)
        HomeShortcutsRow(
            shortcuts = listOf(
                HomeShortcut("Bíblia", Icons.Outlined.AutoStories) {
                    nav.navigate(Routes.reader(cont?.bookId ?: "jo", cont?.chapter ?: 1))
                },
                HomeShortcut("Dicionário", Icons.AutoMirrored.Outlined.MenuBook) {
                    openStudySection(StudyHubTab.DICTIONARY)
                },
                HomeShortcut("Biblioteca", Icons.Outlined.CollectionsBookmark) {
                    openStudySection(StudyHubTab.LIBRARY)
                },
                HomeShortcut("Planos", Icons.AutoMirrored.Outlined.EventNote) {
                    navigateToTab(Routes.PLANS)
                },
            ),
        )
        Spacer(Modifier.height(14.dp))

        // Card "Plano atual" (plano em andamento ou sugestão do primeiro plano)
        val plan = state.planCard
        if (plan != null) {
            ElevatedCard(
                onClick = { nav.navigate(Routes.planDetail(plan.planId)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(
                        progress = { percentOf(plan.completedDays, plan.totalDays) / 100f },
                        color = Gold,
                        trackColor = MaterialTheme.colorScheme.outline,
                    )
                    Column {
                        Text(plan.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (plan.started) {
                                "Dia ${plan.currentDay} de ${plan.totalDays} · ${percentOf(plan.completedDays, plan.totalDays)}% concluído"
                            } else {
                                "Comece hoje · ${plan.totalDays} dias"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            ElevatedCard(
                onClick = { navigateToTab(Routes.PLANS) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("📖", fontSize = 24.sp)
                    Column {
                        Text("Escolha um plano de leitura", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Planos diários para cultivar o hábito da leitura",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // Versículo do dia — toca para abrir exatamente o versículo no leitor
        val verse = state.verseOfDay
        Card(
            onClick = {
                verse?.let { nav.navigate(Routes.reader(it.bookId, it.chapter, it.verse)) }
            },
            enabled = verse != null,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    verse?.text?.let { "\u201c$it\u201d" } ?: "",
                    style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    verse?.reference?.uppercase() ?: "VERSÍCULO DO DIA",
                    style = MaterialTheme.typography.labelSmall,
                    color = gold,
                )
                if (verse != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Ler no contexto →",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        TextButton(
            onClick = { nav.navigate(Routes.SETTINGS) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text("Ajustes", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
    }
}

private data class HomeShortcut(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
private fun HomeShortcutsRow(shortcuts: List<HomeShortcut>) {
    // Em escala de fonte grande, quebra em grade 2x2 para nenhum rótulo ser cortado.
    val useTwoRows = LocalDensity.current.fontScale > 1.3f
    if (useTwoRows) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shortcuts.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { item ->
                        ShortcutTile(item, Modifier.weight(1f))
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shortcuts.forEach { item ->
                ShortcutTile(item, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    item: HomeShortcut,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = item.onClick,
        modifier = modifier.heightIn(min = 66.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
