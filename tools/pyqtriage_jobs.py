"""Take the triage verdicts (data/pyqlong/triage/otNNN.jsonl) into the long-explanation jobs: questions judged "out"
(beyond the Group 2 syllabus) or "drop" (maths / reasoning / English, needs a figure, unreadable) leave the job, so no
explanation is written for them; the original job is kept as otNNN.orig.json. Run before a job's explanation starts.
    python3 tools/pyqtriage_jobs.py otNNN ..."""
import json, os, sys

for j in sys.argv[1:]:
    jp, tp = f"data/pyqlong/jobs/{j}.json", f"data/pyqlong/triage/{j}.jsonl"
    op = f"data/pyqlong/jobs/{j}.orig.json"
    if os.path.exists(f"data/pyqlong/jobs/{j}.out.jsonl"):
        print(j, "already explained – skipped"); continue
    src = json.load(open(op if os.path.exists(op) else jp))
    v = {x["id"]: x["v"] for x in map(json.loads, open(tp))}
    if set(v) != {q["id"] for q in src}:
        print(j, "triage does not cover the job – skipped"); continue
    if not os.path.exists(op):
        json.dump(src, open(op, "w"), ensure_ascii=False)
    keep = [q for q in src if v[q["id"]] in ("keep", "move")]
    json.dump(keep, open(jp, "w"), ensure_ascii=False)
    print(j, len(src), "->", len(keep))
