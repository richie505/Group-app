#!/usr/bin/env python3
"""Narration (Prabhat, sentence by sentence) and props for the explainer videos (src2, the reference style).

    python3 tools/video/prep2.py <scripts.json>   -> public/audio2/<id>/<scene>_<k>.mp3, out2/props/<id>.json
Pacing as in the reference: a short pause after each sentence, about two seconds of silence between chapters.
Map pins get their coordinates from the Group 2 map and the GeoNames gazetteer (geo/IN.txt, geo/PK.txt).
"""
import base64, hashlib, json, math, os, re, subprocess, sys, unicodedata
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from tts import say
from icons import icon_svg

D = os.path.dirname(os.path.abspath(__file__))
FPS, GAP, END, CHAPTER = 30, 0.45, 0.5, 1.8
norm = lambda s: re.sub(r"[^a-z0-9]", "", unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode().lower())

_gaz = None
ADM = {}  # "IN.02" -> "andhrapradesh"
def gazetteer():
    """name -> list of (rank, [lon, lat], region): the Group 2 map first, then GeoNames (India, Pakistan);
    region = normalised country / state-or-province names the place lies in"""
    global _gaz
    if _gaz is None:
        _gaz = {}
        if os.path.exists(f"{D}/geo/admin1CodesASCII.txt"):
            for line in open(f"{D}/geo/admin1CodesASCII.txt", encoding="utf8"):
                c = line.split("\t"); ADM[c[0]] = norm(c[1])
        m = json.load(open(f"{D}/../../app/src/group2/assets/map.json"))
        for L in m["layers"]:
            for it in L["i"]:
                if it.get("ll") and it.get("n"): _gaz.setdefault(norm(it["n"]), []).append((10**9, it["ll"], {"india", "*"}))  # checked by hand for the Map tab
        cn = {"IN": "india", "PK": "pakistan"}
        for f in ("IN.txt", "PK.txt"):
            p = f"{D}/geo/{f}"
            if not os.path.exists(p): continue
            for line in open(p, encoding="utf8"):
                c = line.split("\t")
                if c[6] not in ("P", "S", "A", "T", "H", "L"): continue
                rank = int(c[14] or 0) + (5 * 10**5 if c[6] in ("S", "A") else 0)
                ll = [round(float(c[5]), 3), round(float(c[4]), 3)]
                reg = {cn.get(c[8], c[8].lower()), ADM.get(f"{c[8]}.{c[10]}", "")}
                for n in {c[1], c[2], *c[3].split(",")}:
                    k = norm(n)
                    if k: _gaz.setdefault(k, []).append((rank, ll, reg))
    return _gaz

ALIAS = {"chanhudaro": "chanhudaro", "rupnagar": "rupnagar"}

def _cands(name, fuzzy=True):
    g = gazetteer()
    for k in (norm(name), norm(re.sub(r"\s*\(.*\)", "", name))):
        if k in g: return g[k]
    if not fuzzy: return []
    k = norm(name)
    import difflib  # a spelling variant (Sutkagan / Sutkagen Dor)
    near = difflib.get_close_matches(k, [x for x in g if x[:4] == k[:4]], n=1, cutoff=0.85)
    return g[near[0]] if near else []

def where(place, region=""):
    """A pin's coordinates. region (the pin's kicker, e.g. "SINDH, PAKISTAN" or "Gujarat") must hold the place:
    candidates outside it are dropped, so a pin is left out rather than put in the wrong spot.
    'Mandi, Muzaffarnagar': the Mandi nearest Muzaffarnagar."""
    name, _, hint = place.partition(",")
    cs = _cands(name.strip())
    want = {norm(x) for x in re.split(r"[,/]", region) if norm(x)} | ({norm(hint)} if hint.strip() else set())
    known = set(ADM.values()) | {"india", "pakistan"}
    want &= known
    if want:
        cs = [c for c in cs if ("*" in c[2] and "pakistan" not in want) or all(w in c[2] for w in want if w not in ("india", "pakistan")) and (c[2] & want)]
    if not cs: return None
    if hint.strip() and norm(hint) not in known:
        h = _cands(hint.strip(), fuzzy=False)
        if h:
            hx = max(h, key=lambda c: c[0])[1]
            best = min(cs, key=lambda c: (c[1][0] - hx[0]) ** 2 + (c[1][1] - hx[1]) ** 2)
            # within about 70 km of the district named, else not trusted
            return best[1] if (best[1][0] - hx[0]) ** 2 + (best[1][1] - hx[1]) ** 2 < 0.65 ** 2 else None
    return max(cs, key=lambda c: c[0])[1]

def _box(es):
    xs, ys = [], []
    for e in es:
        x, y = e.get("x", 0), e.get("y", 0)
        if e.get("type") in ("arrow", "line"):
            pts = e.get("points") or [[0, 0], [e.get("width", 0), e.get("height", 0)]]
            xs += [x + p[0] for p in pts]; ys += [y + p[1] for p in pts]
        else:
            w = e.get("width") or (len(e.get("text", "")) * e.get("fontSize", 28) * 0.55); h = e.get("height") or e.get("fontSize", 28) * 1.3
            xs += [x, x + w]; ys += [y, y + h]
    return [min(xs), min(ys), max(xs) - min(xs), max(ys) - min(ys)] if xs else None

def _animated(svg):
    """strokes traced (pathLength 1, dash offset from --d), fills and text faded in (--o)"""
    svg = re.sub(r'\sfilter="[^"]*"', "", svg, count=1)
    def path(m):
        tag = m.group(0)
        if 'fill="none"' in tag or "fill='none'" in tag:
            return tag[:-1].rstrip("/") + ' pathLength="1" stroke-dasharray="1" style="stroke-dashoffset:var(--d)"' + ("/>" if tag.endswith("/>") else ">")
        return tag[:-1].rstrip("/") + ' style="opacity:var(--o)"' + ("/>" if tag.endswith("/>") else ">")
    svg = re.sub(r"<path\b[^>]*>", path, svg)
    svg = re.sub(r"<text\b", '<text style="opacity:var(--o)"', svg)
    svg = re.sub(r"<use\b", '<use style="opacity:var(--o)"', svg)
    return svg

def draw_layers(v):
    """Excalidraw scenes ("draw"): the real Excalidraw draws each sentence's elements as one SVG layer (excal/export.mjs)"""
    jobs = []
    for si, sc in enumerate(v["scenes"]):
        if sc.get("kind") == "draw":
            # pictures: {"type": "image", "icon": "noto:classical-building", ...} -> an Excalidraw image with that SVG
            files = {}
            for e in sc["elements"]:
                if e.get("type") == "image" and e.get("icon"):
                    svg = icon_svg(e["icon"])
                    if not svg:
                        print("  no icon:", e["icon"]); e["type"] = "text"; e["text"] = ""; continue
                    fid = re.sub(r"[^a-z0-9]", "_", e["icon"])
                    files[fid] = {"id": fid, "mimeType": "image/svg+xml", "created": 0,
                                  "dataURL": "data:image/svg+xml;base64," + base64.b64encode(svg.encode()).decode()}
                    e["fileId"] = fid; e.setdefault("width", 140); e.setdefault("height", 140); e.pop("icon")
            sc["elements"] = [e for e in sc["elements"] if not (e.get("type") == "text" and not e.get("text"))]
            jobs.append({"key": si, "dark": False, "skeleton": sc["elements"], "files": files})
    if not jobs: return
    tmp_in, tmp_out = f"{D}/out2/_ex_in.json", f"{D}/out2/_ex_out.json"
    json.dump(jobs, open(tmp_in, "w"))
    subprocess.run(["node", f"{D}/excal/export.mjs", tmp_in, tmp_out], check=True)
    for j in json.load(open(tmp_out)):
        sc = v["scenes"][j["key"]]
        sc["box"] = _box(sc["elements"])
        sc["layers"] = [{"svg": _animated(s["svg"]), "from": sc["lines"][min(s["step"], len(sc["lines"]) - 1)]["from"],
                         "box": _box([e for e in sc["elements"] if e.get("step", 0) == s["step"]])} for s in j["steps"]]
        del sc["elements"]

def dur(p):
    return float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", p], capture_output=True, text=True).stdout)

for v in json.load(open(sys.argv[1])):
    os.makedirs(f"{D}/public/audio2/{v['id']}", exist_ok=True)
    os.makedirs(f"{D}/out2/props", exist_ok=True)
    sc_list = v["scenes"]
    for sc in sc_list:  # a script writer sometimes says "type" for the scene kind
        if "kind" not in sc and isinstance(sc.get("type"), str): sc["kind"] = sc.pop("type")
    # every sentence recorded first, four at a time (the voice service is slow per request)
    from concurrent.futures import ThreadPoolExecutor
    todo = []
    for sc in sc_list:
        for s in sc["say"]:
            p = f"{D}/public/audio2/{v['id']}/{hashlib.md5(s.encode()).hexdigest()[:12]}.mp3"
            if not os.path.exists(p) or os.path.getsize(p) < 1000: todo.append((s, p))
    with ThreadPoolExecutor(2) as ex: list(ex.map(lambda a: say(*a), todo))
    for si, sc in enumerate(sc_list):
        t, lines = 0.35, []
        for k, s in enumerate(sc["say"]):
            # named by the sentence's text, so a changed script never reuses an old recording
            rel = f"audio2/{v['id']}/{hashlib.md5(s.encode()).hexdigest()[:12]}.mp3"
            p = f"{D}/public/{rel}"
            if not os.path.exists(p) or os.path.getsize(p) < 1000: say(s, p)
            d = dur(p)
            lines.append({"audio": rel, "from": round(t * FPS), "frames": math.ceil(d * FPS) + 2})
            t += d + GAP
        nxt = sc_list[si + 1] if si + 1 < len(sc_list) else None
        t += (CHAPTER if nxt is None or nxt.get("chapter") != sc.get("chapter") else END)
        sc["lines"], sc["frames"] = lines, math.ceil(t * FPS)
        for p in sc.get("pins", []):
            p["ll"] = p.get("ll") or where(p["place"], p.get("sub", ""))
            if not p["ll"]: print("  no place:", p["place"])
    draw_layers(v)
    json.dump(v, open(f"{D}/out2/props/{v['id']}.json", "w"), ensure_ascii=False)
    print(v["id"], round(sum(s["frames"] for s in sc_list) / FPS), "s")
