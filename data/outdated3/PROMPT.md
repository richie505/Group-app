# Outdated government schemes in MCQs: review job <NN>

`data/outdated3/cands_<NN>.jsonl` holds MCQs of the APPSC Group 2 app that mention a government scheme
(`id, book, row, pyq, src, s` stem, `o` options, `a` key index, `x` explanation, `note` the linked notes line, `why`).
The owner (prelims 7 Jan 2027) found many MCQs on schemes that are no longer current, above all **Andhra Pradesh
schemes of the previous (YSRCP, 2019-24) government** - YSR / Jagananna schemes, Amma Vodi, Navaratnalu, Rythu
Bharosa, YSR Pension Kanuka, Aarogyasri under that name, the volunteer system, RBKs ... - while the **present AP
government's schemes (since June 2024: the Super Six and the rest)** are what the exam asks now. Also central schemes
that were merged, renamed, replaced or ended. The owner wants the CURRENT schemes.

For EVERY line decide:

- **keep**: the MCQ is about something still current; or it is plainly historical (the 1991 reforms, a Five-Year
  Plan, a scheme's launch year asked as history, a party's founding) and still true as worded; or you cannot confirm
  a change from two sources.
- **update**: the scheme was renamed, replaced, merged or ended, or the MCQ presents an old scheme as current. Find
  what replaced it (its current name, launch date, ministry/department, key features or amount) with web search and
  confirm from **two independent sources**, at least one official (AP government / CMO / department sites, AP
  budget or Socio-Economic Survey 2025-26, PIB, the ministry, gazette) or a major newspaper. No facts from memory.

Output `data/outdated3/out_<NN>.jsonl`, one line per input line, same order:
```
{"id": "...", "action": "keep", "why": "still current"}
{"id": "...", "action": "update", "year": "2025", "sources": ["https://...", "https://..."],
 "s": "...", "o": ["...","...","...","..."], "a": 1, "x": "...",          <- app MCQs only (pyq false)
 "latest": "Amma Vodi was replaced by Talliki Vandanam (2025): Rs 15,000 a year per school child.",  <- PYQs only
 "note_old": "...", "note_new": "..."}
```
- App MCQ (`pyq` false): rewrite it about the CURRENT scheme - ask what an exam would ask now (its name, what it
  gives, to whom, the department, the year). Same number of options, all distinct and plausible; `a` 0-based;
  `x` one or two lines that say what replaced what and when.
- PYQ (`pyq` true): never change its stem, options or key (it is a real paper's question as asked). Give only
  `latest`, one short line added to its explanation saying what the scheme is now.
- `note_old` / `note_new`: when `note` presents the old scheme as current, the exact piece of `note` to change
  (character for character, as short as possible) and its replacement ("Amma Vodi (now Talliki Vandanam, 2025)").
- Group 2 level only; no Mental Ability content.

Keep scratch files under /tmp/claude-0/outdated3_<NN>/. Never use the Anthropic API. Do not commit, push or run git.
Final report: keep / update counts and the 5 most important updates.

## Notes job (job name "notes")

`data/outdated3/notes_cands.jsonl` holds notes lines (`ref`, `page`, `text`) that name an old AP scheme. For each,
decide the same way; for an outdated one write `{"ref": "...", "old": "<exact piece of text>", "new": "<replacement>"}`
to `data/outdated3/notes_out.jsonl` (keep: leave it out). The new text keeps the old name in brackets when an exam
could still ask it ("Talliki Vandanam (earlier Amma Vodi), 2025"). Same two-source rule.
