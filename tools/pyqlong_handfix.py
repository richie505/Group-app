"""Hand fixes of Group 2 PYQs found while writing the long explanations (data/pyqlong/handfix.jsonl):
  s  – the whole stem, written out (scan junk that needed words restored);  sr – [old, new] replaced in the stem
  o  – all options (same count);  a – the key (outdated keys get today's answer);  remove – taken out of the app
An option's old text is also replaced in that question's explanation and "Stuck?" steps. Re-runnable.
    python3 tools/pyqlong_handfix.py"""
import json, subprocess, sys

G = "app/src/group2/assets"
fx = {x["id"]: x for x in map(json.loads, open("data/pyqlong/handfix.jsonl")) }
solved = json.load(open(f"{G}/solved.json"))
ix = json.load(open(f"{G}/index.json"))
done, gone = set(), set()


def swap(v, pairs):
    if isinstance(v, str):
        for a, b in pairs:
            if a and a != b:
                v = v.replace(a, b)
        return v
    if isinstance(v, list):
        return [swap(x, pairs) for x in v]
    if isinstance(v, dict):
        return {k: swap(x, pairs) for k, x in v.items()}
    return v


for b in range(1, 7):
    p = f"{G}/mcq{b}.json"
    m = json.load(open(p))
    for r, qs in m["rows"].items():
        subs = m["subs"].get(r) or [-1] * len(qs)
        keep = []
        for q, s in zip(qs, subs):
            x = fx.get(q["id"])
            if x and x.get("remove"):
                gone.add(q["id"]); solved.pop(q["id"], None); continue
            if x:
                if x.get("s"): q["s"] = x["s"]
                if x.get("sr"): q["s"] = q["s"].replace(*x["sr"])
                if x.get("o") and len(x["o"]) == len(q["o"]):
                    pairs = [(a, c) for a, c in zip(q["o"], x["o"]) if a != c]
                    q["o"] = x["o"]
                    for k in ("x", "xs", "xa"):
                        if k in q: q[k] = swap(q[k], pairs)
                    if q["id"] in solved: solved[q["id"]] = swap(solved[q["id"]], pairs)
                if "a" in x:
                    q["a"] = x["a"]; q.pop("k", None)
                done.add(q["id"])
            keep.append((s, q))
        if len(keep) != len(qs):
            m["rows"][r] = [q for _, q in keep]
            if m["subs"].get(r) is not None:
                m["subs"][r] = [s for s, _ in keep]
            ix["books"][b - 1]["rows"][int(r)]["q"] = len(keep)
    open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/solved.json", "w").write(json.dumps(solved, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))
subprocess.run([sys.executable, "tools/place_and_sort.py", "--sort-only"], check=True, capture_output=True)
miss = set(fx) - done - gone
print(f"fixed {len(done)}, removed {len(gone)}" + (f", not found {sorted(miss)}" if miss else ""))
