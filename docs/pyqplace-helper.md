# PYQ placement review (Group 2)

Never use the Anthropic API. Do not commit, push or run git.

These PYQs were moved by a word-matching script to a topic, and some landed in the wrong place (e.g. a 1970s
chronology question – SLV-3, Bangladesh, Sikkim, Pokharan – put under "Indus Valley Civilization ... Chronology").
Your job file `data/pyqplace/pNN.json` lists each question: `id`, stem `s`, options `o`, key `a`, where it is now
(`now` = "book:row:sub", `now_title`), and `hint` = the topic an earlier reviewer said it belongs to.

The full list of the app's topics is `data/pyqplace/topics.tsv`: one line per subsection, "book:row:sub<TAB>Subject ›
Topic › Subsection". Search it (grep) for the right one.

For EVERY question decide where a Group 2 student would look for it, and write one line to
`data/pyqplace/pNN.out.jsonl`:

    {"id": "...", "to": "book:row:sub"}      – the best topic/subsection, exactly as written in topics.tsv
                                             (the same as `now` when it is already right)

Pick by what the question actually tests (its answer), not by a shared word. Choose the most specific subsection.
Use `{"id": "...", "to": "none"}` only when the question is plainly outside the Group 2 syllabus (nothing in the list is even close); otherwise take the nearest topic.
When done run `python3 tools/pyqplace_check.py pNN` (must print "ok") and report how many you kept, moved, and "none".
