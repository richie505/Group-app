"""Fold every dated "Update: ..." block of the Current Affairs notes (book 6) into its topic page.

    python3 tools/ca_merge_updates.py [assets_dir]

Each page's "## Update: <dates>" sections (from the daily rounds, catch-ups and the backfill) become one section,
"In the news", at the end of the page: the tables with the same header are joined into one table (exact repeats
dropped; a row about the same event gets the new facts added to it), bullets and traps follow in their order.
notelinks.json ("6:row:page:block.row") is remapped to the new places. The Today tab's list of dated updates
(edition.json caUpdates) is emptied, so it starts again with the next daily round.
"""
import json, re, sys

A = sys.argv[1] if len(sys.argv) > 1 else "app/src/group2/assets"
J = lambda p: json.load(open(f"{A}/{p}", encoding="utf8"))
W = lambda p, o: open(f"{A}/{p}", "w", encoding="utf8").write(json.dumps(o, ensure_ascii=False, separators=(",", ":")))
txt = lambda runs: "".join(x[0] for x in runs)
norm = lambda s: re.sub(r"[^a-z0-9]+", " ", s.lower()).strip()
HEAD = "In the news"


def is_upd(bl):
    return bl["k"] == "h" and txt(bl.get("x", [])).strip().startswith("Update:")


def merge_page(blocks):
    """-> new blocks, {old ref: new ref} (refs "bi" or "bi.ri")."""
    if not any(is_upd(b) for b in blocks):
        return blocks, None
    body, upd, inside = [], [], False
    for i, bl in enumerate(blocks):
        if is_upd(bl):
            inside = True
            continue
        if bl["k"] == "h" and inside:
            inside = False  # a real heading after an update section starts body text again
        (upd if inside else body).append((i, bl))
    out, ref = [], {}
    for i, bl in body:
        ref[str(i)] = str(len(out))
        for ri in range(len(bl.get("r", []))):
            ref[f"{i}.{ri}"] = f"{len(out)}.{ri}"
        out.append(bl)
    if not upd:
        return out, ref
    if out:  # a page made only of updates needs no extra heading
        out.append({"k": "h", "x": [[HEAD, 0]]})
    tables = {}  # header key -> index in out
    for i, bl in upd:
        if bl["k"] != "t":
            ref[str(i)] = str(len(out))
            out.append(bl)
            continue
        hk = tuple(norm(txt(h)) for h in bl.get("h", []))
        if len(hk) == 2:
            hk = ("two columns",)  # "Event | Key facts", "Fact | Key detail" ... read the same way
        if hk not in tables:
            tables[hk] = len(out)
            out.append({**bl, "r": []})
        ti = tables[hk]
        ref[str(i)] = str(ti)
        rows = out[ti]["r"]
        keys = [norm(" ".join(txt(c) for c in r)) for r in rows]
        firsts = [norm(txt(r[0])) if r else "" for r in rows]
        for ri, r in enumerate(bl.get("r", [])):
            full, first = norm(" ".join(txt(c) for c in r)), norm(txt(r[0])) if r else ""
            if full in keys:
                ref[f"{i}.{ri}"] = f"{ti}.{keys.index(full)}"
                continue
            if first and first in firsts and len(rows[firsts.index(first)]) == len(r) and len(r) > 1:
                k = firsts.index(first)
                old = rows[k]
                for j in range(1, len(r)):
                    if norm(txt(r[j])) and norm(txt(r[j])) not in norm(txt(old[j])):
                        old[j] = old[j] + [["; ", 0]] + r[j]
                keys[k] = norm(" ".join(txt(c) for c in old))
                ref[f"{i}.{ri}"] = f"{ti}.{k}"
                continue
            ref[f"{i}.{ri}"] = f"{ti}.{len(rows)}"
            rows.append(r); keys.append(full); firsts.append(first)
    return out, ref


def main():
    bk, nl, ed = J("book6.json"), J("notelinks.json"), J("edition.json")
    rows = [r for u in bk["units"] for r in u["rows"]]
    remap, pages, before, after = {}, 0, 0, 0
    for ri, r in enumerate(rows):
        for k, s in enumerate(r["secs"]):
            before += sum(len(b.get("r", [])) for b in s["b"] if b["k"] == "t")
            new, ref = merge_page(s["b"])
            if ref is not None:
                s["b"] = new; pages += 1
                remap[(ri, k)] = ref
            after += sum(len(b.get("r", [])) for b in s["b"] if b["k"] == "t")
    moved = lost = 0
    for qid, refs in list(nl.items()):
        out = []
        for x in refs:
            p = x.split(":")
            if p[0] == "6" and (int(p[1]), int(p[2])) in remap:
                m = remap[(int(p[1]), int(p[2]))].get(p[3])
                if m is None:
                    lost += 1
                    continue
                p[3] = m; moved += 1
            out.append(":".join(p))
        if out: nl[qid] = out
        else: del nl[qid]
    ed["caUpdates"] = []
    W("book6.json", bk); W("notelinks.json", nl); W("edition.json", ed)
    print(f"{pages} pages merged; table rows {before} -> {after}; notes links remapped {moved}, dropped {lost}")


if __name__ == "__main__":
    main()
