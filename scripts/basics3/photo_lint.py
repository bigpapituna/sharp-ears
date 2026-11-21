"""Lints scripts/basics3/photos.json: one long handle on pans, hands rule, no floating, no readable text."""
import json, os, re

HERE = os.path.dirname(os.path.abspath(__file__))
P = json.load(open(os.path.join(HERE, "photos.json"), encoding="utf-8"))
bad = []
for k, v in P.items():
    if not v.strip():
        bad.append(f"{k}: empty")
    if len(re.findall(r"[.!?](?:\s|$)", v)) > 3:
        bad.append(f"{k}: more than 3 sentences")
    for m in re.finditer(r"\b(frying pan|skillet|saucepan|sauce pan|small pan|pot with|pan)\b", v):
        pass
    if re.search(r"\b(frying pan|skillet|saucepan)\b", v) and "one long handle" not in v:
        bad.append(f"{k}: pan without 'one long handle'")
    if re.search(r"two small|two side|two long", v) and re.search(r"saucepan|frying pan|skillet", v):
        bad.append(f"{k}: pan handles")
    if not re.search(r"No hands\.|[Ee]xactly one hand, cropped at the wrist", v):
        bad.append(f"{k}: no hands statement")
    if re.search(r"\b(float|floating|drifting|hovering|in the air|suspended)\b", v, re.I):
        bad.append(f"{k}: floating word")
    if re.search(r"\d", v):
        bad.append(f"{k}: digit")
    if re.search(r"label|logo|readable|clock|\.\.\.", v):
        bad.append(f"{k}: label/clock/dots: {v[:80]}")
print("\n".join(bad) if bad else f"photos ok ({len(P)})")
