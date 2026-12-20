# Duplicate MCQs: pair review

The owner wants duplicate MCQs removed from the APPSC Group 2 app. Exact copies and near-identical wordings are
already handled. You judge the less obvious pairs. Each pair in `data/g2dup/pairs/p<k>.txt` has two MCQs with the
same correct answer and similar wording:

    ## <n>
    1) <stem> || answer: <answer>
    2) <stem> || answer: <answer>

Say **same** when both test the same fact, so a student who answers one has learnt the other. Wording, the
question form ("Who founded X?" / "X was founded by?"), small extra detail, or the exam it came from do not matter.

Say **not same** when they test different facts that happen to share an answer. Examples:
- "The curie is a unit of?" / "The becquerel is a unit of?": both are Radioactivity, but they are two units.
- Different years, places or persons in the stem with the same answer.
- One asks the cause and the other the effect.
- Different statements in a statements question.
- One is about India and the other about AP, when the facts differ.

When in doubt, say not same.

Write `data/g2dup/answers/p<k>.jsonl`, one line per pair, for every pair in your file:

    {"pair": <n>, "same": true}
    {"pair": <n>, "same": false}

Read every pair yourself; do not decide by a similarity script. A small script that only writes the lines you
decided is fine. If you use one, keep it in a folder of your own.
