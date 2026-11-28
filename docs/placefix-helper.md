# Helper brief: re-file MCQs that look misplaced

Repo /home/user/Group-app. Never use the Anthropic API. Do not commit, push or run git. Write only your own output file.
Scratch scripts only in /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/pfN/ (read only –
every decision is yours).

Input: your line range of data/placefix_todo.jsonl. Each line: app (group1 / group2), id, the MCQ (s, o, a, src),
kind ("misplaced" = its words match another topic's notes much better; "unplaced" = it has no subsection yet),
now (its current book/row/sub with topic and subsection titles) and candidates (the 3 topics whose notes match it
best, each with its best subsection).

For every line write one JSON line to your output file:
  {"app": "...", "id": "...", "keep": true, "why": "..."}                       – it belongs where it is
  {"app": "...", "id": "...", "to": <candidate index 0-2>, "why": "..."}        – move it there
For "unplaced": choose the best candidate ("keep" is not possible; if none fits, use the closest).

Decide by what the question actually TESTS (its answer), within the app's syllabus topics:
- A question about the Sayyid dynasty belongs under the Sayyids, not the Tughlaqs; a Union Budget figure under the
  Union Budget, not the AP Budget.
- Current-affairs questions filed under a month ("Mar–May 2026: ...") stay there unless the question is plainly a
  static fact (e.g. "In which layer does the ozone hole form?" -> Atmosphere), then move.
- When the current place is also reasonable (the topic covers it), keep it – move only clear misfits.

Finish: every line of your range exactly once; report keep / move counts.
