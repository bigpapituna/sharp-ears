"""2.20.2: the cooking session's step clips, encoded for streaming, and the app's clip map.

Each <art>/video/*.mp4 becomes <art>/video/stream/<same name>.mp4: 960x540 H.264 High, CRF 26 capped near 1.5 Mbps, no audio,
+faststart (plays while it downloads), the first 8 s. A clip still being written (ffprobe cannot read it) is skipped; an
output newer than its source is kept. Then app/src/main/assets/cooking/clips.json ({recipeId: {stepIndex: file}}) is written
from what is in stream/: a technique clip on every step whose photo is that technique (art/steps/steps-map.json), a
<recipe>-<i>.mp4 on that recipe's step i (it wins over a technique clip). The app streams them from
BuildConfig.MEDIA_BASE_URL + "cooking/" + file; nothing here goes into the APK. Upload stream/*.mp4 under <base>/cooking/.

    python scripts/encode_clips.py ["C:/Users/roy_y/OneDrive/Desktop/Claude Code/art"]
"""
import json
import subprocess
import sys
from pathlib import Path

ART = Path(sys.argv[1] if len(sys.argv) > 1 else r"C:\Users\roy_y\OneDrive\Desktop\Claude Code\art")
SRC, OUT = ART / "video", ART / "video" / "stream"
CLIPS = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "cooking" / "clips.json"
TECHNIQUES = {"technique-dice.webp": "dice-onion", "technique-mince.webp": "mince-garlic", "technique-pan-hot.webp": "pan-hot"}

OUT.mkdir(exist_ok=True)
for src in sorted(SRC.glob("*.mp4")):
    dst = OUT / src.name
    if dst.exists() and dst.stat().st_mtime >= src.stat().st_mtime:
        continue
    if subprocess.run(["ffprobe", "-v", "error", str(src)], capture_output=True).returncode != 0:
        print(f"skip {src.name}: not readable yet")
        continue
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(src), "-t", "8", "-an",
                    "-vf", "scale=960:540:flags=lanczos,fps=30", "-c:v", "libx264", "-profile:v", "high", "-preset", "slow",
                    "-crf", "26", "-maxrate", "1500k", "-bufsize", "3000k", "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart", str(dst)], check=True)
    print(f"{src.name}: {src.stat().st_size:,} -> {dst.stat().st_size:,} bytes")

have = {p.stem for p in OUT.glob("*.mp4")}
steps = json.loads((ART / "steps" / "steps-map.json").read_text(encoding="utf-8"))
clips = {}
for recipe, by_index in steps.items():
    for i, photo in by_index.items():
        name = recipe + "-" + i if recipe + "-" + i in have else TECHNIQUES.get(photo)
        if name in have:
            clips.setdefault(recipe, {})[i] = name + ".mp4"
CLIPS.write_text(json.dumps(clips, indent=1) + "\n", encoding="utf-8", newline="\n")
print(f"{sum(len(v) for v in clips.values())} steps with a clip in {len(clips)} recipes, {len(have)} clips -> {CLIPS.name}")
