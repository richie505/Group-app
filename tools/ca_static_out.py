"""Group 2 Current Affairs: keep the static chapters out of the live current-affairs lists.

    python3 tools/ca_static_out.py [assets=app/src/group2/assets]

Sections of the other subjects (History, Polity, Economy, Geography, S&T) that also carried a P4 (Current Affairs)
syllabus code were listed under Current Affairs as if they were news. This:
  * drops the P4 codes of every such section that has a syllabus line of its own (it stays in its own subject);
  * keeps the few sections whose only syllabus line is Current Affairs (India's relations, the UN, IMF/World Bank,
    regional groupings, science awards) as one separate, last group "Static background";
  * lists the Current Affairs subject (exams.json) as International / National / Andhra Pradesh with only the
    Current Affairs book's own (news) sections, each section once;
  * gives the syllabus tree's P4 lines (syllabus.json) the same sections.
Then run place_and_sort.py --sort-only (moves the dropped sections' MCQs to their own syllabus lines) and
build_plan_mcq.py.
"""
import json, sys

A = sys.argv[1] if len(sys.argv) > 1 and not sys.argv[1].startswith("--") else "app/src/group2/assets"
J = lambda f: json.load(open(f"{A}/{f}"))
W = lambda f, d: open(f"{A}/{f}", "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))

ix, syl, ex = J("index.json"), J("syllabus.json"), J("exams.json")
leaves = {lf["code"]: lf for s in syl["subjects"] for u in s["units"] for p in u["phrases"] for lf in p["leaves"]}
is_ca = lambda c: c.startswith("P4")

static_only, dropped = [], []
for b, book in enumerate(ix["books"][:5], 1):
    for ri, r in enumerate(book["rows"]):
        if not any(is_ca(c) for c in r["codes"]):
            continue
        own = [c for c in r["codes"] if not is_ca(c) and c in leaves]
        if own:
            r["codes"] = [c for c in r["codes"] if not is_ca(c)]
            r["sub"] = [x for x in r.get("sub", []) if not x.startswith("Official P4")]
            dropped.append((b, ri))
        else:
            static_only.append((b, ri))
W("index.json", ix)

rows6 = ix["books"][5]["rows"]
live = [i for i, r in enumerate(rows6) if not r.get("hide")]
title = lambda i: rows6[i]["title"].lower()
GROUPS = [
    ("P4.1.1", "P4.1.1: International", [i for i in live if title(i).startswith("international")]),
    ("P4.1.3", "P4.1.3: State of Andhra Pradesh", [i for i in live if title(i).startswith("andhra pradesh")]),
]
GROUPS.insert(1, ("P4.1.2", "P4.1.2: National", [i for i in live if all(i not in g[2] for g in GROUPS)]))
shown = lambda b, r: not ix["books"][b - 1]["rows"][r].get("hide")
background = [[b, r] for b, r in static_only if shown(b, r)]

ca = next(s for s in ex[0]["subjects"] if s["title"] == "Current Affairs")
ca["groups"] = [{"title": t, "code": c, "rows": [[6, i] for i in rows], "see": []} for c, t, rows in GROUPS]
if background:
    ca["groups"].append({"title": "Static background – India's relations, UN, IMF/World Bank, global groupings, science awards "
                                  "(not news; read once for context)", "code": "", "rows": background, "see": []})
n = len({tuple(x) for g in ca["groups"] for x in g["rows"]})
ca["sub"] = f"Prelims · 30 marks · {n} sections"
W("exams.json", ex)

for c, _, rows in GROUPS:
    lf = leaves[c]
    old = [tuple(x) for x in lf["rows"]]
    keep_static = [[b, r] for b, r in old if (b, r) in static_only]
    lf["rows"] = [[6, i] for i in rows] + keep_static
W("syllabus.json", syl)

print(f"P4 dropped from {len(dropped)} sections that have their own syllabus line; "
      f"{len(static_only)} static-only sections ({len(background)} shown) kept as background; CA now {n} sections")
for c, t, rows in GROUPS:
    print(" ", t, len(rows))


# --- second step (user's choice: "remove it"): the static background goes too.
#     python3 tools/ca_static_out.py <assets> --drop-background
# Its sections are hidden, their MCQs deleted, except the questions of the full real Group 2 papers, which move to
# the matching news section (so the past papers stay whole). Then place_and_sort.py --sort-only and build_plan_mcq.py.
def drop_background():
    import glob
    ix, syl, ex = J("index.json"), J("syllabus.json"), J("exams.json")
    ST = [(b, ri) for b, book in enumerate(ix["books"][:5], 1) for ri, r in enumerate(book["rows"])
          if r["codes"] and all(c.startswith("P4") or c not in leaves for c in r["codes"]) and any(c.startswith("P4") for c in r["codes"])]
    paper = {i for p in syl["papers"] for i in p["ids"]}
    rel = lambda t: "relations" in t or "border" in t or "neighbourhood" in t or "diplomacy" in t
    def target(b, ri):
        t = ix["books"][b - 1]["rows"][ri]["title"].lower()
        if b == 5: return 42, "P4.1.2"          # awards and honours
        if b == 3: return 73, "P4.1.2"          # national economy
        return (18, "P4.1.1") if rel(t) else (12, "P4.1.1")
    M = {b: J(f"mcq{b}.json") for b in range(1, 7)}
    drop, moved = set(), 0
    for b, ri in ST:
        qs, ss = M[b]["rows"].pop(str(ri), []), M[b]["subs"].pop(str(ri), [])
        r6, lf = target(b, ri)
        sec = (M[6]["subs"].get(str(r6)) or [0])[0]
        for q in qs:
            if q["id"] in paper:
                q["lf"] = lf
                M[6]["rows"].setdefault(str(r6), []).append(q)
                M[6]["subs"].setdefault(str(r6), []).append(sec)
                moved += 1
            else:
                drop.add(q["id"])
        r = ix["books"][b - 1]["rows"][ri]
        r["hide"] = True
    for b, m in M.items():
        W(f"mcq{b}.json", m)
        for r, qs in m["rows"].items():
            ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
    for b, ri in ST:
        ix["books"][b - 1]["rows"][ri]["q"] = 0
    W("index.json", ix)
    ca = next(s for s in ex[0]["subjects"] if s["title"] == "Current Affairs")
    ca["groups"] = [g for g in ca["groups"] if g["code"]]
    n = len({tuple(x) for g in ca["groups"] for x in g["rows"]})
    ca["sub"] = f"Prelims · 30 marks · {n} sections"
    for s in ex[0]["subjects"]:
        for g in s["groups"]:
            g["rows"] = [x for x in g["rows"] if tuple(x) not in ST]
    W("exams.json", ex)
    for s in syl["subjects"]:
        for u in s["units"]:
            for p in u["phrases"]:
                for l in p["leaves"]:
                    l["rows"] = [x for x in l["rows"] if tuple(x) not in ST]
    for p in syl["papers"]:
        p["ids"] = [i for i in p["ids"] if i not in drop]
    W("syllabus.json", syl)
    nl = J("notelinks.json")
    W("notelinks.json", {k: v for k, v in nl.items() if k not in drop})
    W("dups.json", {k: v for k, v in J("dups.json").items() if k not in drop and v not in drop})
    def strip(o):
        if isinstance(o, dict): return {k: strip(v) for k, v in o.items()}
        if isinstance(o, list): return [strip(v) for v in o if not (isinstance(v, str) and v in drop)]
        return o
    for f in ("map.json", "atlas.json", "edition.json"):
        W(f, strip(J(f)))
    for p in sorted(glob.glob(f"{A}/solved/*.json")):
        s = json.load(open(p))
        if any(k in drop for k in s):
            open(p, "w").write(json.dumps({k: v for k, v in s.items() if k not in drop}, ensure_ascii=False, separators=(",", ":")))
    print(f"background: {len(ST)} sections hidden, {len(drop)} MCQs deleted, {moved} real-paper PYQs moved to the news sections; CA {n} sections")


if "--drop-background" in sys.argv:
    drop_background()
