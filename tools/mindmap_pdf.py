"""Render the subject scene files (tools/mindmap.py scenes) to PDFs with bookmarks, then zip them.

    python3 tools/mindmap_pdf.py [subject-file-prefix ...]   -> data/mindmap/pdf/<subject>.pdf
    python3 tools/mindmap_pdf.py --zip                      -> data/mindmap/APPSC-Group2-Mind-Maps.zip

The Excalidraw renderer (tools/mindmap_render.js + tools/mindmap_page.html) runs in RENDER_DIR, which holds
node_modules with @excalidraw/excalidraw 0.17.6, react 18.3.1, react-dom 18.3.1 and fonts.css; it is served on
127.0.0.1:8765 while rendering. Pages are rendered in chunks and merged with pypdf; bookmarks follow each
page's path (subject > unit > section).
"""
import glob, json, os, shutil, subprocess, sys, time, zipfile
from pypdf import PdfReader, PdfWriter

R = os.environ.get("RENDER_DIR", "/tmp/claude-0/-home-user/4666e051-48dd-5910-831c-f2c172f98923/scratchpad/exr")
B = os.environ.get("MM_BUILD", "data/mindmap/build")
OUT = os.environ.get("MM_OUT", "data/mindmap/pdf")
CHUNK = 40


def serve():
    try:
        import urllib.request
        urllib.request.urlopen("http://127.0.0.1:8765/page.html", timeout=2)
    except Exception:
        subprocess.Popen([sys.executable, "-m", "http.server", "8765", "--bind", "127.0.0.1"], cwd=R,
                         stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        time.sleep(1.5)


def render(scenes, pdf):
    tmp = os.path.join(R, "chunk.json")
    json.dump([{"elements": s["elements"]} for s in scenes], open(tmp, "w"), ensure_ascii=False)
    env = dict(os.environ, NODE_PATH=subprocess.run(["npm", "root", "-g"], capture_output=True, text=True).stdout.strip())
    r = subprocess.run(["node", "render.js", "chunk.json", os.path.abspath(pdf)], cwd=R, env=env, capture_output=True, text=True)
    if r.returncode:
        raise RuntimeError(r.stderr[-800:])


def subject(path):
    name = os.path.basename(path)[:-5]
    scenes = json.load(open(path))
    os.makedirs(OUT, exist_ok=True)
    parts = []
    for k in range(0, len(scenes), CHUNK):
        p = f"{OUT}/.{name}.{k // CHUNK:03d}.pdf"
        render(scenes[k:k + CHUNK], p)
        parts.append(p)
        print(f"  {name}: {min(k + CHUNK, len(scenes))}/{len(scenes)} pages", flush=True)
    w = PdfWriter()
    for p in parts:
        w.append(PdfReader(p))
    # bookmarks: subject > unit > section, at each path's first page
    marks = {}
    for i, s in enumerate(scenes):
        path = tuple(s["path"])
        for d in range(1, len(path) + 1):
            key = path[:d]
            if key not in marks:
                parent = marks.get(key[:-1])
                marks[key] = w.add_outline_item(key[-1], i, parent=parent)
    w.add_metadata({"/Title": name.split("-", 2)[-1].replace("-", " ") + " - APPSC Group 2 mind maps"})
    final = f"{OUT}/{name}.pdf"
    with open(final, "wb") as f:
        w.write(f)
    for p in parts:
        os.remove(p)
    print(name, len(scenes), "pages", round(os.path.getsize(final) / 1e6, 1), "MB")


def zip_all():
    z = "data/mindmap/APPSC-Group2-Mind-Maps.zip"
    with zipfile.ZipFile(z, "w", zipfile.ZIP_DEFLATED) as zf:
        for f in sorted(glob.glob(f"{OUT}/*.pdf")):
            zf.write(f, "APPSC-Group2-Mind-Maps/" + os.path.basename(f))
    print(z, round(os.path.getsize(z) / 1e6, 1), "MB")


if __name__ == "__main__":
    if "--zip" in sys.argv:
        zip_all()
    else:
        serve()
        want = sys.argv[1:]
        for f in sorted(glob.glob(f"{B}/*.json")):
            if not want or any(os.path.basename(f).startswith(w) for w in want):
                subject(f)
