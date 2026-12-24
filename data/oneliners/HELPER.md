# Turn MCQs into one-liners: job <JOB>

`data/oneliners/jobs/<JOB>.md` lists MCQs of the APPSC Group 2 app that are not one-liners yet: statement,
match, assertion or order questions, or a long question / long options. The owner wants every MCQ practised as a
short one-liner, exactly like these two:

    Which 1829 regulation abolished Sati in Bengal?
      Dowry Prohibition Act / Bengal Sati Regulation / Special Marriage Act / Hindu Widows' Remarriage Act
    Which 1850 Act removed legal disabilities arising from caste or religious conversion?
      Protection of Civil Rights Act / Special Marriage Act / Caste Disabilities Removal Act / Protection of Human Rights Act

Rules for each one-liner:
- ONE fact, asked directly ("Which ...?", "Who ...?", "Where ...?", "In which year ...?"); the stem names the
  topic (and year, place or body when that pins the fact). Question at most 120 characters (aim for 60-100).
- 4 options of the same kind (four Acts, four persons, four years ...), each at most 45 characters (aim for
  2-5 words); wrong options plausible but clearly wrong; never "All/None of the above", never "1 and 2 only".
- `a` = index 0-3 of the right option; spread the right answers over the four positions.
- `x` = one short line with the fact (and, for a corrected wrong statement, what the truth is).
- Use only facts stated in the MCQ, its key and its explanation. Nothing from memory.

How many per MCQ:
- Statement MCQ: one one-liner per statement - a correct statement asked directly; a wrong one asked about its
  TRUE fact (from the explanation: e.g. "Panini is associated with Pushyamitra" is wrong -> "Who was the priest of
  Pushyamitra Shunga's Ashvamedha?" -> Patanjali). 2-4 one-liners.
- Match / pairs: one one-liner per correct pair (2-6).
- Assertion-Reason: one for the assertion's fact, one for the reason's fact (2).
- Chronological / arrange: 2-3 one-liners on the key dates or the first / last item.
- A long one-fact MCQ: 1 one-liner (shortened), sometimes 2 if it holds two facts.
- `keep` only if it is already a short one-fact question that merely has a long option list; say why.

The tag after the id says PYQ or app. Both get one-liners the same way (the app keeps the PYQ itself as asked
and adds your one-liners after it; an app MCQ is replaced by yours).

Output `data/oneliners/out/<JOB>.jsonl`, one line per MCQ of the job:
```
{"from": "<id>", "mcqs": [{"s": "...?", "o": ["..","..","..",".."], "a": 1, "x": "..."}, ...]}
{"from": "<id>", "keep": true, "why": "already a one-liner"}
```
Then run `python3 tools/oneliner_convert.py check <JOB>` until it prints ok.
Keep scratch files under /tmp/claude-0/oneliners_<JOB>/. Never use the Anthropic API. Do not commit, push or run git.
Final report: one line (MCQs done, one-liners written, kept).
