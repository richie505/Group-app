# Rocket Prep Group 2: one-liners report

Model gpt-5.6-luna. Source MCQs to convert (books 1-5, no Current Affairs): 10,235; sent to the API so far: 10,235 in 937 calls.

- Generate: 937 calls (25 pilot calls with prompt v1), 3,963,733 prompt + 2,058,541 completion tokens (of which 806,010 reasoning).
- Verify: 1615 calls, 3,436,232 prompt + 1,149,305 completion tokens (of which 639,069 reasoning); 16,933 one-liners passed.
- Generated 19,661 one-liners, kept 15,350 (1.50 per source MCQ; generated 1.92).
- Source MCQs with no one-liner kept: 3,010, kept in the app as they were (1,985 with nothing generated, mostly facts already asked in the topic; the rest had every one-liner dropped by the checks or the verifier).
- Answer positions: A 3755 (24%), B 3940 (26%), C 3842 (25%), D 3813 (25%)

| Book | Source MCQs | One-liners | Ratio | Originals kept |
|---|---|---|---|---|
| 1 | 3,150 | 4,813 | 1.53 | 823 |
| 2 | 3,075 | 4,064 | 1.32 | 1,076 |
| 3 | 663 | 1,027 | 1.55 | 165 |
| 4 | 2,481 | 4,598 | 1.85 | 450 |
| 5 | 866 | 848 | 0.98 | 496 |

## Drops (code checks: first reason of each item; verify: the verifier's verdict)

| Reason | Items |
|---|---|
| drop: duplicate | 1583 |
| drop: not verified | 912 |
| verify: trivial | 717 |
| verify: two_correct | 251 |
| drop: options of different kinds | 165 |
| drop: answer given away by the question | 163 |
| verify: not_in_source | 142 |
| verify: giveaway | 110 |
| drop: answer not grounded in source | 95 |
| drop: leaked wording (according to) | 86 |
| drop: leaked wording (the source) | 20 |
| drop: leaked wording (passage) | 14 |
| drop: number not in source | 9 |
| drop: answer number not in source | 7 |
| drop: leaked wording (sheet) | 7 |
| drop: option > 8 words | 6 |
| verify: garbled | 5 |
| drop: all/none of the above | 4 |
| drop: leaked wording (of the above) | 4 |
| drop: unknown src | 2 |
| drop: leaked wording (which statement) | 2 |
| drop: leaked wording (statement is) | 2 |
| drop: duplicate options | 2 |
| drop: leaked wording (this statement) | 1 |
| drop: not 4 non-empty options | 1 |
| verify: none_correct | 1 |

Dropped items are listed in oneliner_drops.jsonl next to this report.

