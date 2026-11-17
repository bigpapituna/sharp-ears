"""2.27.2: the cooking lines Liam has not recorded yet, as rows his render takes (Roy: "make sure that Liam's voice is the only one
playing"; with the coach on, a cooking lesson says only his recorded lines and shows the rest).

Reads the export of every cooking line (CookingVoiceTest.exportTheLines: the fixed lines, the bundled recipes', the library's and
a Trending week's, each [{key, text, kind, recipe}]; cook-talk: a recipe's tips and questions include its talk file's,
assets/cooking/talk/<id>.json or the talk.json beside a COOK_RECIPES folder's recipe.json, as kinds chat and ask), Liam's
course folder (app/src/afterdark/assets/coach/male_us/course) and the coach rows already written (coach_cooking.json, each
library recipe's coach.json, C:/dev/tools/elevenlabs/course/coach_*.json), whose "coach" text is kept for a line that has one. Writes:
  scripts/liam_cooking_gap.json   {key, orig, coach} rows of every line with no recording, the render's COACH_JSON input
                                  (a line with no row yet gets one: a delivery tag and its words as they are, the clean register)
  app/src/main/assets/cooking/coach_cooking.json   the same rows appended (a key already there is kept), so CoachRulesTest
                                  takes their recordings once they land
cook-play: the session's play lines (kind "play": the wait moments, rescue fixes, taste answers, yes chef praise; CookLines.play)
take their coach text from app/src/afterdark/coach/coach_play.json ([{for, orig, coach}], the key worked out from orig). A yes
chef line with a woman's and a man's take is two gap rows, {..., "for": "w", "file": "<key>_w"} and the same for "m" (the course's
<key>_w.ogg / <key>_m.ogg, CoachGate.narrationOf); a line counts as voiced only when each of its takes is recorded. Play rows are
never appended to coach_cooking.json: that file is in src/main, and the takes stay behind the afterdark wall.
2.30.0: the kitchen's voice notes (cook-notes: app/src/afterdark/assets/coach/cook_notes.json, their takes in
scripts/liam_cook_notes.json [{key, for, orig, coach}]) are listed too, as kind "note", in the same row shape: an "any" note is
{key, orig, coach}, a woman's or a man's {..., "for", "file": "<key>_w|_m"}. Like the play rows, never appended to
coach_cooking.json (AfterdarkWallTest: no cook-note caption in src/main).
and prints the counts by kind. Nothing else is changed. Re-run after a render lands: the list shrinks to what is still missing.

    $env:JAVA_HOME="C:\\Program Files\\Android\\Android Studio\\jbr"
    $env:COOK_LINES_OUT="$env:TEMP\\cook_lines.json"
    $env:COOK_RECIPES="C:\\Users\\roy_y\\OneDrive\\Desktop\\Claude Code\\recipes;C:\\Users\\roy_y\\OneDrive\\Desktop\\Claude Code\\trending\\2026-W45"
    .\\gradlew.bat :app:testDebugUnitTest --tests "*CookingVoiceTest*" --rerun
    python scripts/cooking_gap.py "$env:TEMP\\cook_lines.json"
"""
import glob
import hashlib
import json
import re
import sys
from collections import Counter
from pathlib import Path

LINES = Path(sys.argv[1])
RECIPES = Path(sys.argv[2] if len(sys.argv) > 2 else r"C:\Users\roy_y\OneDrive\Desktop\Claude Code\recipes")
ROWS = Path(sys.argv[3] if len(sys.argv) > 3 else r"C:\dev\tools\elevenlabs\course")
APP = Path(__file__).resolve().parent.parent / "app" / "src"
COACH = APP / "main" / "assets" / "cooking" / "coach_cooking.json"
COURSE = APP / "afterdark" / "assets" / "coach" / "male_us" / "course"
GAP = Path(__file__).resolve().parent / "liam_cooking_gap.json"
PLAY = APP / "afterdark" / "coach" / "coach_play.json"
NOTES = Path(__file__).resolve().parent / "liam_cook_notes.json"
# The clean register (recipes/FORMAT.md "Chat"): calm tags only, by turns; a time or a timer is said warmly.
TAGS = ["[warmly]", "[low voice]"]


def key(text: str) -> str:          # SpokenCatalog.key
    return hashlib.sha1(re.sub(r"\s+", " ", text).strip().encode("utf-8")).hexdigest()[:16]


lines = json.loads(LINES.read_text(encoding="utf-8"))
stems = {p.stem for p in COURSE.glob("*.ogg")}
voiced = {s.split("_")[0] for s in stems}
# cook-play: the play lines' takes by key, {"any" | "w" | "m": coach text}.
play = {}
for r in json.loads(PLAY.read_text(encoding="utf-8")) if PLAY.exists() else []:
    play.setdefault(key(r["orig"]), {})[r["for"]] = r["coach"]
known = {}
for f in [COACH, *sorted(RECIPES.glob("*/coach.json")), *sorted(Path(p) for p in glob.glob(str(ROWS / "coach_*.json")))]:
    for r in json.loads(Path(f).read_text(encoding="utf-8")):
        if isinstance(r, dict) and "key" in r and "coach" in r and r["key"] == key(r.get("orig", "")):
            known.setdefault(r["key"], r["coach"])

gap, by_kind, turn = [], Counter(), 0
for l in lines:
    assert l["key"] == key(l["text"]), l
    takes = play.get(l["key"])
    if takes:
        files = {who: l["key"] if who == "any" else f"{l['key']}_{who}" for who in takes}
        missing = [who for who, f in files.items() if f not in stems]
        by_kind[(l["kind"], not missing)] += 1
        for who in sorted(missing):
            row = {"key": l["key"], "orig": l["text"], "coach": takes[who]}
            if who != "any":
                row.update({"for": who, "file": files[who]})
            gap.append(row)
        continue
    have = l["key"] in voiced
    by_kind[(l["kind"], have)] += 1
    if have:
        continue
    coach = known.get(l["key"])
    if coach is None:
        tag = "[warmly]" if l["kind"] in ("timer", "how long") else TAGS[turn % len(TAGS)]
        turn += 1
        coach = f"{tag} {l['text']}"
    gap.append({"key": l["key"], "orig": l["text"], "coach": coach})

# 2.30.0: the voice notes, by their takes (a note counts as voiced when each of its takes is recorded).
notes = {}
for r in json.loads(NOTES.read_text(encoding="utf-8")) if NOTES.exists() else []:
    assert r["coach"].endswith(r["orig"]) and r["coach"].startswith("["), r
    notes.setdefault(r["key"], []).append(r)
for k, takes in notes.items():
    missing = [r for r in takes if (k if r["for"] == "any" else f"{k}_{r['for']}") not in stems]
    by_kind[("note", not missing)] += 1
    for r in sorted(missing, key=lambda r: r["for"]):
        row = {"key": k, "orig": r["orig"], "coach": r["coach"]}
        if r["for"] != "any":
            row.update({"for": r["for"], "file": f"{k}_{r['for']}"})
        gap.append(row)

GAP.write_text(json.dumps(gap, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
rows = json.loads(COACH.read_text(encoding="utf-8"))
have = {r["key"] for r in rows}
added = [r for r in gap if r["key"] not in have and r["key"] not in play and r["key"] not in notes]
COACH.write_text(json.dumps(rows + added, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")

gap_lines = len({r["key"] for r in gap})
lines = lines + [{"key": k} for k in notes]
print(f"{len(lines)} cooking lines and voice notes, {len(lines) - gap_lines} with Liam's narration, {gap_lines} without ({len(gap)} takes) -> {GAP.name}"
      f" ({sum(1 for r in gap if r['key'] not in known)} new rows); {len(added)} rows added to coach_cooking.json")
for kind in sorted({k for k, _ in by_kind}):
    print(f"  {kind:9} voiced {by_kind[(kind, True)]:5}  missing {by_kind[(kind, False)]:5}")
