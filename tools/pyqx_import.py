"""Put the checked explanations of the new Group 2 PYQs (data/pyqx/jobs/jNN.out.jsonl) into the app:
"x" = the explanation; "a" = the answer where the question had no key and the helper was certain (the "k" no-key
mark goes). Questions that already have an explanation are left alone. Flags (a key that looks wrong) are listed.
    python3 tools/pyqx_import.py"""
import glob, json

G = "app/src/group2/assets"
got, flags = {}, []
for f in sorted(glob.glob("data/pyqx/jobs/j[0-9][0-9].out.jsonl")):
    for l in open(f):
        if l.strip():
            o = json.loads(l); got[o["id"]] = o
            if o.get("flag"):
                flags.append((o["id"], o["flag"]))
nx = na = 0
for b in range(1, 7):
    p = f"{G}/mcq{b}.json"
    m = json.load(open(p))
    for qs in m["rows"].values():
        for q in qs:
            o = got.get(q["id"])
            if not o or (q.get("x") or "").strip():
                continue
            q["x"] = o["x"].strip(); nx += 1
            if "a" in o and q["a"] < 0:
                q["a"] = o["a"]; q.pop("k", None); na += 1
    open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
json.dump(flags, open("data/pyqx/flags.json", "w"), ensure_ascii=False, indent=0)
print(f"explanations added {nx}, keys added {na}, keys flagged as doubtful {len(flags)} (data/pyqx/flags.json)")
