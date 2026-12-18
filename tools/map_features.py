#!/usr/bin/env python3
"""The app's Map tab, by feature (owner, 18 Dec 2026: "ranges separately, passes separately, rivers separately", and
the outline maps "in the app for practice"): one map layer per kind of feature for India, Andhra Pradesh and the
World - capitals, cities, ranges, peaks, passes, glaciers, plateaus, plains, rivers, lakes, dams, seas, islands ... -
sorted out of every topic map exactly as the Study Atlas PDF does (tools/atlas_pdf.py), and appended to map.json as
the groups "By feature: India / Andhra Pradesh / World" (ids f_*; appended, so older layers keep their numbers).
Rerunning replaces them.

    python3 tools/map_features.py [assets=app/src/group2/assets]
"""
import json, os, sys

ASSETS = sys.argv[1] if len(sys.argv) > 1 else "app/src/group2/assets"
sys.argv = [sys.argv[0], "/dev/null", ASSETS]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
os.environ.pop("ONLY", None)
import atlas_pdf as A  # noqa: E402

KEEP = {"capital", "hq", "city", "range", "peak", "pass", "glacier", "plateau", "plain", "desert", "river", "source",
        "lake", "dam", "valley", "sea", "strait", "island", "coast", "other", "volcano", "ocean"}
SHORT = {"States, union territories and capitals": "Capitals", "Districts and headquarters": "District HQs"}

path = f"{ASSETS}/map.json"
m = json.load(open(path, encoding="utf8"))
m["layers"] = [L for L in m["layers"] if not L["id"].startswith("f_")]
src = {L["id"]: L for L in m["layers"]}
new = []
for L in A.build_layers():
    view, _, cat = L["id"].partition("_")
    if view not in ("IN", "AP", "W") or cat not in KEEP:
        continue
    title = L["t"].split(" – ", 1)[1]
    items = []
    for it in L["i"]:
        it = {k: v for k, v in it.items()}
        it.setdefault("y", "")
        items.append(it)
    # book / row of the notes section the most items come from (for "Read the topic")
    rows = {}
    for it in items:
        if it.get("l"):
            k = (it["l"][0], it["l"][1])
            rows[k] = rows.get(k, 0) + 1
    b, r = max(rows, key=rows.get) if rows else (4, 1)
    new.append({"id": f"f_{view}_{cat}", "g": f"By feature: {A.REGION_NAME[view]}", "t": SHORT.get(title, title),
                "b": b, "r": r, "k": "rivers" if cat == "river" else "places", "sc": "W" if view == "W" else "IN",
                "v": view, "o": "plates" if cat == "volcano" else (L.get("o") if L.get("o") in ("physical", "political") else ""),
                "a": f"All {len(items)} {title.lower()} your notes and PYQs name, on one map. Try the outline practice: "
                     "the names go and you name each number.", "i": items})
m["layers"] += new
json.dump(m, open(path, "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
print(f"{len(new)} by-feature layers, {sum(len(L['i']) for L in new)} items -> {path} "
      f"({os.path.getsize(path) // 1024} KB)")
