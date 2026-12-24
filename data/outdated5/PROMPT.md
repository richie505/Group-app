# Latest-update check: job <NN>

`data/outdated5/cands_<NN>.jsonl` holds MCQs of the APPSC Group 2 app (`id, book, row, pyq, src, s` stem, `o`
options, `a` key index (-1 = APPSC deleted it), `x` explanation, `note` the linked notes line). The owner (prelims
7 Jan 2027; today is late December 2026) wants EVERY MCQ checked for a possible latest update: any fact that can
change - who holds an office, a rank, a statistic, a count, the latest edition of a report or index, a scheme's
current name or status, the latest winner or host, a record, the current law or policy, the present AP
government's equivalent - must be the latest as of December 2026.

For EVERY line decide:

- **keep** (most lines): the fact does not change (history, a constitutional article, a definition, science,
  geography, a past event asked as that event, an Act's year), or it is already the latest, or you cannot
  confirm a newer fact from two sources. Do not search for plainly fixed facts; search where the fact can change.
- **update**: a newer fact exists. Confirm it with web search from **two independent sources**, at least one
  official (ministry, PIB, RBI, NITI, MoSPI, ECI, the body's own site, AP government, apfinance.gov.in) or a
  major newspaper. No facts from memory. Also apply the owner's theme rule: an MCQ on an old or minor scheme,
  portal or programme matters through the most recent development on the SAME theme - give that.


**How to work (required):** judge every line on its own and give it its own short `why` (e.g. "Act of 1919, fixed", "checked: still 11 classical languages (PIB, The Hindu)"). Never stamp a batch of lines with one verdict by script. Web-search every line whose fact can change - recent events, awards (Padma, Nobel, sports), GI tags, UNESCO listings, office-holders, counts, ranks, districts, schemes, laws, anything dated 2015 or later - before keeping it.

Output `data/outdated5/out_<NN>.jsonl`, one line per input line, same order:
```
{"id": "...", "action": "keep", "why": "Regulating Act 1773 - fixed history"}
{"id": "...", "action": "update", "year": "2026", "sources": ["https://...", "https://..."],
 "s": "...", "o": ["...","...","...","..."], "a": 1, "x": "...",        <- app MCQs only (pyq false)
 "latest": "...",                                                       <- PYQs only (pyq true)
 "note_old": "...", "note_new": "..."}
```
- App MCQ (`pyq` false): rewrite it to the latest fact; name the year in the stem; same number of options, all
  distinct and plausible; `a` 0-based; `x` one or two lines.
- PYQ (`pyq` true): never change its stem, options or key. Give only `latest`, one short line (do not start it
  with the word "Latest"). If the explanation already carries an "Update (Dec 2026)" or "Latest" line saying the
  same, keep.
- `note_old` / `note_new`: only when `note` states the old fact as current: the exact piece of `note` (inside ONE
  table cell, never containing " | ") and its replacement with the year.
- Do not ask an exact figure on which your sources disagree; use a rounded or descriptive answer both support.
- Known facts already settled in this app (do not contradict): VB-G RAM G replaced MGNREGA from 1 July 2026;
  EPS 2026 replaced EPS 1995; AP Budget 2026-27 presented 14 Feb 2026 by Payyavula Keshav; India's 2025 GDP rank
  is 6th (IMF); HDI 2025 is 0.700, rank 127 (HDR 2026); DAY-NRLM renamed March 2016; Red Sanders is Endangered
  (IUCN 2021); Yogeshwar Dutt's 2012 medal stayed bronze; AP's Universal Health Policy is approved (Sep 2025),
  not confirmed as rolled out; the Supreme Court's sanctioned strength is 38 including the CJI (Supreme Court
  (Number of Judges) Amendment Act, 2026, in force from 16 May 2026); the Constitution (107th Amendment) Act, 2026
  (in force 12 December 2026, with the Delimitation Act, 2026) raised the Lok Sabha ceiling to 850 (815 States + 35
  UTs) and the Assembly ceiling to 650 (minimum 60), froze inter-State seat allocation till 2051 and tied women's
  reservation to the next delimitation; the Rs 1 lakh crore Economic Stabilisation Fund came through the 2025-26
  Supplementary Demands (March 2026), not the 2026-27 Budget; the PMO moved to Seva Teerth on 13 February 2026.
  AP has 28 districts from 31 December 2025 / 1 January 2026: Markapuram (from Prakasam's Markapuram and Kanigiri
  divisions) and Polavaram (from Alluri Sitharama Raju's Rampachodavaram and Chinturu divisions) were added;
  Madanapalle was proposed but not formed.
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
- Group 2 level only; no Mental Ability content.

Keep scratch files under /tmp/claude-0/outdated5_<NN>/. Never use the Anthropic API. Do not commit, push or run git.
Final report: one line with keep / update counts, plus any update you are unsure of.
