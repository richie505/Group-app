"""Visual notes from the Group 2 app's FULL notes (every table, bullet and trap of a topic), one image per
notes section (a dense section is split at its headings), then a PDF per subject part (Prelims / Mains).
OpenAI image API, key in OPENAI_API_KEY. The model draws; it must not add facts.

    python3 tools/visual_notes_full.py pages  <out dir> B:UNIT:ROW [B:UNIT:ROW ...]   # write pages.json only
    python3 tools/visual_notes_full.py images <out dir> [model] [size] [quality]      # draw pages.json
    python3 tools/visual_notes_full.py batch  <out dir> [model size quality]             # same, Batch API (half price)
    python3 tools/visual_notes_full.py fetch  <out dir>                                  # save finished batch images
    python3 tools/visual_notes_full.py pdf    <out dir> <pdf path> [title] [start end]   # images -> PDF (page range)
B:UNIT:ROW may be unit:CODE for every topic of a unit (books 1-5). B = book 1-6, UNIT = unit code (P1, M1B, ...), ROW = row index inside that unit.
"""
import base64, concurrent.futures, json, os, sys, time, urllib.error, urllib.request

ASSETS = os.path.join(os.path.dirname(__file__), "..", "app", "src", "group2", "assets")
BUDGET = 1800  # characters of notes per image; above this a section is split at a heading


def tx(x):
    if isinstance(x, str):
        return x
    if isinstance(x, list):
        return "".join(tx(t[0]) if isinstance(t, list) and t and not isinstance(t[0], list) else tx(t) for t in x)
    return str(x)


def block_lines(blk):
    k = blk.get("k")
    if k == "h":
        return ["## " + tx(blk["x"])]
    if k == "t":
        out = ["TABLE | " + " | ".join(tx(c) for c in (blk.get("h") or []))]
        out += ["  | " + " | ".join(tx(c) for c in row) for row in blk.get("r") or []]
        return out
    if k == "b":
        return ["- " + tx(blk.get("x", ""))]
    if k == "x":
        return ["KEY POINT: " + tx(blk.get("x", ""))]
    if k == "n":
        return ["NOTE: " + tx(blk.get("x", ""))]
    return [tx(blk.get("x", ""))]


def section_pages(sec):
    """Split a section into chunks of at most ~BUDGET characters, cutting only before a heading."""
    groups, cur = [], []
    for blk in sec["b"]:
        if blk.get("k") == "h" and cur:
            groups.append(cur)
            cur = []
        cur += block_lines(blk)
    if cur:
        groups.append(cur)
    pages, page = [], []
    for g in groups:
        if page and len("\n".join(page + g)) > BUDGET:
            pages.append(page)
            page = []
        page += g
    if page:
        if pages and len("\n".join(page)) < 400:  # a small tail goes back onto the page before it
            pages[-1] += page
        else:
            pages.append(page)
    return pages


def syl_key(spec):
    import re
    b, unit, row = spec.split(":")
    u = next(u for u in json.load(open(f"{ASSETS}/book{b}.json"))["units"] if u["code"] == unit)
    code = (u["rows"][int(row)].get("codes") or ["~"])[0]
    return [int(n) if n.isdigit() else n for n in re.split(r"(\d+)", code)], int(b), int(row)


def make_pages(specs):
    pages = []
    if len(specs) == 1 and specs[0].startswith("unit:"):  # every topic of one syllabus unit, books 1-5
        code = specs[0][5:]
        specs = [f"{b}:{code}:{j}" for b in range(1, 6)
                 for u in json.load(open(f"{ASSETS}/book{b}.json"))["units"] if u["code"] == code
                 for j in range(len(u["rows"]))]
        specs.sort(key=lambda sp: syl_key(sp))  # syllabus order across books
    for spec in specs:
        b, unit, row = spec.split(":")
        bk = json.load(open(f"{ASSETS}/book{b}.json"))
        u = next(u for u in bk["units"] if u["code"] == unit)
        r = u["rows"][int(row)]
        for s in r["secs"]:
            chunks = section_pages(s)
            for n, lines in enumerate(chunks):
                title = s["t"] + (f" ({n + 1}/{len(chunks)})" if len(chunks) > 1 else "")
                pages.append({"unit": u["title"], "topic": r["title"], "title": title, "lines": lines})
    return pages


PROMPT = """Create one hand-drawn study-notes page, like a neat, colourful notebook page made by a topper for exam revision:
lined notebook paper, blue/black pen handwriting, yellow highlighter behind headings, coloured boxes, arrows, small
doodle icons and simple drawings that illustrate the facts. Portrait page. Handwriting must be clear and legible.

Title at the top: "{title}"
Small subtitle (copy exactly): "{topic}"

Below are the FULL notes for this page. Put EVERY fact on the page; do not drop, shorten or summarise any row,
bullet, name, number or date. Lines starting "TABLE |" are a table header and the indented "|" lines are its rows:
draw them as a neat hand-ruled table (or, for a sequence, a timeline/flow with every row). "## " lines are
section headings. "KEY POINT:" lines go in a highlighted "Remember" box. "NOTE:" lines go in a small side note. Draw a note or
remember box ONLY for such lines: never add a box that repeats or rewords another fact.
STRICT: do not add any heading, fact, number, name, date, example or slogan that is not below. Spell every name and
number exactly as written. Use drawings only to illustrate these same facts.

NOTES:
{facts}
"""


def gen(job):
    i, p, out, model, size, quality = job
    path = f"{out}/page{i:03d}.png"
    if os.path.exists(path):
        return path, None
    body = json.dumps({"model": model, "size": size, "quality": quality, "n": 1,
                       "prompt": PROMPT.format(title=p["title"], topic=p["topic"], facts="\n".join(p["lines"]))}).encode()
    req = urllib.request.Request("https://api.openai.com/v1/images/generations", body,
                                 {"Authorization": "Bearer " + os.environ["OPENAI_API_KEY"],
                                  "Content-Type": "application/json"})
    for attempt in range(6):
        try:
            with urllib.request.urlopen(req, timeout=900) as r:
                d = json.load(r)
            break
        except urllib.error.HTTPError as e:
            if e.code not in (429, 500, 502, 503) or attempt == 5:
                raise
            print("retry", i, e.code, e.read()[:200], flush=True)
            time.sleep(30 * (attempt + 1))
    open(path, "wb").write(base64.b64decode(d["data"][0]["b64_json"]))
    json.dump(d.get("usage"), open(path + ".usage.json", "w"))
    return path, d.get("usage")


def body_for(p, model, size, quality):
    return {"model": model, "size": size, "quality": quality, "n": 1,
            "prompt": PROMPT.format(title=p["title"], topic=p["topic"], facts="\n".join(p["lines"]))}


def api(path, data=None, files=None, raw=False):
    import subprocess
    cmd = ["curl", "-sS", "--fail-with-body", "https://api.openai.com/v1/" + path,
           "-H", "Authorization: Bearer " + os.environ["OPENAI_API_KEY"]]
    if files:
        cmd += ["-F", "purpose=batch", "-F", "file=@" + files]
    elif data is not None:
        cmd += ["-H", "Content-Type: application/json", "-d", json.dumps(data)]
    out = subprocess.run(cmd, capture_output=True, check=True).stdout
    return out if raw else json.loads(out)


def batch_submit(out, model, size, quality, chunk=100):
    """Batch API (half price, up to 24 h): one batch per `chunk` pages not yet drawn; ids in batches.json."""
    pages = json.load(open(f"{out}/pages.json"))
    todo = [i for i in range(len(pages)) if not os.path.exists(f"{out}/page{i:03d}.png")]
    ids = json.load(open(f"{out}/batches.json")) if os.path.exists(f"{out}/batches.json") else []
    for k in range(0, len(todo), chunk):
        part = todo[k:k + chunk]
        fn = f"{out}/batch-in-{part[0]:03d}.jsonl"
        with open(fn, "w") as f:
            for i in part:
                f.write(json.dumps({"custom_id": f"page{i:03d}", "method": "POST", "url": "/v1/images/generations",
                                    "body": body_for(pages[i], model, size, quality)}) + "\n")
        fid = api("files", files=fn)["id"]
        b = api("batches", {"input_file_id": fid, "endpoint": "/v1/images/generations", "completion_window": "24h"})
        ids.append(b["id"])
        print(b["id"], len(part), "pages", flush=True)
        json.dump(ids, open(f"{out}/batches.json", "w"))


def batch_fetch(out):
    """Save every finished batch's images; print status of each batch."""
    done = 0
    for bid in json.load(open(f"{out}/batches.json")):
        b = api("batches/" + bid)
        print(bid, b["status"], b.get("request_counts"), flush=True)
        for key in ("output_file_id", "error_file_id"):
            if b.get(key) and not os.path.exists(f"{out}/{bid}.{key}"):
                fn = f"{out}/{bid}.{key}.jsonl"
                open(fn, "wb").write(api(f"files/{b[key]}/content", raw=True))
                for line in open(fn):
                    d = json.loads(line)
                    resp = d.get("response") or {}
                    if resp.get("status_code") == 200:
                        img = resp["body"]["data"][0]["b64_json"]
                        open(f"{out}/{d['custom_id']}.png", "wb").write(base64.b64decode(img))
                        json.dump(resp["body"].get("usage"), open(f"{out}/{d['custom_id']}.png.usage.json", "w"))
                        done += 1
                    else:
                        print("failed", d["custom_id"], json.dumps(d.get("error") or resp)[:300])
                if key == "output_file_id":
                    os.remove(fn)  # images are saved; the base64 file is large
                open(f"{out}/{bid}.{key}", "w").write("saved")
    print(done, "images saved")


def make_pdf(out, pdf, title, start=0, end=None):
    from reportlab.lib.pagesizes import A4
    from reportlab.pdfgen import canvas
    pages = json.load(open(f"{out}/pages.json"))
    W, H = A4
    c = canvas.Canvas(pdf, pagesize=A4)
    c.setTitle(title)
    c.setFont("Helvetica-Bold", 22)
    c.drawCentredString(W / 2, H / 2 + 40, title)
    c.setFont("Helvetica", 12)
    y = H / 2
    c.setFont("Helvetica", 9)
    for t in dict.fromkeys(p["topic"] for p in pages[start:end]):
        if y < 40:
            c.drawCentredString(W / 2, y, "...")  # long topic list
            break
        c.drawCentredString(W / 2, y, t[:110])
        y -= 12
    c.showPage()
    for i, p in enumerate(pages):
        if i < start or (end is not None and i >= end):
            continue
        img = f"{out}/page{i:03d}.png"
        if not os.path.exists(img):
            continue
        # image is 2:3, A4 is 1:1.414: fit by height, centre horizontally
        h = H - 20
        w = h * 2 / 3
        if w > W - 10:
            w = W - 10
            h = w * 3 / 2
        jpg = img[:-4] + ".jpg"  # JPEG keeps the PDF small
        if not os.path.exists(jpg):
            from PIL import Image
            Image.open(img).convert("RGB").save(jpg, quality=72)
        c.drawImage(jpg, (W - w) / 2, (H - h) / 2, w, h)
        c.showPage()
    c.save()


if __name__ == "__main__":
    cmd, out = sys.argv[1], sys.argv[2]
    os.makedirs(out, exist_ok=True)
    if cmd == "pages":
        pages = make_pages(sys.argv[3:])
        json.dump(pages, open(f"{out}/pages.json", "w"), ensure_ascii=False, indent=1)
        print(len(pages), "pages")
    elif cmd == "images":
        model = sys.argv[3] if len(sys.argv) > 3 else "gpt-image-2"
        size = sys.argv[4] if len(sys.argv) > 4 else "1536x2304"
        quality = sys.argv[5] if len(sys.argv) > 5 else "high"
        pages = json.load(open(f"{out}/pages.json"))
        with concurrent.futures.ThreadPoolExecutor(2) as ex:
            for res in ex.map(gen, [(i, p, out, model, size, quality) for i, p in enumerate(pages)]):
                print(res, flush=True)
    elif cmd == "batch":
        batch_submit(out, *(sys.argv[3:6] or ["gpt-image-2", "1024x1536", "medium"]))
    elif cmd == "fetch":
        batch_fetch(out)
    elif cmd == "pdf":
        a = sys.argv[5:7]
        make_pdf(out, sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else "Visual notes",
                 int(a[0]) if a else 0, int(a[1]) if len(a) > 1 else None)
