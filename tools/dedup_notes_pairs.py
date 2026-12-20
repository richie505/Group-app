"""Duplicate notes lines across all subjects of the Group 2 app (after the exact-line passes of dedup_notes.py).

    python3 tools/dedup_notes_pairs.py pairs     candidate pairs -> data/g2dupn/pairs/p<k>.txt, pairs.json
    python3 tools/dedup_notes_pairs.py build     reviewers' answers -> g2_clean-style jobs/out in data/g2dupn
    then G2CLEAN_DATA=data/g2dupn python3 tools/g2_clean.py apply

A pair is two notes lines (>= 40 characters) in different places whose TF-IDF cosine is >= 0.6. A reviewer answers
{"pair": n, "drop": 1|2|0} in data/g2dupn/answers/p<k>.jsonl: drop line 1 or 2 (the same fact, less complete or in
the less fitting section), or 0 to keep both. A line an APPSC PYQ rests on is never dropped (shown as [PYQ]).
"""
import collections, glob, hashlib, json, os, re, sys

sys.path.insert(0, os.path.dirname(__file__))
from g2_clean import line_refs, rows_of, md5

A = "app/src/group2/assets"
D = "data/g2dupn"
J = lambda p: json.load(open(p, encoding="utf8"))
norm = lambda t: re.sub(r"[^a-z0-9]+", " ", t.lower()).strip()
PER = 360
SUBJ = {1: "History", 2: "Polity & Society", 3: "Economy", 4: "Geography", 5: "Science & Tech", 6: "Current Affairs"}


def protected():
    """(book, row, ref) lines an APPSC PYQ links to."""
    links = J(f"{A}/notelinks.json")
    out = set()
    for b in range(1, 7):
        for qs in J(f"{A}/mcq{b}.json")["rows"].values():
            for q in qs:
                s = q.get("src") or ""
                if "APPSC" in s or re.search(r"group[- ]?(ii|2)\b", s, re.I):
                    for ref in links.get(q["id"], []):
                        p = ref.split(":")
                        out.add((int(p[0]), int(p[1]), ":".join(p[2:])))
    return out


def lines():
    ix = J(f"{A}/index.json")
    out = []
    for b in range(1, 7):
        bk = J(f"{A}/book{b}.json")
        for ri, r in enumerate(rows_of(bk)):
            if ix["books"][b - 1]["rows"][ri].get("hide"):
                continue
            for ref, k, t, h in line_refs(r):
                if k != "h" and len(norm(t)) >= 40 and not t.startswith("No MCQ notes here"):
                    sec = r["secs"][int(ref.split(":")[0])].get("t", "")
                    out.append({"b": b, "r": ri, "ref": ref, "t": t, "where": f"{SUBJ[b]} › {r['title'][:60]} › {sec[:50]}"})
    return out


def pairs():
    from sklearn.feature_extraction.text import TfidfVectorizer
    from sklearn.neighbors import NearestNeighbors
    os.makedirs(f"{D}/pairs", exist_ok=True)
    L = lines()
    prot = protected()
    V = TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True).fit_transform([norm(x["t"]) for x in L])
    dist, ix = NearestNeighbors(n_neighbors=4, metric="cosine").fit(V).kneighbors(V)
    P = {}
    for i in range(len(L)):
        for d, j in zip(dist[i][1:], ix[i][1:]):
            if j != i and 1 - d >= 0.6:
                P.setdefault(tuple(sorted((i, j))), 1 - d)
    out = []
    for (i, j), s in sorted(P.items(), key=lambda x: -x[1]):
        a, b = L[i], L[j]
        pa, pb = (a["b"], a["r"], a["ref"]) in prot, (b["b"], b["r"], b["ref"]) in prot
        if pa and pb:
            continue
        out.append({"1": a, "2": b, "p1": pa, "p2": pb})
    json.dump(out, open(f"{D}/pairs.json", "w"), ensure_ascii=False)
    for k in range(0, len(out), PER):
        with open(f"{D}/pairs/p{k // PER}.txt", "w", encoding="utf8") as f:
            for n in range(k, min(k + PER, len(out))):
                x = out[n]
                f.write(f"## {n}\n1){' [PYQ]' if x['p1'] else ''} [{x['1']['where']}] {x['1']['t']}\n"
                        f"2){' [PYQ]' if x['p2'] else ''} [{x['2']['where']}] {x['2']['t']}\n\n")
    print(f"{len(L)} lines; {len(out)} pairs in {(len(out) + PER - 1) // PER} files")


def build():
    P = J(f"{D}/pairs.json")
    said = {}
    for p in sorted(glob.glob(f"{D}/answers/p*.jsonl")):
        for l in open(p, encoding="utf8"):
            if l.strip():
                o = json.loads(l); said[o["pair"]] = o["drop"]
    miss = [n for n in range(len(P)) if n not in said]
    if miss:
        sys.exit(f"{len(miss)} pairs unanswered, first {miss[:5]}")
    gone = set()
    drops = collections.defaultdict(dict)
    for n, x in enumerate(P):
        d = said[n]
        if d not in (1, 2) or x[f"p{d}"]:
            continue
        keep = x["2" if d == 1 else "1"]
        if (keep["b"], keep["r"], keep["ref"]) in gone:
            continue  # its partner already goes: keep this one
        line = x[str(d)]
        gone.add((line["b"], line["r"], line["ref"]))
        drops[(line["b"], line["r"])][line["ref"]] = line["t"]
    os.makedirs(f"{D}/jobs", exist_ok=True); os.makedirs(f"{D}/out", exist_ok=True)
    for f in glob.glob(f"{D}/out/*.jsonl") + glob.glob(f"{D}/jobs/*.md"):
        os.remove(f)
    for (b, r), refs in drops.items():
        job = f"{b}-{r:03d}-0"
        with open(f"{D}/jobs/{job}.md", "w", encoding="utf8") as f:
            f.write(f"# {job}\n## Notes (one line per reference)\n" + "".join(f"{ref} {t}\n" for ref, t in refs.items()))
        with open(f"{D}/out/{job}.jsonl", "w", encoding="utf8") as f:
            for ref in refs:
                f.write(json.dumps({"line": ref, "why": "repeat"}) + "\n")
            f.write('{"done": true}\n')
    open(f"{D}/drop-quick.jsonl", "w").close()
    json.dump({str(b): md5(f"{A}/book{b}.json") for b in range(1, 7)}, open(f"{D}/state.json", "w"))
    print(f"{len(gone)} lines to drop in {len(drops)} topics")


if __name__ == "__main__":
    {"pairs": pairs, "build": build}[sys.argv[1]]()
