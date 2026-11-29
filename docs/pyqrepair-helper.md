# PYQ repair helper (Group 2, 4.06)

Never use the Anthropic API. Do not commit, push or run git.

Your job file `data/pyqrepair/rNN.json` is a list of items. Each item is either
- `{"id", "notes": [...], "q": {s, o, a, src, x, xs, xa, solved}}` – one question with the problems noted against it
  (`[flag]` = a helper doubted the key; `[optjunk]` = scan junk / misprint; `[notesfix]` = a fact to verify;
  `[outdated]` = the fact has changed), or
- `{"job", "notes": [...], "questions": [...]}` – notes about a whole earlier job; find the question(s) each note is about.

`a` is the 0-based index of the keyed option; `-1` = no key. `x` summary, `xs` solution bullets, `xa` additional
bullets and `solved` (the worked method) follow the layout in `docs/pyqlong-helper.md` – read it for the style.

Check facts against the app's notes first: `python3 tools/gapfill.py find "<words>"`. Use your own knowledge only where
you are sure. Dated facts carry their year; today is late 2026.

## What to do with each question

Write ONE output line per question you change (none for a question you leave alone) to `data/pyqrepair/rNN.out.jsonl`:

    {"id": "...", "fix": "key" | "text" | "fact" | "remove", "why": "<one line>", ...fields...}

- **key** – the printed key is CLEARLY and verifiably wrong (a plain fact: a wrong author, place, year, member,
  article; a statement set where the facts give another option without doubt). Give `"a": <new index>` and rewrite
  `x`, `xs`, `xa` and `solved` in full so they explain the NEW key (the last solved step "-> answer (n) <option text>"
  quotes the new option). Say in one `xa` bullet what the paper's printed key was. Do NOT change a key that is only
  arguable, a matter of wording, a textbook-vs-strict reading, or where sources disagree – leave those alone.
- **text** – scan junk or a misprint in the stem/options (a garbled word, a cut-off option, a wrong year printed, a
  lost list column you can restore with certainty). Give `"s"` (whole stem) and/or `"o"` (all options, same count),
  and the explanation fields too if their wording quotes the old text.
- **fact** – the explanation states a fact that is wrong or out of date (keep the key). Give the corrected `x` / `xs` /
  `xa` / `solved` (only the fields you change, each in full).
- **remove** – the question cannot be repaired (no option correct and the key cannot be restored, two options equally
  right with no key, a missing figure or list that cannot be recovered).

Keep every other field as it is. Prefer leaving a question alone to guessing. When done, run
`python3 tools/pyqrepair_check.py rNN` (it must print "ok") and report: changed keys (id: old -> new, reason),
text fixes, fact fixes, removals, and how many flagged keys you left as arguable.
