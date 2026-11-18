"""cook-audio (2.33.0): Liam's recordings of the recipes' own lines live on the media host, not in the APK. The app fetches a
recipe's takes as it is opened (src/afterdark CookAudio.kt); everything else of his (the other subjects, the session's fixed
lines, the pace bags, play and wait moments, the voice notes) stays bundled in app/src/afterdark/assets/coach/<voice>/course.

In the repo (never packaged: app/build.gradle.kts takes src/afterdark/assets only):
  hosted/coach/<voice>/course/<key>[_s|_h|_w|_m].ogg   the recipe lines' takes, named as the bundled course names them
  hosted/coach/<voice>/audio.json                      the manifest as staged (CookAudioTest reads it)

Staged under <out> (default D:\\ai\\sharp-ears-media) at exactly the media host's paths (upload as it is, then the manifest):
  coach/<voice>/audio.json      {"version": "<8 hex>", "path": "coach/<voice>/course/", "files": {"<stem>": [bytes, "<h>"]}}
                                <stem> = <key>[_s|_h|_w|_m], <h> = the first 8 hex of the file's sha1; the version is a hash of
                                "files", so it changes only when a file does
  coach/<voice>/course/<stem>.<h>.ogg
                                each take under its content hash: a re-recorded take is a new path, so phones fetch it again
                                and no cache in between serves the old one
A staged take no longer in the manifest is deleted from <out> (keep the old ones on the host: nothing points at them, harmless).
The app works out which lines a recipe says itself (CookLines.of, the same list exportTheLines writes), so the manifest needs
no recipe list: each phone fetches, for the recipe open, the one take of each line it would play at its Heat and for its player
(CoachGate.narrationOf over the manifest's names). Idempotent; reads and copies only, never uploads.

    python scripts/stage_coach_audio.py [out]
    python scripts/stage_coach_audio.py --sort <export.json> [out]

--sort <export>: first moves (git mv, history kept) every bundled course file whose key is a recipe's own line, kind step,
chat, ask or needs with a recipe in CookingVoiceTest.exportTheLines' export (COOK_LINES_OUT, COOK_RECIPES as cooking_gap.py
says), into hosted/. A line the session says whatever the recipe (CookLines.fixed: timers, pace, play, how long), a lesson line,
a voice note and every other subject's line stay bundled. Run it after copying new recordings into the bundled course folder.
"""
import hashlib
import json
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BUNDLED = ROOT / "app" / "src" / "afterdark" / "assets" / "coach"
HOSTED = ROOT / "hosted" / "coach"
VOICES = ["male_us"]                     # only Liam has the kitchen recorded
RECIPE_KINDS = {"step", "chat", "ask", "needs"}

args = sys.argv[1:]
export = None
if args[:1] == ["--sort"]:
    export, args = Path(args[1]), args[2:]
OUT = Path(args[0] if args else r"D:\ai\sharp-ears-media")


def sha8(p: Path) -> str:
    return hashlib.sha1(p.read_bytes()).hexdigest()[:8]


def sort(voice: str, lines: list):
    """Moves the recipe lines' takes from the bundled course folder to hosted/ (git mv in batches; a plain move outside git)."""
    recipe = {l["key"] for l in lines if l["kind"] in RECIPE_KINDS and l["recipe"]}
    src, dst = BUNDLED / voice / "course", HOSTED / voice / "course"
    dst.mkdir(parents=True, exist_ok=True)
    move = sorted(p for p in src.glob("*.ogg") if p.stem.split("_")[0] in recipe)
    clash = [p.name for p in move if (dst / p.name).exists()]
    if clash:
        sys.exit(f"{voice}: {len(clash)} files are in both folders, e.g. {clash[:3]}: keep one")
    tracked = subprocess.run(["git", "ls-files", "--error-unmatch", str(move[0])], cwd=ROOT, capture_output=True).returncode == 0 if move else False
    for i in range(0, len(move), 400):
        batch = move[i:i + 400]
        if tracked:
            subprocess.run(["git", "mv", *[str(p.relative_to(ROOT)) for p in batch], str(dst.relative_to(ROOT))], cwd=ROOT, check=True)
        else:
            for p in batch:
                shutil.move(str(p), str(dst / p.name))
    print(f"{voice}: {len(move)} recipe-line files moved to {dst.relative_to(ROOT)} ({sum((dst / p.name).stat().st_size for p in move) / 1e6:.1f} MB)")


def stage(voice: str):
    course = HOSTED / voice / "course"
    files = sorted(course.glob("*.ogg"))
    entries = {p.stem: [p.stat().st_size, sha8(p)] for p in files}
    version = hashlib.sha1(json.dumps(entries, sort_keys=True).encode("utf-8")).hexdigest()[:8]
    manifest = json.dumps({"version": version, "path": f"coach/{voice}/course/", "files": entries}, separators=(",", ":"), sort_keys=True) + "\n"
    out = OUT / "coach" / voice / "course"
    out.mkdir(parents=True, exist_ok=True)
    want = {f"{stem}.{h}.ogg": course / f"{stem}.ogg" for stem, (_, h) in entries.items()}
    copied = 0
    for name, src in want.items():
        dst = out / name
        if not dst.is_file() or dst.stat().st_size != src.stat().st_size:
            shutil.copy2(src, dst)
            copied += 1
    removed = 0
    for p in out.iterdir():
        if p.is_file() and p.name not in want:
            p.unlink()
            removed += 1
    for target in (OUT / "coach" / voice / "audio.json", HOSTED / voice / "audio.json"):
        if not target.is_file() or target.read_text(encoding="utf-8") != manifest:
            target.write_text(manifest, encoding="utf-8", newline="\n")
    size = sum(e[0] for e in entries.values())
    bundled = list((BUNDLED / voice / "course").glob("*.ogg"))
    print(f"{voice}: manifest {version}, {len(entries)} takes, {size / 1e6:.1f} MB staged in {out} ({copied} copied, {removed} removed);"
          f" bundled course left in the APK: {len(bundled)} files, {sum(p.stat().st_size for p in bundled) / 1e6:.1f} MB")


if export:
    lines = json.loads(export.read_text(encoding="utf-8"))
    for v in VOICES:
        sort(v, lines)
for v in VOICES:
    if (HOSTED / v / "course").is_dir():
        stage(v)
