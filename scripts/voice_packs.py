"""2.20 voice packs (docs/PACKS-PLAN.md "Voice packs"): zip each downloadable coach voice for VoicePacks.kt.

The APK ships only Liam's course narration (coach/male_us/course); app/build.gradle.kts leaves the course folders of the
voices in PACKS out of the merged assets. This writes app/build/voicepacks/<voice>.zip for each: the voice's folder under
app/src/afterdark/assets/coach/<voice>/ (course/ plus the bank: its .ogg files, lines.json, voice.json), paths relative to
that folder, stored (Opus is compressed already). Upload the zips to the release VOICE_PACK_URL names
(default https://github.com/bigpapituna/sharp-ears/releases/download/voices-1/), for example
`gh release upload voices-1 app/build/voicepacks/*.zip`.

    python scripts/voice_packs.py            # every voice in PACKS
    python scripts/voice_packs.py female_us  # one

2.36.0, pack versions: each pack is also written as <voice>.<h>.zip (h = the first 8 hex of the zip's sha1) and listed in
app/build/voicepacks/packs.json, {"packs": {"<voice>": "<h>"}} (the voices already there kept). The app from 2.36.0 reads
packs.json, downloads <voice>.<h>.zip and keeps h beside the pack, and on Wi-Fi fetches a pack again when the host's h is not
the phone's (VoicePacks.checkForUpdates). Older apps know only <voice>.zip, which stays the newest pack. Upload every file
here, the zips first and packs.json last.
"""
import hashlib
import json
import os
import shutil
import sys
import zipfile

# Keep the same as app/build.gradle.kts' packs list.
PACKS = ["female_us", "female_au", "male_irish"]

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
COACH = os.path.join(ROOT, "app", "src", "afterdark", "assets", "coach")
OUT = os.path.join(ROOT, "app", "build", "voicepacks")


def pack(voice: str) -> str:
    src = os.path.join(COACH, voice)
    course = os.path.join(src, "course")
    oggs = [f for f in os.listdir(course) if f.endswith(".ogg")] if os.path.isdir(course) else []
    if not oggs:
        sys.exit(f"{voice}: no course/*.ogg in {course}")
    os.makedirs(OUT, exist_ok=True)
    dest = os.path.join(OUT, f"{voice}.zip")
    tmp = dest + ".part"
    n = 0
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_STORED) as z:
        for dirpath, _, files in os.walk(src):
            for f in sorted(files):
                if f.startswith("."):          # .gitkeep and the like (aapt leaves them out of the APK too)
                    continue
                full = os.path.join(dirpath, f)
                z.write(full, os.path.relpath(full, src).replace(os.sep, "/"))
                n += 1
    os.replace(tmp, dest)
    with open(dest, "rb") as fh:
        h = hashlib.sha1(fh.read()).hexdigest()[:8]
    shutil.copyfile(dest, os.path.join(OUT, f"{voice}.{h}.zip"))
    manifest = os.path.join(OUT, "packs.json")
    packs = json.load(open(manifest, encoding="utf-8"))["packs"] if os.path.isfile(manifest) else {}
    packs[voice] = h
    with open(manifest, "w", encoding="utf-8", newline="\n") as fh:
        json.dump({"packs": dict(sorted(packs.items()))}, fh, indent=1)
        fh.write("\n")
    print(f"{voice}: {n} files ({len(oggs)} course lines), {os.path.getsize(dest) / 1e6:.1f} MB -> {dest} (version {h})")
    return dest


if __name__ == "__main__":
    for v in sys.argv[1:] or PACKS:
        if v not in PACKS:
            sys.exit(f"{v} is not a pack voice ({', '.join(PACKS)})")
        pack(v)
