"""Facts that MCQs test but the notes lack (owner, 20 Dec 2026: "the MCQ is not in this note ... solve this").

    python3 tools/factfill.py export        MCQs whose answer is not in their topic's notes -> data/factfill/jobs/f<k>.md
    python3 tools/factfill.py check <job>   validate data/factfill/out/<job>.jsonl
    python3 tools/factfill.py apply         append the new lines to their sections (bullets at the section's end)
Answer lines: {"id": mcq, "have": true} (the notes already say it, in other words), {"id": mcq, "add": "<line>"}
(one short notes line, from the MCQ and its explanation only), or {"id": mcq, "skip": "why"}; last {"done": true}.
New lines go after a section's last block, so existing line references, saved places and links do not move.
"""
import collections, glob, json, os, re, sys
sys.path.insert(0, os.path.dirname(__file__))
from g2_clean import line_refs, rows_of, md5

A = "app/src/group2/assets"
D = "data/factfill"
J = lambda p: json.load(open(p, encoding="utf8"))
norm = lambda t: re.sub(r"[^a-z0-9]+", " ", t.lower()).strip()
STOP = set("the of and in a an to is was by for on at with from which who what as its it are be or".split())
SUBJ = {1: "History", 2: "Polity & Society", 3: "Economy", 4: "Geography", 5: "Science & Tech", 6: "Current Affairs"}
PER = 650  # MCQs per job


def found(ans, txt):
    a = norm(ans)
    if a and a in txt: return True
    w = [x for x in a.split() if x not in STOP and len(x) > 2]
    return bool(w) and sum(x in txt for x in w) / len(w) >= 0.6


def missing():
    ix = J(f"{A}/index.json")
    out = collections.defaultdict(list)  # (b, r, s) -> [q]
    for b in range(1, 7):
        rows = rows_of(J(f"{A}/book{b}.json")); m = J(f"{A}/mcq{b}.json")
        for r, qs in m["rows"].items():
            if ix["books"][b - 1]["rows"][int(r)].get("hide"): continue
            sect = collections.defaultdict(list)
            for ref, k, t, h in line_refs(rows[int(r)]):
                sect[int(ref.split(":")[0])].append(t + " " + h)
            topic = norm(" ".join(" ".join(v) for v in sect.values()))
            for q, s in zip(qs, m["subs"][r]):
                if not (isinstance(q.get("a"), int) and 0 <= q["a"] < len(q["o"])): continue
                ans = q["o"][q["a"]]; al = ans.lower()
                if re.search(r"\b(only|both|all|none|neither|and)\b", al) and re.search(r"\b(1|2|3|i|ii|a|b)\b", al): continue
                if found(ans, topic): continue
                out[(b, int(r), s)].append(q)
    return out


def export():
    os.makedirs(f"{D}/jobs", exist_ok=True); os.makedirs(f"{D}/out", exist_ok=True)
    M = missing()
    rows = {b: rows_of(J(f"{A}/book{b}.json")) for b in range(1, 7)}
    flat = lambda t: re.sub(r"\s*\n\s*", " / ", str(t)).strip()
    jobs, cur, n = [], [], 0
    for key in sorted(M):
        cur.append(key); n += len(M[key])
        if n >= PER: jobs.append(cur); cur, n = [], 0
    if cur: jobs.append(cur)
    for k, keys in enumerate(jobs):
        with open(f"{D}/jobs/f{k:02d}.md", "w", encoding="utf8") as f:
            for b, r, s in keys:
                row = rows[b][r]; sec = row["secs"][s]
                f.write(f"## SECTION {b}:{r}:{s} – {SUBJ[b]} › {row['title'][:70]} › {sec.get('t', '')}\n### Notes\n")
                for ref, kind, t, h in line_refs(row):
                    if ref.split(":")[0] == str(s):
                        f.write(f"- {'(heading) ' if kind == 'h' else ''}{t}\n")
                f.write("### MCQs whose answer the notes may lack\n")
                for q in M[(b, r, s)]:
                    f.write(f"{q['id']} || {flat(q['s'])} || answer: {flat(q['o'][q['a']])} || why: {flat(q.get('x', ''))[:400]}\n")
                f.write("\n")
    print(f"{sum(len(v) for v in M.values())} MCQs in {len(M)} sections; {len(jobs)} jobs")


def job_ids(job):
    ids, sec, cur = set(), {}, None
    for l in open(f"{D}/jobs/{job}.md", encoding="utf8"):
        m = re.match(r"## SECTION (\d+:\d+:\d+)", l)
        if m: cur = m.group(1); continue
        m = re.match(r"^([A-Za-z0-9_~-]+) \|\| ", l)
        if m and cur: ids.add(m.group(1)); sec[m.group(1)] = cur
    return ids, sec


def check(job, quiet=False):
    p = f"{D}/out/{job}.jsonl"
    if not os.path.exists(p): return False, "no answer file"
    ids, _ = job_ids(job)
    errs, seen, done = [], set(), False
    for i, l in enumerate(open(p, encoding="utf8")):
        if not l.strip(): continue
        try: o = json.loads(l)
        except Exception: errs.append(f"line {i+1}: not JSON"); continue
        if o.get("done"): done = True; continue
        if o.get("id") not in ids: errs.append(f"line {i+1}: {o.get('id')} not in job"); continue
        seen.add(o["id"])
        if not (o.get("have") is True or "skip" in o or (isinstance(o.get("add"), str) and 8 <= len(o["add"].strip()) <= 260)):
            errs.append(f"line {i+1}: need have:true, skip, or add (8-260 chars)")
    if ids - seen: errs.append(f"{len(ids - seen)} MCQs unanswered, e.g. {sorted(ids - seen)[:4]}")
    if not done: errs.append('last line must be {"done": true}')
    msg = f"{job} ok ({len(seen)})" if not errs else f"{job}: " + "; ".join(errs[:8])
    if not quiet: print(msg)
    return not errs, msg


def apply():
    adds = collections.defaultdict(list)
    for p in sorted(glob.glob(f"{D}/out/*.jsonl")):
        job = os.path.basename(p)[:-6]
        if not check(job, quiet=True)[0]: print("skipped (not ok):", job); continue
        _, sec = job_ids(job)
        for l in open(p, encoding="utf8"):
            o = json.loads(l) if l.strip() else {}
            if isinstance(o.get("add"), str):
                adds[sec[o["id"]]].append(o["add"].strip())
    n = 0
    for b in range(1, 7):
        path = f"{A}/book{b}.json"; bk = J(path); rows = rows_of(bk); ch = False
        for key, lines in adds.items():
            kb, r, s = map(int, key.split(":"))
            if kb != b: continue
            blocks = rows[r]["secs"][s]["b"]
            have = {norm(json.dumps(x)) for x in blocks}
            for t in dict.fromkeys(lines):
                blocks.append({"k": "b", "x": [[t, 0]]}); n += 1; ch = True
        if ch: open(path, "w", encoding="utf8").write(json.dumps(bk, ensure_ascii=False, separators=(",", ":")))
    print(f"{n} notes lines added to {len(adds)} sections")


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "export": export()
    elif c == "check": sys.exit(0 if all(check(j)[0] for j in sys.argv[2:]) else 1)
    elif c == "apply": apply()
