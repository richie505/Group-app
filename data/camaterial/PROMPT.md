# Current Affairs from the owner's own material (backfill, Dec 2025 – Dec 2026)

The owner of this APPSC Group 2 app has their own current-affairs material in Google Drive: Praveen CA-360
magazines and monthly one-liners, CARE APPSC monthly, PMF LENS monthly, Rocket Current Affairs 2026, and daily
APPSC current-affairs PDFs. The app's Current Affairs notes are thin for the months before December 2026. The
owner wants the app filled **from this material first**, before any web research.

Your job lists Drive files (in `data/camaterial/jobs.json` under your job name: title, Drive id, pages). Read each
with the Google Drive `read_file_content` tool (fileId = the id). It returns the text of up to 80 pages; for a
longer file say how far you got. Do not use web search.

## What to extract

Every **askable current-affairs event** in your files dated **1 Dec 2025 or later**, the kind an APPSC Group 2
Prelims paper asks: who won (awards, prizes, sport), which edition / where / theme (summits, exercises,
conferences, days), who was appointed or died, which country / State is the first, India's rank and the report's
publisher, schemes and missions (launch date, ministry, what it does), bills / acts / judgments, budget, RBI and
economy figures, treaties and new members of organisations, elections and new leaders abroad, ISRO / DRDO /
defence, environment (species, sites, reports, COP), books and authors, GI tags, and **everything about Andhra
Pradesh** (cabinet decisions, schemes, budget, investments, MoUs, projects, awards, appointments).
The 2024 Group 2 paper asked exactly such items: Padma Shri winners, Arjuna Awards, Asian Winter Games,
International Day of Education theme, MILAN naval exercise, new BRICS members, newly elected presidents,
WHO malaria-free certification, Global Biofuel Alliance, PM Vishwakarma, India Skills Report, AP investments.

Skip: events before 1 Dec 2025; static background with no news (founding years, HQs, member lists, definitions)
unless it is part of the news item; analysis and opinion; anything you cannot read clearly (garbled OCR).
Use **only what the material says**. Never add facts from memory. Copy names, numbers and dates exactly.

## Output

`data/camaterial/out/<job>.jsonl`, one item per line, each a single event:

    {"row": 42, "head": "national", "date": "2026-01-25", "date_exact": true, "topic": "Awards - Padma",
     "title": "Padma Awards 2026 announced", "facts": ["**131** Padma awards: **5** Padma Vibhushan, ...", "..."],
     "source_name": "Praveen CA-360 Jan 2026 magazine p.12"}

- `head`: international | national | ap.
- `row`: the app's section number:
  6 International - summits, conferences and their outcomes
  12 International - treaties, agreements and developments in international organisations
  18 International - bilateral visits, defence deals and geopolitical developments
  24 Science and technology in news - space missions, defence tests, health
  28 Environment in news - reports, indices, species, protected areas, climate
  35 Reports and indices - releasing agency, India's rank, key findings
  42 Awards and honours
  48 Sports - major tournaments, winners, records and hosting rights
  54 Books and authors; important days and their themes
  60 Persons in news - appointments, resignations and obituaries
  67 National - polity and governance: bills, acts, ordinances, landmark judgments
  73 National - economy: Union Budget and Economic Survey, RBI policy, GST, trade
  79 National - new central schemes, missions and their features
  86 National - committees, commissions and their reports
  96 Andhra Pradesh - government decisions, new schemes, appointments
  103 Andhra Pradesh - budget and Socio-Economic Survey
  109 Andhra Pradesh - projects, investments, MoUs, industrial and infrastructure
  115 Andhra Pradesh - awards, GI tags, cultural events, sports and persons in news
- `date`: the event's date; if the material gives only the month, use the 15th and `"date_exact": false`.
- `facts`: 1–4 short notes-style lines with the exact askable details; **bold** the askable word with `**`.
- `source_name`: file and page.

Write every askable item you find (a monthly magazine typically has 150–300). Final report: items written, items
per head, files or pages you could not read.

Never use the Anthropic API. Do not commit, push or run git. Write only your out file; scratch only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/camat_<job>/.
