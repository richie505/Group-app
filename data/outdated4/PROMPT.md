# Outdated budget MCQs: review job <NN>

`data/outdated4/cands_<NN>.jsonl` holds MCQs of the APPSC Group 2 app that ask about an older Union or Andhra
Pradesh budget (`id, book, row, pyq, src, s` stem, `o` options, `a` key index (-1 = APPSC deleted it), `x`
explanation, `note` the linked notes line). Example the owner found: "In the AP Budget 2016-17, allocation to
irrigation was increased by how much?" The owner (prelims 7 Jan 2027) wants these brought to the LATEST budgets:
the **Union Budget 2026-27** (presented 1 February 2026) and the **AP Budget 2026-27** (confirm its date and presenter
from sources) - or a later revised or interim budget if one exists.

For EVERY line decide:

- **keep**: the question is plainly history that stays true and still matters (who presented the first combined
  Railway and General Budget in 2017; when the Budget date moved to 1 February; the year a lasting scheme or
  institution was first announced, e.g. JAM, NMP, PM-KISAN) or you cannot confirm a 2026-27 equivalent from two
  sources.
- **update**: the question asks a budget figure, allocation, growth estimate, target, theme, presenter or
  announcement of an old budget year (an old budget's numbers are not what the exam asks now). Find the
  equivalent in the 2026-27 budget (same kind of fact: the sector's allocation, the growth estimate, the
  fiscal-deficit target, the presenter, the flagship announcements, the outlay) with web search and confirm it
  from **two independent sources**, at least one official (indiabudget.gov.in, PIB, apfinance.gov.in budget
  speech or volumes, PRS India budget analysis) or a major newspaper. No figures from memory.

Output `data/outdated4/out_<NN>.jsonl`, one line per input line, same order:
```
{"id": "...", "action": "keep", "why": "history that still matters"}
{"id": "...", "action": "update", "year": "2026-27", "sources": ["https://...", "https://..."],
 "s": "...", "o": ["...","...","...","..."], "a": 1, "x": "...",        <- app MCQs only (pyq false)
 "latest": "AP Budget 2026-27: water resources Rs ... crore (...).",     <- PYQs only (pyq true)
 "note_old": "...", "note_new": "..."}
```
- App MCQ (`pyq` false): rewrite it about the 2026-27 budget - the same kind of fact, short and direct, with
  "2026-27" in the stem; same number of options, all distinct and plausible; `a` 0-based; `x` one or two lines.
- PYQ (`pyq` true): never change its stem, options or key. Give only `latest`, one short line with the 2026-27
  equivalent (do not start it with the word "Latest").
- `note_old` / `note_new`: when `note` states the old budget figure as current, the exact piece of `note` to change
  (inside ONE table cell, never containing " | ") and its replacement with "2026-27". Leave both out otherwise.
- Do not ask an exact figure on which your sources disagree; use a rounded or descriptive answer they both support.
- Group 2 level only; no Mental Ability content.

Keep scratch files under /tmp/claude-0/outdated4_<NN>/. Never use the Anthropic API. Do not commit, push or run git.
Final report: keep / update counts and the 5 most important updates.
