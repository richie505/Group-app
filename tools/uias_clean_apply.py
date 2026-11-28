"""Apply the hand cleanup of the newly added Unlock IAS PYQs (data/uiasclean_*.jsonl, made from
data/uiasclean_todo.jsonl) to Complete, Group 1 and Group 2:
  remove  – questions that need a figure, maths / reasoning / English-language questions, broken ones, and the extra
            ids in REMOVE below: taken out of their row (and its subsection list); the row counts in index.json and
            the plan (tools/build_plan_mcq.py) are rebuilt
  repair  – layout repairs of stem / options (only where the question still equals the flagged original)
    python3 tools/uias_clean_apply.py"""
import glob, json, re, subprocess, sys

# a TNPSC physics question filed under the Gurjara-Pratiharas (no subsection, off-syllabus "x")
REMOVE = {"y16570ad1079": "misfiled off-syllabus physics question"}

norm = lambda t: re.sub(r"\n\s*\n+", "\n", t).strip()
todo = {}
for l in open("data/uiasclean_todo.jsonl"):
    x = json.loads(l); todo[x["id"]] = (norm(x["s"]), x["o"])
rem, fix = dict(REMOVE), {}
for f in sorted(glob.glob("data/uiasclean_[0-9].jsonl")):
    for l in open(f):
        x = json.loads(l)
        if x.get("remove"):
            rem[x["id"]] = x.get("why", "")
        elif not x.get("ok") and (x.get("s") or x.get("o")):
            fix[x["id"]] = x
for app in ("complete", "group1", "group2"):
    A = f"app/src/{app}/assets"
    ix = json.load(open(f"{A}/index.json"))
    nr = nf = 0
    for b in range(1, 7):
        p = f"{A}/mcq{b}.json"
        m = json.load(open(p))
        for r, qs in m["rows"].items():
            subs = m["subs"].get(r) or [-1] * len(qs)
            keep = [(s, q) for s, q in zip(subs, qs) if q["id"] not in rem]
            if len(keep) != len(qs):
                nr += len(qs) - len(keep)
                m["rows"][r] = [q for _, q in keep]
                if m["subs"].get(r) is not None:
                    m["subs"][r] = [s for s, _ in keep]
                ix["books"][b - 1]["rows"][int(r)]["q"] = len(keep)
            for q in m["rows"][r]:
                x = fix.get(q["id"])
                if x and q["id"] in todo and (norm(q["s"]), q["o"]) == todo[q["id"]]:
                    if x.get("o") and len(x["o"]) != len(q["o"]):
                        continue
                    if x.get("s"): q["s"] = x["s"]
                    if x.get("o"): q["o"] = x["o"]
                    nf += 1
        json.dump(m, open(p, "w"), ensure_ascii=False, separators=(",", ":"))
    open(f"{A}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))
    subprocess.run([sys.executable, "tools/build_plan_mcq.py", A], check=True, capture_output=True)
    print(app, "removed", nr, "repaired", nf)
