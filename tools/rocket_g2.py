#!/usr/bin/env python3
"""APPSC Rocket One-liners made like the Group 2 app (owner's request, 5 Dec 2026):

  1. Group 2 topics only: the topics the Group 2 app hides are hidden here too, and their one-liners dropped.
  2. Current Affairs at Group 2 level: book 6 = the Group 2 app's exam-level Current Affairs notes, with its own
     one-line MCQs (no past-paper questions); the daily download and the "New current affairs" list (edition.json).
  3. The official-syllabus view: every one-liner filed under a Group 2 syllabus line ("lf"), and the syllabus
     tree with this app's counts (no real papers: it has no past-paper questions).

    python3 tools/rocket_g2.py            rewrites app/src/rocketoneliner/assets (the old files stay in git)

Then: ./gradlew :app:rocketonelinerAssets, tools/build_plan_mcq.py on the merged assets, copy planmcq.json back.
"""
import collections, json, os, re

G, R = "app/src/group2/assets", "app/src/rocketoneliner/assets"
J = lambda p: json.load(open(p))
W = lambda p, d: open(p, "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))
STOP = set("the a an of in on at to for and or is was were are by with which who what when where from as its it that this "
           "these those following correct statement statements consider india indian not only both one two how many".split())
tok = lambda s: {w for w in re.findall(r"[a-z0-9]+", str(s).lower()) if w not in STOP and len(w) > 2}


def one_liner(q):
    o = q.get("o") or []
    return (not q["id"].startswith("y") and "\n" not in q["s"] and 0 < len(q["s"]) <= 160 and len(o) == 4
            and len({x.strip().lower() for x in o}) == 4 and q.get("a") in (0, 1, 2, 3) and (q.get("x") or "").strip()
            and not any(not x.strip() or "**" in x for x in o))


def main():
    gix, rix = J(f"{G}/index.json"), J(f"{R}/index.json")
    syl = J(f"{G}/syllabus.json")
    leaves = {lf["code"]: lf for s in syl["subjects"] for u in s["units"] for ph in u["phrases"] for lf in ph["leaves"]}
    phrase_of = {lf["code"]: ph["text"] for s in syl["subjects"] for u in s["units"] for ph in u["phrases"] for lf in ph["leaves"]}
    row_leaves = collections.defaultdict(list)
    for code, lf in leaves.items():
        for b, r in lf["rows"]:
            row_leaves[(b, r)].append(code)
    stats = collections.Counter()

    # 1 + 3: books 1-5 - hide what Group 2 hides, file every one-liner under a syllabus line
    for b in range(1, 6):
        m = J(f"{R}/mcq{b}.json")
        gm = J(f"{G}/mcq{b}.json")
        grows, rrows = gix["books"][b - 1]["rows"], rix["books"][b - 1]["rows"]
        for i, (g, r) in enumerate(zip(grows, rrows)):
            assert g["title"] == r["title"], (b, i, g["title"], r["title"])
            if g.get("hide"):
                r["hide"] = True
            else:
                r.pop("hide", None)
        for key in list(m["rows"]):
            row = int(key)
            if grows[row].get("hide") or not row_leaves.get((b, row)):
                stats["dropped (Group 1 only)"] += len(m["rows"][key])
                del m["rows"][key]
                m["subs"].pop(key, None)
                continue
            cands = row_leaves[(b, row)]
            # the line Group 2's own MCQs of this topic are filed under most often breaks ties
            prior = collections.Counter(q.get("lf") for q in gm["rows"].get(key, []) if q.get("lf") in cands)
            words = {c: tok(leaves[c]["text"] + " " + phrase_of[c]) for c in cands}
            top = max(prior.values()) if prior else 1
            for q in m["rows"][key]:
                t = tok(q["s"] + " " + q["o"][q["a"]] + " " + q.get("x", ""))
                q["lf"] = max(cands, key=lambda c: (len(t & words[c]) * 3 + 2 * prior.get(c, 0) / top, -cands.index(c)))
                stats["filed"] += 1
        for i, r in enumerate(rrows):
            r["q"] = len(m["rows"].get(str(i), []))
        W(f"{R}/mcq{b}.json", m)

    # 2: Current Affairs = the Group 2 app's, with its one-line MCQs
    gm6 = J(f"{G}/mcq6.json")
    m6 = {"rows": {}, "subs": {}, "units": {}}
    for key, qs in gm6["rows"].items():
        keep = [(q, s) for q, s in zip(qs, gm6["subs"][key]) if one_liner(q)]
        stats["CA one-liners kept"] += len(keep)
        stats["CA not one-liners / PYQs left out"] += len(qs) - len(keep)
        if keep:
            m6["rows"][key] = [q for q, _ in keep]
            m6["subs"][key] = [s for _, s in keep]
    W(f"{R}/mcq6.json", m6)
    with open(f"{G}/book6.json") as f:
        open(f"{R}/book6.json", "w").write(f.read())
    rix["books"][5] = json.loads(json.dumps(gix["books"][5]))
    for i, r in enumerate(rix["books"][5]["rows"]):
        r["q"] = len(m6["rows"].get(str(i), []))
    W(f"{R}/index.json", rix)

    ed = J(f"{R}/edition.json")
    ged = J(f"{G}/edition.json")
    have = {q["id"] for qs in m6["rows"].values() for q in qs}
    for k in ("caUpTo", "caIso"):
        ed[k] = ged[k]
    ed["caUpdates"] = [dict(u, ids=[i for i in u["ids"] if i in have]) for u in ged.get("caUpdates", [])]
    W(f"{R}/edition.json", ed)

    # page lists of book 6 (key terms, empty pages) follow the Group 2 notes
    for name in ("keyterms.json", "empty.json"):
        mine, theirs = J(f"{R}/{name}"), J(f"{G}/{name}")
        if name == "keyterms.json":
            mine = {k: v for k, v in mine.items() if not k.startswith("6:")}
            mine.update({k: v for k, v in theirs.items() if k.startswith("6:")})
        else:
            mine = {k: [x for x in v if not x.startswith("6:")] + [x for x in theirs.get(k, []) if x.startswith("6:")] for k, v in mine.items()}
        W(f"{R}/{name}", mine)

    # Group 2's exam list and plan (Group 1's topics are gone)
    for name in ("exams.json", "plan.json"):
        if os.path.exists(f"{R}/{name}"):
            os.remove(f"{R}/{name}")

    # the syllabus tree with this app's counts
    counts = collections.Counter()
    for b in range(1, 7):
        for qs in J(f"{R}/mcq{b}.json")["rows"].values():
            for q in qs:
                counts[q.get("lf", "")] += 1
    for lf in leaves.values():
        lf["q"], lf["pyq"], lf["g2"], lf["years"] = counts.get(lf["code"], 0), 0, 0, []
    syl["papers"] = []
    W(f"{R}/syllabus.json", syl)

    # short notes: every topic now matches Group 2's
    with open(f"{G}/revnotes.json") as f:
        open(f"{R}/revnotes.json", "w").write(f.read())

    total = sum(len(qs) for b in range(1, 7) for qs in J(f"{R}/mcq{b}.json")["rows"].values())
    print(dict(stats), "MCQs now", total)


if __name__ == "__main__":
    main()
