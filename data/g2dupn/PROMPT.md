# Duplicate notes lines: pair review

The owner wants duplicate notes removed across all subjects of the APPSC Group 2 app. Each pair in
`data/g2dupn/pairs/p<k>.txt` is two notes lines in different places that read alike:

    ## <n>
    1) [PYQ?] [Subject › Topic › Section] <line>
    2) [PYQ?] [Subject › Topic › Section] <line>

Decide:
- **drop 1 or drop 2**: both lines give the same fact, so one is redundant. Drop the less complete one, or, when
  they are equally complete, the one in the less fitting place. For example, a Polity fact repeated in a History
  section goes from History. A line marked [PYQ] (an APPSC PYQ rests on it) must not be dropped; drop the other.
- **0 (keep both)**: they give different facts, even if they look alike. Examples: different years, editions,
  persons or numbers; one adds a fact the other lacks that would be lost; one is a definition and the other an
  example. Also keep both when each is needed for its own table to make sense, e.g. a row in a comparison table
  whose other rows would be left incomplete.

When in doubt, keep both.

Write `data/g2dupn/answers/p<k>.jsonl`, one line per pair, every pair in your file:

    {"pair": <n>, "drop": 1}
    {"pair": <n>, "drop": 2}
    {"pair": <n>, "drop": 0}

Read every pair yourself; do not decide by a similarity script. A small script that only writes the lines you
decided is fine. If you use one, keep it in a folder of your own.
