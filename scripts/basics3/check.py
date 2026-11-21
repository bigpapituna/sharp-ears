"""Checks every basics3 lesson against the house rules in recipes/FORMAT.md (text, chat, ask)."""
import glob, json, os, re, sys
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
COOK = os.path.join(ROOT, "app", "src", "main", "assets", "cooking")
BANNED = re.compile(r"\b(next|done|finished|repeat|again)\b|how long", re.I)
AMT = re.compile(r"\b(\d+|a|one|two|three|half a|one and a half)\s+(cups?|tablespoons?|teaspoons?|g|ml|litres?|tins?)\b", re.I)
bad = []
for f in sorted(glob.glob(os.path.join(os.path.dirname(__file__), "*.coach.json"))):
    i = os.path.basename(f)[:-11]
    d = json.load(open(os.path.join(COOK, i + ".json"), encoding="utf8"))
    if set(d) != {"id","title","serves","minutes","ingredients","skill","steps"}: bad.append(f"{i}: fields {sorted(d)}")
    n = len(d["steps"])
    if not 8 <= n <= 12: bad.append(f"{i}: {n} steps")
    if not 4 <= len(d["ingredients"]) <= 12: bad.append(f"{i}: {len(d['ingredients'])} ingredients")
    for k, s in enumerate(d["steps"]):
        w = f"{i} step {k}"
        t = s["text"]
        if len(t.split()) > 30: bad.append(f"{w}: text {len(t.split())} words")
        if AMT.search(t): bad.append(f"{w}: amount in text: {AMT.search(t).group(0)}")
        if re.search(r"[!—–]", t): bad.append(f"{w}: ! or dash in text")
        if BANNED.search(t): bad.append(f"{w}: banned word in text: {BANNED.search(t).group(0)}")
        for key, lim in (("chat", 25), ("ask", 15)):
            if key in s:
                v = s[key]
                if len(v.split()) > lim: bad.append(f"{w}: {key} {len(v.split())} words")
                if re.search(r"[!—–]", v) or BANNED.search(v): bad.append(f"{w}: {key} banned: {v}")
        if "ask" in s and not s["ask"].endswith("?"): bad.append(f"{w}: ask no ?")
        if s["timer"] and not s["seconds"]: bad.append(f"{w}: timer zero")
        if s["checkIn"] > 2 * s["seconds"]: bad.append(f"{w}: checkIn")
print("\n".join(bad) if bad else "lessons ok")
