#!/usr/bin/env python3
"""Group 2 video production, one notes page at a time (see videos-for-group2/RUNBOOK.md).

    python3 tools/video/worker.py todo <videos repo> <slice> <of>      -> the next pages of this slice still without a video
    python3 tools/video/worker.py page <id>                              -> that notes page (title + blocks) for the script writer
    python3 tools/video/worker.py build <videos repo> <id>               -> scripts/<id>.json -> voice, Excalidraw, render, videos/<id>.mp4
Videos are 1280x720 H.264 (CRF 32) with mono AAC, about 4-5 MB each. They are spread over several repositories
(stores.json in the main videos repo: worklist n ranges -> repo), each cloned next to the main one
(/home/user/<repo>), because one GitHub repository should stay under about 5 GB.
"""
import json, os, shutil, subprocess, sys

D = os.path.dirname(os.path.abspath(__file__))
A = f"{D}/../../app/src/group2/assets"


def stores(repo):
    p = f"{repo}/stores.json"
    return json.load(open(p)) if os.path.exists(p) else [{"repo": os.path.basename(repo.rstrip("/")), "from": 0, "to": 10**9}]


def store_of(repo, n):
    """the clone a worklist item's video goes to"""
    for s in stores(repo):
        if s["from"] <= n <= s["to"]:
            return os.path.join(os.path.dirname(repo.rstrip("/")), s["repo"])
    return repo


def todo(repo, k, n):
    wl = json.load(open(f"{repo}/worklist.json"))
    done = set()
    for s in stores(repo):
        d = os.path.join(os.path.dirname(repo.rstrip("/")), s["repo"], "videos")
        if os.path.isdir(d): done |= {f[:-4] for f in os.listdir(d)}
    for w in wl:
        if w["n"] % n == k and w["id"] not in done:
            print(w["id"], "|", w["subject"], "|", w["topic"], "|", w["page"])


def page(vid):
    _, b, r, s = vid.split("-")
    bk = json.load(open(f"{A}/book{b}.json"))
    row = [x for u in bk["units"] for x in u["rows"]][int(r)]
    sec = row["secs"][int(s)]
    print(json.dumps({"topic": row["title"], "page": sec["t"], "blocks": sec["b"]}, ensure_ascii=False))


def build(repo, vid):
    src = f"{repo}/scripts/{vid}.json"
    v = json.load(open(src))
    tmp = f"{D}/out2/_one.json"
    json.dump([v], open(tmp, "w"), ensure_ascii=False)
    subprocess.run([sys.executable, f"{D}/prep2.py", tmp], check=True)
    raw = f"{D}/out2/{vid}.mp4"
    if os.path.exists(raw): os.remove(raw)
    subprocess.run(["node", f"{D}/render2.mjs", vid], check=True, env={**os.environ, "VSCALE": str(2 / 3)})
    n = next(w["n"] for w in json.load(open(f"{repo}/worklist.json")) if w["id"] == vid)
    dest = store_of(repo, n)
    if not os.path.isdir(f"{dest}/.git"):
        raise SystemExit(f"clone {os.path.basename(dest)} next to {repo} first (see RUNBOOK.md)")
    os.makedirs(f"{dest}/videos", exist_ok=True)
    out = f"{dest}/videos/{vid}.mp4"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", raw, "-c:v", "libx264", "-crf", "32", "-preset", "slow", "-tune", "animation",
                    "-c:a", "aac", "-b:a", "64k", "-ac", "1", "-movflags", "+faststart", out], check=True)
    for p in (raw, f"{D}/out2/props/{vid}.json"):
        if os.path.exists(p): os.remove(p)
    shutil.rmtree(f"{D}/public/audio2/{vid}", ignore_errors=True)
    print(vid, round(os.path.getsize(out) / 1e6, 1), "MB ->", os.path.basename(dest))


if __name__ == "__main__":
    c = sys.argv[1]
    if c in ("todo", "build"): sys.argv[2] = os.path.abspath(sys.argv[2])  # "." works too (the stores sit next to it)
    if c == "todo": todo(sys.argv[2], int(sys.argv[3]), int(sys.argv[4]))
    elif c == "page": page(sys.argv[2])
    elif c == "build": build(sys.argv[2], sys.argv[3])
