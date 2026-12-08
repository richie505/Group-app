"""Visual notes for the app: ties each drawn page (tools/visual_notes_full.py) to its notes subsection, packs each
topic's pages into one small zip (WebP) to download, and writes app/src/group2/assets/visual.json.

    python3 tools/build_visual_index.py <pack id> <unit code> <visual notes dir> <zip out dir> "<title>" <base url>
    e.g. geo P2 /mnt/project-files/visual-notes-prelims/geography /tmp/visual-geo "Prelims Geography" \
         https://raw.githubusercontent.com/richie505/Group-app/visual-packs/geo/

<visual notes dir> holds pages.json and images/pageNNN.jpg as visual_notes_full.py wrote them. The pages are rebuilt
from the book*.json the same way and must match pages.json line for line (else the notes changed: redraw or rebuild).
The zips are published on the visual-packs branch (<pack id>/), served raw. Each topic's zip (<book>-<row>.zip, row = the row's index in its book) holds its pages as pNNN.webp; the app downloads
<base url><book>-<row>.zip and unpacks it into its files (visual/<pack id>/).
"""
import io, json, os, sys, zipfile

sys.path.insert(0, os.path.dirname(__file__))
import visual_notes_full as vnf  # noqa: E402

ASSETS = os.path.join(os.path.dirname(__file__), "..", "app", "src", "group2", "assets")
QUALITY = 70  # WebP: ~180 KB a page (the JPEGs are ~290 KB), the handwriting stays sharp at 2x zoom


def pages_with_places(code):
    vnf.ASSETS = ASSETS
    books = {b: json.load(open(f"{ASSETS}/book{b}.json")) for b in range(1, 7)}
    offset = {}
    for b, bk in books.items():
        n = 0
        for u in bk["units"]:
            offset[(b, u["code"])] = n
            n += len(u["rows"])
    specs = [f"{b}:{code}:{j}" for b in range(1, 6) for u in books[b]["units"] if u["code"] == code for j in range(len(u["rows"]))]
    specs.sort(key=vnf.syl_key)
    out = []
    for spec in specs:
        b, unit, row = spec.split(":")
        b, row = int(b), int(row)
        r = next(u for u in books[b]["units"] if u["code"] == unit)["rows"][row]
        for si, s in enumerate(r["secs"]):
            chunks = vnf.section_pages(s)
            for n, lines in enumerate(chunks):
                title = s["t"] + (f" ({n + 1}/{len(chunks)})" if len(chunks) > 1 else "")
                out.append(dict(book=b, row=offset[(b, unit)] + row, sec=si, part=n, parts=len(chunks), title=title, lines=lines))
    return out


def main(pack, code, src, zips, title, url):
    from PIL import Image
    drawn = json.load(open(f"{src}/pages.json"))
    mine = pages_with_places(code)
    assert len(drawn) == len(mine), (len(drawn), len(mine))
    for i, (d, m) in enumerate(zip(drawn, mine)):
        assert d["title"] == m["title"] and d["lines"] == m["lines"], f"page {i} no longer matches the notes: {d['title']}"
    os.makedirs(zips, exist_ok=True)
    topics = {}
    for i, m in enumerate(mine):
        topics.setdefault((m["book"], m["row"]), []).append((i, m))
    out = {}
    for (b, r), pages in topics.items():
        path = f"{zips}/{b}-{r}.zip"
        with zipfile.ZipFile(path, "w", zipfile.ZIP_STORED) as z:  # WebP is already compressed
            for i, _ in pages:
                buf = io.BytesIO()
                Image.open(f"{src}/images/page{i:03d}.jpg").convert("RGB").save(buf, "WEBP", quality=QUALITY, method=6)
                z.writestr(f"p{i:03d}.webp", buf.getvalue())
        out[f"{b}:{r}"] = {"pack": pack, "bytes": os.path.getsize(path),
                          "pages": [[m["sec"], m["part"], m["parts"], f"p{i:03d}"] for i, m in pages]}
        print(f"{b}:{r} {len(pages)} pages {os.path.getsize(path) / 1e6:.1f} MB", flush=True)
    idx_path = f"{ASSETS}/visual.json"
    idx = json.load(open(idx_path)) if os.path.exists(idx_path) else {"packs": {}, "topics": {}}
    idx["packs"][pack] = {"title": title, "url": url}
    idx["topics"] = {k: v for k, v in idx["topics"].items() if v["pack"] != pack} | out
    json.dump(idx, open(idx_path, "w"), ensure_ascii=False, separators=(",", ":"))
    total = sum(v["bytes"] for v in out.values())
    print(f"{len(mine)} pages, {len(out)} topics, {total / 1e6:.0f} MB in all -> {idx_path}")


if __name__ == "__main__":
    main(*sys.argv[1:7])
