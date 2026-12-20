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

A = sys.argv[1] if len(sys.argv) > 1 else "app/src/group2/assets"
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
