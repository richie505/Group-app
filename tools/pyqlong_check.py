"""Check long-explanation jobs (data/pyqlong/jobs/<job>.json -> <job>.out.jsonl).
    python3 tools/pyqlong_check.py [job ...]   (default: every job with an output)"""
import glob, json, os, re, sys

jobs = sys.argv[1:] or sorted(os.path.basename(f)[:-len(".out.jsonl")] for f in glob.glob("data/pyqlong/jobs/*.out.jsonl"))
bad = 0
for j in jobs:
    src = {q["id"]: q for q in json.load(open(f"data/pyqlong/jobs/{j}.json"))}
    try:
        out = [json.loads(l) for l in open(f"data/pyqlong/jobs/{j}.out.jsonl") if l.strip()]
    except FileNotFoundError:
        print(j, "missing"); bad += 1; continue
    pr = []
    ids = [o.get("id") for o in out]
    if set(ids) != set(src) or len(ids) != len(set(ids)):
        pr.append(f"ids: {len(set(src) - set(ids))} missing, {len(ids) - len(set(ids))} repeated, {len(set(ids) - set(src))} unknown")
    for o in out:
        q = src.get(o.get("id"))
        if not q:
            continue
        i = o["id"]
        if not (20 <= len(o.get("x", "")) <= 500): pr.append(f"{i}: x length")
        xs, xa, so = o.get("xs") or [], o.get("xa") or [], o.get("solved") or {}
        if not 2 <= len(xs) <= 7: pr.append(f"{i}: xs {len(xs)} bullets")
        if not 2 <= len(xa) <= 6: pr.append(f"{i}: xa {len(xa)} bullets")
        for b in xs + xa:
            if b.count("**") % 2: pr.append(f"{i}: unbalanced ** in '{b[:40]}'")
        if not any("**" in b for b in xs): pr.append(f"{i}: no bold in the solution")
        if not (so.get("m") and so.get("s") and so.get("f")) or not str(so["s"][-1]).startswith("->"):
            pr.append(f"{i}: solved needs m, s (ending '-> answer ...'), f")
        if not all(isinstance(k, list) and len(k) == 2 for k in so.get("k", [])): pr.append(f"{i}: k must be [words, signal] pairs")
        if "a" in o and (q["a"] >= 0 or not isinstance(o["a"], int) or not 0 <= o["a"] < len(q["o"])):
            pr.append(f"{i}: 'a' only for a question without a key")
        if "now" in o and (q["a"] < 0 or not isinstance(o["now"], int) or not 0 <= o["now"] < len(q["o"]) or o["now"] == q["a"]):
            pr.append(f"{i}: 'now' must be another option of a keyed question")
        if "o" in o:
            dropped = lambda a, b: bool(a) and (b.startswith(a) or (lambda it: all(ch in it for ch in a))(iter(b)) and len(b) - len(a) <= 25)
            W = lambda s: re.sub(r"\W", "", s).lower()
            if not isinstance(o["o"], list) or len(o["o"]) != len(q["o"]) or not all(dropped(W(x), W(y)) for x, y in zip(o["o"], q["o"])):
                pr.append(f"{i}: cleaned options must keep every word (only junk dropped)")
        if "s" in o:
            # a cleaned stem may only DROP scan junk (stray characters, "42. Ma"): its words in order, at most 25 letters less
            a, b = re.sub(r"\W", "", o["s"]).lower(), re.sub(r"\W", "", q["s"]).lower()
            it = iter(b)
            if not (b.startswith(a) or b.endswith(a)) and (not all(ch in it for ch in a) or len(b) - len(a) > 25):
                pr.append(f"{i}: cleaned stem changes the words")
    bad += bool(pr)
    print(j, "ok" if not pr else pr[:5], f"({len(out)}/{len(src)})")
print("problems:", bad)
