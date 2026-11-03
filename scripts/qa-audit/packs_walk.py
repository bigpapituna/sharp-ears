"""
2.20 subject packs walk (the integrator's QA, CLAUDE.md "2.20.0 subject packs"): for each of ukulele, guitar, chess and cooking,
Learn on that subject (`--es subject`), then the first two lessons step by step through the debug route, the way walk.py does
the piano course: a reading step tapped through with Next, a listening step left to play, a playing step opened with
`--es midi "<script>"` (a pretend MIDI keyboard, one wrong key at the first group), a chess step played by tapping the board's
squares (found by their names in a uiautomator dump; the targets and the solution read from the SharpEars log), a cooking
session tapped through with its Next. Each step must log its end and the lesson `lesson <id> done`. Screenshots go to
app/build/screens/2.20-*.png, logs to app/build/qa-packs/.

    (once) copy jvm/QaPacksDumpTest.kt into app/src/test/java/com/bigpapituna/sharpears/qa/, run it, delete it
    python scripts/qa-audit/packs_walk.py [uke|guitar|chess|cooking ...]

Never touches emulator-5554.
"""
import json, os, re, subprocess, sys, time

ADB = os.path.expandvars(r"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe")
SER = os.environ.get("PACKS_SERIAL", "emulator-5562")
assert SER != "emulator-5554", "never emulator-5554"
PKG = "com.bigpapituna.sharpears"
DISPLAY = os.environ.get("PACKS_DISPLAY", "4619827259835644672")     # the Fold's inner screen (lib.py)
SLOW = float(os.environ.get("PACKS_SLOW", "1"))                       # stretch every wait on a busy host
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SCR = os.path.join(ROOT, "app", "build", "screens"); os.makedirs(SCR, exist_ok=True)
OUT = os.path.join(ROOT, "app", "build", "qa-packs"); os.makedirs(OUT, exist_ok=True)
RANGE = {"uke": (60, 81), "guitar": (40, 79)}
INTERACTIVE = ("PLAY", "FROM_MEMORY", "PERFORM")
results = []


def adb(*a, text=True, timeout=90):
    r = subprocess.run([ADB, "-s", SER, *a], capture_output=True, timeout=timeout)
    return r.stdout.decode("utf8", "replace") if text else r.stdout


def log():
    keep = (" SharpEars:", "AndroidRuntime", "FATAL")
    return [l for l in adb("logcat", "-d", "-v", "threadtime").splitlines() if any(k in l for k in keep)]


def said(l): return l.split("SharpEars: ", 1)[1] if "SharpEars: " in l else l


def shot(name):
    p = os.path.join(SCR, f"2.20-{name}.png")
    open(p, "wb").write(adb("exec-out", "screencap", "-d", DISPLAY, "-p", text=False))
    print(f"   screenshot {os.path.relpath(p, ROOT)}")


def start(*extras):
    adb("shell", "am", "force-stop", PKG); adb("logcat", "-c")
    adb("shell", "am", "start", "-W", "-n", PKG + "/.MainActivity", *extras)


def tap(x, y): adb("shell", "input", "tap", str(int(x)), str(int(y)))


def ui():
    """Every node of the screen as (text, content-desc, centre)."""
    adb("shell", "uiautomator", "dump", "/sdcard/packs-ui.xml")
    xml = adb("exec-out", "cat", "/sdcard/packs-ui.xml")
    out = []
    for m in re.finditer(r'<node [^>]*?text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        x1, y1, x2, y2 = map(int, m.groups()[2:])
        out.append((m[1], m[2], ((x1 + x2) / 2, (y1 + y2) / 2)))
    return out


def find(label):
    return next((c for t, d, c in ui() if t == label or d == label), None)


def tap_label(*labels):
    nodes = ui()
    for label in labels:
        c = next((c for t, d, c in nodes if t == label or d == label), None)
        if c: tap(*c); return label
    return None


def wait_for(pattern, timeout, every=0.8):
    end = time.time() + timeout * SLOW
    while time.time() < end:
        for l in log():
            if re.search(pattern, l): return l
        time.sleep(every)
    return None


def midi_script(step, rng):
    """walk.py's: a wait step played right 220 ms after each group with a wrong key 60 ms after the first; Perform on the beat."""
    gs = {}
    for m, t, d, h in step["notes"]: gs.setdefault(t, []).append(m)
    gs = sorted(gs.items())
    items = []
    if step["kind"] == "PERFORM":
        lead = int(2 * step["beats"] * 60000.0 / step["bpm"])
        for t, ms in gs: items += [(lead + t + 25, m) for m in ms]
    else:
        for gi, (t, ms) in enumerate(gs):
            if gi == 0:
                wrong = max(ms) + 1 if max(ms) + 1 <= rng[1] and max(ms) + 1 not in ms else min(ms) - 1
                items.append((2000 + t + 60, wrong))
            items += [(2000 + t + 220, m) for m in ms]
    return ",".join(f"{int(t)}:{m}/80" for t, m in sorted(items))


def after_end(lid, i, n, end_line, t0):
    """The step ended: the last one finishes the lesson, another waits on Continue and opens the next."""
    ok = end_line is not None and "passed=true" in end_line
    if i == n - 1:
        done = wait_for(rf"lesson {re.escape(lid)} done", 20)
        return ok and done is not None, "lesson done" if done else "no 'done'"
    time.sleep(2.5)
    tap_label("Continue")
    nxt = wait_for(rf"lesson {re.escape(lid)} step {i + 2}/{n} ", 15)
    if nxt is None:
        time.sleep(2); tap_label("Continue"); nxt = wait_for(rf"lesson {re.escape(lid)} step {i + 2}/{n} ", 15)
    return ok and nxt is not None, "next step opened" if nxt else "Continue did not open the next step"


def read_step(lid, i, n, step):
    start("--es", "lesson", lid, "--ei", "step", str(i))
    want = rf"lesson {re.escape(lid)} (step {i + 2}/{n} |done)"
    end = time.time() + (40 + 12 * step["scenes"]) * SLOW
    wait_for(rf"lesson {re.escape(lid)} step {i + 1}/{n} READ", 25)
    while time.time() < end:
        time.sleep(2.2 * SLOW)
        if any(re.search(want, l) for l in log()): return True, "read through"
        tap_label("Next", "Finish")
    return False, "Next never left the reading step"


def listen_step(lid, i, n, step):
    start("--es", "lesson", lid, "--ei", "step", str(i))
    e = wait_for(rf"lesson {re.escape(lid)} step {i + 1} ended", 40 + step.get("endMs", 0) / 1000 * 1.5)
    if e is None: return False, "no end"
    if i == n - 1: return after_end(lid, i, n, e, 0)
    nxt = wait_for(rf"lesson {re.escape(lid)} step {i + 2}/{n} ", 20)
    return nxt is not None, "played, next step opened" if nxt else "no next step"


def play_step(lid, i, n, step, rng, shot_name=None):
    start("--es", "lesson", lid, "--ei", "step", str(i), "--es", "midi", midi_script(step, rng))
    if shot_name:
        wait_for(r"lesson step auto-start|transport: play|playing", 20); time.sleep(3.0 * SLOW); shot(shot_name)
    e = wait_for(rf"lesson {re.escape(lid)} step {i + 1} ended", 50 + step["endMs"] / 1000 * 2)
    if e is None: return False, "no end (timeout)"
    ok, why = after_end(lid, i, n, e, 0)
    return ok, said(e).split(" feedback=")[0] + "; " + why


def board():
    return {d.split(",")[0]: c for t, d, c in ui() if re.match(r"^[a-h][1-8](,|$)", d)}


def reach_step(lid, i, n, step, shot_name=None):
    start("--es", "lesson", lid, "--ei", "step", str(i))
    l = wait_for(r"chess: reach \S+ from \S+, \d+ squares: ", 30)
    if l is None: return False, "no reach line"
    m = re.search(r"chess: reach (\S+) from (\S+), (\d+) squares: (.*)", l)
    targets, frm = m[4].split(), m[2]
    time.sleep(1.5); sq = board()
    if len(sq) != 64: return False, f"board has {len(sq)} squares in the dump"
    wrong = next(s for s in sq if s not in targets and s != frm)
    tap(*sq[wrong]); time.sleep(0.9)
    for k, t in enumerate(targets):
        tap(*sq[t]); time.sleep(0.8)
        if shot_name and k == len(targets) // 2: shot(shot_name)
    e = wait_for(rf"lesson {re.escape(lid)} step {i + 1} ended", 15)
    ok, why = after_end(lid, i, n, e, 0)
    return ok, f"{m[1]} from {frm}: {len(targets)} squares + 1 wrong; " + (said(e).split(" feedback=")[0] if e else "no end") + "; " + why


def puzzle_step(lid, i, n, step, shot_name=None):
    start("--es", "lesson", lid, "--ei", "step", str(i))
    seen, solved = set(), 0
    end = time.time() + 240 * SLOW
    while time.time() < end:
        lines = log()
        if any(re.search(rf"lesson {re.escape(lid)} step {i + 1} ended", l) for l in lines): break
        new = [l for l in lines if "chess: puzzle " in l and " line " in l and l not in seen]
        if not new: time.sleep(0.8); continue
        l = new[-1]; seen.update(new)
        m = re.search(r"chess: puzzle (\S+) .* you play (\w+), line (.*)", said(l))
        moves = m[3].split()
        time.sleep(1.4); sq = board()
        for k, mv in enumerate(moves[1::2]):
            tap(*sq[mv[:2]]); time.sleep(0.5); tap(*sq[mv[2:4]])
            if shot_name and solved == 0 and k == 0: time.sleep(0.3); shot(shot_name)
            time.sleep(1.6)
        solved += 1
        wait_for(rf"puzzle {re.escape(m[1])} solved", 8)
    e = wait_for(rf"lesson {re.escape(lid)} step {i + 1} ended", 10)
    ok, why = after_end(lid, i, n, e, 0)
    return ok, f"{solved} puzzles played; " + (said(e).split(" feedback=")[0] if e else "no end") + "; " + why


def cook_step(lid, i, n, step, shot_name=None):
    start("--es", "lesson", lid, "--ei", "step", str(i))
    first = wait_for(r"cook: \S+ step 1/(\d+) ", 25)
    if first is None: return False, "no session"
    total = int(re.search(r"step 1/(\d+)", first)[1])
    time.sleep(2.5 * SLOW)
    if shot_name: shot(shot_name)
    for k in range(total + 3):
        if any("finished" in l and "cook: " in l for l in log()): break
        tap_label("Next", "Finish"); time.sleep(1.6 * SLOW)
    fin = wait_for(r"cook: \S+ finished", 10)
    e = wait_for(rf"lesson {re.escape(lid)} step {i + 1} ended", 10)
    ok, why = after_end(lid, i, n, e, 0)
    return ok and fin is not None, f"{total} cook steps; {said(fin) if fin else 'no finish'}; " + why


def lesson(sub, L, mid_shot):
    n = len(L["steps"])
    print(f"== {L['id']} ({n} steps): {L['title']}")
    ok_all = True
    for i, step in enumerate(L["steps"]):
        k, game = step["kind"], step["game"]
        name = mid_shot if mid_shot and (k in INTERACTIVE) else None
        if k == "READ": ok, why = read_step(L["id"], i, n, step)
        elif k == "LISTEN": ok, why = listen_step(L["id"], i, n, step)
        elif game.startswith("ChessReach"): ok, why = reach_step(L["id"], i, n, step, name)
        elif game.startswith("ChessPuzzle"): ok, why = puzzle_step(L["id"], i, n, step, name)
        elif game.startswith("CookSession"): ok, why = cook_step(L["id"], i, n, step, name)
        else: ok, why = play_step(L["id"], i, n, step, RANGE[sub], name)
        if name and ok: mid_shot = None
        crash = [l for l in log() if "FATAL" in l or " E AndroidRuntime" in l]      # D AndroidRuntime is adb's own shell commands
        if crash: ok, why = False, why + " CRASH " + crash[0]
        print(f"   step {i + 1} {k}{' ' + game.split('(')[0] if game else ''}: {'ok' if ok else 'FAIL'}, {why}")
        open(os.path.join(OUT, f"{L['id']}-{i}.log"), "w", encoding="utf8").write("\n".join(log()))
        results.append((L["id"], i + 1, ok)); ok_all &= ok
    return ok_all


def subject(sub):
    course = json.load(open(os.path.join(OUT, f"{sub}.json"), encoding="utf8"))
    start("--es", "subject", sub, "--es", "screen", "learn", "--es", "tab", "road")
    l = wait_for(r"learn: open on tab", 25); time.sleep(2.5 * SLOW)
    print(f"## {sub}: {said(l) if l else 'Learn did not log'}")
    # The profile's first look at Home walks the 2.7 tour over it: skipped once, it never comes back.
    if find("One Start for your day"): tap_label("Skip"); time.sleep(1.5)
    shot(f"{sub}-learn")
    if sub == "cooking":
        for _ in range(8):
            if find("What have you got?"): break
            adb("shell", "input", "swipe", "900", "1700", "900", "700", "400"); time.sleep(1.2)
        shot("cooking-dinners")
        if tap_label("What have you got?"):
            time.sleep(2); tap_label("Eggs"); time.sleep(1.5); shot("cooking-pantry")
            p = wait_for(r"cook: pantry \[Eggs\] -> ", 5)
            print(f"   pantry: {said(p) if p else 'no pantry log'}")
    if LEARN_ONLY: return
    for k, L in enumerate(course[:2]):
        lesson(sub, L, f"{sub}-mid" if k == 0 else None)
    if sub == "chess":      # the first two lessons only reach; one puzzle step too
        L = next(L for L in course if any(s["game"].startswith("ChessPuzzle") for s in L["steps"]))
        i = next(i for i, s in enumerate(L["steps"]) if s["game"].startswith("ChessPuzzle"))
        ok, why = puzzle_step(L["id"], i, len(L["steps"]), L["steps"][i], "chess-puzzle")
        print(f"== {L['id']} step {i + 1} PLAY ChessPuzzle: {'ok' if ok else 'FAIL'}, {why}")
        results.append((L["id"], i + 1, ok))


LEARN_ONLY = "--learn" in sys.argv        # Learn's screenshots (and cooking's pantry) only

if __name__ == "__main__":
    for s in [a for a in sys.argv[1:] if not a.startswith("--")] or ["uke", "guitar", "chess", "cooking"]: subject(s)
    print(f"{sum(r[2] for r in results)}/{len(results)} steps ok")
    for r in results:
        if not r[2]: print("   FAILED", r)
