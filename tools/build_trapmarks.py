#!/usr/bin/env python3
"""The trap words of the decoded APPSC PYQs (data/pyqdecode) for the MCQ marker's Auto-mark.

    python3 tools/build_trapmarks.py app/src/group2/assets

Writes <assets>/trapmarks.json: app question id -> {"t": [trap phrases], "q": [qualifier phrases], "st": [[label, "T"/"F", decisive phrase]]} for every app PYQ
whose question matches a decoded one. A trap phrase is a word or words whose change makes a statement false (the
decoding's role "trap"); the app marks it only after the question is answered (it gives the answer away).
"""
import glob, json, re, sys

norm = lambda s: re.sub(r"[^a-z0-9]", "", s.lower())[:80]


def main(assets):
    dec = {}
    for p in glob.glob("data/pyqdecode/jobs/*.json"):
        try:
            qs = json.load(open(p))
            outs = {o["id"]: o for o in map(json.loads, filter(str.strip, open(p[:-5] + ".out.jsonl")))}
        except (FileNotFoundError, ValueError):
            continue
        for q in qs:
            o = outs.get(q["id"])
            if not o:
                continue
            t, ql, sts = [], [], []
            for st in o.get("statements", []):
                if st.get("truth") in ("T", "F") and st.get("decisive_phrase"):
                    sts.append([str(st.get("label", "")), st["truth"], st["decisive_phrase"]])
                for ph in st.get("phrases", []):
                    for piece in re.split(r"\s*(?:\.\.\.|…)\s*", ph.get("phrase", "")):
                        piece = piece.strip(" \"'“”")
                        if len(piece) < 2:
                            continue
                        if ph.get("role") == "trap" and piece not in t:
                            t.append(piece)
                        elif ph.get("role") == "qualifier" and piece not in ql:
                            ql.append(piece)
            if t or ql or sts:
                dec[norm(q["question"])] = {k: v for k, v in (("t", t), ("q", ql), ("st", sts)) if v}
    # the deciding words written for the other statement MCQs (tools/decisive.py), by question text so copies share them;
    # an MCQ a helper flagged (its explanation disagrees with the key) is left out
    sys.path.insert(0, "tools")
    import decisive
    allq = {}
    for b in range(1, 7):
        try:
            for qs in json.load(open(f"{assets}/mcq{b}.json"))["rows"].values():
                for q in qs:
                    allq[q["id"]] = q
        except FileNotFoundError:
            pass
    own = {}
    flagged = 0
    for f in glob.glob("data/decisive/[de]*.out.jsonl"):
        for line in open(f):
            if not line.strip():
                continue
            r = json.loads(line)
            q = allq.get(r.get("id"))
            if not q or (decisive.truth(q) is None and decisive.ar_truth(q) is None and decisive.hm_count(q) is None):
                continue
            if r.get("flag"):
                flagged += 1
                own[norm(q["s"]) + "|" + q["o"][q["a"]]] = None  # no green / red: the explanation disagrees with the key
                continue
            own[norm(q["s"]) + "|" + q["o"][q["a"]]] = [[l, t, p] for l, t, p in r["st"]]
    out = {}
    for b in range(1, 7):
        try:
            m = json.load(open(f"{assets}/mcq{b}.json"))
        except FileNotFoundError:
            continue
        for qs in m["rows"].values():
            for q in qs:
                d = dec.get(norm(q["s"]))
                if d and q["id"].startswith("y"):
                    out[q["id"]] = d
                elif 0 <= q.get("a", -1) < len(q.get("o") or []):
                    k = norm(q["s"]) + "|" + q["o"][q["a"]]
                    if k in own:
                        out[q["id"]] = {"st": own[k]} if own[k] else {"nt": 1}
    json.dump(out, open(f"{assets}/trapmarks.json", "w"), ensure_ascii=False, separators=(",", ":"))
    print(len(dec), "decoded questions;", len(out), "MCQs get trap / deciding words;", flagged, "flagged left out")


if __name__ == "__main__":
    main(sys.argv[1])
