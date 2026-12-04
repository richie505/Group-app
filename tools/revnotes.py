#!/usr/bin/env python3
"""Group 2 revision notes: short structured notes (headings, bullets, tables, traps) with Excalidraw diagrams where
they help, as PDFs by syllabus subject (Prelims P1-P4, Mains M1A-M2B). Brief: docs/revnotes-helper.md.

    python3 tools/revnotes.py export <prefix> [unit codes]   -> data/revnotes/jobs/<prefix>NNN.md + .secs.json
    python3 tools/revnotes.py check <job> ...                -> validates <job>.out.jsonl
    python3 tools/revnotes.py build [unit codes]             -> data/revnotes/build/<subject>.json (html + diagrams)
    python3 tools/revnotes.py pdf [out dir]                  -> renders every build file (tools/revnotes_render.js)

A section listed under several syllabus subjects is written once and printed in each subject's PDF.
"""
import glob, html, json, os, re, shutil, subprocess, sys, textwrap, time
sys.path.insert(0, os.path.dirname(__file__))
from notecov import md

G = "app/src/group2/assets"
D = "data/revnotes/jobs"
JOB = 20000
# the dense variant (jobs named "pd..."/"dn..."): every exam-relevant fact, about 30 % of the notes
DENSE = ("pd", "dn")
def dense(j): return os.path.basename(j).startswith(DENSE)
R = os.environ.get("RENDER_DIR", "/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/exr")
J = lambda p: json.load(open(p))


def books():
    return {b: [r for u in J(f"{G}/book{b}.json")["units"] for r in u["rows"]] for b in range(1, 7)}


def unit_sections(u):
    out = []
    for ph in u["phrases"]:
        for l in ph["leaves"]:
            for b, r in l["rows"]:
                if (b, r) not in out:
                    out.append((b, r))
    return out


def plan(only=None):
    """[(subject, [(unit, [(b, r)])])] in syllabus order."""
    out = []
    for s in J(f"{G}/syllabus.json")["subjects"]:
        us = [(u, unit_sections(u)) for u in s["units"] if not only or u["code"] in only]
        if us:
            out.append((s, us))
    return out


def notes(bk, b, r):
    return [(s.get("t", ""), md(s.get("b"))) for s in bk[b][r].get("secs") or []]


def export(prefix, only=None):
    bk, ix = books(), J(f"{G}/index.json")
    done = set()
    for f in glob.glob(f"{D}/*.secs.json"):
        if not os.path.basename(f).startswith(prefix) and dense(f) == dense(prefix):
            done.update(tuple(x) for x in J(f))
    secs = []
    for s, us in plan(only):
        for u, rows in us:
            for br in rows:
                if br not in secs and br not in done:
                    secs.append(br)
    jobs, cur, w = [], [], 0
    for b, r in secs:
        n = sum(len(t.split()) for _, t in notes(bk, b, r))
        if cur and w + n > JOB:
            jobs.append(cur); cur, w = [], 0
        cur.append((b, r)); w += n
    if cur:
        jobs.append(cur)
    for j, ss in enumerate(jobs):
        txt = []
        for b, r in ss:
            ns = notes(bk, b, r)
            words = sum(len(t.split()) for _, t in ns)
            txt.append(f"=== SECTION {b}:{r} | {ix['books'][b - 1]['rows'][r]['title']} | {words} words of notes, aim for about {round(words * (0.3 if dense(prefix) else 0.13) / 50) * 50 or 50} words")
            txt += [f"### {t}\n{n}" for t, n in ns]
        open(f"{D}/{prefix}{j:03d}.md", "w").write("\n\n".join(txt) + "\n")
        json.dump([list(x) for x in ss], open(f"{D}/{prefix}{j:03d}.secs.json", "w"))
    print(len(secs), "sections in", len(jobs), "jobs")


def text_of(blocks):
    out = []
    for bl in blocks:
        if "h" in bl: out.append(bl["h"])
        if "trap" in bl: out.append(bl["trap"])
        for it in bl.get("ul", []):
            out += [it] if isinstance(it, str) else [it.get("t", "")] + list(it.get("sub", []))
        if "table" in bl: out += [c for row in [bl["table"].get("head", [])] + bl["table"].get("rows", []) for c in row]
        if "diagram" in bl:
            d = bl["diagram"]
            out += [d.get("title", ""), d.get("root", "")] + d.get("steps", []) + [x for e in d.get("events", []) for x in e] + \
                [x for br in d.get("branches", []) for x in [br.get("t", "")] + br.get("items", [])]
    return " ".join(str(x) for x in out)


def check_blocks(tag, blocks):
    errs, diagrams = [], 0
    if not any("h" in b for b in blocks):
        errs.append(f"{tag}: no heading")
    traps = 0
    for bl in blocks:
        keys = set(bl) & {"h", "ul", "table", "trap", "diagram"}
        if len(keys) != 1:
            errs.append(f"{tag}: a block needs exactly one of h / ul / table / trap / diagram"); continue
        if "h" in bl and not (0 < len(bl["h"]) <= 60): errs.append(f"{tag}: heading empty or over 60 chars")
        if "trap" in bl:
            traps += 1
            if len(bl["trap"]) > 220: errs.append(f"{tag}: trap over 220 chars")
        for it in bl.get("ul", []):
            t = it if isinstance(it, str) else it.get("t", "")
            if not t or len(t) > 160: errs.append(f"{tag}: bullet empty or over 160 chars: {t[:40]}")
            if not isinstance(it, str):
                for s in it.get("sub", []):
                    if not s or len(s) > 100: errs.append(f"{tag}: sub-bullet empty or over 100 chars: {s[:40]}")
        if "table" in bl:
            t = bl["table"]
            n = len(t.get("head", []))
            if not 2 <= n <= 4 or not t.get("rows") or any(len(r) != n for r in t["rows"]):
                errs.append(f"{tag}: table needs 2-4 columns and rows of that length")
            elif any(len(str(c)) > 60 for r in t["rows"] for c in r): errs.append(f"{tag}: table cell over 60 chars")
        if "diagram" in bl:
            diagrams += 1
            d, ty = bl["diagram"], bl["diagram"].get("type")
            if not d.get("title") or len(d["title"]) > 70: errs.append(f"{tag}: diagram title missing or over 70 chars")
            if ty == "flow":
                st = d.get("steps", [])
                if not 3 <= len(st) <= 8 or any(not x or len(x) > 60 for x in st): errs.append(f"{tag}: flow needs 3-8 steps of <= 60 chars")
            elif ty == "timeline":
                ev = d.get("events", [])
                if not 4 <= len(ev) <= 10 or any(len(e) != 2 or not e[0] or len(e[0]) > 16 or not e[1] or len(e[1]) > 70 for e in ev):
                    errs.append(f"{tag}: timeline needs 4-10 [date (<= 16), label (<= 70)] events")
            elif ty == "tree":
                br = d.get("branches", [])
                if not d.get("root") or len(d["root"]) > 40 or not 2 <= len(br) <= 5:
                    errs.append(f"{tag}: tree needs a root (<= 40) and 2-5 branches")
                for x in br:
                    if not x.get("t") or len(x["t"]) > 30 or len(x.get("items", [])) > 5 or any(not i or len(i) > 45 for i in x.get("items", [])):
                        errs.append(f"{tag}: tree branch <= 30 chars with 0-5 items of <= 45 chars"); break
            else:
                errs.append(f"{tag}: diagram type must be flow, timeline or tree")
    if diagrams > 3: errs.append(f"{tag}: {diagrams} diagrams (max 3)")
    if traps > 3: errs.append(f"{tag}: {traps} traps (max 3)")
    return errs, diagrams


def load(j):
    p = f"{D}/{j}.out.jsonl"
    if not os.path.exists(p):
        return None
    return {o["sec"]: o for o in (json.loads(l) for l in open(p) if l.strip())}


def check(j, quiet=False):
    bk = books()
    want = [tuple(x) for x in J(f"{D}/{j}.secs.json")]
    try:
        got = load(j)
    except Exception as e:
        print(j, "bad json:", e); return False
    if got is None:
        if not quiet: print(j, "missing output")
        return False
    errs, words, nd = [], 0, 0
    for b, r in want:
        o = got.get(f"{b}:{r}")
        if not o:
            errs.append(f"{b}:{r}: no line"); continue
        e, d = check_blocks(f"{b}:{r}", o.get("blocks") or [])
        errs += e; nd += d
        w0 = sum(len(t.split()) for _, t in notes(bk, b, r))
        w1 = len(text_of(o["blocks"]).split())
        words += w1
        lo, hi = (0.2, 0.42) if dense(j) else (0.06, 0.2)
        if w0 > 600 and not (lo * w0 <= w1 <= hi * w0):
            errs.append(f"{b}:{r}: {w1} words for {w0} words of notes (want {round(lo * 100)}-{round(hi * 100)} %)")
    if not quiet:
        print(j, "ok" if not errs else "FAIL", f"({len(want)} sections, {words} words, {nd} diagrams)", *errs[:12], sep="\n  " if errs else " ")
    return not errs


# ---- diagrams: Excalidraw skeleton elements ----
from mindmap_layout import Scene, FILLS, STROKES, HAND, CLEAN

FS = 18


def lines(t, n):
    return textwrap.wrap(t, n) or [""]


def bh(t, n, fs=FS):
    return int(len(lines(t, n)) * fs * 1.3 + 24)


def title(s, t, x, y):
    s.text(x, y, t, 26, HAND, "#1e1e1e")


def flow(d):
    s, steps = Scene(), d["steps"]
    per = 4 if len(steps) in (4, 7, 8) else 3
    W, GX, GY, y = 230, 70, 70, 60
    title(s, d["title"], 0, 0)
    rows = [steps[i:i + per] for i in range(0, len(steps), per)]
    prev = None
    for ri, row in enumerate(rows):
        h = max(bh(t, 21) for t in row)
        for ci, t in enumerate(row):
            x = ci * (W + GX)
            k = (ri * per + ci) % len(FILLS)
            s.rect(x, y, W, h, "\n".join(lines(t, 21)), FS, CLEAN, FILLS[k], STROKES[k])["label"]["textAlign"] = "center"
            if prev:
                px, py, ph = prev
                if py == y: s.line([(px + W + 6, y + h / 2), (x - 6, y + h / 2)], "#495057", 2, arrow=True)
                else:
                    my = py + ph + GY / 2
                    s.line([(px + W / 2, py + ph + 6), (px + W / 2, my), (x + W / 2, my), (x + W / 2, y - 6)], "#495057", 2, arrow=True)
            prev = (x, y, h)
        y += h + GY
    return s.els


def timeline(d):
    s, ev = Scene(), d["events"]
    title(s, d["title"], 0, 0)
    y, items = 60, []
    for k, (date, label) in enumerate(ev):
        h = bh(label, 46)
        items.append((y, h))
        y += h + 16
    s.line([(20, 60), (20, y - 10)], "#868e96", 3)
    for k, ((date, label), (yy, h)) in enumerate(zip(ev, items)):
        c = STROKES[k % len(STROKES)]
        s.els.append({"type": "ellipse", "id": s.id("e"), "x": 11, "y": yy + h / 2 - 9, "width": 18, "height": 18,
                      "backgroundColor": c, "fillStyle": "solid", "strokeColor": c, "strokeWidth": 2, "roughness": 1})
        s.text(44, yy + h / 2 - 14, date, 22, HAND, c)
        s.rect(200, yy, 500, h, "\n".join(lines(label, 46)), FS, CLEAN, "#ffffff", c, 2)
    return s.els


def tree(d):
    s, br = Scene(), d["branches"]
    title(s, d["title"], 0, 0)
    W, G = 220, 30
    total = len(br) * W + (len(br) - 1) * G
    rh = bh(d["root"], 28, 20)
    rx = total / 2 - 160
    s.rect(rx, 60, 320, rh, "\n".join(lines(d["root"], 28)), 20, CLEAN, "#fff3bf", "#f08c00", 3)["label"]["textAlign"] = "center"
    top = 60 + rh
    by = top + 70
    hh = max(bh(b["t"], 20) for b in br)
    for k, b in enumerate(br):
        x = k * (W + G)
        c, f = STROKES[k % len(STROKES)], FILLS[k % len(FILLS)]
        s.line([(total / 2, top + 4), (total / 2, top + 35), (x + W / 2, top + 35), (x + W / 2, by - 6)], "#495057", 2, arrow=True)
        s.rect(x, by, W, hh, "\n".join(lines(b["t"], 20)), FS, CLEAN, f, c, 2)["label"]["textAlign"] = "center"
        y = by + hh + 12
        for it in b.get("items", []):
            h = bh(it, 22, 16)
            s.rect(x + 12, y, W - 12, h, "\n".join(lines(it, 22)), 16, CLEAN, "#ffffff", c, 1)
            y += h + 8
    return s.els


LAYOUT = {"flow": flow, "timeline": timeline, "tree": tree}


# ---- pages ----
def inline(t):
    t = html.escape(t)
    t = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", t)
    # a book or paper title in single stars: italics
    return re.sub(r"(?<![\w*])\*([^*\n]+?)\*(?![\w*])", r"<i>\1</i>", t)


def section_html(title, blocks, diagrams, key):
    out = [f'<h3>{html.escape(title)}</h3>']
    for i, bl in enumerate(blocks):
        if "h" in bl: out.append(f'<h4>{inline(bl["h"])}</h4>')
        elif "ul" in bl:
            items = []
            for it in bl["ul"]:
                if isinstance(it, str): items.append(f"<li>{inline(it)}</li>")
                else: items.append(f"<li>{inline(it['t'])}<ul>" + "".join(f"<li>{inline(x)}</li>" for x in it.get("sub", [])) + "</ul></li>")
            out.append("<ul>" + "".join(items) + "</ul>")
        elif "trap" in bl: out.append(f'<div class="trap"><b>Trap:</b> {inline(bl["trap"])}</div>')
        elif "table" in bl:
            t = bl["table"]
            out.append('<table><tr>' + "".join(f"<th>{inline(str(h))}</th>" for h in t["head"]) + "</tr>" +
                       "".join("<tr>" + "".join(f"<td>{inline(str(c))}</td>" for c in r) + "</tr>" for r in t["rows"]) + "</table>")
        elif "diagram" in bl:
            did = f"d{key}_{i}"
            diagrams[did] = LAYOUT[bl["diagram"]["type"]](bl["diagram"])
            out.append(f'<div class="dia"><!--{did}--></div>')
    return "\n".join(out)


CSS = """
@page { size: A4; margin: 14mm 14mm 16mm 14mm; }
body { font-family: 'Noto Sans', 'Helvetica', 'Arial', sans-serif; font-size: 10.4pt; line-height: 1.38; color: #1b1f24; }
.cover { height: 250mm; display: flex; flex-direction: column; justify-content: center; page-break-after: always; }
.cover .k { font-size: 12pt; letter-spacing: 2px; color: #3949ab; font-weight: 700; }
.cover h1 { font-size: 30pt; margin: 6mm 0 3mm; color: #1a237e; }
.cover p { color: #555; font-size: 11pt; }
.cover ol { margin-top: 8mm; font-size: 11pt; line-height: 1.7; }
h2 { page-break-before: always; font-size: 18pt; color: #fff; background: #283593; padding: 3mm 5mm; border-radius: 3mm; margin: 0 0 3mm; }
h2 small { display: block; font-size: 10pt; font-weight: 400; color: #c5cae9; }
.topics { font-size: 9.6pt; color: #444; margin: 0 0 5mm; padding: 2mm 4mm; background: #f1f3fa; border-radius: 2mm; }
h3 { font-size: 13.5pt; color: #1a237e; border-bottom: 2px solid #c5cae9; padding-bottom: 1mm; margin: 6mm 0 2mm; page-break-after: avoid; }
h4 { font-size: 11pt; color: #2e7d32; margin: 3.5mm 0 1mm; page-break-after: avoid; }
ul { margin: 0.5mm 0 1.5mm; padding-left: 5mm; }
li { margin: 0.6mm 0; }
li ul { margin: 0.3mm 0; } li li { color: #333; font-size: 9.8pt; }
b { color: #0d1b5e; }
.trap { background: #fff4e0; border-left: 4px solid #e8590c; padding: 1.6mm 3mm; margin: 2mm 0; font-size: 10pt; page-break-inside: avoid; }
.trap b { color: #c2410c; }
table { border-collapse: collapse; width: 100%; margin: 1.5mm 0 2.5mm; font-size: 9.6pt; page-break-inside: avoid; }
th { background: #e8eaf6; color: #1a237e; text-align: left; }
th, td { border: 1px solid #c5cae9; padding: 1mm 2mm; vertical-align: top; }
.dia { text-align: center; margin: 2mm 0 3mm; page-break-inside: avoid; }
.dia svg { max-width: 100%; height: auto; max-height: 200mm; }
"""


def build(only=None):
    bk, ix = books(), J(f"{G}/index.json")
    got = {}
    want_dense = os.environ.get("RV_DENSE") == "1"
    for f in glob.glob(f"{D}/*.secs.json"):
        j = os.path.basename(f)[:-10]
        if dense(j) == want_dense and check(j, quiet=True):
            got.update(load(j))
    shutil.rmtree("data/revnotes/build", ignore_errors=True)
    os.makedirs("data/revnotes/build", exist_ok=True)
    missing = 0
    for si, (s, us) in enumerate(plan(only)):
        diagrams, body = {}, []
        body.append(f'<div class="cover"><div class="k">APPSC GROUP 2 · {s["stage"].upper()} · {s["code"]}</div><h1>{html.escape(s["title"])}</h1>'
                    f'<p>Revision notes by the official syllabus: the facts a question asks, with diagrams where they help.</p>'
                    "<ol>" + "".join(f"<li>{html.escape(u['title'])}</li>" for u, _ in us) + "</ol></div>")
        for u, rows in us:
            have = [(b, r) for b, r in rows if f"{b}:{r}" in got]
            missing += len(rows) - len(have)
            topics = " · ".join(html.escape(ph["text"]) for ph in u["phrases"])
            body.append(f'<h2>{html.escape(u["title"])}<small>Syllabus unit {u["code"]}</small></h2><div class="topics">{topics}</div>')
            for b, r in have:
                body.append(section_html(ix["books"][b - 1]["rows"][r]["title"], got[f"{b}:{r}"]["blocks"], diagrams, f"{b}_{r}"))
        name = f"{si + 1}-{s['code']}-{s['stage']}-{s['title']}".replace(" ", "-").replace("/", "-")
        doc = f'<!doctype html><html><head><meta charset="utf-8"><base href="http://127.0.0.1:8765/"><link rel="stylesheet" href="fonts.css"><style>{CSS}</style></head><body>{"".join(body)}</body></html>'
        json.dump({"html": doc, "diagrams": diagrams, "footer": f"APPSC Group 2 · {s['stage']} · {s['title']} · Revision notes"},
                  open(f"data/revnotes/build/{name}.json", "w"), ensure_ascii=False)
        print(name, len(diagrams), "diagrams")
    if missing:
        print(missing, "section(s) without notes yet")


def pdf(out="data/revnotes/pdf"):
    import shutil, urllib.request
    os.makedirs(out, exist_ok=True)
    try:
        urllib.request.urlopen("http://127.0.0.1:8765/page.html", timeout=2)
    except Exception:
        subprocess.Popen([sys.executable, "-m", "http.server", "8765", "--bind", "127.0.0.1"], cwd=R, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        time.sleep(1.5)
    shutil.copy("tools/revnotes_render.js", f"{R}/revnotes_render.js")
    env = dict(os.environ, NODE_PATH=subprocess.run(["npm", "root", "-g"], capture_output=True, text=True).stdout.strip())
    for f in sorted(glob.glob("data/revnotes/build/*.json")):
        target = os.path.abspath(f"{out}/{os.path.basename(f)[:-5]}.pdf")
        r = subprocess.run(["node", "revnotes_render.js", os.path.abspath(f), target], cwd=R, env=env, capture_output=True, text=True)
        print(os.path.basename(target), (r.stdout or r.stderr).strip()[-300:])


def runs_of(t):
    """**bold** / *italic* -> the app's runs [[text, flags]] (1 bold, 2 italic)."""
    out = []
    for part in re.split(r"(\*\*.+?\*\*|(?<![\w*])\*[^*\n]+?\*(?![\w*]))", str(t)):
        if not part:
            continue
        if part.startswith("**") and part.endswith("**") and len(part) > 4:
            out.append([part[2:-2], 1])
        elif part.startswith("*") and part.endswith("*") and len(part) > 2:
            out.append([part[1:-1], 2])
        else:
            out.append([part, 0])
    return out or [["", 0]]


def app_blocks(blocks):
    """Revision-notes blocks -> the app's note blocks (diagrams as text: a flow line, a timeline table, a list)."""
    out = []
    for bl in blocks:
        if "h" in bl:
            out.append({"k": "h", "x": runs_of(bl["h"])})
        elif "ul" in bl:
            for it in bl["ul"]:
                if isinstance(it, str):
                    out.append({"k": "b", "x": runs_of(it)})
                else:
                    out.append({"k": "b", "x": runs_of(it.get("t", ""))})
                    out += [{"k": "s", "x": runs_of(x)} for x in it.get("sub", [])]
        elif "trap" in bl:
            out.append({"k": "T", "x": runs_of(bl["trap"])})
        elif "table" in bl:
            t = bl["table"]
            out.append({"k": "t", "h": [runs_of(h) for h in t["head"]], "r": [[runs_of(c) for c in r] for r in t["rows"]]})
        elif "diagram" in bl:
            d = bl["diagram"]
            if d["type"] == "flow":
                out.append({"k": "a", "x": [[d["title"] + ": ", 1], [" → ".join(d["steps"]), 0]]})
            elif d["type"] == "timeline":
                out.append({"k": "t", "h": [[["Date", 1]], [[d["title"], 1]]], "r": [[[[e[0], 1]], runs_of(e[1])] for e in d["events"]]})
            else:
                out.append({"k": "b", "x": [[d["title"] + ": ", 1], [d.get("root", ""), 0]]})
                for br in d.get("branches", []):
                    out.append({"k": "s", "x": [[br["t"], 1]] + ([[": " + "; ".join(br.get("items", [])), 0]] if br.get("items") else [])})
    return out


def asset():
    """app/src/group2/assets/revnotes.json: {"b:r": blocks} - the app's short notes for each section."""
    got = {}
    for f in glob.glob(f"{D}/*.secs.json"):
        j = os.path.basename(f)[:-10]
        if not dense(j) and check(j, quiet=True):
            got.update(load(j))
    out = {k: app_blocks(v["blocks"]) for k, v in got.items()}
    W = lambda p, d: open(p, "w").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))
    W(f"{G}/revnotes.json", out)
    print(len(out), "sections ->", f"{G}/revnotes.json", round(os.path.getsize(f"{G}/revnotes.json") / 1e6, 2), "MB")


if __name__ == "__main__":
    c = sys.argv[1]
    if c == "export": export(sys.argv[2], sys.argv[3:] or None)
    elif c == "check": sys.exit(0 if all([check(j) for j in sys.argv[2:]]) else 1)
    elif c == "build": build(sys.argv[2:] or None)
    elif c == "pdf": pdf(*sys.argv[2:])
    elif c == "asset": asset()
