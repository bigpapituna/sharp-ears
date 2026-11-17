"""cook-hosted: the built-in recipes' step clips, staged for the media host with their map (none ship in the APK).

stage_library.py runs this; on its own it stages the clips and the map but not UPLOAD.md:

    python scripts/stage_builtin_clips.py [out] [picks] [art]

The built-in recipes are app/src/main/assets/cooking/<id>.json (not coach_*.json), read for their step counts. A step's clip is
  - an approved pick, <picks>/<id>-<i>.mp4 (named as the library's picks are), else
  - the clip 2.29.0 and older played there ([OLD], the map that was assets/cooking/clips.json), from <art>/video/<name>.mp4;
    a name with no file there (rejected, in <art>/video/rejected/) is skipped and printed.
A pick or old clip for a step the recipe does not have is skipped and printed. Each is encoded as the library's clips are
([encode]) to

  cooking/clips/<id>/clip-<i>-<h>.mp4    <h>: 8 hex of the source's sha1, so a remade clip gets a new path and phones that cached
                                         the old one fetch it (the step player caches by URL and never asks again)
  cooking/clips.json                     {"version": "<8 hex of the map>", "clips": {"<id>": {"<i>": "<path>"}}}
                                         (engine/cooking/HostedClips.kt reads it; the version changes only with the map)

and any other file under <out>/cooking/clips/ is deleted (an older encode), so the folder is exactly what the map names.
Nothing it reads is changed. The old flat files at <base>cooking/<name>.mp4 stay on the host for 2.29.0 and older.
"""
import hashlib
import json
import subprocess
import sys
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "cooking"
MAP = "cooking/clips.json"

# The 28 steps with a clip in 2.29.0's assets/cooking/clips.json (written by the old scripts/encode_clips.py).
_STEAK = {str(i): f"steak-pan-sauce-greens-{i}" for i in range(15)}
OLD = {
    "beef-bolognese": {"0": "dice-onion", "2": "mince-garlic"},
    "chickpea-spinach-curry": {"0": "dice-onion", "1": "mince-garlic"},
    "knife-cuts": {"5": "dice-onion", "8": "mince-garlic"},
    "pan-heat": {"4": "pan-hot"},
    "parmesan-risotto": {"1": "dice-onion", "2": "mince-garlic"},
    "searing": {"3": "pan-hot"},
    "shakshuka": {"0": "dice-onion", "1": "mince-garlic"},
    "steak-pan-sauce-greens": _STEAK,
    "turkey-lettuce-cups": {"2": "mince-garlic"},
}


def newer(dst: Path, src: Path) -> bool:
    return dst.exists() and dst.stat().st_mtime >= src.stat().st_mtime


def encode(src: Path, dst: Path):
    """960x540 H.264 High, CRF 26 capped near 1.5 Mbps, no audio, +faststart, the first 8 s; the source's fps kept, cropped to
    16:9 (not stretched); CPU libx264. An output newer than its source is kept."""
    if newer(dst, src):
        return
    dst.parent.mkdir(parents=True, exist_ok=True)
    tmp = dst.with_suffix(".part.mp4")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(src), "-t", "8", "-an",
                    "-vf", "scale=960:540:force_original_aspect_ratio=increase:flags=lanczos,crop=960:540,setsar=1",
                    "-c:v", "libx264", "-threads", "4", "-profile:v", "high", "-preset", "slow", "-crf", "26", "-maxrate", "1500k",
                    "-bufsize", "3000k", "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(tmp)], check=True)
    tmp.replace(dst)


def short_sha(p: Path) -> str:
    h = hashlib.sha1()
    with p.open("rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()[:8]


def plan(out: Path, picks: Path, art: Path):
    """The encodes to run ([(src, dst)]), the map ({id: {i: path}}) and a report ({picks, old, skipped: [why]})."""
    steps = {p.stem: len(json.loads(p.read_text(encoding="utf-8"))["steps"])
             for p in sorted(ASSETS.glob("*.json")) if not p.name.startswith("coach_")}
    jobs, clips, report = [], {}, {"picks": 0, "old": 0, "skipped": []}
    sources = {}
    for rid, n in steps.items():
        for p in picks.glob(f"{rid}-*.mp4"):
            i = p.stem[len(rid) + 1:]
            if not i.isdigit():
                continue                    # another recipe whose id starts with this one ("rice" and "rice-pudding")
            if int(i) >= n:
                report["skipped"].append(f"{p.name}: {rid} has {n} steps")
                continue
            sources[(rid, int(i))] = (p, "picks")
        for i, name in OLD.get(rid, {}).items():
            src = art / "video" / f"{name}.mp4"
            if (rid, int(i)) in sources:
                continue                    # an approved pick for the step wins
            if int(i) >= n:
                report["skipped"].append(f"{name}.mp4 (2.29 {rid} step {i}): {rid} has {n} steps")
            elif not src.is_file():
                report["skipped"].append(f"{name}.mp4 (2.29 {rid} step {i}): not in {art / 'video'}"
                                         + (" (rejected)" if (art / "video" / "rejected" / src.name).is_file() else ""))
            else:
                sources[(rid, int(i))] = (src, "old")
    # ponytail: a clip several recipes share (dice-onion, mince-garlic) is encoded and uploaded once per step that uses it (13
    # copies, about 6 MB); one shared path per source if the shared set grows.
    for (rid, i), (src, kind) in sorted(sources.items()):
        path =f"cooking/clips/{rid}/clip-{i}-{short_sha(src)}.mp4"
        clips.setdefault(rid, {})[str(i)] = path
        jobs.append((src, out / path))
        report[kind] += 1
    named = {v for s in clips.values() for v in s.values()}
    for p in list(out.joinpath("cooking", "clips").rglob("*")):
        if p.is_file() and p.relative_to(out).as_posix() not in named:
            p.unlink()                      # an older encode (its source changed) or a part file
    return jobs, clips, report


def write_map(out: Path, clips: dict) -> str:
    """Writes cooking/clips.json (only when it differs); returns its version."""
    body = json.dumps(clips, sort_keys=True)
    version = hashlib.sha1(body.encode("utf-8")).hexdigest()[:8]
    text = json.dumps({"version": version, "clips": clips}, indent=1, sort_keys=True) + "\n"
    dst = out / MAP
    dst.parent.mkdir(parents=True, exist_ok=True)
    if not dst.is_file() or dst.read_text(encoding="utf-8") != text:
        dst.write_text(text, encoding="utf-8", newline="\n")
    return version


def summary(clips: dict, report: dict, version: str) -> str:
    return (f"built-in clips: {sum(len(v) for v in clips.values())} steps in {len(clips)} recipes ({report['picks']} picks,"
            f" {report['old']} from 2.29), {MAP} version {version}")


if __name__ == "__main__":
    from concurrent.futures import ThreadPoolExecutor
    OUT = Path(sys.argv[1] if len(sys.argv) > 1 else r"D:\ai\sharp-ears-media")
    PICKS = Path(sys.argv[2] if len(sys.argv) > 2 else r"D:\ai\sharp-ears-steps\picks")
    ART = Path(sys.argv[3] if len(sys.argv) > 3 else r"C:\Users\roy_y\OneDrive\Desktop\Claude Code\art")
    jobs, clips, report = plan(OUT, PICKS, ART)
    with ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(lambda j: encode(*j), jobs))
    print(summary(clips, report, write_map(OUT, clips)))
    for why in report["skipped"]:
        print("  skipped " + why)
