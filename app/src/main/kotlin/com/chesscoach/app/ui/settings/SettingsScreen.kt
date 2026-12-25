package com.chesscoach.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.drawChessPiece
import com.chesscoach.app.ui.theme.BoardPalettes
import com.chesscoach.core.ble.BleConnectionState
import com.chesscoach.core.ble.ElectronicBoardController
import com.chesscoach.core.chess.Color as ChessColor
import com.chesscoach.core.chess.Piece
import com.chesscoach.core.chess.PieceType
import com.chesscoach.core.data.settings.AppLanguage
import com.chesscoach.core.data.settings.AppSettings
import com.chesscoach.core.data.settings.PieceSetId
import com.chesscoach.core.data.settings.SettingsRepository
import com.chesscoach.core.data.settings.ThemeMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    bleController: ElectronicBoardController,
    onEngineDefaultsChanged: (Int, Int, Int, Int) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val bleState by bleController.connectionState.collectAsState()
    val discovered by bleController.discoveredBoards.collectAsState()
    val connectedName by bleController.connectedBoardName.collectAsState()
    val battery by bleController.batteryStatus.collectAsState()
    var showLicenseDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) bleController.startScan()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = null) }
            Text(s.settings, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        // Language
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.languageLabel, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.language == AppLanguage.VI,
                        onClick = { scope.launch { settingsRepository.setLanguage(AppLanguage.VI) } },
                        label = { Text("Tiếng Việt") }
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.EN,
                        onClick = { scope.launch { settingsRepository.setLanguage(AppLanguage.EN) } },
                        label = { Text("English") }
                    )
                }
            }
        }

        // Theme Mode
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.themeMode, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = settings.themeMode == ThemeMode.DARK, onClick = { scope.launch { settingsRepository.setThemeMode(ThemeMode.DARK) } }, label = { Text(s.themeDark) })
                    FilterChip(selected = settings.themeMode == ThemeMode.LIGHT, onClick = { scope.launch { settingsRepository.setThemeMode(ThemeMode.LIGHT) } }, label = { Text(s.themeLight) })
                    FilterChip(selected = settings.themeMode == ThemeMode.SYSTEM, onClick = { scope.launch { settingsRepository.setThemeMode(ThemeMode.SYSTEM) } }, label = { Text(s.themeSystem) })
                }
            }
        }

        // Board palettes (6)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.boardTheme, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoardPalettes.forEach { pal ->
                        val selected = pal.id == settings.boardTheme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { scope.launch { settingsRepository.setBoardTheme(pal.id) } }
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            ) {
                                val half = size.width / 2f
                                drawRect(pal.light, Offset.Zero, Size(half, half))
                                drawRect(pal.dark, Offset(half, 0f), Size(half, half))
                                drawRect(pal.dark, Offset(0f, half), Size(half, half))
                                drawRect(pal.light, Offset(half, half), Size(half, half))
                            }
                            Text(pal.label, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Piece Sets (3)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.pieceSet, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PieceSetId.entries.forEach { ps ->
                        val selected = ps == settings.pieceSet
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { scope.launch { settingsRepository.setPieceSet(ps) } }
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Canvas(Modifier.size(38.dp)) {
                                    drawChessPiece(Piece(ChessColor.WHITE, PieceType.KNIGHT), Offset.Zero, size.width, ps)
                                }
                                Text(ps.name.replace('_', ' '), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        // Sound & Haptics
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(s.sound)
                    Switch(checked = settings.soundEnabled, onCheckedChange = { scope.launch { settingsRepository.setSoundEnabled(it) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(s.haptics)
                    Switch(checked = settings.hapticsEnabled, onCheckedChange = { scope.launch { settingsRepository.setHapticsEnabled(it) } })
                }
            }
        }

        // Stockfish 19 Defaults
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.engineDefaults, fontWeight = FontWeight.Bold)
                Text("${s.depth}: ${settings.engineDepth}")
                Slider(
                    value = settings.engineDepth.toFloat(),
                    onValueChange = {
                        val d = it.roundToInt().coerceIn(8, 24)
                        scope.launch { settingsRepository.setEngineDefaults(d, settings.engineThreads, settings.engineHashMb, settings.engineMultiPv) }
                        onEngineDefaultsChanged(d, settings.engineThreads, settings.engineHashMb, settings.engineMultiPv)
                    },
                    valueRange = 8f..24f
                )
                Text("${s.threads}: ${settings.engineThreads}")
                Slider(
                    value = settings.engineThreads.toFloat(),
                    onValueChange = {
                        val t = it.roundToInt().coerceIn(1, 4)
                        scope.launch { settingsRepository.setEngineDefaults(settings.engineDepth, t, settings.engineHashMb, settings.engineMultiPv) }
                        onEngineDefaultsChanged(settings.engineDepth, t, settings.engineHashMb, settings.engineMultiPv)
                    },
                    valueRange = 1f..4f
                )
                Text("${s.multiPv}: ${settings.engineMultiPv}")
                Slider(
                    value = settings.engineMultiPv.toFloat(),
                    onValueChange = {
                        val pv = it.roundToInt().coerceIn(1, 5)
                        scope.launch { settingsRepository.setEngineDefaults(settings.engineDepth, settings.engineThreads, settings.engineHashMb, pv) }
                        onEngineDefaultsChanged(settings.engineDepth, settings.engineThreads, settings.engineHashMb, pv)
                    },
                    valueRange = 1f..5f
                )
            }
        }

        // Experimental Chessnut BLE
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.chessnutExperimental, fontWeight = FontWeight.Bold)
                Text(s.chessnutNotice, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("BLE: ${bleState.name}" + (connectedName?.let { " ($it)" } ?: ""), fontSize = 12.sp)
                battery?.let { Text("${s.battery}: ${it.percent}%${if (it.isCharging) " ⚡" else ""}", fontSize = 12.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bleState == BleConnectionState.SCANNING) {
                        OutlinedButton(onClick = { bleController.stopScan() }) { Text(s.stopScan) }
                    } else if (bleState == BleConnectionState.CONNECTED) {
                        OutlinedButton(onClick = { bleController.disconnect() }) { Text(s.disconnect) }
                    } else {
                        Button(onClick = {
                            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                            permissionLauncher.launch(perms)
                        }) { Text(s.scanBoards) }
                    }
                }
                discovered.forEach { board ->
                    OutlinedButton(onClick = { bleController.connect(board.address, board.name) }) {
                        Text("${board.name} (${board.address})")
                    }
                }
            }
        }

        // About & Licenses
        OutlinedButton(onClick = { showLicenseDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text(s.aboutLicenses)
        }
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text(s.aboutLicenses) },
            text = { Text(s.licenseNotice) },
            confirmButton = { Button(onClick = { showLicenseDialog = false }) { Text(s.ok) } }
        )
    }
}
