# Rocket Prep Group 2: build report

Built by `python3 tools/rocketg2_build.py` from the Rocket Prep assets, data/rocketg2/map1-5.json (page -> Group 2 leaf),
data/rocketg2/nearest.json (books 1-4: pages outside the syllabus -> nearest leaf, kept as "Beyond syllabus"),
data/rocketg2/count_done.json and the Group 2 app (syllabus, plan dates, maps, Current Affairs MCQs).

## Content

| Book | Units | Topics | Pages | MCQs |
|---|---|---|---|---|
| 1 History | P1, M1A, X | 42 | 182 | 5,636 |
| 2 Constitution & Society | P3, M1B | 41 | 143 | 5,140 |
| 3 Economy | M2A, X | 20 | 72 | 1,192 |
| 4 Geography | P2, X | 59 | 199 | 5,048 |
| 5 Science & Tech | M2B | 33 | 82 | 1,344 |
| 6 Current Affairs | P4 | 129 | 1468 | 12,128 |
| **All** | | 324 | 2146 | 30,488 |

- Rocket Prep notes: 195 topics, 678 pages (55 of them outside the Group 2 syllabus, kept under their nearest leaf with the badge "Beyond syllabus"; 10 topics wholly outside it sit in the unit "Beyond the official syllabus (kept for practice)" of their subject's book), 18,360 MCQs.
- Left out: 152 pages of book 5 (Science & Environment: general physics, chemistry and biology outside the syllabus), 31 topics left with no page, and the -5,982 MCQs filed under those pages (of Rocket Prep's 12,378).
- Current Affairs (book 6): Group 2's Current Affairs MCQs (12,128): its 116 Current Affairs topics, plus its 13 other shown Current Affairs topics (books 2 and 5; 4 hidden ones with no MCQs left out). Pages: 98 topics use Rocket's Current Affairs pages (rocketoneliner book 6: 97 line up page for page with Group 2's; the other 1 have no Group 2 MCQ), 31 use Group 2's pages (their page lists differ, so Group 2's MCQs stay on the right page).
- Every MCQ has `lf` (its page's leaf; Current Affairs: Group 2's own). MCQ ids: 22,363 distinct; 3 Group 2 Current Affairs MCQs had the id of a different Rocket Prep MCQ and were given the suffix "-g2" (nenvironment-3-2, nindian-economy-3-2, nindian-society-41-8).
- Map tab: Group 2's maps and atlas, every place relinked to this app's notes and MCQs (11,616 MCQs reachable).
- No daily Current Affairs download and no short notes (edition.json without caUpTo/caIso, revnotes.json empty).

## MCQ pattern: pre-2022 APPSC statement form

Statement-type MCQs (Rocket Prep's and the Group 2 Current Affairs non-PYQ ones; past-paper questions keep their wording)
now read "Consider the following statements:\n1. ...\n2. ...\nWhich of the statements given above is/are correct?" with code options
("1 only", "1 and 2 only", "1, 2 and 3"; two statements: "1 only", "2 only", "Both 1 and 2", "Neither 1 nor 2"). The correct code's
position is spread over A-D by a hash of the id; the other codes are in their natural order.

| | MCQs |
|---|---|
| converted: How many | 669 |
| converted: Roman statements | 1,458 |
| converted: Statement A/B | 1,277 |
| skipped: How many, more than 6 items or none correct | 24 |
| skipped: How many, no decision (unsure or not in count_done) | 6 |
| skipped: Roman statements, options not codes | 2 |

## Examples (before -> after)

### Roman statements: `nindian-history-1-60`

Before:
```
Consider the following statements:

I. The Hathigumpha inscription records southern victories.
II. Kharavela is associated with Kalinga.
III. The Hathigumpha inscription is evidence for a Nanda ruler.

Which of the statements given above are correct?
A) I, II and III
B) I and III only
C) II and III only
D) I and II only
Answer: A
```
After:
```
Consider the following statements:
1. The Hathigumpha inscription records southern victories.
2. Kharavela is associated with Kalinga.
3. The Hathigumpha inscription is evidence for a Nanda ruler.
Which of the statements given above is/are correct?
A) 1 and 2 only
B) 1 and 3 only
C) 1, 2 and 3
D) 2 and 3 only
Answer: C
```
Explanation after: 1, 2 and 3 are all correct: Kharavela ruled Kalinga, and his Hathigumpha inscription records southern victories and refers to a Nanda king.

### Roman statements: `nindian-history-30-9`

Before:
```
Consider the following statements:
I. Sohgaura is the earliest known copper plate.
II. Sohgaura Copper Plate is the earliest royal famine-related order.
III. The Satavahana inscription is the earliest religious land-grant epigraphic record.

Which of the statements given above are correct?
A) I, II and III
B) I and III only
C) I and II only
D) II and III only
Answer: A
```
After:
```
Consider the following statements:
1. Sohgaura is the earliest known copper plate.
2. Sohgaura Copper Plate is the earliest royal famine-related order.
3. The Satavahana inscription is the earliest religious land-grant epigraphic record.
Which of the statements given above is/are correct?
A) 1, 2 and 3
B) 1 and 2 only
C) 1 and 3 only
D) 2 and 3 only
Answer: A
```
Explanation after: 1, 2 and 3 are all correct: the Sohgaura plate is the earliest known copper plate and the earliest royal famine order, and a Satavahana inscription is the earliest religious land-grant record.

### Statement A/B: `nindian-history-1-29`

Before:
```
Consider the following statements:
Statement A: The Sohgaura Copper Plate is associated with food-grain preservation during famine or crisis.
Statement B: The Mahasthan Inscription is associated with famine relief.
A) Both Statement A and Statement B are true
B) Both Statement A and Statement B are false
C) Statement A is true, Statement B is false
D) Statement A is false, Statement B is true
Answer: A
```
After:
```
Consider the following statements:
1. The Sohgaura Copper Plate is associated with food-grain preservation during famine or crisis.
2. The Mahasthan Inscription is associated with famine relief.
Which of the statements given above is/are correct?
A) 1 only
B) Both 1 and 2
C) 2 only
D) Neither 1 nor 2
Answer: B
```
Explanation after: Both are true: the Mauryan-era Sohgaura copper plate orders grain to be stored for times of famine or crisis, and the Mahasthan inscription in Bengal deals with famine relief.

### Statement A/B: `nindian-history-3-74`

Before:
```
Consider the following statements:
Statement A: Shortughai is located in Afghanistan.
Statement B: Kerala-no-dhoro is located in Gujarat.
A) Both Statement A and Statement B are true
B) Both Statement A and Statement B are false
C) Statement A is true, Statement B is false
D) Statement A is false, Statement B is true
Answer: A
```
After:
```
Consider the following statements:
1. Shortughai is located in Afghanistan.
2. Kerala-no-dhoro is located in Gujarat.
Which of the statements given above is/are correct?
A) 1 only
B) 2 only
C) Both 1 and 2
D) Neither 1 nor 2
Answer: C
```
Explanation after: Both are true: Shortughai, a Harappan trade outpost for lapis lazuli, is in Afghanistan, and Kerala-no-dhoro, a salt centre, is in Gujarat.

### How many: `nindian-history-1-12`

Before:
```
How many of the following are correctly matched?
1. Ayodhya inscription — Pushyamitra Shunga
2. Nanaghat inscription — Satavahana dynasty
3. Nashik inscription — Gautamiputra Satakarni
4. Hathigumpha inscription — Kharavela
A) Only one
B) Only two
C) Only three
D) All four
Answer: D
```
After:
```
Consider the following pairs:
1. Ayodhya inscription — Pushyamitra Shunga
2. Nanaghat inscription — Satavahana dynasty
3. Nashik inscription — Gautamiputra Satakarni
4. Hathigumpha inscription — Kharavela
Which of the pairs given above is/are correctly matched?
A) 1 and 3 only
B) 1, 2 and 3 only
C) 1, 2 and 4 only
D) 1, 2, 3 and 4
Answer: D
```
Explanation after: All four are correct: Ayodhya with Pushyamitra Shunga, Nanaghat with the Satavahanas, Nashik with Gautamiputra Satakarni and Hathigumpha with Kharavela.

### How many: `nindian-history-1-22`

Before:
```
How many of the following are correctly matched?
1. Rock Edict I — Animal slaughter
2. Rock Edict II — South India and medical care
3. Rock Edict XII — Religious harmony
4. Rock Edict XIII — Kalinga and remorse
A) Only one
B) Only two
C) Only three
D) All four
Answer: D
```
After:
```
Consider the following pairs:
1. Rock Edict I — Animal slaughter
2. Rock Edict II — South India and medical care
3. Rock Edict XII — Religious harmony
4. Rock Edict XIII — Kalinga and remorse
Which of the pairs given above is/are correctly matched?
A) 1, 2, 3 and 4
B) 1 and 3 only
C) 1, 3 and 4 only
D) 2, 3 and 4 only
Answer: A
```
Explanation after: All four are correct: RE I bans animal slaughter, RE II names the southern kingdoms and provides medical care, RE XII preaches religious harmony and RE XIII records Kalinga and remorse.

## Tests

app/src/testRocketg2 (RocketG2Test): edition (name, no short notes, no Current Affairs download, the Group 2 books);
topics, pages and MCQs per book, every MCQ on a page of its topic with a valid Group 2 leaf, syllabus counts; book 5's
dropped pages absent, the 55 "Beyond syllabus" pages present; every converted statement MCQ ends with a pre-2022 closing
line and has 4 different valid codes, no "Statement A" option left; plan dates and planmcq.json current; the map's MCQs
are this app's; screenshots (Today, Notes, a subject, a book, a topic, a statement MCQ, Syllabus, MCQs tab).
    ./gradlew :app:testRocketg2DebugUnitTest :app:assembleRocketg2Release

