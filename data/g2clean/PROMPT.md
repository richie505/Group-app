# Group 2 clean-up: review job

The owner of this APPSC Group 2 study app finds it too heavy: too many notes and MCQs for the limited Group 2
syllabus. Your job: for one topic, mark the MCQs and the notes lines that go beyond what APPSC Group 2 asks, so they
can be deleted. Be firm: a lean app the student can finish beats a complete one. But never cut what the syllabus
names directly or what APPSC Group 2 papers actually ask.

## The exam (latest pattern, 2023 syllabus; Screening Feb 2024, Mains 2025)

- Screening test, 150 MCQs: Indian History, Geography (India and AP), Indian Society, Current Affairs (international,
  national, AP), Mental Ability – 30 marks each.
- Mains, 2 papers of 150 MCQs: Paper I – Social and Cultural History of Andhra Pradesh (75) and General Overview of
  the Indian Constitution (75); Paper II – Indian and AP Economy (75) and Science and Technology (75).
- Level: the APPSC Group 2 PYQs listed in each job. They ask standard, well-known facts: key dates, persons, places,
  terms, Articles, Acts, schemes, institutions, causes and results. They do not ask research-level detail.

## What to mark

MCQs (only those listed under "MCQs to review"; APPSC's own PYQs are kept and not listed):
- `state` – about another state's own matters with no national or AP angle (a Gujarat district, a Tamil Nadu scheme,
  Kerala's local history, a Nagaland official), as asked by that state's PSC.
- `deep` – deeper or more obscure than Group 2 asks: minor names, exact figures nobody memorises, specialist
  jargon, rare exceptions, questions only a subject expert would answer.
- `offsyl` – not about any syllabus point this topic serves (general aptitude, pedagogy, psychology, unrelated science
  trivia, another subject's facts).
- `repeat` – tests the same fact as another MCQ in this job; keep the better one (a PYQ over an app MCQ, the clearer
  wording), mark the rest.
- `stale` – the answer is no longer true and the question cannot be read as "at the time" (old figures, a post holder
  who changed, a scheme replaced) – mark it.
- `old` – Current Affairs only (book 6, topics "6-…"): news dated before 1 December 2025. Static background that still
  holds (what an institution is, who founded it, a standing rule) is not "old".

Notes lines (only in the job that shows the notes):
- `deep`, `offsyl`, `state`, `repeat` as above; `old` for Current Affairs news before 1 December 2025.
- Never mark a heading (marked "(heading)") or a line marked [PYQ]; a heading left with nothing under it goes by
  itself. A table row is one line ("3:2.4"); you may mark single rows.
- Keep a line an MCQ you keep rests on (the "lines" after an MCQ name them) – or mark that MCQ too.

Keep, whatever their depth: anything the syllabus points of the topic name; the standard facts every Group 2
aspirant is expected to know; AP-specific facts (AP is central to Group 2); Indian Constitution Articles, Parts,
Schedules and amendments that are commonly asked.

## How to answer

Read the job file `data/g2clean/jobs/<job>.md`. Write `data/g2clean/out/<job>.jsonl`, one JSON object per line:

    {"mcq": "y3fa0c1d2e4b", "why": "deep"}
    {"line": "4:7.2", "why": "deep"}
    {"done": true}

The last line must be `{"done": true}` (also when you mark nothing). Then run
`python3 tools/g2_clean.py check <job>` in /home/user/Group-app and fix the file until it prints "ok".
Mark only what should go; anything not listed stays. Never edit any other file, never run git, never use the
Anthropic API.
