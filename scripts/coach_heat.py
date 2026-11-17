"""heat-dial (2.31.0, written 2.32.0): Liam's new praise moment lines, the heat dial's spicy ones, into his bank.

Reads scripts/liam_heat_moments.json ([{id <moment>_hNN[_w|_m], moment, for, heat, caption, coach}], the 69 lines heat-content
wrote) and a folder of their recordings, already encoded for the app as <id>.ogg (Qwen3 renders, Opus like the rest of
male_us; default D:/tts-liam/qwen_gap231a/app_opus). Each row whose <id>.ogg is there is copied into
app/src/afterdark/assets/coach/male_us/<id>.ogg and gets a row in male_us/lines.json, {id, moment, for, caption, ms, heat}
(CoachBank.parse reads "heat"; caption = the row's caption, ms = the file's length). A row with no recording is named and left
out (the moment keeps its other lines), so the script can run again as more takes land. A file already copied into the bank
counts as recorded when the folder no longer has it.

Idempotent: every lines.json row it added before (an id of liam_heat_moments.json) is replaced, nothing else is touched, and a
file already in place with the same bytes is not copied again.

Rerun it after scripts/coach_bank.py (it rewrites lines.json from the ElevenLabs index and deletes every top-level male_us .ogg
not in that index, these ones too) and after scripts/coach_tones.py (it rewrites lines.json; it keeps these rows today, but
running this last keeps the order bank, tones, heat whatever either does).

    python scripts/coach_heat.py [recordings] [bank folder, default app/src/afterdark/assets/coach/male_us]
"""
import filecmp, json, shutil, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
MOMENTS = HERE / "liam_heat_moments.json"
FIELDS = ("id", "moment", "for", "caption")


def rows(lines: list, moments: list, ms: dict) -> tuple:
    """lines.json without the rows of [moments] it had, then a row for each moment line with a length in [ms] ({id: ms}), in
    the moments file's order; and the ids with no recording."""
    ids = {m["id"] for m in moments}
    kept = [l for l in lines if l["id"] not in ids]
    added = [{**{k: m[k] for k in FIELDS}, "ms": ms[m["id"]], "heat": m["heat"]} for m in moments if m["id"] in ms]
    return kept + added, [m["id"] for m in moments if m["id"] not in ms]


def main():
    src = Path(sys.argv[1] if len(sys.argv) > 1 else r"D:\tts-liam\qwen_gap231a\app_opus")
    bank = Path(sys.argv[2]) if len(sys.argv) > 2 else HERE.parent / "app" / "src" / "afterdark" / "assets" / "coach" / "male_us"
    argv, sys.argv = sys.argv, sys.argv[:1]     # coach_bank reads its own arguments (bank, ffmpeg) as it is imported
    from coach_bank import duration_ms          # ffmpeg's path lives there
    sys.argv = argv
    moments = json.loads(MOMENTS.read_text(encoding="utf-8"))
    for m in moments:
        assert m["moment"] and m["for"] in ("any", "w", "m") and m["heat"] in (1, 2, 3) and m["caption"], m
    ms, long = {}, []
    for m in moments:
        f, dst = src / f"{m['id']}.ogg", bank / f"{m['id']}.ogg"
        if f.is_file():
            if not (dst.is_file() and filecmp.cmp(f, dst, shallow=False)):
                shutil.copyfile(f, dst)
        elif not dst.is_file():
            continue                            # not recorded (a copy already in the bank counts: the source may be gone)
        d = duration_ms(dst)
        if len(m["caption"]) > 90 or d > 8_000:   # the bank's limits (CoachRulesTest): a longer praise line talks over the playing
            dst.unlink(); long.append(m["id"]); continue
        ms[m["id"]] = d
    path = bank / "lines.json"
    out, missing = rows(json.loads(path.read_text(encoding="utf-8")), moments, ms)
    path.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"{len(ms)} of {len(moments)} heat moment lines in {path} ({len(out)} rows)")
    if long:
        print(f"left out, over 90 characters or 8 s: {', '.join(long)}")
    missing = [i for i in missing if i not in long]
    if missing:
        print(f"no recording in {src} for {len(missing)}: {', '.join(missing)}")


if __name__ == "__main__":
    main()
