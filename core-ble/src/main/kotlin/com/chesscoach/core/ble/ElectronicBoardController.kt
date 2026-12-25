package com.chesscoach.core.ble

import com.chesscoach.core.chess.Square
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED,
    BLUETOOTH_UNAVAILABLE,
    PERMISSION_REQUIRED
}

data class DiscoveredBoard(
    val name: String,
    val address: String
)

interface ElectronicBoardController {
    val connectionState: StateFlow<BleConnectionState>
    val discoveredBoards: StateFlow<List<DiscoveredBoard>>
    val connectedBoardName: StateFlow<String?>
    val batteryStatus: StateFlow<BatteryStatus?>
    val boardFenEvents: SharedFlow<String>

    fun startScan()
    fun stopScan()
    fun connect(address: String, name: String = "Chessnut Board")
    fun disconnect()
    fun highlightSquares(squares: Set<Square>)
}
