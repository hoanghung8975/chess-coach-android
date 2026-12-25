package com.chesscoach.core.content

import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import com.chesscoach.core.opening.EcoEntry
import com.chesscoach.core.opening.OpeningDetector
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@Serializable
data class GuideMove(val uci: String, val san: String, val noteVi: String, val noteEn: String)

@Serializable
data class GuideVariation(
    val id: String,
    val nameVi: String,
    val nameEn: String,
    val branchFromPly: Int,
    val moves: List<GuideMove>
)

@Serializable
data class OpeningGuideTestDto(
    val id: String,
    val eco: String,
    val nameVi: String,
    val nameEn: String,
    val summaryVi: String,
    val summaryEn: String,
    val mainLine: List<GuideMove>,
    val alternatives: List<GuideVariation>
)

@Serializable
data class OpeningTrapTestDto(
    val id: String,
    val nameVi: String,
    val nameEn: String,
    val eco: String,
    val targetSide: String,
    val difficulty: Int,
    val setupMovesUci: List<String>,
    val trapMoves: List<GuideMove>,
    val refutationMoves: List<GuideMove>,
    val summaryVi: String,
    val summaryEn: String
)

@Serializable
data class LessonExerciseTestDto(
    val fen: String,
    val promptVi: String,
    val promptEn: String,
    val acceptedMovesUci: List<String>,
    val hintVi: String,
    val hintEn: String,
    val explanationVi: String,
    val explanationEn: String
)

@Serializable
data class LessonTestDto(
    val id: String,
    val chapter: Int,
    val chapterVi: String,
    val chapterEn: String,
    val titleVi: String,
    val titleEn: String,
    val summaryVi: String,
    val summaryEn: String,
    val exercises: List<LessonExerciseTestDto>
)

class BundledContentValidationTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun assetFile(name: String): File {
        val candidates = listOf(
            File("../app/src/main/assets/$name"),
            File("app/src/main/assets/$name")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Asset not found: $name")
    }

    @Test
    fun ecoCatalogHasAtLeast3000EntriesAndLoadsDetector() {
        val entries = json.decodeFromString<List<EcoEntry>>(assetFile("eco_openings.json").readText())
        assertTrue("Expected >= 3000 ECO entries, got ${entries.size}", entries.size >= 3000)
        val detector = OpeningDetector.fromEntries(entries)
        assertNotNull(detector.detectByUci(listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4")))
    }

    @Test
    fun allOpeningGuidesHaveLegalMovesAndBilingualText() {
        val guides = json.decodeFromString<List<OpeningGuideTestDto>>(assetFile("opening_guides.json").readText())
        assertTrue("Expected >= 15 guides, got ${guides.size}", guides.size >= 15)
        for (g in guides) {
            assertTrue("Missing text in ${g.id}", g.nameVi.isNotBlank() && g.nameEn.isNotBlank() && g.summaryVi.isNotBlank() && g.summaryEn.isNotBlank())
            var pos = Position.initial()
            val history = mutableListOf(pos)
            for (m in g.mainLine) {
                val legal = MoveGenerator.fromUci(pos, m.uci)
                assertNotNull("Illegal mainLine move ${m.uci} in guide ${g.id}", legal)
                pos = MoveGenerator.applyMove(pos, legal!!)
                history.add(pos)
                assertTrue("Empty note in ${g.id}:${m.uci}", m.noteVi.isNotBlank() && m.noteEn.isNotBlank())
            }
            for (alt in g.alternatives) {
                assertTrue("Invalid branchFromPly ${alt.branchFromPly} in ${g.id}/${alt.id}", alt.branchFromPly in 0 until history.size)
                var aPos = history[alt.branchFromPly]
                for (m in alt.moves) {
                    val legal = MoveGenerator.fromUci(aPos, m.uci)
                    assertNotNull("Illegal alt move ${m.uci} in ${g.id}/${alt.id}", legal)
                    aPos = MoveGenerator.applyMove(aPos, legal!!)
                }
            }
        }
    }

    @Test
    fun allOpeningTrapsHaveLegalSetupTrapAndRefutationMoves() {
        val traps = json.decodeFromString<List<OpeningTrapTestDto>>(assetFile("opening_traps.json").readText())
        assertTrue("Expected >= 16 traps, got ${traps.size}", traps.size >= 16)
        for (t in traps) {
            assertTrue("Missing text in ${t.id}", t.nameVi.isNotBlank() && t.nameEn.isNotBlank())
            var setupPos = Position.initial()
            for (u in t.setupMovesUci) {
                val mv = MoveGenerator.fromUci(setupPos, u)
                assertNotNull("Illegal setup move $u in trap ${t.id}", mv)
                setupPos = MoveGenerator.applyMove(setupPos, mv!!)
            }
            var trapPos = setupPos
            for (m in t.trapMoves) {
                val mv = MoveGenerator.fromUci(trapPos, m.uci)
                assertNotNull("Illegal trap move ${m.uci} in trap ${t.id}", mv)
                trapPos = MoveGenerator.applyMove(trapPos, mv!!)
            }
            var refPos = setupPos
            for (m in t.refutationMoves) {
                val mv = MoveGenerator.fromUci(refPos, m.uci)
                assertNotNull("Illegal refutation move ${m.uci} in trap ${t.id}", mv)
                refPos = MoveGenerator.applyMove(refPos, mv!!)
            }
        }
    }

    @Test
    fun allLessonsHaveLegalAcceptedMoves() {
        val lessons = json.decodeFromString<List<LessonTestDto>>(assetFile("lessons.json").readText())
        assertTrue("Expected >= 18 lessons, got ${lessons.size}", lessons.size >= 18)
        for (l in lessons) {
            assertTrue(l.exercises.isNotEmpty())
            for (ex in l.exercises) {
                val pos = FenCodec.parse(ex.fen)
                assertTrue("No accepted moves in ${l.id}", ex.acceptedMovesUci.isNotEmpty())
                for (u in ex.acceptedMovesUci) {
                    val mv = MoveGenerator.fromUci(pos, u)
                    assertNotNull("Illegal exercise move $u in lesson ${l.id} (${ex.fen})", mv)
                }
                assertTrue(ex.promptVi.isNotBlank() && ex.promptEn.isNotBlank())
            }
        }
    }
}
