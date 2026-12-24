#!/usr/bin/env python3
"""Two ways to practise Group 2's MCQs (the app's "One-liners only" switch, ProgressStore.oneLinersOnly):

  on  - one-liners: the one-liners made from MCQs ("<id>~oN"), without the long originals they were made from
  off - originals:  every MCQ as it was, without any of the one-liners made from them

The one-liner conversion (tools/oneliner_convert.py, commit 01ae9ff11) kept the PYQs but replaced 2,993 app MCQs
with their one-liners. `restore` puts those originals back from the commit before it (in their place, just before
their one-liners, with their notes links, map / plan places and worked solutions); an original whose one-liners
were all removed since is left out. `build` writes oneliners.json: which ids each way hides, and how many of them
each section and syllabus line holds, so every count in the app matches what practice shows.

    python3 tools/build_oneliners.py restore     (once; safe to run again)
    python3 tools/build_oneliners.py build       (after any change to the MCQs; the Group 2 tests check it)
"""
import collections, glob, json, os, re, subprocess, sys

A = "app/src/group2/assets"
BEFORE = "01ae9ff11^"
J = lambda p: json.load(open(f"{A}/{p}", encoding="utf8"))
def W(p, o): json.dump(o, open(f"{A}/{p}", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
def old(p): return json.loads(subprocess.run(["git", "show", f"{BEFORE}:{A}/{p}"], capture_output=True, check=True).stdout)
PYQ = lambda q: (q.get("src") or "") not in ("app", "rocket", "ca", "?", "")
MADE = re.compile(r"~o\d+$")
base = lambda i: MADE.sub("", i)


def restore():
    repl = [json.loads(l)["from"] for l in open("data/oneliners/applied.jsonl") if l.strip()]
    olds = {}
    for b in range(1, 7):
        for qs in old(f"mcq{b}.json")["rows"].values():
            for q in qs:
                if q["id"] in repl: olds[q["id"]] = q
    books = {b: J(f"mcq{b}.json") for b in range(1, 7)}
    have = {q["id"] for m in books.values() for qs in m["rows"].values() for q in qs}
    put, skipped = [], 0
    for b, m in books.items():
        for r in m["rows"]:
            qs, subs = m["rows"][r], m["subs"].get(r)
            nq, ns = [], []
            for i, q in enumerate(qs):
                o = base(q["id"])
                if q["id"] != o and o in olds and o not in have:
                    nq.append(olds[o]); have.add(o); put.append(o)
                    if subs is not None: ns.append(subs[i])
                nq.append(q)
                if subs is not None: ns.append(subs[i])
            m["rows"][r] = nq
            if subs is not None: m["subs"][r] = ns
    skipped = len([o for o in olds if o not in have])
    for b, m in books.items(): W(f"mcq{b}.json", m)
    put = set(put)
    first = {}  # original -> its first one-liner still in the app
    for m in books.values():
        for qs in m["rows"].values():
            for q in qs:
                o = base(q["id"])
                if o in put and q["id"] != o: first.setdefault(o, q["id"])
    # notes links, the plan, map / atlas lists: the original next to its one-liners
    links = J("notelinks.json"); oldlinks = old("notelinks.json")
    for o in put:
        if o in oldlinks: links[o] = oldlinks[o]
        elif first[o] in links: links[o] = links[first[o]]
    W("notelinks.json", links)
    def with_orig(lst):
        out, seen = [], set(lst)
        for x in lst:
            o = base(x)
            if o in put and o not in seen: out.append(o); seen.add(o)
            out.append(x)
        return out
    W("planmcq.json", [with_orig(d) for d in J("planmcq.json")])
    mp = J("map.json")
    for L in mp["layers"]:
        for it in L["i"]:
            if it.get("q"): it["q"] = with_orig(it["q"])
    W("map.json", mp)
    at = J("atlas.json")
    for kind in at.get("aq", {}).values():
        for name in list(kind): kind[name] = with_orig(kind[name])
    W("atlas.json", at)
    # worked solutions dropped by the conversion
    for p in sorted(glob.glob(f"{A}/solved/*.json")):
        name = os.path.relpath(p, A)
        try: o = old(name)
        except subprocess.CalledProcessError: continue
        back = {k: v for k, v in o.items() if k in put}
        if back:
            s = J(name); s.update(back); W(name, s)
    # syllabus lines count the originals again
    lf = collections.Counter(olds[o].get("lf", "") for o in put)
    sy = J("syllabus.json")
    for s in sy["subjects"]:
        for u in s["units"]:
            for ph in u["phrases"]:
                for l in ph["leaves"]:
                    l["q"] += lf.get(l["code"], 0)
    W("syllabus.json", sy)
    ix = J("index.json")
    for b, m in books.items():
        for r, qs in m["rows"].items(): ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
    W("index.json", ix)
    print(f"{len(put)} originals restored; {skipped} left out (their one-liners were removed since)")


def build():
    ix = J("index.json")
    books = {b: J(f"mcq{b}.json") for b in range(1, 7)}
    ids = {q["id"] for m in books.values() for qs in m["rows"].values() for q in qs}
    parents = {base(i) for i in ids if MADE.search(i)}
    out = {"orig": [], "made": []}
    cnt = {k: collections.Counter() for k in ("rowsO", "rowsM", "leavesO", "leavesOP", "leavesM")}
    for b, m in books.items():
        for r, qs in m["rows"].items():
            for q in qs:
                lf = q.get("lf", "")
                if MADE.search(q["id"]):
                    out["made"].append(q["id"]); cnt["rowsM"][f"{b}:{r}"] += 1
                    if lf: cnt["leavesM"][lf] += 1
                elif q["id"] in parents:
                    out["orig"].append(q["id"]); cnt["rowsO"][f"{b}:{r}"] += 1
                    if lf:
                        cnt["leavesO"][lf] += 1
                        if PYQ(q): cnt["leavesOP"][lf] += 1
    out = {"orig": sorted(set(out["orig"])), "made": sorted(set(out["made"])), **cnt}
    W("oneliners.json", out)
    print(f"one-liners on hides {len(out['orig'])} originals; off hides {len(out['made'])} one-liners")


{"restore": restore, "build": build}[sys.argv[1]]()
