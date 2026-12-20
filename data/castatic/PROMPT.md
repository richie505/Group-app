# Current Affairs clean-up: static and outdated lines

The owner of this APPSC Group 2 study app wants the **Current Affairs** part to hold current affairs only, and nothing
static or old. Their words: "check the notes also for static ones in current affairs and also remove outdated ones…
for current affairs what is needed keep that only, because if you see the PYQs you get it." APPSC Group 2 current
affairs questions ask about **recent events**: who won, who was appointed, where a summit was held and when, which
scheme was launched, which report ranked India where, what a new law does. They do not ask textbook background.

Today is 20 Dec 2026. The next exam is the Group 2 Prelims on 21 Feb 2027. **The window is 1 Dec 2025 to today.**

You review one topic of the Current Affairs book (a job file `data/castatic/jobs/<job>.md`). Mark what goes:

- `static`: background that is not news. Examples: a body's founding year, HQ, full form, member list, structure,
  objectives, or "Basics" tables. Also history of a grouping, a standing list of past hosts or past winners, a
  general explanation of a concept, or textbook facts of a law, scheme or index that are not about a recent change.
  Keep one short line of context only when the line itself names the recent event, e.g. "18th BRICS Summit, New
  Delhi, 12–13 Sep 2026" stays. A row "BRICS founded 2009; members …" goes.
- `old`: an event, edition, report, award, appointment or data release dated before 1 Dec 2025, with no later
  update in the same line. A line that mixes an old and a new edition (e.g. a "2025 | 2026 | next" row) stays when
  any part of it is in the window.

MCQs (listed under "MCQs to review"): mark `static` when the question tests only background, not a recent event, and
`old` when it is about an event before 1 Dec 2025. Keep an MCQ when it is about an event in the window, even if it
also uses some background in its options.

Do not mark:
- Lines marked `[PYQ]` (the checker refuses them). Headings go by themselves when everything under them goes.
- Anything in the window just because it seems minor. This pass is only about static and old.
- Andhra Pradesh lines that report the current year's state budget, Socio-Economic Survey, schemes, MoUs or
  appointments. These are current.

## Answer

Write `data/castatic/out/<job>.jsonl`, one JSON object per line:

    {"line": "<sec>:<block>" or "<sec>:<block>.<row>", "why": "static|old"}
    {"mcq": "<id>", "why": "static|old"}
    {"done": true}

The last line must be `{"done": true}`. List only what goes. Check with
`G2CLEAN_DATA=data/castatic python3 tools/g2_clean.py check <job>`. It must print "ok".

Read every line yourself. Do not write a script that decides by keywords or by years: a year in a line does not say
whether the line is background. A small script that only writes the JSON lines you decided is fine.
