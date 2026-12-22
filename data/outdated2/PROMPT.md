# Outdated statistics in MCQs: review job <NN>

`data/outdated2/cands_<NN>.jsonl` holds MCQs of the APPSC Group 2 app whose question rests on a dated figure
(`id, book, row, pyq, src, s` stem, `o` options, `a` key index, `x` explanation, `note` the linked notes line).
The owner found MCQs like "What was India's world rank in manganese ore production in 2020?" and wants every
such figure brought to the **latest official edition** (the exam is in January 2027).

This second batch is MCQs that say "older data", "in the older data", "older books", or whose explanation says
another State "now leads" / "leads in recent years", plus app MCQs made from an older PYQ that ask which State
leads or produces most (e.g. "Which State led barley production in the older data?" - Uttar Pradesh, while
Rajasthan leads now). The owner wants the CURRENT answer, not the old one. For an app MCQ, rewrite it to the latest
year's data: drop "older data" wording, name the year in the stem ("in 2024-25"), and set options and key to the
latest leader (official crop / production statistics: Ministry of Agriculture's latest Agricultural Statistics at a
Glance or advance estimates, DAHD, Spices Board, Ministry of Mines/IBM, NHB, etc.). Keep only an app MCQ that is
truly about a historical event.

For EVERY line decide:

- **keep**: the date is part of a one-time or historical fact that does not change (the 1991 reforms, the first
  SDG India Index 2018, an Act of 2005, a Five-Year Plan's target, Census 2011 as the latest census, who won in a
  named year when the question is about that year's event), or no newer edition exists. Most lines are keep.
- **update**: a recurring statistic (a rank, production figure, index or report edition, survey number, share,
  count of sites, forest/tiger estimate ...) for which a newer official edition has been published. Find the
  latest edition with web search and confirm it from **two independent sources**, at least one official
  (Ministry/PIB/RBI/NITI/MoSPI/IBM Indian Minerals Yearbook/USGS/UN body/the report's own site). No figure from
  memory. If you cannot confirm the newer figure from two sources, write keep with why "no confirmed newer figure".

Output `data/outdated2/out_<NN>.jsonl`, one line per input line, same order:
```
{"id": "...", "action": "keep", "why": "historical"}
{"id": "...", "action": "update", "year": "2024", "sources": ["https://...", "https://..."],
 "s": "...", "o": ["...","...","...","..."], "a": 2, "x": "...",            <- app MCQs only (pyq false)
 "latest": "India 2nd in primary aluminium (2024, IBM/USGS).",                <- PYQs only (pyq true)
 "note_old": "aluminium (primary) 3rd", "note_new": "aluminium (primary) 2nd (2024)"}
```
- App MCQ (`pyq` false): rewrite stem, options, key and explanation to the latest edition; say the year in the
  stem ("in 2024"); keep the same number of options, all distinct and of the same kind; `a` 0-based.
- PYQ (`pyq` true): never change its stem, options or key (it is a real paper's question as asked). Give only
  `latest`, one short line that is added to its explanation.
- `note_old` / `note_new`: when `note` states the old figure, the exact piece of `note` to replace (copied
  character for character, as short as possible) and its replacement with the year. Leave both out otherwise.
- Group 2 level only; no Mental Ability content.

Keep scratch files under /tmp/claude-0/outdated2_<NN>/. Never use the Anthropic API. Do not commit, push or run git.
Final report: keep / update counts and the 5 most important updates.
