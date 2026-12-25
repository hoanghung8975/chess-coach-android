package com.chesscoach.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.theme.qualityColor
import com.chesscoach.core.review.MoveEvaluation
import com.chesscoach.core.review.MoveQuality

@Composable
fun AdvantageGraph(
    evaluations: List<MoveEvaluation>,
    currentPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1B2430))
            .pointerInput(evaluations) {
                detectTapGestures { offset ->
                    if (evaluations.isEmpty()) return@detectTapGestures
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val idx = (frac * (evaluations.size - 1)).toInt().coerceIn(0, evaluations.lastIndex)
                    onSelectPly(evaluations[idx].ply)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Center equality line
        drawLine(Color(0x55FFFFFF), Offset(0f, midY), Offset(w, midY), strokeWidth = 1.5f)
        if (evaluations.isEmpty()) return@Canvas

        val n = evaluations.size
        fun xFor(i: Int): Float = if (n == 1) w / 2f else (i.toFloat() / (n - 1)) * w
        fun yFor(winPctWhite: Double): Float = h - ((winPctWhite / 100.0).toFloat().coerceIn(0f, 1f) * h)

        val area = Path().apply {
            moveTo(0f, h)
            for (i in evaluations.indices) {
                lineTo(xFor(i), yFor(evaluations[i].winPctWhiteAfter))
            }
            lineTo(w, h)
            close()
        }
        drawPath(area, color = Color(0xDDE2E8F0))

        val line = Path().apply {
            for (i in evaluations.indices) {
                val x = xFor(i)
                val y = yFor(evaluations[i].winPctWhiteAfter)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawPath(line, color = Color(0xFF22C55E), style = Stroke(width = 3f))

        // Highlight critical move markers
        for (i in evaluations.indices) {
            val ev = evaluations[i]
            if (ev.quality in setOf(MoveQuality.BRILLIANT, MoveQuality.GREAT, MoveQuality.BLUNDER, MoveQuality.MISTAKE, MoveQuality.MISS)) {
                drawCircle(
                    color = qualityColor(ev.quality),
                    radius = if (ev.quality == MoveQuality.BLUNDER || ev.quality == MoveQuality.BRILLIANT) 6f else 4.5f,
                    center = Offset(xFor(i), yFor(ev.winPctWhiteAfter))
                )
            }
        }

        // Current ply cursor
        val curIdx = evaluations.indexOfFirst { it.ply == currentPly }
        if (curIdx >= 0) {
            val cx = xFor(curIdx)
            drawLine(Color(0xFFF59E0B), Offset(cx, 0f), Offset(cx, h), strokeWidth = 3f)
        }
    }
}
