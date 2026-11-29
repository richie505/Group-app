"""Check a PYQ placement-review job (data/pyqplace/pNN.out.jsonl; brief docs/pyqplace-helper.md).
    python3 tools/pyqplace_check.py pNN ...   |   python3 tools/pyqplace_check.py --dir data/pyqsub sNNN ..."""
import json, sys

D = "data/pyqplace"
if sys.argv[1:2] == ["--dir"]:
    D = sys.argv[2]; del sys.argv[1:3]

codes = {l.split("\t")[0] for l in open("data/pyqplace/topics.tsv")}
for j in sys.argv[1:]:
    J = json.load(open(f"{D}/{j}.json"))
    want = {q["id"] for g in J for q in (g["questions"] if "questions" in g else [g])}
    got, pr = {}, []
    try:
        for l in open(f"{D}/{j}.out.jsonl"):
            if l.strip():
                o = json.loads(l); got[o.get("id")] = o.get("to")
    except FileNotFoundError:
        pass
    for i, t in got.items():
        if i not in want: pr.append(f"{i}: not in job")
        elif t != "none" and t not in codes: pr.append(f"{i}: unknown topic {t}")
    miss = want - set(got)
    if miss: pr.append(f"{len(miss)} questions missing")
    print(j, "ok" if not pr else pr[:6], f"({len(got)}/{len(want)})")
