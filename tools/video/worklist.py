#!/usr/bin/env python3
"""The order the Group 2 videos are made in (owner, 26 Dec 2026): every Prelims subject, then every Mains subject, in
the app's order (exams.json); Current Affairs left out completely; each notes page once; empty and hidden pages skipped.

    python3 tools/video/worklist.py <videos repo>   -> <videos repo>/worklist.json
"""
import json, sys

A = "app/src/group2/assets"
ex = json.load(open(f"{A}/exams.json")); ex = ex if isinstance(ex, list) else ex["exams"]
ix = json.load(open(f"{A}/index.json"))
empty = set(json.load(open(f"{A}/empty.json")).get("full", []))  # pages with no notes
books = {}
g2 = [e for e in ex if "Group 2" in e["title"]][0]
subjects = [s for s in g2["subjects"] if s["sub"].startswith("Prelims")] + [s for s in g2["subjects"] if s["sub"].startswith("Mains")]
seen, out = set(), []
for s in subjects:
    if "Current Affairs" in s["title"]: continue
    for g in s["groups"]:
        for b, r in g["rows"]:
            row = ix["books"][b - 1]["rows"][r]
            if row.get("hide"): continue
            if b not in books:
                bk = json.load(open(f"{A}/book{b}.json")); books[b] = [x for u in bk["units"] for x in u["rows"]]
            for si, sec in enumerate(books[b][r]["secs"]):
                key = f"{b}:{r}:{si}"
                if key in seen or key in empty or not sec.get("b"): continue
                seen.add(key)
                out.append({"n": len(out), "key": key, "id": f"g2-{b}-{r}-{si}", "stage": s["sub"].split(" ·")[0], "subject": s["title"],
                            "topic": books[b][r]["title"], "page": sec["t"]})
json.dump(out, open(f"{sys.argv[1]}/worklist.json", "w"), ensure_ascii=False, indent=0)
from collections import Counter
print(len(out), Counter((o["stage"], o["subject"]) for o in out))
