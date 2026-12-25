package com.chesscoach.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.theme.qualityColor
import com.chesscoach.core.data.settings.AppLanguage
import com.chesscoach.core.review.MoveQuality

private val LegendOrder = listOf(
    MoveQuality.BRILLIANT,
    MoveQuality.GREAT,
    MoveQuality.BEST,
    MoveQuality.EXCELLENT,
    MoveQuality.GOOD,
    MoveQuality.BOOK,
    MoveQuality.INACCURACY,
    MoveQuality.MISTAKE,
    MoveQuality.MISS,
    MoveQuality.BLUNDER
)

fun badgeTextColor(quality: MoveQuality): Color =
    if (quality in setOf(MoveQuality.INACCURACY, MoveQuality.GOOD, MoveQuality.EXCELLENT)) {
        Color(0xFF111827)
    } else {
        Color.White
    }

@Composable
fun MoveQualityBadgeCircle(
    quality: MoveQuality,
    size: Dp = 26.dp,
    modifier: Modifier = Modifier
) {
    val label = if (quality == MoveQuality.BOOK) "B" else quality.symbol
    val textColor = badgeTextColor(quality)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(qualityColor(quality))
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * if (label.length > 1) 0.42f else 0.50f).sp,
            maxLines = 1
        )
    }
}

@Composable
fun MoveQualityLegendDialog(onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val isVi = s.language == AppLanguage.VI

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        s.symbolGuide,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = s.close)
                    }
                }
                Text(
                    if (isVi) "Ý nghĩa các ký hiệu hiển thị trên bàn cờ và trong báo cáo phân tích:"
                    else "What each badge on the board and game review means:",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendOrder.forEach { q ->
                        val sym = if (q == MoveQuality.BOOK) "B" else q.symbol
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MoveQualityBadgeCircle(quality = q, size = 30.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${s.moveQualityLabel(q)} ($sym)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    s.moveQualityDesc(q),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(s.close)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingDialog(onFinish: () -> Unit) {
    val s = LocalStrings.current
    val isVi = s.language == AppLanguage.VI
    var page by remember { mutableIntStateOf(0) }
    val totalPages = 5

    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header progress row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(totalPages) { i ->
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (i == page) 22.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (i == page) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                            )
                        }
                    }
                    TextButton(onClick = onFinish) {
                        Text(s.skip, fontSize = 12.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (page) {
                        0 -> {
                            GuideTitle(
                                icon = Icons.Default.School,
                                title = if (isVi) "Chào mừng đến với ChessCoach!" else "Welcome to ChessCoach!",
                                subtitle = if (isVi) "Miễn phí 100%, không quảng cáo, hoạt động ngoại tuyến hoàn toàn. Dưới đây là bản đồ 5 mục chính ở thanh dưới:"
                                else "100% free, ad-free, fully offline. Here is where every feature lives on the bottom bar:"
                            )
                            GuideIconRow(Icons.Default.SportsEsports, s.navPlay, if (isVi) "Đấu với AI thông minh như người, 2 người, hoặc Chess960." else "Play human-like AI, 2-player local, or Chess960.")
                            GuideIconRow(Icons.AutoMirrored.Filled.MenuBook, s.navLearn, if (isVi) "Bài học tương tác, hướng dẫn khai cuộc, bẫy & ôn tập FSRS." else "Interactive lessons, openings, traps & FSRS review.")
                            GuideIconRow(Icons.Default.Extension, s.navPuzzles, if (isVi) "Hơn 50.000 bài tập chiến thuật lọc theo Elo và chủ đề." else "50,000+ offline puzzles filtered by rating and motif.")
                            GuideIconRow(Icons.Default.Analytics, s.navAnalyze, if (isVi) "Gợi ý AI trực tiếp, báo cáo HLV, chỉnh bàn cờ & nhập ván." else "Live AI tips, coach review, board editor & imports.")
                            GuideIconRow(Icons.Default.History, s.navHistory, if (isVi) "Lưu tự động mọi ván đấu, tìm theo thế cờ (FEN) & xuất PGN." else "Saved games, FEN position search & PGN export.")
                        }
                        1 -> {
                            GuideTitle(
                                icon = Icons.Default.SportsEsports,
                                title = if (isVi) "Cách chơi & điều khiển ván cờ" else "Playing & Board Controls",
                                subtitle = if (isVi) "Chạm quân cờ rồi chạm ô đích, hoặc kéo thả trực tiếp. Mọi nút công cụ đều có tên ngay dưới bàn cờ:"
                                else "Tap to move or drag-and-drop pieces. All tools are clearly labeled right below the board:"
                            )
                            GuideBullet(if (isVi) "Ván mới" else "New Game", if (isVi) "Chọn Đấu AI (Elo 400–3000 & phong cách), 2 người, Chess960 và đồng hồ." else "Pick Vs Bot (Elo 400–3000 & style), 2 Players, Chess960, and clock.")
                            GuideBullet(if (isVi) "Đổi quyền" else "Switch", if (isVi) "Chuyển quyền cầm quân giữa Người và AI ngay giữa ván bất cứ lúc nào." else "Hot-swap either side between Human and AI mid-game.")
                            GuideBullet(if (isVi) "Gợi ý & Đi lại" else "Hint & Undo", if (isVi) "Mũi tên xanh lá chỉ nước nên đi. Bạn có thể đi lại để thử phương án khác." else "Green arrow suggests the best move. Undo anytime to try again.")
                            GuideBullet(if (isVi) "Trợ lý HLV" else "Coach Aids", if (isVi) "Bật/tắt Cảnh báo sai lầm, Thanh đánh giá và Mũi tên ngay trong khung Trợ lý." else "Toggle Blunder Alert, Eval Bar, and Arrows right in the Coach card.")
                        }
                        2 -> {
                            GuideTitle(
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                title = if (isVi) "Học Khai cuộc, Bẫy & FSRS" else "Openings, Traps & FSRS",
                                subtitle = if (isVi) "Ghi nhớ lâu dài thay vì học vẹt bằng lịch ôn tập thông minh (tương tự Anki):"
                                else "Build lasting chess intuition with smart spaced repetition:"
                            )
                            GuideBullet(if (isVi) "Bài học" else "Lessons", if (isVi) "Thực hành trực tiếp các nguyên tắc cơ bản và đòn chiến thuật." else "Hands-on interactive exercises for fundamentals and tactics.")
                            GuideBullet(if (isVi) "Khai cuộc" else "Openings", if (isVi) "Xem giải thích từng nước đi và bấm \"Thêm ôn FSRS\" để lưu lại." else "Study move-by-move plans and tap \"Add to FSRS\" to retain them.")
                            GuideBullet(if (isVi) "Bẫy & FSRS" else "Traps & FSRS", if (isVi) "Học cách giăng bẫy, hóa giải bẫy và ôn tập các nước đi sai từ ván cờ." else "Learn traps, refutations, and review missed tactics from your games.")
                            GuideBullet(if (isVi) "50.000+ Chiến thuật" else "50,000+ Puzzles", if (isVi) "Ở tab Chiến thuật, bấm biểu tượng lọc ở góc trên để chọn chủ đề (Chĩa đôi, Ghim, Chiếu hết...)." else "In Puzzles, tap the top Filter icon to pick motifs and Elo range.")
                        }
                        3 -> {
                            GuideTitle(
                                icon = Icons.Default.Analytics,
                                title = if (isVi) "Đọc phân tích AI dễ dàng" else "Reading AI Analysis",
                                subtitle = if (isVi) "Ứng dụng tự động tối ưu sức mạnh phân tích — bạn chỉ cần tập trung vào nước cờ:"
                                else "Analysis is tuned automatically — just focus on improving your chess:"
                            )
                            GuideBullet(if (isVi) "Thanh đánh giá (+1.5 / M3)" else "Eval Bar (+1.5 / M3)", if (isVi) "Số dương (+): Trắng ưu thế. Số âm (-): Đen ưu thế. M3: chiếu hết sau 3 nước." else "Positive (+): White is better. Negative (-): Black is better. M3: mate in 3.")
                            GuideBullet(if (isVi) "Mũi tên xanh lá" else "Green Arrow", if (isVi) "Nước đi tốt nhất mà HLV AI gợi ý cho bạn." else "The strongest move recommended by the AI Coach.")
                            GuideBullet(if (isVi) "Mũi tên đỏ" else "Red Arrow", if (isVi) "Mối đe dọa nguy hiểm mà đối thủ đang nhắm tới." else "A threat your opponent is preparing against you.")
                            GuideBullet(if (isVi) "Đánh giá HLV" else "Coach Review", if (isVi) "Nhấn \"Chạy đánh giá HLV\" để xem độ chính xác, biểu đồ lợi thế, \"Tại sao sai lầm?\" và \"Thử lại sai lầm\"." else "Run Coach Review for accuracy, advantage graph, \"Why Blunder?\", and retry drills.")
                        }
                        4 -> {
                            GuideTitle(
                                icon = Icons.AutoMirrored.Filled.HelpOutline,
                                title = if (isVi) "Hiểu nhanh các ký hiệu nước đi" else "Quick Guide to Move Symbols",
                                subtitle = if (isVi) "Bất cứ lúc nào thấy ký hiệu lạ, bạn có thể chạm thẳng vào huy hiệu đó hoặc bấm nút (?) góc trên để xem đầy đủ:"
                                else "Tap any move badge or the (?) button at the top right of any screen anytime to open the full legend:"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    MoveQuality.BRILLIANT,
                                    MoveQuality.BEST,
                                    MoveQuality.EXCELLENT,
                                    MoveQuality.INACCURACY,
                                    MoveQuality.MISTAKE,
                                    MoveQuality.MISS,
                                    MoveQuality.BLUNDER
                                ).forEach { q ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        MoveQualityBadgeCircle(q, size = 22.dp)
                                        Text(s.moveQualityLabel(q), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            Text(
                                if (isVi) "Mẹo: Bạn có thể đổi bộ quân cờ và màu bàn cờ đẹp hơn trong mục Cài đặt (biểu tượng bánh răng)."
                                else "Tip: Customize board colors and piece sets anytime in Settings (gear icon).",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Footer navigation buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (page > 0) {
                        OutlinedButton(onClick = { page-- }) { Text(s.back) }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Button(
                        onClick = {
                            if (page < totalPages - 1) page++ else onFinish()
                        }
                    ) {
                        Text(if (page < totalPages - 1) s.next else s.startPlaying)
                    }
                }
            }
        }
    }
}

@Composable
fun ScreenHelpDialog(
    tabIndex: Int,
    onDismiss: () -> Unit,
    onOpenSymbolGuide: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val s = LocalStrings.current
    val isVi = s.language == AppLanguage.VI

    val (title, items) = when (tabIndex) {
        0 -> (if (isVi) "Hướng dẫn màn Chơi" else "Play Screen Help") to (
            if (isVi) listOf(
                "Ván mới" to "Mở thiết lập Đấu AI (chọn Elo, phong cách), 2 người, Chess960 và đồng hồ.",
                "Đổi quyền" to "Chuyển Trắng hoặc Đen sang AI/Người ngay giữa ván đấu.",
                "Gợi ý & Đi lại" to "Hiện mũi tên xanh lá gợi ý hoặc quay lại nước trước.",
                "Trợ lý HLV" to "Bật/tắt Cảnh báo sai lầm khi đang chơi, Thanh đánh giá và Mũi tên.",
                "Phân tích" to "Đưa thế cờ hiện tại sang tab Phân tích để xem sâu hơn."
            ) else listOf(
                "New Game" to "Configure Vs Bot (Elo, style), 2 Players, Chess960, and clock.",
                "Switch" to "Hand White or Black over to AI or Human mid-game.",
                "Hint & Undo" to "Show the green hint arrow or take back your last move.",
                "Coach Aids" to "Toggle live Blunder Alert, Eval Bar, and arrows.",
                "Analyze" to "Send the current position to the Analyze tab."
            )
        )
        1 -> (if (isVi) "Hướng dẫn màn Học" else "Learn Screen Help") to (
            if (isVi) listOf(
                "Bài học" to "Bài tập tương tác có gợi ý và giải thích chi tiết từng bước.",
                "Khai cuộc" to "Hướng dẫn từng nước khai cuộc, biến thay thế và tra cứu kho ECO.",
                "Bẫy & FSRS" to "Xem biến bẫy + cách hóa giải và ôn tập ngắt quãng hàng ngày.",
                "Thêm ôn FSRS" to "Lưu khai cuộc hoặc bẫy vào lịch ôn tự động để nhớ lâu."
            ) else listOf(
                "Lessons" to "Interactive exercises with hints and move explanations.",
                "Openings" to "Move-by-move guides, alternatives, and searchable ECO database.",
                "Traps & FSRS" to "Trap lines, refutations, and daily spaced-repetition queue.",
                "Add to FSRS" to "Save openings or traps into your smart review schedule."
            )
        )
        2 -> (if (isVi) "Hướng dẫn màn Chiến thuật" else "Puzzles Screen Help") to (
            if (isVi) listOf(
                "Lọc (biểu tượng phễu)" to "Chọn khoảng Elo (800–3200) và chủ đề như Chĩa đôi, Ghim, Xiên, Chiếu hết.",
                "Gợi ý" to "Chạm lần 1 để sáng quân cần đi, chạm lần 2 để hiện mũi tên đích.",
                "Lưu ôn FSRS" to "Khi giải sai, lưu ngay bài đó để ôn lại sau."
            ) else listOf(
                "Filter (funnel icon)" to "Pick Elo range (800–3200) and motifs like Fork, Pin, Skewer, Mate.",
                "Hint" to "Tap once to highlight the piece, twice to reveal the arrow.",
                "Save to FSRS" to "Save missed puzzles to review later."
            )
        )
        3 -> (if (isVi) "Hướng dẫn màn Phân tích" else "Analyze Screen Help") to (
            if (isVi) listOf(
                "Phân tích (trực tiếp)" to "Chạm vào bất kỳ nước gợi ý nào ở khung dưới để thử trên bàn cờ. Mũi tên xanh = nên đi, đỏ = đe dọa.",
                "Đánh giá HLV" to "Phân tích cả ván cờ, xem % chính xác, biểu đồ lợi thế, \"Tại sao sai lầm?\" và \"Thử lại sai lầm\".",
                "Công cụ" to "Chỉnh bàn cờ (xếp quân tùy ý), Engine đấu Engine, hoặc nhập ván từ Chess.com / Lichess / PGN.",
                "Huy hiệu nước đi" to "Chạm vào bất kỳ huy hiệu nước đi nào (?!, ✓, ??,...) để mở bảng giải thích."
            ) else listOf(
                "Live Analysis" to "Tap any candidate move below the board to preview it. Green arrow = best move, red = threat.",
                "Coach Review" to "Full game report with accuracy, advantage graph, \"Why Blunder?\", and retry drills.",
                "Tools" to "Board Editor, Engine vs Engine match, and Chess.com / Lichess / PGN import.",
                "Move Badges" to "Tap any badge (?!, ✓, ??, etc.) to open the full symbol guide."
            )
        )
        else -> (if (isVi) "Hướng dẫn màn Lịch sử" else "History Screen Help") to (
            if (isVi) listOf(
                "Tìm kiếm" to "Tìm nhanh theo tên kỳ thủ, mã ECO hoặc tên khai cuộc.",
                "Tìm theo FEN" to "Dán chuỗi FEN để lọc ra mọi ván từng đi qua thế cờ đó.",
                "Xem lại / Phân tích" to "Mở ván cờ để chạy báo cáo HLV hoặc xem phân tích chi tiết.",
                "Chia sẻ" to "Xuất và sao chép PGN kèm chú thích."
            ) else listOf(
                "Search" to "Filter saved games by player, ECO code, or opening name.",
                "Search FEN" to "Find every saved game that reached a specific board position.",
                "Review / Analyze" to "Open any game in Coach Review or Live Analysis.",
                "Share" to "Export and copy annotated PGN."
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = s.close) }
                }
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { (heading, desc) ->
                        GuideBullet(heading, desc)
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDismiss(); onOpenSymbolGuide() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.symbolGuideShort, fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onDismiss(); onReplayOnboarding() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.userGuide, fontSize = 11.sp, maxLines = 1)
                    }
                }
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(s.close)
                }
            }
        }
    }
}

@Composable
private fun GuideTitle(icon: ImageVector, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GuideIconRow(icon: ImageVector, title: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(desc, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GuideBullet(heading: String, desc: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(heading, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        Text(desc, fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
