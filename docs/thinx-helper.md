# Proper explanations for MCQs whose explanation is too thin

The APPSC Group 2 app reads each MCQ aloud for revision: question, answer, explanation. For the MCQs in your
input the explanation is too thin to revise from ("Both statements are correct.", "NPE 1986 was revised in 1992.").
Write a proper one for each.

Input `data/thinx/<job>_in.md`: each MCQ (`## <id>`, stem, options with the correct one marked, the current
explanation, and which notes page P<n> it is filed on), then the notes pages.

## The explanation

- 2-3 full sentences, 20-55 words, plain prose that sounds right when read aloud.
- Sentence 1 states the answer as a fact with its key detail (who, when, where, how many, why).
- Then the context that makes it stick: what the thing is, or what sets it apart. For a statement / pairs /
  "not correct" question, say for each statement or pair what is right and, for a wrong one, what the correct
  fact is ("Statement 2 is wrong: it was 1992, not 1996."). For a wrong option worth knowing, say what it
  actually is ("1986 is the year of the policy itself.") - only when you know it from the notes page or the
  question.
- Facts only from the MCQ itself (stem, correct option, current explanation) and its notes page. Do not add
  facts from memory. Never contradict the marked answer. If the notes page says nothing more, explain with what
  the question itself gives, in full sentences.
- No option numbers or letters ("option 2", "(3)", "a-iii"), no bold, bullets, arrows, brackets-only asides
  or line breaks; write short forms in full the first time when the notes give the full form. Ends with a full stop.
- Do not start with "The correct answer is" or "Explanation:".

## Output

`data/thinx/<job>_out.jsonl`: one line per MCQ, `{"id": "...", "x": "..."}`, every id of the input.
Run `python3 tools/thinx.py check <job>` from /home/user/Group-app until it prints `ok`.
Final report: one line.

Write only that file; scratch files only under
/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/<job>/. Never use the Anthropic API.
Do not commit, push or run git.
