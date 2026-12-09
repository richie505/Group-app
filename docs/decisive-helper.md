# The deciding words of statement MCQs (for the app's Auto-mark)

The APPSC Group 2 app's Auto-mark underlines, in every statement of an MCQ, the words that decide it: green for the words
that make a TRUE statement right, red for the words that make a FALSE statement wrong. You find those words.

Input `data/decisive/<job>_in.md`: for each MCQ (`## <id>`) its statements with their truth from the answer key
(`[TRUE]` / `[FALSE]` - take it as given), the key, and the explanation.

## For each statement

- **FALSE**: the exact words that are wrong - the swapped name, place, authority or body; the wrong number, year or
  century; the extreme or superlative ("only", "all", "first", "largest") that over-states it; the wrong pair partner;
  the reversed relation ("increased" for "decreased", "before" for "after"). Use the explanation to see what is wrong.
  E.g. "The Chinese pilgrim Fa-Hien attended the fourth Great Buddhist Council held by Kanishka." -> "attended the
  fourth Great Buddhist Council"; "... found him to be antagonistic to Buddhism" -> "antagonistic to Buddhism";
  "Svapnavasavadatta – Bāna" -> "Bāna".
- **TRUE**: the key fact words a question would change to make it false - the name, number, date, place or relation
  that the explanation confirms. E.g. "Prayag Prashasti by Harisena – 4th century CE" -> "Harisena – 4th century".
- 1-6 words, never the whole statement, never the label ("1.", "ii."), copied **exactly** as they are in the statement
  (same spelling, case and punctuation, so the app can find them). Two separate pieces may be joined with " ... ".
- If the explanation clearly says the opposite of the given truth, still give the truth as given and add
  `"flag": "<one line: what the explanation says>"` to that MCQ.

## Output

`data/decisive/<job>.out.jsonl`, one line per MCQ, every id of the input:
```
{"id": "y41645360c56", "st": [["1", "T", "Harisena – 4th century"], ["2", "F", "6th century"]]}
```
Labels as in the input ("1", "II", "A"). Run `python3 tools/decisive.py check <job>` from /home/user/Group-app until it
prints `ok`. Final report: one line.

Write only that file; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API.
Do not commit, push or run git.
