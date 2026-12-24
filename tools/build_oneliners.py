#!/usr/bin/env python3
"""The app's "One-liners only" switch (ProgressStore.oneLinersOnly): on, the long PYQs that have one-liners made from
them ("<id>~oN") are left out of practice; off, every MCQ shows. Writes oneliners.json: those PYQs' ids and how many
of them each section and syllabus line holds, so every count in the app matches what practice shows.

    python3 tools/build_oneliners.py     (after any change to the MCQs; the Group 2 tests check it is current)
"""
import collections, glob, json, os, re, subprocess, sys

A = sys.argv[1] if len(sys.argv) > 1 else "app/src/group2/assets"
J = lambda p: json.load(open(f"{A}/{p}", encoding="utf8"))
def W(p, o): json.dump(o, open(f"{A}/{p}", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
PYQ = lambda q: (q.get("src") or "") not in ("app", "rocket", "ca", "?", "")
MADE = re.compile(r"~o\d+$")
base = lambda i: MADE.sub("", i)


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
    print(f"one-liners on hides {len(out['orig'])} long PYQs ({len(out['made'])} one-liners)")


build()
