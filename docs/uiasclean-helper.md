# Helper brief: clean the newly added Unlock IAS PYQs

Repo /home/user/Group-app. Never use the Anthropic API. Do not commit, push or run git. Write only your own output file.
Scratch scripts only in /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/ucN/ (read / convert
only – every decision is yours, question by question).

Input: your line range of data/uiasclean_todo.jsonl – newly added previous-year questions (UPSC, NDA/CDS/CAPF, EPFO,
State PCS) flagged automatically (flags may be false alarms): id, flags, stem s, options o, key a (0-based, -1 = no key), src.

The apps are for APPSC Group 1 / Group 2 general studies. The student does NOT want Mental Ability / aptitude content.

For every line write one JSON line to your output file, one of:
  {"id": "...", "remove": true, "why": "figure" | "maths" | "reasoning" | "english" | "broken"}
     figure    – needs a map / diagram / graph / table / picture that is not in the text
     maths     – arithmetic / quantitative aptitude / mathematics problem (NOT a GS question that merely has a number,
                 e.g. a census figure or an Article number – those stay)
     reasoning – logical / analytical / verbal reasoning, puzzles, coding, series, seating, assumptions, conclusions
     english   – English language: word meaning, synonyms, grammar, comprehension passages
     broken    – text so damaged that the question cannot be understood or answered
  {"id": "...", "s": "<repaired stem>", "o": [<repaired options, same order>], "note": "..."}   (layout repair)
  {"id": "...", "ok": true, "note": "..."}   (a normal GS question; nothing wrong)

Layout repairs follow docs/layoutfix-helper.md and docs/truncfix-helper.md (read both): lead-in, one item per line with
its original label, question line on its own line, matching as "List I (title)" / items / "List II (title)" / items;
complete a cut-off option with the original wording or the shortest phrase consistent with the key; never change the
meaning, the option order or the key. Omit "s"/"o" when unchanged.

Finish: every id of your range exactly once; report counts removed (by why) / repaired / ok.
