"""
2.20 strings walk (docs/PACKS-PLAN.md, the strings agent's row): the proving lessons uke-proof and gtr-proof on emulator-5564,
step by step through the debug route, the way walk.py does it for the piano course: each interactive step opened with
`--es lesson <id> --ei step <i> --es midi "<script>"` (a pretend MIDI keyboard playing the step's notes, a wrong key at the
first group), the listening step left to play by itself. Reads the SharpEars log for the step's end, its inputs and the app's
notes; takes a screenshot mid-step into app/build/screens/strings-*.png. Never touches emulator-5554.

    python scripts/qa-audit/strings_walk.py            (the debug APK installed on emulator-5564)
"""
import os, re, subprocess, sys, time

ADB = os.path.expandvars(r"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe")
SER = os.environ.get("STRINGS_SERIAL", "emulator-5564")
assert SER != "emulator-5554", "never emulator-5554"
PKG = "com.bigpapituna.sharpears"
PROFILE = os.environ.get("STRINGS_PROFILE", "owner")      # a grown-up: the strings are grown-ups' only in v1
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SCR = os.path.join(ROOT, "app", "build", "screens"); os.makedirs(SCR, exist_ok=True)
OUT = os.path.join(ROOT, "app", "build", "qa-strings"); os.makedirs(OUT, exist_ok=True)
NOTE = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def adb(*a, text=True, timeout=60):
    r = subprocess.run([ADB, "-s", SER, *a], capture_output=True, timeout=timeout)
    return r.stdout.decode("utf8", "replace") if text else r.stdout


def log():
    return [l for l in adb("logcat", "-d", "-v", "threadtime").splitlines() if " SharpEars:" in l or "AndroidRuntime" in l]


def shot(name):
    open(os.path.join(SCR, name), "wb").write(adb("exec-out", "screencap", "-p", text=False))


def midi_of(name):
    pc, i = NOTE[name[0]], 1
    while name[i] in "#b": pc += 1 if name[i] == "#" else -1; i += 1
    return pc + 12 * (int(name[i:]) + 1)


def groups(spec, bpm):
    """(ms, [midi...]) per token of exercise notation, rests left out (chords only: the proving lessons have no '|')."""
    out, beat = [], 0.0
    for tok in spec.split():
        names, beats = tok.split(":")
        if names != "r": out.append((beat * 60000 / bpm, [midi_of(n) for n in names.split("+")]))
        beat += float(beats)
    return out


def script(spec, bpm, rng):
    """Wait mode, played right 220 ms after each group (walk.py's pattern), a wrong key 60 ms after the first group's time."""
    L, items = 2000, []
    gs = groups(spec, bpm)
    for gi, (t, ms) in enumerate(gs):
        if gi == 0:
            wrong = next(m for m in range(max(ms) + 1, rng[1] + 1) if m not in ms)
            items.append((int(L + t + 60), wrong))
        items += [(int(L + t + 220), m) for m in ms]
    return ",".join(f"{t}:{m}/80" for t, m in sorted(items))


# (lesson, step index, kind, exercise, bpm, instrument range, screenshot after the run starts (s), name)
STEPS = [
    ("uke-proof", 1, "LISTEN", None, 72, (60, 81), 4.0, "strings-uke-listen.png"),
    ("uke-proof", 2, "PLAY", "G4:1 C4:1 E4:1 A4:1 C4+E4+G4+C5:2 C4+E4+G4+C5:2", 72, (60, 81), 3.2, "strings-uke-notes.png"),
    ("uke-proof", 3, "PLAY", "C4+E4+G4+C5:4 C4+E4+A4:4 C4+F4+A4:4 D4+G4+B4:4", 60, (60, 81), 5.6, "strings-uke-chords.png"),
    ("gtr-proof", 1, "LISTEN", None, 72, (40, 79), 4.0, "strings-gtr-listen.png"),
    ("gtr-proof", 2, "PLAY", "E2:1 A2:1 D3:1 G3:1 B3:1 E4:1 E2+B2+E3+G3+B3+E4:2", 72, (40, 79), 3.0, "strings-gtr-notes.png"),
    ("gtr-proof", 3, "PLAY", "E2+B2+E3+G3+B3+E4:4 A2+E3+A3+C4+E4:4 D3+A3+D4+F#4:4", 60, (40, 79), 5.6, "strings-gtr-chords.png"),
]


def run(lid, i, kind, spec, bpm, rng, shot_after, name):
    adb("shell", "am", "force-stop", PKG); adb("logcat", "-c")
    extras = ["--es", "profile", PROFILE, "--es", "lesson", lid, "--ei", "step", str(i)]
    if spec: extras += ["--es", "midi", script(spec, bpm, rng)]
    adb("shell", "am", "start", "-W", "-n", PKG + "/.MainActivity", *extras)
    started, shot_taken, deadline = None, False, time.time() + 90
    lines = []
    while time.time() < deadline:
        time.sleep(0.4)
        lines = log()
        if started is None and any("lesson step auto-start" in l for l in lines): started = time.time()
        if started and not shot_taken and time.time() - started >= shot_after: shot(name); shot_taken = True
        if any(re.search(rf"lesson {lid} step {i + 1} ended", l) for l in lines) or any("FATAL" in l for l in lines): break
    open(os.path.join(OUT, f"{lid}-{i}.log"), "w", encoding="utf8").write("\n".join(lines))
    end = next((l.split("SharpEars: ")[1] for l in lines if re.search(rf"lesson {lid} step {i + 1} ended", l)), "no end (timeout)")
    inputs = [l.split("SharpEars: ")[1] for l in lines if re.search(r"SharpEars: input \S+ -> ", l)]
    notes = [l for l in lines if "app note " in l]
    strings = next((l.split("SharpEars: ")[1] for l in lines if "strings: " in l), "no strings line")
    sampler = next((l.split("SharpEars: ")[1] for l in lines if "sampler: Ukulele" in l or "sampler: Guitar" in l), "no string samples line")
    crash = [l for l in lines if "AndroidRuntime" in l][:3]
    print(f"{lid} step {i + 1} {kind}: {end}")
    print(f"   {strings}; {sampler}; app notes {len(notes)}; inputs {len(inputs)}: " +
          ", ".join(re.sub(r" at \d+ ms.*", "", x.removeprefix("input ")) for x in inputs[:14]))
    if crash: print("   CRASH", crash)
    return "passed=true" in end and not crash


if __name__ == "__main__":
    ok = [run(*s) for s in STEPS]
    print(f"{sum(ok)}/{len(ok)} steps ended passed")
    sys.exit(0 if all(ok) else 1)
