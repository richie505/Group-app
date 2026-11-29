# PYQ triage helper (UPSC / other-state PYQs filed in the APPSC Group 2 app)

Never use the Anthropic API. Do not commit, push or run git. Write only your output files.

Each input job (data/pyqlong/jobs/otNNN.json) is a list of questions: id, s (stem), o (options), a (key), src (exam),
topic (the app topic it is filed under), line (the syllabus line). Many were filed badly. Decide for EVERY question one
verdict and write data/pyqlong/triage/otNNN.jsonl, one line per question, same order:

{"id": "...", "v": "keep" | "move" | "out" | "drop", "to": "<Subject: Unit – a few words>", "why": "<6-15 words>"}

- keep – it fits its topic, or a neighbouring topic of the same unit (that is close enough; do not move it).
- move – it is Group 2 syllabus matter but belongs to another subject/unit. "to" = the subject and unit from the list
  below plus a few words naming the topic (e.g. "Indian Constitution: Union-State powers – Finance Commission").
- out – outside the APPSC Group 2 syllabus: another State's local facts (its districts, local fairs, local
  officials, local schemes, state-only rankings – AP and Telangana facts are IN), accountancy, commerce, law
  sections, computer-operation skills, pure chemistry/physics/biology textbook items unrelated to the S&T units,
  sports/film trivia older than ~2 years. National and international current affairs of the last ~2 years are IN.
- drop – a maths, reasoning or English-language item (sums, series, coding–decoding, grammar), or one that needs
  a figure / map / table that is not in the text, or one so garbled it cannot be read.
"to" only for move; "why" for every verdict except keep. Be quick and decisive: one look per question.

The Group 2 syllabus (subject: units):
- Indian History: Ancient History; Medieval History; Modern History
- Geography: General and Physical Geography; Economic Geography of India and AP; Human Geography of India and AP
- Indian Society: Structure of Indian Society; Social Issues; Welfare Mechanism
- Current Affairs: Major Current Events and Issues
- Social and Cultural History of Andhra Pradesh: Pre-historic cultures to the Andhra Cholas; Andhradesa, 11th to 16th centuries A.D.; Europeans, Company rule and the Nationalist Movement in Andhra (1885-1947); Andhra Movement and the formation of Andhra State, 1953; Formation of Andhra Pradesh and events 1956-2014
- Indian Constitution: Nature and salient features of the Constitution; Structure and functions of the Indian Government; Union-State powers and constitutional bodies; Centre-State relations, parties and elections; Centralisation vs decentralisation
- Indian and AP Economy: Structure of Indian Economy, Economic Planning and Policy; Money, Banking, Public Finance and Foreign Trade; Agricultural Sector, Industrial Sector and Services in Indian Economy; Structure of Andhra Pradesh Economy and Public Finance; Agriculture and Allied Sector, Industrial Sector and Services Sector of Andhra Pradesh
- Science and Technology: Technology Missions, Policies and Applications; Energy Management; Ecosystem and Biodiversity; Waste Management and Pollution Control; Environment and Health

Finish with one line: counts of keep / move / out / drop.
