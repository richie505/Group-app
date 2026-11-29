# Replace filler "None of the above" / "Neither" options

Each line of `data/notecov/filler/fN.jsonl` is a Group 2 MCQ:
`{"id","s" (stem),"o" (4 options),"a" (0-based key),"x" (explanation),"replace":[indexes]}`.

The options at `replace` are a filler "None of the above" / "Neither …" that is never the answer, which
gives the answer away. For each MCQ write one plausible **wrong** option at each `replace` index:

- the same kind as the other options (a year beside years, a person beside people, a State beside States,
  a statement combination like "1 and 3 only" beside combinations);
- clearly wrong by the explanation and by fact; never a second correct answer; not a duplicate;
- short, Group 2 style, no "All/None of the above".

Do not change any other option, the stem, or the key.

Output `data/notecov/filler/fN.out.jsonl`, one line per input line, same order:
`{"id":"nc…","o":["…","…","…","…"]}`

Run `python3 tools/notecov_filler.py check fN` until it prints `ok`. Work only on your own file; keep any
scratch files in your own folder under /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/fN/.
