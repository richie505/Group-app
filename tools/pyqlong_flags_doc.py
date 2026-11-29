"""docs/G2_PYQ_key_flags.md from data/pyqlong/flags.json: every doubtful key the long-explanation helpers flagged,
with the question as it now stands in Group 2 (APPSC Group 2 papers first, then other APPSC exams, then others).
    python3 tools/pyqlong_flags_doc.py"""
import json, re

G = "app/src/group2/assets"
qs = {q["id"]: q for b in range(1, 7) for L in json.load(open(f"{G}/mcq{b}.json"))["rows"].values() for q in L}
flags = [f for f in json.load(open("data/pyqlong/flags.json")) if f[0] in qs]


def grp(q):
    s = q.get("src") or ""
    if "APPSC" in s.upper() and re.search(r"group[\s-]*(ii|2)\b", s, re.I):
        return 0
    return 1 if "APPSC" in s.upper() else 2


flags.sort(key=lambda f: (grp(qs[f[0]]), qs[f[0]].get("src") or ""))
names = ["APPSC Group 2 papers", "Other APPSC exams", "UPSC and other states"]
out = ["# Group 2 PYQs – answer keys that look doubtful", "",
       f"{len(flags)} questions. The app keeps every published key; each explanation explains the keyed answer and "
       "mentions the doubt. Tell me the numbers you want changed.", ""]
n, cur = 0, None
for i, why in flags:
    q = qs[i]
    if grp(q) != cur:
        cur = grp(q); c = sum(1 for f in flags if grp(qs[f[0]]) == cur)
        out += [f"# {names[cur]} ({c})", ""]
    n += 1
    stem = " ".join(q["s"].split())
    out += [f"## {n}. {q.get('src') or ''} – {stem}", ""]
    for k, o in enumerate(q["o"]):
        out.append(f"**({k + 1}) {o}** ← key" if k == q["a"] else f"({k + 1}) {o}")
    out += ["", f"Doubt: {why}", f"ID: `{i}`", ""]
open("docs/G2_PYQ_key_flags.md", "w").write("\n".join(out))
print(n, "flags written")
