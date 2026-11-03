"""Pick the chess course's puzzles from the Lichess puzzle database (CC0) into app/src/main/assets/chess/puzzles.json.

    python -m venv C:/dev/tools/lichess/venv && C:/dev/tools/lichess/venv/Scripts/pip install zstandard
    C:/dev/tools/lichess/venv/Scripts/python.exe scripts/pick_puzzles.py

The database is large (~250 MB compressed, millions of rows), so it is streamed: the compressed bytes are kept as they arrive
in C:/dev/tools/lichess/lichess_db_puzzle.csv.zst (outside the repo; a rerun reads that copy first), decompressed on the fly
with zstandard, and reading stops once every theme has PER_THEME puzzles spread evenly over the rating bands. Rows are in
puzzle-id order, which is random with respect to rating and theme, so the first few hundred thousand are a fair sample.

Each puzzle is used for one theme only (the first of ours it carries, rarest themes first) but keeps all its Lichess themes,
so the app's picker by theme sees it under each. Moves are UCI, the first being the opponent's move that sets the puzzle.
"""
import csv
import io
import json
import os
import sys
import urllib.request

import zstandard

URL = "https://database.lichess.org/lichess_db_puzzle.csv.zst"
CACHE = r"C:\dev\tools\lichess\lichess_db_puzzle.csv.zst"
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "chess", "puzzles.json")

# The themes the lessons name (docs/PACKS-PLAN.md, Chess), rarest first so a puzzle tagged fork and mateIn2 fills fork.
THEMES = ["skewer", "discoveredAttack", "backRankMate", "pin", "fork", "hangingPiece", "opening", "endgame", "mateIn2", "mateIn1"]
PER_THEME = 60                       # 10 themes x 60 = the plan's "about 600"
BANDS = [(400, 599), (600, 799), (800, 999), (1000, 1199), (1200, 1400)]
PER_BAND = PER_THEME // len(BANDS)
MAX_PLIES = 8                        # the setting move plus at most four of the player's and three replies
MAX_ROWS = 3_000_000                 # give up filling a thin band after this many rows; the theme is topped up from its others


def band_of(rating):
    for i, (lo, hi) in enumerate(BANDS):
        if lo <= rating <= hi:
            return i
    return None


def rows():
    """The CSV's rows, from the cached download first, then from the network (appending to the cache)."""
    have = os.path.getsize(CACHE) if os.path.exists(CACHE) else 0
    if have:
        print(f"reading the cached {have / 1e6:.0f} MB first", file=sys.stderr)
    cached = open(CACHE, "rb") if have else None

    class Tee(io.RawIOBase):
        """The cached bytes, then the network's, which are appended to the cache as they come."""
        def __init__(self):
            self.net = None
            self.sink = None

        def readable(self):
            return True

        def readinto(self, b):
            if cached is not None and not cached.closed:
                n = cached.readinto(b)
                if n:
                    return n
                cached.close()
            if self.net is None:
                r = urllib.request.Request(URL, headers={"User-Agent": "sharp-ears pick_puzzles.py", "Range": f"bytes={have}-"})
                self.net = urllib.request.urlopen(r, timeout=60)
                if have and self.net.status != 206:
                    raise SystemExit("the server ignored the range request; delete the cache and run again")
                self.sink = open(CACHE, "ab")
            data = self.net.read(len(b))
            if not data:
                return 0
            self.sink.write(data)
            b[:len(data)] = data
            return len(data)

        def close(self):
            if self.sink:
                self.sink.close()
            if self.net:
                self.net.close()
            super().close()

    tee = Tee()
    reader = zstandard.ZstdDecompressor().stream_reader(io.BufferedReader(tee, 1 << 16))
    text = io.TextIOWrapper(reader, encoding="utf-8", newline="")
    try:
        yield from csv.DictReader(text)
    finally:
        text.close()
        tee.close()


def main():
    slots = {t: [[] for _ in BANDS] for t in THEMES}
    spare = {t: [] for t in THEMES}          # good puzzles beyond a full band, to top up a theme whose band stays thin
    used = set()
    n = 0
    for row in rows():
        n += 1
        if n % 200_000 == 0:
            filled = sum(min(len(b), PER_BAND) for t in THEMES for b in slots[t])
            print(f"{n} rows, {filled}/{PER_THEME * len(THEMES)} slots", file=sys.stderr)
        if n > MAX_ROWS:
            break
        rating = int(row["Rating"])
        band = band_of(rating)
        if band is None:
            continue
        moves = row["Moves"].split()
        if len(moves) < 2 or len(moves) > MAX_PLIES:
            continue
        # Well-tried, well-liked, settled ratings only.
        if int(row["NbPlays"]) < 200 or int(row["Popularity"]) < 80 or int(row["RatingDeviation"]) > 90:
            continue
        themes = row["Themes"].split()
        puzzle = {"id": row["PuzzleId"], "fen": row["FEN"], "moves": moves, "rating": rating, "themes": themes}
        for t in THEMES:
            if t not in themes or row["PuzzleId"] in used:
                continue
            if len(slots[t][band]) < PER_BAND:
                slots[t][band].append(puzzle)
                used.add(row["PuzzleId"])
            elif len(spare[t]) < PER_THEME:
                spare[t].append(puzzle)
            break
        if all(len(b) >= PER_BAND for t in THEMES for b in slots[t]):
            break
    picked = []
    for t in THEMES:
        mine = [p for b in slots[t] for p in b]
        for p in spare[t]:
            if len(mine) >= PER_THEME:
                break
            if p["id"] not in used:
                mine.append(p)
                used.add(p["id"])
        bands = [len(b) for b in slots[t]]
        print(f"{t}: {len(mine)} (bands {bands})", file=sys.stderr)
        picked += mine
    picked.sort(key=lambda p: (p["rating"], p["id"]))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("[\n" + ",\n".join(json.dumps(p, separators=(",", ":")) for p in picked) + "\n]\n")
    print(f"{len(picked)} puzzles from {n} rows -> {os.path.normpath(OUT)}", file=sys.stderr)


if __name__ == "__main__":
    main()
