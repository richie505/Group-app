"""Duplicate MCQs across all subjects of the Group 2 app: find, review, remove.

    python3 tools/dedup_mcq.py pairs        candidate pairs -> data/g2dup/pairs/p<k>.txt (for review), auto.json
    python3 tools/dedup_mcq.py build        groups -> data/g2dup/drop-quick.jsonl (+ "Also asked" notes in the keepers)
    then G2CLEAN_DATA=data/g2dup python3 tools/g2_clean.py apply; place_and_sort.py --sort-only; build_plan_mcq.py

Same MCQ = same correct answer and (a) the same stem once case and punctuation are ignored, or (b) TF-IDF cosine
of "stem || answer" >= 0.8 (automatic), or (c) 0.5-0.8 and a reviewer said "same" in data/g2dup/answers/p<k>.jsonl
({"pair": n, "same": true|false}). Within a group one MCQ is kept: a full real paper's MCQ first (never dropped),
then a Group 2 PYQ, another APPSC PYQ, another PYQ, then the app's own; ties go to the longer explanation. A dropped
PYQ's source is added to the keeper's explanation ("Also asked: ...").
"""
import collections, glob, json, os, re, sys

A = "app/src/group2/assets"
D = "data/g2dup"
J = lambda p: json.load(open(p, encoding="utf8"))
norm = lambda t: re.sub(r"[^a-z0-9]+", " ", str(t).lower()).strip()
AUTO, LOW, PAIRS_PER = 0.8, 0.5, 700


def load():
    Q = []
    for b in range(1, 7):
        for r, qs in J(f"{A}/mcq{b}.json")["rows"].items():
            for q in qs:
                if isinstance(q.get("a"), int) and 0 <= q["a"] < len(q["o"]):
                    Q.append((b, int(r), q))
    return Q


def key(q):
    return norm(q["s"]), norm(q["o"][q["a"]])


def pairs():
    from sklearn.feature_extraction.text import TfidfVectorizer
    from sklearn.neighbors import NearestNeighbors
    os.makedirs(f"{D}/pairs", exist_ok=True)
    Q = load()
    first, U = {}, []
    for b, r, q in Q:
        k = key(q)
        if k not in first:
            first[k] = len(U); U.append(q)
    V = TfidfVectorizer(ngram_range=(1, 2), sublinear_tf=True).fit_transform([f"{s} || {a}" for s, a in first])
    dist, ix = NearestNeighbors(n_neighbors=6, metric="cosine").fit(V).kneighbors(V)
    auto, review = set(), set()
    for i in range(len(U)):
        for d, j in zip(dist[i][1:], ix[i][1:]):
            if j == i or key(U[i])[1] != key(U[j])[1]:
                continue
            p = tuple(sorted((U[i]["id"], U[j]["id"])))
            if 1 - d >= AUTO: auto.add(p)
            elif 1 - d >= LOW: review.add(p)
    review -= auto
    json.dump(sorted(auto), open(f"{D}/auto.json", "w"))
    byid = {q["id"]: q for q in U}
    rv = sorted(review)
    json.dump(rv, open(f"{D}/review.json", "w"))
    show = lambda q: f"{re.sub(r'\s*\n\s*', ' / ', q['s'])} || answer: {q['o'][q['a']]}"
    for k in range(0, len(rv), PAIRS_PER):
        with open(f"{D}/pairs/p{k // PAIRS_PER}.txt", "w", encoding="utf8") as f:
            for n in range(k, min(k + PAIRS_PER, len(rv))):
                a, b = rv[n]
                f.write(f"## {n}\n1) {show(byid[a])}\n2) {show(byid[b])}\n\n")
    print(f"{len(Q)} MCQs; {len(Q) - len(U)} exact copies; {len(auto)} auto pairs; {len(rv)} pairs to review "
          f"in {(len(rv) + PAIRS_PER - 1) // PAIRS_PER} files")


def rank(q, papers):
    s = q.get("src") or ""
    if q["id"] in papers: t = 0
    elif re.search(r"group[- ]?(ii|2)\b", s, re.I): t = 1
    elif "APPSC" in s: t = 2
    elif s not in ("app", "rocket", "ca", "?", ""): t = 3
    else: t = 4
    return (t, -len(q.get("x", "")))


def build():
    Q = load()
    papers = {i for p in J(f"{A}/syllabus.json")["papers"] for i in p["ids"]}
    byid = {q["id"]: q for _, _, q in Q}
    parent = {}
    def find(x):
        parent.setdefault(x, x)
        while parent[x] != x:
            parent[x] = parent[parent[x]]; x = parent[x]
        return x
    def union(a, b): parent[find(a)] = find(b)
    first = {}
    for _, _, q in Q:
        k = key(q)
        if k in first: union(q["id"], first[k])
        else: first[k] = q["id"]
    for a, b in J(f"{D}/auto.json"):
        union(a, b)
    rv = J(f"{D}/review.json")
    said = {}
    for p in sorted(glob.glob(f"{D}/answers/p*.jsonl")):
        for l in open(p, encoding="utf8"):
            if l.strip():
                o = json.loads(l); said[o["pair"]] = o["same"]
    missing = [n for n in range(len(rv)) if n not in said]
    if missing:
        sys.exit(f"{len(missing)} review pairs unanswered (first {missing[:5]})")
    for n, (a, b) in enumerate(rv):
        if said[n]: union(a, b)
    groups = collections.defaultdict(list)
    for i in parent:
        groups[find(i)].append(i)
    drops, also = [], collections.defaultdict(list)
    for g in groups.values():
        if len(g) < 2: continue
        g.sort(key=lambda i: rank(byid[i], papers))
        keep = g[0]
        for i in g[1:]:
            if i in papers: continue  # a real paper's MCQ is never dropped
            drops.append(i)
            s = byid[i].get("src") or ""
            if s not in ("app", "rocket", "ca", "?", "") and s != byid[keep].get("src"):
                also[keep].append(s)
    with open(f"{D}/drop-quick.jsonl", "w") as f:
        for i in drops: f.write(json.dumps({"mcq": i, "why": "repeat"}) + "\n")
    # the keepers' explanations name the other exams that asked the same question
    n = 0
    for b in range(1, 7):
        m = J(f"{A}/mcq{b}.json"); ch = False
        for qs in m["rows"].values():
            for q in qs:
                srcs = list(dict.fromkeys(also.get(q["id"], [])))
                if srcs and "Also asked:" not in q.get("x", ""):
                    q["x"] = (q.get("x", "").rstrip() + "\n\nAlso asked: " + "; ".join(srcs)).strip(); ch = True; n += 1
        if ch:
            open(f"{A}/mcq{b}.json", "w", encoding="utf8").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    os.makedirs(f"{D}/out", exist_ok=True)
    json.dump({}, open(f"{D}/state.json", "w"))
    open(f"{D}/queue.txt", "w").close()
    print(f"{sum(1 for g in groups.values() if len(g) > 1)} groups; {len(drops)} MCQs to drop; {n} keepers note other exams")


if __name__ == "__main__":
    {"pairs": pairs, "build": build}[sys.argv[1]]()
