"""Group 2: Current Affairs by subject, not by month. Each Current Affairs subject (International – summits, S&T in
news, AP – government decisions, ...) was split into period topics (Sep–4 Nov 2026, Jun–Aug 2026, ..., Apr–Nov 2025)
plus "Special topics" and "Overview and data". Each subject becomes ONE topic (its "Overview and data" row, renamed to
the subject): its pages newest period first, then the special topics, then the overview; every MCQ of the subject in
it. The other rows are hidden (and take no MCQs). Every reference to a moved page is rewritten: empty.json,
notelinks.json, keyterms.json, plan.json, syllabus.json, exams.json. Then the plan MCQs and the subsection order are
rebuilt (tools/build_plan_mcq.py, tools/place_and_sort.py --sort-only).
    python3 tools/g2_ca_merge.py"""
import json, re, subprocess, sys

G = "app/src/group2/assets"
J = lambda p: json.load(open(f"{G}/{p}"))
W = lambda p, o: open(f"{G}/{p}", "w").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
B = 6
PERIODS = ["Sep–4 Nov 2026", "Jun–Aug 2026", "Mar–May 2026", "Dec 2025–Feb 2026", "Apr–Nov 2025"]
LABEL = {"Sep–4 Nov 2026": "Sep–Nov 2026"}
KIND = PERIODS + ["Special topics", "Overview and data"]

book, ix, mcq = J(f"book{B}.json"), J("index.json"), J(f"mcq{B}.json")
rows = [r for u in book["units"] for r in u["rows"]]
irows = ix["books"][B - 1]["rows"]
subj = {}
for ri, r in enumerate(rows):
    m = re.match(r"^(.+?):\s+(.+)$", r["title"])
    if not m or m.group(1) not in KIND or irows[ri].get("hide"):
        continue
    subj.setdefault(m.group(2), []).append((KIND.index(m.group(1)), m.group(1), ri))
if not subj:
    sys.exit("already merged")

remap, hidden, report = {}, set(), []
for name, parts in subj.items():
    parts.sort()
    tgt = next((ri for k, kind, ri in parts if kind == "Overview and data"), parts[0][2])
    secs, codes, subs, srcs = [], [], [], []
    for k, kind, ri in parts:
        r = rows[ri]
        for s, sec in enumerate(r["secs"]):
            sec = dict(sec)
            if kind in PERIODS:
                sec["t"] = f"{LABEL.get(kind, kind)} · {sec['t']}"
            remap[(ri, s)] = (tgt, len(secs))
            secs.append(sec)
        codes += [c for c in r.get("codes", []) if c not in codes]
        subs += [c for c in r.get("sub", []) if c not in subs]
        srcs += [c for c in r.get("src", []) if c not in srcs]
        if ri != tgt:
            hidden.add(ri)
    T = rows[tgt]
    T["secs"], T["title"], T["codes"], T["sub"], T["src"] = secs, name[0].upper() + name[1:], codes, subs, srcs
    irows[tgt].update(title=T["title"], codes=codes, sub=subs, n=len(secs))
    # MCQs of the whole subject into the one topic
    qs, ss = [], []
    for k, kind, ri in parts:
        L = mcq["rows"].pop(str(ri), [])
        S = mcq["subs"].pop(str(ri), None) or [-1] * len(L)
        qs += L
        ss += [remap[(ri, s)][1] if s >= 0 else -1 for s in S]
    mcq["rows"][str(tgt)], mcq["subs"][str(tgt)] = qs, ss
    irows[tgt]["q"] = len(qs)
    report.append((len(qs), T["title"]))
for ri in hidden:
    irows[ri]["hide"] = True
    irows[ri]["q"] = 0
W(f"book{B}.json", book); W("index.json", ix); W(f"mcq{B}.json", mcq)


def page(ref):
    """'6:r:s[:...]' -> remapped"""
    p = ref.split(":")
    if len(p) >= 3 and p[0] == str(B) and (int(p[1]), int(p[2])) in remap:
        t, s = remap[(int(p[1]), int(p[2]))]
        return ":".join([p[0], str(t), str(s)] + p[3:])
    return ref


def row(x):
    return [B, min(t for (r, _), (t, _) in remap.items() if r == x[1])] if x[0] == B and x[1] in hidden else list(x)


def rows_list(L):
    out = []
    for x in map(row, L):
        if x not in out:
            out.append(x)
    return out


em = J("empty.json")
W("empty.json", {k: sorted(set(page(x) for x in v)) for k, v in em.items()})
nl = J("notelinks.json")
W("notelinks.json", {k: [page(x) for x in v] for k, v in nl.items()})
kt = J("keyterms.json")
nk = {}
for k, v in kt.items():
    nk.setdefault(page(k), [])
    nk[page(k)] += [x for x in v if x not in nk[page(k)]]
W("keyterms.json", nk)
plan = J("plan.json")
for d in plan["days"]:
    if d.get("rows"):
        d["rows"] = [x for x in d["rows"] if not (x["ref"][0] == B and x["ref"][1] in hidden)]
        for x in d["rows"]:
            if x["ref"][0] == B and str(x["ref"][1]) in mcq["rows"]:
                x["topic"] = rows[x["ref"][1]]["title"]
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
print(f"{len(subj)} Current Affairs subjects, {len(hidden)} period topics folded in:")
for n, t in sorted(report, reverse=True):
    print(f"  {n:5} MCQs  {t}")
