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
# The clean register (recipes/FORMAT.md "Chat"): calm tags only, by turns; a time or a timer is said warmly.
TAGS = ["[warmly]", "[low voice]"]


def key(text: str) -> str:          # SpokenCatalog.key
    return hashlib.sha1(re.sub(r"\s+", " ", text).strip().encode("utf-8")).hexdigest()[:16]


lines = json.loads(LINES.read_text(encoding="utf-8"))
voiced = {p.stem.split("_")[0] for p in COURSE.glob("*.ogg")}
known = {}
for f in [COACH, *sorted(RECIPES.glob("*/coach.json")), *sorted(Path(p) for p in glob.glob(str(ROWS / "coach_*.json")))]:
    for r in json.loads(Path(f).read_text(encoding="utf-8")):
        if isinstance(r, dict) and "key" in r and "coach" in r and r["key"] == key(r.get("orig", "")):
            known.setdefault(r["key"], r["coach"])

gap, by_kind, turn = [], Counter(), 0
for l in lines:
    assert l["key"] == key(l["text"]), l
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

GAP.write_text(json.dumps(gap, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
rows = json.loads(COACH.read_text(encoding="utf-8"))
have = {r["key"] for r in rows}
added = [r for r in gap if r["key"] not in have]
COACH.write_text(json.dumps(rows + added, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")

print(f"{len(lines)} cooking lines, {len(lines) - len(gap)} with Liam's narration, {len(gap)} without -> {GAP.name}"
      f" ({sum(1 for r in gap if r['key'] not in known)} new rows); {len(added)} rows added to coach_cooking.json")
for kind in sorted({k for k, _ in by_kind}):
    print(f"  {kind:9} voiced {by_kind[(kind, True)]:5}  missing {by_kind[(kind, False)]:5}")
