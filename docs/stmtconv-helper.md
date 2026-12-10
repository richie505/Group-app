# Helper brief: one-liners → statement and Assertion–Reason MCQs (APPSC Group 2)

Never use the Anthropic API. Do not commit, push or run git. Work only in `/home/user/Group-app`.

Your job file: `data/stmtconv/<job>.in.jsonl` (one JSON group per line). Write `data/stmtconv/<job>.out.jsonl`:
exactly one JSON line per input group, same `"g"`, in the same order. Write the file with Python
(`json.dumps(obj, ensure_ascii=False)` per line), not by hand-escaping.

Each input group has `n` facts (2 or 3) from ONE notes page: each fact is a one-line MCQ `q`, its right answer `a`
and its explanation `x`. Turn the group into ONE exam-style MCQ that tests every fact. Use only what the facts
and their explanations say: never add a new fact, never change a true fact.

## n = 3 → three-statement MCQ (`"kind": "st"`)

Stem, exactly this shape (each statement on its own line, numbered `1.` `2.` `3.`):

```
Consider the following statements about <short subject>:
1. <statement>
2. <statement>
3. <statement>
Which of the statements given above is/are correct?
```

- Each statement is one clear declarative sentence made from one fact (the question + its answer).
- Make some statements FALSE with an APPSC trap, using a wrong option or a detail from the same facts:
  a swapped name/place/number/date, a wrong superlative (first/largest/only), an extreme word (always/never/
  all), a wrong cause. A false statement must be plainly false by the given fact — no doubtful ones.
- Mix the answers across your job: all three correct about 20%, two correct about 45%, one correct about 30%,
  none correct at most 5%. About 1 in 6 questions may instead end "Which of the statements given above is/are
  NOT correct?" (then the answer lists the false ones).
- Options: four different combinations, one of them right, e.g. `"1 and 2 only"`, `"2 and 3 only"`,
  `"1 and 3 only"`, `"1, 2 and 3"`, `"1 only"`, `"3 only"`. Use `"None"` only when no statement is the answer.

## n = 2 → Assertion–Reason (`"kind": "ar"`) or a two-statement MCQ (`"kind": "st"`)

Choose A–R when the two facts are about the same subject so a reason makes sense (aim for about half the
pairs); otherwise a two-statement MCQ.

A–R stem:
```
Consider the following:
Assertion (A): <statement>
Reason (R): <statement>
Choose the correct answer:
```
Options EXACTLY these four, in this order:
1. `Both (A) and (R) are true, and (R) is the correct explanation of (A)`
2. `Both (A) and (R) are true, but (R) is not the correct explanation of (A)`
3. `(A) is true, but (R) is false`
4. `(A) is false, but (R) is true`

Answer 0 only when R really is the cause/explanation of A. A and R both false is not allowed. Vary: some
answers 1 (index 1), some with a false A or R (index 2 or 3).

Two-statement stem: as for three, with `1.` and `2.`; options `"1 only"`, `"2 only"`, `"Both 1 and 2"`,
`"Neither 1 nor 2"`.

## Every output line

```json
{"g": "<same g>", "kind": "st" | "ar", "s": "<stem>", "o": ["…", "…", "…", "…"], "a": <0-3>,
 "x": "<explanation>", "st": [["1", "T", "<deciding phrase>"], ["2", "F", "<deciding phrase>"], …]}
```

- `a`: the index of the right option.
- `x`: 2–5 short sentences: for each statement (or A and R) say whether it is correct and why; for a false
  one give the right fact. Plain English, no markdown.
- `st`: one entry per statement (`"1"`, `"2"`, `"3"`, or `"A"`, `"R"`): `"T"` true / `"F"` false, and the
  deciding phrase — the few words that make it true or false (the swapped name, the number, the extreme word),
  copied EXACTLY from the stem (it must appear in the stem as written).
- Group 2 exam level, Indian English, no Mental Ability content.

## Finish

Run `python3 tools/stmt_convert.py check <job>` and fix every problem it lists until it prints `- ok`.
Then reply with one line: the job, groups written, and the check result.
