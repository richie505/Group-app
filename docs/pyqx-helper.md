# Helper brief: explanations for the new Group 2 PYQs

Repo /home/user/Group-app. Never use the Anthropic API. Do not commit, push or run git. Write only your own output
files. Scratch scripts only in /tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/pxN/ and only
to read or convert – every explanation is written by you, question by question.

Input: data/pyqx/jobs/jNN.json – ~300 previous-year questions (UPSC, NDA/CDS/CAPF, EPFO and State PCS papers) now in
the APPSC Group 2 app: id, stem s, options o, key a (0-based; -1 = no key), src (exam), topic and syllabus line.

For every question write one JSON line to data/pyqx/jobs/jNN.out.jsonl:
  {"id": "...", "x": "<explanation>"}
  + "a": <0-3>  ONLY when the input key is -1 and you are certain of the answer (else leave it out and say in x
                that the answer is disputed / not settled)
  + "flag": "<why>"  when the given key looks wrong (keep explaining the KEYED answer; never change a key)

The explanation (like the app's existing PYQ explanations; 1–3 sentences, about 80–300 characters):
- first the fact that makes the keyed option correct, naming it (e.g. "Rajasthan first adopted Panchayati Raj
  (Nagaur, 2 Oct 1959); AP followed on 1 Nov 1959.");
- then, briefly, why the strongest distractors are wrong, or the confusable fact (other members of the list, the
  correct pairing, the right order with years);
- statement questions: which statements are true/false and the fact behind each (compactly);
- matching / chronology: the correct pairs or order with the dates.
Facts must be correct and exam-standard; for time-sensitive facts say the year they refer to. No "option (c)" only –
name the answer. Plain text, no markdown, no source tags.

Check: `python3 tools/pyqx_check.py NN` must print ok. Finish with one line per job: explained, keys added, flags.
