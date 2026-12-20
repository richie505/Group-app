# Outdated notes: review job

The owner of this APPSC Group 2 study app wants no outdated facts in the notes of any subject. Their words: "review
the all subjects notes too so that outdated ones are not at all used." The Current Affairs book was already done. You
review notes lines of History, Polity & Society, Economy, Geography and Science & Technology.

Today is 20 Dec 2026. The next exams are the Group 2 Prelims (21 Feb 2027) and Mains (May 2027).

Each job file `data/g2old/jobs/<job>.md` lists only the notes lines of one topic that could go out of date (they
mention data, a recent year, a rank, an office-holder, "latest", "current", "now" and so on), with the headings for
context. Most of them are fine. Find the ones that are **no longer true as of Dec 2026**.

## What counts as outdated

A line that presents something as current, latest or upcoming when it has since changed. For example:
- **A superseded law described as the law in force.** IPC, CrPC and the Indian Evidence Act were replaced from
  1 July 2024 by the Bharatiya Nyaya Sanhita, Bharatiya Nagarik Suraksha Sanhita and Bharatiya Sakshya Adhiniyam.
  Other examples are a repealed Act or an old rule that has been amended.
- **Old counts:** for example "28 states and 9 UTs" (8 UTs since 26 Jan 2020), or the number of districts in AP
  (26 since April 2022). Also old numbers of High Courts, Ramsar sites, tiger reserves, GI tags, World Heritage
  sites, official languages and similar.
- **An office-holder named as the present one who has been replaced.** Examples: a Chief Justice, an RBI
  Governor, a Chief Election Commissioner or a Chief Minister.
- **"Latest" data or ranks that newer editions have replaced.** Examples: an older Economic Survey, HDI or GDP
  growth figure, or a report edition given as the latest.
- **A scheme, body or plan described as running that was renamed, merged or ended.** Examples: the Planning
  Commission (now NITI Aayog), MGNREGA if renamed, and similar cases.
- **"Upcoming", "planned" or "proposed" events that have since happened.** Examples: a mission or launch, a
  census round, or a summit.

## What is NOT outdated: leave it alone

- **History and dated facts stated as history.** "In 1956 AP was formed", "The 2011 Census put AP's literacy at
  67.4%". Census 2011 is still the latest census, since the 2027 Census is not yet out. So Census-2011 figures stay
  unless a line calls something else the latest.
- **Concepts, definitions, features, causes and effects.** Also geography that does not change.
- **Anything you are not sure about.** When in doubt, leave it.

## What to do with an outdated line

- `fix`: rewrite it so it is true now. Do this when you are **certain** of the current fact (well-known, settled
  facts such as BNS replacing IPC or 8 UTs). Keep the same layout. For a table row, give the cells separated by
  " | ", the same number of cells as the original. Keep the line about as short as it was. If you are not certain
  of the current value, do not guess: use `old` instead.
- `old`: drop the line when it is outdated and a correct version is not needed, or you cannot be certain of it.
- Lines marked `[PYQ]` (an APPSC PYQ rests on them) can only be fixed, not dropped. If a [PYQ] line is outdated but
  you cannot fix it with certainty, leave it.

## Answer

Write `data/g2old/out/<job>.jsonl`, one JSON object per line, for every job in your batch, even when nothing in it
is outdated:

    {"line": "<sec>:<block>" or "<sec>:<block>.<row>", "why": "old"}
    {"line": "<sec>:<block>.<row>", "why": "fix", "text": "<corrected line, cells separated by ' | ' for a table row>"}
    {"done": true}

The last line must be `{"done": true}`. A job with nothing outdated has only that line. Check each job with
`G2CLEAN_DATA=data/g2old python3 tools/g2_clean.py check <job>`. It must print "ok".

Read every listed line yourself. Do not decide by a keyword or year script. A small script that only writes the
JSON lines you decided is fine. If you use one, give it a name of your own in a folder of your own, because other
helpers share the scratchpad.
