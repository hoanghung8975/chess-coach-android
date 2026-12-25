package com.chesscoach.core.data.content

import kotlinx.serialization.Serializable

@Serializable
data class GuideMove(
    val uci: String,
    val san: String,
    val noteVi: String,
    val noteEn: String
)

@Serializable
data class GuideVariation(
    val id: String,
    val nameVi: String,
    val nameEn: String,
    val branchFromPly: Int,
    val moves: List<GuideMove>
)

@Serializable
data class OpeningGuide(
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
data class OpeningTrap(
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
data class LessonExercise(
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
data class Lesson(
    val id: String,
    val chapter: Int,
    val chapterVi: String,
    val chapterEn: String,
    val titleVi: String,
    val titleEn: String,
    val summaryVi: String,
    val summaryEn: String,
    val exercises: List<LessonExercise>
)
