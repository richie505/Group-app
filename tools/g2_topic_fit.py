"""Group 2: only the topics the syllabus needs (decisions by hand in data/topicfit/book<N>.out.jsonl: keep / merge
into a kept topic / drop).
  merge – the topic's pages are appended to the kept topic (in the book's order) and its MCQs go with them
  drop  – the topic is hidden; its MCQs filed under an official syllabus line move to the closest kept topic of that
          line (closest page by wording); its MCQs beyond the syllabus (lf "x") are removed
Hidden topics stay in the files (positions are how progress, the plan and links refer to topics) but show nowhere and
hold no MCQs. Every page reference is rewritten: empty.json, notelinks.json, keyterms.json, plan.json, syllabus.json,
exams.json; then the plan MCQs, the subsection order and the syllabus counts are rebuilt.
    python3 tools/g2_topic_fit.py"""
import glob, json, subprocess, sys

sys.path.insert(0, "tools")
from pyq_place import sec_text  # noqa: E402
from sklearn.feature_extraction.text import TfidfVectorizer  # noqa: E402

G = "app/src/group2/assets"
J = lambda p: json.load(open(f"{G}/{p}"))
W = lambda p, o: open(f"{G}/{p}", "w").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))

dec = {}
for f in sorted(glob.glob("data/topicfit/book*.out.jsonl")):
    for l in open(f):
        if l.strip():
            x = json.loads(l); dec[(x["b"], x["r"])] = x
ix = J("index.json")
books = {b: J(f"book{b}.json") for b in range(1, 7)}
rows = {b: [r for u in books[b]["units"] for r in u["rows"]] for b in books}
M = {b: J(f"mcq{b}.json") for b in books}


def final(b, r):
    seen = set()
    while dec.get((b, r), {}).get("d") == "merge" and (b, r) not in seen:
        seen.add((b, r)); r = dec[(b, r)]["into"]
    return r


remap, hidden, dropped = {}, set(), set()
merges = {}
for (b, r), x in dec.items():
    if ix["books"][b - 1]["rows"][r].get("hide"):
        continue
    if x["d"] == "merge":
        t = final(b, r)
        if dec.get((b, t), {}).get("d") == "drop" or t == r:
            continue
        merges.setdefault((b, t), []).append(r)
    elif x["d"] == "drop":
        dropped.add((b, r))
# merges: pages appended in book order, MCQs with them
for (b, t), srcs in merges.items():
    T = rows[b][t]
    it = ix["books"][b - 1]["rows"][t]
    for s in range(len(T["secs"])):
        remap[(b, t, s)] = (t, s)
    for r in sorted(srcs):
        R = rows[b][r]
        base = len(T["secs"])
        for s, sec in enumerate(R["secs"]):
            remap[(b, r, s)] = (t, base + s)
            T["secs"].append(sec)
        for k in ("codes", "sub", "src"):
            T[k] = T.get(k, []) + [c for c in R.get(k, []) if c not in T.get(k, [])]
        it["codes"] = it.get("codes", []) + [c for c in ix["books"][b - 1]["rows"][r].get("codes", []) if c not in it.get("codes", [])]
        qs, ss = M[b]["rows"].pop(str(r), []), M[b]["subs"].pop(str(r), None)
        ss = ss or [-1] * len(qs)
        M[b]["rows"].setdefault(str(t), []).extend(qs)
        M[b]["subs"].setdefault(str(t), []).extend([base + s if s >= 0 else -1 for s in ss])
        hidden.add((b, r))
    it["n"] = len(T["secs"])
# drops: MCQs on an official line go to the closest kept topic of that line
kept = [(b, r) for b in books for r in range(len(rows[b])) if not ix["books"][b - 1]["rows"][r].get("hide") and (b, r) not in hidden and (b, r) not in dropped]
by_code = {}
for b, r in kept:
    for c in ix["books"][b - 1]["rows"][r].get("codes", []):
        by_code.setdefault(c, []).append((b, r))
pages = {(b, r): [sec_text(s) for s in rows[b][r]["secs"]] for b, r in kept}
vec = TfidfVectorizer(stop_words="english", sublinear_tf=True).fit([" ".join(p) for p in pages.values()])
refiled = removed = 0
for b, r in sorted(dropped):
    qs, ss = M[b]["rows"].pop(str(r), []), M[b]["subs"].pop(str(r), None)
    hidden.add((b, r))
    for q in qs:
        cand = by_code.get(q.get("lf"), []) if q.get("lf") not in (None, "x") else []
        if not cand:
            removed += 1; continue
        v = vec.transform([q["s"] + " " + " ".join(q["o"])])
        best, bs, bp = None, -1, 0
        for k in cand:
            sims = (v @ vec.transform(pages[k]).T).toarray()[0] if pages[k] else [0]
            j = int(max(range(len(sims)), key=lambda i: sims[i]))
            if sims[j] > bs:
                best, bs, bp = k, sims[j], j
        M[best[0]]["rows"].setdefault(str(best[1]), []).append(q)
        M[best[0]]["subs"].setdefault(str(best[1]), []).append(bp)
        refiled += 1
for b, r in hidden:
    ix["books"][b - 1]["rows"][r]["hide"] = True
for b in books:
    for r, irow in enumerate(ix["books"][b - 1]["rows"]):
        irow["q"] = len(M[b]["rows"].get(str(r), []))
    W(f"book{b}.json", books[b]); W(f"mcq{b}.json", M[b])
W("index.json", ix)
gone = {(b, r) for b, r in dropped}


def page(ref):
    p = ref.split(":")
    if len(p) >= 3 and p[0].isdigit():
        k = (int(p[0]), int(p[1]), int(p[2]))
        if k in remap:
            t, s = remap[k]
            return ":".join([p[0], str(t), str(s)] + p[3:])
        if (k[0], k[1]) in gone:
            return None
    return ref


def row(x):
    b, r = x[0], x[1]
    if (b, r) in gone:
        return None
    if (b, r) in hidden:
        return [b, final(b, r)]
    return list(x)


def rows_list(L):
    out = []
    for x in L:
        y = row(x)
        if y and y not in out:
            out.append(y)
    return out


em = J("empty.json")
W("empty.json", {k: sorted({page(x) for x in v} - {None}) for k, v in em.items()})
nl = J("notelinks.json")
W("notelinks.json", {k: [y for y in map(page, v) if y] for k, v in nl.items() if any(page(x) for x in v)})
kt, nk = J("keyterms.json"), {}
for k, v in kt.items():
    y = page(k)
    if y:
        nk.setdefault(y, []); nk[y] += [x for x in v if x not in nk[y]]
W("keyterms.json", nk)
plan = J("plan.json")
for d in plan["days"]:
    if d.get("rows"):
        d["rows"] = [x for x in d["rows"] if (x["ref"][0], x["ref"][1]) not in hidden]
W("plan.json", plan)
syl = J("syllabus.json")
for sj in syl["subjects"]:
    for u in sj["units"]:
        for ph in u["phrases"]:
            for lf in ph["leaves"]:
                lf["rows"] = rows_list(lf["rows"])
W("syllabus.json", syl)
ex = J("exams.json")
for e in ex:
    for sj in e["subjects"]:
        for g in sj["groups"]:
            g["rows"] = rows_list(g["rows"])
            if g.get("see"):
                g["see"] = rows_list(g["see"])
W("exams.json", ex)
subprocess.run([sys.executable, "tools/build_plan_mcq.py", G], check=True, capture_output=True)
subprocess.run([sys.executable, "tools/place_and_sort.py", "--sort-only"], check=True)
shown = sum(1 for b in books for r in ix["books"][b - 1]["rows"] if not r.get("hide"))
print(f"merged {sum(len(v) for v in merges.values())} topics into {len(merges)}, dropped {len(dropped)}; "
      f"MCQs of dropped topics re-filed {refiled}, removed (beyond the syllabus) {removed}; topics shown now {shown}")
