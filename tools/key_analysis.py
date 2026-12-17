#!/usr/bin/env python3
"""APPSC answer-key analysis: how often option A/B/C/D (1/2/3/4) is the key, from the official papers and keys stored
in data/g2papers (Group 2) and data/appscpapers/group1-* (Group 1 Prelims). Writes a PDF report.

    python3 tools/key_analysis.py [out.pdf]
"""
import collections, glob, json, math, os, re, sys, tempfile

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import mm
from reportlab.platypus import Image, PageBreak, Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle

L = "ABCD"
COL = ["#3949AB", "#2E7D32", "#C77700", "#B3261E"]


def load(paths, exam):
    papers = []
    for f in sorted(paths):
        if f.endswith("leaves.json"):
            continue
        d = json.load(open(f))
        qs = d["questions"]
        usable = [q for q in qs if isinstance(q.get("a"), int) and q["a"] >= 0 and not q.get("deleted") and len(q.get("o", [])) == 4]
        papers.append({"exam": exam, "file": os.path.basename(f), "name": d.get("paper", os.path.basename(f)), "date": d.get("date", ""),
                       "status": d.get("key_status", ""), "total": len(qs), "deleted": sum(1 for q in qs if q.get("deleted")),
                       "qs": usable, "skipped": len(usable) == 0})
    return papers


def chi2_p(counts):
    """chi-square test of 'all four options equally likely' (3 degrees of freedom): statistic and p-value"""
    n = sum(counts)
    e = n / 4
    x = sum((c - e) ** 2 / e for c in counts)
    p = math.erfc(math.sqrt(x / 2)) + math.sqrt(2 * x / math.pi) * math.exp(-x / 2)
    return x, p


def streaks(qs):
    seq = [q["a"] for q in sorted(qs, key=lambda q: q.get("n", 0))]
    best, cur = 1, 1
    same = 0
    for a, b in zip(seq, seq[1:]):
        if a == b:
            cur += 1
            same += 1
            best = max(best, cur)
        else:
            cur = 1
    return best, same, max(len(seq) - 1, 1)


def describe(name, c):
    n = sum(c)
    order = sorted(range(4), key=lambda i: -c[i])
    top, low = order[0], order[-1]
    tie = abs(c[order[0]] - c[order[1]]) <= n * 0.005
    lead = f"{L[order[0]]} and {L[order[1]]} are level at about {100 * c[top] / n:.0f}% each" if tie else f"{L[top]} is the key most often ({100 * c[top] / n:.1f}%)"
    return f"<b>{name}:</b> {lead}; {L[low]} is the least common ({100 * c[low] / n:.1f}%)."


def short_name(p):
    n = p["file"].replace(".json", "")
    n = n.replace("group2-", "G2 ").replace("group1-prelims-", "G1 Prelims ").replace("mains-", "G2 Mains ").replace("prelims-", "G2 Prelims ")
    return n.replace("-paper", " P").replace("-reexam", " re-exam")


def bar_chart(counts_by_label, title, path):
    fig, ax = plt.subplots(figsize=(6.4, 3.2), dpi=160)
    names = list(counts_by_label)
    w = 0.8 / len(names)
    for k, name in enumerate(names):
        c = counts_by_label[name]
        n = sum(c)
        pct = [100 * x / n for x in c]
        xs = [i + (k - (len(names) - 1) / 2) * w for i in range(4)]
        bars = ax.bar(xs, pct, w * 0.92, label=f"{name} ({n} Qs)", color=["#3949AB", "#C77700", "#2E7D32"][k % 3])
        for b, v in zip(bars, pct):
            ax.text(b.get_x() + b.get_width() / 2, v + 0.4, f"{v:.1f}%", ha="center", va="bottom", fontsize=7)
    ax.axhline(25, color="#777", ls="--", lw=0.8)
    ax.set_xlim(-0.55, 4.25)
    ax.text(4.22, 25.6, "25% =\nequal share", fontsize=6.2, color="#555", ha="right", va="bottom")
    ax.set_xticks(range(4), [f"{L[i]}  (option {i + 1})" for i in range(4)])
    ax.set_ylabel("% of questions")
    ax.set_title(title, fontsize=10)
    ax.legend(fontsize=7, frameon=False, loc="upper center", bbox_to_anchor=(0.5, -0.16), ncol=len(names))
    ax.spines[["top", "right"]].set_visible(False)
    fig.tight_layout()
    fig.savefig(path)
    plt.close(fig)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "docs/APPSC-answer-key-analysis.pdf"
    g2 = load(glob.glob("data/g2papers/*.json"), "Group 2")
    g1 = load(glob.glob("data/appscpapers/group1-*.json"), "Group 1")
    tmp = tempfile.mkdtemp()

    def counts(papers):
        c = [0, 0, 0, 0]
        for p in papers:
            for q in p["qs"]:
                c[q["a"]] += 1
        return c

    c2, c1 = counts(g2), counts(g1)
    call = [a + b for a, b in zip(c2, c1)]
    bar_chart({"Group 2": c2, "Group 1": c1, "Both": call}, "Which option is the key? Official APPSC keys", os.path.join(tmp, "all.png"))

    ss = getSampleStyleSheet()
    H1 = ParagraphStyle("h1", parent=ss["Heading1"], fontSize=17, textColor=colors.HexColor("#0F2557"), spaceAfter=6)
    H2 = ParagraphStyle("h2", parent=ss["Heading2"], fontSize=12.5, textColor=colors.HexColor("#0F2557"), spaceBefore=10, spaceAfter=4)
    B = ParagraphStyle("b", parent=ss["BodyText"], fontSize=9.5, leading=13.5)
    S = ParagraphStyle("s", parent=B, fontSize=8, leading=11, textColor=colors.HexColor("#555555"))

    def tbl(rows, widths, head=1, hl_cols=()):
        t = Table(rows, colWidths=widths, repeatRows=head)
        st = [("FONT", (0, 0), (-1, -1), "Helvetica", 8.3), ("FONT", (0, 0), (-1, head - 1), "Helvetica-Bold", 8.3),
              ("BACKGROUND", (0, 0), (-1, head - 1), colors.HexColor("#E8EAF6")), ("GRID", (0, 0), (-1, -1), 0.4, colors.HexColor("#C9CEDA")),
              ("VALIGN", (0, 0), (-1, -1), "MIDDLE"), ("ALIGN", (1, 0), (-1, -1), "CENTER"),
              ("ROWBACKGROUNDS", (0, head), (-1, -1), [colors.white, colors.HexColor("#F7F8FA")])]
        t.setStyle(TableStyle(st))
        return t

    def pct(c, i):
        n = sum(c)
        return f"{c[i]} ({100 * c[i] / n:.1f}%)" if n else "-"

    story = [Paragraph("APPSC Answer-Key Analysis: which option is correct?", H1),
             Paragraph("Group 2 and Group 1 Prelims, counted from the official papers and APPSC keys stored in the app's data "
                       "(final keys where APPSC published one after objections, otherwise the preliminary key). "
                       "Options are A, B, C, D = the paper's (1), (2), (3), (4). Deleted questions are left out.", B),
             Spacer(1, 6)]

    # summary table
    rows = [["", "A (1)", "B (2)", "C (3)", "D (4)", "Questions", "Most often", "Least often"]]
    for name, c in (("Group 2", c2), ("Group 1 Prelims", c1), ("Both together", call)):
        mx, mn = max(range(4), key=lambda i: c[i]), min(range(4), key=lambda i: c[i])
        rows.append([name] + [pct(c, i) for i in range(4)] + [sum(c), L[mx], L[mn]])
    story += [tbl(rows, [32 * mm, 22 * mm, 22 * mm, 22 * mm, 22 * mm, 18 * mm, 17 * mm, 18 * mm]), Spacer(1, 6),
              Image(os.path.join(tmp, "all.png"), width=170 * mm, height=85 * mm)]

    # what it means
    x2, p2 = chi2_p(c2)
    x1, p1 = chi2_p(c1)
    xa, pa = chi2_p(call)
    story += [Paragraph("What the numbers say", H2),
              Paragraph(describe("Group 2", c2) + " " + describe("Group 1 Prelims", c1) + " "
                        f"Across both exams: A {100 * call[0] / sum(call):.1f}%, B {100 * call[1] / sum(call):.1f}%, "
                        f"C {100 * call[2] / sum(call):.1f}%, D {100 * call[3] / sum(call):.1f}%, against an equal 25% each.", B),
              Spacer(1, 3),
              Paragraph(f"Is that a real lean or chance? A chi-square test of 'all four equally likely' gives "
                        f"p = {p2:.3f} for Group 2, p = {p1:.3f} for Group 1 and p = {pa:.4f} for both together "
                        f"(below 0.05 means the uneven spread is unlikely to be pure chance). "
                        f"So over many papers A and B are the key slightly more often than C and D, but the gap is only about "
                        f"{100 * (call[0] + call[1] - call[2] - call[3]) / sum(call) / 2:.0f} questions in 100 per option, and single papers swing far more than that "
                        f"(see the table per paper, where the favourite option changes from paper to paper).", B),
              Spacer(1, 3),
              Paragraph("<b>Use it only as a last tie-breaker.</b> When you have truly eliminated down to two options and have no clue left, "
                        "leaning to A or B over C or D is marginally better than a coin toss. It is never a reason to change an answer you can "
                        "reason out, and with APPSC's negative marking (a third of a mark off for each wrong answer) blind guessing "
                        "does not pay, whatever the option.", B)]

    # per paper (see describe() above)
    story += [PageBreak(), Paragraph("Paper by paper", H2)]
    for exam, papers in (("Group 2", g2), ("Group 1 Prelims", g1)):
        rows = [[f"{exam} paper", "Date", "Key", "A", "B", "C", "D", "Qs", "Top", "Longest run"]]
        for p in sorted(papers, key=lambda p: p["date"]):
            if p["skipped"]:
                rows.append([short_name(p), p["date"], p["status"][:5], "-", "-", "-", "-", 0, "-", "no options in data"])
                continue
            c = [0, 0, 0, 0]
            for q in p["qs"]:
                c[q["a"]] += 1
            best, _, _ = streaks(p["qs"])
            rows.append([short_name(p), p["date"], p["status"][:5]] + [f"{c[i]} ({100 * c[i] / sum(c):.0f}%)" for i in range(4)]
                        + [sum(c), L[max(range(4), key=lambda i: c[i])], f"{best} same in a row"])
        story += [Paragraph(exam, ParagraphStyle("h3", parent=B, fontName="Helvetica-Bold", spaceBefore=6, spaceAfter=3)),
                  tbl(rows, [40 * mm, 18 * mm, 10 * mm, 15 * mm, 15 * mm, 15 * mm, 15 * mm, 9 * mm, 9 * mm, 28 * mm])]
    story.append(Spacer(1, 4))
    story.append(Paragraph("The three 2019 Group 2 Mains papers are in the app's data with their answers as text only (no printed options), "
                           "so their A/B/C/D positions cannot be counted and they are left out. 'Key' shows whether the paper's key is "
                           "APPSC's final key or the preliminary one.", S))

    # runs and repeats
    allq = [p for p in g2 + g1 if not p["skipped"]]
    same = sum(streaks(p["qs"])[1] for p in allq)
    pairs = sum(streaks(p["qs"])[2] for p in allq)
    longest = max(allq, key=lambda p: streaks(p["qs"])[0])
    story += [Paragraph("Does the key repeat or follow a pattern?", H2),
              Paragraph(f"In question order, the next question has the <b>same</b> key letter as the one before it only "
                        f"{100 * same / pairs:.1f}% of the time ({same} of {pairs} pairs), against about 25% by pure chance. So APPSC's keys "
                        f"<b>tend to avoid</b> putting the same letter twice in a row - a repeat is roughly a quarter less likely than chance. "
                        f"Repeats still happen in every paper: the longest run of one letter is {streaks(longest['qs'])[0]} questions in a row "
                        f"({short_name(longest)}). So a run of the same letter is not by itself a sign that your answer is wrong.", B)]

    # by subject
    subj = collections.defaultdict(lambda: [0, 0, 0, 0])
    for p in allq:
        for q in p["qs"]:
            s = q.get("subject") or "Other"
            s = {"Indian Constitution": "Polity", "Indian & AP Economy": "Economy", "AP History & Culture": "AP History & Culture",
                 "Social & Cultural History of AP": "AP History & Culture"}.get(s, s)
            subj[s][q["a"]] += 1
    rows = [["Subject (both exams)", "A", "B", "C", "D", "Qs", "Top"]]
    for s, c in sorted(subj.items(), key=lambda kv: -sum(kv[1])):
        if sum(c) < 25:
            continue
        rows.append([s] + [f"{c[i]} ({100 * c[i] / sum(c):.0f}%)" for i in range(4)] + [sum(c), L[max(range(4), key=lambda i: c[i])]])
    story += [Paragraph("By subject", H2), tbl(rows, [46 * mm, 22 * mm, 22 * mm, 22 * mm, 22 * mm, 14 * mm, 12 * mm]),
              Spacer(1, 3), Paragraph("Subjects with fewer than 25 questions are left out. No subject has a strong favourite letter.", S)]

    # option types
    kinds = [("'All of the above' / 'All the above'", r"^all (of )?the above"),
             ("'None of the above'", r"^none (of )?the above"),
             ("'Both ...' (both statements / both A and B)", r"^both\b"),
             ("'Neither ...'", r"^neither\b"),
             ("'1, 2 and 3' type (every statement)", r"^(1|i)\s*,\s*(2|ii)\s*,?\s*and\s*(3|iii)$|^(1|i)\s*,\s*(2|ii)\s*,\s*(3|iii)\s*and\s*(4|iv)$")]
    rows = [["When this option is offered ...", "Times offered", "Times it is the key", "Share"]]
    for label, rx in kinds:
        n = k = 0
        for p in allq:
            for q in p["qs"]:
                for i, o in enumerate(q["o"]):
                    if re.search(rx, o.strip().lower()):
                        n += 1
                        k += (i == q["a"])
        if n:
            rows.append([label, n, k, f"{100 * k / n:.0f}%"])
    # the longest option
    n = k = 0
    for p in allq:
        for q in p["qs"]:
            lens = [len(o) for o in q["o"]]
            m = max(lens)
            if lens.count(m) == 1 and m >= 12:
                n += 1
                k += (lens.index(m) == q["a"])
    rows.append(["The clearly longest option (12+ characters)", n, k, f"{100 * k / n:.0f}%"])
    story += [Paragraph("Option types: worth knowing", H2), tbl(rows, [80 * mm, 28 * mm, 34 * mm, 20 * mm]), Spacer(1, 3),
              Paragraph("With four options, any one option is the key 25% of the time by chance. 'All of the above' (39%) and 'Both' (34%) are the key "
                        "noticeably more often than that; 'None of the above' only a little more often (29%), and the clearly longest option "
                        "about the same (29%), so neither of those is a useful signal. "
                        "These are tendencies across many papers - read the statements first; use these only when truly unsure.", B)]

    story += [Spacer(1, 8), Paragraph(f"Data: {sum(len(p['qs']) for p in allq)} keyed questions from {len(allq)} APPSC papers "
                                      f"(Group 2: {sum(1 for p in g2 if not p['skipped'])} papers, 2008-2025; Group 1 Prelims: {len(g1)} papers, 2008-2024). "
                                      f"Source files: data/g2papers and data/appscpapers in the app's repository. Made by tools/key_analysis.py.", S)]

    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
    doc = SimpleDocTemplate(out, pagesize=A4, leftMargin=16 * mm, rightMargin=16 * mm, topMargin=15 * mm, bottomMargin=15 * mm,
                            title="APPSC Answer-Key Analysis", author="APPSC Prep")
    doc.build(story)
    print(out, "Group 2", c2, "Group 1", c1, f"p2={p2:.3f} p1={p1:.3f} pall={pa:.4f}")


if __name__ == "__main__":
    main()
