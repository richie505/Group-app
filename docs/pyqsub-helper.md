# PYQ topic / subsection check (Group 2)

Never use the Anthropic API. Do not commit, push or run git.

Your job file `data/pyqsub/sNNN.json` is a list of topics. Each has `topic` ("book:row"), `title`, `subs`
(the topic's subsections: "book:row:sub" -> title) and `questions`: previous-year questions now filed under that
topic, each with `id`, stem `s`, keyed answer `key` and `now` = the subsection it is filed under.

Many are in the wrong place: in the wrong subsection of the right topic, or in a different topic altogether (e.g. a
Rig Veda question filed under "Indus Valley Civilization › Climate and the 4.2 ka Event").

For EVERY question write one line to `data/pyqsub/sNNN.out.jsonl`:

    {"id": "...", "to": "book:row:sub"}

- Already right -> `to` = `now`.
- Right topic, wrong subsection -> the topic's subsection that fits what the question tests (from `subs`).
- Wrong topic -> find the right topic and subsection in `data/pyqplace/topics.tsv` (one line per subsection,
  "book:row:sub<TAB>Subject › Topic › Subsection"; grep it) and use that code exactly.

Judge by what the question actually tests (its answer), not a shared word. Pick the most specific subsection; if
nothing fits exactly, take the nearest. Never drop a question: there is no "none".

You may write a small script to produce the file, but every placement must be your own judgement of the question.
When done run `python3 tools/pyqplace_check.py --dir data/pyqsub sNNN` (must print "ok"). Report in ONE short line:
how many kept, moved within the topic, moved to another topic.
