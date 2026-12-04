"""Group 2: the worked solutions (solved.json, 17 MB, 45,000 PYQs) as 128 small files the app reads on demand.

    python3 tools/solved_shard.py          app/src/group2/assets/solved.json -> assets/solved/NNN.json (and removes solved.json)
    python3 tools/solved_shard.py --join   rebuilds solved.json from the shards (for the older tools that edit it)

Loading the whole file at once closed the app on phones (out of memory). A question's shard is
sum(ord(c) for c in id) % 128, the same in Repository.solvedFor.
"""
import glob, json, os, sys
G = "app/src/group2/assets"
N = 128

def shard(i):
    return sum(ord(c) for c in i) % N

if "--join" in sys.argv:
    out = {}
    for f in sorted(glob.glob(f"{G}/solved/*.json")):
        out.update(json.load(open(f)))
    open(f"{G}/solved.json", "w").write(json.dumps(out, ensure_ascii=False, separators=(",", ":")))
    print(len(out), "solutions joined into solved.json (run without --join before building the app)")
else:
    d = json.load(open(f"{G}/solved.json"))
    os.makedirs(f"{G}/solved", exist_ok=True)
    parts = [dict() for _ in range(N)]
    for k, v in d.items():
        parts[shard(k)][k] = v
    for n, p in enumerate(parts):
        open(f"{G}/solved/{n:03d}.json", "w").write(json.dumps(p, ensure_ascii=False, separators=(",", ":")))
    os.remove(f"{G}/solved.json")
    sizes = [os.path.getsize(f) for f in glob.glob(f"{G}/solved/*.json")]
    print(len(d), "solutions in", N, "shards; largest", max(sizes) // 1024, "KB")
