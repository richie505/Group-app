# Group 2 Current Affairs: merge the items other sections handed over

Each of the 18 Current Affairs sections was rewritten topic-wise at Group 2 exam level
(docs/cag2-helper.md - read it for the level and format). While rewriting, sections set aside items that belong
to another section. Your input `data/cag2/<job>_merge_in.md` has:

1. `# SECTION <n> | title` and its rewritten pages (`### Page title` + notes), then
2. `# HANDED OVER` - blocks `### FROM <section>: <topic>` that other sections sent here.

Write the final section to `data/cag2/<job>_final.md`:

- Keep every existing page **with exactly its title** and its content (you may fix an obvious duplicate line).
- Put each handed-over fact into the existing page where it belongs (as rows / bullets under a fitting
  `## Heading`, new heading if needed). Create a new page only when no existing page fits (title <= 60 chars).
- Do not repeat a fact the section already states; when the two versions differ, keep the more complete one,
  and if they contradict keep both with their dates.
- Drop handed-over items that do not belong to this section's subject after all, or are below exam level.
- Same format as the input (`# title`, `### page`, `## heading`, tables, `- ` bullets, `> ` traps, `**bold**`).
  No MOVE blocks in the output. Facts only from the input.

Final report: one line (pages before/after, handed-over blocks merged / dropped). Write only that file; scratch
files only under /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the
Anthropic API. Do not commit, push or run git.
