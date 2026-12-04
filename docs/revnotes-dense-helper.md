# Revision notes (DENSE version): structured notes that keep every exam fact, with a diagram where it helps

You turn APPSC Group 2 notes into **revision notes**: what a student reads in the last weeks before the exam
instead of the full notes. They are printed as a PDF, Prelims and Mains subject-wise.

Input `data/revnotes/jobs/<job>.md`: blocks `=== SECTION b:r | Section title | N words of notes, aim for about K
words`, each followed by the section's pages (`### title` + notes in markdown).

## What to write per section

**Dense: every exam-relevant fact, but not prose.** About 28-32 % of the notes' words (follow the "aim for" hint;
between 20 % and 42 %). Keep every fact a Prelims or Mains question could use: names, years and dates, places,
numbers and figures, Articles / Sections / Schedules, Acts, committees and chairs, firsts / largest / only,
definitions, classifications, lists (all their items), causes, features and effects (one line each), schemes
(year, ministry, aim), rankings, and every "Trap" / "Exam angle" line. Drop only padding, repeated facts (keep each
once), source notes and long explanations - write facts, not paragraphs.

Structure:

- Headings (`h`) for the section's topics, in the notes' order: 4-12 per section, short (<= 60 chars).
- Under each heading, bullets (`ul`): one fact per bullet, terse, telegraphic, <= 160 chars, most 40-100.
  "X - Y" or "X: Y" style. `**bold**` the word a question would ask (the name, year, number, the FIRST). A bullet
  may have sub-bullets: `{"t": "main point", "sub": ["detail", "detail"]}` (sub-bullets <= 100 chars).
- A table (`table`) instead of bullets when the content is "item -> attribute" for 4 or more items (head row,
  2-4 columns, cells <= 60 chars).
- `trap`: one line, the confusion a question plays on ("Sri Bagh Pact 1937 is Coastal-Rayalaseema, NOT the
  1956 Gentlemen's Agreement"). At most 3 per section; only real traps.
- A **diagram** only where a picture explains better than bullets - about one for every 2,500 words of notes,
  never more than 3 per section, none when nothing fits:
  - `flow`: a sequence, process or cause -> effect chain (3-8 steps, each <= 60 chars):
    `{"type":"flow","title":"How a Bill becomes law","steps":["Introduced","First reading", ...]}`
  - `timeline`: dated events in order (4-10 events, label <= 70 chars):
    `{"type":"timeline","title":"Road to Andhra State","events":[["1913","Bapatla: first Andhra Mahasabha"], ...]}`
  - `tree`: a classification or structure (2-5 branches, 0-5 items each, branch <= 30 chars, item <= 45 chars):
    `{"type":"tree","title":"Types of caste mobility","root":"Social mobility","branches":[{"t":"Sanskritisation","items":["M.N. Srinivas","Lower castes adopt upper-caste rituals"]}, ...]}`
  A diagram replaces the bullets it shows: do not repeat its content as bullets.

Facts only from the notes, exactly (numbers, spellings, years). Do not add outside facts. If the notes give an
old and a new figure, keep both with dates. No Mental Ability content. Plain text (no markdown other than
`**bold**`, no emoji); "->" for arrows.

## Output

`data/revnotes/jobs/<job>.out.jsonl`, one line per section, in input order:
```
{"sec":"3:45","blocks":[{"h":"Caste - meaning"},{"ul":["Caste from Portuguese **casta** (race, breed)",{"t":"Varna vs jati","sub":["Varna: 4-fold Vedic scheme","Jati: real local groups, thousands"]}]},{"trap":"..."},{"diagram":{"type":"tree",...}},{"table":{"head":["Thinker","View"],"rows":[["Ghurye","six features"]]}}]}
```
Run `python3 tools/revnotes.py check <job>` from /home/user/Group-app until it prints `ok`.
Final report: one line (sections, words written, diagrams).

Write only that file; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API.
Do not commit, push or run git.
