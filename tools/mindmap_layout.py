"""Revision mind maps (pilot): outline JSON -> Excalidraw skeleton elements, one scene per page.

    python3 tools/mindmap_layout.py data/mindmap/pilot/b1r1.json out_scenes.json

Outline: {"title","subtitle","pages":[{"title","branches":[{"t","facts":[...]}]}]}
Page 1 is an overview (the section -> each page -> its branches); then one mind map per page: the page title in
the centre, branches to the left and right, each branch's facts stacked under it on a spine.
Rendered to PDF by the Excalidraw renderer (mindmap_render.js).
"""
import json, sys, textwrap

FILLS = ["#a5d8ff", "#b2f2bb", "#ffd8a8", "#d0bfff", "#ffc9c9", "#c3fae8", "#fff3bf", "#eebefa"]
STROKES = ["#1971c2", "#2f9e44", "#e8590c", "#7048e8", "#e03131", "#0c8599", "#f08c00", "#c2255c"]
HAND, CLEAN = 1, 2           # Excalidraw font families: Virgil (hand-drawn), Helvetica
FACT_W, HEAD_W, INDENT, GAP = 430, 340, 30, 10
FS_FACT, FS_HEAD = 20, 24
COL = 170
CHARS = 43                   # characters per line in a fact box at FS_FACT


def wrap(t, n):
    return textwrap.wrap(t, n) or [""]


def box_h(lines, fs):
    return int(len(lines) * fs * 1.3 + 22)


class Scene:
    def __init__(self):
        self.els, self.n = [], 0

    def id(self, p):
        self.n += 1
        return f"{p}{self.n}"

    def rect(self, x, y, w, h, text, fs, fam, fill="#ffffff", stroke="#1e1e1e", sw=2, rough=1, round_=True):
        e = {"type": "rectangle", "id": self.id("r"), "x": x, "y": y, "width": w, "height": h,
             "backgroundColor": fill, "fillStyle": "solid", "strokeColor": stroke, "strokeWidth": sw,
             "roughness": rough, "label": {"text": text, "fontSize": fs, "fontFamily": fam, "strokeColor": "#1e1e1e" if fam == CLEAN else stroke,
                                           "textAlign": "left" if fam == CLEAN else "center"}}
        if round_:
            e["roundness"] = {"type": 3}
        self.els.append(e)
        return e

    def line(self, pts, stroke, sw=2, arrow=False, dashed=False):
        x0, y0 = pts[0]
        e = {"type": "arrow", "id": self.id("a"), "x": x0, "y": y0,
             "points": [[x - x0, y - y0] for x, y in pts], "strokeColor": stroke, "strokeWidth": sw,
             "endArrowhead": "arrow" if arrow else None, "startArrowhead": None, "roughness": 1}
        if dashed:
            e["strokeStyle"] = "dashed"
        self.els.append(e)

    def text(self, x, y, t, fs, fam=HAND, color="#1e1e1e"):
        self.els.append({"type": "text", "id": self.id("t"), "x": x, "y": y, "text": t, "fontSize": fs,
                         "fontFamily": fam, "strokeColor": color})


def branch_size(b):
    head = wrap(b["t"], 26)
    hh = box_h(head, FS_HEAD)
    fh = [box_h(wrap(f, CHARS), FS_FACT) for f in b["facts"]]
    return hh, fh, hh + 14 + sum(fh) + GAP * len(fh)


def mind_map(title, branches, subtitle=""):
    s = Scene()
    sizes = [branch_size(b) for b in branches]
    # balance the two sides by height, keeping the outline's order on each side
    cols, hts = [[], []], [0, 0]
    for i, b in enumerate(branches):
        c = 0 if hts[0] <= hts[1] else 1
        cols[c].append(i)
        hts[c] += sizes[i][2] + 40
    H = max(hts)
    cw, ch = 280, 150
    cx, cy = -cw // 2, H / 2 - ch / 2
    # title on top
    s.text(-len(title) * 40 * 0.55 / 2, -120, title, 40, HAND)
    if subtitle:
        s.text(-len(subtitle) * 22 * 0.55 / 2, -62, subtitle, 22, HAND, "#495057")
    s.els.append({"type": "ellipse", "id": "centre", "x": cx, "y": cy, "width": cw, "height": ch,
                  "backgroundColor": "#fff3bf", "fillStyle": "solid", "strokeColor": "#f08c00", "strokeWidth": 3,
                  "label": {"text": "\n".join(wrap(title, 18)), "fontSize": 26, "fontFamily": HAND}})
    for side, idxs in enumerate(cols):
        y = (H - hts[side]) / 2
        for i in idxs:
            b, (hh, fhs, tot) = branches[i], sizes[i]
            k = i % len(FILLS)
            fill, stroke = FILLS[k], STROKES[k]
            # left side: column ends at -260; right side starts at 260
            if side == 0:
                hx = -COL - HEAD_W - 30
                fx = -COL - FACT_W - INDENT - 30
                spine = hx + HEAD_W - 24
            else:
                hx = COL + 30
                fx = COL + 30 + INDENT
                spine = hx + 24
            s.rect(hx, y, HEAD_W, hh, "\n".join(wrap(b["t"], 26)), FS_HEAD, HAND, fill, stroke, 2)
            # centre -> branch
            sx = cx if side == 0 else cx + cw
            s.line([(sx, cy + ch / 2), ((sx + (hx + HEAD_W if side == 0 else hx)) / 2, y + hh / 2 + (cy + ch / 2 - y - hh / 2) * 0.35),
                    (hx + HEAD_W if side == 0 else hx, y + hh / 2)], stroke, 3, arrow=True)
            fy = y + hh + 14
            first, last = fy, fy
            for f, h in zip(b["facts"], fhs):
                s.rect(fx, fy, FACT_W, h, "\n".join(wrap(f, CHARS)), FS_FACT, CLEAN, "#ffffff", stroke, 1, 0)
                tick_from = spine
                tick_to = fx + FACT_W if side == 0 else fx
                s.line([(tick_from, fy + h / 2), (tick_to, fy + h / 2)], stroke, 1)
                last = fy + h / 2
                fy += h + GAP
            s.line([(spine, y + hh), (spine, last)], stroke, 1)
            y += tot + 40
    return s.els


def build(outline):
    pages = []
    # overview: the section -> each page -> its branch titles
    pages.append(mind_map(outline["title"], [{"t": f"{i + 2}. {p['title']}", "facts": [b["t"] for b in p["branches"]]} for i, p in enumerate(outline["pages"])],
                          outline.get("subtitle", "")))
    for p in outline["pages"]:
        pages.append(mind_map(p["title"], p["branches"], f"{outline['title']}  -  map {len(pages) + 1} of {len(outline['pages']) + 1}"))
    return [{"elements": e} for e in pages]



def cover(subject):
    """A syllabus subject's first page: the subject -> its units -> their syllabus topics."""
    branches = [{"t": f"{u['code']} {u['title']}"[:42], "facts": [ph["text"] if len(ph["text"]) <= 118 else ph["text"][:118].rsplit(" ", 1)[0] + " ..." for ph in u["phrases"]][:9]} for u in subject["units"]]
    return mind_map(subject["title"], branches, f"APPSC Group 2 · {subject['stage']} · {subject['paper']} · {subject['marks']} marks")

if __name__ == "__main__":
    o = json.load(open(sys.argv[1]))
    json.dump(build(o), open(sys.argv[2], "w"), ensure_ascii=False)
    print(len(o["pages"]) + 1, "pages;", sum(len(b["facts"]) for p in o["pages"] for b in p["branches"]), "facts")
