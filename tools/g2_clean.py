#!/usr/bin/env python3
"""Group 2 clean-up (owner, 19 Dec 2026: "the notes and MCQs feel heavy ... keep only what the syllabus asks, even
the PYQs; follow the latest Group 2 pattern; remove outdated MCQs; I want a clean Group 2 app"). Owner's choices:
clear junk (beyond-syllabus, duplicate and disputed-key MCQs); review other states' PYQs and the app's own MCQs and
DELETE those beyond Group 2 (the earlier "PYQs are never removed" rule is lifted for these); trim the notes to the
syllabus depth; Current Affairs: the last 12 months only (news from 1 Dec 2025).

APPSC's own PYQs (every APPSC post) are kept and never reviewed, except that Current Affairs older than the window
goes whatever its source. Data: data/g2clean/.

    python3 tools/g2_clean.py quick                 drop list of the junk -> data/g2clean/drop-quick.jsonl
    python3 tools/g2_clean.py export                review jobs -> data/g2clean/jobs/<job>.md (+ queue.txt)
    python3 tools/g2_clean.py check <job>           validate data/g2clean/out/<job>.jsonl
    python3 tools/g2_clean.py stats                 what the finished jobs drop so far
    python3 tools/g2_clean.py apply                 remove everything dropped from app/src/group2/assets

A job's answer, data/g2clean/out/<job>.jsonl, one JSON object per line:
    {"mcq": "<id>", "why": "state|deep|offsyl|repeat|stale|old"}
    {"line": "<sec>:<block>" or "<sec>:<block>.<table row>", "why": "deep|offsyl|repeat|state|old"}
    {"done": true}                                  last line: the whole job was reviewed
"""
import collections, glob, json, os, re, sys

A = os.environ.get("G2CLEAN_ASSETS", "app/src/group2/assets")
D = os.environ.get("G2CLEAN_DATA", "data/g2clean")
J = lambda p: json.load(open(p, encoding="utf8"))
W = lambda p, o: open(p, "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
MCQ_WHY = {"state", "deep", "offsyl", "repeat", "stale", "old", "static", "fix"}
LINE_WHY = {"deep", "offsyl", "repeat", "state", "old", "static", "fix"}  # fix: rewritten, not dropped (data/g2old)
PER_JOB = 260
CA_BOOK = 6


def runs(r):
    if isinstance(r, str):
        return r
    out = []
    for x in r or []:
        if isinstance(x, list) and x and isinstance(x[0], str):
            out.append(x[0])
        elif isinstance(x, list):
            out.append(runs(x))
    return "".join(out)


def flat(t):
    return re.sub(r"\s*\n\s*", " ⏎ ", str(t)).strip()


def src_kind(q):
    s = q.get("src") or ""
    if s in ("app", "rocket", "", "?"):
        return "app"
    if s == "ca":
        return "app"
    if "APPSC" in s or s.startswith(("Social and Cultural", "General Overview")):
        return "appsc"
    return "other"


def md5(p):
    import hashlib
    return hashlib.md5(open(p, "rb").read()).hexdigest()


def books():
    out = {}
    for b in range(1, 7):
        bk = J(f"{A}/book{b}.json")
        out[b] = bk
    return out


def rows_of(bk):
    return [r for u in bk["units"] for r in u["rows"]]


def line_refs(row):
    """[(ref, kind, text)] of a notes row, in order: "s:b" for a block, "s:b.r" for each table row."""
    out = []
    for si, sec in enumerate(row["secs"]):
        for bi, bl in enumerate(sec["b"]):
            k = bl.get("k")
            if k == "t":
                head = " | ".join(runs(c) for c in bl.get("h", []))
                for ri, tr in enumerate(bl.get("r", [])):
                    out.append((f"{si}:{bi}.{ri}", "t", " | ".join(runs(c) for c in tr), head))
            else:
                out.append((f"{si}:{bi}", k, runs(bl.get("x", [])), ""))
    return out


# ---------------------------------------------------------------- quick: the junk
def quick():
    os.makedirs(D, exist_ok=True)
    dups = J(f"{A}/dups.json")
    out = []
    for b in range(1, 7):
        for r, qs in J(f"{A}/mcq{b}.json")["rows"].items():
            for q in qs:
                if (q.get("lf") or "").startswith("x"):
                    out.append({"mcq": q["id"], "why": "offsyl"})
                elif "disputed" in q.get("tg", []):
                    out.append({"mcq": q["id"], "why": "disputed"})
                elif q["id"] in dups:
                    out.append({"mcq": q["id"], "why": "dup"})
    with open(f"{D}/drop-quick.jsonl", "w") as f:
        for o in out:
            f.write(json.dumps(o) + "\n")
    print(collections.Counter(o["why"] for o in out), len(out))


# ---------------------------------------------------------------- export: the review jobs
def export():
    os.makedirs(f"{D}/jobs", exist_ok=True)
    os.makedirs(f"{D}/out", exist_ok=True)
    ix = J(f"{A}/index.json")
    leaves = {x["leaf"]: x["text"] for x in J("data/g2syl/leaves.json")}
    links = J(f"{A}/notelinks.json")
    quick_ids = {json.loads(l)["mcq"] for l in open(f"{D}/drop-quick.jsonl")}
    bks = books()
    queue = []
    only = os.environ.get("G2CLEAN_ONLY_BOOK")  # a second pass over one book (data/castatic: Current Affairs)
    paper_ids = {i for p in J(f"{A}/syllabus.json").get("papers", []) for i in p["ids"]}
    for b in range(1, 7):
        if only and str(b) not in only.split(","):
            continue
        mq = J(f"{A}/mcq{b}.json")["rows"]
        for ri, row in enumerate(rows_of(bks[b])):
            info = ix["books"][b - 1]["rows"][ri]
            if info.get("hide"):
                continue
            qs = [q for q in mq.get(str(ri), []) if q["id"] not in quick_ids]
            protected = [q for q in qs if src_kind(q) == "appsc"]
            review = [q for q in qs if (src_kind(q) != "appsc" or b == CA_BOOK) and q["id"] not in paper_ids]
            mre = os.environ.get("G2CLEAN_MCQ_RE_B1" if b == 1 else "G2CLEAN_MCQ_RE")
            if os.environ.get("G2CLEAN_NOTES_ONLY"):  # data/g2old: a notes-only pass over candidate lines
                review = []
            mre = os.environ.get("G2CLEAN_MCQ_RE_B1" if b == 1 else "G2CLEAN_MCQ_RE")
            if mre:  # data/g2oldq: an MCQ-only pass over candidate MCQs (APPSC PYQs too)
                rx = re.compile(mre, re.I)
                review = [q for q in qs if rx.search(q["s"] + " " + " ".join(q.get("o", [])))]
                if not review:
                    continue
            # the lines an APPSC PYQ links to are protected (kept whatever)
            plines = set()
            for q in protected:
                for ref in links.get(q["id"], []):
                    p = ref.split(":")
                    if int(p[0]) == b and int(p[1]) == ri:
                        plines.add(":".join(p[2:]))
            leaf_txt = [f"- {c}: {leaves.get(c, '')}" for c in sorted({q.get('lf') for q in qs if q.get('lf')})][:20]
            notes = line_refs(row) if not mre else []
            lre = os.environ.get("G2CLEAN_LINE_RE_B1" if b == 1 else "G2CLEAN_LINE_RE")
            if lre:
                rx = re.compile(lre, re.I)
                notes = [n for n in notes if n[1] == "h" or rx.search(n[2])]
                if not any(n[1] != "h" for n in notes):
                    continue
            head = [f"# Topic {b}:{ri} – {row['title']}", "",
                    "## Official syllabus points this topic serves (APPSC Group 2, 2023 syllabus)",
                    *[f"- {s}" for s in info.get("sub", [])], *leaf_txt, ""]
            g2 = list(dict.fromkeys(flat(q["s"])[:220] for q in protected
                                    if re.search(r"Group-?\s?(II|2)\b", q.get("src", ""))))[:25]
            ref = ["## Level reference: APPSC Group 2 PYQs of this topic (kept; do not list them)"] + \
                  [f"- {t}" for t in g2] + [""]
            chunks = [review[i:i + PER_JOB] for i in range(0, len(review), PER_JOB)] or [[]]
            for k, part in enumerate(chunks):
                job = f"{b}-{ri:03d}-{k}"
                body = list(head) + ref
                if mre:
                    pass
                elif k == 0:
                    body += ["## Notes (one line per reference; [PYQ] = an APPSC PYQ rests on it: never drop it)", ""]
                    cur = None
                    for refid, kind, text, thead in notes:
                        s = refid.split(":")[0]
                        if s != cur:
                            cur = s
                            body.append(f"### Section {s}: {row['secs'][int(s)].get('t', '')}")
                        mark = " [PYQ]" if refid in plines else ""
                        if kind == "h":
                            body.append(f"{refid} (heading) {text}")
                        elif kind == "t":
                            body.append(f"{refid}{mark} {text}" + (f"   〈{thead}〉" if refid.endswith(".0") else ""))
                        else:
                            body.append(f"{refid}{mark} {text}")
                    body.append("")
                else:
                    body += ["## Notes: reviewed in job " + f"{b}-{ri:03d}-0" + " (do not list lines in this job)", ""]
                body.append(f"## MCQs to review ({len(part)})")
                for q in part:
                    opts = " / ".join(f"{'ABCD'[i]}) {flat(o)}" for i, o in enumerate(q.get("o", [])[:4]))
                    ans = "ABCD"[q["a"]] if isinstance(q.get("a"), int) and 0 <= q["a"] < 4 else "?"
                    src = (q.get("src") or "app")[:40]
                    ln = ",".join(":".join(x.split(":")[2:]) for x in links.get(q["id"], []))
                    tag = " [PAPER]" if q["id"] in paper_ids else ""
                    xp = f" || why: {flat(q.get('x', ''))[:300]}" if mre and q.get("x") else ""
                    body.append(f"{q['id']} [{src}]{tag} {flat(q['s'])} || {opts} || ans {ans}" + (f" || lines {ln}" if ln and not mre else "") + xp)
                open(f"{D}/jobs/{job}.md", "w", encoding="utf8").write("\n".join(body) + "\n")
                queue.append((job, len(part), len(notes) if k == 0 else 0))
    W(f"{D}/state.json", {b: md5(f"{A}/book{b}.json") for b in range(1, 7)})
    with open(f"{D}/queue.txt", "w") as f:
        for j, n, l in queue:
            f.write(f"{j}\t{n}\t{l}\n")
    print(len(queue), "jobs;", sum(n for _, n, _ in queue), "MCQs to review;", sum(l for *_, l in queue), "notes lines")


# ---------------------------------------------------------------- check
def job_ids(job):
    ids, lines, kinds = set(), set(), {}
    sect = None
    for l in open(f"{D}/jobs/{job}.md", encoding="utf8"):
        if l.startswith("## MCQs to review"):
            sect = "m"
        elif l.startswith("## Notes (one line"):
            sect = "n"
        elif l.startswith("## "):
            sect = None
        if sect == "m" and re.match(r"^[A-Za-z0-9_~-]+ \[", l):
            ids.add(l.split(" ", 1)[0])
        elif sect == "n" and re.match(r"^\d+:\d+(\.\d+)? ", l):
            ref = l.split(" ", 1)[0]
            lines.add(ref)
            kinds[ref] = "h" if "(heading)" in l else ("p" if "[PYQ]" in l else "x")
    return ids, lines, kinds


def check(job, quiet=False):
    p = f"{D}/out/{job}.jsonl"
    if not os.path.exists(p):
        return False, "no answer file"
    ids, lines, kinds = job_ids(job)
    papers = {l.split(" ", 1)[0] for l in open(f"{D}/jobs/{job}.md", encoding="utf8") if "] [PAPER] " in l}
    errs, done, n = [], False, 0
    for i, l in enumerate(open(p, encoding="utf8")):
        if not l.strip():
            continue
        try:
            o = json.loads(l)
        except Exception:
            errs.append(f"line {i + 1}: not JSON"); continue
        if o.get("done"):
            done = True; continue
        if "mcq" in o:
            if o["mcq"] not in ids: errs.append(f"line {i + 1}: {o['mcq']} is not an MCQ of this job")
            if o.get("why") not in MCQ_WHY: errs.append(f"line {i + 1}: why must be one of {sorted(MCQ_WHY)}")
            if o.get("why") == "fix" and not any(isinstance(o.get(k), str) and o[k].strip() for k in ("s", "note")):
                errs.append(f"line {i + 1}: an MCQ fix needs a new stem in \"s\" and/or a \"note\"")
            if o.get("why") != "fix" and o["mcq"] in papers: errs.append(f"line {i + 1}: {o['mcq']} is [PAPER]: fix it, do not drop it")
        elif "line" in o:
            if o["line"] not in lines: errs.append(f"line {i + 1}: {o['line']} is not a notes line of this job")
            elif kinds[o["line"]] == "h": errs.append(f"line {i + 1}: {o['line']} is a heading (headings go by themselves)")
            elif kinds[o["line"]] == "p" and o.get("why") != "fix": errs.append(f"line {i + 1}: {o['line']} is marked [PYQ]: keep it")
            if o.get("why") not in LINE_WHY: errs.append(f"line {i + 1}: why must be one of {sorted(LINE_WHY)}")
            if o.get("why") == "fix" and not (isinstance(o.get("text"), str) and o["text"].strip()):
                errs.append(f"line {i + 1}: a fix needs the corrected line in \"text\"")
        else:
            errs.append(f"line {i + 1}: needs mcq or line")
        n += 1
    if not done:
        errs.append('last line must be {"done": true}')
    ok = not errs
    msg = f"{job} ok ({n} drops)" if ok else f"{job}: " + "; ".join(errs[:12])
    if not quiet:
        print(msg)
    return ok, msg


def all_drops():
    mcq, lines = {}, collections.defaultdict(dict)
    for l in open(f"{D}/drop-quick.jsonl"):
        o = json.loads(l); mcq[o["mcq"]] = o["why"]
    for p in sorted(glob.glob(f"{D}/out/*.jsonl")):
        job = os.path.basename(p)[:-6]
        if not check(job, quiet=True)[0]:
            print("skipped (not ok):", job); continue
        b, r = int(job.split("-")[0]), int(job.split("-")[1])
        for l in open(p, encoding="utf8"):
            if not l.strip(): continue
            o = json.loads(l)
            if "mcq" in o:
                if o["why"] != "fix": mcq[o["mcq"]] = o["why"]
            elif "line" in o and o["why"] != "fix": lines[(b, r)][o["line"]] = o["why"]
    return mcq, lines


def stats():
    q = [l.split("\t") for l in open(f"{D}/queue.txt")]
    done = [j for j, *_ in q if os.path.exists(f"{D}/out/{j}.jsonl") and check(j, quiet=True)[0]]
    mcq, lines = all_drops()
    rev = sum(int(n) for j, n, _ in q if j in done)
    nl = sum(int(x) for j, _, x in q if j in done)
    print(f"jobs {len(done)}/{len(q)}; MCQs dropped {len(mcq)} ({collections.Counter(mcq.values())}); "
          f"of {rev} reviewed in done jobs; notes lines dropped {sum(len(v) for v in lines.values())} of {nl}")


# ---------------------------------------------------------------- apply
def apply():
    mcq_drop, line_drop = all_drops()
    st = J(f"{D}/state.json")
    for b in range(1, 7):
        if st.get(str(b)) != md5(f"{A}/book{b}.json"):
            gone = [k for k in line_drop if k[0] == b]
            if gone:
                print(f"book {b} changed since export: its notes-line drops are skipped ({len(gone)} topics); re-export it")
                for k in gone:
                    del line_drop[k]
    bks = books()
    links = J(f"{A}/notelinks.json")
    ix = J(f"{A}/index.json")
    # 1. notes: drop lines (table rows, blocks); a heading left with nothing under it goes too; remap the refs
    remap = {}  # (b, r) -> {old "s:b[.t]" -> new or None}
    for (b, r), drops in line_drop.items():
        row = rows_of(bks[b])[r]
        mp = {}
        new_secs = []
        for si, sec in enumerate(row["secs"]):
            blocks = []
            for bi, bl in enumerate(sec["b"]):
                if bl.get("k") == "t":
                    keep = [(ti, tr) for ti, tr in enumerate(bl.get("r", [])) if f"{si}:{bi}.{ti}" not in drops]
                    for ti, _ in enumerate(bl.get("r", [])):
                        mp[f"{si}:{bi}.{ti}"] = None
                    if keep:
                        nb = dict(bl, r=[tr for _, tr in keep])
                        blocks.append((bi, nb, [ti for ti, _ in keep]))
                elif f"{si}:{bi}" in drops:
                    mp[f"{si}:{bi}"] = None
                else:
                    blocks.append((bi, bl, None))
            # headings with nothing under them before the next heading (or the end)
            kept = []
            for i, (bi, bl, tk) in enumerate(blocks):
                if bl.get("k") == "h":
                    nxt = blocks[i + 1][1] if i + 1 < len(blocks) else None
                    if nxt is None or nxt.get("k") == "h":
                        mp[f"{si}:{bi}"] = None
                        continue
                kept.append((bi, bl, tk))
            if not any(bl.get("k") != "h" for _, bl, _ in kept):
                # a section would be left empty: it stays as it was (section numbers must not shift - the visual
                # notes, the parts and saved places point at them)
                kept = [(bi, bl, ([ti for ti, _ in enumerate(bl.get("r", []))] if bl.get("k") == "t" else None))
                        for bi, bl in enumerate(sec["b"])]
                kept_drop = True
            else:
                kept_drop = False
            ns = len(new_secs)
            for nbi, (bi, bl, tk) in enumerate(kept):
                mp[f"{si}:{bi}"] = f"{ns}:{nbi}"
                if tk is not None:
                    for nti, ti in enumerate(tk):
                        mp[f"{si}:{bi}.{ti}"] = f"{ns}:{nbi}.{nti}"
            new_secs.append(dict(sec, b=[bl for _, bl, _ in kept]))
        row["secs"] = new_secs
        remap[(b, r)] = mp
    # 2. (no automatic drop of MCQs whose lines went: many note links are stale - they point at blocks that no
    #    longer exist or at headings - so a link is no evidence of what an MCQ rests on)
    valid = {}
    for b in range(1, 7):
        for ri, row in enumerate(rows_of(J(f"{A}/book{b}.json"))):
            valid[(b, ri)] = {ref for ref, *_ in line_refs(row)}
    # 3. remap note links
    nl = {}
    for qid, refs in links.items():
        if qid in mcq_drop:
            continue
        out = []
        for ref in refs:
            p = ref.split(":")
            key = (int(p[0]), int(p[1]))
            loc = ":".join(p[2:])
            if loc not in valid.get(key, ()):
                continue  # a stale link (no such line): dropped
            if key in remap:
                loc = remap[key].get(loc, loc)
                if loc is None:
                    continue
            out.append(f"{key[0]}:{key[1]}:{loc}")
        if out:
            nl[qid] = out
    # 4. MCQ files, index counts
    removed = collections.Counter()
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json")
        for r in list(m["rows"]):
            before = len(m["rows"][r])
            keep = [i for i, q in enumerate(m["rows"][r]) if q["id"] not in mcq_drop]
            if r in m.get("subs", {}):  # each MCQ's subsection, a list parallel to the row's MCQs
                sub = m["subs"][r]
                assert len(sub) == before, (b, r, len(sub), before)
                m["subs"][r] = [sub[i] for i in keep]
            m["rows"][r] = [m["rows"][r][i] for i in keep]
            removed[b] += before - len(m["rows"][r])
            info = ix["books"][b - 1]["rows"][int(r)]
            info["q"] = len(m["rows"][r])
        for ri, row in enumerate(rows_of(bks[b])):
            ix["books"][b - 1]["rows"][ri]["n"] = len(row["secs"])
        W(f"{A}/mcq{b}.json", m)
        W(f"{A}/book{b}.json", bks[b])
    W(f"{A}/index.json", ix)
    W(f"{A}/notelinks.json", nl)
    # 5. everything else that names MCQ ids
    dups = {k: v for k, v in J(f"{A}/dups.json").items() if k not in mcq_drop and v not in mcq_drop}
    W(f"{A}/dups.json", dups)
    mp = J(f"{A}/map.json")
    for L in mp["layers"]:
        for it in L["i"]:
            if it.get("q"):
                it["q"] = [x for x in it["q"] if x not in mcq_drop]
    W(f"{A}/map.json", mp)
    at = J(f"{A}/atlas.json")
    for kind in at.get("aq", {}).values():
        for name in list(kind):
            kind[name] = [x for x in kind[name] if x not in mcq_drop]
    W(f"{A}/atlas.json", at)
    for p in sorted(glob.glob(f"{A}/solved/*.json")):
        s = J(p)
        W(p, {k: v for k, v in s.items() if k not in mcq_drop})
    # the lists of MCQ ids elsewhere: each built-in Current Affairs update's MCQs, each paper's questions
    ed = J(f"{A}/edition.json")
    for u in ed.get("caUpdates", []):
        if "ids" in u:
            u["ids"] = [x for x in u["ids"] if x not in mcq_drop]
    W(f"{A}/edition.json", ed)
    sy = J(f"{A}/syllabus.json")
    for pp in sy.get("papers", []):
        if "ids" in pp:
            pp["ids"] = [x for x in pp["ids"] if x not in mcq_drop]
    W(f"{A}/syllabus.json", sy)
    if os.path.exists(f"{A}/qmaps.json"):
        qm = J(f"{A}/qmaps.json")
        if isinstance(qm, dict):
            W(f"{A}/qmaps.json", {k: v for k, v in qm.items() if k not in mcq_drop})
    with open(f"{D}/applied.jsonl", "a") as f:
        for k, v in sorted(mcq_drop.items()):
            f.write(json.dumps({"mcq": k, "why": v}) + "\n")
    print("MCQs removed:", dict(removed), sum(removed.values()), collections.Counter(mcq_drop.values()))
    print("notes lines removed:", sum(len(v) for v in line_drop.values()), "in", len(line_drop), "topics")


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "quick": quick()
    elif cmd == "export": export()
    elif cmd == "check":
        ok = all(check(j)[0] for j in sys.argv[2:])
        sys.exit(0 if ok else 1)
    elif cmd == "stats": stats()
    elif cmd == "apply": apply()
