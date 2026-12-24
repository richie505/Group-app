#!/usr/bin/env python3
"""APPSC Complete follows APPSC Group 2 (owner, 24 Dec 2026). Run before every release:

    python3 tools/appsc_from_g2.py && python3 tools/build_plan_mcq.py app/src/complete/assets \
        && python3 tools/build_oneliners.py app/src/complete/assets

Starts from APPSC Complete as it was (commit BASE, the 9 Dec content) and takes from Group 2 (app/src/group2/assets):
- every MCQ both apps have (same id): Group 2's version (its updated facts, Latest lines, explanations, fixes);
- the one-liners made from an MCQ ("<id>~oN"): put just after it, so the One-liners switch works here too;
- the PYQs Group 2 added and its current affairs MCQs: put in the APPSC section that holds most of the Group 2
  section's MCQs (the two apps' notes have different sections; this vote maps them). Group 2's own notes MCQs are not
  added: they ask what APPSC's notes MCQs already ask;
- the Map tab (map.json, atlas.json): each notes page and section it points to mapped the same way, its MCQ lists
  kept to the MCQs this app has.
Last step: APPSC's own one-liners and latest-fact updates for the MCQs Group 2 never had (tools/appsc_passes.py,
data/appsc/).
Group 2's notes edits are not carried over (the pages differ); APPSC's own MCQs that Group 2 never had stay as they are.
"""
import collections, json, re, subprocess, sys

C, G = "app/src/complete/assets", "app/src/group2/assets"
BASE = "aa90637e9"
J = lambda p: json.load(open(p, encoding="utf8"))
def W(p, o): json.dump(o, open(p, "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
def base(p): return json.loads(subprocess.run(["git", "show", f"{BASE}:{C}/{p}"], capture_output=True, check=True).stdout)
MADE = re.compile(r"~o\d+$")
parent = lambda i: MADE.sub("", i)

cb = {b: base(f"mcq{b}.json") for b in range(1, 7)}
gb = {b: J(f"{G}/mcq{b}.json") for b in range(1, 7)}
gq, gplace = {}, {}
for b, m in gb.items():
    for r, qs in m["rows"].items():
        s = m["subs"].get(r, [])
        for i, q in enumerate(qs):
            gq[q["id"]] = q; gplace[q["id"]] = (b, int(r), s[i] if i < len(s) else -1)
cplace = {}
for b, m in cb.items():
    for r, qs in m["rows"].items():
        s = m["subs"].get(r, [])
        for i, q in enumerate(qs): cplace[q["id"]] = (b, int(r), s[i] if i < len(s) else -1)

# Group 2 section (and page) -> APPSC section (and page), by the MCQs they share
rv, sv = collections.defaultdict(collections.Counter), collections.defaultdict(collections.Counter)
for i, (b, r, s) in gplace.items():
    p = cplace.get(i) or cplace.get(parent(i))
    if p and p[0] == b:
        rv[(b, r)][p[1]] += 1; sv[(b, r, s)][(p[1], p[2])] += 1
rowmap = {k: v.most_common(1)[0][0] for k, v in rv.items()}
secmap = {k: v.most_common(1)[0][0] for k, v in sv.items()}
def to_c(b, r, s=None):
    if s is not None and (b, r, s) in secmap: return (b, *secmap[(b, r, s)])
    if (b, r) in rowmap: return (b, rowmap[(b, r)], -1 if s is not None else None)
    return None

# the MCQs
children = collections.defaultdict(list)
for i in gq:
    if MADE.search(i): children[parent(i)].append(i)
added = collections.defaultdict(list)  # (b, r, s) -> Group 2 MCQs new to APPSC
PYQ = lambda q: (q.get("src") or "") not in ("app", "rocket", "ca", "?", "")
for i, (b, r, s) in gplace.items():
    if i in cplace or MADE.search(i): continue
    # only past-paper questions APPSC lacks and the current affairs rounds (Group 2's own notes MCQs would repeat
    # what APPSC's notes MCQs already ask)
    if not (PYQ(gq[i]) or gq[i].get("src") == "ca"): continue
    t = to_c(b, r, s)
    if t: added[t].append(i)
links = base("notelinks.json")
glinks = J(f"{G}/notelinks.json")
n = collections.Counter()
for b, m in cb.items():
    for r in list(m["rows"]):
        qs, subs = m["rows"][r], m["subs"].get(r)
        nq, ns = [], []
        def put(q, s):
            nq.append(q)
            if subs is not None: ns.append(s)
        for i, q in enumerate(qs):
            s = subs[i] if subs is not None else -1
            if q["id"] in gq: q = gq[q["id"]]; n["updated"] += 1
            put(q, s)
            for c in children.get(q["id"], []):
                put(gq[c], s); n["one-liners"] += 1
                if q["id"] in links: links[c] = links[q["id"]]
        for (bb, rr, ss), ids in added.items():
            if bb == b and rr == int(r):
                for i in ids:
                    put(gq[i], ss if subs is not None else -1); n["added"] += 1
                    for c in children.get(i, []): put(gq[c], ss); n["one-liners"] += 1
        m["rows"][r] = nq
        if subs is not None: m["subs"][r] = ns
    W(f"{C}/mcq{b}.json", m)
W(f"{C}/notelinks.json", links)
have = {q["id"] for m in cb.values() for qs in m["rows"].values() for q in qs}
ix = base("index.json")
for b, m in cb.items():
    for r, qs in m["rows"].items(): ix["books"][b - 1]["rows"][int(r)]["q"] = len(qs)
W(f"{C}/index.json", ix)

# the Map tab
mp = J(f"{G}/map.json")
def page(t):  # [b, r, s] of Group 2 -> APPSC's
    x = to_c(t[0], t[1], t[2]) if t else None
    return list(x) if x else None
for L in mp["layers"]:
    if L.get("b") and L.get("r") is not None:
        x = to_c(L["b"], L["r"]); L["r"] = x[1] if x else L["r"]
    for it in L["i"]:
        if it.get("q"): it["q"] = [i for i in it["q"] if i in have]
        if it.get("l"):
            p = page(it["l"])
            if p: it["l"] = p
            else: del it["l"]
        if it.get("f"):
            it["f"] = [[f[0], *page(f[1:4])] for f in it["f"] if page(f[1:4])]
        if it.get("d", "").startswith("Named in "):
            it["d"] = f"Named in {len(it.get('q', []))} of your MCQs" if it.get("q") else ""
W(f"{C}/map.json", mp)
at = J(f"{G}/atlas.json")
for kind in at.get("aq", {}).values():
    for k in list(kind): kind[k] = [i for i in kind[k] if i in have]
W(f"{C}/atlas.json", at)
print(dict(n), "| sections mapped:", len(rowmap), "| total MCQs:", len(have))
subprocess.run([sys.executable, "tools/appsc_passes.py", "apply"], check=True)
