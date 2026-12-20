"""MCQs for notes sections that have none (owner, 20 Dec 2026: "for this no MCQ, so fill what are like this").

    python3 tools/gapfill.py export        sections with notes and no MCQs -> data/gapfill/jobs/g<k>.md
    python3 tools/gapfill.py check <job>   validate data/gapfill/out/<job>.jsonl
    python3 tools/gapfill.py apply         add the MCQs to their sections (mcq<b>.json, subs, notelinks, index)
then place_and_sort.py --sort-only and build_plan_mcq.py.

Answer lines: {"sec": "<b>:<row>:<sec>", "s": stem, "o": [4 options], "a": 0-3, "x": explanation,
"line": "<sec>:<block>[.<row>]" (the notes line it rests on)} or {"sec": ..., "skip": "why"}; last {"done": true}.
Every section of the job must be answered (MCQs or a skip).
"""
import collections, glob, hashlib, json, os, re, sys

sys.path.insert(0, os.path.dirname(__file__))
from g2_clean import line_refs, rows_of

A = "app/src/group2/assets"
D = "data/gapfill"
J = lambda p: json.load(open(p, encoding="utf8"))
W = lambda p, o: open(p, "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
SUBJ = {1: "History", 2: "Polity & Society", 3: "Economy", 4: "Geography", 5: "Science & Tech", 6: "Current Affairs"}
PER = 30  # sections per job


def gaps():
    ix = J(f"{A}/index.json")
    out = []
    for b in range(1, 7):
        rows = rows_of(J(f"{A}/book{b}.json"))
        m = J(f"{A}/mcq{b}.json")
        for ri, r in enumerate(rows):
            if ix["books"][b - 1]["rows"][ri].get("hide"):
                continue
            have = collections.Counter(m["subs"].get(str(ri), []))
            refs = line_refs(r)
            for si, s in enumerate(r["secs"]):
                L = [x for x in refs if x[0].split(":")[0] == str(si)]
                body = [x for x in L if x[1] != "h"]
                if have[si] == 0 and body and not any(x[2].startswith("No MCQ notes here") for x in body):
                    out.append((b, ri, si, r["title"], s.get("t", ""), L))
    return out


def export():
    os.makedirs(f"{D}/jobs", exist_ok=True); os.makedirs(f"{D}/out", exist_ok=True)
    G = gaps()
    for k in range(0, len(G), PER):
        job = f"g{k // PER:02d}"
        with open(f"{D}/jobs/{job}.md", "w", encoding="utf8") as f:
            for b, ri, si, rt, st, L in G[k:k + PER]:
                f.write(f"## SECTION {b}:{ri}:{si} – {SUBJ[b]} › {rt} › {st}\n")
                for ref, kind, t, h in L:
                    f.write(f"{ref} {'(heading) ' if kind == 'h' else ''}{t}" + (f"   〈{h}〉" if kind == "t" and ref.endswith('.0') else "") + "\n")
                f.write("\n")
    print(f"{len(G)} sections; {sum(len([x for x in L if x[1] != 'h']) for *_, L in G)} lines; {(len(G) + PER - 1) // PER} jobs")


def job_secs(job):
    secs, lines = [], collections.defaultdict(set)
    cur = None
    for l in open(f"{D}/jobs/{job}.md", encoding="utf8"):
        m = re.match(r"## SECTION (\d+:\d+:\d+)", l)
        if m:
            cur = m.group(1); secs.append(cur)
        elif cur and re.match(r"^\d+:\d+(\.\d+)? ", l):
            lines[cur].add(l.split(" ", 1)[0])
    return secs, lines


def check(job, quiet=False):
    p = f"{D}/out/{job}.jsonl"
    if not os.path.exists(p):
        return False, "no answer file"
    secs, lines = job_secs(job)
    errs, done, seen, n = [], False, set(), 0
    for i, l in enumerate(open(p, encoding="utf8")):
        if not l.strip(): continue
        try: o = json.loads(l)
        except Exception: errs.append(f"line {i+1}: not JSON"); continue
        if o.get("done"): done = True; continue
        s = o.get("sec")
        if s not in secs: errs.append(f"line {i+1}: sec {s} not in job"); continue
        seen.add(s)
        if "skip" in o: continue
        if not (isinstance(o.get("o"), list) and len(o["o"]) == 4 and len({x.strip().lower() for x in o["o"]}) == 4):
            errs.append(f"line {i+1}: need 4 distinct options")
        if o.get("a") not in (0, 1, 2, 3): errs.append(f"line {i+1}: a must be 0-3")
        if not str(o.get("s", "")).strip() or not str(o.get("x", "")).strip(): errs.append(f"line {i+1}: s and x needed")
        if o.get("line") not in lines[s]: errs.append(f"line {i+1}: line {o.get('line')} is not a notes line of {s}")
        n += 1
    miss = [s for s in secs if s not in seen]
    if miss: errs.append(f"sections not answered: {miss[:6]}")
    if not done: errs.append('last line must be {"done": true}')
    msg = f"{job} ok ({n} MCQs)" if not errs else f"{job}: " + "; ".join(errs[:10])
    if not quiet: print(msg)
    return not errs, msg


def apply():
    ix = J(f"{A}/index.json")
    links = J(f"{A}/notelinks.json")
    leaves = {lf["code"] for s in J(f"{A}/syllabus.json")["subjects"] for u in s["units"] for p in u["phrases"] for lf in p["leaves"]}
    M = {b: J(f"{A}/mcq{b}.json") for b in range(1, 7)}
    add = collections.Counter()
    for p in sorted(glob.glob(f"{D}/out/*.jsonl")):
        job = os.path.basename(p)[:-6]
        if not check(job, quiet=True)[0]:
            print("skipped (not ok):", job); continue
        for l in open(p, encoding="utf8"):
            if not l.strip(): continue
            o = json.loads(l)
            if o.get("done") or "skip" in o: continue
            b, r, s = map(int, o["sec"].split(":"))
            m = M[b]
            rowq = m["rows"].setdefault(str(r), [])
            subs = m["subs"].setdefault(str(r), [])
            lfs = collections.Counter(q.get("lf") for q in rowq if q.get("lf") and q.get("lf") != "x")
            codes = [c for c in ix["books"][b - 1]["rows"][r].get("codes", []) if c in leaves]
            lf = lfs.most_common(1)[0][0] if lfs else (codes[0] if codes else "x")
            qid = "gf" + hashlib.md5((o["sec"] + o["s"]).encode()).hexdigest()[:11]
            q = {"id": qid, "s": o["s"].strip(), "o": [x.strip() for x in o["o"]], "a": o["a"], "x": o["x"].strip(),
                 "lf": lf, "src": "app", "tg": ["pattern:Direct"]}
            rowq.append(q); subs.append(s)
            links[qid] = [f"{b}:{r}:{o['line']}"]
            add[b] += 1
    for b, m in M.items():
        W(f"{A}/mcq{b}.json", m)
        for r, qs in m["rows"].items():
            ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
    W(f"{A}/index.json", ix); W(f"{A}/notelinks.json", links)
    print("added", dict(add), sum(add.values()))


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "export": export()
    elif c == "check": sys.exit(0 if all(check(j)[0] for j in sys.argv[2:]) else 1)
    elif c == "apply": apply()
