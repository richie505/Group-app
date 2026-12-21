# Group 2 Current Affairs top-up: find the news the app is missing (19 Dec - 20 Dec 2026)

The APPSC Group 2 app's Current Affairs notes cover events up to the day before 19 Dec 2026. This round adds 19 Dec - 20 Dec 2026.
Find, with web search, the current affairs of **19 Dec 2026 to 20 Dec 2026** that an APPSC Group 2
Prelims paper could ask, for your head (given in your job: International, National, or Andhra Pradesh).

Group 2 asks one-fact headline questions: which city hosted, which edition, who chaired, the theme, who won,
who was appointed, the first / largest / only, which scheme or portal does what, India's rank and who released
the report, which State. Not analysis, not minor meetings, not routine statements.

The app's 18 Current Affairs sections (use the number as `row`):
6 International - summits, conferences and their outcomes
12 International - treaties, agreements and developments in international organisations
18 International - bilateral visits, defence deals and geopolitical developments
24 Science and technology in news - space missions, defence tests, health
28 Environment in news - reports, indices, species, protected areas, climate
35 Reports and indices - releasing agency, India's rank, key findings
42 Awards and honours - national civilian awards, international prizes, film, literary and sports awards
48 Sports - major tournaments, winners, records and hosting rights
54 Books and authors; important days and their themes
60 Persons in news - appointments, resignations and obituaries
67 National - polity and governance: bills, acts, ordinances, landmark judgments
73 National - economy: Union Budget and Economic Survey highlights, RBI policy, GST, trade
79 National - new central schemes, missions and their features
86 National - committees, commissions and their reports
96 Andhra Pradesh - government decisions, new schemes, appointments
103 Andhra Pradesh - budget and Socio-Economic Survey highlights
109 Andhra Pradesh - projects, investments, MoUs, industrial and infrastructure
115 Andhra Pradesh - awards, GI tags, cultural events, sports and persons in news

Heads: **International** = rows 6, 12, 18 and the international items of 24-60 (space missions of other
countries, global reports and indices, Nobel/Booker/Oscars-type prizes, international sport, world leaders,
UN days). **National** = rows 67-86 and the Indian items of 24-60 (ISRO/DRDO, Indian awards, appointments,
Indian sport, national reports). **Andhra Pradesh** = rows 96-115 and any AP angle of the others.

## How

- Use the search tool many times (aim for 25+ searches): PIB, MEA, PMO, ministries, AP government and CMO,
  The Hindu, Indian Express, Times of India, Business Standard, ESPNcricinfo / Olympics, UN / WHO / World Bank
  sites, and monthly and weekly current-affairs round-ups for the period. Open pages when a search
  result is thin.
- Only what a source dated 19 Dec - 20 Dec 2026 reports as having happened in that window (or announced in it).
  Do not use your memory for the facts; every item needs a source you actually found. If you cannot confirm an
  item's key fact (name, place, date, number) from a source, leave it out. Do not guess, and do not write
  "likely" or "reported" - only confirmed facts.
- Cover your job **thoroughly**: every askable item of the period, typically **5-15 items per day** for your job
  (more on a busy day), the most askable first. Each item one event. Use two or three daily current-affairs
  round-ups / daily quizzes of each date as a checklist so nothing big is missed (PIB daily releases, AIR news,
  The Hindu, and coaching sites' daily current affairs), then take each fact from a news or official source.
  If your job is a category job (jobs.md in this folder), cover only its categories and write
  `news_<job>.jsonl`; the head is the part of the job name before `_a` / `_b`.

## Output

`data/catopup/cu_2026-12-19_2026-12-20/news_<head>.jsonl`, one item per line:
```
{"row": 48, "date": "2026-11-23", "topic": "Sports - cricket", "title": "...", "facts": ["fact line 1", "fact line 2"], "source": "https://...", "source_name": "PIB"}
```
`facts`: 1-4 short lines in notes style, with the exact names, places, dates and numbers ("**bold**" around the
askable word). Final report: number of items per row and anything important you could not confirm.

Write only that file; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/news_<head>/. Never use the Anthropic
API. Do not commit, push or run git.
