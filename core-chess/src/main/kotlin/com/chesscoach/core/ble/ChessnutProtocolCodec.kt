package com.chesscoach.core.ble

import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.Square
import java.util.UUID

data class BatteryStatus(
    val percent: Int,
    val isCharging: Boolean
)

/**
 * Codec for Chessnut's published BLE GATT protocol (Air, Air+, Go, Pro).
 */
object ChessnutProtocolCodec {
    val SERVICE_FEN_UUID: UUID = UUID.fromString("1b7e8261-2877-41c3-b46e-cf057c562023")
    val CHAR_FEN_NOTIFY_UUID: UUID = UUID.fromString("1b7e8262-2877-41c3-b46e-cf057c562023")
    val SERVICE_CMD_UUID: UUID = UUID.fromString("1b7e8271-2877-41c3-b46e-cf057c562023")
    val CHAR_CMD_WRITE_UUID: UUID = UUID.fromString("1b7e8272-2877-41c3-b46e-cf057c562023")
    val CHAR_CMD_NOTIFY_UUID: UUID = UUID.fromString("1b7e8273-2877-41c3-b46e-cf057c562023")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val RECOMMENDED_MTU = 500
    val ENABLE_REALTIME_FEN = byteArrayOf(0x21, 0x01, 0x00)
    val BATTERY_REQUEST = byteArrayOf(0x29, 0x01, 0x00)

    // Index 0..12 maps Chessnut nibble value to FEN piece character.
    private val pieceTable = arrayOf("", "q", "k", "b", "p", "n", "R", "P", "r", "B", "N", "Q", "K")

    /**
     * Decodes a 36-byte Chessnut FEN notification packet into a board placement FEN string.
     * Bytes [2..33] encode 64 squares (4 bits per square) ordered h8, g8, ..., a8, h7, ..., a1.
     */
    fun decodeFenPacket(bytes: ByteArray): String? {
        if (bytes.size < 34) return null
        val sb = StringBuilder(72)
        var byteIdx = 2
        for (rank in 7 downTo 0) {
            val rankChars = Array(8) { "" }
            // Each rank spans 4 bytes (h -> a)
            for (pair in 0..3) {
                val b = bytes[byteIdx++].toInt() and 0xFF
                val low = b and 0x0F
                val high = (b ushr 4) and 0x0F
                val fileFirst = 7 - pair * 2
                val fileSecond = fileFirst - 1
                if (low !in pieceTable.indices || high !in pieceTable.indices) return null
                rankChars[fileFirst] = pieceTable[low]
                rankChars[fileSecond] = pieceTable[high]
            }
            var empty = 0
            for (file in 0..7) {
                val ch = rankChars[file]
                if (ch.isEmpty()) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(ch)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        return sb.toString()
    }

    /** Encodes a 10-byte classic Chessnut LED control command ([0x0A, 0x08, r8..r1]). */
    fun encodeLedCommand(squares: Set<Square>): ByteArray {
        val cmd = ByteArray(10)
        cmd[0] = 0x0A
        cmd[1] = 0x08
        for (sq in squares) {
            val byteIndex = 2 + (7 - sq.rank)
            val bitIndex = sq.file
            cmd[byteIndex] = (cmd[byteIndex].toInt() or (1 shl bitIndex)).toByte()
        }
        return cmd
    }

    fun decodeBattery(bytes: ByteArray): BatteryStatus? {
        if (bytes.size < 3 || bytes[0] != 0x2A.toByte()) return null
        val raw = bytes[2].toInt() and 0xFF
        val charging = (raw and 0x80) != 0
        val percent = (raw and 0x7F).coerceIn(0, 100)
        return BatteryStatus(percent = percent, isCharging = charging)
    }

    /** Infers a single legal chess move connecting [currentPos] to the physical board [placementFen]. */
    fun inferLegalMove(currentPos: Position, placementFen: String): Move? {
        val target = placementFen.trim()
        if (target == currentPos.placementFen()) return null
        for (move in MoveGenerator.generateLegalMoves(currentPos)) {
            val next = MoveGenerator.applyMove(currentPos, move)
            if (next.placementFen() == target) return move
        }
        return null
    }

    /** Helper used in unit tests to construct a valid 36-byte Chessnut FEN packet from placement FEN. */
    fun encodeMockFenPacket(placementFen: String): ByteArray {
        val out = ByteArray(36)
        out[0] = 0x01
        out[1] = 0x24
        val ranks = placementFen.split('/')
        require(ranks.size == 8) { "Invalid placement FEN" }
        var byteIdx = 2
        for (r in 0..7) {
            val expanded = mutableListOf<String>()
            for (ch in ranks[r]) {
                if (ch.isDigit()) {
                    repeat(ch - '0') { expanded.add("") }
                } else {
                    expanded.add(ch.toString())
                }
            }
            require(expanded.size == 8)
            for (pair in 0..3) {
                val f1 = 7 - pair * 2
                val f2 = f1 - 1
                val low = pieceTable.indexOf(expanded[f1]).coerceAtLeast(0)
                val high = pieceTable.indexOf(expanded[f2]).coerceAtLeast(0)
                out[byteIdx++] = ((high shl 4) or low).toByte()
            }
        }
        return out
    }
}
