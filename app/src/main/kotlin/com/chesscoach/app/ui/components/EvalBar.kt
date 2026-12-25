package com.chesscoach.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.core.review.MoveClassifier
import java.util.Locale
import kotlin.math.abs

fun formatEval(cp: Int?, mate: Int?): String = when {
    mate != null -> if (mate > 0) "M$mate" else "-M${abs(mate)}"
    cp != null -> {
        val v = cp / 100.0
        if (v >= 0) String.format(Locale.US, "+%.1f", v) else String.format(Locale.US, "%.1f", v)
    }
    else -> "0.0"
}

@Composable
fun EvalBar(
    whiteCp: Int?,
    whiteMate: Int?,
    modifier: Modifier = Modifier,
    vertical: Boolean = true,
    flipped: Boolean = false
) {
    val targetWinPct = (MoveClassifier.winPercent(whiteCp, whiteMate) / 100.0).toFloat().coerceIn(0.03f, 0.97f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetWinPct,
        animationSpec = tween(durationMillis = 320),
        label = "evalBar"
    )
    val label = formatEval(whiteCp, whiteMate)
    val whiteAhead = (whiteMate != null && whiteMate > 0) || (whiteMate == null && (whiteCp ?: 0) >= 0)

    if (vertical) {
        Box(
            modifier = modifier
                .width(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1F2937))
                .border(1.dp, Color(0x3394A3B8), RoundedCornerShape(6.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedFraction)
                    .align(if (flipped) Alignment.TopCenter else Alignment.BottomCenter)
                    .background(Color(0xFFF3F4F6))
            )
            Text(
                text = label,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = if (whiteAhead) Color(0xFF111827) else Color(0xFFF9FAFB),
                modifier = Modifier
                    .align(
                        when {
                            whiteAhead && !flipped -> Alignment.BottomCenter
                            whiteAhead && flipped -> Alignment.TopCenter
                            !whiteAhead && !flipped -> Alignment.TopCenter
                            else -> Alignment.BottomCenter
                        }
                    )
                    .padding(vertical = 4.dp)
            )
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1F2937))
                .border(1.dp, Color(0x3394A3B8), RoundedCornerShape(6.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFraction)
                    .align(Alignment.CenterStart)
                    .background(Color(0xFFF3F4F6))
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (whiteAhead) Color(0xFF111827) else Color(0xFFF9FAFB),
                modifier = Modifier
                    .align(if (whiteAhead) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 8.dp)
            )
        }
    }
}
