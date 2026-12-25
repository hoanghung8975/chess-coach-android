package com.chesscoach.core.ble

import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import com.chesscoach.core.chess.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessnutProtocolCodecTest {

    @Test
    fun decodesInitialPosition36BytePacket() {
        val placement = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"
        val packet = ChessnutProtocolCodec.encodeMockFenPacket(placement)
        assertEquals(36, packet.size)
        val decoded = ChessnutProtocolCodec.decodeFenPacket(packet)
        assertEquals(placement, decoded)
    }

    @Test
    fun encodesLedCommandForE2AndE4() {
        val cmd = ChessnutProtocolCodec.encodeLedCommand(
            setOf(Square.fromAlgebraic("e2")!!, Square.fromAlgebraic("e4")!!)
        )
        assertEquals(10, cmd.size)
        assertEquals(0x0A.toByte(), cmd[0])
        assertEquals(0x08.toByte(), cmd[1])
        // Rank 8..1 stored in bytes [2..9]; file h..a stored MSB..LSB (bit 0 = a, bit 7 = h -> check bit ordering)
        val rank4Byte = cmd[2 + (8 - 4)].toInt() and 0xFF
        val rank2Byte = cmd[2 + (8 - 2)].toInt() and 0xFF
        assertTrue(rank4Byte != 0)
        assertTrue(rank2Byte != 0)
        assertEquals(0, cmd[2].toInt() and 0xFF) // Rank 8 off
    }

    @Test
    fun decodesBatteryAndInfersLegalMoveIncludingCastling() {
        val battery = ChessnutProtocolCodec.decodeBattery(byteArrayOf(0x2A, 0x02, (0x80 or 75).toByte(), 0x00))
        assertNotNull(battery)
        assertTrue(battery!!.isCharging)
        assertEquals(75, battery.percent)

        val start = Position.initial()
        val afterE4 = MoveGenerator.applyMove(start, MoveGenerator.fromUci(start, "e2e4")!!)
        val inferred = ChessnutProtocolCodec.inferLegalMove(start, afterE4.placementFen())
        assertEquals("e2e4", inferred?.let { MoveGenerator.toUci(it) })

        val castlePos = FenCodec.parse("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val afterCastle = MoveGenerator.applyMove(castlePos, MoveGenerator.fromUci(castlePos, "e1g1")!!)
        val inferredCastle = ChessnutProtocolCodec.inferLegalMove(castlePos, afterCastle.placementFen())
        assertEquals("e1g1", inferredCastle?.let { MoveGenerator.toUci(it) })
    }
}
