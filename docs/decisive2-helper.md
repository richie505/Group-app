# Deciding words: Assertion–Reason and "how many statements are correct" MCQs

Same job as docs/decisive-helper.md (read it first - the output format, the rules for the deciding words and the
check are the same), for two more kinds of MCQ. Input `data/decisive/<job>_in.md`.

- **Assertion (A) / Reason (R)** (also "Statement-I / Statement-II", labelled A and R): the truth of A and R is
  given from the key (`[TRUE]` / `[FALSE]`) - take it as given. Give each line's deciding words as usual: for FALSE
  the wrong words, for TRUE the key fact words. ("R explains A" is not marked; only each line's own truth.)
- **How many statements are correct** (`[DECIDE]`): the key gives only the count ("-> exactly N of the statements are
  TRUE"). Decide each statement's truth from the explanation (it usually says which is right and which is wrong) so
  that exactly N are TRUE, then give the deciding words. If the explanation does not let you tell which ones are true,
  or it disagrees with the count, still give your best answer and add `"flag": "<why>"`.

Output `data/decisive/<job>.out.jsonl`, one line per MCQ: `{"id": "...", "st": [["A", "T", "..."], ["R", "F", "..."]]}`
(labels as in the input). Run `python3 tools/decisive.py check <job>` from /home/user/Group-app until it prints `ok`.
Final report: one line. Write only that file; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API.
Do not commit, push or run git.
