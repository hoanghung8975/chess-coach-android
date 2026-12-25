package com.chesscoach.app

import com.chesscoach.app.i18n.EnglishStrings
import com.chesscoach.app.i18n.VietnameseStrings
import com.chesscoach.app.ui.analyze.AnalyzeUiState
import com.chesscoach.core.data.settings.AppSettings
import com.chesscoach.core.data.settings.PieceSetId
import com.chesscoach.core.review.MoveQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UxPolishTest {

    @Test
    fun allMoveQualitiesHaveLocalizedLabelAndDescription() {
        for (q in MoveQuality.entries) {
            assertTrue("VI label missing for $q", VietnameseStrings.moveQualityLabel(q).isNotBlank())
            assertTrue("VI desc missing for $q", VietnameseStrings.moveQualityDesc(q).isNotBlank())
            assertTrue("EN label missing for $q", EnglishStrings.moveQualityLabel(q).isNotBlank())
            assertTrue("EN desc missing for $q", EnglishStrings.moveQualityDesc(q).isNotBlank())
        }
    }

    @Test
    fun allPieceSetsHaveDistinctLocalizedLabelsAndSubtitles() {
        val viLabels = PieceSetId.entries.map { VietnameseStrings.pieceSetLabel(it) }
        val enLabels = PieceSetId.entries.map { EnglishStrings.pieceSetLabel(it) }
        val viSubs = PieceSetId.entries.map { VietnameseStrings.pieceSetSubtitle(it) }
        val enSubs = PieceSetId.entries.map { EnglishStrings.pieceSetSubtitle(it) }

        assertEquals(PieceSetId.entries.size, viLabels.toSet().size)
        assertEquals(PieceSetId.entries.size, enLabels.toSet().size)
        assertEquals(PieceSetId.entries.size, viSubs.toSet().size)
        assertEquals(PieceSetId.entries.size, enSubs.toSet().size)
        assertTrue((viLabels + enLabels + viSubs + enSubs).all { it.isNotBlank() })
    }

    @Test
    fun onboardingDefaultsFalseAndEngineUsesSensibleInternalDefaults() {
        val defaults = AppSettings()
        assertFalse(defaults.hasSeenOnboarding)
        assertEquals(14, defaults.engineDepth)
        assertEquals(2, defaults.engineThreads)
        assertEquals(32, defaults.engineHashMb)
        assertEquals(3, defaults.engineMultiPv)

        val analyzeDefaults = AnalyzeUiState()
        assertEquals(14, analyzeDefaults.depth)
        assertEquals(2, analyzeDefaults.threads)
        assertEquals(32, analyzeDefaults.hashMb)
        assertEquals(3, analyzeDefaults.multiPv)
    }

    @Test
    fun eloTierLabelsAndNewStringsArePopulated() {
        val elos = listOf(400, 900, 1300, 1750, 2150, 2600)
        assertEquals(6, elos.map { VietnameseStrings.eloTierLabel(it) }.toSet().size)
        assertEquals(6, elos.map { EnglishStrings.eloTierLabel(it) }.toSet().size)
        assertTrue(VietnameseStrings.editorDragHint.isNotBlank())
        assertTrue(EnglishStrings.editorDragHint.isNotBlank())
        assertTrue(VietnameseStrings.loadAndReviewActiveGame.isNotBlank())
        assertTrue(EnglishStrings.loadAndReviewActiveGame.isNotBlank())
    }
}
