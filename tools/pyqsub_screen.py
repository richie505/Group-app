"""Screen every Group 2 PYQ for a wrong topic/subsection: TF-IDF of the question (stem + keyed option) against each
visible subsection (topic title + subsection title + its notes text). Writes data/pyqplace/screen.json:
[[id, now "b:r:k", best "b:r:k", now score, best score, rank of now]] for PYQs whose place ranks poorly.
    python3 tools/pyqsub_screen.py"""
import json, re
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer

G = "app/src/group2/assets"
ix = json.load(open(f"{G}/index.json"))
def flat(x):
    if isinstance(x, str): return x
    if isinstance(x, list): return " ".join(flat(y) for y in x)
    if isinstance(x, dict): return " ".join(flat(v) for k, v in x.items() if k in ("x", "c", "rows", "t", "items"))
    return ""
codes, docs = [], []
for b, bk in enumerate(ix["books"], 1):
    bj = json.load(open(f"{G}/book{b}.json")); rows = [r for u in bj["units"] for r in u["rows"]]
    for r, row in enumerate(bk["rows"]):
        if row.get("hide"): continue
        for k, s in enumerate(rows[r].get("secs") or [{}]):
            codes.append(f"{b}:{r}:{k}")
            docs.append((row["title"] + " ") * 2 + (s.get("t", "") + " ") * 3 + flat(s.get("b", "")))
cidx = {c: i for i, c in enumerate(codes)}
qs = []
for b in range(1, 7):
    m = json.load(open(f"{G}/mcq{b}.json"))
    for r, lst in m["rows"].items():
        subs = m["subs"].get(r) or [0] * len(lst)
        for q, k in zip(lst, subs):
            if not q.get("rl"): continue
            key = q["o"][q["a"]] if 0 <= q.get("a", -1) < len(q["o"]) else " ".join(q["o"])
            qs.append((q["id"], f"{b}:{r}:{max(k, 0)}", q["s"] + " " + key + " " + key))
v = TfidfVectorizer(stop_words="english", sublinear_tf=True, min_df=2, max_df=0.3, ngram_range=(1, 2))
D = v.fit_transform(docs); Q = v.transform([t for _, _, t in qs])
out = []
for i0 in range(0, len(qs), 2000):
    S = (Q[i0:i0 + 2000] @ D.T).toarray()
    for j, row in enumerate(S):
        qid, now, _ = qs[i0 + j]
        ni = cidx.get(now)
        best = int(row.argmax()); ns = row[ni] if ni is not None else 0.0
        rank = int((row > ns).sum())
        out.append([qid, now, codes[best], round(float(ns), 3), round(float(row[best]), 3), rank])
json.dump(out, open("data/pyqplace/screen.json", "w"))
print(len(qs), "PYQs screened")
