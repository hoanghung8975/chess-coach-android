# ChessCoach Android Implementation Plan

See `docs/superpowers/specs/2026-12-25-chesscoach-android-design.md` for the full approved design.

## Milestones
1. Task 1: Repository creation, Gradle multi-module scaffold, licenses, and Stockfish 19 (`sf_19`) fetch script.
2. Task 2: `:core-chess` rules engine (Standard + Chess960), Zobrist hashing, FEN/X-FEN, SAN, recursive `GameTree`, and annotated PGN RAV codec.
3. Task 3: `:core-chess` ECO Opening Detector, FSRS v5, 9-tier `MoveClassifier`, bilingual `CoachNarrator`, `HumanBotSelector`, and `ChessnutProtocolCodec`.
4. Task 4: `:core-engine` UCI controller, `ProcessUciEngine`, and `EnginePool` tested against live Stockfish 19.
5. Task 5: Offline 50,000-puzzle CC0 SQLite pipeline (`puzzles.db.gz`), ECO opening catalog (~3,500+ entries), 16 bilingual Opening Guides, 16 Opening Traps, and 12 interactive Fundamentals Lessons.
6. Task 6: `:core-data` Room database, 50k puzzle reader, external Chess.com/Lichess importer, DataStore settings, and `:core-ble` Experimental Chessnut GATT manager.
7. Task 7: `:app` Material 3 theme (6 board themes, 3 vector piece sets), live VI/EN localization, adaptive navigation (BottomBar / NavigationRail), `ChessBoard`, `EvalBar`, `AdvantageGraph`, and `ChessClockBar`.
8. Task 8: `:app` Play (human-like bots, mid-game hot-swap, Blunder Alert, clock, Chess960), Learn (Lessons, Openings, Traps, FSRS v5 queue), and Puzzles screens.
9. Task 9: `:app` Analyze (live MultiPV playout, Coach Review, Why Blunder?, Retry Mistakes, Save to FSRS, Continue vs AI), Power Tools (Board Editor, Engine vs Engine, Import), History (FEN Search, Annotated PGN export), and Settings (Chessnut BLE, Licenses).
10. Task 10: Full automated test suite, `arm64-v8a` APK build & content inspection, git hygiene check, and push to `origin/main`.
