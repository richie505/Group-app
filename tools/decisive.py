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


AR = re.compile(r'^\s*(?:(assertion|reason(?:ing)?)\s*\(?([AR])?\)?|statement[\s-]*(I{1,2}|1|2)\b)\s*[:.\-–]', re.I)


def statements(stem):
    out = []
    lines = stem.split("\n")
    for k, line in enumerate(lines):
        m = AR.match(line)
        if m:
            w = (m.group(1) or "").lower()
            lab = "A" if w.startswith("assert") else "R" if w.startswith("reason") else {"I": "A", "1": "A", "II": "R", "2": "R"}[m.group(3).upper()]
            text = line.strip()
            # "Statement I :" alone on its line: the statement is the next line
            if not line[m.end():].strip() and k + 1 < len(lines) and not AR.match(lines[k + 1]):
                text += " " + lines[k + 1].strip()
            out.append((lab, text))
            continue
        m = ST.match(line)
        if m:
            out.append((m.group(1).upper(), line.strip()))
    return out if len(out) >= 2 else []


def ar_truth(q):
    """Assertion (A) / Reason (R) and Statement-I / Statement-II questions: the truth of A and R from the keyed option."""
    sts = statements(q["s"])
    if [l for l, _ in sts] != ["A", "R"]:
        return None
    o = q.get("o") or []
    a = q.get("a", -1)
    if not (0 <= a < len(o)):
        return None
    t = re.sub(r"statement[\s-]*(ii|2)\b", "r", re.sub(r"assertion\s*\(?a\)?|reason(ing)?\s*\(?r\)?", lambda m: "a" if m.group(0).startswith("a") else "r", o[a].lower().replace("‘", "").replace("’", "").replace("'", "")).replace("(a)", "a").replace("(r)", "r"))
    t = re.sub(r"statement[\s-]*(i|1)\b", "a", t)
    t = re.sub(r"\b(correct|right)\b", "true", re.sub(r"\b(incorrect|wrong|not true|not correct)\b", "false", t))
    if re.search(r"(both )?a and r (are|is) (individually )?false|neither a nor r", t):
        return {"A": False, "R": False}
    if re.search(r"(both )?a and r (are|is) (individually )?true", t):
        return {"A": True, "R": True}
    m = re.search(r"\ba is (true|false)\b.*\br is (true|false)\b", t)
    if m:
        return {"A": m.group(1) == "true", "R": m.group(2) == "true"}
    return None


HM = re.compile(r"^\s*(?:only\s+)?(one|two|three|four|five|1|2|3|4|5)(?:\s+only)?\s*(?:(?:of the )?(?:statements?|pairs?)(?:\s+(?:is|are)\s+(?:correct|true|correctly matched))?)?\.?\s*$|^\s*(all|none|nil|all of the above|none of the above|all (?:two|three|four|five))\b", re.I)
NUM = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "1": 1, "2": 2, "3": 3, "4": 4, "5": 5}


def hm_count(q):
    """'How many of the statements are correct?': the number of true statements the key gives (None when it is not that)."""
    sts = statements(q["s"])
    if len(sts) < 2 or not re.search(r"\bhow many\b", q["s"], re.I):
        return None
    o = q.get("o") or []
    a = q.get("a", -1)
    if not (0 <= a < len(o)) or not all(HM.match(x.strip()) for x in o):
        return None
    m = HM.match(o[a].strip())
    n = len(sts) if (m.group(2) or "").lower().startswith("all") else 0 if m.group(2) else NUM[m.group(1).lower()]
    if n > len(sts):
        return None
    ask = " ".join(l for l in q["s"].split("\n") if l.strip() and not ST.match(l))
    return len(sts) - n if NEG.search(ask) else n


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


def export2():
    """Assertion-Reason (truth from the key) and 'how many statements are correct' (truth to decide, count from the key)."""
    have = covered()
    seen = set()
    items = []
    for b in range(1, 7):
        for qs in json.load(open(f"{A}/mcq{b}.json"))["rows"].values():
            for q in qs:
                if q["id"] in have:
                    continue
                k = re.sub(r"\W", "", q["s"].lower())
                if k in seen:
                    continue
                t = ar_truth(q)
                n = None if t else hm_count(q)
                if t is None and n is None:
                    continue
                seen.add(k)
                items.append((q, t, n))
    for i in range(0, len(items), PER):
        job = f"e{i // PER:03d}"
        lines = [f"# Job {job}: {len(items[i:i + PER])} MCQs\n"]
        for q, t, n in items[i:i + PER]:
            lines.append(f"## {q['id']}")
            for l, st in statements(q["s"]):
                lines.append(f"- statement {l} [{('TRUE' if t[l] else 'FALSE') if t else 'DECIDE'}]: {st}")
            lines.append(f"- key: {q['o'][q['a']]}" + (f"  -> exactly {n} of the statements are TRUE" if n is not None else ""))
            ex = " ".join([q.get("x") or ""] + (q.get("xs") or []) + (q.get("xa") or [])).replace("**", "")
            lines.append(f"- explanation: {ex[:900]}")
            lines.append("")
        open(f"{D}/{job}_in.md", "w").write("\n".join(lines))
        json.dump([q["id"] for q, _, _ in items[i:i + PER]], open(f"{D}/{job}.ids.json", "w"))
    print(len(items), "MCQs,", (len(items) + PER - 1) // PER, "jobs")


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
        t = truth(q) or ar_truth(q)
        n = hm_count(q) if t is None else None
        if t is None and n is None:  # left out since the job was made (match-the-list / ordering): nothing to check
            continue
        sts = dict(statements(q["s"]))
        lab = [s[0] for s in r.get("st", [])]
        if sorted(lab) != sorted(sts):
            probs.append(f"{i}: statements {lab} but the question has {list(sts)}"); continue
        if n is not None and sum(1 for x in r["st"] if x[1] == "T") != n and not r.get("flag"):
            probs.append(f"{i}: the key says exactly {n} statements are TRUE")
        for l, tv, ph in r["st"]:
            if tv not in ("T", "F") or (t is not None and (tv == "T") != t[l]):
                probs.append(f"{i} {l}: truth must be {'T' if t and t[l] else 'F' if t else 'T or F'}")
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
    jobs = sorted(glob.glob(f"{D}/[de]*_in.md"))
    done = [j for j in jobs if glob.glob(j.replace("_in.md", ".out.jsonl"))]
    print(f"{len(done)}/{len(jobs)} jobs have output")


if __name__ == "__main__":
    {"export": export, "export2": export2, "status": status}.get(sys.argv[1], lambda: check(sys.argv[2]))() if sys.argv[1] != "check" else check(sys.argv[2])
