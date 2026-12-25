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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.drawChessPiece
import com.chesscoach.app.ui.theme.BoardPalettes
import com.chesscoach.app.ui.theme.paletteFor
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    bleController: ElectronicBoardController,
    onReplayOnboarding: () -> Unit,
    onOpenSymbolLegend: () -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val bleState by bleController.connectionState.collectAsState()
    val discovered by bleController.discoveredBoards.collectAsState()
    val connectedName by bleController.connectedBoardName.collectAsState()
    val battery by bleController.batteryStatus.collectAsState()
    var showLicenseDialog by remember { mutableStateOf(false) }

    val boardPalette = paletteFor(settings.boardTheme)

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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
            }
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
                                    .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            ) {
                                val half = size.width / 2f
                                drawRect(pal.light, Offset.Zero, Size(half, half))
                                drawRect(pal.dark, Offset(half, 0f), Size(half, half))
                                drawRect(pal.dark, Offset(0f, half), Size(half, half))
                                drawRect(pal.light, Offset(half, half), Size(half, half))
                            }
                            Text(pal.label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        }

        // Piece Sets (3 visually distinct cards with King / Knight / Queen preview on current board theme)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s.pieceSet, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PieceSetId.entries.forEach { ps ->
                        val selected = ps == settings.pieceSet
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { scope.launch { settingsRepository.setPieceSet(ps) } }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            ) {
                                val cellW = size.width / 3f
                                drawRect(boardPalette.light, Offset(0f, 0f), Size(cellW, size.height))
                                drawRect(boardPalette.dark, Offset(cellW, 0f), Size(cellW, size.height))
                                drawRect(boardPalette.light, Offset(cellW * 2f, 0f), Size(cellW, size.height))
                                val pieceSize = minOf(cellW, size.height)
                                val topPad = (size.height - pieceSize) / 2f
                                val sidePad = (cellW - pieceSize) / 2f
                                drawChessPiece(Piece(ChessColor.WHITE, PieceType.KING), Offset(sidePad, topPad), pieceSize, ps)
                                drawChessPiece(Piece(ChessColor.BLACK, PieceType.KNIGHT), Offset(cellW + sidePad, topPad), pieceSize, ps)
                                drawChessPiece(Piece(ChessColor.WHITE, PieceType.QUEEN), Offset(cellW * 2f + sidePad, topPad), pieceSize, ps)
                            }
                            Text(
                                s.pieceSetLabel(ps),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                s.pieceSetSubtitle(ps),
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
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

        // Help & Guides
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.helpAndGuides, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onReplayOnboarding, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.replayOnboarding)
                }
                OutlinedButton(onClick = onOpenSymbolLegend, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.symbolGuide)
                }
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
        Spacer(Modifier.height(8.dp))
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
