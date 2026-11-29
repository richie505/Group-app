"""Make "Neither / None of the above" a real answer in the notes-coverage MCQs (4.11).

Input  data/notecov/filler/fN.jsonl, one MCQ per line with "task":
  both_false: a two-statement set; rewrite the stem so BOTH statements are false -> key "Neither 1 nor 2"
              (index "neither"). Output {"id","s","x"} (options and key fixed by the tool).
  replace:    a filler None/Neither option at indexes "replace"; output {"id","o"} with only those changed.
Output data/notecov/filler/fN.out.jsonl.

    python3 tools/notecov_filler.py check fN
    python3 tools/notecov_filler.py apply
"""
import glob, json, os, re, sys

D = "data/notecov/filler"
A = "app/src/group2/assets"
FILL = ("None of the above", "Neither")


def check(n):
    src = {o["id"]: o for o in map(json.loads, filter(str.strip, open(f"{D}/{n}.jsonl")))}
    path = f"{D}/{n}.out.jsonl"
    if not os.path.exists(path):
        return ["no output"], {}
    errs, out = [], {}
    for ln, line in enumerate(open(path), 1):
        if not line.strip():
            continue
        try:
            o = json.loads(line)
            q = src[o["id"]]
        except Exception as e:
            errs.append(f"line {ln}: {e}")
            continue
        if q["task"] == "both_false":
            s, x = o.get("s", ""), o.get("x", "")
            if not (re.search(r"(?m)^\s*1\.", s) and re.search(r"(?m)^\s*2\.", s)):
                errs.append(f"{o['id']}: stem needs statements '1.' and '2.' on their own lines")
                continue
            if s.strip() == q["s"].strip():
                errs.append(f"{o['id']}: stem unchanged")
                continue
            if len(x) < 40:
                errs.append(f"{o['id']}: explanation must say why each statement is false")
                continue
            out[o["id"]] = {"s": s, "x": x, "a": q["neither"]}
        else:
            opts = o.get("o")
            if not isinstance(opts, list) or len(opts) != 4 or len({v.strip().lower() for v in opts}) != 4:
                errs.append(f"{o['id']}: need 4 distinct options")
                continue
            bad = [i for i in range(4) if (i in q["replace"] and (opts[i].startswith(FILL) or not opts[i].strip()))
                   or (i not in q["replace"] and opts[i] != q["o"][i])]
            if bad:
                errs.append(f"{o['id']}: options {bad} wrong (replace only {q['replace']})")
                continue
            out[o["id"]] = {"o": opts}
    miss = set(src) - set(out)
    if miss:
        errs.append(f"{len(miss)} ids missing, e.g. {sorted(miss)[:3]}")
    return errs, out


def apply():
    new = {}
    for f in sorted(glob.glob(f"{D}/f?.jsonl")):
        n = os.path.basename(f)[:-6]
        errs, out = check(n)
        if errs:
            print(f"skip {n}: {errs[:3]}")
            continue
        new.update(out)
    done = 0
    for b in range(1, 7):
        p = f"{A}/mcq{b}.json"
        m = json.load(open(p))
        for qs in m["rows"].values():
            for q in qs:
                if q["id"] in new:
                    q.update(new[q["id"]])
                    q.pop("xs", None)
                    done += 1
        open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    print(f"updated {done} MCQs")


if __name__ == "__main__":
    if sys.argv[1] == "check":
        for n in sys.argv[2:]:
            errs, out = check(n)
            print(f"{n} ok ({len(out)} MCQs)" if not errs else f"{n} FAIL: " + "; ".join(errs[:8]))
    else:
        apply()
