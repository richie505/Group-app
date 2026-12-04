#!/usr/bin/env python3
"""Group 2: proper explanations for the app's own MCQs whose explanation is too thin ("Both statements are correct.").
  jobs            -> data/thinx/tNN_in.md (MCQs with the notes page they are filed on)
  check tNN       -> checks data/thinx/tNN_out.jsonl  ({"id","x"})
  apply           -> writes the new explanations into mcq{b}.json
"""
import json, os, re, sys
sys.path.insert(0, os.path.dirname(__file__))
from notecov import md
G, D = "app/src/group2/assets", "data/thinx"
THIN = re.compile(r"^(Both|All|Only|Neither)\b.{0,40}(correct|true)\.?$")


def thin(q):
    x = q.get("x") or ""
    return not q["id"].startswith("y") and not q.get("xs") and (len(x) < 45 or bool(THIN.match(x)))


def load():
    out = []
    for b in range(1, 7):
        m = json.load(open(f"{G}/mcq{b}.json"))
        for r, qs in m["rows"].items():
            for q, s in zip(qs, m["subs"][r]):
                if thin(q):
                    out.append((b, int(r), s, q))
    return out


def jobs(per=130):
    items = load()
    books = {b: [r for u in json.load(open(f"{G}/book{b}.json"))["units"] for r in u["rows"]] for b in range(1, 7)}
    n = 0
    for k in range(0, len(items), per):
        chunk = items[k:k + per]
        out, ids, pages = [f"# Thin explanations job t{n:02d}: {len(chunk)} MCQs", ""], [], {}
        for b, r, s, q in chunk:
            key = (b, r, s)
            if key not in pages and 0 <= s < len(books[b][r]["secs"]):
                pages[key] = len(pages) + 1
            ids.append(q["id"])
            a = q["a"]
            out.append(f"## {q['id']}  (notes page P{pages.get(key, 0)})")
            out.append(q["s"])
            out += [f"  ({i + 1}) {o}" + ("   <-- correct" if i == a else "") for i, o in enumerate(q["o"])]
            out += [f"  current explanation: {q.get('x') or '(none)'}", ""]
        out += ["", "# Notes pages", ""]
        for (b, r, s), p in pages.items():
            sec = books[b][r]["secs"][s]
            out += [f"## P{p}: {books[b][r].get('t', '')} / {sec['t']}", md(sec["b"])[:9000], ""]
        open(f"{D}/t{n:02d}_in.md", "w").write("\n".join(out) + "\n")
        json.dump(ids, open(f"{D}/t{n:02d}.ids.json", "w"))
        n += 1
    print(n, "jobs,", len(items), "MCQs")


def read(j):
    ids = json.load(open(f"{D}/{j}.ids.json"))
    got, errs = {}, []
    p = f"{D}/{j}_out.jsonl"
    if not os.path.exists(p):
        return ids, {}, ["no output"]
    for ln, line in enumerate(open(p), 1):
        if not line.strip():
            continue
        try:
            o = json.loads(line)
        except Exception as e:
            errs.append(f"line {ln}: bad json"); continue
        x = (o.get("x") or "").strip()
        w = len(x.split())
        if o.get("id") not in ids:
            errs.append(f"line {ln}: unknown id {o.get('id')}")
        elif not (14 <= w <= 75):
            errs.append(f"{o['id']}: {w} words (want 14-75)")
        elif re.search(r"\(\d\)|option \d|\b[a-d]\s*[-–]\s*(?:i{1,3}|iv)\b|\*\*|→|\n", x):
            errs.append(f"{o['id']}: option numbers, codes, bold, arrows or line breaks")
        elif not x.endswith("."):
            errs.append(f"{o['id']}: must end with a full stop")
        else:
            got[o["id"]] = x
    errs += [f"missing {i}" for i in ids if i not in got][:10]
    return ids, got, errs


def check(j):
    ids, got, errs = read(j)
    print(j, "ok" if not errs else "FAIL", f"({len(got)}/{len(ids)})", *errs[:12], sep="\n  " if errs else " ")
    return not errs


def apply():
    new = {}
    for f in sorted(os.listdir(D)):
        if f.endswith(".ids.json"):
            j = f[:-9]
            ids, got, errs = read(j)
            if errs:
                raise SystemExit(f"{j} does not pass")
            new.update(got)
    n = 0
    for b in range(1, 7):
        m = json.load(open(f"{G}/mcq{b}.json"))
        for qs in m["rows"].values():
            for q in qs:
                if q["id"] in new:
                    q["x"] = new[q["id"]]; n += 1
        open(f"{G}/mcq{b}.json", "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    print("explanations rewritten:", n)


if __name__ == "__main__":
    c = sys.argv[1]
    {"jobs": jobs, "apply": apply, "check": lambda: sys.exit(0 if check(sys.argv[2]) else 1)}[c]()
