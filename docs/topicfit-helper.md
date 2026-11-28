# Helper brief: which Group 2 topics are really needed

Repo /home/user/Group-app. Never use the Anthropic API. Do not commit, push or run git. Write only your own output file.
Scratch scripts only in /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/tfN/ (read only –
every decision is yours).

The APPSC Group 2 app (official syllabus of 27-04-2023: Prelims – Indian History, Geography, Indian Society, Current
Affairs; Mains – Paper I: Social and Cultural History of AP + Indian Constitution; Paper II: Indian and AP Economy +
Science and Technology) has 828 topics. The student wants only what the syllabus needs, organised sensibly.

Input: data/topicfit/book<N>.json – one book: syllabus_lines (code -> official wording) and every topic: b, r, unit,
title, lines (the official lines it is filed under; "beyond the official syllabus" for code X), pages (its page titles),
mcqs, group2_pyqs (questions from APPSC Group 2 papers), all_pyqs.

For EVERY topic write one JSON line to data/topicfit/book<N>.out.jsonl:
  {"b": N, "r": <r>, "d": "keep", "why": "..."}
  {"b": N, "r": <r>, "d": "merge", "into": <r of a KEPT topic in the same book>, "why": "..."}
  {"b": N, "r": <r>, "d": "drop", "why": "..."}

Decide like an APPSC Group 2 examiner and a teacher:
- keep   – a topic that a syllabus line needs and that stands on its own (enough material, a clear sub-topic).
- merge  – a topic too thin or too finely split to stand alone (a few pages / MCQs, or a sliver of the same sub-topic
           as a neighbour): fold it into the closest kept topic of the same line/unit. Its pages and MCQs move there.
           Aim for topics a student can finish in one sitting (roughly 6–20 pages); do not build giant topics.
- drop   – content outside the Group 2 syllabus that is not needed as background for any syllabus line (e.g. world
           industrial location theory). Its MCQs that are tagged to a syllabus line will be re-filed automatically.
           Background that a syllabus line clearly needs (e.g. Pallavas / Chalukyas for AP history, Kushanas if
           the Satavahana line needs them) is "merge" into that line's topic, not "drop".
- Never merge across books; "into" must be a topic you keep.
- Group 2 PYQs are strong evidence a topic is needed.

Finish: every topic exactly once; report keep / merge / drop counts and the final topic count of the book.
