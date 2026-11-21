"""Builds the basics3 lessons, talk files, coach files and photo briefs from the compact sources in scripts/basics3/src/*.py.

    python scripts/basics3/gen.py
"""
import glob, json, math, os, runpy

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
COOK = os.path.join(ROOT, "app", "src", "main", "assets", "cooking")
os.makedirs(os.path.join(COOK, "talk"), exist_ok=True)
AUTO = ["warmly", "low voice", "warmly"]


def S(text, sec, chat=None, ask=None, tc=None, ta=None, p="", f=None, timer=False, taste=None):
    # 2.36.0: taste=False turns the taste card off on a step whose words ask to taste (the bundled step's "taste",
    # Recipes.parse / CookStep.taste); None leaves it to the words (CookPlay.asksToTaste).
    return dict(text=text, sec=sec, chat=chat, ask=ask, tc=tc, ta=ta, p=p, f=f, timer=timer, taste=taste)


def write(path, obj, indent):
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(obj, fh, indent=indent, ensure_ascii=False)
        fh.write("\n")


def main():
    photos = {}
    ids = []
    for src in sorted(glob.glob(os.path.join(HERE, "src", "*.py"))):
        ns = runpy.run_path(src, init_globals={"S": S})
        for L in ns["LESSONS"]:
            ids.append(L["id"])
            steps, talk, coach = [], {}, []
            total = 0
            for i, s in enumerate(L["steps"]):
                st = {"text": s["text"], "seconds": s["sec"], "timer": s["timer"],
                      "checkIn": 120 if s["sec"] > 300 else 0}
                if s["chat"]:
                    st["chat"] = s["chat"]
                if s["ask"]:
                    st["ask"] = s["ask"]
                if s["taste"] is not None:
                    st["taste"] = s["taste"]
                steps.append(st)
                total += s["sec"]
                e = {}
                if s["chat"]:
                    e["chat"] = s["tc"]
                if s["ask"]:
                    e["ask"] = [s["ta"]]
                if e:
                    talk[str(i)] = e
                tag, extra = (s["f"] if s["f"] else (AUTO[i % 3], ""))
                coach.append({"orig": s["text"], "coach": f"[{tag}] {s['text']}" + (f" {extra}" if extra else "")})
                photos[f"{L['id']}__step-{i}"] = s["p"]
            photos[f"{L['id']}__cover"] = L["cover"]
            minutes = int(math.ceil(total / 60 / 5.0) * 5)
            write(os.path.join(COOK, L["id"] + ".json"), {
                "id": L["id"], "title": L["title"], "serves": 0, "minutes": minutes,
                "ingredients": L["ing"], "skill": True, "steps": steps}, 2)
            write(os.path.join(COOK, "talk", L["id"] + ".json"), {"steps": talk}, 1)
            write(os.path.join(HERE, L["id"] + ".coach.json"), coach, 1)
    write(os.path.join(HERE, "photos.json"), photos, 1)
    print(len(ids), "lessons", len(photos), "photo briefs")


main()
