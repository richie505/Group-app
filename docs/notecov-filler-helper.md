# Make "Neither / None of the above" a real answer

APPSC keys "Neither 1 nor 2" / "None of the above" in a fair share of questions. In the new notes MCQs it
is almost never the key, which gives it away. Each line of `data/notecov/filler/fN.jsonl` is one Group 2 MCQ:
`{"id","s" (stem),"o" (4 options),"a" (0-based key),"x" (explanation),"task",...}`.

**task "both_false"** — a two-statement set ("1. … 2. …"; options 1 only / 2 only / Both / Neither).
Rewrite the stem so that **both statements are false**, keeping the same topic, the same lead-in
("Consider the following statements… Which of the above is/are correct?") and statements numbered `1.` and
`2.` on their own lines. Make each statement a realistic exam trap that changes one fact (a year, number,
name, place, "first", Article, ministry) so it is clearly false by fact — never vague, never a matter of
opinion. Base the change on the correct fact in the explanation `x`. Then write a new explanation `x`:
the answer is "Neither 1 nor 2", and say for each statement what the correct fact is.
Output `{"id","s","x"}` (the tool sets the options and the key).

**task "replace"** — the options at `replace` are a filler "None of the above" / "Neither …" that is never the
answer. Write one plausible **wrong** option at each `replace` index, the same kind as the other options,
clearly wrong by fact, not a duplicate. Change nothing else. Output `{"id","o":[4 options]}`.

Output `data/notecov/filler/fN.out.jsonl`, one line per input line, same order. Run
`python3 tools/notecov_filler.py check fN` until it prints `ok`. Work only on your own file; keep scratch files
in your own folder under /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/fN/.
