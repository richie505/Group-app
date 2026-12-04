# Group 2 Current Affairs: file each MCQ under the new pages, or mark it for removal

The Current Affairs notes were rewritten at Group 2 exam level: each section is now a small set of topic pages.
Input `data/cag2/<job>_in.md`: the section's NEW PAGES (`### PAGE k: title` + the page), then
`MCQS TO FILE`: lines `[id | PYQ or OWN] stem || options` (`*` marks the key).

For every MCQ write one line `{"id": "...", "sub": k, "keep": true|false}`:

- **OWN** (the app's own MCQ): `keep: true` only if a page states the fact that makes its key correct, i.e. a
  student who read the pages can answer it (for a statement / pair / match question: the pages decide every
  statement). `sub` = that page's number. Otherwise `keep: false, sub: -1` - the notes no longer cover it
  (Group 1 depth that was cut). Also `keep: false` when the key contradicts what the pages now say.
- **PYQ** (a real past question): always `keep: true`. `sub` = the page that holds its fact or topic; `-1`
  only when no page is even on its topic.
- Judge by the fact, not by shared words. Do not keep an OWN MCQ because it is "related" to a page.

Work through all MCQs in order; write the output with a small Python script (one JSON object per line) to
`data/cag2/<job>_out.jsonl`, then run `python3 tools/cag2.py qcheck <job>` (from /home/user/Group-app) until it
prints ok. Final report: one line (MCQs, kept, removed). Write only the output file; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API. Do
not commit, push or run git.
