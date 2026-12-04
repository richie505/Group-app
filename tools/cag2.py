"""Group 2 Current Affairs at exam level (4.16): rewritten sections -> the app. Brief: docs/cag2-helper.md.

    python3 tools/cag2.py check r006 ...     validates data/cag2/rNNN_out.md + rNNN_map.json
    python3 tools/cag2.py mcqjobs            after all 18 pass: data/cag2/qNNN_in.md (new pages + the section's MCQs to file)
    python3 tools/cag2.py qcheck q006a ...   validates data/cag2/<job>_out.jsonl
    python3 tools/cag2.py apply              book6.json, mcq6.json, index.json (then place_and_sort --sort-only, build_plan_mcq)

Rewritten section (markdown): "# title", "### Subsection", "## Heading", "| a | b |" table rows (first row =
header), "- bullet", "> exam angle", **bold**. "### MOVE <row>: <topic>" blocks at the end go to that section as
extra subsections. MCQ filing answers: {"id","sub": new subsection number or -1,"keep": true|false}; PYQs are
always kept (sub -1 when no page holds their fact); own MCQs kept only when a page still states their answer.
"""
import glob, json, os, re, sys

G = "app/src/group2/assets"
D = "data/cag2"
BOLD = re.compile(r"(\*\*.+?\*\*)")


def vis_rows():
    ix = json.load(open(f"{G}/index.json"))["books"][5]["rows"]
    return [i for i, r in enumerate(ix) if not r.get("hide")]


def runs(t):
    out = []
    for part in BOLD.split(t.strip()):
        if part:
            out.append([part[2:-2], 1] if part.startswith("**") and part.endswith("**") and len(part) > 4 else [part, 0])
    return out or [["", 0]]


def cells(line):
    return [c.strip() for c in line.strip().strip("|").split("|")]


def parse(path):
    """-> (title, [(subsection title, blocks)], [(target row, title, blocks)])"""
    title, subs, moves, cur, table = "", [], [], None, None

    def flush_table():
        nonlocal table
        if table and cur is not None:
            head, rows = table[0], table[1:]
            if rows:
                cur[1].append({"k": "t", "h": [runs(c) for c in head], "r": [[runs(c) for c in r] for r in rows]})
            else:   # a one-row "table": keep it as a bullet
                cur[1].append({"k": "b", "x": runs(" – ".join(head))})
        table = None

    for raw in open(path):
        line = raw.rstrip("\n")
        if line.startswith("### "):
            flush_table()
            t = line[4:].strip()
            m = re.match(r"MOVE\s+(\d+)\s*:\s*(.+)", t)
            cur = [m.group(2).strip(), [], int(m.group(1))] if m else [t, [], None]
            (moves if m else subs).append(cur)
        elif line.startswith("# "):
            title = line[2:].strip()
        elif cur is None or not line.strip():
            flush_table()
        elif line.lstrip().startswith("|"):
            c = cells(line)
            if all(re.fullmatch(r":?-{2,}:?", x) for x in c):
                continue
            table = (table or []) + [c]
        else:
            flush_table()
            s = line.strip()
            if s.startswith("## "):
                cur[1].append({"k": "h", "x": runs(s[3:])})
            elif s.startswith("> "):
                cur[1].append({"k": "x", "x": runs(s[2:])})
            elif s.startswith(("- ", "* ")):
                cur[1].append({"k": "b", "x": runs(s[2:])})
            else:
                cur[1].append({"k": "b", "x": runs(s)})
    flush_table()
    # table rows of uneven width: pad to the header's width
    for group in (subs, moves):
        for c in group:
            for b in c[1]:
                if b["k"] == "t":
                    w = len(b["h"])
                    b["r"] = [(r + [[["", 0]]] * w)[:w] for r in b["r"]]
    return title, [(c[0], c[1]) for c in subs], [(c[2], c[0], c[1]) for c in moves]


def words(blocks):
    def t(x):
        if isinstance(x, str):
            return x
        if isinstance(x, list):
            return " ".join(t(y) for y in x if not isinstance(y, int))
        if isinstance(x, dict):
            return " ".join(t(v) for k, v in x.items() if k != "k")
        return ""
    return len(t(blocks).split())


def check(j, quiet=False):
    errs = []
    p = f"{D}/{j}_out.md"
    if not os.path.exists(p):
        if not quiet:
            print(j, "missing output")
        return False
    title, subs, moves = parse(p)
    row = int(j[1:])
    rows = vis_rows()
    if not 4 <= len(subs) <= 26:
        errs.append(f"{len(subs)} subsections (4-26)")
    seen = set()
    for t, b in subs:
        if len(t) > 70:
            errs.append(f"title over 70 chars: {t[:40]}")
        if t in seen:
            errs.append(f"duplicate subsection title: {t}")
        seen.add(t)
        if words(b) < 15:
            errs.append(f"subsection almost empty: {t}")
    for target, t, b in moves:
        if target not in rows or target == row:
            errs.append(f"MOVE to {target}: not another Current Affairs section")
    try:
        mp = json.load(open(f"{D}/{j}_map.json"))["old"]
        old_n = len([r for u in json.load(open(f"{G}/book6.json"))["units"] for r in u["rows"]][row]["secs"])
        for k in range(old_n):
            if str(k) not in mp:
                errs.append(f"map: old subsection {k} missing")
            elif mp[str(k)] is not None and mp[str(k)] not in seen:
                errs.append(f"map: old {k} -> unknown title {str(mp[str(k)])[:40]}")
    except Exception as e:
        errs.append(f"map: {e}")
    if not quiet:
        w = sum(words(b) for _, b in subs)
        print(j, "ok" if not errs else "FAIL", f"({len(subs)} subsections, {w} words, {len(moves)} MOVE blocks)", *errs[:10], sep="\n  " if errs else " ")
    return not errs


def merge_jobs():
    """data/cag2/rNNN_merge_in.md: a rewritten section + the blocks other sections handed over to it."""
    incoming = {}
    for row in vis_rows():
        j = f"r{row:03d}"
        if not check(j, quiet=True):
            raise SystemExit(f"{j} does not pass")
        for line_row, t, body in raw_moves(f"{D}/{j}_out.md"):
            incoming.setdefault(line_row, []).append((row, t, body))
    ix = json.load(open(f"{G}/index.json"))["books"][5]["rows"]
    for row in vis_rows():
        j = f"r{row:03d}"
        text = open(f"{D}/{j}_out.md").read()
        cut = re.search(r"(?m)^### MOVE\s+\d+", text)
        own = text[:cut.start()] if cut else text
        own = re.sub(r"(?m)^# .*$", f"# SECTION {row} | {ix[row]['title']}", own, count=1)
        parts = [own.rstrip(), "", "# HANDED OVER"]
        for src, t, body in incoming.get(row, []):
            parts.append(f"### FROM {src}: {t}\n{body.strip()}\n")
        open(f"{D}/{j}_merge_in.md", "w").write("\n".join(parts) + "\n")
        print(j, len(incoming.get(row, [])), "handed-over blocks", len(" ".join(b for _, _, b in incoming.get(row, [])).split()), "words")


def raw_moves(path):
    """[(target row, topic, markdown body)] of a rewritten section's MOVE blocks."""
    text = open(path).read()
    out = []
    for m in re.finditer(r"(?ms)^### MOVE\s+(\d+)\s*:\s*(.+?)\n(.*?)(?=^### |\Z)", text):
        out.append((int(m.group(1)), m.group(2).strip(), m.group(3)))
    return out


def final_check(j, quiet=False):
    p = f"{D}/{j}_final.md"
    if not os.path.exists(p):
        if not quiet:
            print(j, "missing final")
        return False
    _, subs, moves = parse(p)
    _, old, _ = parse(f"{D}/{j}_out.md")
    have = {t for t, _ in subs}
    errs = [f"page lost: {t}" for t, _ in old if t not in have]
    if moves:
        errs.append("MOVE blocks left in the final")
    if len(subs) > 30:
        errs.append(f"{len(subs)} pages")
    for t, b in subs:
        if len(t) > 70:
            errs.append(f"title over 70: {t[:40]}")
        if words(b) < 15:
            errs.append(f"page almost empty: {t}")
    w0, w1 = sum(words(b) for _, b in old), sum(words(b) for _, b in subs)
    if w1 < w0 * 0.97:
        errs.append(f"final is shorter than the section was ({w1} < {w0} words)")
    if not quiet:
        print(j, "ok" if not errs else "FAIL", f"({len(old)} -> {len(subs)} pages, {w0} -> {w1} words)", *errs[:8], sep="\n  " if errs else " ")
    return not errs


def new_sections():
    """{row: [(title, blocks)]}: each final section (rewritten + what other sections handed over, merged)."""
    out = {}
    for row in vis_rows():
        j = f"r{row:03d}"
        if not final_check(j, quiet=True):
            raise SystemExit(f"{j}_final does not pass")
        out[row] = list(parse(f"{D}/{j}_final.md")[1])
    # research additions (data/cag2/new_*.jsonl): {"row","sub": title,"md": markdown lines, "mcqs":[...]}
    for f in sorted(glob.glob(f"{D}/new_*.out.jsonl")):
        for line in open(f):
            if not line.strip():
                continue
            o = json.loads(line)
            if "skip" in o:
                continue
            row = int(o["row"])
            tmp = f"{D}/.tmp_new.md"
            open(tmp, "w").write("### x\n" + o["md"].strip() + "\n")
            blocks = parse(tmp)[1][0][1]
            os.remove(tmp)
            for k, (t, b) in enumerate(out[row]):
                if t == o["sub"]:
                    out[row][k] = (t, b + blocks)
                    break
            else:
                out[row].append((o["sub"], blocks))
    return out


def md_of(blocks):
    sys.path.insert(0, os.path.dirname(__file__))
    from notecov import md
    return md(blocks)


def mcqjobs(per=330):
    secs = new_sections()
    m = json.load(open(f"{G}/mcq6.json"))
    ix = json.load(open(f"{G}/index.json"))["books"][5]["rows"]
    n = 0
    for row, subs in secs.items():
        qs = m["rows"].get(str(row), [])
        notes = [f"# SECTION {row} | {ix[row]['title']}", "", "NEW PAGES (number: title, then the page)"]
        for k, (t, b) in enumerate(subs):
            notes.append(f"### PAGE {k}: {t}\n{md_of(b)}\n")
        parts = [qs[i:i + per] for i in range(0, len(qs), per)] or [[]]
        for pi, part in enumerate(parts):
            job = f"q{row:03d}{chr(97 + pi)}"
            lines = list(notes) + [f"MCQS TO FILE ({len(part)}): [id | PYQ or OWN] stem || options (* = key)"]
            for q in part:
                o = " | ".join(f"{'*' if i == q.get('a') else ''}{x}" for i, x in enumerate(q["o"]))
                lines.append(f"[{q['id']} | {'PYQ' if q.get('rl') else 'OWN'}] {q['s'][:420].replace(chr(10), ' / ')} || {o[:300]}")
            open(f"{D}/{job}_in.md", "w").write("\n".join(lines) + "\n")
            json.dump({"ids": [q["id"] for q in part], "pages": len(subs)}, open(f"{D}/{job}.ids.json", "w"))
            n += 1
    print(n, "MCQ filing jobs")


def qcheck(job, quiet=False):
    meta = json.load(open(f"{D}/{job}.ids.json"))
    p = f"{D}/{job}_out.jsonl"
    if not os.path.exists(p):
        if not quiet:
            print(job, "missing output")
        return None
    got, errs = {}, []
    for ln, line in enumerate(open(p), 1):
        if not line.strip():
            continue
        try:
            o = json.loads(line)
            got[o["id"]] = o
            if not isinstance(o.get("keep"), bool) or not isinstance(o.get("sub"), int) or not -1 <= o["sub"] < meta["pages"]:
                errs.append(f"{o['id']}: keep must be true/false and sub -1..{meta['pages'] - 1}")
            elif o["keep"] and o["sub"] < 0 and not o["id"].startswith("y"):
                errs.append(f"{o['id']}: an OWN MCQ that is kept needs its page")
        except Exception as e:
            errs.append(f"line {ln}: {e}")
    miss = [i for i in meta["ids"] if i not in got]
    if miss:
        errs.append(f"{len(miss)} MCQs without a line, e.g. {miss[:3]}")
    if not quiet:
        kept = sum(1 for i in meta["ids"] if got.get(i, {}).get("keep"))
        print(job, "ok" if not errs else "FAIL", f"({len(meta['ids'])} MCQs, {kept} kept)", *errs[:8], sep="\n  " if errs else " ")
    return None if errs else got


def apply():
    secs = new_sections()
    book = json.load(open(f"{G}/book6.json"))
    rows = [r for u in book["units"] for r in u["rows"]]
    m = json.load(open(f"{G}/mcq6.json"))
    index = json.load(open(f"{G}/index.json"))
    filing = {}
    for f in sorted(glob.glob(f"{D}/q*.ids.json")):
        job = os.path.basename(f)[:-9]
        got = qcheck(job, quiet=True)
        if got is None:
            raise SystemExit(f"{job} does not pass")
        filing.update(got)
    removed = kept = 0
    removed_ids = []
    for row, subs in secs.items():
        r = rows[row]
        p = r.get("p1") or (r["secs"][0].get("p") if r.get("secs") else 0)
        r["secs"] = [{"t": t, "badges": [], "b": b, "p": p, "rk": 1} for t, b in subs]
        qs = m["rows"].get(str(row), [])
        nq, ns = [], []
        for q in qs:
            f = filing.get(q["id"])
            pyq = bool(q.get("rl"))
            if f is None:
                raise SystemExit(f"{q['id']} (row {row}) has no filing")
            if pyq or f["keep"]:
                nq.append(q)
                ns.append(f["sub"] if f["keep"] or f["sub"] >= 0 else -1)
                kept += 1
            else:
                removed += 1
                removed_ids.append(q["id"])
        # research MCQs
        m["rows"][str(row)], m["subs"][str(row)] = nq, ns
    # new MCQs from the research additions
    added = 0
    import hashlib
    have = {q["id"] for v in m["rows"].values() for q in v}
    for f in sorted(glob.glob(f"{D}/new_*.out.jsonl")):
        for line in open(f):
            if not line.strip():
                continue
            o = json.loads(line)
            if "skip" in o:
                continue
            row = int(o["row"])
            k = next(i for i, (t, _) in enumerate(secs[row]) if t == o["sub"])
            lf = next((q.get("lf") for q in m["rows"][str(row)] if q.get("lf")), "x")
            for q in o.get("mcqs", []):
                qid = "nd" + hashlib.md5((o["sub"] + q["s"]).encode()).hexdigest()[:10]
                if qid in have:
                    continue
                have.add(qid)
                m["rows"][str(row)].append({"id": qid, "s": q["s"], "o": q["o"], "a": q["a"], "x": q["x"],
                                            "rs": "one-liner", "tg": ["pattern:Direct"], "lf": lf})
                m["subs"][str(row)].append(k)
                added += 1
    for row in secs:
        ir = index["books"][5]["rows"][row]
        ir["n"] = len(secs[row])
        ir["q"] = len(m["rows"][str(row)])
    open(f"{G}/book6.json", "w").write(json.dumps(book, ensure_ascii=False, separators=(",", ":")))
    open(f"{G}/mcq6.json", "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    open(f"{G}/index.json", "w").write(json.dumps(index, ensure_ascii=False, separators=(",", ":")))
    json.dump(removed_ids, open(f"{D}/removed_ids.json", "w"))
    w = sum(words(b) for s in secs.values() for _, b in s)
    print(f"{sum(len(s) for s in secs.values())} pages, {w} words; MCQs kept {kept}, removed {removed}, added {added}")


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "check":
        [check(j) for j in sys.argv[2:]]
    elif c == "mergejobs":
        merge_jobs()
    elif c == "fcheck":
        [final_check(j) for j in sys.argv[2:]]
    elif c == "mcqjobs":
        mcqjobs()
    elif c == "qcheck":
        [qcheck(j) for j in sys.argv[2:]]
    elif c == "apply":
        apply()
