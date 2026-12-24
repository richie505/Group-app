# Latest-update check: job <NN>

`data/outdated5/cands_<NN>.jsonl` holds MCQs of the APPSC Group 2 app (`id, book, row, pyq, src, s` stem, `o`
options, `a` key index (-1 = APPSC deleted it), `x` explanation, `note` the linked notes line). The owner (prelims
7 Jan 2027; today is late December 2026) wants EVERY MCQ checked for a possible latest update: any fact that can
change - who holds an office, a rank, a statistic, a count, the latest edition of a report or index, a scheme's
current name or status, the latest winner or host, a record, the current law or policy, the present AP
government's equivalent - must be the latest as of December 2026.

For EVERY line decide:

- **keep** (most lines): the fact does not change (history, a constitutional article, a definition, science,
  geography, a past event asked as that event, an Act's year), or it is already the latest, or you cannot
  confirm a newer fact from two sources. Do not search for plainly fixed facts; search where the fact can change.
- **update**: a newer fact exists. Confirm it with web search from **two independent sources**, at least one
  official (ministry, PIB, RBI, NITI, MoSPI, ECI, the body's own site, AP government, apfinance.gov.in) or a
  major newspaper. No facts from memory. Also apply the owner's theme rule: an MCQ on an old or minor scheme,
  portal or programme matters through the most recent development on the SAME theme - give that.

Output `data/outdated5/out_<NN>.jsonl`, one line per input line, same order:
```
{"id": "...", "action": "keep", "why": "fixed fact"}
{"id": "...", "action": "update", "year": "2026", "sources": ["https://...", "https://..."],
 "s": "...", "o": ["...","...","...","..."], "a": 1, "x": "...",        <- app MCQs only (pyq false)
 "latest": "...",                                                       <- PYQs only (pyq true)
 "note_old": "...", "note_new": "..."}
```
- App MCQ (`pyq` false): rewrite it to the latest fact; name the year in the stem; same number of options, all
  distinct and plausible; `a` 0-based; `x` one or two lines.
- PYQ (`pyq` true): never change its stem, options or key. Give only `latest`, one short line (do not start it
  with the word "Latest"). If the explanation already carries an "Update (Dec 2026)" or "Latest" line saying the
  same, keep.
- `note_old` / `note_new`: only when `note` states the old fact as current: the exact piece of `note` (inside ONE
  table cell, never containing " | ") and its replacement with the year.
- Do not ask an exact figure on which your sources disagree; use a rounded or descriptive answer both support.
- Known facts already settled in this app (do not contradict): VB-G RAM G replaced MGNREGA from 1 July 2026;
  EPS 2026 replaced EPS 1995; AP Budget 2026-27 presented 14 Feb 2026 by Payyavula Keshav; India's 2025 GDP rank
  is 6th (IMF); HDI 2025 is 0.700, rank 127 (HDR 2026); DAY-NRLM renamed March 2016; Red Sanders is Endangered
  (IUCN 2021); Yogeshwar Dutt's 2012 medal stayed bronze; AP's Universal Health Policy is approved (Sep 2025),
  not confirmed as rolled out.
- Group 2 level only; no Mental Ability content.

Keep scratch files under /tmp/claude-0/outdated5_<NN>/. Never use the Anthropic API. Do not commit, push or run git.
Final report: one line with keep / update counts, plus any update you are unsure of.
