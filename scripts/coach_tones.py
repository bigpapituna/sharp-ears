"""2.25: Liam's moment lines in two livelier tones, added to his bank next to the soft ones (no re-record).
Reads C:/dev/tools/elevenlabs/course/coach_tones.json ([{key, moment, tone, orig, coach}]) and the takes that
tts-bakeoff/voices/liam_moments.sh finished (D:/tts-voices/liam/moments_<tone>/final/<file>.wav + picks.json), encodes each
clean one as coach_bank.py does for male_us (-20 LUFS, the ceiling) into assets/coach/male_us/<file>.ogg and appends it to
lines.json (<key>_w / <key>_m: the woman's and the man's line). Rerunnable: the lines it added before (ids ending _tNN) are replaced.
Run after coach_bank.py, which rewrites lines.json from the ElevenLabs index without them."""
import json, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from coach_bank import OUT, caption, convert, duration_ms, target_of

ROWS = json.loads(Path(r"C:\dev\tools\elevenlabs\course\coach_tones.json").read_text(encoding="utf-8"))
BIG = Path(r"D:\tts-voices\liam")
OURS = re.compile(r"_t\d\d(_[wm])?$")


def for_man(t):   # as tts-bakeoff/voices/course_render.py
    return re.sub(r'\b(G|g)irl\b', lambda m: m.group(1).replace('G', 'B').replace('g', 'b') + 'oy', t.replace('There she is', 'There he is').replace('there she is', 'there he is'))


def main():
    dst = OUT / "male_us"; path = dst / "lines.json"
    lines = [l for l in json.loads(path.read_text(encoding="utf-8")) if not OURS.search(l["id"])]
    added, skipped = [], []
    for tone in ("playful", "proud"):
        c = BIG / f"moments_{tone}"; picks = json.loads((c / "picks.json").read_text())["picks"]
        for r in (r for r in ROWS if r["tone"] == tone):
            for f in [r["key"], r["key"] + "_w", r["key"] + "_m"]:
                if f not in picks: continue
                if not picks[f]["clean"]: skipped.append(f); continue
                ogg = dst / f"{f}.ogg"; convert(c / "final" / f"{f}.wav", ogg, target_of("male_us"))
                who = f[-1] if f[-2:] in ("_w", "_m") else "any"
                added.append({"id": f, "moment": r["moment"], "for": who, "caption": caption(for_man(r["coach"]) if who == "m" else r["coach"]), "ms": duration_ms(ogg)})
    path.write_text(json.dumps(lines + added, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"added {len(added)}, no clean take {len(skipped)}: {skipped}")


if __name__ == "__main__":
    main()
