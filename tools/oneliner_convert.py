#!/usr/bin/env python3
"""All MCQs as one-liners (owner, 24 Dec 2026: "convert all mcqs and pyqs into oneliners", short like "Which 1829
regulation abolished Sati in Bengal?" -> Bengal Sati Regulation; chosen: PYQs kept as asked plus one-liners made from
them, app MCQs converted outright).

    python3 tools/oneliner_convert.py export        jobs -> data/oneliners/jobs/<job>.md
    python3 tools/oneliner_convert.py check <job>   validate data/oneliners/out/<job>.jsonl
    python3 tools/oneliner_convert.py apply         app MCQs replaced, PYQs kept with their one-liners after them

An answer line per MCQ:
    {"from": "<id>", "mcqs": [{"s": "...?", "o": ["..", "..", "..", ".."], "a": 2, "x": "..."}, ...]}
    {"from": "<id>", "keep": true, "why": "..."}     only when it is already a short one-fact question
"""
import collections, glob, json, os, re, sys

A = "app/src/group2/assets"
R = "app/src/rocketoneliner/assets"
D = os.environ.get("ONELINER_DATA", "data/oneliners")
J = lambda p: json.load(open(p, encoding="utf8"))
W = lambda p, o: open(p, "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
MULTI = re.compile(r"\n\s*(1|I|a|i)[.)]|statement|Assertion|Match|List[- ]I|correctly matched|chronological|arrange", re.I)
PYQ = lambda q: (q.get("src") or "") not in ("app", "rocket", "ca", "?", "")
MAX_S, MAX_O = 120, 45
PER_JOB = 120


def flat(t):
    return re.sub(r"\s*\n\s*", " ⏎ ", str(t)).strip()


def matches():
    """Not yet one-liners: statement / match / order MCQs, or a long question or option."""
    out = []
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json")
        for r, qs in m["rows"].items():
            for q in qs:
                if not isinstance(q.get("a"), int) or not q.get("o"):
                    continue
                if MULTI.search(q["s"]) or len(q["s"]) > 140 or max(len(str(o)) for o in q["o"]) > 60:
                    out.append((b, r, q))
    return out


def export():
    os.makedirs(f"{D}/jobs", exist_ok=True)
    os.makedirs(f"{D}/out", exist_ok=True)
    ms = matches()
    jobs = [ms[i:i + PER_JOB] for i in range(0, len(ms), PER_JOB)]
    for k, part in enumerate(jobs):
        lines = [f"# MCQs to turn into one-liners, job o{k:02d} ({len(part)})", ""]
        for b, r, q in part:
            ans = "ABCDE"[q["a"]] if 0 <= q["a"] < 5 else "?"
            lines.append(f"## {q['id']}  [{'PYQ ' + (q.get('src') or '')[:50] if PYQ(q) else 'app'}]")
            lines.append(f"Q: {flat(q['s'])}")
            lines.append("Options: " + " / ".join(f"{'ABCDE'[i]}) {flat(o)}" for i, o in enumerate(q.get("o", [])[:5])) + f"  || key {ans}")
            ex = flat(q.get("x", ""))
            xs = " ".join(flat(x) for x in q.get("xs", [])[:6])
            lines.append(f"Explanation: {ex} {xs}".strip())
            lines.append("")
        open(f"{D}/jobs/o{k:02d}.md", "w", encoding="utf8").write("\n".join(lines))
    print(len(ms), "MCQs,", len(jobs), "jobs")


def job_ids(job):
    return [l[3:].split()[0] for l in open(f"{D}/jobs/{job}.md", encoding="utf8") if l.startswith("## ")]


def check(job, quiet=False):
    p = f"{D}/out/{job}.jsonl"
    if not os.path.exists(p):
        return False, "no answer file"
    want = set(job_ids(job))
    seen, errs = set(), []
    for i, l in enumerate(open(p, encoding="utf8")):
        if not l.strip():
            continue
        try:
            o = json.loads(l)
        except Exception:
            errs.append(f"line {i + 1}: not JSON"); continue
        f = o.get("from")
        if f not in want:
            errs.append(f"line {i + 1}: {f} is not an MCQ of this job"); continue
        seen.add(f)
        if o.get("keep"):
            continue
        qs = o.get("mcqs") or []
        if not 1 <= len(qs) <= 8:
            errs.append(f"{f}: give 1 to 8 one-liners")
        for k, q in enumerate(qs):
            opts = q.get("o") or []
            if not q.get("s") or len(opts) != 4 or len({str(x).strip().lower() for x in opts}) != 4:
                errs.append(f"{f} #{k + 1}: needs a question and 4 different options")
            if q.get("a") not in (0, 1, 2, 3):
                errs.append(f"{f} #{k + 1}: a must be 0-3")
            if not q.get("x"):
                errs.append(f"{f} #{k + 1}: needs an explanation x")
            if MULTI.search(q.get("s", "")) or len(q.get("s", "")) > MAX_S or any(len(str(x)) > MAX_O for x in opts):
                errs.append(f"{f} #{k + 1}: not a one-liner (question <= {MAX_S} chars, options <= {MAX_O}, one fact)")
    miss = want - seen
    if miss:
        errs.append(f"{len(miss)} MCQs not answered: {sorted(miss)[:5]}")
    ok = not errs
    msg = f"{job} ok ({len(seen)} done)" if ok else f"{job}: " + "; ".join(errs[:10])
    if not quiet:
        print(msg)
    return ok, msg


def apply():
    new = {}
    for p in sorted(glob.glob(f"{D}/out/*.jsonl")):
        job = os.path.basename(p)[:-6]
        if not check(job, quiet=True)[0]:
            print("skipped (not ok):", job); continue
        for l in open(p, encoding="utf8"):
            if l.strip():
                o = json.loads(l)
                if not o.get("keep"):
                    new[o["from"]] = o["mcqs"]
    links = J(f"{A}/notelinks.json")
    repl = {}
    count = 0
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json")
        for r in list(m["rows"]):
            qs, subs = m["rows"][r], m["subs"].get(r)
            nq, ns = [], []
            for i, q in enumerate(qs):
                if q["id"] not in new:
                    nq.append(q)
                    if subs is not None: ns.append(subs[i])
                    continue
                ids = []
                keep = PYQ(q)  # a PYQ stays as asked in the paper; its one-liners follow it
                if keep:
                    nq.append(q)
                    if subs is not None: ns.append(subs[i])
                for k, s in enumerate(new[q["id"]]):
                    nid = f"{q['id']}~o{k + 1}"
                    src = q.get("src") or "app"
                    from_ = f" (one-liner from the PYQ: {src.split(',')[0][:80]})" if keep else ""
                    nn = {"id": nid, "s": s["s"].strip(), "o": [str(x).strip() for x in s["o"]], "a": s["a"],
                          "x": s["x"].strip() + from_, "lf": q.get("lf", ""), "src": "app", "tg": ["pattern:Direct"]}
                    for k2 in ("ap", "rl", "row"):
                        if k2 in q: nn[k2] = q[k2]
                    nq.append(nn)
                    if subs is not None: ns.append(subs[i])
                    if q["id"] in links: links[nid] = links[q["id"]]
                    ids.append(nid)
                    count += 1
                if not keep:
                    links.pop(q["id"], None)
                    repl[q["id"]] = ids
            m["rows"][r] = nq
            if subs is not None: m["subs"][r] = ns
        W(f"{A}/mcq{b}.json", m)
    W(f"{A}/notelinks.json", links)
    ix = J(f"{A}/index.json")
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json")
        for r, qs in m["rows"].items():
            ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
    W(f"{A}/index.json", ix)

    def sub_ids(lst):
        out = []
        for x in lst:
            out += repl.get(x, [x])
        return out
    mp = J(f"{A}/map.json")
    for L in mp["layers"]:
        for it in L["i"]:
            if it.get("q"): it["q"] = sub_ids(it["q"])
    W(f"{A}/map.json", mp)
    at = J(f"{A}/atlas.json")
    for kind in at.get("aq", {}).values():
        for name in list(kind): kind[name] = sub_ids(kind[name])
    W(f"{A}/atlas.json", at)
    ed = J(f"{A}/edition.json")
    for u in ed.get("caUpdates", []):
        if "ids" in u: u["ids"] = sub_ids(u["ids"])
    W(f"{A}/edition.json", ed)
    sy = J(f"{A}/syllabus.json")
    for pp in sy.get("papers", []):
        if "ids" in pp: pp["ids"] = sub_ids(pp["ids"])
    W(f"{A}/syllabus.json", sy)
    dups = {k: v for k, v in J(f"{A}/dups.json").items() if k not in repl and v not in repl}
    W(f"{A}/dups.json", dups)
    for p in sorted(glob.glob(f"{A}/solved/*.json")):
        s = J(p)
        if any(k in repl for k in s):
            W(p, {k: v for k, v in s.items() if k not in repl})
    with open(f"{D}/applied.jsonl", "w") as f:
        for k, v in sorted(repl.items()):
            f.write(json.dumps({"from": k, "to": v}) + "\n")
    print(f"{len(new)} MCQs done: {len(repl)} app MCQs replaced, {len(new) - len(repl)} PYQs kept; {count} one-liners added")


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "export": export()
    elif c == "check": sys.exit(0 if all(check(j)[0] for j in sys.argv[2:]) else 1)
    elif c == "apply": apply()
