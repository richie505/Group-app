#!/usr/bin/env python3
"""The Group 2 videos made so far -> the list the app streams from.

Reads every store repository's file list (GitHub API through `gh api`, stores.json of videos-for-group2) and writes
  data/videos.json                    downloaded by the app (VideoUpdater), so new videos appear without a new APK
  app/src/group2/assets/videos.json   the same list built into the app
{"book:row:sub": "https://raw.githubusercontent.com/richie505/<store>/main/videos/<id>.mp4"}

    python3 tools/video/manifest.py
"""
import json, subprocess

OWNER, MAIN = "richie505", "videos-for-group2"


def tree(repo):
    r = subprocess.run(["gh", "api", f"repos/{OWNER}/{repo}/git/trees/main?recursive=1"], capture_output=True, text=True)
    if r.returncode: return []
    return [t["path"] for t in json.loads(r.stdout).get("tree", [])]


stores = json.loads(subprocess.run(["gh", "api", f"repos/{OWNER}/{MAIN}/contents/stores.json", "-H", "Accept: application/vnd.github.raw"],
                                   capture_output=True, text=True).stdout or "[]") or [{"repo": MAIN}]
out = {}
for s in stores:
    for p in tree(s["repo"]):
        if p.startswith("videos/g2-") and p.endswith(".mp4"):
            _, b, r, n = p[7:-4].split("-")
            out[f"{b}:{r}:{n}"] = f"https://raw.githubusercontent.com/{OWNER}/{s['repo']}/main/{p}"
out = dict(sorted(out.items(), key=lambda kv: [int(x) for x in kv[0].split(":")]))
for f in ("data/videos.json", "app/src/group2/assets/videos.json"):
    json.dump(out, open(f, "w"), separators=(",", ":"))
print(len(out), "videos")
