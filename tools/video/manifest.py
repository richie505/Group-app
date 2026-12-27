#!/usr/bin/env python3
"""The Group 2 videos made so far -> the list the app streams from.

Reads every store repository's file list (small blobless git clones; stores.json of videos-for-group2) and writes
  data/videos.json                    downloaded by the app (VideoUpdater), so new videos appear without a new APK
  app/src/group2/assets/videos.json   the same list built into the app
{"book:row:sub": "https://raw.githubusercontent.com/richie505/<store>/main/videos/<id>.mp4"}

    python3 tools/video/manifest.py
"""
import json, os, subprocess

OWNER, MAIN = "richie505", "videos-for-group2"


CACHE = os.path.expanduser("~/.cache/video-stores")


def tree(repo):
    """the repository's file list from a small blobless clone (public repos: no API access needed)"""
    d = f"{CACHE}/{repo}"
    url = f"https://github.com/{OWNER}/{repo}"
    if not os.path.isdir(f"{d}/.git"):
        os.makedirs(CACHE, exist_ok=True)
        if subprocess.run(["git", "clone", "-q", "--depth", "1", "--filter=blob:none", "--no-checkout", url, d]).returncode: return []
    if subprocess.run(["git", "-C", d, "fetch", "-q", "--depth", "1", "--filter=blob:none", "origin", "main"]).returncode: return []
    r = subprocess.run(["git", "-C", d, "ls-tree", "-r", "--name-only", "FETCH_HEAD"], capture_output=True, text=True)
    return r.stdout.split()


def stores():
    tree(MAIN)
    r = subprocess.run(["git", "-C", f"{CACHE}/{MAIN}", "show", "FETCH_HEAD:stores.json"], capture_output=True, text=True)
    return json.loads(r.stdout) if r.returncode == 0 else [{"repo": MAIN}]


out = {}
for s in stores():
    for p in tree(s["repo"]):
        if p.startswith("videos/g2-") and p.endswith(".mp4"):
            _, b, r, n = p[7:-4].split("-")
            out[f"{b}:{r}:{n}"] = f"https://raw.githubusercontent.com/{OWNER}/{s['repo']}/main/{p}"
out = dict(sorted(out.items(), key=lambda kv: [int(x) for x in kv[0].split(":")]))
for f in ("data/videos.json", "app/src/group2/assets/videos.json"):
    json.dump(out, open(f, "w"), separators=(",", ":"))
print(len(out), "videos")
