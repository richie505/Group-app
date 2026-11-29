"""Check a PYQ repair job's output (data/pyqrepair/rNN.out.jsonl, brief: docs/pyqrepair-helper.md).
    python3 tools/pyqrepair_check.py rNN ..."""
import json, sys

for j in sys.argv[1:]:
    src = {}
    for it in json.load(open(f"data/pyqrepair/{j}.json")):
        for q in ([dict(it["q"], id=it["id"])] if "id" in it else it["questions"]):
            src[q["id"]] = q
    pr, n = [], 0
    try:
        lines = [json.loads(l) for l in open(f"data/pyqrepair/{j}.out.jsonl") if l.strip()]
    except FileNotFoundError:
        lines = []
    for o in lines:
        n += 1
        i, q, f = o.get("id"), src.get(o.get("id")), o.get("fix")
        if not q: pr.append(f"{i}: not in the job"); continue
        if f not in ("key", "text", "fact", "remove") or not o.get("why"): pr.append(f"{i}: fix/why missing"); continue
        opts = o.get("o", q["o"])
        if "o" in o and len(o["o"]) != len(q["o"]): pr.append(f"{i}: options count changed")
        if f == "key":
            a = o.get("a")
            if not isinstance(a, int) or not 0 <= a < len(opts) or a == q["a"]: pr.append(f"{i}: bad new key"); continue
            if not all(k in o for k in ("x", "xs", "xa", "solved")): pr.append(f"{i}: key change needs x, xs, xa, solved")
        if "solved" in o:
            a = o.get("a", q["a"])
            st = (o["solved"] or {}).get("s") or []
            if not st or not str(st[-1]).startswith(f"-> answer ({a + 1})"):
                pr.append(f"{i}: last solved step must be '-> answer ({a + 1}) ...'")
        if f == "text" and not ("s" in o or "o" in o): pr.append(f"{i}: text fix needs s or o")
        if f == "fact" and not any(k in o for k in ("x", "xs", "xa", "solved")): pr.append(f"{i}: fact fix needs a field")
    print(j, "ok" if not pr else pr[:6], f"({n} changes)")
