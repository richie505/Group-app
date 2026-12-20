# MCQs for notes sections that have none

Some notes sections in this APPSC Group 2 study app have no MCQs, so a student who reads them cannot practise
them. For example, Current Affairs › "International science, maths and design prizes" › Mathematics has the
Fields Medal 2026 row and no question. Write MCQs for these sections **from the notes text only**.

Each job `data/gapfill/jobs/g<k>.md` lists sections as:

    ## SECTION <b>:<row>:<sec> – Subject › Topic › Section
    <sec>:<block>[.<row>] <notes line>   〈table header, on the first row of a table〉

## What to write
- For each section, write **1 to 5 MCQs**, one per exam-worthy fact. Facts worth a question are names, dates,
  places, numbers, firsts, "who/what/which", Articles, schemes, reports and their ranks, winners, and causes and
  results. A one-line section gets 1. A rich table gets up to 5.
- **Use only facts stated in the notes lines.** Never add a fact from memory, not even in the explanation.
- APPSC Group 2 style: a clear stem, 4 options, exactly one correct. Wrong options must be plausible and of the same
  kind (other prizes, other years, other persons from the same notes or the same field). They must be clearly
  wrong; never make one that could also be true.
- Vary the position of the correct answer (a = 0, 1, 2, 3 roughly equally).
- `x`: 1–2 sentences explaining the answer from the notes.
- `line`: the reference of the notes line the question rests on (e.g. "0:1.2").
- Skip a section only if it has no testable fact (for example only a definition already obvious from its title,
  or a placeholder): write {"sec": "...", "skip": "<why>"}.

## Answer
Write `data/gapfill/out/<job>.jsonl`, one JSON object per line, covering every section of the job:

    {"sec": "6:42:7", "s": "Who won the Fields Medal in 2026 and is described as its third woman winner?",
     "o": ["Yu Deng", "Hong Wang", "Jacob Tsimerman", "John Pardon"], "a": 1,
     "x": "Hong Wang (China) is the third woman to win the Fields Medal (2026).", "line": "0:0.0"}
    {"sec": "1:37:7", "skip": "..."}
    {"done": true}

Check it with `python3 tools/gapfill.py check <job>`. It must print "ok". Write the questions yourself. A small
script that only writes the JSON lines you wrote is fine; keep it in a folder of your own.
