#!/usr/bin/env python3
"""Group 2: the app's own one-line (Direct) MCQs become statement and Assertion-Reason MCQs (owner, 10 Dec 2026).

The facts of a notes page's one-liners are put together in groups (3 -> a three-statement MCQ, 2 -> an
Assertion-Reason or two-statement MCQ; a page with a single one-liner keeps it). Past-paper questions (ids y.., pq..)
and MCQs already in exam patterns are never touched. Helpers write the new MCQs (docs/stmtconv-helper.md).

    python3 tools/stmt_convert.py export          data/stmtconv/j000.in.jsonl ... (groups, ~300 facts a job)
    python3 tools/stmt_convert.py check j000      checks data/stmtconv/j000.out.jsonl
    python3 tools/stmt_convert.py status
    python3 tools/stmt_convert.py apply           replaces the one-liners in app/src/group2/assets
"""
import collections, glob, json, os, re, sys

A = "app/src/group2/assets"
D = "data/stmtconv"
PER_JOB = 300
J = lambda p: json.load(open(p))
W = lambda p, d: open(p, "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))

# McqPattern.classify (app), enough to tell a Direct question
RX_AR = re.compile(r"\bassertion\b.*\breason\b", re.I | re.S)
RX_MATCH = re.compile(r"^\s*(?:match\b|choose the option that correctly matches)|\blist[\s–-]*(?:i|1)\b.*\blist[\s–-]*(?:ii|2)\b", re.I | re.S)
RX_PAIRS = re.compile(r"\bpairs?\b|correctly\s+matched|incorrectly\s+matched|right\s+match", re.I)
RX_ORDER = re.compile(r"chronolog|correct\s+(?:order|sequence)|\barrange\b|ascending|descending|from\s+(?:north|south|east|west)\s+to|sequence\s+of", re.I)
NUM1 = re.compile(r"(?m)^\s*\(?(?:1|i|I)[.)]\s")
NUM2 = re.compile(r"(?m)^\s*\(?(?:2|ii|II)[.)]\s")
STW = re.compile(r"\bstatements?\b", re.I)
HOW = re.compile(r"how\s+many\s+of\s+the\s+above", re.I)
CODE = re.compile(r"\(?([A-Ha-h]|[ivxIVX]{1,4})\)?\s*[-–→]\s*\(?([ivxIVX]{1,4}|[1-8])\)?")


def direct(q):
    s, o = q["s"][:4000], q.get("o") or []
    if RX_AR.search(s) or RX_MATCH.search(s) or sum(1 for x in o if len(CODE.findall(x)) >= 2) >= 2:
        return False
    if RX_PAIRS.search(s) or RX_ORDER.search(s) or HOW.search(s):
        return False
    if NUM1.search(s) and NUM2.search(s):
        return False
    if STW.search(s):
        return False
    return True


def convertible(q):
    return q["id"][:1] in "ncgf" and len(q.get("o") or []) == 4 and q.get("a") in (0, 1, 2, 3) and direct(q)


def groups_of(n):
    """Sizes for n facts: 3s, with a remainder of 1 spread as two 2s; one fact alone stays."""
    if n <= 1:
        return []
    if n % 3 == 0:
        return [3] * (n // 3)
    if n % 3 == 2:
        return [3] * (n // 3) + [2]
    return [3] * (n // 3 - 1) + [2, 2]


def export():
    os.makedirs(D, exist_ok=True)
    out, stats = [], collections.Counter()
    for b in range(1, 7):
        book = J(f"{A}/book{b}.json")
        rows_meta = [r for u in book["units"] for r in u["rows"]]
        m = J(f"{A}/mcq{b}.json")
        for key, qs in m["rows"].items():
            subs = m["subs"].get(key, [])
            by_page = collections.defaultdict(list)
            for q, s in zip(qs, subs):
                if convertible(q):
                    by_page[s].append(q)
            for s, page in by_page.items():
                row = rows_meta[int(key)]
                sec = row["secs"][s]["t"] if s >= 0 and s < len(row["secs"]) else ""
                i = 0
                for k, size in enumerate(groups_of(len(page))):
                    facts = page[i:i + size]
                    i += size
                    stats[size] += 1
                    out.append({
                        "g": f"{b}:{key}:{s}:{k}", "n": size, "topic": f"{row['title']} > {sec}",
                        "facts": [{"id": q["id"], "q": q["s"], "a": q["o"][q["a"]], "x": q.get("x", "")} for q in facts],
                    })
                stats["kept alone"] += len(page) - i
    jobs, cur, n = [], [], 0
    for g in out:
        cur.append(g)
        n += g["n"]
        if n >= PER_JOB:
            jobs.append(cur); cur, n = [], 0
    if cur:
        jobs.append(cur)
    for j, gs in enumerate(jobs):
        with open(f"{D}/j{j:03d}.in.jsonl", "w") as f:
            for g in gs:
                f.write(json.dumps(g, ensure_ascii=False) + "\n")
    facts = sum(g["n"] for g in out)
    print(f"{len(out)} groups ({stats[3]} of 3, {stats[2]} of 2) from {facts} one-liners; {stats['kept alone']} kept alone; {len(jobs)} jobs")


AR_OPTS = ["Both (A) and (R) are true, and (R) is the correct explanation of (A)",
           "Both (A) and (R) are true, but (R) is not the correct explanation of (A)",
           "(A) is true, but (R) is false", "(A) is false, but (R) is true"]


def nums(opt):
    o = opt.lower()
    if re.match(r"\s*neither\b|\s*none\b", o):
        return set()
    if re.match(r"\s*both\b", o) and "and" in o:
        return set(int(x) for x in re.findall(r"\d", o)) or {1, 2}
    if re.match(r"\s*all\b", o):
        return None
    return set(int(x) for x in re.findall(r"\b(\d)\b", o))


def check_one(g, r):
    """Problems with one helper answer for group g; empty when it is right."""
    p = []
    if r.get("g") != g["g"]:
        return ["g mismatch"]
    o, a, s, st = r.get("o"), r.get("a"), r.get("s", ""), r.get("st") or []
    if not isinstance(o, list) or len(o) != 4 or len({x.strip().lower() for x in o}) != 4:
        p.append("need 4 different options")
    if a not in (0, 1, 2, 3):
        p.append("a must be 0-3")
    if not r.get("x") or len(r["x"]) < 40:
        p.append("explanation missing/short")
    kind = r.get("kind")
    if p:
        return p
    if kind == "ar":
        if g["n"] != 2:
            p.append("A-R only for 2 facts")
        if not re.search(r"Assertion \(A\):", s) or not re.search(r"Reason \(R\):", s):
            p.append("stem needs 'Assertion (A):' and 'Reason (R):' lines")
        if [x.strip() for x in o] != AR_OPTS:
            p.append("A-R options must be the standard four, in order")
        t = {lab: v for lab, v, _ in st}
        if set(t) != {"A", "R"}:
            p.append("st must label A and R")
        else:
            want = {(True, True): (0, 1), (True, False): (2,), (False, True): (3,)}.get((t["A"] == "T", t["R"] == "T"))
            if want is None:
                p.append("A and R false together is not allowed (no option)")
            elif a not in want:
                p.append(f"answer {a} does not fit A={t['A']} R={t['R']}")
    elif kind == "st":
        n = g["n"]
        lines = re.findall(r"(?m)^\s*(\d)\.\s", s)
        if lines != [str(i) for i in range(1, n + 1)]:
            p.append(f"stem needs statements numbered 1..{n} on their own lines")
        t = {lab: v for lab, v, _ in st}
        if set(t) != {str(i) for i in range(1, n + 1)}:
            p.append("st must label every statement")
            return p
        neg = re.search(r"\bnot\s+correct\b|\bincorrect\b|\bNOT\b", s.split("\n")[-1] if "\n" in s else s)
        target = {int(k) for k, v in t.items() if (v == "F" if neg else v == "T")}
        got = nums(o[a])
        if got is None:
            got = set(range(1, n + 1))
        if got != target:
            p.append(f"answer '{o[a]}' does not match the statements marked {'F' if neg else 'T'}: {sorted(target)}")
        if not target and not any(nums(x) == set() for x in o):
            p.append("no statement is the answer, but no 'None'/'Neither' option")
        for x in o:
            v = nums(x)
            if v is not None and any(k > n for k in v):
                p.append(f"option '{x}' names a statement that is not there")
    else:
        p.append("kind must be st or ar")
    for lab, v, phrase in st:
        if v not in ("T", "F"):
            p.append("st truth must be T or F")
        if phrase and phrase.lower() not in s.lower():
            p.append(f"deciding phrase '{phrase}' is not in the stem")
    return p


def check(job):
    gs = [json.loads(l) for l in open(f"{D}/{job}.in.jsonl")]
    path = f"{D}/{job}.out.jsonl"
    if not os.path.exists(path):
        print(f"{job}: no output"); return False
    rs = {}
    for l in open(path):
        if l.strip():
            r = json.loads(l); rs[r.get("g")] = r
    bad = 0
    for g in gs:
        r = rs.get(g["g"])
        p = ["missing"] if r is None else check_one(g, r)
        if p:
            bad += 1
            if bad <= 15:
                print(f"  {g['g']}: {'; '.join(p)}")
    print(f"{job}: {len(gs) - bad}/{len(gs)} ok" + ("" if bad else " - ok"))
    return bad == 0


def status():
    ins = sorted(glob.glob(f"{D}/j*.in.jsonl"))
    done = [p for p in ins if os.path.exists(p.replace(".in.", ".out."))]
    print(f"{len(done)}/{len(ins)} jobs have output")


def apply():
    new_of = {}   # old id -> new id
    made = {}     # group -> new question
    trap = J(f"{A}/trapmarks.json")
    for p in sorted(glob.glob(f"{D}/j*.in.jsonl")):
        out = p.replace(".in.", ".out.")
        rs = {json.loads(l)["g"]: json.loads(l) for l in open(out) if l.strip()}
        for l in open(p):
            g = json.loads(l)
            r = rs[g["g"]]
            assert not check_one(g, r), (g["g"], check_one(g, r))
            nid = g["facts"][0]["id"] + "s"
            for f in g["facts"]:
                new_of[f["id"]] = nid
            made[g["g"]] = (nid, r)
            trap[nid] = {"t": [], "q": [], "st": [[lab, v, ph] for lab, v, ph in r["st"]]}
    for old in new_of:
        trap.pop(old, None)
    total = 0
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json")
        for key, qs in m["rows"].items():
            subs = m["subs"][key]
            nq, ns = [], []
            for q, s in zip(qs, subs):
                nid = new_of.get(q["id"])
                if nid is None:
                    nq.append(q); ns.append(s); continue
                if q["id"] + "s" != nid:
                    continue  # folded into the group's first fact's place
                g = next(k for k, (i, _) in made.items() if i == nid) if False else None
                r = made_by_id[nid]
                kind = "Assertion–Reason" if r["kind"] == "ar" else "Statements"
                nq.append({"id": nid, "s": r["s"], "o": r["o"], "a": r["a"], "x": r["x"], "tg": [f"pattern:{kind}"],
                           "lf": q.get("lf", ""), "src": "app", "tq": "statements" if r["kind"] == "st" else "assertion-reason"})
                ns.append(s)
            m["rows"][key], m["subs"][key] = nq, ns
            total += len(nq)
        W(f"{A}/mcq{b}.json", m)
    W(f"{A}/trapmarks.json", trap)
    # files that point at MCQ ids: to the MCQ that now holds the fact
    for name in ("notelinks.json", "unmerged.json"):
        d = J(f"{A}/{name}")
        if name == "notelinks.json":
            nd = {}
            for k, v in d.items():
                nk = new_of.get(k, k)
                nd[nk] = sorted(set(nd.get(nk, [])) | set(v))
            d = nd
        else:
            d = {k: list(dict.fromkeys(new_of.get(i, i) for i in v)) for k, v in d.items()}
        W(f"{A}/{name}", d)
    ed = J(f"{A}/edition.json")
    for u in ed.get("caUpdates", []):
        u["ids"] = list(dict.fromkeys(new_of.get(i, i) for i in u["ids"]))
    W(f"{A}/edition.json", ed)
    # topic counts
    ix = J(f"{A}/index.json")
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json")
        for i, r in enumerate(ix["books"][b - 1]["rows"]):
            r["q"] = len(m["rows"].get(str(i), []))
    W(f"{A}/index.json", ix)
    print(f"{len(new_of)} one-liners -> {len(made)} MCQs; MCQs now {total}")


made_by_id = {}

if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "export":
        export()
    elif cmd == "check":
        ok = check(sys.argv[2])
        sys.exit(0 if ok else 1)
    elif cmd == "status":
        status()
    elif cmd == "apply":
        # index the helpers' answers by new id for apply()
        for p in sorted(glob.glob(f"{D}/j*.in.jsonl")):
            rs = {json.loads(l)["g"]: json.loads(l) for l in open(p.replace(".in.", ".out.")) if l.strip()}
            for l in open(p):
                g = json.loads(l)
                made_by_id[g["facts"][0]["id"] + "s"] = rs[g["g"]]
        apply()
