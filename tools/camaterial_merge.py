"""Merge the items read from the owner's current-affairs material (data/camaterial/out/*.jsonl) into backfill rounds.

    python3 tools/camaterial_merge.py [--dry]

1. Keeps events dated 1 Dec 2025 - 4 Dec 2026 (the daily rounds cover 5 Dec on) in the 18 Current Affairs sections.
2. One event, several sources: items of the same section whose title+facts read alike (TF-IDF cosine >= 0.55,
   dates within 45 days) are merged - the fuller facts kept, the others' new lines added, all sources listed.
3. Drops an item the app's notes already state: every bolded term of its facts (or, without bold, most of its
   key words) is already on that section's pages.
4. Writes the rest as backfill rounds by month: data/catopup/bf_<from>_<to>/news_<head>_mat.verified.jsonl
   (the owner's material counts as checked: it is the owner's own source), ready for `ca_topup.py placejobs`.
"""
import collections, datetime, glob, json, os, re, sys

sys.path.insert(0, os.path.dirname(__file__))
from g2_clean import line_refs, rows_of

A = "app/src/group2/assets"
D = "data/camaterial"
ROWS = [6, 12, 18, 24, 28, 35, 42, 48, 54, 60, 67, 73, 79, 86, 96, 103, 109, 115]
STOP = set("the of and in a an to is was by for on at with from which who what as its it are be or this that has have india indian 2025 2026".split())
norm = lambda t: re.sub(r"[^a-z0-9]+", " ", str(t).lower()).strip()
BOLD = re.compile(r"\*\*(.+?)\*\*")
MONTHS = [("2025-12-01", "2025-12-31")] + [(f"2026-{m:02d}-01", (datetime.date(2026, m + 1, 1) - datetime.timedelta(days=1)).isoformat()) for m in range(1, 11)] + [("2026-11-01", "2026-12-04")]


def load():
    out = []
    for p in sorted(glob.glob(f"{D}/out/*.jsonl")):
        src = os.path.basename(p)[:-6]
        for l in open(p, encoding="utf8"):
            try:
                o = json.loads(l)
            except Exception:
                continue
            if not isinstance(o, dict) or not o.get("facts"): continue
            try:
                row = int(o.get("row", -1)); d = str(o.get("date", ""))[:10]; datetime.date.fromisoformat(d)
            except Exception:
                continue
            if row not in ROWS or not ("2025-12-01" <= d <= "2026-12-04"): continue
            o["row"], o["date"], o["job"] = row, d, src
            # a fact the reader could only partly make out stays out
            o["facts"] = [str(f).strip() for f in o["facts"] if str(f).strip() and not re.search(r"garbled|\(as read\)|unclear|illegible|\?\)", str(f), re.I)][:6]
            if not o["facts"]: continue
            out.append(o)
    return out


def merge(items):
    from sklearn.feature_extraction.text import TfidfVectorizer
    from sklearn.metrics.pairwise import cosine_similarity
    byrow = collections.defaultdict(list)
    for o in items: byrow[o["row"]].append(o)
    merged = []
    for row, its in byrow.items():
        txt = [norm(o.get("title", "") + " " + " ".join(o["facts"])) for o in its]
        S = cosine_similarity(TfidfVectorizer(sublinear_tf=True).fit_transform(txt)) if len(its) > 1 else [[1.0]]
        parent = list(range(len(its)))
        def f(x):
            while parent[x] != x: parent[x] = parent[parent[x]]; x = parent[x]
            return x
        dt = [datetime.date.fromisoformat(o["date"]) for o in its]
        for i in range(len(its)):
            for j in range(i + 1, len(its)):
                if S[i][j] >= 0.55 and abs((dt[i] - dt[j]).days) <= 45:
                    parent[f(i)] = f(j)
        groups = collections.defaultdict(list)
        for i in range(len(its)): groups[f(i)].append(its[i])
        for g in groups.values():
            g.sort(key=lambda o: (-len(" ".join(o["facts"])), not o.get("date_exact")))
            best = dict(g[0])
            have = norm(" ".join(best["facts"]))
            for o in g[1:]:
                for x in o["facts"]:
                    if len(best["facts"]) < 5 and norm(x) not in have and len(set(norm(x).split()) - set(have.split())) >= 2:
                        best["facts"].append(x); have += " " + norm(x)
            exact = [o for o in g if o.get("date_exact")]
            if exact: best["date"] = exact[0]["date"]; best["date_exact"] = True
            best["source_name"] = "; ".join(dict.fromkeys(o.get("source_name", o["job"]) for o in g))
            best["n_sources"] = len({o["job"].split("-")[0] for o in g})
            merged.append(best)
    return merged


def already(items):
    bk = json.load(open(f"{A}/book6.json")); rows = rows_of(bk)
    text = {r: norm(" ".join(t + " " + h for _, _, t, h in line_refs(rows[r]))) for r in ROWS}
    keep, gone = [], 0
    for o in items:
        page = text[o["row"]]
        bold = [norm(b) for x in o["facts"] for b in BOLD.findall(x) if len(norm(b)) > 2]
        if bold:
            hit = sum(1 for b in bold if b in page) / len(bold) >= 0.85
        else:
            w = [x for x in norm(" ".join(o["facts"])).split() if x not in STOP and len(x) > 3]
            hit = bool(w) and sum(x in page for x in w) / len(w) >= 0.85
        if hit: gone += 1
        else: keep.append(o)
    return keep, gone


def main():
    items = load()
    merged = merge(items)
    new, gone = already(merged)
    print(f"{len(items)} items read; {len(merged)} events after merging sources; {gone} already in the notes; {len(new)} to add")
    per = collections.Counter()
    for a, b in MONTHS:
        its = [o for o in new if a <= o["date"] <= b]
        per[a[:7]] = len(its)
        only = [x.split("=", 1)[1] for x in sys.argv if x.startswith("--from=")]
        if "--dry" in sys.argv or not its or (only and a[:7] < only[0]): continue
        rnd = f"bf_{a}_{b}"
        os.makedirs(f"data/catopup/{rnd}", exist_ok=True)
        for h in ("international", "national", "ap"):
            mine = [o for o in its if o.get("head") == h or (h == "ap" and o["row"] >= 96 and o.get("head") not in ("international", "national"))]
            with open(f"data/catopup/{rnd}/news_{h}_mat.verified.jsonl", "w", encoding="utf8") as fo:
                for o in mine:
                    fo.write(json.dumps({k: o[k] for k in ("row", "date", "topic", "title", "facts", "source_name") if k in o} | {"source": "owner's material"}, ensure_ascii=False) + "\n")
    print(dict(per))


if __name__ == "__main__":
    main()
