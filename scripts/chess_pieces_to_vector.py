"""Converts scripts/chess-pieces/Chess_*t45.svg (Colin M.L. Burnett's set, Wikimedia Commons, used under its 3-clause BSD option)
to Android vector drawables app/src/main/res/drawable/chess_{w,b}_{k,q,r,b,n,p}.xml.
Arcs become cubics, group transforms are folded into the path data, and the pure white and black are warmed to match the board.
    pip install svgelements ; python scripts/chess_pieces_to_vector.py
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path as FilePath

from svgelements import Arc, Close, CubicBezier, Line, Matrix, Move, Path, QuadraticBezier, Circle

HERE = FilePath(__file__).parent
OUT = HERE.parent / "app/src/main/res/drawable"
SVG = "{http://www.w3.org/2000/svg}"
WARM = {"#ffffff": "#F8F0DF"}          # ivory for the white side's fill and the black side's detail lines
BLACK_FILL = "#1E1614"                  # a warm near-black for the black side's fill; outlines stay #000000
DEFAULTS = {"fill": "#000000", "stroke": "none", "stroke-width": "1", "stroke-linecap": "butt", "stroke-linejoin": "miter",
            "stroke-miterlimit": "4", "fill-rule": "nonzero"}


def style_of(el):
    d = {k: v for k, v in el.attrib.items() if k in DEFAULTS}
    for part in el.attrib.get("style", "").split(";"):
        if ":" in part:
            k, v = part.split(":", 1)
            d[k.strip()] = v.strip()
    return d


def num(x):
    s = f"{x:.3f}".rstrip("0").rstrip(".")
    return "0" if s in ("", "-0") else s


def path_data(path):
    out = []
    for seg in path:
        if isinstance(seg, Move):
            out.append(f"M{num(seg.end.x)},{num(seg.end.y)}")
        elif isinstance(seg, Line):
            out.append(f"L{num(seg.end.x)},{num(seg.end.y)}")
        elif isinstance(seg, CubicBezier):
            out.append(f"C{num(seg.control1.x)},{num(seg.control1.y)} {num(seg.control2.x)},{num(seg.control2.y)} {num(seg.end.x)},{num(seg.end.y)}")
        elif isinstance(seg, QuadraticBezier):
            out.append(f"Q{num(seg.control.x)},{num(seg.control.y)} {num(seg.end.x)},{num(seg.end.y)}")
        elif isinstance(seg, Arc):
            for c in seg.as_cubic_curves():
                out.append(f"C{num(c.control1.x)},{num(c.control1.y)} {num(c.control2.x)},{num(c.control2.y)} {num(c.end.x)},{num(c.end.y)}")
        elif isinstance(seg, Close):
            out.append("Z")
        else:
            sys.exit(f"unhandled segment {seg!r}")
    return "".join(out)


def walk(el, inherited, transform, found):
    for child in el:
        tag = child.tag.replace(SVG, "")
        st = {**inherited, **style_of(child)}
        tf = (transform + " " + child.attrib.get("transform", "")).strip()
        if tag == "g":
            walk(child, st, tf, found)
        elif tag in ("path", "circle"):
            if tag == "path":
                p = Path(child.attrib["d"])
            else:
                p = Path(Circle(float(child.attrib["cx"]), float(child.attrib["cy"]), float(child.attrib["r"])))
            if tf:
                p = p * Matrix(tf)
                p.reify()
            found.append((path_data(p), st, tf))


def colour(c, fill, black_side):
    c = c.lower()
    if c == "none":
        return None
    if c == "#000000" and fill and black_side:
        return BLACK_FILL
    return WARM.get(c, c).upper()


def convert(src, dst, black_side):
    root = ET.parse(src).getroot()
    found = []
    walk(root, DEFAULTS, "", found)
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             "<!-- Colin M.L. Burnett's chess piece set (Wikimedia Commons), 3-clause BSD licence; see the Licences screen. Converted by scripts/chess_pieces_to_vector.py -->",
             '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="45dp" android:height="45dp" '
             'android:viewportWidth="45" android:viewportHeight="45">']
    for d, st, tf in found:
        attrs = [f'android:pathData="{d}"']
        fill, stroke = colour(st["fill"], True, black_side), colour(st["stroke"], False, black_side)
        if fill:
            attrs.append(f'android:fillColor="{fill}"')
            if st["fill-rule"] == "evenodd":
                attrs.append('android:fillType="evenOdd"')
        if stroke:
            attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{st["stroke-width"]}"',
                      f'android:strokeLineCap="{st["stroke-linecap"]}"', f'android:strokeLineJoin="{st["stroke-linejoin"]}"',
                      f'android:strokeMiterLimit="{st["stroke-miterlimit"]}"']
        lines.append("    <path " + "\n          ".join(attrs) + " />")
    lines.append("</vector>")
    dst.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")


for kind in "kqrbnp":
    for side, letter in (("w", "l"), ("b", "d")):
        convert(HERE / f"chess-pieces/Chess_{kind}{letter}t45.svg", OUT / f"chess_{side}_{kind}.xml", side == "b")
print("12 drawables written to", OUT)
