# Revision mind maps: outline every key fact of the notes

You turn APPSC Group 2 notes into mind-map outlines. A script draws each outline as an Excalidraw mind map
(page title in the centre, branches around it, each branch's facts stacked under it) and makes PDFs for students
revising before the exam. The maps replace re-reading the notes, so **every key fact must be there**.

Input `data/mindmap/jobs/mNNN.md`: blocks `=== UNIT b:r:p | Section title | N words of notes, aim for about K
page(s)`, each followed by the section's subsections (`### title` + notes in markdown). A unit is a whole section
or one part of a big section.

Model answer: `data/mindmap/pilot/b1r1.json` (the Indus Valley section, 2,468 words -> 6 pages, 166 facts) and
its PDF `data/mindmap/pilot/Indus-Valley-Civilization-mind-maps.pdf`. Read the JSON before you start and match it.

## What to write, per unit

1. **Pages** (about one per 400 words of notes; follow the "aim for" hint): each page is one coherent topic of
   the unit, usually one or two subsections, in the notes' order. Page title: short (<= 60 chars).
2. **Branches** per page: 2-7, each a sub-topic (<= 42 chars, plain words: no symbols such as the rupee sign
   in branch titles; write "Rs").
3. **Facts** per branch: 1-9; at most 42 facts on a page. One fact = one line the student can memorise:
   terse, telegraphic, "X - Y" or "X: Y" style, <= 120 chars (most 25-60). Examples from the pilot:
   `Lothal 1954 - S. R. Rao`, `Mehrgarh c. 7000 BCE: EARLIEST farming & settled life`,
   `Aryan invasion - R. Chanda (1926), Wheeler (1947)`, `Trick: Manda-Daimabad-Alamgirpur-Sutkagendor`.
4. **Coverage**: every exam-relevant fact of the notes: names, dates, years, numbers and figures, places,
   Articles / Sections / Schedules, Acts, committees and chairs, firsts / largest / only, definitions, lists,
   rankings, schemes (launch year, ministry, aim), "Trap" and "Exam angle" lines, current-affairs specifics.
   Tables: one fact per row (or merge short rows: `Ropar - Sutlej | Rangpur - Bhadar`). Skip only padding,
   repetition and source notes. When unsure, keep the fact. Use CAPITALS sparingly for the word that is the trap
   (`NO iron`, `FIRST`, `NOT the Ganga`).
5. Take facts **only from the notes**, exactly (numbers, spellings, years). Do not add outside facts. If notes
   give an old and a new figure, keep both with dates. No Mental Ability content.

Plain text only: no markdown, no emoji. "->" for arrows.

## Output

`data/mindmap/jobs/mNNN.out.jsonl`, one line per unit, in input order:
```
{"unit":"1:1:0","pages":[{"title":"Basics, Names and Contemporaries","branches":[{"t":"Nature","facts":["Proto-historic: script undeciphered","Bronze Age; India's FIRST urbanisation"]}]}]}
```
Write it with a small Python script (json.dumps, ensure_ascii=False). Run
`python3 tools/mindmap.py check mNNN` until it prints `ok`. Write only your output file; keep scratch files in
your own folder /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/mNNN/.
