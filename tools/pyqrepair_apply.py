"""Apply checked PYQ repairs (data/pyqrepair/rNN.out.jsonl, passing tools/pyqrepair_check.py) to Group 2:
new keys with their rewritten explanations, stem/option fixes, corrected facts, removals. Re-runnable (a change is
applied only where the question still matches the job's input). Then run tools/place_and_sort.py --sort-only and
tools/build_plan_mcq.py app/src/group2/assets.
    python3 tools/pyqrepair_apply.py"""
import glob, json, os, subprocess, sys

G = "app/src/group2/assets"
fix, inp = {}, {}
for f in sorted(glob.glob("data/pyqrepair/r*.out.jsonl") + glob.glob("data/pyqrepair/u*.out.jsonl")):
    j = os.path.basename(f)[:-len(".out.jsonl")]
    if "ok" not in subprocess.run([sys.executable, "tools/pyqrepair_check.py", j], capture_output=True, text=True).stdout:
        print(j, "fails the check – skipped"); continue
    for it in json.load(open(f"data/pyqrepair/{j}.json")):
        for q in ([dict(it["q"], id=it["id"])] if "id" in it else it["questions"]):
            inp[q["id"]] = q
    for l in open(f):
        if l.strip():
            o = json.loads(l); fix[o["id"]] = o
solved = json.load(open(f"{G}/solved.json"))
ix = json.load(open(f"{G}/index.json"))
cnt = {"key": 0, "text": 0, "fact": 0, "remove": 0}
log, kept = [], []
for b in range(1, 7):
    p = f"{G}/mcq{b}.json"
    m = json.load(open(p))
    for r, qs in m["rows"].items():
        subs = m["subs"].get(r) or [-1] * len(qs)
        keep = []
        for q, s in zip(qs, subs):
            o = fix.get(q["id"])
            appsc = len(q["id"]) > 1 and q["id"][1].isupper()   # APPSC's own papers (yG.., yM.., yP.., yQ..)
            if o and o["fix"] == "remove" and appsc and not any(w in o["why"].lower() for w in ("knew it", "placeholder")):
                kept.append([q["id"], o["why"]]); o = None   # an APPSC PYQ stays for the owner to decide
            if o and o["fix"] == "remove":
                cnt["remove"] += 1; solved.pop(q["id"], None); log.append([q["id"], "remove", o["why"]]); continue
            if o:
                src = inp[q["id"]]
                if o["fix"] == "key" and q["a"] == src["a"]:
                    q["a"] = o["a"]; q.pop("k", None)
                if "s" in o and q["s"] == src["s"]: q["s"] = o["s"]
                if "o" in o and q["o"] == src["o"]: q["o"] = o["o"]
                for k in ("x", "xs", "xa"):
                    if k in o: q[k] = o[k]
                if "solved" in o: solved[q["id"]] = o["solved"]
                cnt[o["fix"]] += 1
                log.append([q["id"], o["fix"], o["why"]] + ([src["a"], o["a"]] if o["fix"] == "key" else []))
            keep.append((s, q))
        if len(keep) != len(qs):
            m["rows"][r] = [q for _, q in keep]
            if m["subs"].get(r) is not None: m["subs"][r] = [s for s, _ in keep]
            ix["books"][b - 1]["rows"][int(r)]["q"] = len(keep)
    open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/solved.json", "w").write(json.dumps(solved, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))
json.dump(log, open("data/pyqrepair/applied.json", "w"), ensure_ascii=False, indent=0)
json.dump(kept, open("data/pyqrepair/appsc_kept.json", "w"), ensure_ascii=False, indent=0)
print(cnt, "APPSC removals kept for review:", len(kept))
