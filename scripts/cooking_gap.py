"""2.27.2: the cooking lines Liam has not recorded yet, as rows his render takes (Roy: "make sure that Liam's voice is the only one
playing"; with the coach on, a cooking lesson says only his recorded lines and shows the rest).

Reads the export of every cooking line (CookingVoiceTest.exportTheLines: the fixed lines, the bundled recipes', the library's and
a Trending week's, each [{key, text, kind, recipe}]; cook-talk: a recipe's tips and questions include its talk file's,
assets/cooking/talk/<id>.json or the talk.json beside a COOK_RECIPES folder's recipe.json, as kinds chat and ask), Liam's
course folders (app/src/afterdark/assets/coach/male_us/course, and since 2.33.0 hosted/coach/male_us/course, the recipe
lines' takes the app downloads) and the coach rows already written (coach_cooking.json, each
library recipe's coach.json, C:/dev/tools/elevenlabs/course/coach_*.json), whose "coach" text is kept for a line that has one. Writes:
  scripts/liam_cooking_gap.json   {key, orig, coach} rows of every line with no recording, the render's COACH_JSON input
                                  (a line with no row yet gets one: a delivery tag and its words as they are, the clean register)
  app/src/afterdark/coach/coach_cooking.json   the same rows appended (a key already there is kept), so CoachRulesTest
                                  takes their recordings once they land
cook-play: the session's play lines (kind "play": the wait moments, rescue fixes, taste answers, yes chef praise; CookLines.play)
take their coach text from app/src/afterdark/coach/coach_play.json ([{for, orig, coach}], the key worked out from orig). A yes
chef line with a woman's and a man's take is two gap rows, {..., "for": "w", "file": "<key>_w"} and the same for "m" (the course's
<key>_w.ogg / <key>_m.ogg, CoachGate.narrationOf); a line counts as voiced only when each of its takes is recorded. Play rows are
never appended to coach_cooking.json (cook-hello: it is in src/afterdark/coach now, out of every APK; the play rows keep their own file).
2.30.0: the kitchen's voice notes (cook-notes: app/src/afterdark/assets/coach/cook_notes.json, their takes in
scripts/liam_cook_notes.json [{key, for, orig, coach}]) are listed too, as kind "note", in the same row shape: an "any" note is
{key, orig, coach}, a woman's or a man's {..., "for", "file": "<key>_w|_m"}. Like the play rows, never appended to
coach_cooking.json (AfterdarkWallTest: no cook-note caption in src/main).
heat-dial: the Heat setting (Sweet / Flirty / Spicy) plays a fixed line's sweet take <key>_s.ogg at Sweet and its spicy take
<key>_h.ogg at Spicy when Liam has them (CoachGate.narrationOf). So the list also carries, as {key, orig, coach, file}:
  an _s row for every fixed line (every kind but "bag", "play" and "note", whose lines the dial picks from a bag) whose coach
  text is more than one tag and the plain words, coach = "[warmly] " + the plain words; the export's kind "course" brings
  every other subject's grown-up lines (their coach text: the recorded scripts, RECORDED below, else the coach rows);
  an _h row for every row of app/src/afterdark/coach/coach_spicy.json ([{orig, coach}], the writer's spicy takes).
Neither is appended to coach_cooking.json. A take already recorded is not listed.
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
# cook-hello: out of the APK (nothing in the app reads it; it is the recording scripts' input and the tests').
COACH = APP / "afterdark" / "coach" / "coach_cooking.json"
COURSE = APP / "afterdark" / "assets" / "coach" / "male_us" / "course"
# cook-audio (2.33.0): the recipes' own lines are recorded here, out of the APK (scripts/stage_coach_audio.py stages them).
HOSTED = APP.parent.parent / "hosted" / "coach" / "male_us" / "course"
GAP = Path(__file__).resolve().parent / "liam_cooking_gap.json"
PLAY = APP / "afterdark" / "coach" / "coach_play.json"
NOTES = Path(__file__).resolve().parent / "liam_cook_notes.json"
SPICY = APP / "afterdark" / "coach" / "coach_spicy.json"
# heat-dial: what Liam's course clips say (read only, outside the repo; skipped when absent): the ElevenLabs originals'
# index ([{key, orig, coach, for, file}]) and the 2.29 Qwen3 render list ([{file, sub, coach}], every other clip).
RECORDED = [Path(r"C:\Users\roy_y\OneDrive\Desktop\Claude Code\tts-bakeoff\elevenlabs\course_male_us\index.json"),
            Path(r"D:\tts-liam\qwen_full\lines.json")]
# The kinds whose lines a bag draws (the dial picks among them), so they have no sweet or spicy take.
# cook-variety: "opener", a dish's own openers (assets/cooking/openers/openers.json, CookOpeners), drawn from the dish's bag.
BAGS = {"bag", "play", "note", "opener"}
TAG = re.compile(r"^\[(warmly|low voice|seductive|chuckles softly)\] ")
# The clean register (recipes/FORMAT.md "Chat"): calm tags only, by turns; a time or a timer is said warmly.
TAGS = ["[warmly]", "[low voice]"]


def key(text: str) -> str:          # SpokenCatalog.key
    return hashlib.sha1(re.sub(r"\s+", " ", text).strip().encode("utf-8")).hexdigest()[:16]


lines = json.loads(LINES.read_text(encoding="utf-8"))
stems = {p.stem for d in (COURSE, HOSTED) for p in d.glob("*.ogg")}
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

# heat-dial: each clip's recorded words, by file stem (<key>, <key>_w, <key>_m).
said = {}
for f in RECORDED:
    for r in json.loads(f.read_text(encoding="utf-8")) if f.exists() else []:
        stem = Path(r["file"]).stem if "file" in r else r["key"]
        if r.get("coach"):
            said.setdefault(stem, r["coach"])


def plain_take(coach: str, orig: str) -> bool:
    """The take is one tag and the plain words (spacing aside): the line needs no sweet take."""
    m = TAG.match(coach)
    return bool(m) and " ".join(coach[m.end():].split()) == " ".join(orig.split())


gap, by_kind, turn = [], Counter(), 0
sweet, unknown = Counter(), Counter()
for l in lines:
    assert l["key"] == key(l["text"]), l
    takes = play.get(l["key"])
    if l["kind"] not in BAGS:
        # heat-dial: the line's takes as recorded, else as written (the play rows, coach_cooking.json, the course rows).
        texts = [said[s] for s in (l["key"], l["key"] + "_w", l["key"] + "_m") if s in said] or list((takes or {}).values()) \
            or ([known[l["key"]]] if l["key"] in known else [])
        if not texts:
            unknown[l["kind"]] += 1
        elif any(not plain_take(t, l["text"]) for t in texts):
            sweet[l["kind"]] += 1
            if l["key"] + "_s" not in stems:
                gap.append({"key": l["key"], "orig": l["text"], "coach": f"[warmly] {l['text']}", "file": l["key"] + "_s"})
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

# heat-dial: the writer's spicy takes of fixed lines, recorded as <key>_h.
exported = {l["key"]: l["kind"] for l in lines}
hot = 0
for r in json.loads(SPICY.read_text(encoding="utf-8")) if SPICY.exists() else []:
    k = key(r["orig"])
    assert exported.get(k, "bag") not in BAGS, f"coach_spicy.json: not a fixed line of the export: {r['orig']}"
    hot += 1
    if k + "_h" not in stems:
        gap.append({"key": k, "orig": r["orig"], "coach": r["coach"], "file": k + "_h"})

GAP.write_text(json.dumps(gap, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
rows = json.loads(COACH.read_text(encoding="utf-8"))
have = {r["key"] for r in rows}
added = [r for r in gap if r["key"] not in have and r["key"] not in play and r["key"] not in notes and "file" not in r
         and exported.get(r["key"]) != "course"]
COACH.write_text(json.dumps(rows + added, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")

gap_lines = len({r["key"] for r in gap})
lines = lines + [{"key": k} for k in notes]
print(f"{len(lines)} cooking lines and voice notes, {len(lines) - gap_lines} with Liam's narration, {gap_lines} without ({len(gap)} takes) -> {GAP.name}"
      f" ({sum(1 for r in gap if r['key'] not in known)} new rows); {len(added)} rows added to coach_cooking.json")
for kind in sorted({k for k, _ in by_kind}):
    print(f"  {kind:10} voiced {by_kind[(kind, True)]:5}  missing {by_kind[(kind, False)]:5}")
s_rows = sum(1 for r in gap if r.get("file", "").endswith("_s"))
print(f"heat-dial: {sum(sweet.values())} fixed lines want a sweet take ({s_rows} not recorded, listed as _s rows): "
      + ", ".join(f"{k} {n}" for k, n in sorted(sweet.items())))
print(f"  {sum(unknown.values())} fixed lines with no coach text found (no sweet take listed): " + ", ".join(f"{k} {n}" for k, n in sorted(unknown.items())))
print(f"  {hot} spicy takes in {SPICY.name} ({sum(1 for r in gap if r.get('file', '').endswith('_h'))} not recorded, listed as _h rows)")
