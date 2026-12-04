# Current Affairs for APPSC Group 2: rewrite a section at exam level, topic-wise

The Group 2 app's Current Affairs notes were written at Group 1 depth and repeat each topic in five time blocks
("Sep–Nov 2026 · …", "Jun–Aug 2026 · …", … "Apr–Nov 2025 · …") plus static pages. Group 2 Prelims asks 30 marks
of Current Affairs under three syllabus heads - International, National, State of Andhra Pradesh - and its
questions are one-fact headline questions (see the past questions at the end of the input): which city hosted,
who chaired, which edition, the theme, who won, who was appointed, the first / largest / only, which scheme or
portal does what, which State. It does not ask long lists of outcomes, ministerial and working-group meetings,
minor numbers, or analysis.

Input: `data/cag2/<job>_in.md` - one section: `### [k] subsection title` + notes for every subsection, then the
past questions filed under it.

## Rewrite the section

1. **Topic-wise, not month-wise.** One subsection per topic (e.g. "BRICS", "G20", "G7 and NATO", "SCO", "Quad",
   "ASEAN and East Asia", "UN and climate conferences", "India-hosted summits", "Summit → host city table").
   Merge what the time blocks say about the same topic into it; when blocks disagree or update each other,
   keep the latest state and say what changed only if the change itself is askable ("renamed", "postponed to").
   8-16 subsections for a section (up to 24 when the input is over 25,000 words); title <= 60 characters, no dates in titles unless the topic is an event.
2. **Keep (exam level):** event / body + edition number, host city and country, month and year, chair or
   presidency, theme, India's role, the 1-3 headline outcomes, new members / firsts / records, the person and
   the post, the award and the winner, the scheme and what it does, AP's angle. Static basics a question needs
   (founded, HQ, members, first summit) in one compact table per body.
3. **Drop (Group 1 depth):** ministerial, sherpa and working-group meetings; long outcome lists; minor MoUs
   and amounts; background analysis; repeated statements; items that are not International / National / AP
   current affairs at all; anything older than 2024 unless it is a static basic or is in a past question's
   line of fire. Events of 2025: one line each. 2026: fuller, but still headline level.
4. **Coverage check against the exam:** every fact a Group 2 past question in the input asks stays (in its
   updated form). Facts of the type the past questions ask stay; when unsure whether Group 2 would ask a fact,
   keep it only if it is a name, place, date, number-one / first, theme or winner.
5. **Facts only from the input.** Do not add outside facts or correct figures from memory; copy names, numbers
   and dates exactly. Mark nothing as uncertain; if two blocks contradict and you cannot tell which is later,
   keep both with their dates.
6. **Items that belong to another section.** The 18 Current Affairs sections are listed at the top of the
   input with their numbers. Content that clearly belongs to another of them (e.g. Andhra Pradesh or National
   news filed under an International section) does not stay here: put it, at headline level, at the very end
   of the output under `### MOVE <section number>: <short topic title>` (one such block per target section
   and topic). Content that fits no section's subject and is not exam-level is dropped.
7. **Format:** markdown for the app's notes: `### Subsection title`, then `## Heading` lines, tables
   (`| Fact | Key detail |` rows, header row first, no separator row) and `- ` bullets. Tables wherever the
   content is "item → attribute". `> ` starts an exam-angle / trap line (use for real traps only). Put `**…**`
   around the words a question would ask for (the city, the name, the number, the year, the first) - as the
   current notes do. Short lines. No emoji. Target: about a quarter to a third of the input's
   words; do not pad to reach it and do not cut exam-level facts to reach it.

## Output

- `data/cag2/<job>_out.md`: the rewritten section (starts with `# <section title>`).
- `data/cag2/<job>_map.json`: `{"old": {"<old subsection index k>": "<new subsection title>" or null}}` - for every
  old subsection, the new subsection (never a MOVE block) that now holds most of its exam-level content, or null
  when nothing of it was kept here.
- Final report: input words, output words, number of new subsections, and 5 examples of what was dropped.

Write only those two files. Keep scratch files in your own folder under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API. Do
not commit, push or run git.
