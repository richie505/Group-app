# Group 2 Current Affairs top-up: place the new news (1 Feb - 28 Feb 2026) on the pages and write its MCQs

The app's Current Affairs notes were rewritten topic-wise at APPSC Group 2 level. They cover events up to
the day before 1 Feb 2026. Your input `data/catopup/bf_2026-02-01_2026-02-28/<job>_in.md` has:

1. **Verified news items** `[n] section R | date | topic | title` + fact lines. Every fact line was checked
   against two sources. These are the only facts you may use for the news.
2. The **current pages** of the sections in your job (`### Page title` + notes).

## What to do

For every news item decide:

- **Already on the pages** (same event, same facts): skip it. If the page has the event but the item adds a
  new askable fact (result, winner, date, number), place only the new fact.
- **Not Group 2 level** (minor, routine, no askable one-fact question) or the same event as another item
  (the national and international lists overlap): skip it.
- Otherwise **place it** on the page of its section whose topic it belongs to (the exact existing
  `### ` title of a page in the item's section). You may move an item to another section of your job when its
  topic clearly belongs there. Only if no page fits, add a new page named by its topic (60 characters at most,
  never by a date or "Latest").

## Output: `data/catopup/bf_2026-02-01_2026-02-28/new_<job>.out.jsonl`

One line per page that receives news (never two lines for the same section + page):

```
{"row": 48, "sub": "<exact page title>", "items": [3, 7], "md": "## Update: 1 Feb - 28 Feb 2026\n| Event | Key facts |\n| ... | ... |\n- ...", "mcqs": [{"s": "...", "o": ["..","..","..",".."], "a": 2, "x": "..."}]}
```

and for every item you do not place, a line `{"skip": [n, ...], "why": "already on page X" | "duplicate of [m]" | "not Group 2 level"}`.
Every item number must appear exactly once, in an `items` list or a `skip` list.

`md` (appended to the end of that page), in the notes' own format:
- starts with `## Update: 1 Feb - 28 Feb 2026`;
- tables as `| a | b |` rows with the header row first and **no separator row**; `- ` bullets; `> ` for a real
  trap only; `**bold**` around the word a question would ask (city, name, number, date, first);
- headline level, short lines, exact names, dates and numbers copied from the item. No `#` or `###` lines.
  Do not add facts from memory, and do not restate what the page already says.

`mcqs`: for each placed item 1-3 one-fact questions in APPSC Group 2 style (which city hosted, who won, who
was appointed, which State, which edition, what is the theme, the first / largest). Rules:
- answerable from the `md` you wrote alone; the stem names the event and the year;
- 4 distinct plausible options of the same kind (four cities, four persons ...), no "All/None of the above";
  wrong options must be clearly wrong, not other correct answers;
- `a` = index 0-3 of the correct option; spread the correct answers evenly over the four positions;
- `x` = one line giving the fact with its date;
- no two MCQs in your job asking the same fact.

## Check and report

Run `python3 tools/ca_topup.py check bf_2026-02-01_2026-02-28 <job>` from /home/user/Group-app until it prints `ok`.
Final report: one line (items placed / skipped, pages touched, MCQs).

Write only that output file; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API.
Do not commit, push or run git.

## Other States (not Andhra Pradesh)

The Andhra Pradesh sections (96, 103, 109, 115) hold Andhra Pradesh news only. Another State's "first" or
landmark law (e.g. "Haryana law: 75% private jobs for locals", "Kerala first State to ...") goes to section 67,
page "State laws and firsts - UCC, Kerala, Bihar, others" (it may be in another job: then skip it as
"other State - section 67"). Routine news of another State (Telangana included) is not Group 2 level: skip it.
