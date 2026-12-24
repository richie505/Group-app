"""MCQs that rest on a dated statistic (a rank, production figure, index edition, survey number ...) that may have a
newer edition: find them, let helpers research the latest official figure, then apply.

    python3 tools/outdated_stats.py cands      -> data/outdated/cands_<k>.jsonl (60 a file) + jobs.json
    python3 tools/outdated_stats.py apply      <- data/outdated/out_<k>.jsonl (see data/outdated/PROMPT.md)

An app MCQ is rewritten to the latest figure (stem, options, answer, explanation). A PYQ keeps its stem, options and key
(it is a real paper's question) and gets "Latest (<year>): ..." added to its explanation. The notes line the MCQ is
linked to (notelinks.json) gets the same update where the helper gives the old and new text.
"""
import glob, json, re, sys

A = "app/src/group2/assets"
D = __import__("os").environ.get("OUTDATED_DIR", "data/outdated")
J = lambda p: json.load(open(p, encoding="utf8"))
W = lambda p, o: open(p, "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
YEAR = re.compile(r"\b(19[89]\d|20[01]\d|202[0-3])(-\d{2,4})?\b")
STAT = re.compile(r"\b(rank|ranked|largest|highest|lowest|leading|top|production|producer|produces|share|per ?cent|percentage|%|how many|"
                  r"number of|survey|index|report|gdp|gva|growth|literacy|sex ratio|density|population|area under|output|"
                  r"capacity|installed|reserves|exports?|imports?|consumption|forest cover|tiger|ramsar|estimate|ratio|rate)\b", re.I)
PYQ = lambda q: (q.get("src") or "") not in ("app", "rocket", "ca", "?", "")


def text_of(bk, ref):
    try:
        _, r, k, p = ref.split(":")
        rows = [x for u in bk["units"] for x in u["rows"]]
        b = rows[int(r)]["secs"][int(k)]["b"]
        bi, *ri = p.split(".")
        bl = b[int(bi)]
        if ri:
            return " | ".join("".join(x[0] for x in c) for c in bl["r"][int(ri[0])])
        return "".join(x[0] for x in bl.get("x", []))
    except Exception:
        return ""


def cands():
    nl = J(f"{A}/notelinks.json")
    out = []
    for b in range(1, 7):
        bk = J(f"{A}/book{b}.json")
        m = J(f"{A}/mcq{b}.json")
        for r, qs in m["rows"].items():
            for q in qs:
                s, x = q["s"], q.get("x", "")
                if not (YEAR.search(s) or YEAR.search(x)) or not STAT.search(s):
                    continue
                if re.search(r"census[- ]?2011|2011 census", s + x, re.I) and not re.search(r"20(1[2-9]|2\d)", s):
                    continue  # Census 2011 is still the latest census
                note = next((text_of(bk, ref) for ref in nl.get(q["id"], []) if ref.startswith(f"{b}:")), "")
                out.append({"id": q["id"], "book": b, "row": int(r), "pyq": PYQ(q), "src": q.get("src", ""),
                            "s": s, "o": q["o"], "a": q.get("a"), "x": x, "note": note})
    for f in glob.glob(f"{D}/cands_*.jsonl"):
        __import__("os").remove(f)
    jobs = []
    for k in range(0, len(out), 60):
        n = f"{k // 60:02d}"
        with open(f"{D}/cands_{n}.jsonl", "w") as f:
            for o in out[k:k + 60]:
                f.write(json.dumps(o, ensure_ascii=False) + "\n")
        jobs.append(n)
    json.dump(jobs, open(f"{D}/jobs.json", "w"))
    print(len(out), "candidates in", len(jobs), "files;", sum(o["pyq"] for o in out), "PYQs")


def apply():
    res = {}
    for f in sorted(glob.glob(f"{D}/out_*.jsonl")):
        for l in open(f, encoding="utf8"):
            if l.strip():
                o = json.loads(l); res[o["id"]] = o
    upd = {i: o for i, o in res.items() if o.get("action") == "update"}
    nl = J(f"{A}/notelinks.json")
    nq = nn = 0
    notes = []  # (book, MCQ id, old, new)
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json"); ch = False
        for qs in m["rows"].values():
            for q in qs:
                o = upd.get(q["id"])
                if not o:
                    continue
                if PYQ(q):
                    if o.get("latest") and "Latest:" not in q.get("x", ""):
                        q["x"] = q.get("x", "").rstrip() + f"\n\nLatest: {o['latest']}"; ch = True; nq += 1
                else:
                    if not (isinstance(o.get("o"), list) and len(o["o"]) == len(q["o"]) and o.get("a") in range(len(o["o"])) and o.get("s") and o.get("x")):
                        print("skip (bad MCQ):", q["id"]); continue
                    q["s"], q["o"], q["a"], q["x"] = o["s"], o["o"], o["a"], o["x"]; ch = True; nq += 1
                if o.get("note_old") and o.get("note_new"):
                    notes.append((b, q["id"], o["note_old"], o["note_new"]))
        if ch:
            W(f"{A}/mcq{b}.json", m)
    # the notes line each updated MCQ is linked to: replace inside one run, else rewrite that cell / line as plain text
    for b in range(1, 7):
        mine = [(i, old, new) for bb, i, old, new in notes if bb == b]
        if not mine:
            continue
        bk = J(f"{A}/book{b}.json")
        rows = [x for u in bk["units"] for x in u["rows"]]
        ch = False
        for qid, old, new in mine:
            done = False
            for ref in nl.get(qid, []):
                if done or not ref.startswith(f"{b}:"):
                    continue
                _, r, k, pth = ref.split(":")
                bi, *ri = pth.split(".")
                bl = rows[int(r)]["secs"][int(k)]["b"][int(bi)]
                cells = bl["r"][int(ri[0])] if ri else [bl.get("x", [])]
                for c in cells:
                    for run in c:
                        if old in run[0]:
                            run[0] = run[0].replace(old, new, 1); done = True; break
                    if done:
                        break
                    whole = "".join(x[0] for x in c)
                    if old in whole:
                        c[:] = [[whole.replace(old, new, 1), 0]]; done = True; break
            if done:
                nn += 1; ch = True
            else:
                print("note text not found on the linked line (left as is):", qid, old[:60])
        if ch:
            W(f"{A}/book{b}.json", bk)
    print(f"{len(res)} reviewed, {len(upd)} to update: {nq} MCQs changed, {nn} notes lines updated")


def cands_from(path):
    """Candidates picked elsewhere (a JSON list of {id, book, row, pyq, s, o, a, x}): add the linked notes line and split."""
    import os
    nl = J(f"{A}/notelinks.json")
    out = J(path)
    books = {}
    for o in out:
        bk = books.setdefault(o["book"], J(f"{A}/book{o['book']}.json"))
        o["note"] = next((text_of(bk, ref) for ref in nl.get(o["id"], []) if ref.startswith(f"{o['book']}:")), "")
    os.makedirs(D, exist_ok=True)
    jobs = []
    for k in range(0, len(out), 45):
        n = f"{k // 45:02d}"
        with open(f"{D}/cands_{n}.jsonl", "w") as f:
            for o in out[k:k + 45]:
                f.write(json.dumps(o, ensure_ascii=False) + "\n")
        jobs.append(n)
    json.dump(jobs, open(f"{D}/jobs.json", "w"))
    print(len(out), "candidates in", len(jobs), "files")


def apply_notes():
    """Notes lines that present an old scheme as current: data/<dir>/notes_out.jsonl {"ref", "old", "new"} (one run,
    or the whole cell / line rewritten as plain text when the old text spans runs)."""
    import os
    f = f"{D}/notes_out.jsonl"
    if not os.path.exists(f):
        print("no notes_out.jsonl"); return
    books, n, miss = {}, 0, 0
    for l in open(f, encoding="utf8"):
        if not l.strip():
            continue
        o = json.loads(l)
        if not o.get("old") or not o.get("new"):
            continue
        b, r, k, pth = o["ref"].split(":")
        bk = books.setdefault(int(b), J(f"{A}/book{b}.json"))
        rows = [x for u in bk["units"] for x in u["rows"]]
        bi, *ri = pth.split(".")
        bl = rows[int(r)]["secs"][int(k)]["b"][int(bi)]
        cells = bl["r"][int(ri[0])] if ri else [bl.get("x", [])]
        done = False
        for c in cells:
            for run in c:
                if o["old"] in run[0]:
                    run[0] = run[0].replace(o["old"], o["new"], 1); done = True; break
            if done:
                break
            whole = "".join(x[0] for x in c)
            if o["old"] in whole:
                c[:] = [[whole.replace(o["old"], o["new"], 1), 0]]; done = True; break
        n += done; miss += not done
    for b, bk in books.items():
        W(f"{A}/book{b}.json", bk)
    print(f"notes lines updated {n}, not found {miss}")


if __name__ == "__main__":
    if sys.argv[1] == "cands-from":
        cands_from(sys.argv[2])
    elif sys.argv[1] == "apply-notes":
        apply_notes()
    else:
        {"cands": cands, "apply": apply}[sys.argv[1]]()
