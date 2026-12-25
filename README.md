# ChessCoach Android

100% free, privacy-first, offline-first **Vietnamese & English** native Android chess coaching, learning, and **Stockfish 19 NNUE** analysis app.

## Features
- **Live Stockfish 19 Analysis:** Eval bar, MultiPV (1–5 lines) with interactive variation playout, green best-move & red threat arrows, configurable depth/threads/hash.
- **Human-like Bots & Hot-Swap:** 400–3000+ Elo bots across 4 styles (*Attacking, Defensive, Natural, Positional*), mid-game Human ↔ AI hot-swap, Blunder Alert, hints, undo, Chess960, and Bullet/Blitz/Rapid/Classical clock with haptics.
- **Coach-Style Game Review:** Accuracy (%), Estimated Elo, 3-phase breakdown, 9-tier move badges (+ Book), interactive Advantage Graph, Key Moments with bilingual VI/EN explanations, "Why Blunder?", "Retry Mistakes", and "Continue vs AI".
- **Learning, Openings, Traps & FSRS v5:** 12 interactive lessons, ~3,500+ ECO openings, 16 bilingual opening guides with alternatives & personal W/D/L% stats, 16 opening traps, and FSRS v5 spaced repetition (bundled content + 1-tap saved game mistakes & missed puzzles).
- **50,000+ Offline Tactical Puzzles:** Stratified CC0 Lichess puzzle DB (`800–3000+` Elo), multi-motif filtering, adaptive rating, streaks, progressive hints, FSRS save, and jump to Stockfish analysis.
- **Power Tools & Game Database:** Board Editor with live eval, Engine vs Engine (dual Stockfish 19), PGN RAV variation trees, 64-bit Zobrist FEN search, annotated PGN export, Chess.com/Lichess import, and Experimental Chessnut BLE support.

## Build
```bash
# Requires JDK 17/21 and Android SDK (API 35)
./gradlew :core-chess:test :core-engine:test :core-data:testDebugUnitTest :core-ble:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
`ensureStockfishBinary` automatically downloads official Stockfish 19 (`sf_19`) binaries via `scripts/fetch_stockfish.sh` into `app/src/main/jniLibs/arm64-v8a/libstockfish.so` (gitignored to stay below GitHub file-size limits).

## Licenses
- **Stockfish 19:** GNU General Public License v3.0 (`LICENSES/STOCKFISH-GPLv3.txt`) — invoked as an external process.
- **Lichess Puzzles & ECO Openings:** Creative Commons CC0 1.0 Public Domain (`LICENSES/LICHESS-CC0.txt`).
