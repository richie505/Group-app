"""After the long-explanation import: take out the UPSC / other-state PYQs the triage or the helpers judged unfit,
and re-file the misfiled ones.
  removed – triage "out" / "drop" (data/pyqlong/triage), helper "drop" fields (jobs/*.out.jsonl), and the ids on
            "drop" or "duplicate"/"dedupe" lines of data/pyqlong/misfit.txt (for a duplicate the first id is kept)
  re-filed – triage "move" ("to") and helper "misfit": the PYQ goes to the topic / subsection (hidden, beyond-syllabus topics included) whose title is
            closest (TF-IDF) to the target named, with the question's own stem as a tie-breaker; one whose closest
            topic is hidden (beyond the Group 2 syllabus) is taken out
Then run tools/pyqlong_handfix.py and tools/place_and_sort.py. Re-runnable (a re-filed PYQ already in place stays).
    python3 tools/pyqlong_ot_apply.py"""
import glob, json, re
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import linear_kernel

G = "app/src/group2/assets"
ID = re.compile(r"\by[0-9a-f]{11}\b")
drop, target = set(), {}
for f in glob.glob("data/pyqlong/triage/*.jsonl"):
    for x in map(json.loads, open(f)):
        if x["v"] in ("out", "drop"): drop.add(x["id"])
        elif x["v"] == "move" and x.get("to"): target[x["id"]] = x["to"]
for f in glob.glob("data/pyqlong/jobs/*.out.jsonl"):
    for l in open(f):
        if not l.strip(): continue
        o = json.loads(l)
        if o.get("drop"): drop.add(o["id"])
        elif o.get("misfit"): target[o["id"]] = o["misfit"]
for l in open("data/pyqlong/misfit.txt"):
    ids = ID.findall(l)
    if re.search(r"\bdrop\b", l) and not re.search(r"keep or drop", l): drop.update(ids[:1])
    elif re.search(r"dupl|dedupe", l) and len(ids) > 1: drop.update(ids[1:])

ix = json.load(open(f"{G}/index.json"))
cand, text = [], []
for b, bk in enumerate(ix["books"], 1):
    for r, row in enumerate(bk["rows"]):
        subs = row.get("sub") or [""]
        for k, s in enumerate(subs):
            cand.append((b, r, k if row.get("sub") else -1))
            text.append(f"{bk['title']} {row['title']} {row['title']} {s}")
vec = TfidfVectorizer(stop_words="english", sublinear_tf=True, ngram_range=(1, 2)).fit(text)
C = vec.transform(text)

books = {b: json.load(open(f"{G}/mcq{b}.json")) for b in range(1, 7)}
where, moved, gone = {}, [], 0
for b, m in books.items():
    for r, qs in m["rows"].items():
        subs = m["subs"].get(r) or [-1] * len(qs)
        keep = []
        for q, s in zip(qs, subs):
            if q["id"] in drop:
                gone += 1; continue
            if q["id"] in target:
                t = target[q["id"]]
                qv = vec.transform([f"{t} {t} {t} {q['s'][:300]}"])
                bb, rr, kk = cand[int(linear_kernel(qv, C)[0].argmax())]
                if (bb, rr) != (b, int(r)):
                    moved.append((bb, rr, kk, q)); continue
            keep.append((s, q))
        m["rows"][r] = [q for _, q in keep]
        if m["subs"].get(r) is not None: m["subs"][r] = [s for s, _ in keep]
for bb, rr, kk, q in moved:
    m = books[bb]; r = str(rr)
    m["rows"].setdefault(r, []).append(q)
    if ix["books"][bb - 1]["rows"][rr].get("sub"):
        m["subs"].setdefault(r, [0] * (len(m["rows"][r]) - 1)).append(max(kk, 0))
hidden = 0   # a PYQ whose closest topic is a hidden (beyond the Group 2 syllabus) one leaves the app
for b, m in books.items():
    for r in list(m["rows"]):
        if ix["books"][b - 1]["rows"][int(r)].get("hide") and m["rows"][r]:
            hidden += len(m["rows"][r]); drop.update(q["id"] for q in m["rows"][r])
            m["rows"][r] = []
            if m["subs"].get(r) is not None: m["subs"][r] = []
for b, m in books.items():
    for r, qs in m["rows"].items(): ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
    open(f"{G}/mcq{b}.json", "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
open(f"{G}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))
solved = json.load(open(f"{G}/solved.json"))
for i in drop: solved.pop(i, None)
open(f"{G}/solved.json", "w").write(json.dumps(solved, ensure_ascii=False, separators=(",", ":")))
json.dump([[q["id"], bb, rr, kk, target[q["id"]]] for bb, rr, kk, q in moved],
          open("data/pyqlong/refiled.json", "w"), ensure_ascii=False, indent=0)
print(f"beyond-syllabus topic {hidden}, removed {gone} (of {len(drop)} listed), re-filed {len(moved)} (of {len(target)} named)")
