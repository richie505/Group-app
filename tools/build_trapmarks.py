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
    json.dump(out, open(f"{assets}/trapmarks.json", "w"), ensure_ascii=False, separators=(",", ":"))
    print(len(dec), "decoded questions;", len(out), "app PYQs get their trap words")


if __name__ == "__main__":
    main(sys.argv[1])
