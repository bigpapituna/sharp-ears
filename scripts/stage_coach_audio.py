"""cook-audio (2.33.0): the coach's course narration (Liam's: every subject's lessons, the kitchen, the voice notes) on the media
host, fetched by the app a lesson, a recipe or a pack at a time; the starter set stays in
app/src/afterdark/assets/coach/male_us/course. The shared logic and the layout are scripts/stage_audio.py's:

  repo   hosted/coach/male_us/course/<stem>.ogg, hosted/coach/male_us/course/audio.json (never packaged)
  host   coach/male_us/course/audio.json, coach/male_us/course/<stem>.<h>.ogg

    python scripts/stage_coach_audio.py [out]
    python scripts/stage_coach_audio.py --sort <export.json> [out]     (export: SpokenGroupsTest.exportTheGroups)

Only Liam has a manifest; the other voices' courses come as 2.20 voice packs (scripts/voice_packs.py). Uploads nothing.
"""
import json

import stage_audio

COACH = stage_audio.ROOT / "app" / "src" / "afterdark" / "assets" / "coach"
VOICE = "male_us"

notes = [n["key"] for n in json.loads((COACH / "notes.json").read_text(encoding="utf-8"))]
cook_notes = [n["key"] for n in json.loads((COACH / "cook_notes.json").read_text(encoding="utf-8"))]
stage_audio.main(COACH / VOICE / "course", stage_audio.HOSTED / "coach" / VOICE / "course", f"coach/{VOICE}/course/", notes, cook_notes)
