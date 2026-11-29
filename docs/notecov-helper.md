# Notes → MCQ coverage check (Group 2)

Never use the Anthropic API. Do not commit, push or run git.

Your job file `data/notecov/cNNN.md` lists subsections of the app's notes. Each starts with
`=== SUB b:r:k | Topic > Subsection`, then `NOTES:` (the subsection's notes) and `MCQS ON THIS SUBSECTION:`
(the MCQs already filed there: `[Q]` = the app's own MCQ, `[PYQ]` = previous-year question; `stem -> answer`).

For EVERY subsection:

1. List the **very important facts** of its notes – what a Group 2 exam asks: Articles, Acts and years,
   provisions, firsts, persons and their works, places, committees and chairs, headline numbers, definitions,
   schemes and their features, ⚠ Trap / Exam angle lines, table rows that pair a thing with its key detail.
   Not trivia. Short notes have fewer (2–4); long ones more (up to ~12).
2. A fact is **covered** when an MCQ already on the subsection (Q or PYQ) tests it, from any angle.
3. If the notes and an existing MCQ disagree on a fact, do NOT write a new MCQ for it; add it to `"conflict":["short description"]` on that subsection's line instead.
4. For each uncovered very important fact, write **one new MCQ** (at most 8 per subsection):
   - Its answer must be stated in this subsection's notes. Do not use outside facts; do not contradict the notes.
   - Group 2 paper style: mostly direct one-liners; some "Consider the following statements … Which is/are
     correct?" (options like "1 only / 2 only / Both 1 and 2 / Neither 1 nor 2") or matching where the notes
     suit it. Exactly 4 options, all distinct, same kind (all persons, all years …), one clearly correct.
   - Do not repeat an MCQ already there or another new one. No Mental Ability (maths, reasoning, English).
   - `a` = index 0–3 of the correct option; vary its position.
   - `x` = 1–2 sentences explaining the answer; `xa` = optional list of 1–2 short extra bullets from the notes
     (bold key words with **…**).

Write one line per subsection, in input order, to `data/notecov/cNNN.out.jsonl` (also when nothing is new):

    {"sub":"1:2:0","facts":7,"covered":5,"new":[{"s":"…?","o":["…","…","…","…"],"a":2,"x":"…","xa":["…"]}]}

Keep any scratch files in your own folder /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/cNNN/ (never touch other files there). Write it with a small script if you like, but every judgement and every MCQ must be your own.
When done run `python3 tools/notecov.py check cNNN` (must print "ok"). Final report: ONE short line –
subsections, facts, covered, new MCQs.
