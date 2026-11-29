# Notes vs MCQ conflicts: decide which is right and fix it

`data/notecov/conflicts/kN.md` lists conflicts found while checking the Group 2 notes against their MCQs.
Each block `=== CONFLICT n | SUB b:r:k | topic > subsection` has the FLAGGED disagreement, the subsection's
NOTES, and its MCQs: `[id PYQ tier] stem || A. … | *B. … | …` (`*` marks the current key; `PYQ` means a
real previous-year question).

For each conflict, find the **true, current** fact. Use your knowledge and, for anything recent or
uncertain (appointments, current office-holders, 2023–2026 numbers, scheme dates), check reliable sources
with web search (official sites, PIB, the body's own site, major newspapers). Then choose a verdict:

- `notes_wrong` – the notes are wrong. Give `notes_fix`: a list of `{"old","new"}` where `old` is text copied
  **exactly** from the NOTES (a short unique phrase inside one cell or line) and `new` is the corrected text.
- `mcq_wrong` – the MCQ is wrong. Give `mcq_id`. If it is **not** a PYQ, give `mcq_fix` `{"a":k}` (0-based) or
  `{"o":[4 options],"a":k}` and `mcq_x`, a new explanation. If it **is** a PYQ, never change it: give `mcq_x`
  (a one–two line note on the correct fact); it will be tagged "disputed".
- `both_wrong` – both need fixing (give both).
- `no_conflict` – both are right (e.g. different years or definitions both stated correctly, or the PYQ was
  correct when set and the notes say what changed since). Explain in `why`.

When a PYQ was right when asked but the fact has since changed (a new office-holder, a renamed scheme), keep
the latest fact in the notes and use `mcq_wrong` with `mcq_x` saying what was true then and what is true now.

Output `data/notecov/conflicts/kN.out.jsonl`, one line per conflict, in order:
```
{"n":12,"verdict":"notes_wrong","why":"SAPTA signed Apr 1993, in force Dec 1995","notes_fix":[{"old":"SAPTA 1995","new":"SAPTA signed 1993, in force 1995"}]}
```
Run `python3 tools/notecov_conflicts.py check kN` until it prints `ok`. Write only your output file; keep
scratch files in your own folder under /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/kN/.
