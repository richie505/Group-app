#!/usr/bin/env python3
"""The two Group 2 content passes for APPSC Complete's own MCQs (the ones Group 2 never had): one-liners
(rules of tools/oneliner_convert.py) and latest facts (rules of tools/outdated_stats.py). Helpers answer in jobs of
45 MCQs; tools/appsc_from_g2.py applies every job that passes its check as its last step.

    python3 tools/appsc_passes.py export          once: data/appsc/jobs.json (job -> MCQ ids, from the BASE content)
    python3 tools/appsc_passes.py job <job>...    write the job's input file data/appsc/jobs/<job>.jsonl
    python3 tools/appsc_passes.py check <job>...  validate the job's two out files
    python3 tools/appsc_passes.py status [n]      jobs done, and the next n to do
    python3 tools/appsc_passes.py updates <job>...  print the job's latest-fact updates for review

Out files: data/appsc/oneliners/out/<job>.jsonl and data/appsc/latest/out/<job>.jsonl (Group 2's formats).
data/appsc/latest/reverted.json lists ids whose update was turned back to keep.
data/appsc/keyfix.jsonl corrects the key or explanation of app MCQs that contradicted each other.
"""
import json, os, re, subprocess, sys
from urllib.parse import urlparse

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import oneliner_convert as ol
import outdated_stats as od

C, G = "app/src/complete/assets", "app/src/group2/assets"
BASE = "aa90637e9"
D = "data/appsc"
ol.D = f"{D}/oneliners"
PER_JOB = 45
ORDER = (6, 3, 2, 5, 4, 1)  # the books whose facts change most come first
MADE = re.compile(r"~o\d+$")
J = ol.J
PYQ = ol.PYQ


def base(p):
    return json.loads(subprocess.run(["git", "show", f"{BASE}:{C}/{p}"], capture_output=True, check=True).stdout)


def needs_oneliner(q):
    return isinstance(q.get("a"), int) and bool(q.get("o")) and bool(
        ol.MULTI.search(q["s"]) or len(q["s"]) > 140 or max(len(str(o)) for o in q["o"]) > 60)


def scope():
    done = set()  # Group 2's MCQs: not ours
    for b in range(1, 7):
        for qs in J(f"{G}/mcq{b}.json")["rows"].values():
            for q in qs:
                done.add(q["id"]); done.add(MADE.sub("", q["id"]))
    for b in ORDER:
        m = base(f"mcq{b}.json")
        for r, qs in m["rows"].items():
            for q in qs:
                if q["id"] not in done and not MADE.search(q["id"]):
                    yield b, int(r), q


def export():
    os.makedirs(D, exist_ok=True)
    ids = [q["id"] for _, _, q in scope()]
    assert len(ids) == len(set(ids))
    jobs = {f"j{k // PER_JOB:04d}": ids[k:k + PER_JOB] for k in range(0, len(ids), PER_JOB)}
    json.dump(jobs, open(f"{D}/jobs.json", "w"), separators=(",", ":"))
    print(len(ids), "MCQs,", len(jobs), "jobs")


def jobs():
    return J(f"{D}/jobs.json")


def write_jobs(names):
    js, nl = jobs(), base("notelinks.json")
    want = {i: n for n in names for i in js[n]}
    got, books = {}, {}
    for b in range(1, 7):
        for r, qs in base(f"mcq{b}.json")["rows"].items():
            for q in qs:
                if q["id"] not in want:
                    continue
                o = {"id": q["id"], "oneliner": needs_oneliner(q), "pyq": PYQ(q), "src": q.get("src", ""),
                     "s": q["s"], "o": q.get("o", []), "a": q.get("a"), "x": q.get("x", "")}
                if q.get("xs"):
                    o["xs"] = q["xs"][:6]
                ref = next((x for x in nl.get(q["id"], []) if x.startswith(f"{b}:")), None)
                if ref:
                    if b not in books:
                        books[b] = base(f"book{b}.json")
                    bk = books[b]
                    o["note"] = od.text_of(bk, ref)
                got[q["id"]] = o
    os.makedirs(f"{D}/jobs", exist_ok=True)
    os.makedirs(f"{ol.D}/jobs", exist_ok=True)
    os.makedirs(f"{ol.D}/out", exist_ok=True)
    os.makedirs(f"{D}/latest/out", exist_ok=True)
    for n in names:
        with open(f"{D}/jobs/{n}.jsonl", "w", encoding="utf8") as f:
            for i in js[n]:
                f.write(json.dumps(got[i], ensure_ascii=False) + "\n")
        with open(f"{ol.D}/jobs/{n}.md", "w") as f:  # the list oneliner_convert.check reads
            f.write("".join(f"## {i}\n" for i in js[n] if got[i]["oneliner"]))


def read_lines(p):
    return [json.loads(l) for l in open(p, encoding="utf8") if l.strip()]


def bad_update(o, q):
    """Why an update line can't be used (None = fine). q: the job's input line."""
    hosts = {urlparse(str(u)).netloc.lower().removeprefix("www.") for u in o.get("sources") or []
             if str(u).startswith("http")}
    if len(hosts) < 2:
        return "needs two sources from two sites"
    if len([h for h in hosts if "wikipedia" not in h]) < 1 or not o.get("year"):
        return "needs a non-Wikipedia source and a year"
    if q["pyq"]:
        t = str(o.get("latest") or "").strip()
        if not t or t.lower().startswith("latest") or len(t) > 400:
            return "PYQ: give one short 'latest' line (not starting with 'Latest')"
    else:
        opts = o.get("o")
        if not (o.get("s") and o.get("x") and isinstance(opts, list) and len(opts) == len(q["o"])
                and len({str(x).strip().lower() for x in opts}) == len(opts) and o.get("a") in range(len(opts))):
            return "app MCQ: give s, o (same number, all different), a, x"
    return None


def check_latest(job):
    p = f"{D}/latest/out/{job}.jsonl"
    if not os.path.exists(p):
        return False, ["no latest file"]
    inp = {q["id"]: q for q in read_lines(f"{D}/jobs/{job}.jsonl")}
    try:
        out = read_lines(p)
    except ValueError as e:
        return False, [f"latest: not JSON ({e})"]
    errs, seen = [], set()
    for o in out:
        i = o.get("id")
        if i not in inp:
            errs.append(f"latest: {i} is not in this job"); continue
        seen.add(i)
        if o.get("action") == "update":
            e = bad_update(o, inp[i])
            if e:
                errs.append(f"latest {i}: {e}")
        elif o.get("action") != "keep" or not o.get("why"):
            errs.append(f"latest {i}: action keep (with why) or update")
    if set(inp) - seen:
        errs.append(f"latest: {len(set(inp) - seen)} MCQs not answered: {sorted(set(inp) - seen)[:5]}")
    return not errs, errs


def check(job, quiet=False):
    if not os.path.exists(f"{D}/jobs/{job}.jsonl"):
        write_jobs([job])
    a, amsg = ol.check(job, quiet=True)
    b, errs = check_latest(job)
    if not quiet:
        print(f"{job}: one-liners {'ok' if a else amsg}; latest {'ok' if b else '; '.join(errs[:10])}")
    return a, b


def done():
    return [n for n in jobs() if os.path.exists(f"{ol.D}/out/{n}.jsonl") and os.path.exists(f"{D}/latest/out/{n}.jsonl")]


def apply():
    """Put the answered jobs into APPSC Complete (after the Group 2 merge in tools/appsc_from_g2.py)."""
    js = jobs()
    names = [n for n in js if os.path.exists(f"{ol.D}/out/{n}.jsonl") or os.path.exists(f"{D}/latest/out/{n}.jsonl")]
    if names:
        write_jobs(names)
    new, upd = {}, {}
    rev = set(J(f"{D}/latest/reverted.json")) if os.path.exists(f"{D}/latest/reverted.json") else set()
    for n in names:
        a, b = check(n, quiet=True)
        if not (a and b):  # a job goes in only when both passes are complete
            print("job skipped (not finished or not ok):", n)
            continue
        if a:
            for o in read_lines(f"{ol.D}/out/{n}.jsonl"):
                if not o.get("keep"):
                    new[o["from"]] = o["mcqs"]
        elif os.path.exists(f"{ol.D}/out/{n}.jsonl"):
            print("one-liners skipped (not ok):", n)
        if b:
            for o in read_lines(f"{D}/latest/out/{n}.jsonl"):
                if o["action"] == "update" and o["id"] not in rev:
                    upd[o["id"]] = o
        elif os.path.exists(f"{D}/latest/out/{n}.jsonl"):
            print("latest skipped (not ok):", n)
    # app MCQs whose key or explanation was wrong: {"id", "a" or "x", optional "mcqs" replacing its one-liners}
    fix = {o["id"]: o for o in read_lines(f"{D}/keyfix.jsonl")} if os.path.exists(f"{D}/keyfix.jsonl") else {}
    links = J(f"{C}/notelinks.json")
    ix = J(f"{C}/index.json")
    count = changed = 0
    notes = []
    for b in range(1, 7):
        m = J(f"{C}/mcq{b}.json")
        for r in list(m["rows"]):
            qs, subs = m["rows"][r], m["subs"].get(r)
            nq, ns = [], []
            for i, q in enumerate(qs):
                u = upd.get(q["id"])
                if u:
                    if PYQ(q):
                        q["x"] = q.get("x", "").rstrip() + f"\n\nLatest ({u['year']}): {u['latest'].strip()}"
                    else:
                        q["s"], q["o"], q["a"], q["x"] = u["s"], u["o"], u["a"], u["x"]
                        for k in ("xs", "xa", "tr"):  # they explain the old wording
                            q.pop(k, None)
                    changed += 1
                    if u.get("note_old") and u.get("note_new"):
                        notes.append((b, q["id"], u["note_old"], u["note_new"]))
                f = fix.get(q["id"])
                if f and not PYQ(q) and not u:  # an update already rewrote it
                    q.update({k: f[k] for k in ("s", "o", "a", "x") if k in f})
                    for k in ("xs", "xa", "tr"):
                        q.pop(k, None)
                    if "mcqs" in f and q["id"] in new:
                        new[q["id"]] = f["mcqs"]
                nq.append(q)
                if subs is not None: ns.append(subs[i])
                keep = PYQ(q)
                for k, s in enumerate(new.get(q["id"], [])):
                    nid = f"{q['id']}~o{k + 1}"
                    from_ = f" (one-liner from the PYQ: {q.get('src', '').split(',')[0][:80]})" if keep else ""
                    nn = {"id": nid, "s": s["s"].strip(), "o": [str(x).strip() for x in s["o"]], "a": s["a"],
                          "x": s["x"].strip() + from_, "lf": q.get("lf", ""), "src": "app", "tg": ["pattern:Direct"]}
                    for k2 in ("ap", "rl", "row"):
                        if k2 in q: nn[k2] = q[k2]
                    nq.append(nn)
                    if subs is not None: ns.append(subs[i])
                    if q["id"] in links: links[nid] = links[q["id"]]
                    count += 1
            m["rows"][r] = nq
            if subs is not None: m["subs"][r] = ns
            ix["books"][b - 1]["rows"][int(r)]["q"] = len(nq)
        od.W(f"{C}/mcq{b}.json", m)
    od.W(f"{C}/notelinks.json", links)
    od.W(f"{C}/index.json", ix)
    nn = apply_notes(notes, links)
    total = sum(x["q"] for bk in ix["books"] for x in bk["rows"])
    print(f"APPSC passes: {count} one-liners added, {changed} MCQs updated, {nn} notes lines updated | total MCQs: {total}")


def apply_notes(notes, links):
    """The notes line an updated MCQ is linked to (as outdated_stats.apply does). The notes are rebuilt from BASE each
    time, so a corrected answer file replaces the line written before."""
    n, books = 0, {b: base(f"book{b}.json") for b in range(1, 7)}
    for b, qid, old, new in notes:
        for ref in links.get(qid, []):
            if not ref.startswith(f"{b}:"):
                continue
            bk = books[b]
            rows = [x for u in bk["units"] for x in u["rows"]]
            _, r, k, pth = ref.split(":")
            bi, *ri = pth.split(".")
            try:
                bl = rows[int(r)]["secs"][int(k)]["b"][int(bi)]
                cells = bl["r"][int(ri[0])] if ri else [bl.get("x", [])]
            except (IndexError, KeyError):
                continue
            if any(new in "".join(x[0] for x in c) for c in cells):
                break
            done_ = False
            for c in cells:
                for run in c:
                    if old in run[0]:
                        run[0] = run[0].replace(old, new, 1); done_ = True; break
                if done_:
                    break
                whole = "".join(x[0] for x in c)
                if old in whole:
                    c[:] = [[whole.replace(old, new, 1), 0]]; done_ = True; break
            if done_:
                n += 1
                break
    for b, bk in books.items():
        od.W(f"{C}/book{b}.json", bk)
    return n


if __name__ == "__main__":
    c, rest = sys.argv[1], sys.argv[2:]
    if c == "export":
        export()
    elif c == "job":
        write_jobs(rest)
    elif c == "check":
        sys.exit(0 if all(all([*check(j)]) for j in rest) else 1)
    elif c == "status":
        d = set(done())
        print(len(d), "of", len(jobs()), "jobs answered; next:", " ".join([n for n in jobs() if n not in d][:int(rest[0]) if rest else 20]))
    elif c == "updates":
        for j in rest:
            inp = {q["id"]: q for q in read_lines(f"{D}/jobs/{j}.jsonl")}
            for o in read_lines(f"{D}/latest/out/{j}.jsonl"):
                if o["action"] == "update":
                    q = inp[o["id"]]
                    print(j, o["id"], "PYQ" if q["pyq"] else "app", "|", q["s"][:90].replace("\n", " "), "| was:",
                          q["o"][q["a"]] if isinstance(q.get("a"), int) and 0 <= q["a"] < len(q["o"]) else "?",
                          "| ->", o.get("latest") or f"{o.get('s')} = {o['o'][o['a']]}")
    elif c == "apply":
        apply()
