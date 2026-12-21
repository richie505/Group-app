# Match MCQs -> one-liners

The owner of this APPSC Group 2 study app wants every "match the following" MCQ replaced by simple one-fact MCQs,
one per correct pair, like the Rocket One-liners app. Your job file `data/matchsplit2/jobs/<job>.md` lists match
MCQs with their options, official key and explanation.

For each one:
1. Work out the correct pairs. For a "List-I / List-II" question the key option gives them (e.g. "a-iii, b-i ...").
   For "consider the following pairs - how many are correctly matched", use the explanation: a pair the key says is
   wrong gets its correct partner from the explanation (or leave that pair out if the correct partner is not known).
2. Write one MCQ per correct pair: a short, clear question ending in "?" that asks one fact ("Who wrote
   Nitivakyamrita?", "Which pass connects Srinagar and Leh?"), four options - the right one and three wrong ones
   taken from the other items of the same list where possible (all four different, same kind of thing) - the
   index of the right option in "a" (0-3, vary it, do not always put it first), and a one-line explanation "x"
   stating the fact.
3. If the Rocket One-liners app already asks that fact, you may reuse its wording:
   `MATCHSPLIT_DATA=data/matchsplit2 python3 tools/match_split.py find <word> <word>` (run in /home/user/Group-app) lists Rocket one-liners whose
   question or options have all the words.
4. Only if an item is not really a match question (no pairs can be read), answer `{"from": "<id>", "keep": true,
   "why": "..."}`.

Facts must come from the question, its key and its explanation (or a Rocket one-liner); never invent one. Keep the
dates, names and spellings as the explanation has them.

Write `data/matchsplit2/out/<job>.jsonl`, one line per match MCQ:

    {"from": "y1b2c3d4e5f6", "mcqs": [{"s": "Who wrote Nitivakyamrita?", "o": ["Bilhana", "Somadeva Suri", "Nayachandra Suri", "Nagarjuna"], "a": 1, "x": "Nitivakyamrita was written by Somadeva Suri."}, ...]}

Then run `MATCHSPLIT_DATA=data/matchsplit2 python3 tools/match_split.py check <job>` and fix the file until it prints ok. Never edit any other file,
never run git, never use the Anthropic API. Name any temporary file with your job name.
