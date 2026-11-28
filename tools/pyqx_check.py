"""Check explanation jobs for the new Group 2 PYQs (data/pyqx/jobs/jNN.json -> jNN.out.jsonl).
    python3 tools/pyqx_check.py [NN ...]"""
import glob, json, os, re, sys

names = sys.argv[1:] or sorted(os.path.basename(f)[1:3] for f in glob.glob("data/pyqx/jobs/j[0-9][0-9].out.jsonl"))
bad = 0
for n in names:
    src = {q["id"]: q for q in json.load(open(f"data/pyqx/jobs/j{n}.json"))}
    try:
        out = [json.loads(l) for l in open(f"data/pyqx/jobs/j{n}.out.jsonl") if l.strip()]
    except FileNotFoundError:
        print(n, "missing"); bad += 1; continue
    pr = []
    ids = [o.get("id") for o in out]
    if set(ids) != set(src) or len(ids) != len(set(ids)):
        pr.append(f"ids: {len(set(src) - set(ids))} missing, {len(ids) - len(set(ids))} repeated, {len(set(ids) - set(src))} unknown")
    for o in out:
        q = src.get(o.get("id"))
        if not q:
            continue
        x = (o.get("x") or "").strip()
        if not (30 <= len(x) <= 450):
            pr.append(f"{o['id']}: explanation length {len(x)}")
        if "a" in o and (q["a"] >= 0 or not isinstance(o["a"], int) or not 0 <= o["a"] < len(q["o"])):
            pr.append(f"{o['id']}: 'a' only for a question without a key, as an option index")
        if re.search(r"\b(option|answer) \(?[a-d1-4]\)? is correct\b", x, re.I) and not re.search(r"[A-Za-z]{4}", x.split("correct")[-1]):
            pass
    bad += bool(pr)
    print(n, "ok" if not pr else pr[:5], f"({len(out)}/{len(src)})")
print("problems:", bad)
