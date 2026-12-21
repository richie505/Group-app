#!/usr/bin/env python3
"""Group 2 Current Affairs top-up: the news since the app's notes stop, verified, placed on the topic pages, with MCQs.
Runbook: docs/catopup.md.

    python3 tools/ca_topup.py start [YYYY-MM-DD]   new round from the day after `covered_to` to the given day (default today):
                                                    data/catopup/<round>/ with the three helper briefs for its dates
    python3 tools/ca_topup.py placejobs <round>     after research + verification: pa..pg_in.md (verified items + current pages)
    python3 tools/ca_topup.py check <round> <job>   validates new_<job>.out.jsonl
    python3 tools/ca_topup.py apply <round>         adds the news and MCQs to book6 / mcq6 / index / notelinks, moves `covered_to`
    python3 tools/ca_topup.py backfill FROM TO     a backfill round for an older period (owner, 21 Dec 2026: the months
                                                    before the daily rounds were thin): data/catopup/bf_FROM_TO/ with the
                                                    briefs plus six category jobs (backfill.md); `apply bf_...` builds it
                                                    into the app's notes only - not the download pack (installed apps
                                                    take only rounds newer than their own notes) - and leaves
                                                    `covered_to`, the app's CA date and the Today list as they are

State: data/catopup/state.json {"covered_to": "2026-12-04", "rounds": [...]}.
"""
import datetime, glob, hashlib, json, os, re, sys
sys.path.insert(0, os.path.dirname(__file__))
import cag2
from notecov import md

G = os.environ.get("G2_ASSETS", "app/src/group2/assets")
D = "data/catopup"
STATE = f"{D}/state.json"
PACK = f"{D}/ca_update.json"
HEADS = ["international", "national", "ap"]
GROUPS = {"pa": [6, 12, 18], "pb": [24, 28, 35], "pc": [42, 48], "pd": [54, 60], "pe": [67, 73, 79, 86], "pf": [96, 103], "pg": [109, 115]}
J = lambda p: json.load(open(p))
W = lambda p, d: open(p, "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))


def nice(d):
    return f"{d.day} {d.strftime('%b %Y')}"


def span(rnd):
    a, b = (datetime.date.fromisoformat(x) for x in rnd.removeprefix("bf_").removeprefix("cu_").split("_"))
    if a == b:
        return a, b, nice(b)
    return a, b, (f"{a.day} {a.strftime('%b')} - {nice(b)}" if a.year == b.year else f"{nice(a)} - {nice(b)}")


def start():
    st = J(STATE)
    a = datetime.date.fromisoformat(st["covered_to"]) + datetime.timedelta(days=1)
    b = datetime.date.fromisoformat(sys.argv[2]) if len(sys.argv) > 2 else datetime.date.today()
    if b < a:
        raise SystemExit(f"nothing to add: the notes already cover up to {st['covered_to']}")
    rnd = f"{a}_{b}"
    os.makedirs(f"{D}/{rnd}", exist_ok=True)
    _, _, label = span(rnd)
    for name in ("news", "verify", "place"):
        t = open(f"docs/catopup-{name}-helper.md").read()
        t = t.replace("{FROM}", nice(a)).replace("{TO}", nice(b)).replace("{SPAN}", label).replace("{ROUND}", rnd)
        open(f"{D}/{rnd}/{name}-helper.md", "w").write(t)
    open(f"{D}/{rnd}/jobs.md", "w").write(DAILY_JOBS.replace("{SPAN}", label))
    print(f"round {rnd} ({label}): briefs in {D}/{rnd}/ (6 research jobs in jobs.md)")
    print("next: 3 research helpers (international, national, ap) -> 3 verify helpers -> placejobs -> 7 place helpers -> apply")


BACKFILL_JOBS = """# Backfill research: your category job ({SPAN})

This is a **backfill** round: the app's Current Affairs for {SPAN} were thin. Follow news-helper.md, with these
changes. Instead of a head, you have one category job below; cover it **thoroughly for the whole period**: aim
for 40+ searches, use monthly current-affairs round-ups of the month(s) as a checklist, then confirm each item
from a news or official source. Aim for every askable item of your categories in the period (typically 25-60),
most askable first. The APPSC Group 2 2024 paper asked exactly such items: Padma Shri winners, Arjuna Awards,
Asian Winter Games, International Day of Education theme, MILAN naval exercise, new BRICS members, newly elected
presidents abroad, WHO malaria-free certification, Global Biofuel Alliance, PM Vishwakarma, India Skills Report,
India's first steel-slag road, other States' firsts, AP investments and AP railway-station awards.
No static background (founding years, HQs, member lists) unless it is part of the news itself.

Jobs (file = `news_<file>.jsonl` in this folder; the `row` numbers are in news-helper.md):
- **international_a**: summits and their outcomes, treaties and agreements, international organisations (new
  members, heads, decisions), bilateral visits and defence deals, elections and new heads of state/government
  abroad (rows 6, 12, 18).
- **international_b**: global reports and indices (agency, India's rank), international prizes (Nobel, Booker,
  Pulitzer, Oscars, Grammys, Templeton...), international sport (tournaments, winners, records, hosts), other
  countries' space and science, global environment and climate (COP, species, reports), UN/international days
  and themes (rows 24, 28, 35, 42, 48, 54, 60).
- **national_a**: bills and acts, ordinances, landmark judgments, Union Budget, Economic Survey, RBI policy,
  GST Council, trade and economy data, new central schemes and missions (launch, ministry, features),
  committees and commissions, other States' firsts ("first State to...") (rows 67, 73, 79, 86).
- **national_b**: Indian awards (Padma, Bharat Ratna, National Sports Awards, Sahitya Akademi, Jnanpith,
  Dadasaheb Phalke, gallantry), Indian sport, ISRO/DRDO/defence tests, military exercises (name, partner,
  edition, venue), appointments, resignations, obituaries, national reports, books and authors, national days
  and themes (rows 24, 28, 35, 42, 48, 54, 60).
- **ap_a**: Andhra Pradesh government - cabinet decisions, new schemes and their features, policies, budget and
  Socio-Economic Survey, appointments (rows 96, 103).
- **ap_b**: Andhra Pradesh projects, investments, MoUs, industry and infrastructure, awards to AP, GI tags,
  cultural events, AP sport and persons in news (rows 109, 115).
"""


DAILY_JOBS = BACKFILL_JOBS.split("Jobs (file", 1)[0].replace(
    "This is a **backfill** round: the app's Current Affairs for {SPAN} were thin. Follow news-helper.md, with these\nchanges. Instead of a head, you have one category job below; cover it **thoroughly for the whole period**: aim\nfor 40+ searches, use monthly current-affairs round-ups of the month(s) as a checklist, then confirm each item\nfrom a news or official source. Aim for every askable item of your categories in the period (typically 25-60),\nmost askable first.",
    "Daily round. Follow news-helper.md, with one category job below instead of a head; cover it **thoroughly**:\naim for 30+ searches, use daily current-affairs round-ups of each date as a checklist, then confirm each item\nfrom a news or official source. Aim for every askable item of your categories (typically 5-15 a day), most\naskable first.").replace("# Backfill research", "# Daily research") + "Jobs (file" + BACKFILL_JOBS.split("Jobs (file", 1)[1]


def catchup():
    """Re-cover days already covered (thinly): round cu_FROM_TO, 6 category jobs; published in the pack like a daily round."""
    a, b = (datetime.date.fromisoformat(x) for x in sys.argv[2:4])
    rnd = f"cu_{a}_{b}"
    os.makedirs(f"{D}/{rnd}", exist_ok=True)
    _, _, label = span(rnd)
    for name in ("news", "verify", "place"):
        t = open(f"docs/catopup-{name}-helper.md").read()
        t = t.replace("{FROM}", nice(a)).replace("{TO}", nice(b)).replace("{SPAN}", label).replace("{ROUND}", rnd)
        open(f"{D}/{rnd}/{name}-helper.md", "w").write(t)
    open(f"{D}/{rnd}/jobs.md", "w").write(DAILY_JOBS.replace("{SPAN}", label) +
        "\nCatch-up: these days are already in the app, thinly. Skip what the pages already have; find the rest.\n")
    print(f"catch-up round {rnd} ({label}): briefs in {D}/{rnd}/ (6 research jobs in jobs.md)")


def backfill():
    a, b = (datetime.date.fromisoformat(x) for x in sys.argv[2:4])
    rnd = f"bf_{a}_{b}"
    os.makedirs(f"{D}/{rnd}", exist_ok=True)
    _, _, label = span(rnd)
    for name in ("news", "verify", "place"):
        t = open(f"docs/catopup-{name}-helper.md").read()
        t = t.replace("{FROM}", nice(a)).replace("{TO}", nice(b)).replace("{SPAN}", label).replace("{ROUND}", rnd)
        open(f"{D}/{rnd}/{name}-helper.md", "w").write(t)
    open(f"{D}/{rnd}/backfill.md", "w").write(BACKFILL_JOBS.replace("{SPAN}", label))
    print(f"backfill round {rnd} ({label}): briefs in {D}/{rnd}/ (6 category jobs in backfill.md)")


def items(rnd):
    out = []
    for h in HEADS:
        for f in sorted(glob.glob(f"{D}/{rnd}/news_{h}*.verified.jsonl")):
            out += [json.loads(l) for l in open(f) if l.strip()]
    return out


def book_rows():
    bk = J(f"{G}/book6.json")
    return bk, [r for u in bk["units"] for r in u["rows"]]


CHUNK = 45  # items per placement job; a bigger group is split into pa, pa2, pa3 ...


def jobs_of(rnd):
    f = f"{D}/{rnd}/jobs.json"
    return J(f) if os.path.exists(f) else list(GROUPS)


def placejobs(rnd):
    its = items(rnd)
    _, rows = book_rows()
    names = []
    for j, rs in GROUPS.items():
        mine = [o for o in its if int(o["row"]) in rs]
        parts = [mine[i:i + CHUNK] for i in range(0, len(mine), CHUNK)] or [[]]
        for k, part in enumerate(parts):
            name = j if k == 0 else f"{j}{k + 1}"
            out = [f"# News placement job {name}: sections {rs}", "", "## Verified news items", ""]
            for n, o in enumerate(part):
                out.append(f"[{n}] section {o['row']} | {o.get('date', '')} | {o.get('topic', '')} | {o['title']}")
                out += [f"    - {x}" for x in o["facts"]]
            for r in rs:
                out += ["", f"## Section {r}: current pages", ""]
                for s in rows[r]["secs"]:
                    out += [f"### {s['t']}", md(s["b"]), ""]
            open(f"{D}/{rnd}/{name}_in.md", "w").write("\n".join(out) + "\n")
            json.dump(len(part), open(f"{D}/{rnd}/{name}.n.json", "w"))
            names.append(name)
            print(name, len(part), "items")
    json.dump(names, open(f"{D}/{rnd}/jobs.json", "w"))


def read(rnd, j):
    n = J(f"{D}/{rnd}/{j}.n.json")
    _, _, label = span(rnd)
    errs, seen, lines, pos, keys = [], set(), [], [0, 0, 0, 0], set()
    p = f"{D}/{rnd}/new_{j}.out.jsonl"
    if n == 0:
        return [], []
    if not os.path.exists(p):
        return [], ["no output"]
    for ln, line in enumerate(open(p), 1):
        if not line.strip():
            continue
        try:
            o = json.loads(line)
        except Exception:
            errs.append(f"line {ln}: bad json"); continue
        if "skip" in o:
            seen.update(o["skip"] if isinstance(o["skip"], list) else [o["skip"]])
            if not o.get("why"):
                errs.append(f"line {ln}: skip without why")
            continue
        if int(o.get("row", -1)) not in GROUPS[j[:2]]:
            errs.append(f"line {ln}: row {o.get('row')} not in job"); continue
        if not o.get("sub") or len(o["sub"]) > 60:
            errs.append(f"line {ln}: sub title missing or > 60 chars")
        if re.search(r"\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]* 20\d\d|^Latest", o.get("sub", "")):
            errs.append(f"line {ln}: a page is named by its topic, not by a date")
        if (o["row"], o["sub"]) in keys:
            errs.append(f"line {ln}: second line for the same page")
        keys.add((o["row"], o["sub"]))
        seen.update(o.get("items", []))
        mdt = o.get("md", "")
        if not mdt.lstrip().startswith(f"## Update: {label}"):
            errs.append(f"line {ln}: md must start with '## Update: {label}'")
        if "###" in mdt or re.search(r"(?m)^# ", mdt) or re.search(r"(?m)^\|[\s:|-]+\|\s*$", mdt):
            errs.append(f"line {ln}: md has # / ### lines or a table separator row")
        if len(o.get("mcqs", [])) < len(o.get("items", [])) or not o.get("items"):
            errs.append(f"line {ln}: no items, or fewer MCQs than items")
        for q in o.get("mcqs", []):
            ok = isinstance(q.get("o"), list) and len(q["o"]) == 4 and len({x.strip().lower() for x in q["o"]}) == 4
            if not ok or q.get("a") not in (0, 1, 2, 3) or not q.get("s") or not q.get("x"):
                errs.append(f"line {ln}: MCQ needs s, 4 distinct options, a 0-3 and x: {str(q.get('s'))[:40]}")
            elif any(re.search(r"all of the above|none of the above", x, re.I) for x in q["o"]):
                errs.append(f"line {ln}: all/none of the above")
            else:
                pos[q["a"]] += 1
        lines.append(o)
    miss = [k for k in range(n) if k not in seen]
    if miss:
        errs.append(f"items neither placed nor skipped: {miss}")
    if sum(pos) >= 20 and max(pos) > 0.4 * sum(pos):
        errs.append(f"answer positions unbalanced {pos}")
    return lines, errs


def check(rnd, j):
    lines, errs = read(rnd, j)
    print(j, "ok" if not errs else "FAIL", f"({len(lines)} page lines, {sum(len(o['mcqs']) for o in lines)} MCQs)", *errs[:12], sep="\n  " if errs else " ")
    return not errs


def apply(rnd):
    st = J(STATE)
    if rnd in st.get("rounds", []) or rnd in st.get("backfill", []) or rnd in st.get("catchup", []):
        raise SystemExit(f"{rnd} is already applied")
    todo = []
    for j in jobs_of(rnd):
        lines, errs = read(rnd, j)
        if errs:
            raise SystemExit(f"{j} does not pass")
        todo += lines
    bk, rows = book_rows()
    m, ix, nl = J(f"{G}/mcq6.json"), J(f"{G}/index.json"), J(f"{G}/notelinks.json")
    have = {q["id"] for v in m["rows"].values() for q in v}
    pages = mcqs = newp = 0
    adds = []
    for o in todo:
        row = int(o["row"])
        tmp = f"{D}/.tmp.md"
        open(tmp, "w").write("### x\n" + o["md"].strip() + "\n")
        blocks = cag2.parse(tmp)[1][0][1]
        os.remove(tmp)
        secs = rows[row]["secs"]
        k = next((i for i, s in enumerate(secs) if s["t"] == o["sub"]), None)
        if k is None:
            secs.append({"t": o["sub"], "badges": [], "b": [], "p": 1, "rk": 1}); k = len(secs) - 1; newp += 1
        first = len(secs[k]["b"])
        secs[k]["b"] += blocks
        pages += 1
        lf = next((q.get("lf") for q in m["rows"][str(row)] if q.get("lf")), "x")
        new_ids = []
        for q in o["mcqs"]:
            qid = "nd" + hashlib.md5((o["sub"] + q["s"]).encode()).hexdigest()[:10]
            if qid in have:
                continue
            have.add(qid)
            new_ids.append(qid)
            m["rows"][str(row)].append({"id": qid, "s": q["s"], "o": q["o"], "a": q["a"], "x": q["x"], "rs": "one-liner", "tg": ["pattern:Direct"], "lf": lf})
            m["subs"][str(row)].append(k)
            # the notes line that states the answer: the best word match among the lines just added
            ans = set(re.findall(r"[a-z0-9]+", str(q["o"][q["a"]]).lower()))
            best, bs = None, 0
            for bi in range(first, len(secs[k]["b"])):
                b = secs[k]["b"][bi]
                cands = [(f"{bi}.{ri}", " ".join("".join(x[0] for x in c) for c in r)) for ri, r in enumerate(b["r"])] if b["k"] == "t" else \
                    ([] if b["k"] == "h" else [(str(bi), "".join(x[0] for x in b.get("x", [])))])
                for ref, t in cands:
                    sc = len(ans & set(re.findall(r"[a-z0-9]+", t.lower())))
                    if sc > bs:
                        best, bs = ref, sc
            if best:
                nl[qid] = [f"6:{row}:{k}:{best}"]
            mcqs += 1
        adds.append({"row": row, "sub": o["sub"], "k": k, "b": blocks, "mcqs": [x for x in m["rows"][str(row)] if x["id"] in new_ids],
                     "links": {i: nl[i] for i in new_ids if i in nl}})
        ir = ix["books"][5]["rows"][row]
        ir["n"], ir["q"] = len(secs), len(m["rows"][str(row)])
    W(f"{G}/book6.json", bk); W(f"{G}/mcq6.json", m); W(f"{G}/index.json", ix); W(f"{G}/notelinks.json", nl)
    b = span(rnd)[1]
    if rnd.startswith("bf_"):  # built into the app's notes only; the daily rounds' date and pack stay as they are
        st.setdefault("backfill", []).append(rnd)
        json.dump(st, open(STATE, "w"), indent=1)
        total = sum(len(v) for bb in range(1, 7) for v in J(f"{G}/mcq{bb}.json")["rows"].values())
        print(f"backfill {rnd}: news added to {pages} pages ({newp} new), {mcqs} MCQs; MCQs in the app: {total}")
        return
    # the pack date: phones take only a round dated later than everything they have, so it must keep rising,
    # also after a catch-up round (which re-covers earlier days and gets the next free date)
    pack = J(PACK) if os.path.exists(PACK) else {"rounds": []}
    last = max((r["to"] for r in pack["rounds"]), default="")
    to = str(b) if str(b) > last else str(datetime.date.fromisoformat(last) + datetime.timedelta(days=1))
    if rnd.startswith("cu_"):
        st.setdefault("catchup", []).append(rnd)
    else:
        st["covered_to"] = str(b); st.setdefault("rounds", []).append(rnd)
    json.dump(st, open(STATE, "w"), indent=1)
    ed = J(f"{G}/edition.json"); ed["caIso"] = to
    if not rnd.startswith("cu_"):
        ed["caUpTo"] = nice(b)
    # the Today tab's "New current affairs" list: this round's pages and MCQs
    ed.setdefault("caUpdates", []).append({"label": span(rnd)[2], "pages": [[a["row"], a["k"], ix["books"][5]["rows"][a["row"]]["title"].split(" - ")[0].strip() + " › " + a["sub"]] for a in adds],
                                           "ids": [q["id"] for a in adds for q in a["mcqs"]]})
    W(f"{G}/edition.json", ed)
    # the pack installed apps download (app/.../platform/CaUpdater.kt): every round so far; an app takes the ones newer than itself
    pack["rounds"].append({"to": to, "label": span(rnd)[2], "adds": adds})
    W(PACK, pack)
    total = sum(len(v) for bb in range(1, 7) for v in J(f"{G}/mcq{bb}.json")["rows"].values())
    print(f"round {rnd}: news added to {pages} pages ({newp} new), {mcqs} MCQs; notes now cover up to {nice(b)}; MCQs in the app: {total}")
    print("next: place_and_sort.py --sort-only; build_plan_mcq.py; set the MCQ count in Group2Test.kt; version; test; build")


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "start": start()
    elif c == "placejobs": placejobs(sys.argv[2])
    elif c == "check": sys.exit(0 if check(sys.argv[2], sys.argv[3]) else 1)
    elif c == "apply": apply(sys.argv[2])
    elif c == "backfill": backfill()
    elif c == "catchup": catchup()
