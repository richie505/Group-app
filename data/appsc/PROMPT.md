# APPSC Complete MCQ passes: job <JOB>

Input: `data/appsc/jobs/<JOB>.jsonl`, one MCQ a line (`id, oneliner, pyq, src, s` stem, `o` options, `a` key index
(-1 = deleted by the commission), `x` explanation, `xs` option notes, `note` the linked notes line). The owner sits
APPSC exams in early 2027; today is late December 2026. Do both passes for this job. No Mental Ability content.

## Pass 1: one-liners, only for lines with "oneliner": true

Read `data/oneliners/HELPER.md` for the rules and examples (one fact each; question <= 120 characters; 4 options of
the same kind, each <= 45 characters; spread the right answers; `x` one short line; 2-4 per statement MCQ, one per
correct pair for match; 1-8 per MCQ; use only facts in the MCQ, its key and explanation). Never "statement",
"match", "arrange", "chronological" or "correctly matched" in a one-liner. Lines with "oneliner": false get nothing.
Where the key is -1 or looks wrong against the explanation, use only facts you are sure the explanation states, or
`keep` with the reason.
Output `data/appsc/oneliners/out/<JOB>.jsonl`:
```
{"from": "<id>", "mcqs": [{"s": "...?", "o": ["..","..","..",".."], "a": 1, "x": "..."}]}
{"from": "<id>", "keep": true, "why": "..."}
```

## Pass 2: latest facts, every line

Any fact that can change (office-holder, rank, statistic, count, latest edition of a report or index, scheme's name or
status, latest winner or host, record, current law or policy, AP government's equivalent) must be the latest as of
December 2026. For EVERY line decide:
- keep (most lines): the fact does not change (history, a constitutional article, a definition, science, geography,
  a past event asked as that event, an Act's year), or it is already the latest, or two sources do not confirm a
  newer fact. Do not search for plainly fixed facts.
- update: a newer fact exists, confirmed by web search from TWO INDEPENDENT sources on different sites, at least one
  official (ministry, PIB, RBI, MoSPI, ECI, the body's own site, AP government) or a major newspaper. No facts from
  memory. An MCQ on an old or minor scheme or programme matters through the latest development on the SAME theme.
Judge every line on its own with its own short `why`; never stamp a batch with one verdict by script.
Output `data/appsc/latest/out/<JOB>.jsonl`, one line per input line, same order:
```
{"id": "...", "action": "keep", "why": "Regulating Act 1773 - fixed history"}
{"id": "...", "action": "update", "year": "2026", "sources": ["https://...", "https://..."],
 "s": "...", "o": ["..","..","..",".."], "a": 1, "x": "...",     <- app MCQs only (pyq false)
 "latest": "...",                                                <- PYQs only (pyq true)
 "note_old": "...", "note_new": "..."}                           <- only if `note` states the old fact as current
```
- App MCQ: rewrite to the latest fact, year in the stem, same number of options, all distinct; `x` one or two lines.
- PYQ: never change stem, options or key. Only `latest`: one short line (not starting with the word "Latest"). If the
  explanation already says the same, keep.
- `note_old`/`note_new`: the exact piece of `note` inside ONE table cell (never containing " | ") and its replacement.
- No exact figure on which sources disagree.
- If you update an MCQ that also has one-liners, make those one-liners say the latest fact (name the year).
- Known facts already settled in this app (do not contradict): VB-G RAM G replaced MGNREGA from 1 July 2026;
  EPS 2026 replaced EPS 1995; AP Budget 2026-27 presented 14 Feb 2026 by Payyavula Keshav; India's 2025 GDP rank
  is 6th (IMF); HDI 2025 is 0.700, rank 127 (HDR 2026); DAY-NRLM renamed March 2016; Red Sanders is Endangered
  (IUCN 2021); Yogeshwar Dutt's 2012 medal stayed bronze; AP's Universal Health Policy is approved (Sep 2025),
  not confirmed as rolled out; the Supreme Court's sanctioned strength is 38 including the CJI (Supreme Court
  (Number of Judges) Amendment Act, 2026, in force from 16 May 2026); the Constitution (107th Amendment) Act, 2026
  (in force 12 December 2026, with the Delimitation Act, 2026) raised the Lok Sabha ceiling to 850 (815 States + 35
  UTs) and the Assembly ceiling to 650 (minimum 60), froze inter-State seat allocation till 2051 and tied women's
  reservation to the next delimitation; its new Art. 54 Explanation makes Jammu and Kashmir's elected MLAs
  electors of the President, alongside those of Delhi and Puducherry; the Rs 1 lakh crore Economic Stabilisation Fund came through the 2025-26
  Supplementary Demands (March 2026), not the 2026-27 Budget; the PMO moved to Seva Teerth on 13 February 2026.
  AP has 28 districts from 31 December 2025 / 1 January 2026: Markapuram (from Prakasam's Markapuram and Kanigiri
  divisions) and Polavaram (from Alluri Sitharama Raju's Rampachodavaram and Chinturu divisions) were added;
  Madanapalle was proposed but not formed.
  NVS-03 (GSLV-F18, launched 30 October 2026) went into service on 3 December 2026.
  The first crewed Gaganyaan flight is now targeted for 2028 (Lok Sabha reply, 23 December 2026); uncrewed G1 for Q1 2027.
  The 1996 India-Bangladesh Ganga Water Treaty lapsed on 12 December 2026 without renewal.
  Guterres's term ends 31 December 2026; Catherine Pollard is UN caretaker Secretary-General for 1 January to 28
  February 2027 (appointed 23 December 2026).
  The 106th Amendment (women's reservation) is in force from 16 April 2026. AP's revised estimates of 10 December
  2026 use the 2022-23 base: 2025-26 per capita income Rs 2,70,508; GVA shares services 39.06%, agriculture
  34.10%, industry 26.83% (older-base figures such as Rs 2,94,507 / services ~43% are superseded).
  Kerala is officially "Keralam" from 25 August 2026 (Kerala (Alteration of Name) Act, 2026); do not rewrite a
  question just for the name unless it asks about the State's name or renaming.
  RBI repo rate is 6.00% (MPC, 4 December 2026: +50 bps). Agriculture Census 2021-22 figures released in December
  2026 are a draft - do not use them.
  DRDO Chairman is Dr Jagannath Nayak from 2 December 2026; the post is now separate from Secretary, DDR&D
  (Defence Secretary Rajesh Kumar Singh holds additional charge).
  The India-EU FTA was concluded on 27 January 2026 and signed in Brussels on 16 December 2026 (not yet in force).
  IOA President is Gagan Narang (elected 5 December 2026, succeeding P.T. Usha); Hockey India President is R.P. Singh
  (elected 5 December 2026, succeeding Dilip Tirkey).
  AIFF President is Praful Patel (elected unopposed 20 December 2026, Kalyan Chaubey now a vice-president).

## Finish

Run `python3 tools/appsc_passes.py check <JOB>` until both parts are ok. Other helpers run beside you: never put a
file directly in /tmp/claude-0/ (names collide); keep scratch files only under
/tmp/claude-0/appsc_<JOB>/. Never use the Anthropic API. Do not commit, push or run git. Do not edit other files.
Final report: one line: MCQs, one-liners written, updates made, ids you are unsure of.
