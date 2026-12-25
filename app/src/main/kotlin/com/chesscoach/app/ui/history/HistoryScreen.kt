package com.chesscoach.app.ui.history

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenReview: (Long) -> Unit,
    onOpenAnalyze: (Long, Int?) -> Unit
) {
    val s = LocalStrings.current
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showFenDialog by remember { mutableStateOf(false) }

    fun sharePgn(pgn: String, title: String) {
        clipboard.setText(AnnotatedString(pgn))
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, pgn)
            putExtra(Intent.EXTRA_TITLE, title)
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(s.navHistory, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showFenDialog = true }) { Text(s.searchByFen, fontSize = 12.sp) }
                IconButton(onClick = onOpenHelp) { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = s.help) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = s.settings) }
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { viewModel.updateSearch(it) },
            placeholder = { Text(s.searchHistoryHint) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        state.activeFenFilter?.let { fen ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("FEN: ${fen.take(28)}… (${state.fenMatches.size})", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                TextButton(onClick = { viewModel.clearFenFilter() }) { Text(s.clearFilter) }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.activeFenFilter != null) {
                items(state.fenMatches, key = { "${it.id}-${it.matchedPly}" }) { m ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${m.white} vs ${m.black} (${m.result})", fontWeight = FontWeight.Bold)
                            Text("${m.eco ?: ""} ${m.openingName ?: ""} • ${s.matchedPly} ${m.matchedPly}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onOpenAnalyze(m.id, m.matchedPly) }) { Text(s.modeLiveAnalysis, fontSize = 12.sp) }
                                OutlinedButton(onClick = { onOpenReview(m.id) }) { Text(s.coachReview, fontSize = 12.sp) }
                            }
                        }
                    }
                }
            } else {
                if (state.games.isEmpty()) {
                    item {
                        Text(s.noGamesYet, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
                    }
                }
                items(state.games, key = { it.id }) { g ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text("${g.white} vs ${g.black}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        listOfNotNull(g.result, g.eco, g.openingName, g.source).joinToString(" • "),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (g.variant == "CHESS960") {
                                    Text(
                                        "960",
                                        fontSize = 10.sp,
                                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.secondary).padding(horizontal = 5.dp, vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.onSecondary
                                    )
                                }
                            }
                            if (g.whiteAccuracy != null && g.blackAccuracy != null) {
                                Text(
                                    "${s.accuracy}: W ${"%.1f".format(g.whiteAccuracy)}% / B ${"%.1f".format(g.blackAccuracy)}%",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(onClick = { onOpenReview(g.id) }) { Text(s.coachReview, fontSize = 11.sp) }
                                OutlinedButton(onClick = { onOpenAnalyze(g.id, null) }) { Text(s.modeLiveAnalysis, fontSize = 11.sp) }
                                IconButton(onClick = { sharePgn(g.annotatedPgn ?: g.pgn, "${g.white} vs ${g.black}") }) {
                                    Icon(Icons.Default.Share, contentDescription = s.exportPgn)
                                }
                                IconButton(onClick = { viewModel.deleteGame(g.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = s.delete)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFenDialog) {
        var fenInput by remember { mutableStateOf(state.activeFenFilter.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showFenDialog = false },
            title = { Text(s.searchByFen) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = fenInput,
                        onValueChange = { fenInput = it },
                        label = { Text("FEN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.fenError) {
                        Text(s.invalidFen, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.searchByFen(fenInput)
                    if (runCatching { com.chesscoach.core.chess.FenCodec.parse(fenInput) }.isSuccess) {
                        showFenDialog = false
                    }
                }) { Text(s.confirm) }
            },
            dismissButton = { TextButton(onClick = { showFenDialog = false }) { Text(s.cancel) } }
        )
    }
}
