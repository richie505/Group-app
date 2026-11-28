"""Counts the questions of an app that are the same question more than once (deletes nothing).

Every MCQ of mcq1..6.json (PYQs: ids starting "y"; the app's own MCQs: everything else) is compared with every other:
- exact   : the same question text and the same options (case, spaces, punctuation and option order ignored);
- same    : TF-IDF similarity of question + options >= 0.90 and the two right answers read the same
            (the same question printed or scanned twice, with small wording / OCR differences);
- likely  : similarity >= 0.80 with the same right answer, or >= 0.90 with different keys or options (for review:
            a question re-asked with a changed option, or a key conflict).
Repeats are grouped (A=B and B=C make one group); a group counts as one unique question.
Writes data/dupcensus/<app>.json (the groups, each with its ids, sources, places and level) and prints the counts.

    python3 -X utf8 tools/dup_census.py [complete|group1|group2 ...]
"""
import json, os, re, sys
from collections import Counter, defaultdict

import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer

norm = lambda t: re.sub(r"[^a-z0-9]+", "", str(t).lower())
os.makedirs("data/dupcensus", exist_ok=True)


def census(app):
    A = f"app/src/{app}/assets"
    Q, where = [], []
    for b in range(1, 7):
        m = json.load(open(f"{A}/mcq{b}.json"))
        for r, qs in m["rows"].items():
            subs = m["subs"].get(r) or [-1] * len(qs)
            for q, s in zip(qs, subs):
                Q.append(q); where.append((b, int(r), s))
    n = len(Q)
    is_pyq = np.array([q["id"].startswith("y") for q in Q])
    opts = [[q.get("at", "")] if q.get("k") == "f" else q.get("o", []) for q in Q]
    ans = [norm(q.get("at", "")) if q.get("k") == "f" else (norm(q["o"][q["a"]]) if 0 <= q.get("a", -1) < len(q.get("o", [])) else "")
           for q in Q]
    exact_key = [norm(q["s"]) + "|" + "|".join(sorted(norm(o) for o in o_)) for q, o_ in zip(Q, opts)]

    parent = list(range(n))
    def find(x):
        while parent[x] != x:
            parent[x] = parent[parent[x]]; x = parent[x]
        return x
    level = {}  # (i, j) -> level, i < j
    def link(i, j, lv):
        i, j = min(i, j), max(i, j)
        if level.get((i, j), "z") > lv:
            level[(i, j)] = lv

    first = {}
    for i, k in enumerate(exact_key):
        if len(k) > 25:
            if k in first: link(first[k], i, "a-exact")
            else: first[k] = i
    vec = TfidfVectorizer(sublinear_tf=True, token_pattern=r"(?u)\b[a-zA-Z0-9][a-zA-Z0-9]+\b", dtype=np.float32)
    S = vec.fit_transform([q["s"] + " " + " ".join(o) for q, o in zip(Q, opts)])
    for start in range(0, n, 1000):
        sim = (S[start:start + 1000] @ S.T).toarray()
        ii, jj = np.nonzero(sim >= 0.80)
        for a, j in zip(ii, jj):
            i = start + int(a); j = int(j)
            if j <= i: continue
            sc = float(sim[a, j])
            same_ans = ans[i] and ans[i] == ans[j]
            if sc >= 0.90 and same_ans: link(i, j, "b-same")
            elif same_ans or sc >= 0.90: link(i, j, "c-likely")

    out = {}
    for name, levels in (("certain", ("a-exact", "b-same")), ("with_likely", ("a-exact", "b-same", "c-likely"))):
        for x in range(n): parent[x] = x
        for (i, j), lv in level.items():
            if lv in levels: parent[find(i)] = find(j)
        groups = defaultdict(list)
        for x in range(n): groups[find(x)].append(x)
        groups = [g for g in groups.values() if len(g) > 1]
        extra_pyq = extra_own = own_rep_pyq = 0
        for g in groups:
            p = [x for x in g if is_pyq[x]]; o = [x for x in g if not is_pyq[x]]
            if p:
                extra_pyq += len(p) - 1      # the PYQ asked once; its other copies are extra
                own_rep_pyq += len(o)        # own MCQs that repeat a PYQ
            else:
                extra_own += len(o) - 1
        out[name] = {"groups": len(groups), "extra_pyq_copies": extra_pyq, "own_mcqs_repeating_a_pyq": own_rep_pyq,
                     "extra_own_copies": extra_own}
        if name == "with_likely":
            G = []
            for g in groups:
                lv = max((level.get((min(a, b), max(a, b)), "") for a in g for b in g if a != b), default="")
                best = "certain" if all(any(level.get((min(a, b), max(a, b)), "z") <= "b-same" for b in g if b != a) for a in g) else "likely"
                G.append({"level": best, "q": [{"id": Q[x]["id"], "src": Q[x].get("src", "app"), "at": list(where[x]),
                                                "s": Q[x]["s"][:160], "ans": (Q[x]["o"][Q[x]["a"]] if 0 <= Q[x].get("a", -1) < len(Q[x].get("o", [])) else "")[:60]}
                                               for x in sorted(g)]})
    tp, to = int(is_pyq.sum()), int(n - is_pyq.sum())
    res = {"app": app, "total": n, "pyq": tp, "own": to, **out,
           "pair_levels": dict(Counter(level.values())), "groups": G}
    json.dump(res, open(f"data/dupcensus/{app}.json", "w", encoding="utf8"), ensure_ascii=False)
    print(f"== {app}: {n} MCQs = {tp} PYQs + {to} own")
    for name in ("certain", "with_likely"):
        o = out[name]
        print(f"  {name:12}: {o['groups']} groups | extra PYQ copies {o['extra_pyq_copies']} -> unique PYQs {tp - o['extra_pyq_copies']}"
              f" | own MCQs repeating a PYQ {o['own_mcqs_repeating_a_pyq']}, own repeating own {o['extra_own_copies']}"
              f" -> unique own {to - o['own_mcqs_repeating_a_pyq'] - o['extra_own_copies']}"
              f" | unique questions in all {n - o['extra_pyq_copies'] - o['own_mcqs_repeating_a_pyq'] - o['extra_own_copies']}")


for app in sys.argv[1:] or ["complete", "group1", "group2"]:
    census(app)
