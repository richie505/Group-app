# Group 2 Current Affairs top-up: second-source check of new news items

`data/catopup/cu_2026-12-19_2026-12-20/<job>.jsonl` holds current-affairs items (19 Dec - 20 Dec 2026) found by a first researcher:
`{"row","date","topic","title","facts":[...],"source","source_name"}`. Many rest on one current-affairs
round-up site. They go into an exam-preparation app, so a wrong fact (above all a wrong death, appointment,
winner, rank or number) does real harm.

For **every** item, check it with the search tool against a source independent of the item's own source:
an official site (PIB, a ministry, the body itself, UN/WHO/World Bank, a sports federation), or a major
newspaper / news agency (The Hindu, Indian Express, Times of India, Hindustan Times, PTI, Reuters, AP, BBC,
ESPN). A second round-up or coaching site does not count as independent.

- Confirmed: keep the item; correct any detail the better source states differently; drop any single fact line
  the independent source does not support. Add `"confirm": "<url of the independent source>"`.
- A death, resignation, election result, court ruling, award winner, rank or record: needs an official source
  or a major news outlet. If you cannot find one, drop the item.
- Not confirmed after 2-3 searches: drop the item. Do not keep anything on the first source alone, and do not
  use your memory as confirmation.
- Never add new facts beyond what the sources state.

Output `data/catopup/cu_2026-12-19_2026-12-20/<job>.verified.jsonl` (the kept items, same fields plus "confirm") and
`data/catopup/cu_2026-12-19_2026-12-20/<job>.dropped.txt` (one line per dropped item: title - reason). Final report: kept / dropped counts
and the 5 most important drops. Write only those two files; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API. Do
not commit, push or run git.
