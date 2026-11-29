# Helper brief: long structured explanations for Group 2 PYQs

Repo /home/user/Group-app. Never use the Anthropic API. Do not commit, push or run git. Write only your own output
file. Scratch scripts only in /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/plN/ and only to
read or convert – every word of every explanation is written by you, question by question.

Model answers (READ FIRST): data/pyqx/pilot/pilot.json – five PYQs done exactly as wanted (screenshots docs/pilot/).
Match their depth, layout and tone.

Input: data/pyqlong/jobs/<job>.json – 120 previous-year questions in the APPSC Group 2 app: id, stem s, options o,
key a (0-based; -1 = no key), src (exam), old (an earlier one-line explanation, may be empty – a hint, not gospel),
topic and syllabus line.

For every question write one JSON line to data/pyqlong/jobs/<job>.out.jsonl:
{"id": "...",
 "x":  "<1–2 sentence summary: the fact that makes the keyed answer right (used to highlight why a wrong pick is wrong)>",
 "xs": [ SOLUTION bullets, 2–6 ],
 "xa": [ ADDITIONAL INFORMATION bullets, 2–5 ],
 "solved": {"m": "<method name>", "t": ["<trick>", ...], "s": ["<step>", ..., "-> answer (<n>) <option text>"],
            "k": [["<words in the stem/options>", "<what they signal>"], ...], "f": "<one-line fact to remember>"}}
Optional: "a": <0-3> only when the input key is -1 and you are certain; "flag": "<why>" when the key looks wrong
(explain the KEYED answer anyway – never change a key); "now": <n> ONLY when the key was right when the paper was set but the fact has since changed (seats, counts, office-holders, "presently"/"at present" questions) and option n is today's answer – then explain option n as the answer (say the year it changed and what the paper's key was), and end the steps "-> answer (n) ..."; "s": "<cleaned stem>" only to remove scan junk (a block of junk – a pasted explanation fragment, a stray "296." – at the very start or end may be cut whatever its length; stray "|",
broken line breaks like "Match\nList I with\nList II", a stray "42. Ma") without changing or adding a word of the question; "o": [<all options, cleaned>] the same way, only to drop scan junk inside an option (a stray "58", "92 APPSC PYQS", a section header such as "SECTION-C ENVIRONMENT…" tacked on the end – any length when it is cut off the end) – same number of options, same order, no word changed (the final step then quotes the cleaned option).

Also optional: "misfit": "<the topic it belongs to>" when the question has nothing to do with its "topic" (e.g. an Uttarakhand-districts question filed under Andhra pre-history); "drop": "<why>" for a maths / reasoning / English-language question (a numerical sum, a series, a grammar item) or one that needs a figure/map/table that is not in the text – the app carries none. Explain both as usual.

SOLUTION (xs): statement questions – one bullet per statement: "**Statement 1 – incorrect.** <fact>"; matching – one
bullet per pair with the fact; chronology – each item with its date, then the order; assertion–reason – A, R, then the
link; one-liners – the answer's fact first, then why each strong distractor is wrong (what it really is). Last bullet:
"So … – option **(n)**." **Bold** the words the exam hinges on (names, years, Articles, places, numbers).
ADDITIONAL INFORMATION (xa): related facts an APPSC paper could ask next (the rest of the list, the same Act's other
provisions, the year before/after, the AP angle where there is one); one "⚠ Trap: ..." bullet when there is a
confusable pair.
STUCK (solved): how a candidate cracks it in the exam – anchor the surest statement/pair, strike options, read clue
words; 2–5 steps ending "-> answer (n) ..."; m = a short method name (Anchor & strike, Anchor pairs, Anchor the ends,
Judge A then R, Read the clue words, Direct recall + elimination ...).

Facts must be correct and exam-standard (check doubtful ones with `python3 tools/gapfill.py find <word> ...` from the
repo root, which searches the app's notes); for time-sensitive facts say the year. No source tags, no markdown other
than **bold**.

Check: `python3 tools/pyqlong_check.py <job>` must print ok. Finish with one line: explained, keys added, flags.
