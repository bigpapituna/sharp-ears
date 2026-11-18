"""2.33.0 (hosted narration): the plain narrator's recordings (assets/voice, in both builds: the pup's voice, a kid's too) on the
media host, fetched by the app a lesson or a pack at a time; the starter set stays in app/src/main/assets/voice. The shared
logic and the layout are scripts/stage_audio.py's:

  repo   hosted/voice/<key>.ogg, hosted/voice/audio.json (never packaged)
  host   voice/audio.json, voice/<key>.<h>.ogg

    python scripts/stage_voice_audio.py [out]
    python scripts/stage_voice_audio.py --sort <export.json> [out]     (export: SpokenGroupsTest.exportTheGroups)

Not the coach's: nothing here names it, and the build without it fetches these too. Uploads nothing.
"""
import stage_audio

stage_audio.main(stage_audio.ROOT / "app" / "src" / "main" / "assets" / "voice", stage_audio.HOSTED / "voice", "voice/")
