"""Apply the PYQ placement review (data/pyqplace/pNN.out.jsonl passing tools/pyqplace_check.py): each PYQ goes to the
topic / subsection chosen; "none" (beyond the Group 2 syllabus) takes it out. Re-runnable. Then run
tools/place_and_sort.py --sort-only and tools/build_plan_mcq.py app/src/group2/assets.
    python3 tools/pyqplace_apply.py"""
import glob, json, os, subprocess, sys

G = "app/src/group2/assets"
to = {}
for f in sorted(glob.glob("data/pyqplace/p*.out.jsonl") + glob.glob("data/pyqsub/s*.out.jsonl") + glob.glob("data/notesub/n*.out.jsonl")):
    j = os.path.basename(f)[:-len(".out.jsonl")]
    if "ok" not in subprocess.run([sys.executable, "tools/pyqplace_check.py", "--dir", os.path.dirname(f), j], capture_output=True, text=True).stdout:
        print(j, "fails the check – skipped"); continue
    for l in open(f):
        if l.strip():
            o = json.loads(l); to[o["id"]] = o["to"]
ix = json.load(open(f"{G}/index.json"))
solved = json.load(open(f"{G}/solved.json"))
books = {b: json.load(open(f"{G}/mcq{b}.json")) for b in range(1, 7)}
moving, kept, gone = [], 0, 0
for b, m in books.items():
    for r, qs in m["rows"].items():
        subs = m["subs"].get(r) or [-1] * len(qs)
        keep = []
        for q, s in zip(qs, subs):
            t = to.get(q["id"])
            if t == "none":
                gone += 1; solved.pop(q["id"], None); continue
            if t and t != f"{b}:{r}:{s}":
                bb, rr, kk = map(int, t.split(":"))
                if (bb, rr) != (b, int(r)) or kk != s:
                    moving.append((bb, rr, kk, q)); continue
            if t: kept += 1
            keep.append((s, q))
        m["rows"][r] = [q for _, q in keep]
        if m["subs"].get(r) is not None: m["subs"][r] = [s for s, _ in keep]
for bb, rr, kk, q in moving:
    m, r = books[bb], str(rr)
    m["rows"].setdefault(r, []).append(q)
    if m["subs"].get(r) is not None or kk > 0 or ix["books"][bb - 1]["rows"][rr].get("sub"):
        m["subs"].setdefault(r, [0] * (len(m["rows"][r]) - 1)).append(max(kk, 0))
for b, m in books.items():
    for r, qs in m["rows"].items(): ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
    open(f"{G}/mcq{b}.json", "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/solved.json", "w").write(json.dumps(solved, ensure_ascii=False, separators=(",", ":")))
print(f"moved {len(moving)}, already right {kept}, out of syllabus {gone}")
