"""Review the notes-vs-MCQ conflicts flagged by the coverage run (4.11). Brief: docs/notecov-conflict-helper.md

    python3 tools/notecov_conflicts.py export [jobs=6]  -> data/notecov/conflicts/kN.md + kN.json
    python3 tools/notecov_conflicts.py check kN
    python3 tools/notecov_conflicts.py apply            -> fixes notes, fixes non-PYQ keys, tags wrong PYQs "disputed"

Answer per conflict, data/notecov/conflicts/kN.out.jsonl:
  {"n":3,"verdict":"notes_wrong"|"mcq_wrong"|"both_wrong"|"no_conflict","why":"...",
   "notes_fix":[{"old":"exact text in the notes","new":"corrected text"}],   # notes_wrong / both_wrong
   "mcq_id":"...","mcq_fix":{"a":2} or {"o":[4],"a":1} , "mcq_x":"new explanation"}  # mcq_wrong / both_wrong
For a PYQ the key is never changed: it is tagged "disputed" and mcq_x (if given) is appended to xa.
"""
import glob, json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from notecov import md

G = "app/src/group2/assets"
D = "data/notecov/conflicts"
V = {"notes_wrong", "mcq_wrong", "both_wrong", "no_conflict"}


def conflicts():
    out = []
    for f in sorted(glob.glob("data/notecov/c[0-9][0-9][0-9].out.jsonl")):
        for line in open(f):
            if not line.strip():
                continue
            try:
                o = json.loads(line)
            except Exception:
                continue
            for c in o.get("conflict") or []:
                out.append((o["sub"], c))
    return out


def export(jobs=6):
    os.makedirs(D, exist_ok=True)
    cs = conflicts()
    books, rows = {}, {}
    for b in range(1, 7):
        books[b] = json.load(open(f"{G}/mcq{b}.json"))
        rows[b] = [r for u in json.load(open(f"{G}/book{b}.json"))["units"] for r in u["rows"]]
    parts = []
    for n, (sub, c) in enumerate(cs):
        b, r, k = map(int, sub.split(":"))
        m = books[b]
        qs, sb = m["rows"].get(str(r), []), m["subs"].get(str(r), [])
        secs = rows[b][r].get("secs") or []
        sec = secs[k] if k < len(secs) else {}
        lines = [f"=== CONFLICT {n} | SUB {sub} | {rows[b][r].get('title','')} > {sec.get('t','')}",
                 f"FLAGGED: {c}", "NOTES:", md(sec.get("b"))[:6000], "MCQS ON THIS SUBSECTION:"]
        for q, kk in zip(qs, sb):
            if kk != k or q["id"].startswith("nc"):
                continue
            o = " | ".join(f"{'*' if i == q['a'] else ''}{chr(65 + i)}. {x}" for i, x in enumerate(q["o"]))
            lines.append(f"[{q['id']}{' PYQ ' + q['rl'] if q.get('rl') else ''}] {q['s'][:400]} || {o}")
        parts.append((n, "\n".join(lines)))
    sz = (len(parts) + jobs - 1) // jobs
    for j in range(jobs):
        chunk = parts[j * sz:(j + 1) * sz]
        open(f"{D}/k{j}.md", "w").write("\n\n".join(t for _, t in chunk) + "\n")
        json.dump([n for n, _ in chunk], open(f"{D}/k{j}.json", "w"))
    json.dump(cs, open(f"{D}/all.json", "w"), ensure_ascii=False)
    print(f"{len(cs)} conflicts in {jobs} jobs")


def notes_strings(b):
    return json.dumps(json.load(open(f"{G}/book{b}.json")), ensure_ascii=False)


def check(j, quiet=False):
    want = json.load(open(f"{D}/{j}.json"))
    cs = json.load(open(f"{D}/all.json"))
    path = f"{D}/{j}.out.jsonl"
    if not os.path.exists(path):
        return ["no output"], []
    ids = {}
    for b in range(1, 7):
        for qs in json.load(open(f"{G}/mcq{b}.json"))["rows"].values():
            for q in qs:
                ids[q["id"]] = (b, q)
    texts = {b: notes_strings(b) for b in range(1, 7)}
    errs, got, out = [], set(), []
    for ln, line in enumerate(open(path), 1):
        if not line.strip():
            continue
        try:
            o = json.loads(line)
            n = int(o["n"])
        except Exception as e:
            errs.append(f"line {ln}: {e}")
            continue
        got.add(n)
        if n not in want:
            errs.append(f"{n}: not in job")
            continue
        v = o.get("verdict")
        if v not in V or not o.get("why"):
            errs.append(f"{n}: verdict and why needed")
            continue
        b = int(cs[n][0].split(":")[0])
        if v in ("notes_wrong", "both_wrong"):
            fx = o.get("notes_fix") or []
            if not fx:
                errs.append(f"{n}: notes_fix needed")
            for f in fx:
                old = json.dumps(f.get("old", ""), ensure_ascii=False)[1:-1]
                if not f.get("old") or old not in texts[b] or not f.get("new"):
                    errs.append(f"{n}: notes_fix old text not found in book{b}: {str(f.get('old'))[:50]}")
        if v in ("mcq_wrong", "both_wrong"):
            qid = o.get("mcq_id")
            if qid not in ids:
                errs.append(f"{n}: mcq_id {qid} not found")
                continue
            q = ids[qid][1]
            if not q.get("rl"):
                fx = o.get("mcq_fix") or {}
                opts = fx.get("o", q["o"])
                if fx.get("a") not in (0, 1, 2, 3) or len(opts) != 4 or len(set(opts)) != 4:
                    errs.append(f"{n}: mcq_fix needs a (0-3) and, if given, 4 distinct options")
        out.append(o)
    miss = set(want) - got
    if miss:
        errs.append(f"{len(miss)} conflicts without a line: {sorted(miss)[:6]}")
    return errs, out


def apply():
    cs = json.load(open(f"{D}/all.json"))
    res = []
    for f in sorted(glob.glob(f"{D}/k?.json")):
        j = os.path.basename(f)[:-5]
        errs, out = check(j)
        if errs:
            print(f"skip {j}: {errs[:3]}")
            continue
        res += out
    books = {b: json.load(open(f"{G}/book{b}.json")) for b in range(1, 7)}
    mcqs = {b: json.load(open(f"{G}/mcq{b}.json")) for b in range(1, 7)}
    byid = {q["id"]: q for b in mcqs for qs in mcqs[b]["rows"].values() for q in qs}
    cnt = {"notes": 0, "key": 0, "disputed": 0, "ok": 0}
    log = []

    def fix_runs(node, old, new):
        if isinstance(node, str):
            return node.replace(old, new), old in node
        if isinstance(node, list):
            hit = False
            for i, x in enumerate(node):
                node[i], h = fix_runs(x, old, new)
                hit |= h
            return node, hit
        if isinstance(node, dict):
            hit = False
            for k in node:
                node[k], h = fix_runs(node[k], old, new)
                hit |= h
            return node, hit
        return node, False

    for o in res:
        sub, c = cs[o["n"]]
        b = int(sub.split(":")[0])
        v = o["verdict"]
        log.append(f"{o['n']}\t{sub}\t{v}\t{o['why']}")
        if v == "no_conflict":
            cnt["ok"] += 1
        if v in ("notes_wrong", "both_wrong"):
            for f in o["notes_fix"]:
                _, hit = fix_runs(books[b], f["old"], f["new"])
                cnt["notes"] += hit
        if v in ("mcq_wrong", "both_wrong"):
            q = byid[o["mcq_id"]]
            if q.get("rl"):
                q["tg"] = sorted(set(q.get("tg", [])) | {"disputed"})
                if o.get("mcq_x"):
                    xa = q.get("xa") or []
                    xa = xa if isinstance(xa, list) else [xa]
                    q["xa"] = xa + ["⚠ Disputed: " + o["mcq_x"]]
                cnt["disputed"] += 1
            else:
                fx = o["mcq_fix"]
                if "o" in fx:
                    q["o"] = fx["o"]
                q["a"] = fx["a"]
                if o.get("mcq_x"):
                    q["x"] = o["mcq_x"]
                    q.pop("xs", None)
                cnt["key"] += 1
    for b in range(1, 7):
        open(f"{G}/book{b}.json", "w").write(json.dumps(books[b], ensure_ascii=False, separators=(",", ":")))
        open(f"{G}/mcq{b}.json", "w").write(json.dumps(mcqs[b], ensure_ascii=False, separators=(",", ":")))
    open(f"{D}/review.tsv", "w").write("\n".join(log) + "\n")
    print(f"{len(res)} reviewed: notes fixed {cnt['notes']}, MCQ keys fixed {cnt['key']}, "
          f"PYQs tagged disputed {cnt['disputed']}, no real conflict {cnt['ok']}")


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "export":
        export(*map(int, sys.argv[2:]))
    elif cmd == "check":
        for j in sys.argv[2:]:
            errs, out = check(j)
            print(f"{j} ok ({len(out)} conflicts)" if not errs else f"{j} FAIL: " + "; ".join(errs[:8]))
    elif cmd == "apply":
        apply()
