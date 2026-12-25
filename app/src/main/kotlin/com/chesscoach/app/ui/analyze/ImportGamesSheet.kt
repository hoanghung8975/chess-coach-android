package com.chesscoach.app.ui.analyze

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.core.data.remote.ImportErrorType

@Composable
fun ImportGamesPanel(
    state: AnalyzeUiState,
    viewModel: AnalyzeViewModel
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var sourceTab by remember { mutableIntStateOf(0) } // 0 Chess.com, 1 Lichess, 2 PGN
    var username by remember { mutableStateOf("") }
    var pgnText by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()?.let { content ->
            viewModel.importRawPgn(content)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = sourceTab == 0, onClick = { sourceTab = 0 }, label = { Text(s.importChessCom) })
            FilterChip(selected = sourceTab == 1, onClick = { sourceTab = 1 }, label = { Text(s.importLichess) })
            FilterChip(selected = sourceTab == 2, onClick = { sourceTab = 2 }, label = { Text(s.importPgn) })
        }

        if (sourceTab == 0 || sourceTab == 1) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(s.username) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = !state.isImporting && username.isNotBlank(),
                onClick = {
                    if (sourceTab == 0) viewModel.importFromChessCom(username)
                    else viewModel.importFromLichess(username)
                }
            ) { Text(s.fetchGames) }
        } else {
            OutlinedTextField(
                value = pgnText,
                onValueChange = { pgnText = it },
                placeholder = { Text(s.pastePgnHint) },
                modifier = Modifier.fillMaxWidth().height(160.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !state.isImporting && pgnText.isNotBlank(),
                    onClick = { viewModel.importRawPgn(pgnText) }
                ) { Text(s.importPgn) }
                OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                    Text(s.pickPgnFile)
                }
            }
        }

        if (state.isImporting) CircularProgressIndicator()

        state.importMessage?.let {
            Text("${s.importSuccess}: $it", color = MaterialTheme.colorScheme.primary)
        }
        state.importError?.let { err ->
            val msg = when (err) {
                ImportErrorType.OFFLINE -> s.errOffline
                ImportErrorType.NOT_FOUND -> s.errNotFound
                ImportErrorType.RATE_LIMITED -> s.errRateLimited
                ImportErrorType.PARSE_ERROR -> s.errParse
                ImportErrorType.NETWORK_ERROR -> s.errNetwork
            }
            Text(msg, color = MaterialTheme.colorScheme.error)
        }
    }
}
