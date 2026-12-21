"""Bring back Current Affairs the clean-ups removed (owner, 21 Dec 2026: "this group2 app itself had current affairs
before it became thin, use that too").

    python3 tools/ca_restore.py [--dry]

Restored: what the Group 2 clean-up (data/g2clean, refs against book6 at a1460cc4c) and the Current Affairs review
(data/castatic, refs against 51c4c765d) removed from the Current Affairs book as
  * "deep" - in-window news judged too detailed (the 2024 paper asks exactly such detail), and
  * "old"  - before 1 Dec 2025, but only when the line or MCQ is dated September 2025 or later (15-18 months
             before the Feb 2027 exam, like the oldest items of the 2024 paper).
Not restored: "static" background, repeats, other-State and off-syllabus items, and anything already back.
Lines go back into their own section: a table row into the table with the same header (or a new table under its
old heading), other blocks after the section's last block, formatting kept. MCQs go back into their own section.
Then place_and_sort.py --sort-only and build_plan_mcq.py.
"""
import collections, glob, json, os, re, subprocess, sys

sys.path.insert(0, os.path.dirname(__file__))
from g2_clean import rows_of, runs

A = "app/src/group2/assets"
SRC = [("data/g2clean", "a1460cc4c"), ("data/castatic", "51c4c765d")]
DRY = "--dry" in sys.argv
MON = {m: i for i, m in enumerate("jan feb mar apr may jun jul aug sep oct nov dec".split(), 1)}
DATE = re.compile(r"\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\.?,?\s+(?:\d{1,2},?\s+)?(20\d\d)\b|\b\d{1,2}\s+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\.?\s+(20\d\d)\b")
norm = lambda t: re.sub(r"[^a-z0-9]+", " ", str(t).lower()).strip()


def show(c, p):
    return json.loads(subprocess.run(["git", "show", f"{c}:{p}"], capture_output=True, text=True, check=True).stdout)


def latest(text):
    best = ""
    for m in DATE.finditer(text):
        mon, yr = (m.group(1), m.group(2)) if m.group(1) else (m.group(3), m.group(4))
        best = max(best, f"{yr}-{MON[mon[:3].lower()]:02d}")
    return best


def keep(why, text):
    d = latest(text)
    if why == "deep":  # in-window news judged too detailed; a dated one must still be September 2025 or later
        return not d or d >= "2025-09"
    return why == "old" and d >= "2025-09"


def block_text(b):
    if b.get("k") == "t":
        return " ".join(" | ".join(runs(c) for c in r) for r in b.get("r", []))
    return runs(b.get("x", []))


def main():
    ix = json.load(open(f"{A}/index.json"))
    hidden = {i for i, r in enumerate(ix["books"][5]["rows"]) if r.get("hide")}
    bk = json.load(open(f"{A}/book6.json")); rows = rows_of(bk)
    M = {b: json.load(open(f"{A}/mcq{b}.json")) for b in range(1, 7)}
    have_ids = {q["id"] for m in M.values() for v in m["rows"].values() for q in v}
    have_keys = {(norm(q["s"]), norm(q["o"][q["a"]])) for m in M.values() for v in m["rows"].values() for q in v
                 if isinstance(q.get("a"), int) and 0 <= q["a"] < len(q["o"])}
    stats = collections.Counter()
    for d, base in SRC:
        bbook = rows_of(show(base, f"{A}/book6.json")); bmcq = show(base, f"{A}/mcq6.json")
        where = {q["id"]: (r, bmcq["subs"][r][i], q) for r, v in bmcq["rows"].items() for i, q in enumerate(v)}
        lines = collections.defaultdict(list)  # (row, sec) -> [(block, trow, why)]
        for p in sorted(glob.glob(f"{d}/out/6-*.jsonl")):
            r = int(os.path.basename(p).split("-")[1])
            for l in open(p, encoding="utf8"):
                o = json.loads(l) if l.strip() else {}
                why = o.get("why")
                if "mcq" in o and o["mcq"] in where:
                    row, sub, q = where[o["mcq"]]
                    if int(row) in hidden or q["id"] in have_ids: continue
                    if not keep(why, q["s"] + " " + " ".join(q["o"]) + " " + q.get("x", "")): continue
                    if not (isinstance(q.get("a"), int) and 0 <= q["a"] < len(q["o"])): continue
                    k = (norm(q["s"]), norm(q["o"][q["a"]]))
                    if k in have_keys: stats["mcq already there"] += 1; continue
                    M[6]["rows"].setdefault(row, []).append(q); M[6]["subs"].setdefault(row, []).append(sub)
                    have_ids.add(q["id"]); have_keys.add(k); stats[f"mcq {why}"] += 1
                elif "line" in o and r not in hidden:
                    s, _, rest = o["line"].partition(":")
                    bi, _, ti = rest.partition(".")
                    lines[(r, int(s))].append((int(bi), int(ti) if ti else None, why))
        for (r, s), items in lines.items():
            bsec = bbook[r]["secs"][s]["b"]
            cur = rows[r]["secs"][s]["b"] if s < len(rows[r]["secs"]) else None
            if cur is None: continue
            present = norm(" ".join(block_text(b) + " " + (" | ".join(runs(c) for c in b.get("h", [])) if b.get("k") == "t" else "") for b in cur))
            bytable = collections.defaultdict(list)
            for bi, ti, why in sorted(set(items)):
                b = bsec[bi]
                if ti is not None:
                    row = b["r"][ti]
                    t = " | ".join(runs(c) for c in row)
                    if not keep(why, t + " " + " | ".join(runs(c) for c in b.get("h", []))) or norm(t) in present: continue
                    bytable[bi].append(row)
                else:
                    if b.get("k") == "h": continue
                    t = block_text(b)
                    if not keep(why, t) or not norm(t) or norm(t) in present: continue
                    cur.append(b); present += " " + norm(t); stats[f"line {why}"] += 1
            for bi, newrows in bytable.items():
                b = bsec[bi]
                head = " | ".join(runs(c) for c in b.get("h", []))
                tgt = next((x for x in cur if x.get("k") == "t" and " | ".join(runs(c) for c in x.get("h", [])) == head), None)
                if tgt is None:
                    h = next((bsec[j] for j in range(bi - 1, -1, -1) if bsec[j].get("k") == "h"), None)
                    if h is not None and norm(runs(h.get("x", []))) not in present:
                        cur.append(h); present += " " + norm(runs(h.get("x", [])))
                    tgt = dict(b, r=[]); cur.append(tgt)
                tgt["r"].extend(newrows); stats["table rows"] += len(newrows)
                present += " " + norm(" ".join(" | ".join(runs(c) for c in x) for x in newrows))
    print(dict(stats))
    if DRY: return
    open(f"{A}/book6.json", "w").write(json.dumps(bk, ensure_ascii=False, separators=(",", ":")))
    open(f"{A}/mcq6.json", "w").write(json.dumps(M[6], ensure_ascii=False, separators=(",", ":")))
    for r, qs in M[6]["rows"].items():
        ix["books"][5]["rows"][int(r)]["q"] = len(qs)
    open(f"{A}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))


if __name__ == "__main__":
    main()
