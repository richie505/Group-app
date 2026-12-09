#!/usr/bin/env python3
"""The deciding words of every statement MCQ, for the MCQ marker's Auto-mark (green: makes it right, red: makes it wrong).

    python3 tools/decisive.py export          writes data/decisive/dNNN_in.md (50 MCQs each) + dNNN.ids.json
    python3 tools/decisive.py check dNNN      checks data/decisive/dNNN.out.jsonl
    python3 tools/decisive.py status          jobs done / left
    (tools/build_trapmarks.py reads the outputs into trapmarks.json "st")

Only statement MCQs ("1. ... 2. ..." keyed "1 only", "Neither 1 nor 2" ...) that the APPSC decoding (data/pyqdecode) does
not already cover. Each statement's truth follows from the key; the helper writes the exact words that decide it.
"""
import glob, json, re, sys

A = "app/src/group2/assets"
D = "data/decisive"
CODE = re.compile(r'^[\s\d,()&a-dA-D]*(and|only|both|neither|nor|all|none|of|the|above|correct|incorrect|\s|\d|,|\(|\)|[a-dA-D]\b|[ivxIVX]+\b)*$', re.I)
ST = re.compile(r'^\s*\(?(\d{1,2}|[IVXivx]{1,4}|[a-dA-D])[.)]\s+\S')
NEG = re.compile(r'\bnot (correct|true|right|properly|rightly)|\bincorrect(ly)?\b|\bfalse\b|\bwrong(ly)?\b|\bnot correctly|\bmis-?matched\b|\buntrue\b', re.I)
PER = 50


def statements(stem):
    out = []
    for line in stem.split("\n"):
        m = ST.match(line)
        if m:
            out.append((m.group(1).upper(), line.strip()))
    return out if len(out) >= 2 else []


def truth(q):
    sts = statements(q["s"])
    labels = [l for l, _ in sts]
    o = q.get("o") or []
    a = q.get("a", -1)
    if not labels or not (0 <= a < len(o)) or not CODE.match(o[a].strip()):
        return None
    # match-the-list / ordering questions: the items are list entries, not statements
    if re.search(r"\bmatch\b|\blist[\s-]*(i|1)\b|\bcodes?\s*:?\s*a\s*b\s*c", q["s"], re.I) or any(re.fullmatch(r"\s*\d(\s*[-–]?\s*\d){2,}\s*", x) for x in o):
        return None
    # "A-2, B-3 ..." options: a match-the-list question, its A-D items are list entries, not statements
    if any(len(re.findall(r'\b[A-Da-d]\s*[-–—:]\s*(?:\d|[ivxIVX]+)\b', x)) >= 2 for x in o):
        return None
    opt = o[a].strip()
    named = {x.upper() for x in re.findall(r'\b(\d{1,2}|[IVXivx]{1,4}|[a-dA-D])\b', opt)} & set(labels)
    low = opt.lower()
    if low.startswith(("neither", "none")):
        listed = set()
    elif named:
        listed = named
    elif low.startswith(("both", "all")):
        listed = set(labels)
    else:
        return None
    # the question's own lines (before or after the statements) say whether it asks for the correct or the wrong ones
    ask = " ".join(l for l in q["s"].split("\n") if l.strip() and not ST.match(l))
    if re.search(r"\bhow many\b", ask, re.I):
        return None
    neg = bool(NEG.search(ask))
    return {l: ((l in listed) != neg) for l in labels}


def covered():
    tm = json.load(open(f"{A}/trapmarks.json"))
    return {k for k, v in tm.items() if v.get("st")}


def todo():
    have = covered()
    out = []
    for b in range(1, 7):
        m = json.load(open(f"{A}/mcq{b}.json"))
        for qs in m["rows"].values():
            for q in qs:
                if q["id"] in have:
                    continue
                t = truth(q)
                if t:
                    out.append((q, t))
    return out


def export():
    qs = todo()
    seen = set()
    uniq = []
    for q, t in qs:
        k = re.sub(r"\W", "", q["s"].lower())
        if k in seen:
            continue
        seen.add(k)
        uniq.append((q, t))
    for n in range(0, len(uniq), PER):
        job = f"d{n // PER:03d}"
        lines = [f"# Job {job}: {len(uniq[n:n + PER])} MCQs\n"]
        for q, t in uniq[n:n + PER]:
            lines.append(f"## {q['id']}")
            for l, s in statements(q["s"]):
                lines.append(f"- statement {l} [{'TRUE' if t[l] else 'FALSE'}]: {s}")
            lines.append(f"- key: {q['o'][q['a']]}")
            ex = " ".join([q.get("x") or ""] + (q.get("xs") or []) + (q.get("xa") or [])).replace("**", "")
            lines.append(f"- explanation: {ex[:900]}")
            lines.append("")
        open(f"{D}/{job}_in.md", "w").write("\n".join(lines))
        json.dump([q["id"] for q, _ in uniq[n:n + PER]], open(f"{D}/{job}.ids.json", "w"))
    print(len(qs), "statement MCQs,", len(uniq), "distinct,", (len(uniq) + PER - 1) // PER, "jobs")


def check(job):
    ids = json.load(open(f"{D}/{job}.ids.json"))
    allq = {}
    for b in range(1, 7):
        for qs in json.load(open(f"{A}/mcq{b}.json"))["rows"].values():
            for q in qs:
                allq[q["id"]] = q
    probs = []
    try:
        rows = [json.loads(l) for l in open(f"{D}/{job}.out.jsonl") if l.strip()]
    except FileNotFoundError:
        print("no output yet"); return False
    got = {r.get("id"): r for r in rows}
    for i in ids:
        r = got.get(i)
        if not r:
            probs.append(f"{i}: missing"); continue
        q = allq[i]
        t = truth(q)
        if t is None:  # left out since the job was made (match-the-list / ordering): nothing to check
            continue
        sts = dict(statements(q["s"]))
        lab = [s[0] for s in r.get("st", [])]
        if sorted(lab) != sorted(sts):
            probs.append(f"{i}: statements {lab} but the question has {list(sts)}"); continue
        for l, tv, ph in r["st"]:
            if tv not in ("T", "F") or (tv == "T") != t[l]:
                probs.append(f"{i} {l}: truth must be {'T' if t[l] else 'F'}")
            for piece in re.split(r"\s*(?:\.\.\.|…)\s*", ph):
                if not piece or piece.lower() not in sts[l].lower():
                    probs.append(f"{i} {l}: '{piece}' is not in the statement's words")
            if len(ph.split()) > 10:
                probs.append(f"{i} {l}: phrase too long ({len(ph.split())} words)")
    for p in probs[:30]:
        print(p)
    print("ok" if not probs else f"problems: {len(probs)}")
    return not probs


def status():
    jobs = sorted(glob.glob(f"{D}/d*_in.md"))
    done = [j for j in jobs if glob.glob(j.replace("_in.md", ".out.jsonl"))]
    print(f"{len(done)}/{len(jobs)} jobs have output")


if __name__ == "__main__":
    {"export": export, "status": status}.get(sys.argv[1], lambda: check(sys.argv[2]))() if sys.argv[1] != "check" else check(sys.argv[2])
