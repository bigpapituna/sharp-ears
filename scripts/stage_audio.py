"""2.33.0 (hosted narration): the recorded narration lives on the media host, not in the APK; the app fetches a lesson's, a
recipe's or a pack's lines as they are needed (app/src/main audio/Narration.kt, engine/voice/HostedAudio.kt). This is the shared
staging logic; scripts/stage_voice_audio.py (the plain narrator, assets/voice) and scripts/stage_coach_audio.py (the coach's
course, src/afterdark) run it for their folder.

A folder in the repo has two halves: the bundled one (packaged, the starter set) and hosted/<folder> (never packaged). On the
host (and staged under <out>, default D:\\ai\\sharp-ears-media, at exactly the host's paths):
  <folder>audio.json   {"version": "<8 hex>", "path": "<folder>", "files": {"<stem>": [bytes, "<h>"]}, "packs": {"<name>": [key]}}
                       <stem> = <key>[_s|_h|_w|_m], <h> = the first 8 hex of the file's sha1; the version is a hash of the rest
  <folder><stem>.<h>.ogg   each take under its content hash (a re-recorded take is a new path, fetched again)
The manifest is also written to hosted/<folder>audio.json (the tests read it). Idempotent; reads and copies only, never uploads.

--sort <export>: first moves (git mv, history kept) each take to the half its line belongs in, by the export of
SpokenGroupsTest.exportTheGroups (SPOKEN_GROUPS_OUT, COOK_RECIPES as cooking_gap.py says): a line of the starter set stays
bundled; every other line is hosted, a lesson's or a recipe's own with its lesson or recipe (the app works them out), a shared
one in a pack: "kitchen" (CookLines.fixed, the kitchen's voice notes), "kid" (SpokenCatalog.kidLines), "games" (the games' and
ear training's), "common" (the rest: the feedback, the cheers, the lesson voice notes). A line the export does not know stays
bundled. Without --sort the packs are the repo manifest's, kept for the takes still hosted.
"""
import hashlib
import json
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOSTED = ROOT / "hosted"
UNITS = ("lesson", "theory", "recipe")


def sha8(p: Path) -> str:
    return hashlib.sha1(p.read_bytes()).hexdigest()[:8]


def classify(export: Path, notes=(), cook_notes=()) -> dict:
    """Each exported line's place: "starter", "unit" (a lesson's or a recipe's own) or "pack:<name>"."""
    out = {}
    for r in json.loads(export.read_text(encoding="utf-8")):
        k, gs = r["key"], set(r["groups"])
        if "starter" in gs: c = "starter"
        elif k in cook_notes or "cook" in gs: c = "pack:kitchen"
        elif "kid" in gs: c = "pack:kid"
        elif "games" in gs: c = "pack:games"
        elif any(g.split(":")[0] in UNITS for g in gs): c = "unit"
        else: c = "pack:common"
        out[k] = c
    for k in notes:
        out.setdefault(k, "pack:common")
        if out[k] == "unit": out[k] = "pack:common"
    for k in cook_notes:
        out[k] = "pack:kitchen"
    return out


def move(files, dst: Path):
    dst.mkdir(parents=True, exist_ok=True)
    files = sorted(files)
    clash = [p.name for p in files if (dst / p.name).exists()]
    if clash:
        sys.exit(f"{len(clash)} files are in both halves, e.g. {clash[:3]}: keep one")
    for i in range(0, len(files), 400):
        batch = files[i:i + 400]
        tracked = subprocess.run(["git", "ls-files", "--error-unmatch", str(batch[0])], cwd=ROOT, capture_output=True).returncode == 0
        if tracked:
            subprocess.run(["git", "mv", *[str(p.relative_to(ROOT)) for p in batch], str(dst.relative_to(ROOT))], cwd=ROOT, check=True)
        else:
            for p in batch:
                shutil.move(str(p), str(dst / p.name))


def sort(bundled: Path, hosted: Path, places: dict) -> dict:
    """Moves each take to its half; returns the packs {name: [key]} of the hosted takes."""
    key = lambda p: p.stem.split("_")[0]
    out = [p for p in bundled.glob("*.ogg") if places.get(key(p), "starter") != "starter"]
    back = [p for p in hosted.glob("*.ogg") if places.get(key(p), "starter") == "starter"] if hosted.is_dir() else []
    if out: move(out, hosted)
    if back: move(back, bundled)
    print(f"{bundled.relative_to(ROOT)}: {len(out)} takes hosted, {len(back)} back in the APK")
    packs = {}
    for p in hosted.glob("*.ogg"):
        c = places.get(key(p), "")
        if c.startswith("pack:"):
            packs.setdefault(c[5:], set()).add(key(p))
    return {n: sorted(v) for n, v in sorted(packs.items())}


def stage(bundled: Path, hosted: Path, folder: str, out: Path, packs: dict | None):
    files = sorted(hosted.glob("*.ogg"))
    entries = {p.stem: [p.stat().st_size, sha8(p)] for p in files}
    repo_manifest = hosted / "audio.json"
    if packs is None:
        old = json.loads(repo_manifest.read_text(encoding="utf-8")).get("packs", {}) if repo_manifest.is_file() else {}
        keys = {s.split("_")[0] for s in entries}
        packs = {n: [k for k in v if k in keys] for n, v in old.items()}
    body = {"files": entries, "packs": packs}
    version = hashlib.sha1(json.dumps(body, sort_keys=True).encode("utf-8")).hexdigest()[:8]
    manifest = json.dumps({"version": version, "path": folder, **body}, separators=(",", ":"), sort_keys=True) + "\n"
    dst = out / folder
    dst.mkdir(parents=True, exist_ok=True)
    want = {f"{stem}.{h}.ogg": hosted / f"{stem}.ogg" for stem, (_, h) in entries.items()}
    copied = removed = 0
    for name, src in want.items():
        d = dst / name
        if not d.is_file() or d.stat().st_size != src.stat().st_size:
            shutil.copy2(src, d)
            copied += 1
    for p in dst.iterdir():
        if p.is_file() and p.suffix == ".ogg" and p.name not in want:
            p.unlink()
            removed += 1
    for target in (dst / "audio.json", repo_manifest):
        if not target.is_file() or target.read_text(encoding="utf-8") != manifest:
            target.write_text(manifest, encoding="utf-8", newline="\n")
    size = sum(e[0] for e in entries.values())
    left = list(bundled.glob("*.ogg"))
    print(f"{folder}: manifest {version}, {len(entries)} takes, {size / 1e6:.1f} MB staged ({copied} copied, {removed} removed);"
          f" packs " + ", ".join(f"{n} {len(v)}" for n, v in packs.items()) +
          f"; bundled in the APK: {len(left)} files, {sum(p.stat().st_size for p in left) / 1e6:.1f} MB")


def main(bundled: Path, hosted: Path, folder: str, notes=(), cook_notes=()):
    args = sys.argv[1:]
    export = None
    if args[:1] == ["--sort"]:
        export, args = Path(args[1]), args[2:]
    out = Path(args[0] if args else r"D:\ai\sharp-ears-media")
    packs = sort(bundled, hosted, classify(export, notes, cook_notes)) if export else None
    stage(bundled, hosted, folder, out, packs)
