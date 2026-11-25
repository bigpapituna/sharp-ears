"""2.26: the recipe library, staged for the media host, and its coach lines in the app.

Reads the recipe folders (<recipes>/<id>/recipe.json, cover.webp, step-<n>.webp, coach.json, talk.json), <recipes>/batches.json (every
batch) and <recipes>/recipes.json (the manifest entries), the approved step clips (<picks>/<id>-<i>.mp4) and Liam's renders
(<voices>/recipes_b<n>/app_opus/<key>.ogg). Nothing it reads is changed.

Writes, under <out> at exactly the media host's paths (upload <out> as it is to BuildConfig.MEDIA_BASE_URL):
  recipes/library.json           {"version", "recipes": [{id, title, photo, json, shelves, category, talk?}]}, batch order; the
                                 version changes with any recipe.json or talk.json, so phones ask the recipes again
                                 (TrendingCache.changed)
  recipes/<id>/recipe.json       the recipe with "clips" {i: recipes/<id>/clip-<i>.mp4} for every step with a pick; a "photos"
                                 value whose file is not made yet points at the latest earlier step photo there, else the cover
  recipes/<id>/talk.json         cook-talk: the recipe's talk file as it is (more tips and questions, engine/cooking/Talk.kt),
                                 checked first like the app reads it; its entry's "talk" names it. A recipe without one, or with
                                 one that does not check (printed, the staged copy removed), has no "talk": recipe.json never
                                 changes for it, since older versions read recipe.json strictly and never ask for talk.json
  recipes/stand-in.webp          2.37.0: the card photo of a recipe whose cover is not made yet (the app's own cooking tile,
                                 res/drawable-nodpi/tile_cooking.webp, as Tonight shows a dish with no photo), and its steps'
                                 photo where they would show the cover. A phone keeps a host photo by its path and never asks
                                 again (Media.kt), so a stand-in never goes up as cover.webp: when the real cover lands, the
                                 entry's "photo" names recipes/<id>/cover.webp, a new path, and phones fetch it
  recipes/<id>/cover.webp, step-<n>.webp (copied), clip-<i>.mp4 (stage_builtin_clips.encode: 960x540 H.264 High, CRF 26
                                 capped near 1.5 Mbps, no audio, +faststart, the first 8 s; 24 fps kept, the 1280x704 source
                                 cropped to 16:9, not stretched; CPU libx264). An output newer than its source is kept.
  cooking/clips.json, cooking/clips/<id>/clip-<i>-<h>.mp4
                                 cook-hosted: the built-in recipes' clips (assets/cooking) from the same picks and the clips
                                 2.29 played (<art>/video), and their map: scripts/stage_builtin_clips.py
  UPLOAD.md                      file count, total size, every path, and per recipe the stand-in photos to re-stage later
and in the app: the library's coach rows appended to app/src/afterdark/coach/coach_cooking.json (a key already there is
kept) and Liam's recordings copied into hosted/coach/male_us/course/<key>.ogg (2.33.0: out of the APK; then run
scripts/stage_coach_audio.py, which stages them; a batch with no render: its lines are shown, not said, with the coach on). Re-run it as photos, clips and renders arrive; it only adds and refreshes.

    python scripts/stage_library.py [recipes] [out] [picks] [voices] [art]
"""
import hashlib
import json
import re
import shutil
import sys
from concurrent.futures import ThreadPoolExecutor
from datetime import date
from pathlib import Path

import stage_builtin_clips as builtin
from stage_builtin_clips import encode, newer

RECIPES = Path(sys.argv[1] if len(sys.argv) > 1 else r"C:\Users\roy_y\OneDrive\Desktop\Claude Code\recipes")
OUT = Path(sys.argv[2] if len(sys.argv) > 2 else r"D:\ai\sharp-ears-media")
PICKS = Path(sys.argv[3] if len(sys.argv) > 3 else r"D:\ai\sharp-ears-steps\picks")
VOICES = Path(sys.argv[4] if len(sys.argv) > 4 else r"D:\tts-voices\liam")
ART = Path(sys.argv[5] if len(sys.argv) > 5 else r"C:\Users\roy_y\OneDrive\Desktop\Claude Code\art")
APP = Path(__file__).resolve().parent.parent / "app" / "src"
# cook-hello: out of the APK (nothing in the app reads it; it is the recording scripts' input and the tests').
COACH = APP / "afterdark" / "coach" / "coach_cooking.json"
# cook-audio (2.33.0): a library step is a recipe's own line, so Liam's take of it is hosted, not bundled
# (scripts/stage_coach_audio.py stages hosted/ for the media host; run it after this).
COURSE = APP.parent.parent / "hosted" / "coach" / "male_us" / "course"
# 2.37.0: the card and step photo of a recipe with no cover yet (see recipes/stand-in.webp above).
STAND_IN, STAND_IN_SRC = "recipes/stand-in.webp", APP / "main" / "res" / "drawable-nodpi" / "tile_cooking.webp"


def key(text: str) -> str:          # SpokenCatalog.key
    return hashlib.sha1(re.sub(r"\s+", " ", text).strip().encode("utf-8")).hexdigest()[:16]


def copy(src: Path, dst: Path):
    dst.parent.mkdir(parents=True, exist_ok=True)
    if not newer(dst, src) or dst.stat().st_size != src.stat().st_size:
        shutil.copy2(src, dst)


def talk_problem(t, steps: int) -> str | None:
    """Why talk.json [t] would not be read by Talks.parse (engine/cooking/Talk.kt) for a recipe of [steps] steps, or None."""
    if not isinstance(t, dict):
        return "expected an object"
    if set(t) - {"steps"}:
        return f"unknown field {sorted(set(t) - {'steps'})[0]}"
    if not isinstance(t.get("steps"), dict):
        return "steps: expected an object"
    for k, v in t["steps"].items():
        if not (k.isdigit() and int(k) < steps):
            return f"steps.{k}: not a step (0 to {steps - 1})"
        if not isinstance(v, dict):
            return f"steps.{k}: expected an object"
        if set(v) - {"chat", "ask"}:
            return f"steps.{k}.{sorted(set(v) - {'chat', 'ask'})[0]}: unknown field"
        for f in ("chat", "ask"):
            lines = v.get(f, [])
            if not isinstance(lines, list):
                return f"steps.{k}.{f}: expected a list"
            for n, line in enumerate(lines):
                if not isinstance(line, str) or not line.strip():
                    return f"steps.{k}.{f}[{n}]: expected text"
    return None


batches = json.loads((RECIPES / "batches.json").read_text(encoding="utf-8"))["batches"]
entries = {e["id"]: e for e in json.loads((RECIPES / "recipes.json").read_text(encoding="utf-8"))["recipes"]}
stand_ins, clip_count, manifest, staged_json, encodes = {}, {}, [], [], []
no_cover = []
talks, talk_skipped = 0, []

for ids in batches:
    for rid in ids:
        src = RECIPES / rid
        r = json.loads((src / "recipe.json").read_text(encoding="utf-8"))
        assert r["id"] == rid and "clips" not in r, rid
        cover = f"recipes/{rid}/cover.webp"
        # 2.37.0: no cover yet: the stand-in shows on the card and wherever a step would show the cover.
        shown = cover if (src / "cover.webp").is_file() else STAND_IN
        if shown != cover:
            no_cover.append(rid)
        photos, last, missing = {}, shown, []
        for i in range(len(r["steps"])):
            want = r["photos"].get(str(i), cover)
            if want == cover and shown != cover:
                missing.append((i, "cover.webp", STAND_IN))
                want = STAND_IN
            elif want != cover and (src / Path(want).name).is_file():
                last = want
            elif want != cover:
                missing.append((i, Path(want).name, last))
                want = last
            photos[str(i)] = want
        clips = {}
        for i in range(len(r["steps"])):
            pick = PICKS / f"{rid}-{i}.mp4"
            if pick.is_file():
                clips[str(i)] = f"recipes/{rid}/clip-{i}.mp4"
                encodes.append((pick, OUT / clips[str(i)]))
        out = {k: v for k, v in r.items() if k != "photos"}
        out["photos"] = photos
        if clips:
            out["clips"] = clips
        text = json.dumps(out, indent=2, ensure_ascii=False) + "\n"
        dst = OUT / "recipes" / rid / "recipe.json"
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.is_file() or dst.read_text(encoding="utf-8") != text:
            dst.write_text(text, encoding="utf-8", newline="\n")
        staged_json.append(text)
        for f in {shown} | set(photos.values()):
            copy(STAND_IN_SRC if f == STAND_IN else src / Path(f).name, OUT / f)
        e = entries[rid]
        assert e["photo"] == cover and e["json"] == f"recipes/{rid}/recipe.json", rid
        item = {k: e[k] for k in ("id", "title", "photo", "json", "shelves", "category")}
        item["photo"] = shown
        # cook-talk: the talk file beside recipe.json, staged as it is when it checks; the manifest entry names it.
        talk_dst = OUT / "recipes" / rid / "talk.json"
        if (src / "talk.json").is_file():
            try:
                talk_text = (src / "talk.json").read_text(encoding="utf-8")
                why = talk_problem(json.loads(talk_text), len(r["steps"]))
            except (ValueError, UnicodeDecodeError) as ex:
                why = f"not JSON ({ex})"
            if why is None:
                if not talk_dst.is_file() or talk_dst.read_text(encoding="utf-8") != talk_text:
                    talk_dst.write_text(talk_text, encoding="utf-8", newline="\n")
                item["talk"] = f"recipes/{rid}/talk.json"
                staged_json.append(talk_text)
                talks += 1
            else:
                talk_skipped.append(f"{rid}: {why}")
        if "talk" not in item and talk_dst.is_file():
            talk_dst.unlink()
        manifest.append(item)
        stand_ins[rid], clip_count[rid] = missing, len(clips)

# cook-hosted: the built-in recipes' clips and their map (scripts/stage_builtin_clips.py), encoded with the library's.
builtin_jobs, builtin_clips, builtin_report = builtin.plan(OUT, PICKS, ART)
encodes += builtin_jobs

# CPU only (libx264), four at a time with four threads each.
with ThreadPoolExecutor(max_workers=4) as pool:
    list(pool.map(lambda j: encode(*j), encodes))
builtin_version = builtin.write_map(OUT, builtin_clips)

# The version is the day plus a hash of everything staged: it changes only when a recipe or the list does.
digest = hashlib.sha1(("".join(staged_json) + json.dumps(manifest)).encode("utf-8")).hexdigest()[:8]
lib = OUT / "recipes" / "library.json"
old = json.loads(lib.read_text(encoding="utf-8")) if lib.is_file() else None
version = old["version"] if old and old["version"].endswith("-" + digest) else date.today().isoformat() + "-" + digest
lib.write_text(json.dumps({"version": version, "recipes": manifest}, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")

# Coach rows (every batch) and Liam's recordings (the batches he has rendered).
rows = json.loads(COACH.read_text(encoding="utf-8"))
have = {r["key"] for r in rows}
added, copied, unvoiced = 0, 0, []
for n, ids in enumerate(batches, 1):
    opus = VOICES / f"recipes_b{n}" / "app_opus"
    for rid in ids:
        for row in json.loads((RECIPES / rid / "coach.json").read_text(encoding="utf-8")):
            assert row["key"] == key(row["orig"]), (rid, row["key"])
            if row["key"] not in have:
                rows.append({"key": row["key"], "orig": row["orig"], "coach": row["coach"]})
                have.add(row["key"])
                added += 1
            ogg = opus / f"{row['key']}.ogg"
            if ogg.is_file():
                if not (COURSE / ogg.name).is_file():
                    shutil.copy2(ogg, COURSE / ogg.name)
                    copied += 1
            elif not (COURSE / ogg.name).is_file():
                unvoiced.append(row["key"])
COACH.write_text(json.dumps(rows, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
unvoiced = sorted(set(unvoiced))

# UPLOAD.md
# cook-audio: coach/ is scripts/stage_coach_audio.py's (thousands of takes), counted on its own line, not listed path by path.
coach = {p for p in (OUT / "coach").rglob("*") if p.is_file()} if (OUT / "coach").is_dir() else set()
files = sorted(p for p in OUT.rglob("*") if p.is_file() and p.name != "UPLOAD.md" and ".part" not in p.name and p not in coach)
total = sum(p.stat().st_size for p in files)
kinds = {}
for p in files:
    kinds[p.suffix] = kinds.get(p.suffix, 0) + 1
lines = [f"# Media host upload: recipe library {version}", "",
         "Upload this folder as it is to the media host's root (BuildConfig.MEDIA_BASE_URL): each file's path here is its path there.",
         "Written by scripts/stage_library.py (Sharp Ears repo, 2.26); re-run it as photos and clips arrive, then upload what changed.", "",
         f"- Files: {len(files)} ({', '.join(f'{v} {k}' for k, v in sorted(kinds.items()))})",
         f"- Total size: {total:,} bytes ({total / 1e6:.1f} MB)",
         f"- Recipes: {len(manifest)} (batches {', '.join(f'{i}: {len(b)}' for i, b in enumerate(batches, 1))})",
         f"- Step clips: {sum(clip_count.values())}; stand-in photo steps: {sum(len(v) for v in stand_ins.values())}"
         f" in {sum(1 for v in stand_ins.values() if v)} recipes; no cover yet (card on {STAND_IN}): {len(no_cover)} recipes",
         f"- Talk files: {talks}" + (f"; skipped (not staged): {'; '.join(talk_skipped)}" if talk_skipped else ""),
         f"- Built-in recipes' clips ({builtin.MAP}, version {builtin_version}): {sum(len(v) for v in builtin_clips.values())}"
         f" steps in {len(builtin_clips)} recipes ({builtin_report['picks']} picks, {builtin_report['old']} that 2.29 played),"
         f" under cooking/clips/<id>/" + (f"; skipped: {'; '.join(builtin_report['skipped'])}" if builtin_report["skipped"] else ""),
         f"- Coach audio (scripts/stage_coach_audio.py: coach/<voice>/audio.json, coach/<voice>/course/<stem>.<hash>.ogg): {len(coach)}"
         f" files, {sum(p.stat().st_size for p in coach) / 1e6:.1f} MB; upload the takes first, then audio.json", "",
         "## Stand-ins to re-stage", "",
         "Each line is a step whose own photo is not made yet: its recipe.json shows another photo there. When the real file lands",
         "in the recipe folder, re-run the script: recipe.json then names the real path (a new path, so phones fetch it), the manifest's",
         "version changes, and the new step photo, recipe.json and recipes/library.json are the files to upload. No clip is a stand-in:",
         "a step without an approved pick has no \"clips\" key and shows its photo. 2.37.0: a recipe with no cover yet shows",
         f"{STAND_IN} (the app's cooking tile) on its card; when cover.webp lands, its entry names recipes/<id>/cover.webp.", ""]
for n, ids in enumerate(batches, 1):
    lines.append(f"### Batch {n}")
    lines.append("")
    for rid in ids:
        miss = stand_ins[rid]
        if not miss and rid not in no_cover:
            lines.append(f"- {rid}: none ({clip_count[rid]} clips)")
            continue
        waits = {}
        for i, f, shown in miss:
            waits.setdefault(f, []).append((i, shown))
        parts = [f"recipes/{rid}/{f} (steps {', '.join(str(i) for i, _ in v)}, showing {Path(v[0][1]).name})" for f, v in waits.items()]
        lines.append(f"- {rid} ({clip_count[rid]} clips): " + ("no cover yet; " if rid in no_cover else "") + "; ".join(parts))
    lines.append("")
lines += ["## Every path", "", "```"] + [p.relative_to(OUT).as_posix() for p in files] + ["```", ""]
(OUT / "UPLOAD.md").write_text("\n".join(lines), encoding="utf-8", newline="\n")

print(f"{len(manifest)} recipes, {sum(clip_count.values())} clips, {sum(len(v) for v in stand_ins.values())} stand-in steps,"
      f" {len(no_cover)} recipes with no cover yet (card on {STAND_IN});"
      f" {len(files)} files, {total / 1e6:.1f} MB in {OUT}; version {version}")
print(builtin.summary(builtin_clips, builtin_report, builtin_version) + "".join(f"\n  skipped {w}" for w in builtin_report["skipped"]))
print(f"talk: {talks} talk files staged, {len(talk_skipped)} skipped" + "".join(f"\n  skipped {t}" for t in talk_skipped))
print(f"coach: {added} rows added ({len(rows)} in all), {copied} recordings copied, {len(unvoiced)} lines with no recording")
