"""Replace filler "None of the above" / "Neither" wrong options in the notes-coverage MCQs (4.11).

Input  data/notecov/filler/fN.jsonl: {"id","s","o","a","x","replace":[option indexes to replace]}
Output data/notecov/filler/fN.out.jsonl: {"id","o":[4 options]} -- only the `replace` indexes change.

    python3 tools/notecov_filler.py check fN
    python3 tools/notecov_filler.py apply
"""
import glob, json, os, sys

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
        opts = o.get("o")
        if not isinstance(opts, list) or len(opts) != 4 or len({x.strip().lower() for x in opts}) != 4:
            errs.append(f"{o['id']}: need 4 distinct options")
            continue
        for i in range(4):
            if i in q["replace"]:
                if opts[i].startswith(FILL) or not opts[i].strip():
                    errs.append(f"{o['id']}: option {i} still a filler")
            elif opts[i] != q["o"][i]:
                errs.append(f"{o['id']}: option {i} must not change")
        out[o["id"]] = opts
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
                    q["o"] = new[q["id"]]
                    done += 1
        open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    print(f"replaced fillers in {done} MCQs")


if __name__ == "__main__":
    if sys.argv[1] == "check":
        for n in sys.argv[2:]:
            errs, out = check(n)
            print(f"{n} ok ({len(out)} MCQs)" if not errs else f"{n} FAIL: " + "; ".join(errs[:8]))
    else:
        apply()
