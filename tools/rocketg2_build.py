#!/usr/bin/env python3
"""Rocket Prep Group 2: the Rocket Prep notes and MCQs (content unchanged) in the APPSC Group 2 app's structure.

Inputs (re-runnable; nothing is read from /tmp):
  Rocket Prep assets   <rocket dir> (default /home/user/groupsrocket/android/app/src/main/assets): book1-5.json, mcq1-5.json,
                       keyterms.json
  data/rocketg2/map1-5.json      every Rocket page -> its Group 2 syllabus leaf ({"ref","leaf","also","drop"})
  data/rocketg2/nearest.json     books 1-4: the pages outside the syllabus (drop=true) -> their nearest leaf; they are
                                 kept and marked "Beyond syllabus" (book 5's drop=true pages stay out of the app)
  data/rocketg2/count_done.json  "How many ... correct" MCQs (key not "All"): the items that are correct
  app/src/group2/assets          the Group 2 app: books' titles and units, syllabus tree, plan dates, map and atlas,
                                 its Current Affairs (book 6 + the P4 topics of books 2 and 5) with their MCQs
  app/src/rocketoneliner/assets  Rocket's own Current Affairs pages (book 6), used where they line up with Group 2's

Writes app/src/rocketg2/assets (the rocketg2Assets Gradle task puts group2's structure files under them) and
data/rocketg2/REPORT.md.

    python3 tools/rocketg2_build.py [rocket dir]

Environment (both unset = the original build):
  ROCKETG2_OUT=dir          write the assets and REPORT.md to dir instead (tools/rocketg2_oneliner.py: the original
                            MCQs as its source, and trial builds)
  ROCKETG2_ONELINERS=file   {source MCQ id: [one-liner MCQs]} from tools/rocketg2_oneliner.py build: each listed MCQ of
                            books 1-5 is replaced by its one-liners (an empty list drops it) on the same page; every count,
                            the plan, planmcq.json and the map's MCQ links follow
"""
import collections, hashlib, json, os, re, subprocess, sys

ROCKET = sys.argv[1] if len(sys.argv) > 1 else "/home/user/groupsrocket/android/app/src/main/assets"
G, O, D, OUT = "app/src/group2/assets", "app/src/rocketoneliner/assets", "data/rocketg2", "app/src/rocketg2/assets"
OUT = os.environ.get("ROCKETG2_OUT") or OUT
REPORT_MD = f"{OUT}/REPORT.md" if os.environ.get("ROCKETG2_OUT") else f"{D}/REPORT.md"
J = lambda p: json.load(open(p, encoding="utf8"))
W = lambda p, o: open(p, "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
os.makedirs(OUT, exist_ok=True)
H = lambda s: int(hashlib.md5(s.encode()).hexdigest(), 16)
STATS = collections.Counter()
EXAMPLES = collections.defaultdict(list)

# ------------------------------------------------------------------ the Group 2 syllabus
SYL = J(f"{G}/syllabus.json")
LEAF, LEAF_ORDER, PHRASE = {}, {}, {}
for s in SYL["subjects"]:
    for u in s["units"]:
        for ph in u["phrases"]:
            for lf in ph["leaves"]:
                LEAF_ORDER[lf["code"]] = len(LEAF)
                LEAF[lf["code"]] = lf
                PHRASE[lf["code"]] = ph["text"]
SUBJ_ORDER = [s["code"] for s in SYL["subjects"]]
subject_of = lambda c: c.split(".")[0]
GIX = J(f"{G}/index.json")
# each subject's book: the Group 2 book holding most of the subject's shown topics (History+AP history in book 1 ...)
_cnt = collections.Counter((b["units"][r["u"]]["code"], b["id"]) for b in GIX["books"] for r in b["rows"] if not r.get("hide"))
SUBJ_BOOK = {s: max((n, -bk, bk) for (c, bk), n in _cnt.items() if c == s)[2] for s in SUBJ_ORDER}
UNIT_TITLE = {u["code"]: u["title"] for b in GIX["books"] for u in b["units"]}
BOOK_TITLE = {b["id"]: (b["title"], b["short"]) for b in GIX["books"]}
BEYOND = "Beyond syllabus"

# ------------------------------------------------------------------ Rocket pages -> leaves
NEAR = J(f"{D}/nearest.json")
PAGE = {}  # (b, r, s) -> (leaf, also, beyond)
for b in range(1, 6):
    for x in J(f"{D}/map{b}.json"):
        k = tuple(map(int, x["ref"].split(":")))
        if not x["drop"]:
            PAGE[k] = (x["leaf"], x.get("also"), False)
        elif x["ref"] in NEAR:
            PAGE[k] = (NEAR[x["ref"]]["leaf"], None, True)
        else:
            STATS["pages dropped (book 5, outside the syllabus)"] += 1
for k, (lf, al, _) in PAGE.items():
    assert lf in LEAF and (al is None or al in LEAF), (k, lf, al)

# ------------------------------------------------------------------ MCQ pattern: pre-2022 statement form
ROM = {"I": 1, "II": 2, "III": 3, "IV": 4, "V": 5, "VI": 6, "VII": 7, "VIII": 8}
RX = r"(?:VIII|VII|VI|IV|V|III|II|I)"
WORDS = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9, "ten": 10}
S_OK, S_BAD = "Which of the statements given above is/are correct?", "Which of the statements given above is/are incorrect?"
P_OK, P_BAD = "Which of the pairs given above is/are correctly matched?", "Which of the pairs given above is/are incorrectly matched?"
CODE = "Select the correct answer using the code given below:"
CLOSE_RE = re.compile(r"^(Which of the \w+ given above is/are (correct|incorrect|correctly matched|incorrectly matched)\?|" + re.escape(CODE) + r")$")


def join(xs):
    xs = [str(x) for x in xs]
    return xs[0] if len(xs) == 1 else ", ".join(xs[:-1]) + " and " + xs[-1]


def code(sel, n):
    sel = sorted(sel)
    if n == 2:
        return {(1,): "1 only", (2,): "2 only", (1, 2): "Both 1 and 2", (): "Neither 1 nor 2"}[tuple(sel)]
    if not sel:
        return None
    if len(sel) == 1:
        return f"{sel[0]} only"
    return join(sel) if len(sel) == n else join(sel) + " only"


def natural(sel, n):
    sel = tuple(sorted(sel))
    if n == 2:
        return [(1,), (2,), (1, 2), ()].index(sel)
    return (len(sel), sel)


def parse_code(t, n):
    """'I and III only', 'Both I and II', 'Neither 1 nor 2', 'All of the above' -> a set of items, else None"""
    s = t.strip().rstrip(".").strip()
    low = s.lower()
    if re.fullmatch(r"all( of the above| (the )?(three|four|five|six|of them))?( are correct)?", low):
        return set(range(1, n + 1))
    if re.fullmatch(r"none( of the above| of them)?", low):
        return set()
    toks = re.findall(r"\b(" + RX + r"|\d+)\b", s)
    rest = re.sub(r"\b(" + RX + r"|\d+)\b", "", s)
    rest = re.sub(r"(?i)\b(only|both|neither|nor|and|statements?|pairs?|are|is|correct)\b|[,&]", "", rest).strip()
    if rest or not toks:
        return None
    nums = [ROM[x] if x in ROM else int(x) for x in toks]
    if any(x < 1 or x > n for x in nums) or len(set(nums)) != len(nums):
        return None
    if re.match(r"(?i)neither\b", s):
        return set()
    return set(nums)


def place(qid, correct, others, n):
    """the correct code at a fixed spread position (hash of the id), the other codes in their natural order"""
    others = sorted(others, key=lambda x: natural(x, n))
    p = H(qid) % 4
    sets = others[:p] + [correct] + others[p:]
    return [code(x, n) for x in sets], p


def renum_text(t, n):
    """Roman statement references (I, II, III ...) -> 1, 2, 3, leaving names such as 'Chandragupta II' and 'World War I'"""
    if not t:
        return t
    allow_prev = {"statement", "statements", "pair", "pairs", "both", "neither", "only", "so", "hence", "thus", "therefore",
                  "while", "but", "whereas", "and", "or", "nor", "item", "items"}

    def rep(m):
        grp = m.group(0)
        start = m.start()
        before = t[:start]
        pw = re.search(r"([A-Za-z]+)[\s(]*$", before)
        prev_word = pw.group(1) if pw else None
        prev_ok = prev_word is None or prev_word.lower() in allow_prev or prev_word[0].islower() or re.search(r"[.:;!?(\[—–-]\s*$|^\s*$", before)
        if prev_word and prev_word[0].isupper() and prev_word.lower() not in allow_prev and not re.search(r"[.:;!?]\s*$", before):
            prev_ok = False
        toks = re.findall(RX, grp)
        if any(ROM[x] > n for x in toks):
            return grp
        multi = len(toks) > 1
        after = t[m.end():m.end() + 14]
        single_ok = re.match(r"\s*(is|are|was|were|only|,|:|\)|;|—|–|-)", after) or prev_word and prev_word.lower() in ("statement", "statements", "pair", "pairs")
        if not prev_ok or (not multi and not single_ok):
            return grp
        return re.sub(r"\b" + RX + r"\b", lambda k: str(ROM[k.group(0)]), grp)

    pat = r"\b" + RX + r"\b(?:(?:,\s*|\s+and\s+|\s+nor\s+|\s*&\s*|,\s*and\s+)\b" + RX + r"\b)*"
    return re.sub(pat, rep, t)


def split_items(stem):
    """stem -> (head lines, [(label, text)], tail lines); items labelled 1. / I. on their own lines or inline"""
    lines = [l for l in stem.split("\n")]
    out = []
    for l in lines:
        parts = re.split(r"\s+(?=(?:" + RX + r"|\d{1,2})[.)]\s)", l)
        if len(parts) > 1 and re.match(r"\s*(?:" + RX + r"|\d{1,2})[.)]\s", parts[1]):
            out += parts
        else:
            out.append(l)
    head, items, tail = [], [], []
    for l in out:
        m = re.match(r"\s*(" + RX + r"|\d{1,2})[.)]\s+(.*\S)\s*$", l)
        if m and not tail:
            lab = m.group(1)
            num = ROM.get(lab) if lab in ROM else int(lab)
            if num == len(items) + 1:
                items.append((lab, m.group(2)))
                continue
            if items:  # a numbered line out of sequence: not a statement list
                return None
        if not l.strip():
            continue
        (tail if items else head).append(l.strip())
    if len(items) < 2:
        return None
    return head, items, tail


def closing_for(head, tail_q, neg_hint=""):
    """the pre-2022 closing line from the original question line (tail) and the lead-in"""
    t = (tail_q or "").strip()
    h = " ".join(head)
    bad = re.search(r"\b(incorrect|not correct|wrong|false|incorrectly|not correctly)\b", t + " " + neg_hint, re.I)
    if re.search(r"pairs?", t + " " + h, re.I) and re.search(r"match", t + " " + h, re.I):
        return P_BAD if bad else P_OK
    if re.search(r"statements?", t, re.I) or (not t and re.search(r"statements", h, re.I)):
        return S_BAD if bad else S_OK
    m = re.match(r"(?i)which (?:one )?of the (?:above )?(\w+)", t)
    if m and m.group(1).lower() in ("is", "are", "statement", "statements") or re.match(r"(?i)which of the above\b", t) and not m:
        return S_BAD if bad else S_OK
    if m and m.group(1).lower() not in ("following", "above", "given"):
        noun = m.group(1).lower()
        if not noun.endswith("s"):
            noun += "s"
        return f"Which of the {noun} given above is/are {'incorrect' if bad else 'correct'}?"
    if re.search(r"statements", h, re.I):
        return S_BAD if bad else S_OK
    return CODE


def finish(q, head, items, closing, opts, ans, kind):
    stem = "\n".join(head + [f"{i}. {txt}" for i, (_, txt) in enumerate(items, 1)] + [closing])
    before = dict(q)
    q["s"], q["o"], q["a"] = stem, opts, ans
    q["tg"] = [x for x in (q.get("tg") or []) if not x.startswith("pattern:")] + ["pattern:Statements"]
    STATS[f"converted: {kind}"] += 1
    if len(EXAMPLES[kind]) < 3 and H(q["id"]) % 7 == 0:
        EXAMPLES[kind].append((before, dict(q)))
    return q


COUNT_DONE = J(f"{D}/count_done.json")


def convert(q):
    """an MCQ in the pre-2022 statement form if it is a statement / Statement A-B / 'How many' MCQ, else unchanged"""
    if q["id"].startswith(("y", "pq")) or not q.get("o") or len(q["o"]) != 4 or q.get("a") not in (0, 1, 2, 3):
        return q  # past-paper questions keep their wording
    s, o = q["s"], q["o"]
    # --- Statement A / Statement B
    if any(re.search(r"\bStatement A\b", x) for x in o) or re.search(r"(?m)^\s*Statement A\s*[:.]", s):
        ma = re.search(r"Statement A\s*[:.]\s*(.+?)\s*(?=\n\s*Statement B\s*[:.]|Statement B\s*[:.])", s, re.S)
        mb = re.search(r"Statement B\s*[:.]\s*(.+?)\s*$", s, re.S)
        if not ma or not mb:
            STATS["skipped: Statement A/B, stem not parsed"] += 1
            return q

        def truth(x):
            l = x.lower()
            if "neither" in l or re.search(r"both .*(false|incorrect)", l):
                return ()
            if "both" in l:
                return (1, 2)
            a = re.search(r"statement a (?:is |only is |alone is )?(true|correct|false|incorrect)|\ba only\b|only (?:statement )?a\b|statement a only", l)
            bb = re.search(r"statement b (?:is |only is |alone is )?(true|correct|false|incorrect)|\bb only\b|only (?:statement )?b\b|statement b only", l)
            ta = a and (a.group(1) in ("true", "correct") if a.lastindex else True)
            tb = bb and (bb.group(1) in ("true", "correct") if bb.lastindex else True)
            if a and bb:
                return tuple(i for i, v in ((1, ta), (2, tb)) if v)
            if a:
                return (1,) if ta else (2,)
            if bb:
                return (2,) if tb else (1,)
            return None
        sets = [truth(x) for x in o]
        if None in sets or len(set(sets)) != 4:
            STATS["skipped: Statement A/B, options not parsed"] += 1
            return q
        head = s[:ma.start()].strip()
        head = [head] if head else ["Consider the following statements:"]
        if not re.search(r":\s*$", head[-1]):
            head = ["Consider the following statements:"] if not head[0] else head
        items = [("A", ma.group(1).strip()), ("B", mb.group(1).strip())]
        cor = sets[q["a"]]
        opts, p = place(q["id"], cor, [x for x in sets if x != cor], 2)
        for f in ("x",):
            if q.get(f):
                q[f] = re.sub(r"\b([Ss]tatements?) A\b", r"\1 1", re.sub(r"\b([Ss]tatements?) B\b", r"\1 2", q[f]))
                q[f] = re.sub(r"\b([Ss]tatements) 1 and B\b", r"\1 1 and 2", q[f])
        if q.get("xs"):
            q["xs"] = [re.sub(r"\b([Ss]tatements?) A\b", r"\1 1", re.sub(r"\b([Ss]tatements?) B\b", r"\1 2", t)) for t in q["xs"]]
        return finish(q, head, items, S_OK, opts, p, "Statement A/B")
    # --- "How many of the following ..."
    first = s.split("\n")[0].strip()
    if re.search(r"(?i)\bhow many of the (following|above)\b", s) and all(
            re.fullmatch(r"(?i)(only |all )?(the )?(one|two|three|four|five|six|seven|eight|nine|ten|\d+|none|zero)( of (them|the above))?( (pairs?|statements?))?", x.strip().rstrip(".")) for x in o):
        sp = split_items(s)
        if not sp:
            STATS["skipped: How many, items not parsed"] += 1
            return q
        head, items, tail = sp
        n = len(items)
        key = o[q["a"]].strip().lower()
        if key.startswith("all") or WORDS.get(key.split()[-1]) == n or (key.split()[-1].isdigit() and int(key.split()[-1]) == n):
            cor = tuple(range(1, n + 1))
        elif q["id"] in COUNT_DONE and not COUNT_DONE[q["id"]]["unsure"]:
            cor = tuple(sorted(COUNT_DONE[q["id"]]["correct"]))
        else:
            STATS["skipped: How many, no decision (unsure or not in count_done)"] += 1
            return q
        if not (2 <= n <= 6) or (not cor and n > 2):
            STATS["skipped: How many, more than 6 items or none correct"] += 1
            return q
        # the stem: "How many of the following statements about X are correct?" -> "Consider the following statements about X:"
        qline = first if re.match(r"(?i)how many of the following", first) else (tail[0] if tail else "")
        if re.match(r"(?i)how many of the following", first):
            head = []
            if re.search(r"(?i)\bpairs?\b|correctly matched|incorrectly matched", first):
                head = ["Consider the following pairs:"]
                closing = P_BAD if re.search(r"(?i)incorrectly|not correctly", first) else P_OK
            else:
                m = re.match(r"(?i)how many of the following statements(.*?)\s+(?:is|are)\s+(correct|incorrect|true|false|not correct|wrong)\s*\??\s*$", first)
                if m:
                    head = [f"Consider the following statements{m.group(1).rstrip(' ,')}:"]
                    closing = S_BAD if m.group(2).lower() in ("incorrect", "false", "not correct", "wrong") else S_OK
                else:
                    rest = first[len("How many of the following"):].strip()
                    head = [("Which of the following " + rest).rstrip()]
                    if not head[0].endswith("?"):
                        head[0] = head[0].rstrip(":.") + "?"
                    closing = CODE
        else:  # "Consider the following X:\n1...\nHow many of the above ...?"
            closing = closing_for(head, re.sub(r"(?i)^how many of the above", "Which of the above", qline))
            if closing == CODE and qline:
                head = head + []
                items_tail = re.sub(r"(?i)^how many of the above", "Which of the above", qline)
                closing = items_tail + "\n" + CODE
        if tail and not re.match(r"(?i)how many", tail[0]) and re.match(r"(?i)how many of the following", first):
            STATS["skipped: How many, text after the items"] += 1
            return q
        allsets = [tuple(c) for k in range(0 if n == 2 else 1, n + 1) for c in __import__("itertools").combinations(range(1, n + 1), k)]
        cand = sorted([x for x in allsets if x != cor], key=lambda x: (len(set(x) ^ set(cor)), H(q["id"] + str(x)) % 1000))
        others = []
        for x in cand:  # the closest codes, no more than two of one length (so the key's length gives nothing away)
            if n == 2 or sum(len(y) == len(x) for y in others) < 2:
                others.append(x)
            if len(others) == 3:
                break
        opts, p = place(q["id"], cor, others, n)
        if any(re.match(r"\s*" + RX + r"[.)]", l) for l in s.split("\n")):
            q["x"] = renum_text(q.get("x", ""), n)
        q2 = finish(q, head, items, closing, opts, p, "How many")
        return q2
    # --- statements numbered I, II, III ... with Roman codes as options
    sp = split_items(s)
    if sp and re.search(r"(?i)\b(arrange|arranged|correct order|chronological order|ascending order|descending order|correct sequence|match list|list[- ]i\b)\b", s):
        return q  # order / matching questions keep their form
    if sp and re.fullmatch(RX, sp[1][0][0]):
        head, items, tail = sp
        n = len(items)
        sets = [parse_code(x, n) for x in o]
        if any(x is None for x in sets) or len({tuple(sorted(x)) for x in sets}) != 4 or not any(re.search(r"\b" + RX + r"\b", x) for x in o):
            STATS["skipped: Roman statements, options not codes"] += 1
            return q
        if n > 2 and any(not x for x in sets):
            STATS["skipped: Roman statements, 'none' option"] += 1
            return q
        closing = closing_for(head, " ".join(tail))
        if tail and closing == CODE and not re.match(r"(?i)select the correct", tail[-1]):
            closing = closing_for(head, tail[-1])
        cor = tuple(sorted(sets[q["a"]]))
        others = [tuple(sorted(x)) for i, x in enumerate(sets) if i != q["a"]]
        opts, p = place(q["id"], cor, others, n)
        q["x"] = renum_text(q.get("x", ""), n)
        if q.get("xs"):
            q["xs"] = [renum_text(t, n) for t in q["xs"]]
        if not head:
            head = ["Consider the following statements:"]
        return finish(q, head, items, closing, opts, p, "Roman statements")
    # --- statements already numbered 1, 2, 3 with codes: only the closing line in the pre-2022 words
    if sp and len(sp[2]) <= 1 and all(parse_code(x, len(sp[1])) is not None for x in o) and \
            len({tuple(sorted(parse_code(x, len(sp[1])))) for x in o}) == 4 and \
            (not sp[2] or re.match(r"(?i)which (one )?of the|select the", sp[2][0])) and not (sp[2] and CLOSE_RE.match(sp[2][0])):
        head, items, tail = sp
        closing = CODE if tail and re.match(r"(?i)select the", tail[0]) else closing_for(head, tail[0] if tail else "")
        if closing == CODE and not tail and not re.search(r"\?\s*$|:\s*$", head[-1] if head else ""):
            return q
        if True:
            q["s"] = "\n".join(head + [f"{i}. {txt}" for i, (_, txt) in enumerate(items, 1)] + [closing])
            STATS["closing line normalized (statements already 1, 2, 3 with codes)"] += 1
    return q


# ------------------------------------------------------------------ Rocket topics -> Group 2 books
rk_rows, rk_mcq = {}, {}
for b in range(1, 6):
    bk = J(f"{ROCKET}/book{b}.json")
    rk_rows[b] = [(u, r) for u in bk["units"] for r in u["rows"]]
    rk_mcq[b] = J(f"{ROCKET}/mcq{b}.json")
TOPICS = []  # dicts: b, r, row, secs [(old s, sec, leaf, also, beyond)], subject, unit, book
for b in range(1, 6):
    for r, (u, row) in enumerate(rk_rows[b]):
        secs = [(s, sec) + PAGE[(b, r, s)] for s, sec in enumerate(row["secs"]) if (b, r, s) in PAGE]
        if not secs:
            STATS["topics dropped (no page left)"] += 1
            continue
        lc = collections.Counter(x[2] for x in secs)
        sc = collections.Counter(subject_of(x[2]) for x in secs if not x[4]) or collections.Counter(subject_of(x[2]) for x in secs)
        top_leaf = max(lc, key=lambda c: (lc[c], -LEAF_ORDER[c]))
        subj = max(sc, key=lambda c: (sc[c], subject_of(top_leaf) == c, -SUBJ_ORDER.index(c)))
        allb = all(x[4] for x in secs)
        lead = max((c for c in lc if subject_of(c) == subj), key=lambda c: (lc[c], -LEAF_ORDER[c]))
        TOPICS.append(dict(b=b, r=r, row=row, secs=secs, subject=subj, unit="X" if allb else subj, book=SUBJ_BOOK[subj],
                           key=(LEAF_ORDER[lead], min(LEAF_ORDER[c] for c in lc), b, r), lc=lc))
assert not any(t["book"] == 6 for t in TOPICS), "a Rocket topic in Current Affairs"
UNIT_ORDER = SUBJ_ORDER + ["X"]

# ------------------------------------------------------------------ Current Affairs: Group 2's MCQs, Rocket's pages where they line up
gb6, ob6 = J(f"{G}/book6.json"), J(f"{O}/book6.json")
g6rows = [r for u in gb6["units"] for r in u["rows"]]
o6rows = [r for u in ob6["units"] for r in u["rows"]]
g6ix, o6ix = GIX["books"][5]["rows"], J(f"{O}/index.json")["books"][5]["rows"]
gm6 = J(f"{G}/mcq6.json")
CA = []  # dicts: src (b, r) in Group 2, row, ix row, qs, subs, pages ("rocket"/"group2")
for i, (gr, orow) in enumerate(zip(g6rows, o6rows)):
    qs, sb = gm6["rows"].get(str(i), []), gm6["subs"].get(str(i), [])
    same = gr["title"] == orow["title"] and [s["t"] for s in gr["secs"]] == [s["t"] for s in orow["secs"]]
    if same or not qs:  # Rocket's pages (identical page list, or a topic with no Group 2 MCQ to misplace)
        CA.append(dict(src=(6, i), row=orow, ix=dict(o6ix[i]), qs=qs, subs=sb, pages="rocket", same=same))
    else:
        CA.append(dict(src=(6, i), row=gr, ix=dict(g6ix[i]), qs=qs, subs=sb, pages="group2", same=False))
    CA[-1]["ix"].pop("hide", None)
for b in (2, 5):  # Group 2's other Current Affairs topics (unit P4) that it shows
    bk, mq = J(f"{G}/book{b}.json"), J(f"{G}/mcq{b}.json")
    flat = [r for u in bk["units"] for r in u["rows"]]
    gbx = GIX["books"][b - 1]
    for i, r in enumerate(gbx["rows"]):
        if gbx["units"][r["u"]]["code"] != "P4":
            continue
        if r.get("hide"):
            STATS["Group 2 CA topics left out (hidden in Group 2, no MCQs)"] += 1
            continue
        CA.append(dict(src=(b, i), row=flat[i], ix=dict(r), qs=mq["rows"].get(str(i), []), subs=mq["subs"].get(str(i), []), pages="group2", same=False))

# ------------------------------------------------------------------ write books, MCQs, index
books_out, ix_out, mcq_out = {}, [], {}
NEWPOS = {}  # Rocket (b, r, s) -> (book, row, sec); Group 2 CA (b, r) -> (6, row)
ROWLEAVES = collections.defaultdict(list)  # leaf -> [[book, row]] (syllabus pages only)
PRI = {c: LEAF[c].get("pri") or "LIGHT" for c in LEAF}
ALL_IDS = set()


def tier_of(codes, beyond=False):
    if beyond:
        return "LIGHT"
    p = [PRI.get(c) for c in codes]
    return "HIGH" if "HIGH" in p else "MED" if "MED" in p else "LIGHT"


for B in range(1, 6):
    ts = sorted([t for t in TOPICS if t["book"] == B], key=lambda t: (UNIT_ORDER.index(t["unit"]), t["key"]))
    units, rows_ix, mrows, msubs = [], [], {}, {}
    for ri, t in enumerate(ts):
        if not units or units[-1][0] != t["unit"]:
            units.append((t["unit"], []))
        lc = t["lc"]
        codes = sorted(lc, key=lambda c: (-lc[c], LEAF_ORDER[c]))
        syl_codes = [c for c in codes if any(x[2] == c and not x[4] for x in t["secs"])]
        beyond = t["unit"] == "X"
        sub = ([f"Official {c}: {LEAF[c]['text']}" for c in syl_codes] if not beyond else
               ["Beyond the official APPSC syllabus (nearest: " + "; ".join(f"{c} {LEAF[c]['text']}" for c in codes) + ")"])
        secs = []
        for k, (s, sec, lf, al, bey) in enumerate(t["secs"]):
            NEWPOS[(t["b"], t["r"], s)] = (B, ri, k)
            sec = dict(sec)
            if bey:
                sec["badges"] = list(sec.get("badges") or []) + [BEYOND]
            secs.append(sec)
        for c in dict.fromkeys([x[2] for x in t["secs"] if not x[4]] + [x[3] for x in t["secs"] if x[3] and not x[4]]):
            ROWLEAVES[c].append([B, ri])
        row = {k: v for k, v in t["row"].items() if k not in ("codes", "sub", "tag", "pyq", "secs")}
        row = dict(codes=codes, tag="GROUP-II", title=t["row"]["title"], sub=sub, pyq="", **{k: v for k, v in row.items() if k != "title"},
                   secs=secs, tier=tier_of(syl_codes or codes, beyond))
        units[-1][1].append(row)
        # MCQs filed under the kept pages, each with its page's leaf
        m = rk_mcq[t["b"]]
        qs, sb = m["rows"].get(str(t["r"]), []), m["subs"].get(str(t["r"]), [])
        kq, ks = [], []
        for q, s in zip(qs, sb):
            if (t["b"], t["r"], s) not in PAGE:
                continue
            q = dict(q, lf=PAGE[(t["b"], t["r"], s)][0])
            q = convert(q)
            assert q["id"] not in ALL_IDS, q["id"]
            ALL_IDS.add(q["id"])
            kq.append(q)
            ks.append(NEWPOS[(t["b"], t["r"], s)][2])
        mrows[str(ri)], msubs[str(ri)] = kq, ks
        rows_ix.append(dict(u=len(units) - 1, codes=codes, title=t["row"]["title"], tag="GROUP-II", pyq="", p1=t["row"].get("p1", 0),
                            p2=t["row"].get("p2", 0), n=len(secs), q=len(kq), tier=row["tier"], sub=sub))
    title, short = BOOK_TITLE[B]
    npages = sum(len(r["secs"]) for _, rs in units for r in rs)
    books_out[B] = dict(id=B, title=title, short=short, pages=npages, units=[dict(code=c, title=UNIT_TITLE[c], rows=rs) for c, rs in units])
    ix_out.append(dict(id=B, title=title, short=short, pages=npages, units=[dict(code=c, title=UNIT_TITLE[c]) for c, _ in units], rows=rows_ix, uq={}))
    mcq_out[B] = dict(rows=mrows, subs=msubs, units={})

# book 6: Current Affairs
crow, cix, cm, cs = [], [], {}, {}
RENAMED = []
GSYL_ROWS = collections.defaultdict(list)
for c, lf in LEAF.items():
    for b, r in lf["rows"]:
        GSYL_ROWS[(b, r)].append(c)
OSYL = J(f"{O}/syllabus.json")
OSYL_ROWS = collections.defaultdict(list)
for s in OSYL["subjects"]:
    for u in s["units"]:
        for ph in u["phrases"]:
            for lf in ph["leaves"]:
                for b, r in lf["rows"]:
                    OSYL_ROWS[(b, r)].append(lf["code"])
for i, c in enumerate(CA):
    NEWPOS[c["src"]] = (6, i)
    crow.append(c["row"])
    qs = []
    for q in c["qs"]:
        q = dict(q)
        if q["id"] in ALL_IDS:  # the same id as a (different) Rocket Prep MCQ: the Group 2 copy gets its own
            RENAMED.append(q["id"])
            q["id"] += "-g2"
        if q.get("lf") not in LEAF:  # Group 2 files some under "x" (beyond its syllabus): the topic's Current Affairs line
            q["lf"] = next((x for x in c["ix"].get("codes", []) if x.startswith("P4") and x in LEAF), "P4.1.2")
            STATS["CA MCQs filed under 'x' in Group 2, given the topic's P4 line"] += 1
        q = convert(q)
        assert q["id"] not in ALL_IDS, ("id clash", q["id"])
        ALL_IDS.add(q["id"])
        qs.append(q)
    cm[str(i)], cs[str(i)] = qs, list(c["subs"])
    assert all(0 <= s < len(c["row"]["secs"]) for s in c["subs"]), c["src"]
    ix = dict(c["ix"], u=0, n=len(c["row"]["secs"]), q=len(qs))
    ix.pop("hide", None)
    cix.append(ix)
    lv = GSYL_ROWS.get(c["src"]) if c["pages"] == "group2" or c["src"][0] != 6 else (OSYL_ROWS.get(c["src"]) or GSYL_ROWS.get(c["src"]))
    for code_ in dict.fromkeys(lv or []):
        ROWLEAVES[code_].append([6, i])
    STATS[f"CA topics with {'Rocket' if c['pages'] == 'rocket' else 'Group 2'} pages"] += 1
title6, short6 = BOOK_TITLE[6]
np6 = sum(len(r["secs"]) for r in crow)
books_out[6] = dict(id=6, title=title6, short=short6, pages=np6, units=[dict(code="P4", title=UNIT_TITLE["P4"], rows=crow)])
ix_out.append(dict(id=6, title=title6, short=short6, pages=np6, units=[dict(code="P4", title=UNIT_TITLE["P4"])], rows=cix, uq={}))
mcq_out[6] = dict(rows=cm, subs=cs, units={})

if os.environ.get("ROCKETG2_ONELINERS"):  # one-liners in place of the listed MCQs (tools/rocketg2_oneliner.py)
    ONE = J(os.environ["ROCKETG2_ONELINERS"])
    for B in range(1, 6):
        for r in list(mcq_out[B]["rows"]):
            nq, ns = [], []
            for q, s in zip(mcq_out[B]["rows"][r], mcq_out[B]["subs"][r]):
                rep = ONE.get(q["id"])
                STATS["one-liners: source MCQs replaced" if rep is not None else "one-liners: MCQs kept as they were"] += 1
                for x in (rep if rep is not None else [q]):
                    nq.append(x)
                    ns.append(s)
            mcq_out[B]["rows"][r], mcq_out[B]["subs"][r] = nq, ns
            ix_out[B - 1]["rows"][int(r)]["q"] = len(nq)
    ids = [q["id"] for B in range(1, 7) for qs in mcq_out[B]["rows"].values() for q in qs]
    assert len(ids) == len(set(ids)), "one-liner id clash"
for B in range(1, 7):
    W(f"{OUT}/book{B}.json", books_out[B])
    W(f"{OUT}/mcq{B}.json", mcq_out[B])
W(f"{OUT}/index.json", {"books": ix_out})

# ------------------------------------------------------------------ syllabus.json and the Notes tab (exams.json)
counts = collections.Counter(q["lf"] for B in range(1, 7) for qs in mcq_out[B]["rows"].values() for q in qs)
assert set(counts) <= set(LEAF), set(counts) - set(LEAF)
syl = json.loads(json.dumps(SYL))
for s in syl["subjects"]:
    for u in s["units"]:
        for ph in u["phrases"]:
            for lf in ph["leaves"]:
                lf["rows"] = sorted({tuple(x) for x in ROWLEAVES.get(lf["code"], [])}, key=lambda x: (x[0], x[1]))
                lf["rows"] = [list(x) for x in lf["rows"]]
                lf["q"] = counts.get(lf["code"], 0)
syl["papers"] = []  # Group 2's real papers are its own past-paper questions, not in this app
W(f"{OUT}/syllabus.json", syl)
beyond_by_subj = collections.defaultdict(list)
for B, b in enumerate(ix_out, 1):
    for ri, r in enumerate(b["rows"]):
        if b["units"][r["u"]]["code"] == "X":
            beyond_by_subj[subject_of(r["codes"][0])].append([B, ri])
exams = [{"title": "Group 2", "sub": "Official APPSC syllabus (27-04-2023): Prelims and Mains · Rocket Prep notes", "subjects": []}]
for s in syl["subjects"]:
    groups = [{"title": f"{lf['code']}: {lf['text']}", "code": lf["code"], "rows": lf["rows"], "see": []}
              for u in s["units"] for ph in u["phrases"] for lf in ph["leaves"]]
    if beyond_by_subj.get(s["code"]):
        groups.append({"title": "Beyond the official syllabus (kept for practice)", "code": "X", "rows": beyond_by_subj[s["code"]], "see": []})
    n = len({tuple(x) for g in groups for x in g["rows"]})
    exams[0]["subjects"].append({"title": s["title"], "sub": f"{s['stage']}{'' if s['stage'] == 'Prelims' else ' · ' + s['paper']} · {s['marks']} marks · {n} sections",
                                 "groups": groups})
W(f"{OUT}/exams.json", exams)

# ------------------------------------------------------------------ the plan: Group 2's two stages and dates (tools/group2_build.py)
import datetime as dt
GP = J(f"{G}/plan.json")
START = dt.date.fromisoformat(GP["start"])
PRELIMS, MAINS = (dt.date.fromisoformat(x["date"]) for x in GP["stages"])
P_LABEL, M_LABEL = (x["label"] for x in GP["stages"])
TIERS, ORDER = ["HIGH", "MED", "LIGHT"], [2, 1, 4, 3, 5, 6]
template = {}
for dd in GP["days"]:
    template.setdefault(dd["type"], dd)
short = {b["id"]: b["short"] for b in ix_out}
mcqs = {(B, int(r)): len(v) for B in range(1, 7) for r, v in mcq_out[B]["rows"].items()}
pool_all = []
for B, b in enumerate(ix_out, 1):
    for ri, r in enumerate(b["rows"]):
        codes = [c for c in r["codes"] if c in LEAF] or r["codes"]
        beyond = b["units"][r["u"]]["code"] == "X"
        pool_all.append({"codes": codes, "topic": r["title"], "p": str(r.get("p1", "")), "pyq": re.sub(r"\D", "", r.get("pyq", "")) or "0",
                         "ref": [B, ri], "pri": tier_of(codes, beyond)})
is_s = lambda r: any(c.startswith("P") for c in r["codes"])
is_m = lambda r: any(c.startswith("M") for c in r["codes"])
w = lambda r: max(1, mcqs.get(tuple(r["ref"]), 0))


def balanced(rows, n):
    total, out, cur, acc = sum(map(w, rows)), [], [], 0
    for i, r in enumerate(rows):
        cur.append(r)
        acc += w(r)
        if len(out) < n - 1 and (acc >= total * (len(out) + 1) / n or len(rows) - i - 1 == n - len(out) - 1):
            out.append(cur)
            cur = []
    out.append(cur)
    out = [c for c in out if c]
    return out + [[] for _ in range(n - len(out))]


def subjects(rows):
    seen = []
    for r in rows:
        if short[r["ref"][0]] not in seen:
            seen.append(short[r["ref"][0]])
    return " + ".join(seen)


def tiers(rows):
    return " + ".join(t for t in TIERS if any(r["pri"] == t for r in rows))


days = []


def day(dte, typ, phase, focus, brief, rows, exam, label):
    t = template[typ]
    return {"n": len(days) + 1, "date": str(dte), "dow": dte.strftime("%a"), "phase": phase, "focus": focus,
            "brief": brief, "tasks": t["tasks"], "left": f"{(exam - dte).days} days to the {label}", "type": typ, "rows": rows}


def part(name, study_pool, rev_pool, start, last, exam, label, mock_names, shares):
    dates = [start + dt.timedelta(i) for i in range((last - start).days + 1)]
    N = len(dates)
    n_study, n_r2, n_r3 = (round(N * x) for x in shares)
    n4 = N - n_study - n_r2 - n_r3
    mock_at = {round(n4 * k / (len(mock_names) + 1)) for k in range(1, len(mock_names) + 1)}
    mocks = iter(mock_names)
    groups = [(t, b, [r for r in study_pool if r["pri"] == t and r["ref"][0] == b]) for t in TIERS[:2] for b in ORDER]
    groups.append(("LIGHT", 0, [r for r in study_pool if r["pri"] == "LIGHT"]))
    groups = [g for g in groups if g[2]]
    days_for = [1] * len(groups)
    while sum(days_for) < n_study:
        k = max(range(len(groups)), key=lambda k: sum(map(w, groups[k][2])) / days_for[k] if days_for[k] < len(groups[k][2]) else -1)
        days_for[k] += 1
    seq = []
    for t in TIERS:
        gi = [k for k, g in enumerate(groups) if g[0] == t]
        done = {k: 0 for k in gi}
        for _ in range(sum(days_for[k] for k in gi)):
            k = min(gi, key=lambda k: (done[k] + 1) / days_for[k] if done[k] < days_for[k] else 9)
            seq.append(k)
            done[k] += 1
    parts_ = {k: balanced(groups[k][2], days_for[k]) for k in range(len(groups))}
    used = {k: 0 for k in parts_}
    by_pri = sorted(rev_pool, key=lambda r: (TIERS.index(r["pri"]), ORDER.index(r["ref"][0]), r["ref"][1]))
    di = iter(dates)
    for k in seq:
        t, b, _ = groups[k]
        rows = parts_[k][used[k]]
        used[k] += 1
        focus = (short[b] if b else subjects(rows)).upper()
        days.append(day(next(di), "study", f"{name} · PHASE 1 FIRST PASS", focus,
                        [f"{name}: {t} priority. Read {len(rows)} topics of {short[b] if b else subjects(rows)}.",
                         f"Then today's MCQs (all {sum(mcqs.get(tuple(r['ref']), 0) for r in rows)} of them)."], [dict(r) for r in rows], exam, label))
    for phase, n, q, how in (("PHASE 2 R2 REVISION", n_r2, 13, "about 4 minutes a page"),
                             ("PHASE 3 R3 REVISION", n_r3, 14, "about 2 minutes a page: the boxes and exam corners")):
        for j in range(n):
            rows = by_pri[len(by_pri) * j // n: len(by_pri) * (j + 1) // n]
            days.append(day(next(di), "revision", f"{name} · {phase}", subjects(rows).upper(),
                            [f"{name}: {tiers(rows)} priority. Revise {len(rows)} topics ({subjects(rows)}): {how}."],
                            [dict(r, q=q) for r in rows], exam, label))
    practice = iter(balanced(by_pri, n4 - len(mock_at)))
    for j in range(n4):
        if j in mock_at:
            days.append(day(next(di), "mock", f"{name} · PHASE 4 MCQS + MOCKS", "", [f"Full mock: {next(mocks)}"], [], exam, label))
        else:
            rows = next(practice)
            days.append(day(next(di), "practice", f"{name} · PHASE 4 MCQS + MOCKS", subjects(rows).upper(),
                            [f"{name}: {tiers(rows)} priority. MCQs of {len(rows)} topics ({subjects(rows)}): the rest of "
                             f"their MCQs (about {sum(map(w, rows))} in all). Re-read the notes of every miss."],
                            [dict(r) for r in rows], exam, label))
    return n_study, n_r2, n_r3, n4 - len(mock_at), len(mock_at)


pre = [r for r in pool_all if is_s(r)]
mains_new = [r for r in pool_all if is_m(r) and not is_s(r)]
mains_all = [r for r in pool_all if is_m(r)]
assert not [r for r in pool_all if not is_s(r) and not is_m(r)]
st1 = part("PRELIMS", pre, pre, START, PRELIMS - dt.timedelta(2), PRELIMS, P_LABEL, ["Group 2 Screening (150 Q, 150 min)"] * 5, (40 / 88, 18 / 88, 9 / 88))
d = PRELIMS - dt.timedelta(1)
days.append(day(d, "revision", "PRELIMS · EXAM EVE", "LIGHT REVIEW",
                ["Prelims tomorrow. Light review only: answered-wrong MCQs and the traps boxes; admit card, centre route, "
                 "sleep by 22:00."], [], PRELIMS, P_LABEL))
days.append(day(PRELIMS, "mock", "PRELIMS · EXAM DAY", "", ["GROUP 2 PRELIMS (SCREENING) today. No study: rest after the exam."], [], PRELIMS, P_LABEL))
st2 = part("MAINS", mains_new, mains_all, PRELIMS + dt.timedelta(1), MAINS - dt.timedelta(3), MAINS, M_LABEL,
           ["Group 2 Mains Paper I (150 Q, 150 min)", "Group 2 Mains Paper II (150 Q, 150 min)"] * 3, (36 / 88, 16 / 88, 8 / 88))
for i, dd in enumerate(days):
    dd["n"] = i + 1
seen = [tuple(r["ref"]) for dd in days if dd["type"] == "study" for r in dd["rows"]]
assert len(seen) == len(set(seen)) == len(pre) + len(mains_new), (len(seen), len(pre), len(mains_new))
assert days[-1]["date"] == GP["days"][-1]["date"] and len(days) == len(GP["days"]), (days[-1]["date"], len(days))
W(f"{OUT}/plan.json", dict({k: v for k, v in GP.items() if k != "days"}, days=days))
subprocess.run([sys.executable, "tools/build_plan_mcq.py", OUT], check=True)

# ------------------------------------------------------------------ key terms, empty pages, edition and the rest
kt = {}
rkt = J(f"{ROCKET}/keyterms.json")
for k, v in rkt.items():
    p = NEWPOS.get(tuple(map(int, k.split(":"))))
    if p:
        kt[f"{p[0]}:{p[1]}:{p[2]}"] = v
okt, gkt = J(f"{O}/keyterms.json"), J(f"{G}/keyterms.json")
emp = {"mcq": [], "full": []}
oemp, gemp = set(J(f"{O}/empty.json")["full"]), set(J(f"{G}/empty.json")["full"])
for i, c in enumerate(CA):
    b, r = c["src"]
    src_kt, src_emp = (okt, oemp) if c["pages"] == "rocket" else (gkt, gemp)
    for s in range(len(c["row"]["secs"])):
        if f"{b}:{r}:{s}" in src_kt:
            kt[f"6:{i}:{s}"] = src_kt[f"{b}:{r}:{s}"]
        if f"{b}:{r}:{s}" in src_emp:
            emp["full"].append(f"6:{i}:{s}")
W(f"{OUT}/keyterms.json", kt)
W(f"{OUT}/empty.json", emp)
# no daily Current Affairs download (no caUpTo / caIso) and no Group 2 short notes: Rocket content has neither
W(f"{OUT}/edition.json", {"edition": "complete", "name": "Rocket Prep Group 2"})
W(f"{OUT}/revnotes.json", {})
W(f"{OUT}/moved.json", {"v": "rocketg2-1", "m": {}})

# ------------------------------------------------------------------ the Map tab: Group 2's maps, every place linked to THIS app's notes and MCQs
# (the pure-text part of tools/atlas_build.py relink; the GeoNames-based "places in your MCQs" layers are relinked,
# not rebuilt: a place keeps its layer when at least two of this app's MCQs name it)
import unicodedata


def fold(s):
    s = unicodedata.normalize("NFKD", s or "")
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in s if not unicodedata.combining(c)).lower()).strip()


def runs_text(r):
    if isinstance(r, str):
        return r
    out = []
    for x in r or []:
        if isinstance(x, list) and x and isinstance(x[0], str):
            out.append(x[0])
        elif isinstance(x, list):
            out.append(runs_text(x))
    return "".join(out)


SENT = []
for B in range(1, 7):
    rows = [r for u in books_out[B]["units"] for r in u["rows"]]
    for ri, row in enumerate(rows):
        for si, sec in enumerate(row["secs"]):
            for bl in sec["b"]:
                if bl.get("k") == "h":
                    continue
                lines = [" · ".join(runs_text(c) for c in rr) for rr in bl.get("r", [])] if bl.get("k") == "t" else [runs_text(bl.get("x", []))]
                for line in lines:
                    for s in re.split(r"(?<=[.;!?])\s+(?=[A-Z(])", line):
                        s = re.sub(r"\s+", " ", s).strip()
                        if 25 <= len(s) <= 400:
                            SENT.append((B, ri, si, s))
SENT_F = [fold(s[3]) for s in SENT]
ALLQ = [(q["id"], q.get("s", "") + " \n " + " \n ".join(q.get("o", []))) for B in range(1, 7) for qs in mcq_out[B]["rows"].values() for q in qs]
ALLQ.sort(key=lambda t: not t[0].startswith("y"))
PHR = collections.defaultdict(set)
for n_, (i, t) in enumerate(ALLQ):
    words = re.findall(r"[\w'.-]+", t)
    for k in range(len(words)):
        for wl in range(1, 5):
            if k + wl <= len(words):
                PHR[" ".join(words[k:k + wl]).strip(".")].add(n_)


def rx(terms):
    terms = [fold(t) for t in terms if t and len(fold(t)) >= 3]
    return re.compile(r"(?<![a-z])(" + "|".join(re.escape(t) for t in sorted(set(terms), key=len, reverse=True)) + r")(?![a-z])") if terms else None


def notes_for(terms, prefer_book=4, limit=3):
    pat = rx(terms)
    if pat is None:
        return [], None
    hits = [i for i, f in enumerate(SENT_F) if pat.search(f)]
    hits.sort(key=lambda i: (SENT[i][0] != prefer_book, abs(len(SENT[i][3]) - 140)))
    secs = collections.Counter((SENT[i][0], SENT[i][1], SENT[i][2]) for i in hits)
    return [[SENT[i][3], SENT[i][0], SENT[i][1], SENT[i][2]] for i in hits[:limit]], (list(secs.most_common(1)[0][0]) if secs else None)


def name_variants(n):
    out = set()
    for p in re.split(r"\s*[()/–]\s*|\s+-\s+", n):
        p = p.strip(" ,.")
        if len(p) >= 3 or p.isupper():
            out.add(p)
    for v in list(out):
        for pre_ in ("Mount ", "Mt. ", "Lake ", "River "):
            if v.startswith(pre_) and len(v) > len(pre_) + 3:
                out.add(v[len(pre_):])
        for suf in (" Hills", " Glacier", " Range"):
            if v.endswith(suf) and len(v) - len(suf) >= 6:
                out.add(v[:-len(suf)])
    return out


def mcq_ids(names, cap=400):
    hits = set()
    for n in names:
        for f in ({n} if len(n) <= 5 else {n, n.title(), n.upper()}):
            hits |= PHR.get(f, set())
    return [ALLQ[k][0] for k in sorted(hits)][:cap]


GM, GA = J(f"{G}/map.json"), J(f"{G}/atlas.json")
# a layer's topic: this app's topic with the most pages on the Group 2 topic's syllabus lines (same subject first)
G_LEAVES = collections.defaultdict(set)
for c, lf in LEAF.items():
    for b, r in lf["rows"]:
        G_LEAVES[(b, r)].add(c)
PAGE_LEAVES = collections.defaultdict(collections.Counter)
for t in TOPICS:
    for (s, sec, lf, al, bey) in t["secs"]:
        B, ri, _ = NEWPOS[(t["b"], t["r"], s)]
        PAGE_LEAVES[(B, ri)][lf] += 1


def topic_for(b, r, title):
    want = G_LEAVES.get((b, r), set())
    best = max(PAGE_LEAVES, key=lambda k: (sum(v for c, v in PAGE_LEAVES[k].items() if c in want), k[0] == b, -k[0], -k[1]))
    if want and sum(v for c, v in PAGE_LEAVES[best].items() if c in want):
        return best
    _, page = notes_for([title])
    return tuple(page[:2]) if page else (4, 0)


layers = []
for l in GM["layers"]:
    l = dict(l)
    l["b"], l["r"] = topic_for(l["b"], l["r"], l["t"])
    its = []
    for it in l["i"]:
        it = dict(it)
        facts, page = notes_for(sorted(name_variants(it["n"])) or [it["n"]])
        it["f"] = facts
        it.pop("l", None)
        if page:
            it["l"] = page
        it["q"] = mcq_ids(name_variants(it["n"]))
        if l["id"].startswith("mcq_") and len(it["q"]) < 2:
            continue
        if l["id"].startswith("mcq_"):
            it["d"] = f"Named in {len(it['q'])} of your MCQs"
        its.append(it)
    if not its:
        continue
    l["i"] = its
    layers.append(l)
GM["layers"] = layers
AREA_ALIASES = {"Odisha": ("Orissa",), "Uttarakhand": ("Uttaranchal",), "Puducherry": ("Pondicherry",), "Tamil Nadu": ("Madras State",),
                "Jammu and Kashmir": ("Jammu & Kashmir", "J&K"), "YSR": ("Kadapa", "Cuddapah", "YSR Kadapa"), "Anantapuramu": ("Anantapur",),
                "Sri Potti Sriramulu Nellore": ("Nellore",), "NTR": ("NTR district",), "Konaseema": ("Konaseema", "Ambedkar Konaseema"),
                "Alluri Sitharama Raju": ("ASR district", "Alluri Sitarama Raju"), "Dadra and Nagar Haveli and Daman and Diu": ("Dadra and Nagar Haveli", "Daman and Diu"),
                "United States of America": ("USA", "United States", "U.S."), "United Kingdom": ("UK", "Britain", "England"), "Myanmar": ("Burma",),
                "Sri Lanka": ("Ceylon",), "Democratic Republic of the Congo": ("DR Congo", "Congo"), "Russia": ("Russian Federation", "USSR", "Soviet Union")}
aq = {}
for k, key in (("states", "s"), ("districts", "d"), ("countries", "c")):
    aq[key] = {}
    for a_ in GM[k]:
        n = a_["n"]
        names = {n} | set(AREA_ALIASES.get(n, ()))
        if key == "d" and n in ("Krishna", "Guntur", "Kurnool", "Chittoor", "Tirupati", "Eluru", "Kakinada", "Anakapalli", "Nandyal", "Bapatla", "Prakasam", "Palnadu", "Srikakulam", "Vizianagaram", "Visakhapatnam", "Polavaram", "Markapuram"):
            names = {n + " district", n + " District"} | ({n} if n not in ("Krishna", "Polavaram") else set())
        ids = mcq_ids(names, cap=600)
        if ids:
            aq[key][n] = ids
GA["aq"] = aq
W(f"{OUT}/map.json", GM)
W(f"{OUT}/atlas.json", GA)
reach = {q for l in GM["layers"] for it in l["i"] for q in it["q"]} | {q for v in aq.values() for x in v.values() for q in x}
STATS["MCQs reachable from the map"] = len(reach)

# ------------------------------------------------------------------ report
tot = {B: sum(len(v) for v in mcq_out[B]["rows"].values()) for B in range(1, 7)}
lines = ["# Rocket Prep Group 2: build report", "",
         "Built by `python3 tools/rocketg2_build.py` from the Rocket Prep assets, data/rocketg2/map1-5.json (page -> Group 2 leaf),",
         "data/rocketg2/nearest.json (books 1-4: pages outside the syllabus -> nearest leaf, kept as \"Beyond syllabus\"),",
         "data/rocketg2/count_done.json and the Group 2 app (syllabus, plan dates, maps, Current Affairs MCQs).", "",
         "## Content", "", "| Book | Units | Topics | Pages | MCQs |", "|---|---|---|---|---|"]
for b in ix_out:
    lines.append(f"| {b['id']} {b['short']} | {', '.join(u['code'] for u in b['units'])} | {len(b['rows'])} | {b['pages']} | {tot[b['id']]:,} |")
lines.append(f"| **All** | | {sum(len(b['rows']) for b in ix_out)} | {sum(b['pages'] for b in ix_out)} | {sum(tot.values()):,} |")
rk_pages = sum(len(t["secs"]) for t in TOPICS)
rk_q = sum(tot[B] for B in range(1, 6))
RK_TOTAL = sum(len(v) for b in range(1, 6) for v in rk_mcq[b]["rows"].values())
lines += ["", f"- Rocket Prep notes: {len(TOPICS)} topics, {rk_pages} pages ({sum(1 for t in TOPICS for x in t['secs'] if x[4])} of them outside the Group 2 syllabus, "
          f"kept under their nearest leaf with the badge \"{BEYOND}\"; {sum(1 for t in TOPICS if t['unit'] == 'X')} topics wholly outside it sit in the unit "
          f"\"{UNIT_TITLE['X']}\" of their subject's book), {rk_q:,} MCQs.",
          f"- Left out: {STATS['pages dropped (book 5, outside the syllabus)']} pages of book 5 (Science & Environment: general physics, chemistry and biology "
          f"outside the syllabus), {STATS['topics dropped (no page left)']} topics left with no page, and the {RK_TOTAL - rk_q:,} MCQs filed under those pages "
          f"(of Rocket Prep's {RK_TOTAL:,}).",
          f"- Current Affairs (book 6): Group 2's Current Affairs MCQs ({tot[6]:,}): its 116 Current Affairs topics, plus its {len(CA) - 116} other shown "
          f"Current Affairs topics (books 2 and 5; {STATS['Group 2 CA topics left out (hidden in Group 2, no MCQs)']} hidden ones with no MCQs left out). "
          f"Pages: {STATS['CA topics with Rocket pages']} topics use Rocket's Current Affairs pages (rocketoneliner book 6: "
          f"{sum(1 for c in CA if c['same'])} line up page for page with Group 2's; the other {sum(1 for c in CA if c['pages'] == 'rocket' and not c['same'])} have no Group 2 MCQ), "
          f"{STATS['CA topics with Group 2 pages']} use Group 2's pages (their page lists differ, so Group 2's MCQs stay on the right page).",
          f"- Every MCQ has `lf` (its page's leaf; Current Affairs: Group 2's own). MCQ ids: {len(ALL_IDS):,} distinct; "
          f"{len(RENAMED)} Group 2 Current Affairs MCQs had the id of a different Rocket Prep MCQ and were given the suffix \"-g2\" ({', '.join(RENAMED)}).",
          f"- Map tab: Group 2's maps and atlas, every place relinked to this app's notes and MCQs ({STATS['MCQs reachable from the map']:,} MCQs reachable).",
          "- No daily Current Affairs download and no short notes (edition.json without caUpTo/caIso, revnotes.json empty).",
          "", "## MCQ pattern: pre-2022 APPSC statement form", "",
          "Statement-type MCQs (Rocket Prep's and the Group 2 Current Affairs non-PYQ ones; past-paper questions keep their wording)",
          "now read \"Consider the following statements:\\n1. ...\\n2. ...\\nWhich of the statements given above is/are correct?\" with code options",
          "(\"1 only\", \"1 and 2 only\", \"1, 2 and 3\"; two statements: \"1 only\", \"2 only\", \"Both 1 and 2\", \"Neither 1 nor 2\"). The correct code's",
          "position is spread over A-D by a hash of the id; the other codes are in their natural order.", "", "| | MCQs |", "|---|---|"]
for k, v in sorted(STATS.items()):
    if k.startswith(("converted", "skipped")):
        lines.append(f"| {k} | {v:,} |")
lines += ["", "## Examples (before -> after)", ""]
for kind in ("Roman statements", "Statement A/B", "How many"):
    for bq, aq_ in EXAMPLES[kind][:2]:
        lines += [f"### {kind}: `{bq['id']}`", "", "Before:", "```", bq["s"]] + [f"{'ABCD'[i]}) {x}" for i, x in enumerate(bq["o"])] + \
                 [f"Answer: {'ABCD'[bq['a']]}", "```", "After:", "```", aq_["s"]] + [f"{'ABCD'[i]}) {x}" for i, x in enumerate(aq_["o"])] + \
                 [f"Answer: {'ABCD'[aq_['a']]}", "```", f"Explanation after: {aq_.get('x', '')}", ""]
lines += ["## Tests", "", "app/src/testRocketg2 (RocketG2Test): edition (name, no short notes, no Current Affairs download, the Group 2 books);",
          "topics, pages and MCQs per book, every MCQ on a page of its topic with a valid Group 2 leaf, syllabus counts; book 5's",
          "dropped pages absent, the 55 \"Beyond syllabus\" pages present; every converted statement MCQ ends with a pre-2022 closing",
          "line and has 4 different valid codes, no \"Statement A\" option left; plan dates and planmcq.json current; the map's MCQs",
          "are this app's; screenshots (Today, Notes, a subject, a book, a topic, a statement MCQ, Syllabus, MCQs tab).",
          "    ./gradlew :app:testRocketg2DebugUnitTest :app:assembleRocketg2Release", ""]
open(REPORT_MD, "w").write("\n".join(lines) + "\n")
print(json.dumps(dict(STATS), indent=1))
print({b["id"]: (len(b["rows"]), b["pages"], tot[b["id"]]) for b in ix_out}, "MCQs", sum(tot.values()))
print("plan: Prelims", st1, "Mains", st2, len(days), "days")
