"""Outdated-MCQ review (data/g2oldq): write the helpers' MCQ fixes, before g2_clean.py apply deletes the "old" ones.

    G2CLEAN_DATA=data/g2oldq python3 tools/g2oldq_fix.py
A fix is {"mcq": id, "why": "fix", "s": new stem?, "note": current fact?}: the stem is replaced, the note is
appended to the explanation ("Update (Dec 2026): ..."). Options and key never change. Writes data/g2oldq/fixed.jsonl.
"""
import glob, json, os, sys

sys.path.insert(0, os.path.dirname(__file__))
import g2_clean as G

fx = {}
for p in sorted(glob.glob(f"{G.D}/out/*.jsonl")):
    job = os.path.basename(p)[:-6]
    if not G.check(job, quiet=True)[0]:
        print("not ok, skipped:", job); continue
    for l in open(p, encoding="utf8"):
        if l.strip():
            o = json.loads(l)
            if o.get("why") == "fix" and "mcq" in o:
                fx[o["mcq"]] = o
n = 0
log = open(f"{G.D}/fixed.jsonl", "w", encoding="utf8")
for b in range(1, 7):
    path = f"{G.A}/mcq{b}.json"
    m = G.J(path)
    hit = False
    for qs in m["rows"].values():
        for q in qs:
            o = fx.get(q["id"])
            if not o:
                continue
            before = q["s"]
            if (o.get("s") or "").strip():
                q["s"] = o["s"].strip()
            if (o.get("note") or "").strip():
                note = o["note"].strip()
                q["x"] = (q.get("x", "").rstrip() + ("\n\n" if q.get("x") else "") + "Update (Dec 2026): " + note).strip()
            log.write(json.dumps({"id": q["id"], "before": before, "s": q["s"], "note": o.get("note", "")}, ensure_ascii=False) + "\n")
            n += 1; hit = True
    if hit:
        G.W(path, m)
print(f"{n} MCQs fixed of {len(fx)} fixes")
