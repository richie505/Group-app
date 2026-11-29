"""Put checked long explanations (data/pyqlong/jobs/*.out.jsonl that pass tools/pyqlong_check.py) into Group 2:
x (summary), xs (solution), xa (additional information), solved.json (the "Stuck?" worked method), a key where there
was none, a stem cleaned of scan junk (only where it still equals the input). Re-runnable.
    python3 tools/pyqlong_import.py [g2 ap ...]"""
import glob, json, os, subprocess, sys

G = "app/src/group2/assets"
ok = set()
ONLY = tuple(sys.argv[1:])   # job-name prefixes to import (default: all)
for f in sorted(glob.glob("data/pyqlong/jobs/*.out.jsonl")):
    j = os.path.basename(f)[:-len(".out.jsonl")]
    r = subprocess.run([sys.executable, "tools/pyqlong_check.py", j], capture_output=True, text=True).stdout
    if f"{j} ok" in r and (not ONLY or j.startswith(ONLY)):
        ok.add(j)
got, inp = {}, {}
for j in ok:
    for q in json.load(open(f"data/pyqlong/jobs/{j}.json")):
        inp[q["id"]] = q
    for l in open(f"data/pyqlong/jobs/{j}.out.jsonl"):
        if l.strip():
            o = json.loads(l); got[o["id"]] = o
solved = json.load(open(f"{G}/solved.json"))
n = keys = stems = 0
flags = []
for b in range(1, 7):
    p = f"{G}/mcq{b}.json"
    m = json.load(open(p))
    for qs in m["rows"].values():
        for q in qs:
            o = got.get(q["id"])
            if not o:
                continue
            q["x"], q["xs"], q["xa"] = o["x"].strip(), o["xs"], o["xa"]
            solved[q["id"]] = o["solved"]
            n += 1
            if "a" in o and q["a"] < 0:
                q["a"] = o["a"]; q.pop("k", None); keys += 1
            if "now" in o and q["a"] >= 0 and o["now"] != q["a"]:
                q["a"] = o["now"]; keys += 1   # outdated key: the latest answer
            if o.get("o") and q["o"] == inp[q["id"]]["o"] and len(o["o"]) == len(q["o"]):
                q["o"] = o["o"]
            if o.get("s") and q["s"] == inp[q["id"]]["s"]:
                q["s"] = o["s"]; stems += 1
            if o.get("flag"):
                flags.append([q["id"], o["flag"]])
    open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/solved.json", "w").write(json.dumps(solved, ensure_ascii=False, separators=(",", ":")))
json.dump(flags, open("data/pyqlong/flags.json", "w"), ensure_ascii=False, indent=0)
print(f"jobs {len(ok)}, PYQs explained {n}, keys added {keys}, stems cleaned {stems}, doubtful keys flagged {len(flags)}")
