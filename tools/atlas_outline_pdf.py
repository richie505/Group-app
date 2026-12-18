#!/usr/bin/env python3
"""Outline-map practice atlas (owner, 18 Dec 2026): the Study Atlas (tools/atlas_pdf.py) as blank outline maps.

Every map of the atlas, in the same order and split the same way, drawn as a plain outline (borders, sea, rivers
where the map is about rivers) with each place marked only by its number. Under the map: numbered lines to write the
names. Shaded-area maps (soils, crops ...) become blank outlines to shade. Diagrams keep their drawing with numbers
only. All answers are at the back, map by map, with the page of the atlas map that shows them.

    python3 tools/atlas_outline_pdf.py [out=docs/APPSC-Group2-Outline-Atlas.pdf] [assets=app/src/group2/assets]
"""
import math, os, re, sys

OUT = sys.argv[1] if len(sys.argv) > 1 else "docs/APPSC-Group2-Outline-Atlas.pdf"
sys.argv = [sys.argv[0], "/dev/null"] + sys.argv[2:]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import atlas_pdf as A  # noqa: E402

import matplotlib.pyplot as plt  # noqa: E402
from matplotlib.collections import LineCollection  # noqa: E402
from matplotlib.patches import Circle, Polygon as MPoly  # noqa: E402
from reportlab.lib import colors  # noqa: E402
from reportlab.lib.pagesizes import A4  # noqa: E402
from reportlab.lib.units import cm  # noqa: E402
from reportlab.platypus import KeepTogether, PageBreak, Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle  # noqa: E402

ST, esc, cut = A.ST, A.esc, A.cut
INK = "#1F2937"


def numbers(ax, rows, box):
    """Each place: its symbol (by kind) and its number, nothing else. Rivers and lines: the line and its number."""
    lab = A.Labels(ax)
    pts = []
    for no, it in rows:
        if it["t"] == "l":
            c = it.get("c") or "#3B82C4"
            segs = [[tuple(p) for p in s] for s in it["ln"]]
            ax.add_collection(LineCollection(segs, colors=c, linewidths=1.2, zorder=9, alpha=0.9))
            if it.get("ar"):
                s = max(segs, key=len)
                if len(s) >= 2:
                    ax.annotate("", xy=s[-1], xytext=s[-2], zorder=9,
                                arrowprops=dict(arrowstyle="-|>", color=c, lw=1.1, mutation_scale=8))
            x, y = A.line_anchor(it["ln"], box)
            pts.append((no, x, y, c))
        elif "ll" in it:
            x, y = it["ll"]
            if not (box[0] <= x <= box[2] and box[1] <= y <= box[3]):
                continue
            y_ = it.get("y")
            if y_ in ("capital", "hq"):
                ax.plot([x], [y], marker="*" if y_ == "capital" else "s", ms=6 if y_ == "capital" else 3.6,
                        mfc=INK, mec="white", mew=0.4, zorder=10)
            elif y_ == "peak":
                ax.plot([x], [y], marker="^", ms=4.5, mfc=INK, mec="white", mew=0.4, zorder=10)
            elif y_ == "pass":
                ax.plot([x], [y], marker="x", ms=4.2, mec=INK, mew=1.3, zorder=10)
            else:
                ax.plot([x], [y], marker="o", ms=3.4, mfc=INK, mec="white", mew=0.4, zorder=10)
            lab.block(x, y)
            pts.append((no, x, y, INK))
    halo = [A.pe.withStroke(linewidth=1.6, foreground="white", alpha=0.95)]
    for no, x, y, c in pts:
        lab.put(x, y, str(no), force=True, fontsize=6.2, fontweight="bold", color="#B42318", zorder=11,
                path_effects=halo)


def outline_map(view, box, rows, plates=False):
    w = 7.2
    if view == "W" and box[2] - box[0] > 300:
        h = w * (box[3] - box[1]) / (box[2] - box[0]) + 0.3
    else:
        h = w * (box[3] - box[1]) / ((box[2] - box[0]) * math.cos(math.radians(min(60, abs(box[1] + box[3]) / 2)))) + 0.3
    if h > 10.2:
        w, h = w * 10.2 / h, 10.2
    fig, ax = plt.subplots(figsize=(w, h))
    A.base_map(ax, view, box, "plain")
    if plates:
        ax.add_collection(LineCollection([[tuple(p) for p in s] for s in A.M["plates"]], colors="#9CA3AF",
                                         linewidths=0.8, zorder=8, linestyles=(0, (4, 3))))
    numbers(ax, rows, box)
    return A.fig_png(fig)


def write_lines(n):
    """Numbered blank lines to write the names, in three columns."""
    cells = [Paragraph(f"<b>{i}.</b> ______________________________", ST["c"]) for i in range(1, n + 1)]
    per = math.ceil(n / 3)
    cols = [cells[i * per:(i + 1) * per] for i in range(3)]
    data = [[cols[c][r] if r < len(cols[c]) else "" for c in range(3)] for r in range(per)]
    t = Table(data, colWidths=[6.1 * cm] * 3)
    t.setStyle(TableStyle([("TOPPADDING", (0, 0), (-1, -1), 3.2), ("BOTTOMPADDING", (0, 0), (-1, -1), 3.2),
                           ("LEFTPADDING", (0, 0), (-1, -1), 1)]))
    return t


ANSWERS = []  # (title, [(no, name, hint)])


def parts_of(L):
    items = [it for it in L["i"] if it["t"] in ("p", "l")]
    view = L["v"]
    parts = [(None, A.BOX[view], list(enumerate(items, 1)))]
    if len(items) > A.SPLIT_AT and view in A.SPLIT:
        parts, left = [], list(enumerate(items, 1))
        for name, b in A.SPLIT[view]:
            mine = [(n, it) for n, it in left if A.in_box(it, b)]
            left = [(n, it) for n, it in left if not A.in_box(it, b)]
            if mine:
                parts.append((name, b, mine))
        if left:
            parts.append(("Rest of the map", A.BOX[view], left))
    return parts


def hint(it):
    return A.kind_text(it) if it.get("d") and not it["d"].startswith("Named in") else ""


def map_practice(L, book):
    story = []
    first = True
    for name, b, rows in parts_of(L):
        rows = [(i + 1, it) for i, (_, it) in enumerate(rows)]
        title = esc(L["t"]) + (f" — {esc(name)}" if name else "")
        if not first:
            story.append(PageBreak())
        story += [A.Mark(L["id"] + "#" + (name or ""), book), Paragraph(esc(L["g"]) + " · outline map", ST["grp"]),
                  Paragraph(title, ST["h1"]),
                  Paragraph(f"Name the {len(rows)} numbered places. Answers: page "
                            f"{book.get('ans:' + L['id'] + '#' + (name or ''), '000')}.", ST["small"])]
        first = False
        buf, size = outline_map(L["v"], b, rows, plates=L.get("o") == "plates")
        lines_h = math.ceil(len(rows) / 3) * 0.56 * cm
        room = 24.0 * cm - 2.4 * cm - lines_h
        im = A.img_flow(buf, size, 18.4 * cm, max(room, 21.0 * cm if room < 13 * cm else room))
        story += [Spacer(1, 3), im, Spacer(1, 4)]
        if im.drawHeight > room:
            story += [PageBreak(), Paragraph(title + ": write the names", ST["grp"]), Spacer(1, 4)]
        story.append(write_lines(len(rows)))
        ANSWERS.append((L["t"] + (f" — {name}" if name else ""), L["id"] + "#" + (name or ""),
                        [(no, it["n"], hint(it)) for no, it in rows]))
    return story


def region_practice(L, book):
    view = L["v"]
    items = L["i"]
    n = len(items)
    cols = 3 if n > 4 else 2
    rws = math.ceil(n / cols)
    fig, axs = plt.subplots(rws, cols, figsize=(7.4, 2.75 * rws))
    axs = [a for row in (axs if rws > 1 else [axs]) for a in (row if cols > 1 else [row])]
    for k, ax in enumerate(axs):
        if k >= n:
            ax.axis("off")
            continue
        A.base_map(ax, view, A.BOX[view], "plain")
        ax.set_xticks([])
        ax.set_yticks([])
        ax.set_title(f"{k + 1}. {cut(items[k]['n'], 34)}", fontsize=7.5, pad=2, color="#1B2A4A", fontweight="bold")
    fig.tight_layout(pad=0.4)
    buf, size = A.fig_png(fig, dpi=150)
    ANSWERS.append((L["t"], L["id"] + "#",
                    [(k + 1, it["n"], ", ".join(it.get("reg") or []) or "see the notes") for k, it in enumerate(items)]))
    unit = "districts" if view == "AP" else "states"
    return [A.Mark(L["id"] + "#", book), Paragraph(esc(L["g"]) + " · outline map", ST["grp"]),
            Paragraph(esc(L["t"]), ST["h1"]),
            Paragraph(f"Shade the {unit} for each one. Answers: page {book.get('ans:' + L['id'] + '#', '000')}.",
                      ST["small"]),
            Spacer(1, 3), A.img_flow(buf, size, 18.2 * cm, 23.0 * cm)]


def diagram_practice(L, book):
    fig, ax = plt.subplots(figsize=(6.0, 6.6))
    for s in L.get("sh", []):
        p = s["p"]
        fc, ec = s.get("f") or "none", s.get("s") or "none"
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
        elif s["k"] == "t" and not any(fold_in(s["t"], it["n"]) for it in L["i"]):
            ax.text(p[0], p[1], s["t"], fontsize=6.5, color=s.get("s") or "#5A6B88", ha="center", va="center")
    rows = list(enumerate([it for it in L["i"] if "ll" in it], 1))
    for no, it in rows:
        x, y = it["ll"]
        ax.plot([x], [y], marker="o", ms=9, mfc="white", mec="#B42318", mew=1.0, zorder=10)
        ax.text(x, y, str(no), fontsize=5.6, ha="center", va="center", color="#B42318", zorder=11, fontweight="bold")
    ax.set_xlim(-2, 104)
    ax.set_ylim(-122, 2)
    ax.set_aspect(1)
    ax.axis("off")
    buf, size = A.fig_png(fig, dpi=150)
    ANSWERS.append((L["t"], L["id"] + "#", [(no, it["n"], "") for no, it in rows]))
    return [A.Mark(L["id"] + "#", book), Paragraph(esc(L["g"]) + " · label the diagram", ST["grp"]),
            Paragraph(esc(L["t"]), ST["h1"]),
            Paragraph(f"Label the {len(rows)} numbered parts. Answers: page {book.get('ans:' + L['id'] + '#', '000')}.",
                      ST["small"]),
            A.img_flow(buf, size, 13.5 * cm, 13.5 * cm), Spacer(1, 6), write_lines(len(rows))]


def fold_in(text, name):
    return A.fold(name) and A.fold(name) in A.fold(text)


def build(book):
    ANSWERS.clear()
    story = [Spacer(1, 4.5 * cm), Paragraph("APPSC Group 2", ST["h0"]), Spacer(1, 6),
             Paragraph("Outline Map Practice Atlas", ST["h0"]), Spacer(1, 16),
             Paragraph("The Study Atlas as blank outline maps: find and name every place, river and region yourself",
                       ST["pc"]), Spacer(1, 1.2 * cm),
             Paragraph("How to use it: each map shows numbered places with no names. Write each name on the numbered "
                       "lines (or on the map), then check with the answers at the back. Each answer page also gives "
                       "what kind of place it is. The maps follow the Study Atlas map by map: India, Andhra Pradesh, "
                       "the World, then the diagrams. Print a page, or practise on screen.", ST["pc"]),
             Spacer(1, 1.5 * cm),
             Paragraph("Map data: india-maps-data; Natural Earth (public domain); GeoNames (CC BY 4.0) and Wikidata "
                       "(CC0); PB2002 plate boundaries (ODC-BY). Not an authoritative boundary map.", ST["small"]),
             PageBreak(), Paragraph("Contents", ST["h1"])]
    rows, g = [], None
    for L in A.LAYERS:
        if L["g"] != g:
            g = L["g"]
            rows.append([Paragraph(f"<b>{esc(g)}</b>", ST["c"]), ""])
        rows.append([Paragraph("&nbsp;&nbsp;&nbsp;" + esc(L["t"]), ST["c"]), Paragraph(str(book.get(L["id"], "000")), ST["c"])])
    rows.append([Paragraph("<b>Answers</b>", ST["c"]), Paragraph(str(book.get("_answers", "000")), ST["c"])])
    half = (len(rows) + 1) // 2
    L1, L2 = rows[:half], rows[half:] + [["", ""]] * (half - len(rows[half:]))
    t = Table([a + [""] + b for a, b in zip(L1, L2)], colWidths=[7.6 * cm, 0.9 * cm, 0.6 * cm, 7.6 * cm, 0.9 * cm])
    t.setStyle(TableStyle([("VALIGN", (0, 0), (-1, -1), "TOP"), ("TOPPADDING", (0, 0), (-1, -1), 0.6),
                           ("BOTTOMPADDING", (0, 0), (-1, -1), 0.6), ("LEFTPADDING", (0, 0), (-1, -1), 1)]))
    story += [t, PageBreak()]
    for L in A.LAYERS:
        story.append(A.Mark(L["id"], book))
        if L["v"] == "D":
            story += diagram_practice(L, book)
        elif L["k"] == "regions":
            story += region_practice(L, book)
        else:
            story += map_practice(L, book)
        story.append(PageBreak())
    story += [A.Mark("_answers", book), Paragraph("Answers", ST["h1"]),
              Paragraph("Map by map, in the order of the practice pages. The page number in brackets is the practice "
                        "map.", ST["small"]), Spacer(1, 6)]
    for title, key, ans in ANSWERS:
        body = [A.Mark("ans:" + key, book),
                Paragraph(f"<b>{esc(title)}</b> <font color='#777777'>(page {book.get(key, '000')})</font>", ST["p"])]
        txt = " · ".join(f"<b>{no}</b> {esc(n)}" + (f" <font color='#777777'>({esc(cut(h, 70))})</font>" if h else "")
                         for no, n, h in ans)
        body += [Paragraph(txt, ST["c"]), Spacer(1, 7)]
        story.append(KeepTogether(body) if len(ans) < 40 else body[0])
        if len(ans) >= 40:
            story += body[1:]

    def foot(c, d):
        n = c.getPageNumber()
        if n > 1:
            c.setFont("DV", 7)
            c.setFillColor(colors.HexColor("#777777"))
            c.drawRightString(A4[0] - 1.3 * cm, 0.8 * cm, f"APPSC Group 2 Outline Map Practice · {n}")

    doc = SimpleDocTemplate(OUT, pagesize=A4, leftMargin=1.3 * cm, rightMargin=1.3 * cm, topMargin=1.2 * cm,
                            bottomMargin=1.3 * cm, title="APPSC Group 2 Outline Map Practice Atlas", author="APPSC Prep")
    doc.build(story, onFirstPage=foot, onLaterPages=foot)


book = {}
build(book)
first = dict(book)
build(book)
print(OUT, "pages:", max(book.values()), "stable:", first == book)
