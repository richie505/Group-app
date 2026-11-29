"""Notes -> notes-MCQ coverage check for Group 2 (brief: docs/notecov-helper.md).
    python3 tools/notecov.py export          -> data/notecov/cNNN.md (each subsection's notes + its MCQs)
    python3 tools/notecov.py check cNNN ...  -> validates data/notecov/cNNN.out.jsonl
    python3 tools/notecov.py apply           -> files the new MCQs under their subsections"""
import json, sys, glob, hashlib, re, collections
G = "app/src/group2/assets"; D = "data/notecov"
def run(x):
    if isinstance(x, str): return x
    if isinstance(x, list): return "".join(run(y) if not isinstance(y, int) else "" for y in x)
    return ""
def md(blocks):
    out = []
    for bl in blocks or []:
        if not isinstance(bl, dict): continue
        k = bl.get("k")
        if k == "h": out.append("## " + run(bl.get("x", [])))
        elif k == "t":
            if bl.get("h"): out.append("| " + " | ".join(run(c) for c in bl["h"]) + " |")
            for r in bl.get("r", []): out.append("| " + " | ".join(run(c) for c in r) + " |")
        else:
            t = run(bl.get("x", [])) or run([v for kk, v in bl.items() if kk != "k"])
            if t.strip(): out.append("- " + t.strip())
    return "\n".join(out)
def load():
    ix = json.load(open(f"{G}/index.json")); books = {b: json.load(open(f"{G}/mcq{b}.json")) for b in range(1, 7)}
    return ix, books
def export():
    ix, books = load(); units = []
    for b, bk in enumerate(ix["books"], 1):
        R = [r for u in json.load(open(f"{G}/book{b}.json"))["units"] for r in u["rows"]]
        m = books[b]
        for r, row in enumerate(bk["rows"]):
            if row.get("hide"): continue
            qs = m["rows"].get(str(r), []); sb = m["subs"].get(str(r)) or [0] * len(qs)
            for k, s in enumerate(R[r].get("secs") or []):
                notes = md(s.get("b"))
                if len(notes.split()) < 25: continue
                mc = [q for q, kk in zip(qs, sb) if max(kk, 0) == k]
                lines = [f"=== SUB {b}:{r}:{k} | {row['title']} > {s.get('t','')}", "NOTES:", notes, "MCQS ON THIS SUBSECTION:"]
                for q in mc:
                    key = q["o"][q["a"]] if 0 <= q.get("a", -1) < len(q["o"]) else "?"
                    lines.append(f"[{'PYQ' if q.get('rl') else 'Q'}] {q['s'][:220].replace(chr(10),' ')} -> {key[:100]}")
                txt = "\n".join(lines); units.append((f"{b}:{r}:{k}", txt, len(txt.split())))
    jobs, cur, n = [], [], 0
    for u in units:
        cur.append(u); n += u[2]
        if n >= 22000: jobs.append(cur); cur, n = [], 0
    if cur: jobs.append(cur)
    for i, j in enumerate(jobs):
        open(f"{D}/c{i:03d}.md", "w").write("\n\n".join(t for _, t, _ in j) + "\n")
        json.dump([c for c, _, _ in j], open(f"{D}/c{i:03d}.subs.json", "w"))
    print(len(units), "subsections in", len(jobs), "jobs")
def check(j):
    want = json.load(open(f"{D}/{j}.subs.json")); pr = []; got = set(); new = 0
    try: lines = [l for l in open(f"{D}/{j}.out.jsonl") if l.strip()]
    except FileNotFoundError: print(j, "missing output"); return False
    for l in lines:
        try: o = json.loads(l)
        except Exception: pr.append("bad json"); continue
        c = o.get("sub"); got.add(c)
        if c not in want: pr.append(f"{c}: not in job"); continue
        for q in o.get("new", []):
            new += 1
            if not isinstance(q.get("s"), str) or len(q["s"]) < 10: pr.append(f"{c}: bad stem")
            o4 = q.get("o")
            if not (isinstance(o4, list) and len(o4) == 4 and len(set(map(str, o4))) == 4): pr.append(f"{c}: need 4 distinct options")
            if q.get("a") not in (0, 1, 2, 3): pr.append(f"{c}: bad a")
            if not q.get("x"): pr.append(f"{c}: no x")
    miss = set(want) - got
    if miss: pr.append(f"{len(miss)} subsections missing")
    print(j, "ok" if not pr else pr[:6], f"({len(got)}/{len(want)} subs, {new} new MCQs)"); return not pr
def apply():
    ix, books = load(); added = 0
    for f in sorted(glob.glob(f"{D}/c*.out.jsonl")):
        j = f.split("/")[-1][:-10]
        if not check(j): continue
        for l in open(f):
            if not l.strip(): continue
            o = json.loads(l); b, r, k = map(int, o["sub"].split(":")); m = books[b]
            qs = m["rows"].setdefault(str(r), []); sb = m["subs"].setdefault(str(r), [0] * len(qs))
            have = {re.sub(r"\W", "", q["s"].lower())[:80] for q in qs}
            lf = collections.Counter(q.get("lf", "") for q, kk in zip(qs, sb) if kk == k and not q.get("rl")).most_common(1)
            for q in o.get("new", []):
                key = re.sub(r"\W", "", q["s"].lower())[:80]
                if key in have: continue
                have.add(key)
                nq = {"id": "nc" + hashlib.md5((o["sub"] + q["s"]).encode()).hexdigest()[:10], "s": q["s"], "o": q["o"], "a": q["a"], "x": q["x"]}
                if q.get("xa"): nq["xa"] = q["xa"]
                nq["rs"] = "one-liner"; nq["tg"] = ["pattern:Direct"]
                if lf and lf[0][0]: nq["lf"] = lf[0][0]
                qs.append(nq); sb.append(k); added += 1
    for b, m in books.items():
        for r, qs in m["rows"].items(): ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
        open(f"{G}/mcq{b}.json", "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    open(f"{G}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))
    print("added", added)
if __name__ == "__main__":
    c = sys.argv[1]
    if c == "export": export()
    elif c == "check": [check(j) for j in sys.argv[2:]]
    elif c == "apply": apply()
