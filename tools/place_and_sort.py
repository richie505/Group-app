"""Placement and order of every MCQ in Group 1 / Group 2 (and Complete, the Group 1 master):

1. re-file the MCQs checked by hand (data/placefix_*.jsonl: keep, or move to a candidate topic/subsection)
2. Group 2: each MCQ's syllabus line (lf) agrees with the topic it is filed under – when that topic is not under its
   line, the line is taken from the lines that do list the topic (the closest by wording)
3. every subsection in one order:
     the app's own exam's APPSC PYQs (Group 2 app: Group 2 / II papers; Group 1 / Complete: Group 1 / I), newest first
     -> other APPSC exams' PYQs, newest first -> UPSC and other states' PYQs, newest first -> the app's own MCQs in
     their notes order
4. index.json row counts, the plan (tools/build_plan_mcq.py) and Group 2's syllabus counts rebuilt
    python3 tools/place_and_sort.py"""
import glob, json, re, subprocess, sys

sys.path.insert(0, "tools")
from sklearn.feature_extraction.text import TfidfVectorizer  # noqa: E402

APPS = ("complete", "group1", "group2")
todo = {}
for l in open("data/placefix_todo.jsonl"):
    x = json.loads(l); todo[(x["app"], x["id"])] = x
moves = {}
for f in sorted(glob.glob("data/placefix_[0-9].jsonl")):
    for l in open(f):
        x = json.loads(l)
        t = todo.get((x["app"], x["id"]))
        if t and "to" in x and x["to"] is not None:
            c = t["candidates"][int(x["to"])]
            moves[(x["app"], x["id"])] = (c["book"], c["row"], c["sub"])


def year(src):
    ys = re.findall(r"(19\d\d|20\d\d)", src or "")
    return max(map(int, ys)) if ys else 0


def is_pyq(q):
    return q["id"].startswith("y") and (q.get("src") or "") not in ("", "app", "ca", "rocket")


def tier(q, app):
    if not is_pyq(q):
        return 3
    s = q.get("src") or ""
    if "APPSC" not in s.upper():
        return 2
    g2 = re.search(r"group[\s-]*(ii|2)\b", s, re.I)
    g1 = re.search(r"group[\s-]*(i|1)\b", s, re.I)
    own = g2 if app == "group2" else g1
    return 0 if own else 1


for app in APPS:
    A = f"app/src/{app}/assets"
    ix = json.load(open(f"{A}/index.json"))
    M = {b: json.load(open(f"{A}/mcq{b}.json")) for b in range(1, 7)}
    # 1. moves
    moved = 0
    src_app = "group1" if app == "complete" else app
    take = {}
    for b, m in M.items():
        for r, qs in list(m["rows"].items()):
            subs = m["subs"].get(r) or [-1] * len(qs)
            keep = []
            for q, s in zip(qs, subs):
                to = moves.get((src_app, q["id"]))
                if to and (to[0], to[1]) != (b, int(r)) or to and to[2] != s:
                    if app == "complete" and (b, int(r)) != tuple(todo[(src_app, q["id"])]["now"][k] for k in ("book", "row")):
                        keep.append((s, q)); continue   # Complete files it elsewhere: leave
                    take.setdefault(to, []).append(q); moved += 1
                else:
                    keep.append((s, q))
            m["rows"][r], m["subs"][r] = [q for _, q in keep], [s for s, _ in keep]
    for (b, r, s), qs in take.items():
        m = M[b]
        m["rows"].setdefault(str(r), []).extend(qs)
        m["subs"].setdefault(str(r), []).extend([s] * len(qs))
    # 2. Group 2 syllabus lines
    relined = 0
    if app == "group2":
        syl = json.load(open(f"{A}/syllabus.json"))
        leaves = [lf for s in syl["subjects"] for u in s["units"] for p in u["phrases"] for lf in p["leaves"]]
        rows_of = {lf["code"]: {tuple(x) for x in lf["rows"]} for lf in leaves}
        by_row = {}
        for lf in leaves:
            for x in lf["rows"]:
                by_row.setdefault(tuple(x), []).append(lf)
        vec = TfidfVectorizer(stop_words="english", sublinear_tf=True).fit([lf["text"] for lf in leaves] +
                                                                           [q["s"] for m in M.values() for v in m["rows"].values() for q in v])
        for b, m in M.items():
            for r, qs in m["rows"].items():
                for q in qs:
                    lf = q.get("lf")
                    if lf == "x" or lf not in rows_of or (b, int(r)) in rows_of[lf]:
                        continue
                    cand = by_row.get((b, int(r)), [])
                    if not cand:
                        continue
                    if len(cand) > 1:
                        sim = (vec.transform([q["s"] + " " + " ".join(q["o"])]) @ vec.transform([c["text"] for c in cand]).T).toarray()[0]
                        best = cand[int(sim.argmax())]
                    else:
                        best = cand[0]
                    q["lf"] = best["code"]; relined += 1
    # 3. order
    for b, m in M.items():
        for r, qs in m["rows"].items():
            subs = m["subs"].get(r) or [-1] * len(qs)
            order = sorted(range(len(qs)), key=lambda i: ((subs[i] < 0, subs[i]), tier(qs[i], app),
                                                          -year(qs[i].get("src")) if tier(qs[i], app) < 3 else 0, i))
            m["rows"][r] = [qs[i] for i in order]
            m["subs"][r] = [subs[i] for i in order]
            ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
        open(f"{A}/mcq{b}.json", "w").write(json.dumps(m, ensure_ascii=False, separators=(",", ":")))
    open(f"{A}/index.json", "w").write(json.dumps(ix, ensure_ascii=False, separators=(",", ":")))
    subprocess.run([sys.executable, "tools/build_plan_mcq.py", A], check=True, capture_output=True)
    print(app, "moved", moved, "syllabus lines corrected", relined)

# 4. Group 2's syllabus screen counts
G = "app/src/group2/assets"
cnt = {}
for b in range(1, 7):
    for L in json.load(open(f"{G}/mcq{b}.json"))["rows"].values():
        for q in L:
            c = cnt.setdefault(q.get("lf"), [0, 0]); c[0] += 1; c[1] += q["id"].startswith("y")
syl = json.load(open(f"{G}/syllabus.json"))
for sj in syl["subjects"]:
    for u in sj["units"]:
        for ph in u["phrases"]:
            for lf in ph["leaves"]:
                lf["q"], lf["pyq"] = cnt.get(lf["code"], [0, 0])
open(f"{G}/syllabus.json", "w").write(json.dumps(syl, ensure_ascii=False, separators=(",", ":")))
print("group2 syllabus counts refreshed")
