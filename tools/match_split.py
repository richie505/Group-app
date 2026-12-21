#!/usr/bin/env python3
"""Match-the-following MCQs -> one-liners (owner, 19 Dec 2026: "convert all match the following ones ... use the
rocket one-liners ... or convert them into one-liners"; chosen: split each into one-fact MCQs, PYQs too).

Each match MCQ of the Group 2 app (a stem with "match", 2,093 of them) is replaced by one simple MCQ per correct
pair, in the style of the Rocket One-liners app ("Who wrote Nitivakyamrita?" -> Somadeva Suri, with three other
names of the list as the wrong options). A Rocket one-liner that already asks the same fact may be reused.

    python3 tools/match_split.py export           jobs -> data/matchsplit/jobs/<job>.md
    python3 tools/match_split.py find <words>     Rocket one-liners whose question or answer has all the words
    python3 tools/match_split.py check <job>      validate data/matchsplit/out/<job>.jsonl
    python3 tools/match_split.py apply            replace the match MCQs in app/src/group2/assets

An answer line per match MCQ:
    {"from": "<match MCQ id>", "mcqs": [{"s": "...?", "o": ["..", "..", "..", ".."], "a": 2, "x": "..."}, ...]}
    {"from": "<id>", "keep": true, "why": "..."}     only when it cannot be split (not a real match question)
"""
import collections, glob, json, os, re, sys

A = "app/src/group2/assets"
R = "app/src/rocketoneliner/assets"
D = os.environ.get("MATCHSPLIT_DATA", "data/matchsplit")
J = lambda p: json.load(open(p, encoding="utf8"))
W = lambda p, o: open(p, "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
MATCH = re.compile(r"\bmatch(?!es\b)", re.I)
PER_JOB = 110


def flat(t):
    return re.sub(r"\s*\n\s*", " ⏎ ", str(t)).strip()


def matches():
    out = []
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json")
        for r, qs in m["rows"].items():
            for q in qs:
                if MATCH.search(q["s"]):
                    out.append((b, r, q))
    return out


def export():
    os.makedirs(f"{D}/jobs", exist_ok=True)
    os.makedirs(f"{D}/out", exist_ok=True)
    ms = matches()
    jobs = [ms[i:i + PER_JOB] for i in range(0, len(ms), PER_JOB)]
    for k, part in enumerate(jobs):
        lines = [f"# Match MCQs to split, job m{k:02d} ({len(part)})", ""]
        for b, r, q in part:
            ans = "ABCD"[q["a"]] if isinstance(q.get("a"), int) and 0 <= q["a"] < 4 else "?"
            lines.append(f"## {q['id']}  [{(q.get('src') or 'app')[:50]}]")
            lines.append(f"Q: {flat(q['s'])}")
            lines.append("Options: " + " / ".join(f"{'ABCD'[i]}) {flat(o)}" for i, o in enumerate(q.get("o", [])[:4])) + f"  || key {ans}")
            ex = flat(q.get("x", ""))
            xs = " ".join(flat(x) for x in q.get("xs", [])[:6])
            lines.append(f"Explanation: {ex} {xs}".strip())
            lines.append("")
        open(f"{D}/jobs/m{k:02d}.md", "w", encoding="utf8").write("\n".join(lines))
    print(len(ms), "match MCQs,", len(jobs), "jobs")


def find(words):
    ws = [w.lower() for w in words]
    n = 0
    for p in sorted(glob.glob(f"{R}/mcq*.json")):
        for qs in J(p)["rows"].values():
            for q in qs:
                t = (q["s"] + " " + " ".join(q.get("o", []))).lower()
                if all(w in t for w in ws):
                    print(f"{q['s']} -> {q['o'][q['a']]}  |  options: {' / '.join(q['o'])}")
                    n += 1
                    if n >= 20:
                        return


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
            errs.append(f"line {i + 1}: {f} is not a match MCQ of this job"); continue
        seen.add(f)
        if o.get("keep"):
            continue
        qs = o.get("mcqs") or []
        if not 2 <= len(qs) <= 8:
            errs.append(f"{f}: give 2 to 8 one-liners (one per correct pair)")
        for k, q in enumerate(qs):
            opts = q.get("o") or []
            if not q.get("s") or len(opts) != 4 or len({str(x).strip().lower() for x in opts}) != 4:
                errs.append(f"{f} #{k + 1}: needs a question and 4 different options")
            if q.get("a") not in (0, 1, 2, 3):
                errs.append(f"{f} #{k + 1}: a must be 0-3")
            if not q.get("x"):
                errs.append(f"{f} #{k + 1}: needs an explanation x")
            if MATCH.search(q.get("s", "")):
                errs.append(f"{f} #{k + 1}: still a match question")
    miss = want - seen
    if miss:
        errs.append(f"{len(miss)} match MCQs not answered: {sorted(miss)[:5]}")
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
                for k, s in enumerate(new[q["id"]]):
                    nid = f"{q['id']}~{k + 1}"
                    src = q.get("src") or "app"
                    from_ = "" if src in ("app", "rocket", "ca", "?") else f" (a pair of the {src} match question)"
                    nn = {"id": nid, "s": s["s"].strip(), "o": [str(x).strip() for x in s["o"]], "a": s["a"],
                          "x": s["x"].strip() + from_, "lf": q.get("lf", ""), "src": "app", "tg": ["pattern:Direct"]}
                    for k2 in ("ap", "rl", "row"):
                        if k2 in q: nn[k2] = q[k2]
                    nq.append(nn)
                    if subs is not None: ns.append(subs[i])
                    if q["id"] in links: links[nid] = links[q["id"]]
                    ids.append(nid)
                    count += 1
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
    print(f"{len(repl)} match MCQs replaced by {count} one-liners")


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "export": export()
    elif c == "find": find(sys.argv[2:])
    elif c == "check": sys.exit(0 if all(check(j)[0] for j in sys.argv[2:]) else 1)
    elif c == "apply": apply()
