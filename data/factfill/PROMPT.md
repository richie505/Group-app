# Facts the MCQs test but the notes lack

In this APPSC Group 2 app every MCQ sits under a notes section, and a student who reads the section should find
the fact the MCQ tests. Many MCQs test a fact the notes do not have. For example, "From where did the Harappans
obtain jade?" (answer: Pamir) sits under Metals and Raw materials → source, but that table has no jade row.

Each job `data/factfill/jobs/f<k>.md` lists sections: the section's notes, then the MCQs whose answer a word match
could not find in the topic's notes:

    <id> || <stem> || answer: <answer> || why: <explanation>

For every MCQ decide:
- `have`: the notes already give this fact, in other words or spelling (e.g. "Canning" for "Lord Canning",
  "3rd" for "Third", a date in another format, a synonym). Nothing to add.
- `add`: the fact is missing. Write **one short notes line** that gives it, in the style of the notes: the key term
  first, then the fact, e.g. "Jade | Pamir (Central Asia)" or "Harappans obtained jade from the Pamir region".
  Up to about 200 characters. **Use only what the MCQ's stem, answer and explanation say**; never add anything
  from memory. Make it a fact, not a question. If several MCQs in a section need the same fact, add it once (the
  later ones: `have`).
- `skip`: the MCQ's answer looks doubtful or the explanation contradicts it, or it is a reasoning/statement-type
  question with no single fact to add.

Write `data/factfill/out/<job>.jsonl`, one line per MCQ (every MCQ in the job), then `{"done": true}`:

    {"id": "ye04568cfebc~2", "add": "Jade | Pamir (Central Asia)"}
    {"id": "...", "have": true}
    {"id": "...", "skip": "why"}

Check with `python3 tools/factfill.py check <job>`. It must print "ok". Decide every MCQ yourself. A small script
that only writes the lines you decided is fine; keep it in a folder of your own.
