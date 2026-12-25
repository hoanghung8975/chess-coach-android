#!/usr/bin/env python3
"""
Fetches CC0 Lichess chess-openings TSV files (a..e) and writes app/src/main/assets/eco_openings.json.
"""
import csv
import io
import json
import os
import urllib.request

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
ROOT_DIR = os.path.dirname(SCRIPT_DIR)
OUT_JSON = os.path.join(ROOT_DIR, "app", "src", "main", "assets", "eco_openings.json")
BASE = "https://raw.githubusercontent.com/lichess-org/chess-openings/master"


def main() -> int:
    entries = []
    seen = set()
    for letter in ("a", "b", "c", "d", "e"):
        url = f"{BASE}/{letter}.tsv"
        print(f"Fetching {url} ...")
        data = urllib.request.urlopen(url, timeout=20).read().decode("utf-8")
        reader = csv.DictReader(io.StringIO(data), delimiter="\t")
        for row in reader:
            eco = (row.get("eco") or "").strip()
            name = (row.get("name") or "").strip()
            pgn = (row.get("pgn") or "").strip()
            if not eco or not name or not pgn:
                continue
            key = (eco, name, pgn)
            if key in seen:
                continue
            seen.add(key)
            entries.append({"eco": eco, "name": name, "pgn": pgn})

    os.makedirs(os.path.dirname(OUT_JSON), exist_ok=True)
    with open(OUT_JSON, "w", encoding="utf-8") as f:
        json.dump(entries, f, ensure_ascii=False, separators=(",", ":"))
    size_kb = os.path.getsize(OUT_JSON) / 1024
    print(f"Wrote {len(entries):,} ECO openings ({size_kb:.1f} KB) -> {OUT_JSON}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
