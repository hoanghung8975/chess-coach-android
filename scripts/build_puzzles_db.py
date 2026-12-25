#!/usr/bin/env python3
"""
Builds a compact, stratified 50,000-puzzle CC0 SQLite database from Lichess Open Puzzle DB.
Output: app/src/main/assets/puzzles.db.gz

Schema:
  puzzles(
    id TEXT PRIMARY KEY,
    fen TEXT NOT NULL,
    moves TEXT NOT NULL,
    rating INTEGER NOT NULL,
    themes TEXT NOT NULL,
    theme_mask INTEGER NOT NULL
  )
Index:
  idx_puzzles_rating_mask ON puzzles(rating, theme_mask)
"""
import csv
import gzip
import heapq
import os
import shutil
import sqlite3
import subprocess
import sys
import tempfile

SOURCE_URL = "https://database.lichess.org/lichess_db_puzzle.csv.zst"
SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
ROOT_DIR = os.path.dirname(SCRIPT_DIR)
OUT_GZ = os.path.join(ROOT_DIR, "app", "src", "main", "assets", "puzzles.db.gz")

TARGET_TOTAL = 50_000
BANDS = [
    (800, 1000, 4500),
    (1000, 1200, 5500),
    (1200, 1400, 6000),
    (1400, 1600, 6500),
    (1600, 1800, 6500),
    (1800, 2000, 5500),
    (2000, 2200, 5000),
    (2200, 2400, 4000),
    (2400, 2600, 3500),
    (2600, 3500, 3000),
]

# Bitmask order MUST match com.chesscoach.core.data.puzzles.PuzzleMotif exactly.
MOTIFS = [
    ("fork", 1 << 0),
    ("pin", 1 << 1),
    ("skewer", 1 << 2),
    ("discoveredAttack", 1 << 3),
    ("mateIn1", 1 << 4),
    ("mateIn2", 1 << 5),
    ("mateIn3", 1 << 6),
    ("mate", 1 << 7),
    ("backRankMate", 1 << 8),
    ("sacrifice", 1 << 9),
    ("deflection", 1 << 10),
    ("trappedPiece", 1 << 11),
    ("endgame", 1 << 12),
    ("opening", 1 << 13),
    ("middlegame", 1 << 14),
    ("attraction", 1 << 15),
    ("clearance", 1 << 16),
    ("exposedKing", 1 << 17),
    ("hangingPiece", 1 << 18),
    ("interference", 1 << 19),
    ("overloading", 1 << 20),
    ("promotion", 1 << 21),
    ("quietMove", 1 << 22),
    ("smotheredMate", 1 << 23),
    ("xRayAttack", 1 << 24),
    ("zugzwang", 1 << 25),
]
MOTIF_BIT = dict(MOTIFS)


def theme_mask(themes_str: str) -> int:
    mask = 0
    for t in themes_str.split():
        b = MOTIF_BIT.get(t)
        if b is not None:
            mask |= b
    return mask


def main() -> int:
    if shutil.which("zstd") is None:
        print("ERROR: zstd is required. Install with: sudo apt-get install -y zstd", file=sys.stderr)
        return 1

    os.makedirs(os.path.dirname(OUT_GZ), exist_ok=True)
    band_heaps = [[] for _ in BANDS]
    counter = 0

    print(f"Streaming {SOURCE_URL} ...")
    curl_proc = subprocess.Popen(
        ["curl", "-fSL", "--retry", "3", SOURCE_URL],
        stdout=subprocess.PIPE,
    )
    zstd_proc = subprocess.Popen(
        ["zstd", "-dc"],
        stdin=curl_proc.stdout,
        stdout=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    assert curl_proc.stdout is not None
    curl_proc.stdout.close()

    try:
        reader = csv.reader(zstd_proc.stdout)
        header = next(reader, None)
        # PuzzleId,FEN,Moves,Rating,RatingDeviation,Popularity,NbPlays,Themes,...
        if not header or header[0] != "PuzzleId":
            print(f"Unexpected CSV header: {header}", file=sys.stderr)
            return 1

        # Scan up to 1.6M rows (~35s) to gather ample popular puzzles in every Elo band including 2600+.
        max_rows = int(os.environ.get("MAX_PUZZLE_ROWS", "2500000"))
        for row in reader:
            counter += 1
            if counter > max_rows:
                break
            if len(row) < 8:
                continue
            try:
                rating = int(row[3])
                rd = int(row[4])
                popularity = int(row[5])
                nb_plays = int(row[6])
            except ValueError:
                continue
            if rd > 90 or popularity < 80 or nb_plays < 100:
                continue
            mask = theme_mask(row[7])
            if mask == 0:
                continue

            # Find band
            b_idx = -1
            for i, (lo, hi, _) in enumerate(BANDS):
                if lo <= rating < hi:
                    b_idx = i
                    break
            if b_idx < 0:
                continue

            cap = BANDS[b_idx][2]
            score = (popularity, min(nb_plays, 50_000), counter)
            item = (score, row[0], row[1], row[2], rating, row[7], mask)
            h = band_heaps[b_idx]
            if len(h) < cap:
                heapq.heappush(h, item)
            elif score > h[0][0]:
                heapq.heapreplace(h, item)

            if counter % 500_000 == 0:
                sizes = [len(h) for h in band_heaps]
                print(f"  Scanned {counter:,} rows -> band fills: {sizes}")
    finally:
        # Stop upstream cleanly once we have reached max_rows
        if zstd_proc.poll() is None:
            zstd_proc.terminate()
        if curl_proc.poll() is None:
            curl_proc.terminate()
        zstd_proc.wait()
        curl_proc.wait()

    selected = []
    for i, h in enumerate(band_heaps):
        lo, hi, cap = BANDS[i]
        print(f"Band {lo}-{hi}: selected {len(h):,} / {cap:,}")
        selected.extend(h)

    if len(selected) < TARGET_TOTAL:
        print(f"WARNING: Selected {len(selected):,} < {TARGET_TOTAL:,}", file=sys.stderr)
        if len(selected) < 50_000:
            return 2

    selected.sort(key=lambda x: (x[4], x[1]))

    with tempfile.TemporaryDirectory() as tmp:
        db_path = os.path.join(tmp, "puzzles.db")
        conn = sqlite3.connect(db_path)
        cur = conn.cursor()
        cur.execute("PRAGMA journal_mode = OFF")
        cur.execute("PRAGMA synchronous = OFF")
        cur.execute(
            """
            CREATE TABLE puzzles (
                id TEXT PRIMARY KEY,
                fen TEXT NOT NULL,
                moves TEXT NOT NULL,
                rating INTEGER NOT NULL,
                themes TEXT NOT NULL,
                theme_mask INTEGER NOT NULL
            )
            """
        )
        cur.executemany(
            "INSERT INTO puzzles (id, fen, moves, rating, themes, theme_mask) VALUES (?, ?, ?, ?, ?, ?)",
            [(it[1], it[2], it[3], it[4], it[5], it[6]) for it in selected],
        )
        cur.execute("CREATE INDEX idx_puzzles_rating_mask ON puzzles(rating, theme_mask)")
        conn.commit()
        cur.execute("VACUUM")
        cur.execute("ANALYZE")
        conn.commit()
        conn.close()

        raw_mb = os.path.getsize(db_path) / (1024 * 1024)
        with open(db_path, "rb") as f_in, gzip.open(OUT_GZ, "wb", compresslevel=9) as f_out:
            shutil.copyfileobj(f_in, f_out)
        gz_mb = os.path.getsize(OUT_GZ) / (1024 * 1024)
        print(f"Wrote {len(selected):,} puzzles: raw={raw_mb:.2f} MB, gzip={gz_mb:.2f} MB -> {OUT_GZ}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
