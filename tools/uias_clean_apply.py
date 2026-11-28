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

# keys of the source that are plainly wrong (checked): muhurta = 48 minutes; igneous (crystals, b) – sedimentary (soft, a)
# – metamorphic (altered in place, c); Dinkar–Rashmirathi, Gupt–Bharat-Bharati, Nirala–Ram Ki Shakti Puja, Mahadevi–Neelkanth
KEYS = {"y014a8db2729": 3, "yadf0d9a2104": 2, "y820f89a6a98": 0}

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
                if q["id"] in KEYS and q["a"] != KEYS[q["id"]]:
                    q["a"] = KEYS[q["id"]]; q.pop("k", None)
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

# Group 2's syllabus screen: each official line's MCQ / PYQ count as shipped
G = "app/src/group2/assets"
qs = [q for b in range(1, 7) for L in json.load(open(f"{G}/mcq{b}.json"))["rows"].values() for q in L]
cnt = {}
for q in qs:
    c = cnt.setdefault(q.get("lf"), [0, 0]); c[0] += 1; c[1] += q["id"].startswith("y")
syl = json.load(open(f"{G}/syllabus.json"))
for sj in syl["subjects"]:
    for u in sj["units"]:
        for ph in u["phrases"]:
            for lf in ph["leaves"]:
                lf["q"], lf["pyq"] = cnt.get(lf["code"], [0, 0])
open(f"{G}/syllabus.json", "w").write(json.dumps(syl, ensure_ascii=False, separators=(",", ":")))
print("group2 syllabus counts:", sum(v[0] for k, v in cnt.items() if k != "x"), "MCQs on official lines")
