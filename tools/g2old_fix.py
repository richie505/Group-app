"""Outdated-notes review (data/g2old): write the helpers' "fix" lines into the notes, before g2_clean.py apply.

    G2CLEAN_DATA=data/g2old python3 tools/g2old_fix.py
A fix is {"line": "<sec>:<block>[.<row>]", "why": "fix", "text": "..."} in data/g2old/out/<b>-<row>-<k>.jsonl. A
table row's text gives its cells separated by " | " (same count, else the fix is skipped and reported); any other
block's text replaces the block's text. Formatting (bold) of a fixed line is not kept. The line references do not
change, so the export's md5 guard (state.json) is refreshed afterwards for g2_clean.py apply.
"""
import glob, json, os, sys

sys.path.insert(0, os.path.dirname(__file__))
import g2_clean as G

fixes, skipped, n = {}, [], 0
for p in sorted(glob.glob(f"{G.D}/out/*.jsonl")):
    job = os.path.basename(p)[:-6]
    if not G.check(job, quiet=True)[0]:
        print("not ok, skipped:", job); continue
    b, r = int(job.split("-")[0]), int(job.split("-")[1])
    for l in open(p, encoding="utf8"):
        if l.strip():
            o = json.loads(l)
            if o.get("why") == "fix":
                fixes.setdefault(b, []).append((r, o["line"], o["text"].strip(), job))

st = G.J(f"{G.D}/state.json")
for b, fx in fixes.items():
    path = f"{G.A}/book{b}.json"
    if st.get(str(b)) != G.md5(path):
        print(f"book {b} changed since export: fixes skipped"); continue
    bk = G.J(path)
    rows = G.rows_of(bk)
    for r, ref, text, job in fx:
        s, rest = ref.split(":")
        bi, _, ti = rest.partition(".")
        bl = rows[r]["secs"][int(s)]["b"][int(bi)]
        if ti:
            tr = bl["r"][int(ti)]
            cells = [c.strip() for c in text.split(" | ")]
            if len(cells) != len(tr):
                skipped.append((job, ref, f"{len(cells)} cells for {len(tr)}: {text}")); continue
            bl["r"][int(ti)] = [[[c, 0]] for c in cells]
        else:
            bl["x"] = [[text, 0]]
        n += 1
    G.W(path, bk)
    st[str(b)] = G.md5(path)
G.W(f"{G.D}/state.json", st)
with open(f"{G.D}/fixed.jsonl", "w", encoding="utf8") as f:
    for b, fx in fixes.items():
        for r, ref, text, job in fx:
            f.write(json.dumps({"job": job, "line": ref, "text": text}, ensure_ascii=False) + "\n")
print(f"{n} lines fixed; {len(skipped)} skipped")
for x in skipped:
    print("  skipped", *x)
