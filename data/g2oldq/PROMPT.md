# Outdated MCQs: review job

The owner of this APPSC Group 2 study app wants no outdated facts anywhere. The notes were checked already. Now
the MCQs: find questions whose **answer is no longer true as of 20 Dec 2026**, or whose stem asks about "now" or
"present" when the fact has changed since the question was set. Exams: Group 2 Prelims 21 Feb 2027, Mains May 2027.

Each job `data/g2oldq/jobs/<job>.md` lists candidate MCQs of one topic (they mention numbers, years, ranks,
office-holders, "present", "now", laws and so on), each as:
`<id> [<source>] [PAPER?] <stem> || A) .. / B) .. / C) .. / D) .. || ans <letter> || why: <explanation>`.
Most are fine. History asked as history is fine ("How many districts did AP have in 1956?").

## Outdated means
- The question asks for the current or present value, and the keyed answer was right when the question was set but
  is wrong now. Examples: "How many districts are there in AP?" with answer 26 (28 since 31 Dec 2025); "How many
  UTs?" with 9 (8 since 2020); "the present CJI/RBI Governor/CEC" naming a past holder; an IPC/CrPC section asked
  as the law in force (BNS/BNSS/BSA since 1 July 2024); a scheme or body asked as running when it was renamed or
  ended (Planning Commission → NITI Aayog 2015; MGNREGA → VB-G RAM G Act, in force 1 July 2026); "latest" report,
  rank or data that a newer edition has replaced; "upcoming" or "proposed" things that have happened.
- Census 2011 is still the latest census (2027 Census not out). Census-2011 questions are fine.
- When you are not certain the fact has changed, leave the MCQ alone.

## What to do
- `fix` (preferred when the question is still useful): reword the stem so the keyed answer is true, usually by
  fixing the time ("How many districts did AP have from April 2022 to December 2025?"), and/or add a `note` that
  gives the current fact (it is appended to the explanation). Give the new stem in `s`; you cannot change the
  options or the key. Use a note alone when the stem is already time-bound but a reader needs the update.
- `old`: delete the MCQ when it cannot be made true by rewording, or has no value once fixed.
- MCQs marked `[PAPER]` belong to a full real past paper: never delete them. Fix them (a note is usually enough),
  or leave them.

## Answer
Write `data/g2oldq/out/<job>.jsonl` for every job in your batch, one JSON object per line:

    {"mcq": "<id>", "why": "fix", "s": "<new stem>", "note": "<current fact, one sentence>"}   (s or note or both)
    {"mcq": "<id>", "why": "old"}
    {"done": true}

The last line must be `{"done": true}`. A job with nothing outdated has only that line. Check each job with
`G2CLEAN_DATA=data/g2oldq python3 tools/g2_clean.py check <job>`. It must print "ok".

Read every listed MCQ yourself. Do not decide by keyword or year scripts. A small script that only writes the JSON
lines you decided is fine. If you use one, keep it in a folder of your own, because other helpers share the
scratchpad.
