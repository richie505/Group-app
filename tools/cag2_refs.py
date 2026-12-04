#!/usr/bin/env python3
"""After `cag2.py apply`: page references of the rewritten Current Affairs sections (Group 2).
notelinks.json: links of removed MCQs dropped; every MCQ on a page is linked afresh to the line of its new page that
states its answer (best word match; no link when nothing matches). keyterms.json: the old terms of the section that
occur on each new page. empty.json: old page ids of these sections dropped."""
import json, re, sys, os
sys.path.insert(0, os.path.dirname(__file__))
G = "app/src/group2/assets"
J = lambda f: json.load(open(f"{G}/{f}"))
W = lambda f, d: open(f"{G}/{f}", "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))
ROWS = [6, 12, 18, 24, 28, 35, 42, 48, 54, 60, 67, 73, 79, 86, 96, 103, 109, 115]
STOP = set("the a an of in on at to for and or is was were are by with which who whom what when where from as its it "
           "that this these those following correct statement statements consider regarding about india indian recently "
           "news seen year held not only both neither above given below one two three how many".split())
tok = lambda s: [w for w in re.findall(r"[a-z0-9]+", s.lower()) if w not in STOP and len(w) > 1]


def cell(c):
    return "".join(r[0] for r in c) if isinstance(c, list) else str(c)


def lines(sec):
    out = []
    for bi, b in enumerate(sec["b"]):
        if b["k"] == "t":
            for ri, r in enumerate(b["r"]):
                out.append((f"{bi}.{ri}", " ".join(cell(c) for c in r)))
        elif b["k"] != "h":
            out.append((str(bi), cell(b.get("x", ""))))
    return out


book, m = J("book6.json"), J("mcq6.json")
rows = [r for u in book["units"] for r in u["rows"]] if "units" in book else book["rows"]
nl, kt, em = J("notelinks.json"), J("keyterms.json"), J("empty.json")
linked = dropped = 0
for row in ROWS:
    secs = rows[row]["secs"]
    L = [[(ref, set(tok(t))) for ref, t in lines(s)] for s in secs]
    qs, subs = m["rows"][str(row)], m["subs"][str(row)]
    old = {k for k, v in nl.items() if any(x.startswith(f"6:{row}:") for x in v)}
    for k in old:
        nl[k] = [x for x in nl[k] if not x.startswith(f"6:{row}:")]
        if not nl[k]:
            del nl[k]
    for q, s in zip(qs, subs):
        if s < 0 or s >= len(secs) or q["id"].startswith("y"):
            continue
        a = q["a"] if isinstance(q["a"], int) else 0
        ans, stem = set(tok(str(q["o"][a]))), set(tok(q["s"])) | set(tok(q.get("x", "")))
        best, bs = None, 0
        for ref, t in L[s]:
            sc = 3 * len(ans & t) + len(stem & t)
            if sc > bs and (ans & t or len(stem & t) >= 3):
                best, bs = ref, sc
        if best:
            nl.setdefault(q["id"], []).append(f"6:{row}:{s}:{best}")
            linked += 1
        else:
            dropped += 1
    terms = []
    for k in [k for k in kt if k.startswith(f"6:{row}:")]:
        terms += [t for t in kt.pop(k) if t not in terms]
    for si, s in enumerate(secs):
        text = " ".join(t for _, t in lines(s))
        hit = [t for t in sorted(terms, key=len, reverse=True) if re.search(r"(?<!\w)" + re.escape(t) + r"(?!\w)", text)][:6]
        if hit:
            kt[f"6:{row}:{si}"] = hit
    for key in em:
        em[key] = [x for x in em[key] if not x.startswith(f"6:{row}:")]
W("notelinks.json", nl); W("keyterms.json", kt); W("empty.json", em)
print(f"note links: {linked} MCQs linked to a line of their new page, {dropped} without a matching line")
