#!/usr/bin/env python3
"""Group 2 Current Affairs: place the verified 15 Nov - 4 Dec 2026 news on the rewritten pages.
  jobs           -> data/cag2/pX_in.md for each row group
  check pX       -> checks data/cag2/new_pX.out.jsonl
"""
import json, os, re, sys
sys.path.insert(0, os.path.dirname(__file__))
import cag2
D = cag2.D
GROUPS = {"pa": [6, 12, 18], "pb": [24, 28, 35], "pc": [42, 48], "pd": [54, 60], "pe": [67, 73, 79, 86],
          "pf": [96, 103], "pg": [109, 115]}
FILES = ["news_international_a", "news_international_b", "news_national_a", "news_national_b", "news_ap"]


def items():
    out = []
    for f in FILES:
        for line in open(f"{D}/{f}.verified.jsonl"):
            if line.strip():
                out.append(json.loads(line))
    return out


def job_items(j):
    return [o for o in items() if int(o["row"]) in GROUPS[j]]


def jobs():
    for j, rows in GROUPS.items():
        its = job_items(j)
        out = [f"# News placement job {j}: sections {rows}", "", "## Verified news items", ""]
        for n, o in enumerate(its):
            out.append(f"[{n}] section {o['row']} | {o.get('date','')} | {o.get('topic','')} | {o['title']}")
            out += [f"    - {x}" for x in o["facts"]]
        for r in rows:
            out += ["", f"## Section {r}: current pages (file {D}/r{r:03d}_final.md)", ""]
            out.append(open(f"{D}/r{r:03d}_final.md").read())
        open(f"{D}/{j}_in.md", "w").write("\n".join(out) + "\n")
        print(j, len(its), "items")


def check(j):
    its = job_items(j)
    errs, seen, nm, nl = [], set(), 0, 0
    pos = [0, 0, 0, 0]
    p = f"{D}/new_{j}.out.jsonl"
    if not os.path.exists(p):
        print(j, "FAIL no output"); return False
    keys = set()
    for ln, line in enumerate(open(p), 1):
        if not line.strip():
            continue
        try:
            o = json.loads(line)
        except Exception as e:
            errs.append(f"line {ln}: bad json {e}"); continue
        if "skip" in o:
            seen.update(o["skip"] if isinstance(o["skip"], list) else [o["skip"]])
            if not o.get("why"):
                errs.append(f"line {ln}: skip without why")
            continue
        nl += 1
        if int(o.get("row", -1)) not in GROUPS[j]:
            errs.append(f"line {ln}: row {o.get('row')} not in job")
            continue
        if not o.get("sub") or len(o["sub"]) > 60:
            errs.append(f"line {ln}: sub title missing or > 60 chars")
        if (o["row"], o["sub"]) in keys:
            errs.append(f"line {ln}: second line for the same page {o['sub']!r}")
        keys.add((o["row"], o["sub"]))
        seen.update(o.get("items", []))
        if not o.get("items"):
            errs.append(f"line {ln}: no items")
        md = o.get("md", "")
        if not md.lstrip().startswith("## "):
            errs.append(f"line {ln}: md must start with a ## heading")
        if "###" in md or re.search(r"(?m)^# ", md):
            errs.append(f"line {ln}: md has # or ### lines")
        if re.search(r"(?m)^\|[\s:|-]+\|\s*$", md):
            errs.append(f"line {ln}: table separator row")
        if len(o.get("mcqs", [])) < len(o.get("items", [])):
            errs.append(f"line {ln}: fewer MCQs than items")
        for q in o.get("mcqs", []):
            nm += 1
            if not (isinstance(q.get("o"), list) and len(q["o"]) == 4 and len({x.strip().lower() for x in q["o"]}) == 4):
                errs.append(f"line {ln}: MCQ needs 4 distinct options: {q.get('s','')[:50]}")
            if q.get("a") not in (0, 1, 2, 3):
                errs.append(f"line {ln}: a must be 0-3")
            else:
                pos[q["a"]] += 1
            if not q.get("s") or not q.get("x"):
                errs.append(f"line {ln}: MCQ without s or x")
            if any(re.search(r"all of the above|none of the above", x, re.I) for x in q.get("o", [])):
                errs.append(f"line {ln}: all/none of the above option")
    miss = [n for n in range(len(its)) if n not in seen]
    if miss:
        errs.append(f"items neither placed nor skipped: {miss}")
    if nm >= 20 and max(pos) > 0.4 * nm:
        errs.append(f"answer positions unbalanced {pos}")
    print(j, "ok" if not errs else "FAIL", f"({len(its)} items, {nl} page lines, {nm} MCQs, answers {pos})", *errs[:12], sep="\n  " if errs else " ")
    return not errs


if __name__ == "__main__":
    {"jobs": jobs, "check": lambda: check(sys.argv[2])}[sys.argv[1]]()
