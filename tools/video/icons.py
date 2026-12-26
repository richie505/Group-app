#!/usr/bin/env python3
"""Free illustrations for the drawings (npm @iconify-json sets): Fluent Emoji flat (MIT), Noto Emoji (Apache-2.0),
Flat Color Icons (MIT), Twemoji (CC BY 4.0).

    python3 tools/video/icons.py search dam water building     -> matching "set:name" ids
    icon_svg("noto:classical-building")                        -> the SVG text
"""
import json, os, sys

D = os.path.dirname(os.path.abspath(__file__))
SETS = ["fluent-emoji-flat", "noto", "flat-color-icons", "twemoji"]
_cache = {}


def _set(s):
    if s not in _cache:
        _cache[s] = json.load(open(f"{D}/node_modules/@iconify-json/{s}/icons.json"))
    return _cache[s]


def icon_svg(ref):
    s, _, n = ref.partition(":")
    d = _set(s)
    n = d.get("aliases", {}).get(n, {}).get("parent", n)
    ic = d["icons"].get(n)
    if not ic: return None
    w, h = ic.get("width", d.get("width", 16)), ic.get("height", d.get("height", 16))
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w * 16}" height="{h * 16}">{ic["body"]}</svg>'


def search(words, limit=40):
    out = []
    for s in SETS:
        d = _set(s)
        for n in list(d["icons"]) + list(d.get("aliases", {})):
            if all(w.lower() in n for w in words):
                out.append(f"{s}:{n}")
    return out[:limit]


if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[1] == "search":
    print("\n".join(search(sys.argv[2:])) or "(none)")
