#!/usr/bin/env python3
"""APPSC answer-key analysis, one page per recent paper (2019 onwards): the A/B/C/D share of that paper alone, the key of
every question in order, the paper in quarters, runs, subjects and option types. Uses the official papers and keys in
data/g2papers (Group 2) and data/appscpapers/group1-* (Group 1 Prelims).

    python3 tools/key_analysis_papers.py [out.pdf]
"""
import collections, glob, os, re, sys, tempfile

sys.path.insert(0, os.path.dirname(__file__))
import key_analysis as K  # noqa: E402

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Rectangle
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import mm
from reportlab.platypus import Image, KeepTogether, PageBreak, Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle

L = "ABCD"
COL = ["#3949AB", "#2E7D32", "#C77700", "#B3261E"]
SUBJ = {"Indian Constitution": "Polity", "Indian & AP Economy": "Economy", "Social & Cultural History of AP": "AP History & Culture"}


def ordered(p):
    return sorted(p["qs"], key=lambda q: q.get("n", 0))


def share_chart(c, path):
    n = sum(c)
    fig, ax = plt.subplots(figsize=(3.3, 2.3), dpi=170)
    pct = [100 * x / n for x in c]
    bars = ax.bar(range(4), pct, 0.62, color=COL)
    for b, v, k in zip(bars, pct, c):
        ax.text(b.get_x() + b.get_width() / 2, v + 0.6, f"{k}\n{v:.0f}%", ha="center", va="bottom", fontsize=7)
    ax.axhline(25, color="#777", ls="--", lw=0.8)
    ax.set_xticks(range(4), [f"{L[i]} ({i + 1})" for i in range(4)], fontsize=8)
    ax.set_ylim(0, max(pct) + 12)
    ax.set_yticks([])
    ax.spines[["top", "right", "left"]].set_visible(False)
    ax.set_title("Share of the key", fontsize=8.5)
    fig.tight_layout()
    fig.savefig(path)
    plt.close(fig)


def strip_chart(qs, path):
    """the key of every question, 10 per row, coloured by letter"""
    per = 10
    rows = (len(qs) + per - 1) // per
    fig, ax = plt.subplots(figsize=(3.4, 0.205 * rows + 0.35), dpi=170)
    for k, q in enumerate(qs):
        r, cpos = divmod(k, per)
        ax.add_patch(Rectangle((cpos, rows - 1 - r), 0.94, 0.88, color=COL[q["a"]]))
        ax.text(cpos + 0.47, rows - 1 - r + 0.44, L[q["a"]], ha="center", va="center", fontsize=5.6, color="white", fontweight="bold")
    for r in range(rows):
        first = ordered_n(qs, r * per)
        ax.text(-0.15, rows - 1 - r + 0.44, str(first), ha="right", va="center", fontsize=5, color="#555")
    ax.set_xlim(-1.4, per)
    ax.set_ylim(0, rows)
    ax.axis("off")
    ax.set_title("Key of each question in order (number = first question of the row)", fontsize=6.5)
    fig.tight_layout(pad=0.2)
    fig.savefig(path)
    plt.close(fig)


def ordered_n(qs, k):
    return qs[k].get("n", k + 1) if k < len(qs) else ""


def runs(qs):
    seq = [q["a"] for q in qs]
    out = []
    start = 0
    for i in range(1, len(seq) + 1):
        if i == len(seq) or seq[i] != seq[start]:
            out.append((seq[start], i - start, qs[start].get("n", start + 1)))
            start = i
    return out


def biggest_gap(qs, letter):
    """the longest stretch of questions without this letter as the key"""
    best, cur, at = 0, 0, None
    for q in qs:
        if q["a"] == letter:
            cur = 0
        else:
            cur += 1
            if cur > best:
                best, at = cur, q.get("n")
    return best, at


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "docs/APPSC-key-analysis-paper-by-paper.pdf"
    g2 = K.load(glob.glob("data/g2papers/*.json"), "Group 2")
    g1 = K.load(glob.glob("data/appscpapers/group1-*.json"), "Group 1 Prelims")
    papers = [p for p in g2 + g1 if not p["skipped"] and p["date"] >= "2019"]
    papers.sort(key=lambda p: (p["exam"] != "Group 2", p["date"], p["file"]))
    tmp = tempfile.mkdtemp()

    ss = getSampleStyleSheet()
    H1 = ParagraphStyle("h1", parent=ss["Heading1"], fontSize=16, textColor=colors.HexColor("#0F2557"), spaceAfter=5)
    H2 = ParagraphStyle("h2", parent=ss["Heading2"], fontSize=13, textColor=colors.HexColor("#0F2557"), spaceBefore=2, spaceAfter=2)
    H3 = ParagraphStyle("h3", parent=ss["Heading3"], fontSize=9.6, textColor=colors.HexColor("#0F2557"), spaceBefore=5, spaceAfter=2)
    B = ParagraphStyle("b", parent=ss["BodyText"], fontSize=8.8, leading=12)
    S = ParagraphStyle("s", parent=B, fontSize=7.6, leading=10, textColor=colors.HexColor("#555555"))

    def tbl(rows, widths, head=1):
        t = Table(rows, colWidths=widths, repeatRows=head)
        t.setStyle(TableStyle([("FONT", (0, 0), (-1, -1), "Helvetica", 7.6), ("FONT", (0, 0), (-1, head - 1), "Helvetica-Bold", 7.6),
                               ("BACKGROUND", (0, 0), (-1, head - 1), colors.HexColor("#E8EAF6")),
                               ("GRID", (0, 0), (-1, -1), 0.4, colors.HexColor("#C9CEDA")), ("VALIGN", (0, 0), (-1, -1), "MIDDLE"),
                               ("ALIGN", (1, 0), (-1, -1), "CENTER"), ("TOPPADDING", (0, 0), (-1, -1), 2), ("BOTTOMPADDING", (0, 0), (-1, -1), 2),
                               ("ROWBACKGROUNDS", (0, head), (-1, -1), [colors.white, colors.HexColor("#F7F8FA")])]))
        return t

    def cnt(qs):
        c = [0, 0, 0, 0]
        for q in qs:
            c[q["a"]] += 1
        return c

    def cells(c):
        n = sum(c)
        return [f"{c[i]} ({100 * c[i] / n:.0f}%)" if n else "-" for i in range(4)]

    # cover: all recent papers side by side
    story = [Paragraph("APPSC Answer Keys: paper by paper (2019 onwards)", H1),
             Paragraph("Each recent Group 2 and Group 1 Prelims paper on its own: how often A, B, C and D (the paper's options (1)-(4)) "
                       "are the key, where they fall in the paper, and runs of the same letter. From the official papers and APPSC keys in "
                       "the app's data; deleted questions are left out.", B), Spacer(1, 5)]
    rows = [["Paper", "Date", "Qs", "A (1)", "B (2)", "C (3)", "D (4)", "Most", "Least", "Longest run"]]
    for p in papers:
        qs = ordered(p)
        c = cnt(qs)
        rs = runs(qs)
        lr = max(rs, key=lambda r: r[1])
        rows.append([K.short_name(p), p["date"], len(qs)] + cells(c)
                    + [L[max(range(4), key=lambda i: c[i])], L[min(range(4), key=lambda i: c[i])], f"{lr[1]} x {L[lr[0]]} (Q{lr[2]})"])
    story += [tbl(rows, [32 * mm, 17 * mm, 8 * mm, 16 * mm, 16 * mm, 16 * mm, 16 * mm, 9 * mm, 9 * mm, 23 * mm]), Spacer(1, 5)]

    # the same paper across years: Paper 1s vs Paper 2s
    def group_line(label, ps):
        c = [0, 0, 0, 0]
        for p in ps:
            for q in p["qs"]:
                c[q["a"]] += 1
        return [label, len(ps), sum(c)] + cells(c) + [L[max(range(4), key=lambda i: c[i])]]

    g2pre = [p for p in papers if p["exam"] == "Group 2" and "prelims" in p["file"]]
    g2m1 = [p for p in papers if p["exam"] == "Group 2" and p["file"].endswith("paper1.json") and "mains" in p["file"]]
    g2m2 = [p for p in papers if p["exam"] == "Group 2" and p["file"].endswith("paper2.json") and "mains" in p["file"]]
    g1p1 = [p for p in papers if p["exam"] != "Group 2" and "paper1" in p["file"]]
    g1p2 = [p for p in papers if p["exam"] != "Group 2" and "paper2" in p["file"]]
    rows = [["Same paper, recent years together", "Papers", "Qs", "A (1)", "B (2)", "C (3)", "D (4)", "Most"]]
    for label, ps in (("Group 2 Prelims (2019, 2024)", g2pre), ("Group 2 Mains Paper 1 (2025)", g2m1), ("Group 2 Mains Paper 2 (2025)", g2m2),
                      ("Group 1 Prelims Paper 1 (2019, 2023, 2024)", g1p1), ("Group 1 Prelims Paper 2 (2019, 2023, 2024)", g1p2)):
        if ps:
            rows.append(group_line(label, ps))
    story += [Paragraph("Paper 1 only, Paper 2 only", H3), tbl(rows, [58 * mm, 13 * mm, 10 * mm, 19 * mm, 19 * mm, 19 * mm, 19 * mm, 12 * mm]),
              Spacer(1, 4),
              Paragraph("Reading this: with four options each one should be the key about 25% of the time. Each paper has its own "
                        "lean (for example, D is the key in 42% of Group 1 Prelims Paper 2 of 2024 but only 15% of Paper 1 of 2023), "
                        "and the lean changes from year to year, so no single letter is safe to bet on across papers. "
                        "The pages that follow show each paper in detail.", B),
              PageBreak()]

    # one page per paper
    for k, p in enumerate(papers):
        qs = ordered(p)
        c = cnt(qs)
        n = len(qs)
        share_chart(c, os.path.join(tmp, f"s{k}.png"))
        strip_chart(qs, os.path.join(tmp, f"t{k}.png"))
        rs = runs(qs)
        lr = max(rs, key=lambda r: r[1])
        same = sum(1 for a, b in zip(qs, qs[1:]) if a["a"] == b["a"])
        threes = sum(1 for r in rs if r[1] >= 3)
        rows_needed = (n + 9) // 10
        head = [Paragraph(f"{K.short_name(p)}", H2),
                Paragraph(f"{p['name']} &nbsp;·&nbsp; key: {p['status']} &nbsp;·&nbsp; {n} keyed questions"
                          + (f" ({p['deleted']} deleted by APPSC, left out)" if p["deleted"] else ""), S), Spacer(1, 3)]
        left = [Image(os.path.join(tmp, f"s{k}.png"), width=78 * mm, height=54 * mm)]
        # quarters
        qrows = [["Part of paper", "A", "B", "C", "D"]]
        for part in range(4):
            sub = qs[part * n // 4:(part + 1) * n // 4]
            if sub:
                qrows.append([f"Q{sub[0].get('n')}-{sub[-1].get('n')}"] + [str(x) for x in cnt(sub)])
        left += [Paragraph("By quarter of the paper", H3), tbl(qrows, [24 * mm, 13 * mm, 13 * mm, 13 * mm, 13 * mm])]
        # gaps
        grows = [["Letter", "Longest stretch without it"]]
        for i in range(4):
            g, at = biggest_gap(qs, i)
            grows.append([L[i], f"{g} questions (to Q{at})" if at else f"{g}"])
        left += [Paragraph("Longest stretch with no ... as the key", H3), tbl(grows, [14 * mm, 62 * mm])]
        right = [Image(os.path.join(tmp, f"t{k}.png"), width=80 * mm, height=min((0.205 * rows_needed + 0.35) * 25.4 * 80 / 86.4, 160) * mm)]
        body = Table([[left, right]], colWidths=[84 * mm, 94 * mm])
        body.setStyle(TableStyle([("VALIGN", (0, 0), (-1, -1), "TOP"), ("LEFTPADDING", (0, 0), (-1, -1), 0)]))

        # subjects in this paper
        subj = collections.defaultdict(list)
        for q in qs:
            subj[SUBJ.get(q.get("subject") or "Other", q.get("subject") or "Other")].append(q)
        srows = [["Subject in this paper", "Qs", "A", "B", "C", "D"]]
        for s, sq in sorted(subj.items(), key=lambda kv: -len(kv[1])):
            srows.append([s, len(sq)] + [str(x) for x in cnt(sq)])
        # option types in this paper
        kinds = [("All of the above", r"^all (of )?the above"), ("None of the above", r"^none (of )?the above"), ("Both ...", r"^both\b"),
                 ("Neither ...", r"^neither\b")]
        orows = [["Option offered", "Times", "Was the key"]]
        for label, rx in kinds:
            nn = kk = 0
            for q in qs:
                for i, o in enumerate(q["o"]):
                    if re.search(rx, o.strip().lower()):
                        nn += 1
                        kk += (i == q["a"])
            if nn:
                orows.append([label, nn, f"{kk} ({100 * kk / nn:.0f}%)"])
        bottom = Table([[tbl(srows, [44 * mm, 10 * mm, 9 * mm, 9 * mm, 9 * mm, 9 * mm]),
                         tbl(orows, [30 * mm, 12 * mm, 22 * mm]) if len(orows) > 1 else Paragraph("No 'All / None / Both' options in this paper.", S)]],
                       colWidths=[96 * mm, 82 * mm])
        bottom.setStyle(TableStyle([("VALIGN", (0, 0), (-1, -1), "TOP"), ("LEFTPADDING", (0, 0), (-1, -1), 0)]))

        top_i, low_i = max(range(4), key=lambda i: c[i]), min(range(4), key=lambda i: c[i])
        note = (f"<b>In this paper:</b> {L[top_i]} is the key most often ({c[top_i]} of {n}, {100 * c[top_i] / n:.0f}%) and "
                f"{L[low_i]} least often ({c[low_i]}, {100 * c[low_i] / n:.0f}%). The next question repeats the previous letter "
                f"{same} times out of {n - 1} ({100 * same / max(n - 1, 1):.0f}%; chance is about 25%). "
                f"{threes} runs of 3 or more of the same letter; the longest is {lr[1]} x {L[lr[0]]} from Q{lr[2]}.")
        story += head + [body, Spacer(1, 4), Paragraph(note, B), Spacer(1, 3), Paragraph("Subjects and option types", H3), bottom]
        if k < len(papers) - 1:
            story.append(PageBreak())

    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
    doc = SimpleDocTemplate(out, pagesize=A4, leftMargin=15 * mm, rightMargin=15 * mm, topMargin=13 * mm, bottomMargin=13 * mm,
                            title="APPSC Answer Keys - paper by paper", author="APPSC Prep")
    doc.build(story)
    print(out, len(papers), "papers")


if __name__ == "__main__":
    main()
