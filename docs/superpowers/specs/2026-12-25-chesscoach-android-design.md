# Design Document: ChessCoach Android

**Date:** 2026-12-25
**Target Platform:** Android (Native Kotlin + Jetpack Compose, API 26–35, `arm64-v8a` primary)
**Distribution:** Direct APK sideload / GitHub Releases (`com.chesscoach.app`)
**Languages:** Vietnamese (`vi`) & English (`en`) — live in-app switching
**Repository:** `hoanghung8975/chess-coach-android` (standalone, independent from `flappy-bird`)

## 1. Intent & Why

Build a **100% free, privacy-first, offline-first Android chess coaching and analysis application** that serves as both a **teacher** (explaining *why* moves work or fail, teaching openings/traps with FSRS spaced repetition, guiding fundamentals) and a **serious improvement workbench** (powered locally by **Stockfish 19 NNUE**, 50,000+ CC0 tactical puzzles, coach-style game reviews, and human-like bots). Zero subscriptions, paywalls, ads, accounts, or mandatory internet access.

## 2. Goals, Non-Goals & Anti-Goals

### Goals
1. **Genuine Offline Stockfish 19 Engine (`sf_19`):**
   - Official Stockfish 19 Android ARM64 native binary (`libstockfish.so` in `app/src/main/jniLibs/arm64-v8a/` with `useLegacyPackaging = true` and `android:extractNativeLibs="true"`), executed via `ProcessBuilder` from `nativeLibraryDir`.
   - Real-time eval bar (centipawns + forced mate), green best-move arrow, red opponent-threat arrow, MultiPV 1–5 (default 3) with interactive line playout into variation branches, and configurable depth/threads/hash for battery vs strength.
2. **Human-like Bots, Mid-Game Hot-Swap & Pro Chess Clock:**
   - Play vs AI (`400–3000+` Elo) with 4 playstyles (*Attacking*, *Defensive*, *Natural/Balanced*, *Positional/Solid*).
   - Mid-game hot-swap between Local 2-Player and Play-vs-AI (or swap AI side) at any ply.
   - Toggleable Blunder Alert (warn + takeback), Hints, Undo, and move-strength indicator.
   - Casual untimed mode or Bullet / Blitz / Rapid / Classical presets + custom base minutes & Fischer increment, with haptic feedback.
3. **Coach-Style Post-Game Review & Deep Analysis:**
   - White/Black Accuracy (%), Estimated Performance Elo, 3-Phase Breakdown (Opening / Middlegame / Endgame).
   - 9-tier move quality classification (+ `Book`): `Brilliant`, `Great`, `Best`, `Excellent`, `Good`, `Inaccuracy`, `Mistake`, `Miss`, `Blunder`.
   - Interactive Advantage Graph synced with board.
   - Key Moments with deterministic offline bilingual (`vi`/`en`) explanations (`CoachNarrator`).
   - "Why Blunder?" interactive refutation PV viewer, "Retry Mistakes" drill, and "Continue vs AI" from any ply.
   - Incremental foreground review persisted per ply in Room.
4. **Learning, Openings, Traps & FSRS v5 (Level A):**
   - 12+ interactive bilingual Fundamentals Lessons (Opening Principles, Core Tactics, Essential Endgames).
   - Offline ECO library (~3,500+ entries) for auto opening detection + 16 rich bilingual Opening Guides with alternative variations + local user-game W/D/L% stats.
   - 16 famous Opening Traps (8 White / 8 Black) drilled to mastery.
   - FSRS v5 spaced repetition tracking bundled openings & traps PLUS 1-tap saving of post-game mistakes (`GAME_MISTAKE`) and missed puzzles (`PUZZLE_MISS`) into the daily review queue.
5. **50,000+ Offline Tactical Puzzles:**
   - Stratified high-popularity CC0 Lichess puzzle DB compressed as `assets/puzzles.db.gz`, extracted atomically on first launch to `puzzles_v1.db`.
   - Filter by Elo (`800–3000+`) and motif bitmask, adaptive puzzle Elo rating, streak tracking, progressive hints, FSRS save, and jump to Stockfish analysis.
6. **Power Analysis Tools & Game Database:**
   - Board Editor with live Stockfish 19 eval bar, legality validation, FEN import/export, launch to Analysis / Play / FEN Search.
   - Chess960 (positions `0..959`, X-FEN/Shredder-FEN, `UCI_Chess960`).
   - Engine vs Engine (dual concurrent Stockfish 19 instances via `EnginePool`).
   - Recursive variation tree (`MoveNode` / PGN RAV `(...)`), Room DB with 64-bit Zobrist hash + normalized FEN search index, annotated PGN export (`[%eval]`, NAGs, comments).
   - On-demand import from Chess.com & Lichess public APIs, `.pgn` file, and clipboard.
   - Experimental native Android BLE GATT module for Chessnut electronic boards (`Air / Air+ / Go / Pro`).
7. **Personalization & Ergonomics:**
   - Dark (default), Light, and System themes; 6 board color themes; 3 vector piece sets; Portrait 5-tab BottomBar & Landscape/Tablet NavigationRail split view; live Vietnamese/English switching without Activity restart.

### Non-Goals
- No Camera / Visual AI Board Scanner.
- No paywalls, Pro tier, subscriptions, ads, accounts, or cloud backend.
- No online human-vs-human multiplayer.
- No iOS, Web, or Google Play AAB 16 KB build in this milestone.

## 3. Architecture

Five-module Gradle Android project:
- `:core-chess` — Pure Kotlin JVM: Standard + Chess960 rules, Zobrist hashing, FEN/X-FEN, SAN, recursive `GameTree`, PGN RAV codec, ECO trie detector, FSRS v5, 9-tier `MoveClassifier`, bilingual `CoachNarrator`, `HumanBotSelector`, `ChessnutProtocolCodec`.
- `:core-engine` — Pure Kotlin JVM UCI controller: `UciParser`, `ProcessUciEngine` with generation-gated cancellation, `EnginePool` (up to 2 concurrent Stockfish 19 processes).
- `:core-data` — Android library: Room DB (`games`, `game_positions`, `game_reviews`, `fsrs_cards`, `lesson_progress`, `puzzle_attempts`), `PuzzlesRepository` (50k SQLite DB), `ContentRepository`, `SettingsRepository` (DataStore), `ExternalImportClient` (OkHttp), `GameRepository`.
- `:core-ble` — Android library: Experimental `ChessnutBleManager` using published Chessnut UUIDs (`1b7e8261-...`, `1b7e8271-...`, MTU 500).
- `:app` — Jetpack Compose Material 3 UI, ViewModels, Canvas `ChessBoard` + vector `ChessPieces`, `EvalBar`, `AdvantageGraph`, `ChessClockBar`, Play, Learn, Puzzles, Analyze/Review/Tools, History, Settings.
- `scripts/` — `fetch_stockfish.sh`, `build_puzzles_db.py`, `build_eco_db.py`.

## 4. Technical Decisions Locked
1. `libstockfish.so` (~80 MB) and Linux test binary are `.gitignore`d and downloaded reproducibly via `scripts/fetch_stockfish.sh` (wired to Gradle `ensureStockfishBinary`). `puzzles.db.gz` (~3–6 MB) is committed under `app/src/main/assets/`.
2. `packaging.jniLibs.useLegacyPackaging = true` and `android:extractNativeLibs="true"` ensure Stockfish executes cleanly on Android 8–15.
3. Full GPLv3 text (`LICENSES/STOCKFISH-GPLv3.txt`) and CC0 summary (`LICENSES/LICHESS-CC0.txt`) are bundled in repo and displayed in-app.
4. Recursive `MoveNode` tree from day one supports MultiPV line playout and PGN RAV round-trips.
5. Incremental foreground Coach Review persists per ply into Room.
6. 64-bit Zobrist hash + exact normalized FEN check powers fast local FEN search & user opening W/D/L% stats.
7. Chessnut BLE integrates with Play & Analysis without locking the board on piece mismatch (non-blocking sync banner + LED cues).
