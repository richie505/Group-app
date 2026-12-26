#!/usr/bin/env python3
"""Narration for each scene (Google's Indian English voice: gTTS, tld co.in) and the props Remotion renders.

    python3 tools/video/prep.py tools/video/pilot_scripts.json   -> tools/video/public/audio/<id>/<k>.mp3, out/props/<id>.json
"""
import json, math, os, subprocess, sys
from gtts import gTTS

D = os.path.dirname(os.path.abspath(__file__))
FPS = 30
scripts = json.load(open(sys.argv[1]))
os.makedirs(f"{D}/out/props", exist_ok=True)
for v in scripts:
    os.makedirs(f"{D}/public/audio/{v['id']}", exist_ok=True)
    for k, sc in enumerate(v["scenes"]):
        rel = f"audio/{v['id']}/{k}.mp3"
        path = f"{D}/public/{rel}"
        if not os.path.exists(path):
            gTTS(sc["say"], lang="en", tld="co.in").save(path)
        dur = float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path],
                                   capture_output=True, text=True).stdout)
        sc["audio"] = rel
        sc["frames"] = math.ceil((dur + 0.8) * FPS)
    json.dump(v, open(f"{D}/out/props/{v['id']}.json", "w"), ensure_ascii=False)
    print(v["id"], round(sum(s["frames"] for s in v["scenes"]) / FPS), "s")
