package com.chesscoach.app.ui.learn

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.i18n.LocalStrings
import com.chesscoach.app.ui.components.BoardArrow
import com.chesscoach.app.ui.components.ChessBoard
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.chess.Move
import com.chesscoach.core.chess.MoveGenerator
import com.chesscoach.core.chess.Position
import com.chesscoach.core.data.settings.AppLanguage
import com.chesscoach.core.data.settings.AppSettings
import com.chesscoach.core.fsrs.FsrsCardState
import com.chesscoach.core.fsrs.FsrsRating
import com.chesscoach.core.fsrs.FsrsScheduler
import com.chesscoach.core.fsrs.FsrsState
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnScreen(
    viewModel: LearnViewModel,
    settings: AppSettings,
    onOpenHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onAnalyzeFen: (String) -> Unit
) {
    val s = LocalStrings.current
    val state by viewModel.state.collectAsState()
    val isVi = settings.language == AppLanguage.VI

    // Sub-screen: Interactive Lesson
    state.activeLesson?.let { lesson ->
        val ex = lesson.exercises.getOrNull(state.activeExerciseIdx) ?: return@let
        val pos = remember(ex.fen) { FenCodec.parse(ex.fen) }
        val hintArrows = remember(state.lessonShowHint, ex) {
            if (!state.lessonShowHint) emptyList() else {
                val mv = MoveGenerator.fromUci(pos, ex.acceptedMovesUci.first())
                if (mv != null) listOf(BoardArrow(mv.from, mv.to, Color(0xFF22C55E))) else emptyList()
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.closeLesson() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.prev)
                }
                Text(
                    if (isVi) lesson.titleVi else lesson.titleEn,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                "${state.activeExerciseIdx + 1}/${lesson.exercises.size}: ${if (isVi) ex.promptVi else ex.promptEn}",
                style = MaterialTheme.typography.bodyMedium
            )
            ChessBoard(
                position = pos,
                boardTheme = settings.boardTheme,
                pieceSet = settings.pieceSet,
                hapticsEnabled = settings.hapticsEnabled,
                arrows = hintArrows,
                interactive = state.lessonFeedbackCorrect != true,
                onMove = { viewModel.submitLessonMove(it) },
                modifier = Modifier.fillMaxWidth()
            )
            if (state.lessonShowHint && state.lessonFeedbackCorrect != true) {
                Text(if (isVi) ex.hintVi else ex.hintEn, color = MaterialTheme.colorScheme.secondary)
            }
            when (state.lessonFeedbackCorrect) {
                true -> {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0x3322C55E)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${s.correctMove} ${if (isVi) ex.explanationVi else ex.explanationEn}", color = Color(0xFF4ADE80))
                            Button(onClick = { viewModel.nextLessonExercise() }) { Text(s.nextExercise) }
                        }
                    }
                }
                false -> {
                    Text(s.tryAgain, color = Color(0xFFF87171), fontWeight = FontWeight.Medium)
                }
                null -> Unit
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.showLessonHint() }) { Text(s.hint) }
                OutlinedButton(onClick = { onAnalyzeFen(ex.fen) }) { Text(s.analyzeNow) }
            }
        }
        return
    }

    // Sub-screen: Opening Guide Detail
    state.activeGuide?.let { guide ->
        val moves = viewModel.activeGuideMoves(guide, state.activeVariationId)
        val pos = viewModel.positionForGuide()
        val guideLastMove = remember(state.guidePly, state.activeVariationId, guide.id) {
            if (state.guidePly <= 0) null else {
                var p = Position.initial()
                var last: Move? = null
                for (mNode in moves.take(state.guidePly)) {
                    val mv = MoveGenerator.fromUci(p, mNode.uci) ?: break
                    last = mv
                    p = MoveGenerator.applyMove(p, mv)
                }
                last
            }
        }
        val curNote = moves.getOrNull(state.guidePly - 1)?.let { if (isVi) it.noteVi else it.noteEn }
            ?: if (isVi) guide.summaryVi else guide.summaryEn
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.closeGuide() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
                    Column {
                        Text("${guide.eco} • ${if (isVi) guide.nameVi else guide.nameEn}", fontWeight = FontWeight.Bold)
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = state.activeVariationId == null,
                    onClick = { viewModel.selectVariation(null) },
                    label = { Text(s.mainLine, fontSize = 12.sp) }
                )
                guide.alternatives.forEach { alt ->
                    FilterChip(
                        selected = state.activeVariationId == alt.id,
                        onClick = { viewModel.selectVariation(alt.id) },
                        label = { Text(if (isVi) alt.nameVi else alt.nameEn, fontSize = 12.sp) }
                    )
                }
            }
            ChessBoard(
                position = pos,
                boardTheme = settings.boardTheme,
                pieceSet = settings.pieceSet,
                lastMove = guideLastMove,
                interactive = false,
                modifier = Modifier.fillMaxWidth()
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Text(curNote, modifier = Modifier.padding(12.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                OutlinedButton(onClick = { viewModel.stepGuide(-1) }, enabled = state.guidePly > 0) { Text(s.prev) }
                Text("${state.guidePly}/${moves.size}", modifier = Modifier.align(Alignment.CenterVertically))
                Button(onClick = { viewModel.stepGuide(1) }, enabled = state.guidePly < moves.size) { Text(s.next) }
            }
            // Personal W/D/L stats
            val st = state.guidePersonalStats
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text(s.personalStats, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (st.total == 0) {
                        Text(s.noGamesYet, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("${s.wins}: ${st.whiteWins}  •  ${s.draws}: ${st.draws}  •  ${s.losses}: ${st.blackWins}", fontSize = 13.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.addActiveGuideToFsrs() }) {
                    Text(if (state.guideAddedToast) s.addedToFsrs else s.addToFsrs)
                }
                OutlinedButton(onClick = { onAnalyzeFen(FenCodec.toFen(pos)) }) { Text(s.analyzeNow) }
            }
        }
        return
    }

    // Sub-screen: Opening Trap Viewer
    state.activeTrap?.let { trap ->
        val extra = if (state.trapShowRefutation) trap.refutationMoves else trap.trapMoves
        val allMoves = trap.setupMovesUci + extra.map { it.uci }
        val (pos, trapLastMove) = remember(state.trapPly, state.trapShowRefutation, trap.id) {
            var p = Position.initial()
            var last: Move? = null
            for (u in allMoves.take(state.trapPly)) {
                val m = MoveGenerator.fromUci(p, u) ?: break
                last = m
                p = MoveGenerator.applyMove(p, m)
            }
            p to last
        }
        val extraIdx = state.trapPly - trap.setupMovesUci.size - 1
        val note = if (extraIdx in extra.indices) {
            if (isVi) extra[extraIdx].noteVi else extra[extraIdx].noteEn
        } else {
            if (isVi) trap.summaryVi else trap.summaryEn
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.closeTrap() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
                Text(if (isVi) trap.nameVi else trap.nameEn, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !state.trapShowRefutation, onClick = { viewModel.toggleTrapMode(false) }, label = { Text(s.trapLine) })
                FilterChip(selected = state.trapShowRefutation, onClick = { viewModel.toggleTrapMode(true) }, label = { Text(s.refutationLine) })
            }
            ChessBoard(
                position = pos,
                boardTheme = settings.boardTheme,
                pieceSet = settings.pieceSet,
                flipped = trap.targetSide == "BLACK",
                lastMove = trapLastMove,
                interactive = false,
                modifier = Modifier.fillMaxWidth()
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Text(note, modifier = Modifier.padding(12.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                OutlinedButton(onClick = { viewModel.stepTrap(-1) }, enabled = state.trapPly > 0) { Text(s.prev) }
                Text("${state.trapPly}/${allMoves.size}", modifier = Modifier.align(Alignment.CenterVertically))
                Button(onClick = { viewModel.stepTrap(1) }, enabled = state.trapPly < allMoves.size) { Text(s.next) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.addTrapToFsrs(trap) }) { Text(s.addToFsrs) }
                OutlinedButton(onClick = { onAnalyzeFen(FenCodec.toFen(pos)) }) { Text(s.analyzeNow) }
            }
        }
        return
    }

    // Sub-screen: FSRS Daily Review Queue
    if (state.reviewingFsrs) {
        val card = state.dueCards.getOrNull(state.fsrsCardIndex)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.closeFsrsReview() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
                Text("${s.fsrsDueToday} (${state.dueCards.size})", fontWeight = FontWeight.Bold)
            }
            if (card == null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(s.noCardsDue, modifier = Modifier.padding(20.dp))
                }
            } else {
                val pos = remember(card.fen) { FenCodec.parse(card.fen) }
                val expectedUci = card.expectedMovesUci.split(',').firstOrNull()?.trim().orEmpty()
                val hintArrows = remember(state.fsrsUsedHint, card.cardId) {
                    if (!state.fsrsUsedHint) emptyList() else {
                        val mv = MoveGenerator.fromUci(pos, expectedUci)
                        if (mv != null) listOf(BoardArrow(mv.from, mv.to, Color(0xFF22C55E))) else emptyList()
                    }
                }
                val sourceLabel = when (card.sourceType) {
                    "OPENING_GUIDE" -> s.sourceOpening
                    "OPENING_TRAP" -> s.sourceTrap
                    "GAME_MISTAKE" -> s.sourceGameMistake
                    else -> s.sourcePuzzleMiss
                }
                Text(
                    sourceLabel,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
                Text(if (isVi) card.titleVi else card.titleEn, fontWeight = FontWeight.Bold)
                ChessBoard(
                    position = pos,
                    boardTheme = settings.boardTheme,
                    pieceSet = settings.pieceSet,
                    flipped = pos.sideToMove == com.chesscoach.core.chess.Color.BLACK,
                    arrows = hintArrows,
                    interactive = !state.fsrsCardSolved,
                    onMove = { viewModel.submitFsrsMove(it) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.fsrsWrongAttempts > 0 && !state.fsrsCardSolved) {
                    Text("${s.tryAgain} (${state.fsrsWrongAttempts})", color = Color(0xFFF87171))
                }
                if (!state.fsrsCardSolved) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.revealFsrsHint() }) { Text(s.hint) }
                        OutlinedButton(onClick = { viewModel.gradeCurrentFsrsCard(FsrsRating.AGAIN) }) { Text(s.fsrsAgain) }
                    }
                } else {
                    Text(if (isVi) card.explanationVi else card.explanationEn, color = Color(0xFF4ADE80))
                    val today = LocalDate.now().toEpochDay()
                    val preview = FsrsScheduler.previewIntervals(
                        FsrsCardState(
                            stability = card.stability,
                            difficulty = card.difficulty,
                            reps = card.reps,
                            lapses = card.lapses,
                            state = runCatching { FsrsState.valueOf(card.state) }.getOrDefault(FsrsState.NEW),
                            dueEpochDay = card.dueEpochDay,
                            lastReviewEpochDay = card.lastReviewEpochDay
                        ),
                        today
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FsrsRating.entries.forEach { rating ->
                            val lbl = when (rating) {
                                FsrsRating.AGAIN -> s.fsrsAgain
                                FsrsRating.HARD -> s.fsrsHard
                                FsrsRating.GOOD -> s.fsrsGood
                                FsrsRating.EASY -> s.fsrsEasy
                            }
                            OutlinedButton(
                                onClick = { viewModel.gradeCurrentFsrsCard(rating) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("${preview[rating] ?: 1}${s.daysUnit}", fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Main Learn Hub
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                s.navLearn,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row {
                IconButton(onClick = onOpenHelp) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = s.help)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = s.settings)
                }
            }
        }
        TabRow(selectedTabIndex = state.selectedTab) {
            Tab(selected = state.selectedTab == 0, onClick = { viewModel.selectTab(0) }, text = { Text(s.tabLessons, maxLines = 1) })
            Tab(selected = state.selectedTab == 1, onClick = { viewModel.selectTab(1) }, text = { Text(s.tabOpenings, maxLines = 1) })
            Tab(selected = state.selectedTab == 2, onClick = { viewModel.selectTab(2) }, text = { Text(s.tabTrapsFsrs, maxLines = 1) })
        }

        when (state.selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.lessons, key = { it.id }) { lesson ->
                        val prog = state.lessonProgress[lesson.id]
                        val done = prog?.completedExercises ?: 0
                        val total = lesson.exercises.size.coerceAtLeast(1)
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.openLesson(lesson) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isVi) lesson.chapterVi else lesson.chapterEn, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (isVi) lesson.titleVi else lesson.titleEn, fontWeight = FontWeight.Bold)
                                    if (done >= total) Icon(Icons.Default.CheckCircle, contentDescription = s.completed, tint = MaterialTheme.colorScheme.primary)
                                }
                                Text(if (isVi) lesson.summaryVi else lesson.summaryEn, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LinearProgressIndicator(progress = { done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
            1 -> {
                val filteredEco = remember(state.ecoEntries, state.ecoSearchQuery) {
                    val q = state.ecoSearchQuery.trim()
                    if (q.isEmpty()) state.ecoEntries.take(80)
                    else state.ecoEntries.filter {
                        it.name.contains(q, ignoreCase = true) || it.eco.contains(q, ignoreCase = true)
                    }.take(80)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(s.openingGuides, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    items(state.guides, key = { it.id }) { guide ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.openGuide(guide) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${guide.eco} • ${if (isVi) guide.nameVi else guide.nameEn}", fontWeight = FontWeight.Bold)
                                Text(if (isVi) guide.summaryVi else guide.summaryEn, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("${s.ecoExplorer} (${state.ecoEntries.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = state.ecoSearchQuery,
                            onValueChange = { viewModel.updateEcoSearch(it) },
                            placeholder = { Text(s.searchOpeningHint) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        )
                    }
                    items(filteredEco) { entry ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${entry.eco} — ${entry.name}", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text(entry.pgn, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${s.fsrsDueToday}: ${state.dueCards.size}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text("${s.fsrsMastered}: ${state.masteredCount}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Button(
                                    onClick = { viewModel.startFsrsReview() },
                                    enabled = state.dueCards.isNotEmpty()
                                ) { Text(s.startReview) }
                            }
                        }
                    }
                    items(state.traps, key = { it.id }) { trap ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.openTrap(trap) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${trap.eco} • ${if (isVi) trap.nameVi else trap.nameEn}", fontWeight = FontWeight.Bold)
                                    Text(if (isVi) trap.summaryVi else trap.summaryEn, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    if (trap.targetSide == "WHITE") s.white else s.black,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
