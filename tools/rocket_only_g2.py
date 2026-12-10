#!/usr/bin/env python3
"""APPSC Rocket One-liners, Group 2 only, Rocket content only (owner's request, 10 Dec 2026).

Starts from tools/rocket_g2.py's output (Group 2 topics only, every one-liner under a Group 2 syllabus line) and puts
the Rocket content back where that step had taken the Group 2 app's:

  - Current Affairs (book 6): Rocket's own notes and one-liners (as in 4.31, git 85dac3e82), all 116 topics shown,
    each one-liner filed under a Group 2 syllabus line;
  - no Group 2 short notes (revnotes.json empty) and no daily Current Affairs download (edition.json without caIso).

    python3 tools/rocket_only_g2.py

Then: ./gradlew :app:rocketonelinerAssets, tools/build_plan_mcq.py on the merged assets, copy planmcq.json back.
"""
import collections, json, re, subprocess

G, R, OLD = "app/src/group2/assets", "app/src/rocketoneliner/assets", "85dac3e82"
J = lambda p: json.load(open(p))
W = lambda p, d: open(p, "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))
OJ = lambda name: json.loads(subprocess.check_output(["git", "show", f"{OLD}:{R}/{name}"]))
STOP = set("the a an of in on at to for and or is was were are by with which who what when where from as its it that this "
           "these those following correct statement statements consider india indian not only both one two how many".split())
tok = lambda s: {w for w in re.findall(r"[a-z0-9]+", str(s).lower()) if w not in STOP and len(w) > 2}


def main():
    syl = J(f"{R}/syllabus.json")
    leaves = {lf["code"]: lf for s in syl["subjects"] for u in s["units"] for ph in u["phrases"] for lf in ph["leaves"]}
    phrase_of = {lf["code"]: ph["text"] for s in syl["subjects"] for u in s["units"] for ph in u["phrases"] for lf in ph["leaves"]}
    row_leaves = collections.defaultdict(list)
    for code, lf in leaves.items():
        for b, r in lf["rows"]:
            row_leaves[(b, r)].append(code)
    words = {c: tok(leaves[c]["text"] + " " + phrase_of[c]) for c in leaves}

    # book 6: Rocket's Current Affairs, every topic shown
    rix, oix = J(f"{R}/index.json"), OJ("index.json")
    rix["books"][5] = oix["books"][5]
    rows = rix["books"][5]["rows"]
    for r in rows:
        r.pop("hide", None)
    # a period topic ("Sep–4 Nov 2026: International - ...") goes with the syllabus lines of its subject's head topic
    gtitles = [r["title"] for r in J(f"{G}/index.json")["books"][5]["rows"]]
    def head(i):
        if row_leaves.get((6, i)):
            return i
        rest = rows[i]["title"].split(": ", 1)[-1]
        for j, t in enumerate(gtitles):
            if row_leaves.get((6, j)) and (t == rest or t.startswith(rest[:40]) or rest.startswith(t[:40])):
                return j
        return None
    region = {"International": "P4.1.1", "National": "P4.1.2", "Andhra": "P4.1.3"}
    m6 = OJ("mcq6.json")
    stats = collections.Counter()
    for key, qs in m6["rows"].items():
        i = int(key)
        h = head(i)
        cands = row_leaves.get((6, h), []) if h is not None else []
        if not cands:
            t = rows[i]["title"]
            cands = [v for k, v in region.items() if k in t and v in leaves] or ["P4.1.2"]
        for q in qs:
            t = tok(q["s"] + " " + q["o"][q["a"]] + " " + q.get("x", ""))
            q["lf"] = max(cands, key=lambda c: (len(t & words[c]), -cands.index(c)))
            stats["CA filed"] += 1
        rows[i]["q"] = len(qs)
    W(f"{R}/mcq6.json", m6)

    # the study plan: Group 2's, each period topic read on the days of its head topic
    periods = collections.defaultdict(list)
    for i in range(len(rows)):
        h = head(i)
        if h is not None and h != i:
            periods[h].append(i)
    plan = J(f"{G}/plan.json")
    for d in plan["days"]:
        out = []
        for r in d["rows"]:
            out.append(r)
            ref = r.get("ref")
            if ref and ref[0] == 6:
                out += [dict(r, ref=[6, i], topic=rows[i]["title"]) for i in periods.get(ref[1], [])]
        d["rows"] = out
    W(f"{R}/plan.json", plan)
    with open(f"{R}/book6.json", "w") as f:
        f.write(subprocess.check_output(["git", "show", f"{OLD}:{R}/book6.json"]).decode())
    W(f"{R}/index.json", rix)

    # edition: no daily download of the Group 2 app's Current Affairs
    W(f"{R}/edition.json", OJ("edition.json"))
    # no Group 2 short notes
    W(f"{R}/revnotes.json", {})
    # key terms and empty pages of book 6: Rocket's
    for name in ("keyterms.json", "empty.json"):
        mine, old = J(f"{R}/{name}"), OJ(name)
        if name == "keyterms.json":
            mine = {k: v for k, v in mine.items() if not k.startswith("6:")}
            mine.update({k: v for k, v in old.items() if k.startswith("6:")})
        else:
            mine = {k: [x for x in v if not x.startswith("6:")] + [x for x in old.get(k, []) if x.startswith("6:")] for k, v in mine.items()}
        W(f"{R}/{name}", mine)

    # syllabus counts
    counts = collections.Counter()
    for b in range(1, 7):
        for qs in J(f"{R}/mcq{b}.json")["rows"].values():
            for q in qs:
                counts[q.get("lf", "")] += 1
    for lf in leaves.values():
        lf["q"] = counts.get(lf["code"], 0)
    W(f"{R}/syllabus.json", syl)
    total = sum(len(qs) for b in range(1, 7) for qs in J(f"{R}/mcq{b}.json")["rows"].values())
    shown = sum(1 for b in rix["books"] for r in b["rows"] if not r.get("hide"))
    print(dict(stats), "MCQs now", total, "topics shown", shown)


if __name__ == "__main__":
    main()
