#!/usr/bin/env python3
"""Group 2 study atlas as a PDF (owner, 17 Dec 2026): every map in the app's Map tab drawn as an atlas page, with a
numbered key that says what the Group 2 notes say about each place and how many MCQs and real exam PYQs name it.

Everything comes from the app's own assets (built by tools/map_build.py and tools/atlas_build.py from open data):
  map.json    boundaries (india-maps-data, Natural Earth), plate boundaries (PB2002), the places of every map layer
              (GeoNames, Wikidata, Natural Earth) with the notes' lines (f) and the MCQs (q) that name them
  atlas.json  relief (ETOPO1, NOAA), lakes, glaciers and rivers (Natural Earth), political colours
  mcq1-6.json the MCQs, so a PYQ (an MCQ with an exam source) can be told from the app's own practice MCQs

    python3 tools/atlas_pdf.py [out=docs/APPSC-Group2-Atlas.pdf] [assets=app/src/group2/assets]
"""
import collections, io, json, math, os, re, sys

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.collections import LineCollection, PatchCollection
from matplotlib.patches import Circle, PathPatch, Polygon as MPoly
from matplotlib.path import Path
import matplotlib.patheffects as pe
from PIL import Image as PILImage
from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (CondPageBreak, Flowable, Image, KeepTogether, PageBreak, Paragraph, SimpleDocTemplate,
                                Spacer, Table, TableStyle)

OUT = sys.argv[1] if len(sys.argv) > 1 else "docs/APPSC-Group2-Atlas.pdf"
A = sys.argv[2] if len(sys.argv) > 2 else "app/src/group2/assets"
J = lambda p: json.load(open(p, encoding="utf8"))
M = J(f"{A}/map.json")
M["layers"] = [L for L in M["layers"] if not L["id"].startswith("f_")]  # the app's by-feature copies (map_features.py)
AT = J(f"{A}/atlas.json")
Q = {}
for k in range(1, 7):
    for rows in J(f"{A}/mcq{k}.json")["rows"].values():
        for r in rows:
            Q[r["id"]] = r
NOT_PYQ = {"app", "rocket", "ca", "?", ""}


def is_pyq(qid):
    s = (Q.get(qid) or {}).get("src") or "?"
    return s not in NOT_PYQ


def years(qids):
    ys = sorted({int(y) for q in qids if is_pyq(q) for y in re.findall(r"\b(19[89]\d|20[0-2]\d)\b", Q[q].get("src", ""))})
    return ys


# ---------------------------------------------------------------- colours (the app's Map tab)
LOWLAND, DEEP1, DEEP2, SHELF, LAKE = "#A9CF8E", "#A8CCE8", "#86B3DC", "#CFE5F4", "#7DB8E3"
HEIGHT = {200: "#D3E29C", 500: "#F1E2A4", 1000: "#E8C07F", 2000: "#CD955E", 3000: "#A6683F", 4500: "#EDE9E4"}
PALETTE = ["#F6D7A7", "#C9E4C5", "#F7C6C7", "#C7D8F0", "#E8D4F2", "#FCE9A9", "#CDEBE4", "#F2D0B4"]
LAND, NEIGHBOUR, BORDER, DISTRICT, REGION, RIVER = "#F7F3EA", "#EDE8DD", "#9C9384", "#CBBFAE", "#E07A2E", "#2B7BB9"
SEA_PLAIN = "#DCEBF6"
KIND = {"capital": "#B42318", "hq": "#B42318", "city": "#7A2E8E", "peak": "#6D3B1F", "pass": "#6B2D8C",
        "range": "#8A5A2B", "plateau": "#9A6B1F", "plain": "#4F7A28", "desert": "#B7791F", "sea": "#1F5C99",
        "river": "#1F6FB0", "lake": "#1F6FB0", "glacier": "#3B82B8", "island": "#0F766E", "site": "#9F1239",
        "park": "#166534"}
BOX = {"IN": (66.0, 5.5, 98.5, 37.5), "AP": (76.6, 12.5, 84.9, 19.3), "W": (-180.0, -60.0, 180.0, 84.0)}
SPLIT = {  # big layers are shown a region at a time (first box that holds a place wins; the rest: the whole map)
    "W": [("South Asia and the Indian Ocean", (55.0, -12.0, 105.0, 38.0)),
          ("Europe", (-25.0, 34.0, 45.0, 72.0)),
          ("West and Central Asia, Russia", (25.0, 10.0, 110.0, 78.0)),
          ("East and South-East Asia", (90.0, -12.0, 150.0, 55.0)),
          ("Australia, New Zealand and the Pacific", (105.0, -50.0, 180.0, 0.0)),
          ("Africa", (-25.0, -40.0, 55.0, 38.0)),
          ("North and Central America", (-170.0, 5.0, -50.0, 84.0)),
          ("South America", (-95.0, -60.0, -30.0, 15.0))],
}
SPLIT_AT = 45

# ---------------------------------------------------------------- fonts and styles
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
pdfmetrics.registerFont(TTFont("DV", FONT))
pdfmetrics.registerFont(TTFont("DVB", FONT.replace("DejaVuSans", "DejaVuSans-Bold")))
plt.rcParams["font.family"] = "DejaVu Sans"
NAVY = colors.HexColor("#1B2A4A")
ST = {
    "h0": ParagraphStyle("h0", fontName="DVB", fontSize=26, leading=32, textColor=NAVY, alignment=TA_CENTER),
    "h1": ParagraphStyle("h1", fontName="DVB", fontSize=16, leading=20, textColor=NAVY, spaceAfter=2),
    "grp": ParagraphStyle("grp", fontName="DV", fontSize=8.5, leading=11, textColor=colors.HexColor("#5A6B88")),
    "p": ParagraphStyle("p", fontName="DV", fontSize=9, leading=12.5),
    "pc": ParagraphStyle("pc", fontName="DV", fontSize=10.5, leading=15, alignment=TA_CENTER),
    "c": ParagraphStyle("c", fontName="DV", fontSize=7, leading=8.6),
    "cb": ParagraphStyle("cb", fontName="DVB", fontSize=7, leading=8.6),
    "small": ParagraphStyle("small", fontName="DV", fontSize=7.5, leading=10, textColor=colors.HexColor("#555555")),
}


def esc(s):
    s = re.sub(r"\*\*(.+?)\*\*", r"\1", str(s))
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def cut(s, n):
    s = re.sub(r"\s+", " ", re.sub(r"\*\*(.+?)\*\*", r"\1", s)).strip()
    return s if len(s) <= n else s[:n - 1].rsplit(" ", 1)[0] + "…"


# ---------------------------------------------------------------- drawing
def rings_path(rings):
    verts, codes = [], []
    for r in rings:
        if len(r) < 3:
            continue
        verts += r + [r[0]]
        codes += [Path.MOVETO] + [Path.LINETO] * (len(r) - 1) + [Path.CLOSEPOLY]
    return Path(verts, codes) if verts else None


def flat_rings(flat):
    return [[(f[i], f[i + 1]) for i in range(0, len(f) - 1, 2)] for f in flat]


def fill(ax, rings, color, z, alpha=1.0, edge="none", lw=0):
    p = rings_path(rings)
    if p is not None:
        ax.add_patch(PathPatch(p, facecolor=color, edgecolor=edge, lw=lw, zorder=z, alpha=alpha))


def outline(ax, rings, color, lw, z, alpha=1.0, ls="-"):
    segs = [r + [r[0]] for r in rings if len(r) > 1]
    ax.add_collection(LineCollection(segs, colors=color, linewidths=lw, zorder=z, alpha=alpha, linestyles=ls))


SHAPES = {k: [(s["n"], s["p"]) for s in M[k]] for k in ("states", "districts", "countries")}


def base_map(ax, view, box, mode, shade=(), shade_scope=None):
    """mode: physical | political | plain.  shade: state / district names coloured as a region."""
    x0, y0, x1, y1 = box
    rel = AT["relief"]["AP" if view == "AP" else ("W" if view == "W" else "IN")]
    world = view == "W"
    ax.set_facecolor(SHELF if mode == "physical" else SEA_PLAIN)
    if mode == "physical":
        for b in rel["sea"]:
            fill(ax, flat_rings(b["r"]), DEEP2 if b["e"] <= -2000 else DEEP1, 1)
    for n, p in SHAPES["countries"]:
        if mode == "physical":
            c = LOWLAND
        elif mode == "political" and world:
            c = PALETTE[AT["col"]["c"].get(n, 0) % len(PALETTE)]
        else:
            c = LAND if world else NEIGHBOUR
        fill(ax, p, c, 2)
        if mode != "physical":
            outline(ax, p, BORDER, 0.35 if world else 0.5, 6)
    if not world:
        for n, p in SHAPES["states"]:
            if shade_scope == "IN" and n in shade:
                c = REGION
            elif mode == "physical":
                c = LOWLAND
            elif mode == "political" and view != "AP":
                c = PALETTE[AT["col"]["s"].get(n, 0) % len(PALETTE)]
            elif view == "AP":
                c = LAND if n == "Andhra Pradesh" else NEIGHBOUR
            else:
                c = LAND
            fill(ax, p, c, 3, alpha=0.75 if (shade_scope == "IN" and n in shade) else 1)
        if view == "AP":
            for n, p in SHAPES["districts"]:
                if shade_scope == "AP" and n in shade:
                    fill(ax, p, REGION, 4, alpha=0.75)
                elif mode == "political":
                    fill(ax, p, PALETTE[AT["col"]["d"].get(n, 0) % len(PALETTE)], 4)
    if mode == "physical":
        for b in rel["land"]:
            fill(ax, flat_rings(b["r"]), HEIGHT.get(b["e"], LOWLAND), 5)
        fill(ax, flat_rings(rel["ice"]), "#FFFFFF", 5.5, alpha=0.9)
    if mode != "plain" or True:
        fill(ax, flat_rings(rel["lakes"]), LAKE, 5.6)
    if mode == "physical":
        ax.add_collection(LineCollection(flat_rings(rel["rivers"]), colors=RIVER, linewidths=0.45, alpha=0.7, zorder=5.7))
        for n, p in SHAPES["countries"]:
            outline(ax, p, "#665544", 0.4, 6, alpha=0.6)
    if not world:
        for n, p in SHAPES["states"]:
            outline(ax, p, "#665544" if mode == "physical" else BORDER, 0.55 if view != "AP" else 0.8, 6.2,
                    alpha=0.7 if mode == "physical" else 1)
        if view == "AP":
            for n, p in SHAPES["districts"]:
                outline(ax, p, BORDER if mode == "political" else DISTRICT, 0.45, 6.1)
    # graticule and the key lines
    step = 30 if world else (5 if (x1 - x0) > 14 else 1)
    for gx in range(int(math.floor(x0 / step) * step), int(x1) + 1, step):
        ax.plot([gx, gx], [y0, y1], color="#506070", lw=0.3, alpha=0.35, ls=(0, (3, 3)), zorder=7)
    for gy in range(int(math.floor(y0 / step) * step), int(y1) + 1, step):
        ax.plot([x0, x1], [gy, gy], color="#506070", lw=0.3, alpha=0.35, ls=(0, (3, 3)), zorder=7)
    keyl = [(23.44, "Tropic of Cancer", "#C2410C")]
    if world:
        keyl += [(0, "Equator", "#B91C1C"), (-23.44, "Tropic of Capricorn", "#C2410C"), (66.56, "Arctic Circle", "#2563EB")]
    for gy, name, c in keyl:
        if y0 < gy < y1:
            ax.plot([x0, x1], [gy, gy], color=c, lw=0.7, ls=(0, (6, 4)), zorder=7.5, alpha=0.8)
            ax.text(x0 + (x1 - x0) * 0.005, gy + (y1 - y0) * 0.006, name, fontsize=5, color=c, zorder=8)
    if view == "IN" and x0 < 82.5 < x1:
        ax.plot([82.5, 82.5], [y0, y1], color="#7C3AED", lw=0.6, ls=(0, (6, 4)), zorder=7.5, alpha=0.7)
        ax.text(82.6, y0 + (y1 - y0) * 0.01, "82°30′E (IST)", fontsize=5, color="#7C3AED", zorder=8)
    ax.set_xlim(x0, x1)
    ax.set_ylim(y0, y1)
    whole = world and (x1 - x0) > 300
    ax.set_aspect(1.0 if whole else 1.0 / math.cos(math.radians(min(60, abs((y0 + y1) / 2)))))
    ax.tick_params(labelsize=5, length=2, pad=1)
    ax.xaxis.set_major_formatter(plt.FuncFormatter(lambda v, _: f"{abs(v):g}°{'E' if v >= 0 else 'W'}"))
    ax.yaxis.set_major_formatter(plt.FuncFormatter(lambda v, _: f"{abs(v):g}°{'N' if v >= 0 else 'S'}"))
    for s in ax.spines.values():
        s.set_color("#888888")
        s.set_linewidth(0.6)


HALO = [pe.withStroke(linewidth=1.6, foreground="white")]


def line_anchor(ln, box):
    pts = [p for seg in ln for p in seg if box[0] <= p[0] <= box[2] and box[1] <= p[1] <= box[3]]
    if not pts:
        pts = [p for seg in ln for p in seg]
    return pts[len(pts) // 2]


class Labels:
    """Greedy label placement in display space: a name is tried right, left, above, below its point and dropped
    only if every spot hits a name already placed (the numbered key still lists it)."""
    def __init__(self, ax):
        self.ax, self.boxes = ax, []
        ax.figure.canvas.draw()
        self.r = ax.figure.canvas.get_renderer()

    def hit(self, bb):
        return any(not (bb.x1 < b.x0 or bb.x0 > b.x1 or bb.y1 < b.y0 or bb.y0 > b.y1) for b in self.boxes)

    def block(self, x, y, rad=4.5):
        px, py = self.ax.transData.transform((x, y))
        from matplotlib.transforms import Bbox
        self.boxes.append(Bbox([[px - rad, py - rad], [px + rad, py + rad]]))

    def put(self, x, y, text, force=False, offs=((7, 0, "left", "center"), (-7, 0, "right", "center"),
                                                 (0, 7, "center", "bottom"), (0, -7, "center", "top")), **kw):
        axbb = self.ax.get_window_extent(self.r)
        for dx, dy, ha, va in offs:
            t = self.ax.annotate(text, (x, y), xytext=(dx * 0.75, dy * 0.75), textcoords="offset points", ha=ha, va=va,
                                 annotation_clip=True, **kw)
            bb = t.get_window_extent(self.r).expanded(1.04, 1.1)
            inside = axbb.x0 <= bb.x0 and bb.x1 <= axbb.x1 and axbb.y0 <= bb.y0 and bb.y1 <= axbb.y1
            if inside and (force or not self.hit(bb)):
                self.boxes.append(bb)
                return True
            t.remove()
        return False


def area_names(ax, lab, view, box, mode, items):
    """School-atlas area names: states (or AP districts, or countries) in spaced capitals."""
    x0, y0, x1, y1 = box
    world = view == "W"
    key = "c" if world else ("d" if view == "AP" else "s")
    big = (x1 - x0) > 100
    fs = 4.6 if world and big else (5.6 if world else (6.0 if view == "AP" else 5.4))
    col = "#5B5346" if mode != "physical" else "#3D3427"
    for n, (x, y) in sorted(AT["lab"][key].items(), key=lambda kv: kv[0]):
        if not (x0 < x < x1 and y0 < y < y1):
            continue
        if world and big and n not in BIG_COUNTRIES:
            continue
        name = SHORT.get(n, n)
        lab.put(x, y, name.upper(), offs=((0, 0, "center", "center"),), fontsize=fs, color=col, alpha=0.85,
                zorder=8.5, path_effects=[pe.withStroke(linewidth=1.2, foreground="white", alpha=0.7)])
    if view == "AP":
        for n, (x, y) in AT["lab"]["s"].items():
            if n != "Andhra Pradesh" and x0 < x < x1 and y0 < y < y1:
                lab.put(x, y, n.upper(), offs=((0, 0, "center", "center"),), fontsize=6.4, color="#8A8170", zorder=8.4)
    # seas, in the open water
    for n, (x, y) in SEAS.get(view, {}).items():
        if x0 < x < x1 and y0 < y < y1:
            lab.put(x, y, n, offs=((0, 0, "center", "center"),), fontsize=6.8 if not big else 5.6, color="#1F5C99",
                    style="italic", zorder=8.4, alpha=0.9)


SHORT = {"Dadra and Nagar Haveli and Daman and Diu": "DNH & DD", "Andaman and Nicobar Islands": "Andaman & Nicobar",
         "Sri Potti Sriramulu Nellore": "SPS Nellore", "Alluri Sitharama Raju": "ASR", "Parvathipuram Manyam":
         "Parvathipuram Manyam", "Jammu and Kashmir": "Jammu & Kashmir", "Democratic Republic of the Congo": "DR Congo",
         "Central African Republic": "C. African Rep.", "United States of America": "USA",
         "Bosnia and Herzegovina": "Bosnia", "United Arab Emirates": "UAE", "United Kingdom": "UK"}
BIG_COUNTRIES = {"Russia", "Canada", "United States of America", "Brazil", "China", "India", "Australia", "Argentina",
                 "Kazakhstan", "Algeria", "Democratic Republic of the Congo", "Saudi Arabia", "Mexico", "Indonesia",
                 "Sudan", "Libya", "Iran", "Mongolia", "Peru", "Chad", "Niger", "Angola", "Mali", "South Africa",
                 "Colombia", "Ethiopia", "Bolivia", "Egypt", "Nigeria", "Pakistan", "Turkey", "Greenland", "Antarctica",
                 "Venezuela", "Tanzania", "Kenya", "Namibia", "Myanmar", "Afghanistan", "France", "Spain", "Ukraine",
                 "Sweden", "Japan", "Thailand", "Iraq", "Somalia", "Madagascar", "Chile", "Zambia", "Mozambique"}
SEAS = {"IN": {"ARABIAN SEA": (65.8 + 2.5, 15.0), "BAY OF BENGAL": (88.5, 15.5), "INDIAN OCEAN": (80.0, 6.5),
               "Lakshadweep Sea": (74.0, 9.2), "Andaman Sea": (95.5, 11.5)},
        "AP": {"BAY OF BENGAL": (83.0, 14.8)},
        "W": {"PACIFIC OCEAN": (-150.0, 5.0), "ATLANTIC OCEAN": (-35.0, 15.0), "INDIAN OCEAN": (78.0, -25.0),
              "SOUTHERN OCEAN": (20.0, -55.0), "ARCTIC OCEAN": (0.0, 80.0), "PACIFIC  OCEAN": (165.0, 15.0)}}


def mark_items(ax, items, box, names=True, view="IN", mode="plain"):
    """School-atlas style: every place drawn by its kind with its name beside it; rivers and lines in their colour
    with the name in italics along them. The small number ties it to the key below the map."""
    lab = Labels(ax)
    pts = []
    for no, it in items:
        if it["t"] == "l":
            c = it.get("c") or (KIND.get(it.get("y")) or RIVER)
            segs = [[tuple(p) for p in s] for s in it["ln"]]
            ax.add_collection(LineCollection(segs, colors=c, linewidths=1.3, zorder=9, alpha=0.9))
            if it.get("ar"):
                s = max(segs, key=len)
                if len(s) >= 2:
                    ax.annotate("", xy=s[-1], xytext=s[-2], zorder=9,
                                arrowprops=dict(arrowstyle="-|>", color=c, lw=1.2, mutation_scale=8))
            x, y = line_anchor(it["ln"], box)
            pts.append((no, it, x, y, c, "line"))
        elif "ll" in it:
            x, y = it["ll"]
            if not (box[0] <= x <= box[2] and box[1] <= y <= box[3]):
                continue
            y_ = it.get("y")
            c = KIND.get(y_, "#C2410C")
            if y_ in ("capital", "hq"):
                ax.plot([x], [y], marker="s" if y_ == "hq" else "*", ms=6.5 if y_ == "capital" else 4,
                        mfc="#C62828", mec="white", mew=0.5, zorder=10)
            elif y_ == "peak":
                ax.plot([x], [y], marker="^", ms=4.5, mfc="#6D3B1F", mec="white", mew=0.4, zorder=10)
            elif y_ == "pass":
                ax.plot([x], [y], marker="x", ms=4.2, mec="#6B2D8C", mew=1.3, zorder=10)
            elif y_ in ("range", "plateau", "plain", "desert", "sea", "river", "lake", "glacier", "island"):
                ax.plot([x], [y], marker="o", ms=2.2, mfc=c, mec=c, zorder=10, alpha=0.8)
            else:
                ax.plot([x], [y], marker="o", ms=3.6, mfc=c, mec="white", mew=0.5, zorder=10)
            lab.block(x, y)
            pts.append((no, it, x, y, c, y_))
    area_names(ax, lab, view, box, mode, items)
    halo = [pe.withStroke(linewidth=1.5, foreground="white", alpha=0.9)]
    dropped = 0
    for no, it, x, y, c, y_ in pts:
        name = cut(it["n"], 30)
        kw = dict(fontsize=5.6, color="#1D1D1D", zorder=11, path_effects=halo)
        if y_ in ("range", "plateau", "plain", "desert"):
            kw.update(color="#6A4520", style="italic", fontsize=5.8)
        elif y_ in ("sea", "river", "lake", "glacier", "line"):
            kw.update(color=c if y_ == "line" else "#1F5C99", style="italic", fontsize=5.6)
        elif y_ == "capital":
            kw.update(fontweight="bold", fontsize=5.8)
        elif y_ == "peak":
            kw.update(color="#5A2E12")
            hm = re.search(r"([\d,]{3,6}) ?m\b", it.get("d") or "")
            if hm:
                name += f" {hm.group(1)} m"
        if not lab.put(x, y, f"{name} ({no})", **kw):
            if not lab.put(x, y, f"({no})", force=True, fontsize=5, color=kw["color"], zorder=11, path_effects=halo):
                dropped += 1
    return dropped


def fig_png(fig, dpi=170):
    b = io.BytesIO()
    fig.savefig(b, format="png", dpi=dpi, bbox_inches="tight", pad_inches=0.03)
    plt.close(fig)
    b.seek(0)
    im = PILImage.open(b).convert("RGB")
    o = io.BytesIO()
    im.save(o, format="JPEG", quality=84, optimize=True)
    o.seek(0)
    return o, im.size


def img_flow(buf, size, maxw, maxh):
    w, h = size
    s = min(maxw / w, maxh / h)
    return Image(buf, width=w * s, height=h * s)


def in_box(it, b):
    if it["t"] == "l":
        x, y = line_anchor(it["ln"], (-999, -999, 999, 999))
    elif "ll" in it:
        x, y = it["ll"]
    else:
        return False
    return b[0] <= x <= b[2] and b[1] <= y <= b[3]


L_PLATES = [False]


def render_map(view, box, mode, items, title=None):
    w = 7.2
    if view == "W" and box[2] - box[0] > 300:
        h = w * (box[3] - box[1]) / (box[2] - box[0]) + 0.3
    else:
        h = w * (box[3] - box[1]) / ((box[2] - box[0]) * math.cos(math.radians(min(60, abs(box[1] + box[3]) / 2)))) + 0.3
    if h > 10.2:
        w, h = w * 10.2 / h, 10.2
    fig, ax = plt.subplots(figsize=(w, h))
    base_map(ax, view, box, mode)
    if L_PLATES[0]:
        ax.add_collection(LineCollection([[tuple(p) for p in s] for s in M["plates"]], colors="#C62828",
                                         linewidths=0.9, zorder=8))
    mark_items(ax, items, box, view=view, mode=mode)
    return fig, ax


# ---------------------------------------------------------------- page pieces
class Mark(Flowable):
    """Zero-size flowable that records the page it lands on."""
    def __init__(self, key, book):
        super().__init__()
        self.key, self.book = key, book
        self.width = self.height = 0

    def draw(self):
        self.book[self.key] = self.canv.getPageNumber()


def counts(it):
    q = it.get("q") or []
    return len(q), sum(1 for x in q if is_pyq(x))


def fold(x):
    return re.sub(r"[^a-z0-9]+", " ", (x or "").lower()).strip()


def note_line(it):
    """The notes line most about this place: its name at the start, the kind of place in it, not too long."""
    f = it.get("f") or []
    if not f:
        return ""
    names = [fold(n) for n in re.split(r"[()/,]", it["n"]) if len(fold(n)) > 2] or [fold(it["n"])]
    kind = [w for w in fold((it.get("d") or "") + " " + (it.get("y") or "")).split() if len(w) > 3]

    def score(t):
        ft = fold(t)
        head = fold(re.split(r"[·:–]", t)[0])
        sc = 0
        sc += 4 if any(n and n in head for n in names) else (1 if any(n and n in ft for n in names) else -3)
        sc += sum(1 for w in kind if w in ft)
        sc -= len(t) / 200
        return sc
    return cut(max((x[0] for x in f), key=score), 175)


def kind_text(it):
    return it.get("d") or (it.get("y") or "").capitalize()


def key_table(rows, region=False):
    head = ["No", "Place", "What it is", "What your notes say", "MCQs", "PYQs"] if not region else \
        ["No", "Shaded", "States / districts", "What your notes say", "MCQs", "PYQs"]
    data = [[Paragraph(h, ST["cb"]) for h in head]]
    for no, it in rows:
        nm, npyq = counts(it)
        ys = years(it.get("q") or [])
        py = f"{npyq}" + (f"<br/><font size=5.5 color='#666666'>{ys[0]}–{ys[-1]}</font>" if len(ys) > 1 else
                          (f"<br/><font size=5.5 color='#666666'>{ys[0]}</font>" if ys else ""))
        mid = ", ".join(it.get("reg") or []) or "—" if region else kind_text(it)
        data.append([Paragraph(str(no), ST["cb"]), Paragraph(esc(it["n"]), ST["cb"]),
                     Paragraph(esc(cut(mid, 160)), ST["c"]), Paragraph(esc(note_line(it)), ST["c"]),
                     Paragraph(str(nm), ST["c"]), Paragraph(py, ST["c"])])
    cw = [0.8 * cm, 3.1 * cm, 3.3 * cm, 8.3 * cm, 1.1 * cm, 1.6 * cm]
    t = Table(data, colWidths=cw, repeatRows=1)
    t.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, 0), colors.HexColor("#E8ECF5")),
        ("GRID", (0, 0), (-1, -1), 0.3, colors.HexColor("#C8CEDA")),
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, colors.HexColor("#F7F9FC")]),
        ("LEFTPADDING", (0, 0), (-1, -1), 3), ("RIGHTPADDING", (0, 0), (-1, -1), 3),
        ("TOPPADDING", (0, 0), (-1, -1), 1.5), ("BOTTOMPADDING", (0, 0), (-1, -1), 1.5),
    ]))
    return t


def legend_line(mode, view="IN"):
    if mode == "physical":
        sw = lambda c: f"<font color='{c}'>■■</font>"
        return ("Height of land: " + f"{sw(LOWLAND)} 0–200 m  {sw(HEIGHT[200])} 200–500  {sw(HEIGHT[500])} 500–1,000  "
                f"{sw(HEIGHT[1000])} 1,000–2,000  {sw(HEIGHT[2000])} 2,000–3,000  {sw(HEIGHT[3000])} 3,000–4,500  "
                f"{sw('#C9C4BD')} above 4,500 m (snow)   Sea: {sw(SHELF)} 0–200 m  {sw(DEEP1)} 200–2,000  "
                f"{sw(DEEP2)} deeper.   ★ capital  ▲ peak  ✕ pass  — river")
    if view == "AP":
        return "★ capital  ■ district headquarters  ● place   ( ) number in the key"
    return "★ capital  ● place   — line / river   ( ) number in the key"


def map_section(L, book, place_pages):
    story = []
    items = [it for it in L["i"] if it["t"] in ("p", "l")]
    mode = L.get("o") if L.get("o") in ("physical", "political") else "plain"
    view = L["v"]
    head = [Mark(L["id"], book), Paragraph(esc(L["g"]), ST["grp"]), Paragraph(esc(L["t"]), ST["h1"])]
    if L.get("a"):
        a = " ".join(x for x in re.split(r"(?<=\.)\s+", L["a"]) if not re.search(r"\b(Tap|tap|practise|See one)\b", x))
        head.append(Paragraph(esc(a), ST["small"]))
    story += head
    parts = [(None, BOX[view] if view in BOX else None, list(enumerate(items, 1)))]
    if len(items) > SPLIT_AT and view in SPLIT:
        parts, left = [], list(enumerate(items, 1))
        for name, b in SPLIT[view]:
            mine = [(n, it) for n, it in left if in_box(it, b)]
            left = [(n, it) for n, it in left if not in_box(it, b)]
            if mine:
                parts.append((name, b, mine))
        if left:
            parts.append(("Rest of the map", BOX[view], left))
    first = True
    for name, b, rows in parts:
        if not first:
            story.append(PageBreak())
            story.append(Paragraph(esc(L["t"]) + (f" — {esc(name)}" if name else ""), ST["h1"]))
        elif name:
            story.append(Paragraph(f"Part 1: {esc(name)}", ST["grp"]))
        first = False
        # renumber within this part so the map's numbers stay small
        rows = [(i + 1, it) for i, (_, it) in enumerate(rows)]
        L_PLATES[0] = L.get("o") == "plates"
        fig, ax = render_map(view, b, mode, rows)
        buf, size = fig_png(fig)
        story.append(Spacer(1, 3))
        im = img_flow(buf, size, 18.4 * cm, 23.2 * cm)
        story.append(im)
        story.append(Paragraph(legend_line(mode, view), ST["small"]))
        if im.drawHeight > 13.5 * cm:
            story.append(PageBreak())
            story.append(Paragraph(esc(L["t"]) + (f" — {esc(name)}" if name else "") + ": key", ST["grp"]))
        else:
            story.append(Spacer(1, 4))
        story.append(Spacer(1, 3))
        story.append(Mark(L["id"] + "#" + (name or ""), book))
        for _, it in rows:
            place_pages[it["n"]].add(L["id"] + "#" + (name or ""))
        story.append(key_table(rows))
    return story


def region_section(L, book, place_pages):
    story = [Mark(L["id"], book), Paragraph(esc(L["g"]), ST["grp"]), Paragraph(esc(L["t"]), ST["h1"])]
    view = L["v"]
    items = L["i"]
    scope = "AP" if view == "AP" else "IN"
    n = len(items)
    cols = 3 if n > 4 else 2
    rws = math.ceil(n / cols)
    box = BOX[view]
    fig, axs = plt.subplots(rws, cols, figsize=(7.4, 2.75 * rws * (1.0 if view == "IN" else 0.95)))
    axs = [a for row in (axs if rws > 1 else [axs]) for a in (row if cols > 1 else [row])]
    for k, ax in enumerate(axs):
        if k >= n:
            ax.axis("off")
            continue
        it = items[k]
        base_map(ax, view, box, "plain", shade=set(it.get("reg") or []), shade_scope=scope)
        ax.set_xticks([])
        ax.set_yticks([])
        ax.set_title(f"{k + 1}. {cut(it['n'], 34)}", fontsize=7.5, pad=2, color="#1B2A4A", fontweight="bold")
        if not it.get("reg"):
            ax.text(0.5, 0.5, "not shaded –\nsee the key", transform=ax.transAxes, ha="center", va="center",
                    fontsize=6.5, color="#7A2E0E", zorder=20, path_effects=HALO)
    fig.tight_layout(pad=0.4)
    buf, size = fig_png(fig, dpi=150)
    story.append(Spacer(1, 3))
    story.append(img_flow(buf, size, 18.2 * cm, 17.5 * cm))
    story.append(Paragraph("Orange: where the notes put it.", ST["small"]))
    story.append(Spacer(1, 4))
    story.append(Mark(L["id"] + "#", book))
    for it in items:
        place_pages[it["n"]].add(L["id"] + "#")
    story.append(key_table(list(enumerate(items, 1)), region=True))
    return story


def diagram_section(L, book, place_pages):
    story = [Mark(L["id"], book), Paragraph(esc(L["g"]), ST["grp"]), Paragraph(esc(L["t"]), ST["h1"])]
    fig, ax = plt.subplots(figsize=(6.0, 6.6))
    ax.set_facecolor("white")
    for s in L.get("sh", []):
        p = s["p"]
        fc = s.get("f") or "none"
        ec = s.get("s") or "none"
        lw = (s.get("w") or 0.4) * 2.2
        ls = (0, (4, 3)) if s.get("d") else "-"
        if s["k"] == "c":
            ax.add_patch(Circle((p[0], p[1]), s["r"], facecolor=fc, edgecolor=ec, lw=lw, ls=ls))
        elif s["k"] in ("p", "l"):
            pts = [(p[i], p[i + 1]) for i in range(0, len(p) - 1, 2)]
            if len(pts) < 2:
                continue
            if s["k"] == "p":
                ax.add_patch(MPoly(pts, closed=True, facecolor=fc, edgecolor=ec, lw=lw, ls=ls))
            else:
                xs, ys = zip(*pts)
                ax.plot(xs, ys, color=ec if ec != "none" else "#555555", lw=lw, ls=ls)
                if s.get("a"):
                    ax.annotate("", xy=pts[-1], xytext=pts[-2],
                                arrowprops=dict(arrowstyle="-|>", color=ec, lw=lw, mutation_scale=9))
        elif s["k"] == "t":
            ax.text(p[0], p[1], s["t"], fontsize=6.5, color=s.get("s") or "#5A6B88", ha="center", va="center")
    rows = list(enumerate([it for it in L["i"] if "ll" in it], 1))
    for no, it in rows:
        x, y = it["ll"]
        ax.plot([x], [y], marker="o", ms=8, mfc="white", mec="#B42318", mew=1.0, zorder=10)
        ax.text(x, y, str(no), fontsize=5, ha="center", va="center", color="#B42318", zorder=11, fontweight="bold")
        ax.text(x + 2.2, y, cut(it["n"], 24), fontsize=6, va="center", zorder=11, path_effects=HALO)
    ax.set_xlim(-2, 104)
    ax.set_ylim(-122, 2)
    ax.set_aspect(1)
    ax.axis("off")
    buf, size = fig_png(fig, dpi=150)
    story.append(img_flow(buf, size, 13.5 * cm, 13.5 * cm))
    story.append(Spacer(1, 4))
    story.append(Mark(L["id"] + "#", book))
    for _, it in rows:
        place_pages[it["n"]].add(L["id"] + "#")
    story.append(key_table(rows))
    return story


# ---------------------------------------------------------------- the book
# ---------------------------------------------------------------- one map per kind of feature (owner, 17 Dec 2026:
# "ranges separately, passes separately, rivers separately")
PEAK_NAMES = {"kanchenjunga", "nanda devi", "kamet", "guru shikhar", "anamudi", "doddabetta", "mahendragiri",
              "arma konda", "k2", "aconcagua", "denali", "mount everest", "mount elbrus", "mont blanc", "anantagiri"}
REGION_NAME = {"IN": "India", "AP": "Andhra Pradesh", "W": "World"}
# (category key, title, base map, symbol kind)
CATS = {
    "IN": [("capital", "States, union territories and capitals", "political", "capital"),
           ("city", "Cities and towns", "plain", "city"),
           ("range", "Mountain ranges and hills", "physical", "range"),
           ("peak", "Peaks", "physical", "peak"),
           ("pass", "Mountain passes", "physical", "pass"),
           ("glacier", "Glaciers", "physical", "glacier"),
           ("plateau", "Plateaus", "physical", "plateau"),
           ("plain", "Plains, deserts and deltas", "physical", "plain"),
           ("river", "Rivers", "physical", "river"),
           ("source", "River sources and confluences", "physical", "river"),
           ("lake", "Lakes and lagoons", "plain", "lake"),
           ("dam", "Dams, reservoirs, canals and waterfalls", "plain", "lake"),
           ("valley", "Valleys", "physical", None),
           ("sea", "Seas, bays, gulfs, straits and channels", "physical", "sea"),
           ("island", "Islands", "plain", "island"),
           ("extreme", "Extreme points and standard time", "plain", None),
           ("rain", "Rainfall stations (wettest and driest)", "plain", None),
           ("mines", "Mines, oil fields and power plants", "plain", None),
           ("industry", "Industrial centres", "plain", None),
           ("ports", "Major ports", "plain", None),
           ("parks", "National parks, tiger reserves and Ramsar sites", "plain", "park"),
           ("ivc", "Indus Valley sites", "plain", "site"),
           ("ashoka", "Ashokan edicts", "plain", "site"),
           ("buddhist", "Buddhist sites", "plain", "site"),
           ("history", "Historical sites, forts, caves and temples", "plain", "site"),
           ("freedom", "Freedom struggle – key places", "plain", "site")],
    "AP": [("hq", "Districts and headquarters", "political", "hq"),
           ("city", "Cities and towns", "plain", "city"),
           ("range", "Hills and ranges", "physical", "range"),
           ("peak", "Peaks", "physical", "peak"),
           ("river", "Rivers", "physical", "river"),
           ("dam", "Dams, barrages and reservoirs", "plain", "lake"),
           ("lake", "Lakes", "plain", "lake"),
           ("coast", "Coast, islands, ports and deltas", "plain", "island"),
           ("other", "Valleys, caves and gorges", "physical", None),
           ("parks", "National parks, sanctuaries and Ramsar sites", "plain", "park"),
           ("apbuddhist", "Buddhist sites", "plain", "site"),
           ("apdynasties", "Capitals and forts of Andhra's dynasties", "plain", "site"),
           ("aptemples", "Temples, caves and art", "plain", "site"),
           ("apfreedom", "Andhra in the freedom struggle", "plain", "site")],
    "W": [("capital", "Countries and capitals", "political", "capital"),
          ("range", "Mountain ranges and highlands", "physical", "range"),
          ("peak", "Highest peaks", "physical", "peak"),
          ("volcano", "Volcanoes and the Ring of Fire", "plain", "peak"),
          ("plateau", "Plateaus", "physical", "plateau"),
          ("plain", "Plains and grasslands", "physical", "plain"),
          ("desert", "Deserts", "physical", "desert"),
          ("river", "Rivers", "physical", "river"),
          ("lake", "Lakes and inland seas", "plain", "lake"),
          ("sea", "Seas, gulfs and bays", "physical", "sea"),
          ("strait", "Straits and canals", "plain", "sea"),
          ("ocean", "Ocean floor – trenches, ridges and banks", "physical", "sea"),
          ("wcurrents", "Ocean currents – warm and cold", "plain", None),
          ("wwinds", "Pressure belts and planetary winds", "plain", None),
          ("wcyclones", "Cyclones and their local names", "plain", None),
          ("wcoral", "Coral reefs", "plain", None),
          ("wgrid", "Latitudes, longitudes and time", "plain", None)],
}
FIXED = {"location": "extreme", "monsoon": "rain", "mines": "mines", "industry": "industry", "ports": "ports",
         "parks": "parks", "apparks": "parks", "ivc": "ivc", "ashoka": "ashoka", "buddhist": "buddhist",
         "mcq_history": "history", "freedom": "freedom", "apbuddhist": "apbuddhist", "apdynasties": "apdynasties",
         "aptemples": "aptemples", "apfreedom": "apfreedom", "wcurrents": "wcurrents", "wwinds": "wwinds",
         "wcyclones": "wcyclones", "wcoral": "wcoral", "wgrid": "wgrid", "wocean": "ocean", "wplates": "volcano",
         "mcq_cities": "city", "mcq_cities_ap": "city", "mcq_parks": "parks", "apdistricts": "city"}


def category(L, it):
    lid, n, y = L["id"], fold(it["n"]), it.get("y")
    if lid in FIXED:
        return FIXED[lid]
    if n in ("drakensberg",):
        return "range"
    if n in ("llanos",):
        return "plain"
    if re.search(r"\b(gulf|bay)\b", n) and L["v"] != "W":
        return "sea"
    if n in ("pichola", "harike wetland"):
        return "lake"
    if re.search(r"\b(canal|hundru|falls|waterfall)\b", n):
        return "dam"
    if (re.search(r"\bvalley\b", n) or n == "neora") and L["v"] == "IN":
        return "valley"
    if lid in ("himrivers", "penrivers", "aprivers") and it["t"] == "p":
        return "dam" if lid == "aprivers" else "source"
    if re.search(r"\b(dam|barrage|reservoir|sagar|falls|anicut)\b", n):
        return "dam"
    if y in ("capital", "hq", "city"):
        return y
    if y == "lake" and L["v"] != "W" and re.search(r"\b(lake|lagoon|tso|sar|tal|jheel)\b", n) is None and lid == "mcq_water":
        return "dam"
    if L["v"] == "W" and y is None and lid == "wwater":
        if it["t"] == "l":
            return "river"
        if re.search(r"\b(strait|canal|bab|bosphorus|dardanelles|channel)\b", n):
            return "strait"
        return "lake"
    if re.search(r"\b(la|pass)\b$", n) or y == "pass":
        return "pass"
    if n in PEAK_NAMES or y == "peak" or n.startswith("mount "):
        return "peak"
    if "glacier" in n or y == "glacier":
        return "glacier" if L["v"] != "W" else "range"
    if y == "river" or (it["t"] == "l"):
        return "river"
    if re.search(r"\b(plateau|highlands|knot)\b", n) or y == "plateau":
        return "plateau"
    if re.search(r"\b(desert|sahara)\b", n) or y == "desert":
        return "desert" if L["v"] == "W" else "plain"
    if re.search(r"\b(prairies|pampas|plain|rann|sundarbans|steppes?)\b", n) or y == "plain":
        return "plain"
    if re.search(r"\b(range|hills?|ghats|mountains|andes|alps|konda)\b", n) or y == "range":
        return "range"
    if y == "lake" or re.search(r"\blake\b", n):
        return "lake"
    if y == "island" or re.search(r"\b(island|majuli)\b", n):
        return "coast" if L["v"] == "AP" else "island"
    if y == "sea":
        return "sea"
    if L["v"] == "AP" and re.search(r"\b(sriharikota|kakinada|machilipatnam)\b", n):
        return "coast"
    if L["v"] == "AP":
        return "other"
    return None


def build_layers():
    groups = collections.OrderedDict()
    for L in M["layers"]:
        if L["v"] == "D" or L["k"] == "regions" or L["id"].startswith("s_"):
            continue
        view = "AP" if L["v"] == "AP" else ("W" if L["v"] == "W" else "IN")
        for it in L["i"]:
            if it["t"] not in ("p", "l"):
                continue
            c = category(L, it)
            if c is None:
                print("unsorted:", L["id"], it["n"], file=sys.stderr)
                continue
            key = fold(it["n"]).replace(" ", "")
            g = groups.setdefault((view, c), collections.OrderedDict())
            if key in g:
                old = g[key]
                if "ln" in it and "ln" not in old:
                    it2 = dict(it)
                    it2["q"] = list(dict.fromkeys((old.get("q") or []) + (it.get("q") or [])))
                    it2["f"] = (it.get("f") or []) + (old.get("f") or [])
                    g[key] = it2
                else:
                    old["q"] = list(dict.fromkeys((old.get("q") or []) + (it.get("q") or [])))
                    old["f"] = (old.get("f") or []) + (it.get("f") or [])
                    old.setdefault("d", it.get("d"))
            else:
                g[key] = dict(it)
    regions = {L["id"]: L for L in M["layers"] if L["k"] == "regions"}
    after = {"IN": ["rainfall", "soils", "vegetation", "minerals", "crops"],
             "AP": ["apclimate", "apsoils", "apminerals", "apcrops", "aptribes"]}
    out = []
    for view in ("IN", "AP", "W"):
        for c, title, base, kind in CATS[view]:
            items = list(groups.get((view, c), {}).values())
            if not items:
                continue
            for it in items:
                if kind and it["t"] == "p":
                    it["y"] = kind if it.get("y") not in ("capital", "hq") or kind in ("capital", "hq") else it["y"]
            items.sort(key=lambda it: (it.get("ll") or line_anchor(it["ln"], (-999, -999, 999, 999)))[1] * -1
                       if view != "W" else 0)
            src = next((L for L in M["layers"] if FIXED.get(L["id"]) == c and (L["v"] == view or view == "IN")), None)
            out.append({"id": f"{view}_{c}", "g": REGION_NAME[view], "t": f"{REGION_NAME[view]} – {title}",
                        "v": view, "o": "plates" if c == "volcano" else base, "k": "places", "i": items,
                        "a": (src or {}).get("a", "") if c in ("wcurrents", "wwinds", "wcyclones", "wcoral", "wgrid", "extreme", "rain") else
                        f"{len(items)} {title.lower()} named in your Group 2 notes and PYQs."})
            if view == "IN" and c == "plain":
                pass
        for rid in after.get(view, []):
            L = dict(regions[rid])
            L["g"] = REGION_NAME[view]
            out.append(L)
    # the other subjects' maps (tools/map_subjects.py), as they are
    for L in M["layers"]:
        if L["id"].startswith("s_"):
            out.append(L)
    for L in M["layers"]:
        if L["v"] == "D":
            out.append(L)
    return out


LAYERS = [L for L in build_layers() if not os.environ.get("ONLY") or L["id"] in os.environ["ONLY"].split(",")]


def top_asked():
    best = {}
    for L in LAYERS:
        for it in L["i"]:
            nm, npyq = counts(it)
            k = it["n"]
            if npyq and (k not in best or npyq > best[k][0]):
                best[k] = (npyq, nm, L, it)
    return sorted(best.items(), key=lambda kv: -kv[1][0])[:45]


def sample_pyq(it):
    qs = [Q[q] for q in it.get("q") or [] if is_pyq(q)]
    qs.sort(key=lambda r: -(max([int(y) for y in re.findall(r"\b(20[0-2]\d)\b", r.get("src", ""))] or [0])))
    return qs[0] if qs else None


def build(book, final):
    place_pages = collections.defaultdict(set)
    story = [Spacer(1, 4.5 * cm), Paragraph("APPSC Group 2", ST["h0"]), Spacer(1, 6),
             Paragraph("Study Atlas", ST["h0"]), Spacer(1, 16),
             Paragraph("India · Andhra Pradesh · World — every place your Group 2 notes and PYQs name, on open map data",
                       ST["pc"]), Spacer(1, 1.2 * cm)]
    nplaces = sum(len(L["i"]) for L in LAYERS)
    story.append(Paragraph(
        f"{len(LAYERS)} maps and diagrams · {nplaces:,} places, rivers and regions. Each map has a numbered key: what "
        "the place is, the line your notes give about it, how many MCQs in the app name it, and how many of those are "
        "real exam PYQs (with the years they were asked).", ST["pc"]))
    story.append(Spacer(1, 1.5 * cm))
    story.append(Paragraph(
        "Map data: boundaries and AP districts (2022) – india-maps-data; countries, rivers, lakes, glaciers – Natural "
        "Earth (public domain); relief and sea depth – ETOPO1 (NOAA); places – GeoNames (CC BY 4.0) and Wikidata (CC0); "
        "plate boundaries – PB2002 (Bird 2003, ODC-BY). International boundaries as in the source data; India's "
        "outline follows the Survey of India claim where the source gives it. Not an authoritative boundary map.",
        ST["small"]))
    story.append(PageBreak())
    # contents
    story.append(Paragraph("Contents", ST["h1"]))
    rows, g = [], None
    for L in LAYERS:
        if L["g"] != g:
            g = L["g"]
            rows.append([Paragraph(f"<b>{esc(g)}</b>", ST["c"]), ""])
        rows.append([Paragraph("&nbsp;&nbsp;&nbsp;" + esc(L["t"]), ST["c"]),
                     Paragraph(str(book.get(L["id"], "000")), ST["c"])])
    rows.append([Paragraph("<b>Places most asked in PYQs</b>", ST["c"]), Paragraph(str(book.get("_top", "000")), ST["c"])])
    rows.append([Paragraph("<b>Index of places</b>", ST["c"]), Paragraph(str(book.get("_index", "000")), ST["c"])])
    half = (len(rows) + 1) // 2
    L1, L2 = rows[:half], rows[half:] + [["", ""]] * (half - len(rows[half:]))
    t = Table([a + [""] + b for a, b in zip(L1, L2)], colWidths=[7.6 * cm, 0.9 * cm, 0.6 * cm, 7.6 * cm, 0.9 * cm])
    t.setStyle(TableStyle([("VALIGN", (0, 0), (-1, -1), "TOP"), ("TOPPADDING", (0, 0), (-1, -1), 0.6),
                           ("BOTTOMPADDING", (0, 0), (-1, -1), 0.6), ("LEFTPADDING", (0, 0), (-1, -1), 1)]))
    story.append(t)
    story.append(Spacer(1, 8))
    story.append(Paragraph(
        "How to read a key: <b>MCQs</b> = questions in the app that name the place; <b>PYQs</b> = those that came "
        "from a real exam (APPSC Group 1/2/3, other APPSC posts, other state PSCs), with the first and last year asked. "
        "Big maps (India physical, the world maps) are split into regions so the numbers stay readable.", ST["small"]))
    story.append(PageBreak())
    for L in LAYERS:
        if L["v"] == "D":
            story += diagram_section(L, book, place_pages)
        elif L["k"] == "regions":
            story += region_section(L, book, place_pages)
        else:
            story += map_section(L, book, place_pages)
        story.append(PageBreak())
    # most asked
    story.append(Mark("_top", book))
    story.append(Paragraph("Places most asked in PYQs", ST["h1"]))
    story.append(Paragraph("The places on these maps that real exam questions name most often, each with the most "
                           "recent such question.", ST["small"]))
    story.append(Spacer(1, 4))
    data = [[Paragraph(h, ST["cb"]) for h in ("Place", "PYQs", "Map (page)", "A recent PYQ that names it")]]
    for name, (npyq, nm, L, it) in top_asked():
        s = sample_pyq(it)
        qtxt = (cut(s["s"], 150) + f" <font color='#666666'>({esc(cut(s.get('src', ''), 60))})</font>") if s else ""
        data.append([Paragraph(f"<b>{esc(name)}</b>", ST["c"]), Paragraph(str(npyq), ST["c"]),
                     Paragraph(f"{esc(cut(L['t'], 40))} ({book.get(L['id'], '000')})", ST["c"]),
                     Paragraph(qtxt if s is None else esc(cut(s["s"], 150)) +
                               f" <font color='#666666'>({esc(cut(s.get('src', ''), 60))})</font>", ST["c"])])
    t = Table(data, colWidths=[3.0 * cm, 1.0 * cm, 4.2 * cm, 10.0 * cm], repeatRows=1)
    t.setStyle(TableStyle([("BACKGROUND", (0, 0), (-1, 0), colors.HexColor("#E8ECF5")),
                           ("GRID", (0, 0), (-1, -1), 0.3, colors.HexColor("#C8CEDA")),
                           ("VALIGN", (0, 0), (-1, -1), "TOP"),
                           ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, colors.HexColor("#F7F9FC")])]))
    story.append(t)
    story.append(PageBreak())
    # index
    story.append(Mark("_index", book))
    story.append(Paragraph("Index of places", ST["h1"]))
    ent = []
    for name in sorted(place_pages, key=lambda s: re.sub(r"[^a-z0-9 ]", "", s.lower())):
        pages = sorted({book.get(k, 0) for k in place_pages[name]})
        ent.append(Paragraph(f"{esc(name)} <font color='#555555'>{', '.join(str(p) for p in pages)}</font>", ST["c"]))
    ncol = 3
    per = math.ceil(len(ent) / ncol)
    cols_ = [ent[i * per:(i + 1) * per] for i in range(ncol)]
    rows = [[cols_[c][r] if r < len(cols_[c]) else "" for c in range(ncol)] for r in range(per)]
    t = Table(rows, colWidths=[6.1 * cm] * ncol, repeatRows=0)
    t.setStyle(TableStyle([("VALIGN", (0, 0), (-1, -1), "TOP"), ("TOPPADDING", (0, 0), (-1, -1), 0.3),
                           ("BOTTOMPADDING", (0, 0), (-1, -1), 0.3), ("LEFTPADDING", (0, 0), (-1, -1), 1)]))
    story.append(t)

    def foot(c, d):
        n = c.getPageNumber()
        if n > 1:
            c.setFont("DV", 7)
            c.setFillColor(colors.HexColor("#777777"))
            c.drawRightString(A4[0] - 1.3 * cm, 0.8 * cm, f"APPSC Group 2 Study Atlas · {n}")

    doc = SimpleDocTemplate(OUT, pagesize=A4, leftMargin=1.3 * cm, rightMargin=1.3 * cm, topMargin=1.2 * cm,
                            bottomMargin=1.3 * cm, title="APPSC Group 2 Study Atlas", author="APPSC Prep")
    doc.build(story, onFirstPage=foot, onLaterPages=foot)


if __name__ == "__main__":
    book = {}
    build(book, False)
    first = dict(book)
    build(book, True)
    print(OUT, "pages:", max(book.values()), "stable:", first == book)
