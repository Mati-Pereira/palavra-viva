package com.palavraviva.app.ui.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.saveable.rememberSaveable
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.palavraviva.app.PalavraVivaApp
import com.palavraviva.app.data.prefs.AppearanceMode
import com.palavraviva.app.data.prefs.AppearancePrefs
import com.palavraviva.app.data.prefs.ReadingPrefs
import com.palavraviva.app.data.prefs.ReminderPrefs
import com.palavraviva.app.data.study.StudySource
import com.palavraviva.app.notification.NotificationScheduler
import com.palavraviva.app.ui.common.readableGold
import com.palavraviva.app.ui.theme.Gold
import com.palavraviva.app.ui.theme.NightInk
import com.palavraviva.app.ui.theme.Paper
import com.palavraviva.app.ui.theme.Sepia
import com.palavraviva.app.ui.theme.SepiaInk
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(nav: NavController) {
    val context = LocalContext.current
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val gold = readableGold()

    val appearanceFlow = remember(context) { AppearancePrefs.mode(context) }
    val appearance by appearanceFlow.collectAsState(initial = AppearanceMode.AUTO)

    // Tamanho da fonte: prévia ao vivo durante o arraste e gravação real ao soltar.
    val fontSizeFlow = remember(context) { ReadingPrefs.fontSize(context) }
    val savedFontSize by fontSizeFlow.collectAsState(initial = ReadingPrefs.DEFAULT_FONT_SIZE)
    var fontSize by remember { mutableFloatStateOf(ReadingPrefs.DEFAULT_FONT_SIZE) }
    var draggingFont by remember { mutableStateOf(false) }
    LaunchedEffect(savedFontSize) {
        if (!draggingFont) fontSize = savedFontSize
    }

    val reminderFlow = remember(context) { ReminderPrefs.enabled(context) }
    val reminderEnabled by reminderFlow.collectAsState(initial = true)
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val sources by produceState<List<StudySource>>(emptyList()) {
        value = runCatching { PalavraVivaApp.studyRepository.sources() }.getOrDefault(emptyList())
    }

    fun setReminder(enabled: Boolean) {
        // NonCancellable: a escrita sobrevive se o usuário sair da tela no
        // mesmo instante — prefs e WorkManager ficam sempre em sync.
        scope.launch {
            withContext(NonCancellable) { ReminderPrefs.setEnabled(context, enabled) }
        }
        if (enabled) {
            NotificationScheduler.ensureScheduled(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            NotificationScheduler.cancel(context)
        }
    }

    fun selectAppearance(mode: AppearanceMode) {
        scope.launch {
            withContext(NonCancellable) { AppearancePrefs.setMode(context, mode) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Text("Ajustes", style = MaterialTheme.typography.titleLarge)
        }

        // Aparência (Automático / Claro / Sépia / Escuro) em grade 2x2 para caber bem em 360dp e fonte grande
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "APARÊNCIA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                val rows = remember { AppearanceMode.entries.chunked(2) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowModes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowModes.forEach { mode ->
                                AppearanceOptionTile(
                                    mode = mode,
                                    selected = appearance == mode,
                                    accentColor = gold,
                                    onClick = { selectAppearance(mode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Automático segue o modo escuro do sistema.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Tamanho da fonte (persistido em ReadingPrefs)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "TAMANHO DA FONTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${fontSize.roundToInt()} pt",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = gold,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("A", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Slider(
                        value = fontSize,
                        onValueChange = {
                            draggingFont = true
                            fontSize = it
                        },
                        onValueChangeFinished = {
                            draggingFont = false
                            val finalSize = fontSize
                            scope.launch {
                                withContext(NonCancellable) {
                                    ReadingPrefs.setFontSize(context, finalSize)
                                }
                            }
                        },
                        valueRange = ReadingPrefs.FONT_RANGE,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Gold,
                            activeTrackColor = Gold,
                        ),
                    )
                    Text("A", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Porque Deus amou o mundo de tal maneira…",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.55f).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Lembrete diário
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.padding(16.dp)) {
                SettingRow(
                    title = "Lembrete diário",
                    subtitle = "Notificação às 9h com sua sequência",
                    checked = reminderEnabled,
                    onChange = ::setReminder,
                )
            }
        }

        // Fontes e licenças (Bíblia Livre + obras de estudo embutidas + aviso offline)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "FONTES E LICENÇAS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            "Este aplicativo funciona sem internet: a Bíblia, os comentários, as referências e o dicionário ficam salvos no aparelho.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                SourceAttributionBlock(
                    title = "Bíblia Livre (BLIVRE)",
                    subtitle = "Texto bíblico · Copyright © Diego Santos, Mario Sérgio e Marco Teles, " +
                        "fevereiro de 2018 · sites.google.com/site/biblialivre · Creative Commons Atribuição 3.0 Brasil",
                    url = "https://creativecommons.org/licenses/by/3.0/br/",
                    urlDisplay = "creativecommons.org/licenses/by/3.0/br",
                    onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
                )

                sources.forEach { source ->
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    val meta = listOfNotNull(
                        source.author.takeIf { it.isNotBlank() },
                        source.license.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    SourceAttributionBlock(
                        title = source.title,
                        subtitle = meta,
                        url = source.url.takeIf { it.isNotBlank() },
                        urlDisplay = source.url
                            .removePrefix("https://")
                            .removePrefix("http://")
                            .removeSuffix("/"),
                        onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
                    )
                }
                TextButton(onClick = { showLicenses = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Ver licenças e alterações feitas")
                }
            }
        }
        if (showLicenses) LicensesDialog { showLicenses = false }
        Spacer(Modifier.height(20.dp))
    }
}

/** Detalhe das obras embutidas, exigido pelas licenças Creative Commons. */
@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val paragraphs by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("study/LICENSES.md").bufferedReader().use { it.readText() }
                .split(Regex("\\n\\s*\\n|\\n(?=- )"))
                .filter { it.isNotBlank() && !it.trimStart().startsWith("|") }
                .map { block ->
                    block.replace(Regex("(?m)^\\s*[#>]+\\s*"), "")
                        .replace(Regex("\\*\\*|`|[<>]"), "")
                        .replace(Regex("\\s+"), " ")
                        .replace(Regex("^- "), "• ")
                }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        title = { Text("Licenças e alterações") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(paragraphs) { Text(it.trim(), style = MaterialTheme.typography.bodyMedium) }
            }
        },
    )
}

@Composable
private fun AppearanceOptionTile(
    mode: AppearanceMode,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Gold else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Column(Modifier.padding(8.dp)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                AppearancePreview(mode)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selecionado",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SourceAttributionBlock(
    title: String,
    subtitle: String,
    url: String?,
    urlDisplay: String,
    onOpenUrl: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!url.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onOpenUrl(url) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = urlDisplay.ifBlank { url },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = TextDecoration.Underline,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Abrir site de $title",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private val InkDark = Color(0xFF1B1B33)
private val InkLight = Color(0xFFF0EDF7)
private val fractions = listOf(0.7f, 0.55f, 0.6f)

/** Miniatura do tema: "linhas de texto" sobre a cor de fundo. */
@Composable
private fun AppearancePreview(mode: AppearanceMode) {
    Column(Modifier.fillMaxWidth().height(52.dp)) {
        when (mode) {
            AppearanceMode.AUTO -> {
                // Metade clara + metade escura: segue o sistema.
                PreviewHalf(Paper, InkDark)
                PreviewHalf(NightInk, InkLight)
            }
            AppearanceMode.LIGHT -> PreviewBody(Paper, InkDark)
            AppearanceMode.SEPIA -> PreviewBody(Sepia, SepiaInk)
            AppearanceMode.DARK -> PreviewBody(NightInk, InkLight)
        }
    }
}

@Composable
private fun PreviewBody(bg: Color, fg: Color) {
    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(bg)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        fractions.forEachIndexed { i, f ->
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .height(5.dp)
                    .background(fg.copy(alpha = if (i == 0) 1f else 0.3f), RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun PreviewHalf(bg: Color, fg: Color) {
    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.5f)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.7f)
                .height(4.dp)
                .background(fg, RoundedCornerShape(3.dp)),
        )
        Box(
            Modifier
                .fillMaxWidth(0.5f)
                .height(4.dp)
                .background(fg.copy(alpha = 0.3f), RoundedCornerShape(3.dp)),
        )
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
