"""Move MCQs filed under the wrong section of the right topic: the answer is not in the section they sit in, but it
is in another section of the same topic, together with most of the stem's key words.

    python3 tools/refile_mcq.py [assets=app/src/group2/assets]
Only the MCQ's section (subs) changes; the topic, id and everything else stay. Then place_and_sort.py --sort-only
and build_plan_mcq.py.
"""
import collections, json, re, sys
sys.path.insert(0, "tools")
from g2_clean import line_refs, rows_of

A = sys.argv[1] if len(sys.argv) > 1 else "app/src/group2/assets"
norm = lambda t: re.sub(r"[^a-z0-9]+", " ", t.lower()).strip()
STOP = set("the of and in a an to is was by for on at with from which who what as its it are be or".split())
words = lambda t, n: [x for x in norm(t).split() if x not in STOP and len(x) > n]


def found(ans, txt):
    a = norm(ans)
    if a and a in txt: return True
    w = words(ans, 2)
    return bool(w) and sum(x in txt for x in w) / len(w) >= 0.6


def stemscore(stem, txt):
    w = words(stem, 3)
    return sum(x in txt for x in w) / len(w) if w else 0


def statement_key(ans):
    a = ans.lower()
    return re.search(r"\b(only|both|all|none|neither|and)\b", a) and re.search(r"\b(1|2|3|i|ii|a|b)\b", a)


moved = 0
for b in range(1, 7):
    rows = rows_of(json.load(open(f"{A}/book{b}.json")))
    p = f"{A}/mcq{b}.json"
    m = json.load(open(p))
    for r, qs in m["rows"].items():
        sect = collections.defaultdict(list)
        for ref, k, t, h in line_refs(rows[int(r)]):
            sect[int(ref.split(":")[0])].append(t + " " + h)
        S = {k: norm(" ".join(v)) for k, v in sect.items()}
        subs = m["subs"][r]
        for i, q in enumerate(qs):
            if not (isinstance(q.get("a"), int) and 0 <= q["a"] < len(q["o"])): continue
            ans = q["o"][q["a"]]
            if statement_key(ans) or found(ans, S.get(subs[i], "")): continue
            best = max(((stemscore(q["s"], v), k) for k, v in S.items() if k != subs[i] and found(ans, v)), default=None)
            if best and best[0] >= 0.4:
                subs[i] = best[1]; moved += 1
    open(p, "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
print(moved, "MCQs moved to the section that holds their fact")
