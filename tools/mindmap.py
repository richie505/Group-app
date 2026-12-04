"""Group 2 revision mind maps, by the official syllabus (brief: docs/mindmap-helper.md).

    python3 tools/mindmap.py export            -> data/mindmap/jobs/mNNN.md + mNNN.units.json (notes to outline)
    python3 tools/mindmap.py check mNNN ...    -> validates data/mindmap/jobs/mNNN.out.jsonl
    python3 tools/mindmap.py scenes            -> data/mindmap/build/<subject>/*.json (Excalidraw scenes, in syllabus order)

A unit is a section, or a part of a big section (over SPLIT words, split by subsections). A helper answers
one line per unit: {"unit":"b:r:p","pages":[{"title","branches":[{"t","facts":[...]}]}]}.
Each syllabus subject (Prelims P1-P4, then Mains M1A-M2B) becomes one PDF: a cover, then per syllabus unit a
map of its topics, then each of its sections (first time it appears in that subject): an overview map and its
pages. Rendering: tools/mindmap_render.js; PDF assembly with bookmarks: tools/mindmap_pdf.py.
"""
import json, os, sys, glob
sys.path.insert(0, os.path.dirname(__file__))
from notecov import md

G = "app/src/group2/assets"
D = "data/mindmap/jobs"
SPLIT, JOB = 12000, 20000


def sections():
    ix = json.load(open(f"{G}/index.json"))
    out = []
    for b, bk in enumerate(ix["books"], 1):
        rows = [r for u in json.load(open(f"{G}/book{b}.json"))["units"] for r in u["rows"]]
        for i, r in enumerate(bk["rows"]):
            if r.get("hide"):
                continue
            secs = [(k, s.get("t", ""), md(s.get("b"))) for k, s in enumerate(rows[i].get("secs") or [])]
            out.append((b, i, r["title"], secs))
    return out


def units():
    """[(unit id, section title, part label, [(k, title, notes)])]"""
    out = []
    for b, i, title, secs in sections():
        total = sum(len(t.split()) for _, _, t in secs)
        if total <= SPLIT:
            out.append((f"{b}:{i}:0", title, "", secs))
            continue
        n = -(-total // 10000)
        target = total / n
        parts, cur, w = [], [], 0
        for s in secs:
            cur.append(s)
            w += len(s[2].split())
            if w >= target and len(parts) < n - 1:
                parts.append(cur)
                cur, w = [], 0
        if cur:
            parts.append(cur)
        for p, ss in enumerate(parts):
            out.append((f"{b}:{i}:{p}", title, f"part {p + 1} of {len(parts)}", ss))
    return out


def export():
    os.makedirs(D, exist_ok=True)
    jobs, cur, w = [], [], 0
    for u in units():
        n = sum(len(t.split()) for _, _, t in u[3])
        if cur and w + n > JOB:
            jobs.append(cur)
            cur, w = [], 0
        cur.append(u)
        w += n
    if cur:
        jobs.append(cur)
    for j, us in enumerate(jobs):
        txt = []
        for uid, title, part, secs in us:
            words = sum(len(t.split()) for _, _, t in secs)
            txt.append(f"=== UNIT {uid} | {title}{' (' + part + ')' if part else ''} | {words} words of notes, "
                       f"aim for about {max(1, round(words / 400))} page(s)")
            for k, st, t in secs:
                txt.append(f"### {st}\n{t}")
        open(f"{D}/m{j:03d}.md", "w").write("\n\n".join(txt) + "\n")
        json.dump([u[0] for u in us], open(f"{D}/m{j:03d}.units.json", "w"))
    print(len(units()), "units in", len(jobs), "jobs")


LIM = {"page_title": 60, "branch": 42, "fact": 120, "branches": (2, 7), "facts": (1, 9), "page_facts": 42}


def load_out(j):
    path = f"{D}/{j}.out.jsonl"
    if not os.path.exists(path):
        return None
    out = {}
    for ln, line in enumerate(open(path), 1):
        if line.strip():
            o = json.loads(line)
            out[o["unit"]] = o
    return out


def check(j, quiet=False):
    want = json.load(open(f"{D}/{j}.units.json"))
    errs = []
    try:
        out = load_out(j)
    except Exception as e:
        print(j, "bad json:", e)
        return False
    if out is None:
        if not quiet:
            print(j, "missing output")
        return False
    pages = facts = 0
    for u in want:
        o = out.get(u)
        if not o:
            errs.append(f"{u}: no line")
            continue
        ps = o.get("pages") or []
        if not ps:
            errs.append(f"{u}: no pages")
        for pi, p in enumerate(ps):
            tag = f"{u} p{pi + 1}"
            if not p.get("title") or len(p["title"]) > LIM["page_title"]:
                errs.append(f"{tag}: page title missing or over {LIM['page_title']} chars")
            bs = p.get("branches") or []
            if not LIM["branches"][0] <= len(bs) <= LIM["branches"][1]:
                errs.append(f"{tag}: {len(bs)} branches (2-7)")
            nf = 0
            for b in bs:
                if not b.get("t") or len(b["t"]) > LIM["branch"]:
                    errs.append(f"{tag}: branch title missing or over {LIM['branch']} chars: {str(b.get('t'))[:30]}")
                fs = b.get("facts") or []
                if not LIM["facts"][0] <= len(fs) <= LIM["facts"][1]:
                    errs.append(f"{tag}: branch '{str(b.get('t'))[:25]}' has {len(fs)} facts (1-9)")
                for f in fs:
                    if not isinstance(f, str) or not f.strip() or len(f) > LIM["fact"]:
                        errs.append(f"{tag}: fact empty or over {LIM['fact']} chars: {str(f)[:40]}")
                nf += len(fs)
            if nf > LIM["page_facts"]:
                errs.append(f"{tag}: {nf} facts on one page (max {LIM['page_facts']})")
            facts += nf
        pages += len(ps)
    extra = set(out) - set(want)
    if extra:
        errs.append(f"units not in this job: {sorted(extra)[:3]}")
    if not quiet:
        print(j, "ok" if not errs else "FAIL", f"({len(want)} units, {pages} pages, {facts} facts)", *errs[:12], sep="\n  " if errs else " ")
    return not errs


def outlines():
    """{(b, r): [unit outline, ...]} from every passing job, in part order."""
    got = {}
    for f in sorted(glob.glob(f"{D}/m*.units.json")):
        j = os.path.basename(f)[:-11]
        if not check(j, quiet=True):
            continue
        for u, o in load_out(j).items():
            b, r, p = map(int, u.split(":"))
            got.setdefault((b, r), []).append((p, o))
    return {k: [o for _, o in sorted(v, key=lambda x: x[0])] for k, v in got.items()}


def short(t, n):
    """t cut at a word boundary to at most n characters."""
    return t if len(t) <= n else t[:n].rsplit(" ", 1)[0].rstrip(",;:-–") + " ..."


def scenes(only=None):
    """[only]: syllabus unit codes for a pilot (P3.2 M1A.4 ...), written to data/mindmap/build-pilot/."""
    sys.path.insert(0, os.path.dirname(__file__))
    from mindmap_layout import mind_map, cover
    syl = json.load(open(f"{G}/syllabus.json"))
    ix = json.load(open(f"{G}/index.json"))
    got = outlines()
    out_dir = "data/mindmap/build-pilot" if only else "data/mindmap/build"
    os.makedirs(out_dir, exist_ok=True)
    missing = set()
    for si, s in enumerate(syl["subjects"]):
        if only and not any(u["code"] in only for u in s["units"]):
            continue
        plan = []   # [(bookmark path, [scene elements])]
        seen = set()
        plan.append(([s["title"]], cover(s)))
        for u in s["units"]:
            if only and u["code"] not in only:
                continue
            # the unit's map: its syllabus topics -> the sections that teach them
            branches = []
            for ph in u["phrases"]:
                titles = []
                for l in ph["leaves"]:
                    for b, r in l["rows"]:
                        t = ix["books"][b - 1]["rows"][r]["title"]
                        if t not in titles:
                            titles.append(t)
                branches.append({"t": short(ph["text"], 75), "facts": titles[:9]})
            for k in range(0, len(branches), 7):
                plan.append(([s["title"], u["title"]], mind_map(u["title"], branches[k:k + 7], f"{s['stage']} · {s['title']} · syllabus unit {u['code']}")))
            for ph in u["phrases"]:
                for l in ph["leaves"]:
                    for b, r in l["rows"]:
                        if (b, r) in seen:
                            continue
                        seen.add((b, r))
                        if (b, r) not in got:
                            missing.add((b, r))
                            continue
                        title = ix["books"][b - 1]["rows"][r]["title"]
                        pages = [p for o in got[(b, r)] for p in o["pages"]]
                        n = len(pages)
                        over = [{"t": f"{i + 1}. {p['title']}"[:60], "facts": [x["t"] for x in p["branches"]]} for i, p in enumerate(pages)]
                        for k in range(0, len(over), 7):
                            plan.append(([s["title"], u["title"], title], mind_map(title, over[k:k + 7], f"{s['title']} · overview")))
                        for i, p in enumerate(pages):
                            plan.append(([s["title"], u["title"], title], mind_map(p["title"], p["branches"], f"{title[:70]}  ·  map {i + 1} of {n}")))
        name = f"{si + 1}-{s['code']}-{s['stage']}-{s['title']}".replace(" ", "-").replace("/", "-")
        json.dump([{"path": p, "elements": e} for p, e in plan], open(f"{out_dir}/{name}.json", "w"), ensure_ascii=False)
        print(name, len(plan), "pages")
    if missing:
        print(len(missing), "sections without an outline yet")


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "export":
        export()
    elif c == "check":
        ok = [check(j) for j in sys.argv[2:]]
    elif c == "scenes":
        scenes(sys.argv[2:] or None)
