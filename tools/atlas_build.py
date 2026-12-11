#!/usr/bin/env python3
"""Group 2 Map tab: the atlas (owner, 10 Dec 2026) - political and physical maps of India, Andhra Pradesh and the
world, like a school atlas, under every topic map and as six maps of their own.

Writes:
  app/src/group2/assets/atlas.json   the base maps drawn under any topic:
      relief  per view (IN, AP, W): sea-depth and land-height bands (ETOPO1 elevation, NOAA), lakes, glaciers and
              rivers (Natural Earth)
      col     a colour number for each state, AP district and country (neighbours never share one), for the
              political map; lab: where each one's name goes
  app/src/group2/assets/map.json     six "Atlas" layers put first: India political / physical, AP political /
      physical, world political / physical. Each place carries what kind it is (capital, peak, pass, range ...),
      its height where it has one, the notes' sentences that name it and the PYQs that name it, like every map item.

Coordinates are never typed in: GeoNames (CC BY 4.0), Natural Earth (public domain) and the Wikidata cache of
tools/map_build.py (tools/data/map_wikidata.json). A name not found is left out and reported.

Data (downloaded once into <geo dir>, not shipped raw):
  etopo_in.csv, etopo_ap.csv, etopo_w.csv   ETOPO1 via NOAA ERDDAP (etopo180), 3', 1' and 30' grids
  ne_10m_*.geojson, ne_50m_admin_0_countries.geojson   Natural Earth
  IN.zip                                    GeoNames India

    python3 -X utf8 tools/atlas_build.py <geo dir> [assets dir=app/src/group2/assets]
"""
import collections, io, json, re, sys, unicodedata, zipfile

import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from shapely.geometry import LineString, MultiLineString, Point, Polygon, box, shape
from shapely.ops import polylabel, unary_union

GEO = sys.argv[1]
A = sys.argv[2] if len(sys.argv) > 2 else "app/src/group2/assets"
BOX = {"IN": (60.0, 2.0, 102.0, 40.0), "AP": (75.0, 11.0, 87.0, 21.0), "W": (-180.0, -85.0, 180.0, 85.0)}
J = lambda p: json.load(open(p, encoding="utf8"))


def fold(s):
    s = unicodedata.normalize("NFKD", s or "")
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in s if not unicodedata.combining(c)).lower()).strip()


def rnd(x, y, k=3):
    return [round(float(x), k), round(float(y), k)]


# ---------------------------------------------------------------- relief
SEA = [-200, -2000]                      # drawn deepest last: shelf is the background
LAND = [200, 500, 1000, 2000, 3000, 4500]


def grid(name):
    a = np.genfromtxt(f"{GEO}/{name}", delimiter=",", skip_header=2)
    lats, lons = np.unique(a[:, 0]), np.unique(a[:, 1])
    z = np.full((len(lats), len(lons)), np.nan)
    li = {v: i for i, v in enumerate(lats)}
    lo = {v: i for i, v in enumerate(lons)}
    for la, ln, v in a:
        z[li[la], lo[ln]] = v
    return lons, lats, z


def bands(lons, lats, z, levels, above, tol, min_area, clip):
    out = []
    for t in levels:
        lv = [t, 1e6] if above else [-1e6, t]
        cs = plt.contourf(lons, lats, z, levels=lv)
        rings = []
        for path in cs.get_paths():
            for poly in path.to_polygons():
                if len(poly) < 4:
                    continue
                p = Polygon(poly)
                if not p.is_valid:
                    p = p.buffer(0)
                if p.is_empty or abs(Polygon(poly).area) < min_area:
                    continue
                r = LineString(poly).simplify(tol)
                cs_ = list(r.coords)
                if len(cs_) >= 4:
                    rings.append([v for c in cs_ for v in rnd(c[0], c[1], 3 if tol < 0.05 else 2)])
        plt.close("all")
        out.append({"e": t, "r": rings})
    return out


def clip_rings(geoms, bx, tol, min_area, k=3):
    rings = []
    B = box(*bx)
    for g in geoms:
        g = g.intersection(B)
        if g.is_empty:
            continue
        polys = [g] if g.geom_type == "Polygon" else [x for x in getattr(g, "geoms", []) if x.geom_type == "Polygon"]
        for p in polys:
            if p.area < min_area:
                continue
            p = p.simplify(tol, preserve_topology=True)
            for ring in [p.exterior] + list(p.interiors):
                cs_ = list(ring.coords)
                if len(cs_) >= 4:
                    rings.append([v for c in cs_ for v in rnd(c[0], c[1], k)])
    return rings


def lines_in(geoms, bx, tol, k=3):
    out = []
    B = box(*bx)
    for g in geoms:
        g = g.intersection(B)
        if g.is_empty:
            continue
        ls = [g] if g.geom_type == "LineString" else [x for x in getattr(g, "geoms", []) if x.geom_type == "LineString"]
        for l in ls:
            l = l.simplify(tol)
            cs_ = list(l.coords)
            if len(cs_) >= 2:
                out.append([v for c in cs_ for v in rnd(c[0], c[1], k)])
    return out


def ne(name):
    """Natural Earth features, their property names in lower case (some files use NAME, FEATURECLA ...)."""
    fs = J(f"{GEO}/{name}.geojson")["features"]
    for f in fs:
        f["properties"] = {k.lower(): v for k, v in f["properties"].items()}
    return fs


# ---------------------------------------------------------------- notes and PYQs
def runs_text(r):
    if isinstance(r, str):
        return r
    out = []
    for x in r or []:
        if isinstance(x, list) and x and isinstance(x[0], str):
            out.append(x[0])
        elif isinstance(x, list):
            out.append(runs_text(x))
    return "".join(out)


SENT = []
ix = J(f"{A}/index.json")
for b in range(1, 7):
    bk = J(f"{A}/book{b}.json")
    rows = [r for u in bk["units"] for r in u["rows"]]
    for ri, row in enumerate(rows):
        if ix["books"][b - 1]["rows"][ri].get("hide"):
            continue
        for si, sec in enumerate(row["secs"]):
            for bl in sec["b"]:
                if bl.get("k") == "h":
                    continue
                lines = [" · ".join(runs_text(c) for c in rr) for rr in bl.get("r", [])] if bl.get("k") == "t" else [runs_text(bl.get("x", []))]
                for line in lines:
                    for s in re.split(r"(?<=[.;!?])\s+(?=[A-Z(])", line):
                        s = re.sub(r"\s+", " ", s).strip()
                        if 25 <= len(s) <= 400:
                            SENT.append((b, ri, si, s))
SENT_F = [fold(s[3]) for s in SENT]
PYQ = []
for b in range(1, 7):
    for r, qs in J(f"{A}/mcq{b}.json")["rows"].items():
        for q in qs:
            if q["id"].startswith("y"):
                PYQ.append((q["id"], fold(q.get("s", "") + " " + " ".join(q.get("o", [])))))


def rx(terms):
    terms = [fold(t) for t in terms if t and len(fold(t)) >= 3]
    return re.compile(r"(?<![a-z])(" + "|".join(re.escape(t) for t in sorted(set(terms), key=len, reverse=True)) + r")(?![a-z])") if terms else None


def notes_for(terms, prefer_book=4, limit=3):
    pat = rx(terms)
    if pat is None:
        return [], None, []
    hits = [i for i, f in enumerate(SENT_F) if pat.search(f)]
    hits.sort(key=lambda i: (SENT[i][0] != prefer_book, abs(len(SENT[i][3]) - 140)))
    pick = hits[:limit]
    secs = collections.Counter((SENT[i][0], SENT[i][1], SENT[i][2]) for i in hits)
    page = list(secs.most_common(1)[0][0]) if secs else None
    qs = [i for i, t in PYQ if pat.search(t)][:60]
    return [[SENT[i][3], SENT[i][0], SENT[i][1], SENT[i][2]] for i in pick], page, qs


# ---------------------------------------------------------------- gazetteer
z = zipfile.ZipFile(f"{GEO}/IN.zip")
GN = collections.defaultdict(list)
for l in z.read("IN.txt").decode("utf8").splitlines():
    r = l.split("\t")
    for n in [r[1], r[2]] + r[3].split(","):
        if n:
            GN[fold(n)].append(r)
WD = J("tools/data/map_wikidata.json")
NE_REG = {fold({k.lower(): v for k, v in x["properties"].items()}.get("name") or ""): x for x in J(f"{GEO}/ne_10m_geography_regions_polys.geojson")["features"]}
missing = []


AREA = {}  # state / district name -> shape, for "the place must fall inside"


def gn(names, classes="T", codes=None, near=None, within=None):
    """[lon, lat, elevation] of the first name GeoNames knows in the given feature classes (codes preferred);
    with `within` (a state or district name), only a place inside it."""
    for n in names:
        c = [r for r in GN.get(fold(n), []) if r[6] in classes]
        if within and within in AREA:
            c = [r for r in c if AREA[within].buffer(0.08).contains(Point(float(r[5]), float(r[4])))]
        if codes:
            c.sort(key=lambda r: (r[7] not in codes, -int(r[14] or 0)))
        if near:
            c = [r for r in c if abs(float(r[4]) - near[1]) < 4 and abs(float(r[5]) - near[0]) < 4] or c
        if c:
            r = c[0]
            el = int(r[15]) if r[15] not in ("", "-9999") else (int(r[16]) if r[16] not in ("", "-9999") else None)
            return float(r[5]), float(r[4]), el
    for n in names:
        f = NE_REG.get(fold(n).replace(" range", " ra"))
        if f is not None:
            g = shape(f["geometry"]).buffer(0)
            g = max(g.geoms, key=lambda q: q.area) if g.geom_type == "MultiPolygon" else g
            pt = polylabel(g, 0.05)
            if not within or within not in AREA or AREA[within].buffer(0.5).contains(pt):
                return pt.x, pt.y, None
    for n in names:
        for k in (n, n.title()):
            if WD.get(k):
                _, la, lo = WD[k][0][:3]
                if not within or within not in AREA or AREA[within].buffer(0.5).contains(Point(lo, la)):
                    return lo, la, None
    return None


# ---------------------------------------------------------------- items
def item(name, kind, ll=None, lines=None, desc="", rank=5, terms=(), el=None, label=False):
    facts, page, qs = notes_for([name] + list(terms))
    it = {"t": "l" if lines else "p", "n": name, "y": kind, "rk": rank, "f": facts, "q": qs}
    if ll:
        it["ll"] = rnd(ll[0], ll[1])
    if lines:
        # the app reads an item's lines as [[lon, lat], ...] (the base maps' rings stay flat)
        it["ln"] = [[l[i:i + 2] for i in range(0, len(l), 2)] for l in lines]
    if page:
        it["l"] = page
    d = desc
    if el:
        d = (d + " · " if d else "") + f"{el:,} m"
    if d:
        it["d"] = d
    if label:
        it["lab"] = 1
    return it


def place(name, kind, desc="", rank=5, names=(), classes="T", codes=None, terms=(), label=False, near=None, need_el=False, within=None):
    g = gn([name] + list(names), classes, codes, near, within)
    if not g:
        missing.append(f"{kind}: {name}")
        return None
    return item(name, kind, ll=g[:2], desc=desc, rank=rank, terms=list(names) + list(terms), el=g[2] if need_el else None, label=label)


def keep(xs):
    return [x for x in xs if x]


# ---------------------------------------------------------------- India: political
CAPITALS = [  # state / UT, capital, other names of the capital
    ("Andhra Pradesh", "Amaravati", ()), ("Arunachal Pradesh", "Itanagar", ()), ("Assam", "Dispur", ()),
    ("Bihar", "Patna", ()), ("Chhattisgarh", "Raipur", ()), ("Goa", "Panaji", ("Panjim",)),
    ("Gujarat", "Gandhinagar", ()), ("Haryana", "Chandigarh", ()), ("Himachal Pradesh", "Shimla", ()),
    ("Jharkhand", "Ranchi", ()), ("Karnataka", "Bengaluru", ("Bangalore",)), ("Kerala", "Thiruvananthapuram", ("Trivandrum",)),
    ("Madhya Pradesh", "Bhopal", ()), ("Maharashtra", "Mumbai", ("Bombay",)), ("Manipur", "Imphal", ()),
    ("Meghalaya", "Shillong", ()), ("Mizoram", "Aizawl", ()), ("Nagaland", "Kohima", ()),
    ("Odisha", "Bhubaneswar", ()), ("Punjab", "Chandigarh", ()), ("Rajasthan", "Jaipur", ()), ("Sikkim", "Gangtok", ()),
    ("Tamil Nadu", "Chennai", ("Madras",)), ("Telangana", "Hyderabad", ()), ("Tripura", "Agartala", ()),
    ("Uttar Pradesh", "Lucknow", ()), ("Uttarakhand", "Dehradun", ("Dehra Dun",)), ("West Bengal", "Kolkata", ("Calcutta",)),
    ("Andaman and Nicobar Islands (UT)", "Sri Vijaya Puram", ("Port Blair",)), ("Chandigarh (UT)", "Chandigarh", ()),
    ("Dadra and Nagar Haveli and Daman and Diu (UT)", "Daman", ()), ("Delhi (NCT)", "New Delhi", ()),
    ("Jammu and Kashmir (UT)", "Srinagar", ()), ("Ladakh (UT)", "Leh", ()), ("Lakshadweep (UT)", "Kavaratti", ()),
    ("Puducherry (UT)", "Puducherry", ("Pondicherry",)),
]
WINTER = [("Jammu", "Winter capital of Jammu and Kashmir"), ("Dharamshala", "Second (winter) capital of Himachal Pradesh"),
          ("Nagpur", "Second (winter) capital of Maharashtra"), ("Gairsain", "Summer capital of Uttarakhand")]


def india_political():
    its, seen = [], {}
    for st, cap, alt in CAPITALS:
        if cap in seen:
            seen[cap]["d"] = seen[cap]["d"] + " and of " + st.replace(" (UT)", " (Union Territory)")
            continue
        g = gn([cap] + list(alt), "P", codes=("PPLC", "PPLA", "PPLA2", "PPL"), within="Chandigarh" if cap == "Chandigarh" else None if "Lakshadweep" in st else st.replace(" (UT)", "").replace(" (NCT)", ""))
        if not g:
            missing.append(f"capital: {cap}")
            continue
        rank = 1 if cap == "New Delhi" else 2
        it = item(cap, "capital", ll=g[:2], desc=f"Capital of {st.replace(' (UT)', '').replace(' (NCT)', '')}" + (" (Union Territory)" if "(UT)" in st or "(NCT)" in st else ""),
                  rank=rank, terms=alt)
        if cap == "New Delhi":
            it["d"] = "Capital of India (and of the NCT of Delhi)"
        if cap == "Amaravati":
            it["y"] = "capital"
        seen[cap] = it
        its.append(it)
    for cap, d in WINTER:
        g = gn([cap], "P", codes=("PPLA", "PPLA2", "PPL"))
        if g:
            its.append(item(cap, "city", ll=g[:2], desc=d, rank=4))
    return its


# ---------------------------------------------------------------- India: physical
RANGES = [  # name, kind, rank, GeoNames names, extra terms
    ("Karakoram Range", "range", 2, ("Karakoram",), ()), ("Ladakh Range", "range", 3, (), ()),
    ("Zaskar Range", "range", 3, ("Zanskar Range",), ("Zanskar",)), ("Pir Panjal Range", "range", 3, ("Pir Panjal",), ()),
    ("Dhauladhar Range", "range", 3, ("Dhaola Dhar",), ("Dhauladhar",)), ("Siwalik Hills", "range", 3, ("Siwalik Range",), ("Shivalik",)),
    ("Patkai Hills", "range", 3, ("Patkai Bum", "Patkai Range"), ("Patkai",)), ("Naga Hills", "range", 4, (), ()),
    ("Mishmi Hills", "range", 4, (), ()), ("Garo Hills", "range", 3, (), ()), ("Khasi Hills", "range", 3, (), ()),
    ("Jaintia Hills", "range", 3, (), ()), ("Mizo Hills", "range", 4, ("Lushai Hills",), ("Lushai",)),
    ("Aravalli Range", "range", 2, ("Aravalli Range", "Arāvalli Range"), ("Aravalli", "Aravallis")),
    ("Vindhya Range", "range", 2, (), ("Vindhyas", "Vindhyan")), ("Satpura Range", "range", 2, ("Sātpura Range",), ("Satpura",)),
    ("Kaimur Range", "range", 4, ("Kaimur Hills",), ("Kaimur",)), ("Maikal Range", "range", 3, ("Maikala Range",), ("Maikal",)),
    ("Mahadeo Hills", "range", 4, (), ()), ("Rajmahal Hills", "range", 3, (), ()),
    ("Western Ghats", "range", 1, (), ("Sahyadri",)), ("Eastern Ghats", "range", 1, (), ()),
    ("Nilgiri Hills", "range", 3, (), ("Nilgiris",)), ("Anaimalai Hills", "range", 3, (), ("Anamalai",)),
    ("Cardamom Hills", "range", 3, (), ()), ("Palni Hills", "range", 4, (), ("Palani Hills",)),
    ("Shevaroy Hills", "range", 4, (), ("Servarayan",)), ("Javadi Hills", "range", 4, (), ()),
    ("Ajanta Range", "range", 4, (), ()),
    ("Deccan Plateau", "plateau", 1, (), ("Deccan",)), ("Malwa Plateau", "plateau", 2, (), ("Malwa",)),
    ("Chota Nagpur Plateau", "plateau", 2, (), ("Chotanagpur", "Chota Nagpur")),
    ("Meghalaya Plateau", "plateau", 2, ("Shillong Plateau",), ("Shillong plateau",)), ("Bundelkhand", "plateau", 3, (), ()),
    ("Baghelkhand", "plateau", 4, (), ()), ("Thar Desert", "desert", 1, ("Great Indian Desert", "Thar"), ("Great Indian Desert",)),
    ("Rann of Kutch", "plain", 2, ("Great Rann of Kutch", "Rann of Kachchh", "Rann of Kutch"), ("Rann of Kachchh",)),
    ("Indo-Gangetic Plain", "plain", 1, (), ("Ganga plain", "Gangetic plain", "Northern Plains")),
    ("Sundarbans", "plain", 3, (), ("Sunderbans",)),
]
PEAKS = [
    ("K2 (Godwin Austen)", 1, ("K2", "Godwin Austen"), "Highest peak in India (in PoK–Gilgit, claimed by India)"),
    ("Kanchenjunga", 1, ("Kangchenjunga", "Kanchenjunga"), "Highest peak wholly in India's territory (Sikkim)"),
    ("Nanda Devi", 2, (), "Highest peak wholly within India"), ("Kamet", 3, (), ""), ("Saltoro Kangri", 3, (), ""),
    ("Trisul", 4, (), ""), ("Mount Everest", 1, ("Mount Everest", "Sagarmatha"), "World's highest (Nepal–China)"),
    ("Anamudi", 2, ("Anai Mudi", "Anaimudi"), "Highest peak of peninsular India (Kerala)"),
    ("Doddabetta", 2, ("Doda Betta",), "Highest peak of the Nilgiris"), ("Mahendragiri", 3, (), "Eastern Ghats, Odisha"),
    ("Arma Konda", 2, ("Arma Konda", "Jindhagada"), "Highest peak of Andhra Pradesh and the Eastern Ghats"),
    ("Guru Shikhar", 2, ("Guru Sikhar", "Gurushikhar"), "Highest peak of the Aravallis (Mount Abu)"),
    ("Dhupgarh", 3, (), "Highest point of the Satpuras (Pachmarhi)"), ("Saramati", 3, ("Mount Saramati",), "Highest peak of Nagaland"),
    ("Kalsubai", 3, (), "Highest peak of Maharashtra (Western Ghats)"), ("Amarkantak", 3, (), "Source of the Narmada and Son"),
]
PASSES = [
    ("Karakoram Pass", 3), ("Khardung La", 3), ("Zoji La", 2), ("Banihal Pass", 3), ("Pir Panjal Pass", 4), ("Rohtang Pass", 2),
    ("Bara Lacha La", 3), ("Shipki La", 2), ("Mana Pass", 3), ("Niti Pass", 3), ("Lipulekh Pass", 3), ("Nathu La", 2),
    ("Jelep La", 3), ("Bomdi La", 3), ("Sela Pass", 3), ("Diphu Pass", 3), ("Palghat Gap", 2), ("Thal Ghat", 3), ("Bhor Ghat", 3),
]
PASS_NAMES = {"Rohtang Pass": ("Rohtang La",), "Lipulekh Pass": ("Lipulekh", "Lipu Lekh"), "Bara Lacha La": ("Baralacha La", "Bara Lacha La"),
              "Palghat Gap": ("Palakkad Gap", "Palghat Gap"), "Bhor Ghat": ("Borghat Pass",), "Sela Pass": ("Se La",)}
LAKES = [("Wular Lake", 2, "Largest freshwater lake of India"), ("Dal Lake", 3, ""), ("Chilika Lake", 1, "Largest brackish-water lagoon of India"),
         ("Pulicat Lake", 2, "Second largest brackish lagoon"), ("Kolleru Lake", 2, "Largest freshwater lake of AP"), ("Loktak Lake", 2, "Phumdis; Keibul Lamjao, the only floating national park"),
         ("Sambhar Lake", 2, "Largest inland salt lake"), ("Vembanad Lake", 2, "Longest lake of India"), ("Pangong Tso", 3, ""), ("Tso Moriri", 3, ""),
         ("Hussain Sagar", 4, ""), ("Lonar Crater Lake", 3, "Meteor-impact crater lake")]
GLACIERS = [("Siachen Glacier", 2), ("Gangotri Glacier", 2, ), ("Zemu Glacier", 3), ("Milam Glacier", 3), ("Pindari Glacier", 3)]
ISLANDS = [("Majuli", 2, ("Majuli Island",), "Largest river island"), ("Barren Island", 2, (), "India's only active volcano"),
           ("Narcondam Island", 3, ("Narcondam",), "Dormant volcano"), ("Sriharikota", 2, ("Sriharikota Island",), "ISRO launch site"),
           ("Pamban Island", 3, ("Rameswaram",), "Rameswaram"), ("Car Nicobar", 3, ("Car Nicobar Island",), ""),
           ("Great Nicobar", 3, ("Great Nicobar Island",), "Indira Point, India's southernmost point"),
           ("Little Andaman", 3, (), ""), ("Kavaratti", 3, ("Kavaratti Island",), "Lakshadweep")]
WATERS = [("Arabian Sea", 1), ("Bay of Bengal", 1), ("Indian Ocean", 1), ("Andaman Sea", 2), ("Laccadive Sea", 2),
          ("Gulf of Khambhat", 2), ("Gulf of Kutch", 2), ("Gulf of Mannar", 2), ("Palk Strait", 2)]
CHANNELS = [("Ten Degree Channel", 2, "Andaman and Nicobar", 92.5, 10.0), ("Nine Degree Channel", 3, "Kavaratti and Minicoy", 73.0, 9.0),
            ("Eight Degree Channel", 3, "Minicoy and the Maldives", 73.0, 8.0), ("Duncan Passage", 3, "South and Little Andaman", 92.6, 11.0)]
RIVERS_IN = {  # Natural Earth name -> name in the app, rank
    "Indus": ("Indus", 1), "Jhelum": ("Jhelum", 2), "Chenab": ("Chenab", 2), "Ravi": ("Ravi", 3), "Beas": ("Beas", 3), "Sutlej": ("Sutlej", 2),
    "Ganges": ("Ganga", 1), "Yamuna": ("Yamuna", 1), "Chambal": ("Chambal", 2), "Betwa": ("Betwa", 3), "Son": ("Son", 2),
    "Ghäghara": ("Ghaghara", 2), "Gandak": ("Gandak", 3), "Brahmaputra": ("Brahmaputra", 1), "Dihang": ("Dihang (Siang)", 2),
    "Luhit": ("Lohit", 3), "Tista": ("Teesta", 2), "Mahäna Nadï": ("Mahanadi", 1), "Brahmani": ("Brahmani", 3),
    "Godävari": ("Godavari", 1), "Wainganga": ("Wainganga", 3), "Indravati": ("Indravati", 3), "Krishna": ("Krishna", 1),
    "Bhima": ("Bhima", 2), "Tungabhadra": ("Tungabhadra", 2), "Penner": ("Penna (Pennar)", 2), "Cauvery": ("Kaveri", 1),
    "Kolidam": ("Kollidam", 4), "Palar": ("Palar", 3), "Narmada": ("Narmada", 1), "Tapi": ("Tapi", 1), "Mahi": ("Mahi", 2),
    "Banas": ("Banas", 3), "Parbati": ("Parbati", 4), "Tel": ("Tel", 4), "Sankh": ("Sankh", 4),
}
RIVER_POINTS = [("Kosi", 2, ("Kosi River", "Koshi")), ("Damodar", 2, ("Damodar River",)), ("Subarnarekha", 3, ("Subarnarekha River",)),
                ("Sabarmati", 2, ("Sabarmati River",)), ("Luni", 2, ("Luni River",)), ("Gomti", 3, ("Gomati River", "Gumti")),
                ("Barak", 3, ("Barak River",)), ("Periyar", 3, ("Periyar River",)), ("Vaigai", 3, ("Vaigai River",))]


def ne_points(name_keys, feats, key="name"):
    out = {}
    for x in feats:
        n = x["properties"].get(key) or x["properties"].get(key.upper())
        if n:
            out[fold(n)] = x
    return out


def india_physical(rivers):
    its = []
    for name, kind, rank, names, terms in RANGES:
        it = place(name, kind, rank=rank, names=names, classes="TLH", codes=("MTS", "HLLS", "PLAT", "RGN", "DSRT", "PLN", "MRSH", "SALT"), terms=terms, label=True,
                   desc={"range": "Mountain range / hills", "plateau": "Plateau", "desert": "Desert", "plain": "Plain / lowland"}[kind])
        its.append(it)
    for name, rank, names, desc in PEAKS:
        its.append(place(name, "peak", desc=desc or "Peak", rank=rank, names=names, classes="T", codes=("MT", "PK"), need_el=True))
    for name, rank in PASSES:
        its.append(place(name, "pass", desc="Pass", rank=rank, names=PASS_NAMES.get(name, ()), classes="T", codes=("PASS", "VAL", "GAP"), need_el=True))
    for name, rank, desc in LAKES:
        its.append(place(name, "lake", desc=desc or "Lake", rank=rank, classes="H", codes=("LK", "LGN", "LKN", "LKI")))
    for g in GLACIERS:
        its.append(place(g[0], "glacier", desc="Glacier", rank=g[1], classes="H", codes=("GLCR",)))
    for name, rank, names, desc in ISLANDS:
        its.append(place(name, "island", desc=desc or "Island", rank=rank, names=names, classes="T", codes=("ISL", "ISLS")))
    marine = ne_points(None, ne("ne_10m_geography_marine_polys"))
    for name, rank in WATERS:
        f = marine.get(fold(name)) or marine.get(fold(name.replace("Khambhat", "Khambhät")))
        if f is None:
            missing.append(f"sea: {name}")
            continue
        p = polylabel(shape(f["geometry"]).buffer(0) if shape(f["geometry"]).geom_type == "Polygon" else max(shape(f["geometry"]).geoms, key=lambda g: g.area), 0.05)
        its.append(item(name, "sea", ll=(p.x, p.y), desc="Sea / gulf / strait", rank=rank, label=True))
    for name, rank, between, lon, lat in CHANNELS:
        # a channel is named for the latitude it runs along: its label sits on that line
        its.append(item(name, "sea", ll=(lon, lat), desc=f"Channel between {between}", rank=rank, label=True))
    for nm, (app, rank) in RIVERS_IN.items():
        if nm in rivers:
            its.append(item(app, "river", lines=rivers[nm], desc="River", rank=rank, terms=[nm, app.split(" (")[0]]))
        else:
            missing.append(f"river: {nm}")
    for name, rank, names in RIVER_POINTS:
        its.append(place(name, "river", desc="River (mouth / course point; its line is not in the map data)", rank=rank, names=names, classes="H", codes=("STM",)))
    return keep(its)


# ---------------------------------------------------------------- Andhra Pradesh
AP_HQ = [  # district (as on the map), headquarters, other names
    ("Srikakulam", "Srikakulam", ()), ("Vizianagaram", "Vizianagaram", ()), ("Parvathipuram Manyam", "Parvathipuram", ("Parvatipuram", "Parvathipuram")),
    ("Alluri Sitharama Raju", "Paderu", ()), ("Visakhapatnam", "Visakhapatnam", ("Vishakhapatnam",)), ("Anakapalli", "Anakapalle", ("Anakapalli",)),
    ("Kakinada", "Kakinada", ()), ("East Godavari", "Rajahmundry", ("Rajamahendravaram",)), ("Konaseema", "Amalapuram", ()),
    ("Eluru", "Eluru", ()), ("West Godavari", "Bhimavaram", ()), ("NTR", "Vijayawada", ()), ("Krishna", "Machilipatnam", ()),
    ("Palnadu", "Narasaraopet", ()), ("Guntur", "Guntur", ()), ("Bapatla", "Bapatla", ()), ("Prakasam", "Ongole", ()),
    ("Sri Potti Sriramulu Nellore", "Nellore", ()), ("Kurnool", "Kurnool", ()), ("Nandyal", "Nandyal", ()),
    ("Anantapuramu", "Anantapur", ("Anantapuramu",)), ("Sri Sathya Sai", "Puttaparthi", ()), ("YSR", "Kadapa", ("Cuddapah",)),
    ("Annamayya", "Rayachoti", ()), ("Tirupati", "Tirupati", ()), ("Chittoor", "Chittoor", ()),
    ("Polavaram", "Rampachodavaram", ("Rampachodavaram",)), ("Markapuram", "Markapur", ("Markapuram",)),
]
AP_PHYS = [
    ("Eastern Ghats", "range", 1, (), ()), ("Nallamala Hills", "range", 1, (), ("Nallamalas", "Nallamala")),
    ("Velikonda Range", "range", 2, ("Velikonda",), ("Velikonda",)), ("Seshachalam Hills", "range", 2, (), ("Seshachalam",)),
    ("Palkonda Hills", "range", 2, ("Palkonda",), ("Palkonda",)), ("Erramala Hills", "range", 3, ("Erramala", "Yerramala Hills"), ("Erramala",)),
    ("Horsley Hills", "range", 3, ("Horsley Hills",), ()), ("Lankamala Hills", "range", 3, ("Lankamala",), ("Lankamala",)),
    ("Papi Hills", "range", 3, ("Papikonda", "Papi Hills"), ("Papikonda",)), ("Araku Valley", "plain", 3, ("Araku",), ("Araku",)),
]
AP_PEAKS = [("Arma Konda", 1, ("Arma Konda", "Jindhagada"), "Highest peak of AP, Eastern Ghats")]
AP_WATER = [("Kolleru Lake", 1, "H", ("LK", "LKI"), "Largest freshwater lake of AP (Ramsar site)"), ("Pulicat Lake", 1, "H", ("LGN",), "Brackish lagoon; Sriharikota lies across it"),
            ("Sriharikota", 1, "T", ("ISL",), "Satish Dhawan Space Centre (ISRO)"), ("Hope Island", 3, "T", ("ISL",), "Off Kakinada")]
RIVERS_AP = {"Godävari": ("Godavari", 1), "Krishna": ("Krishna", 1), "Penner": ("Penna (Pennar)", 1), "Tungabhadra": ("Tungabhadra", 2)}
AP_RIVER_POINTS = [("Vamsadhara", 2, ("Vamsadhara River", "Vamsadhara")), ("Nagavali", 2, ("Nagavali River", "Languliya")),
                   ("Sabari", 3, ("Sabari River",)), ("Sileru", 3, ("Sileru River",)), ("Gundlakamma", 3, ("Gundlakamma River",)),
                   ("Swarnamukhi", 3, ("Swarnamukhi River",)), ("Chitravati", 3, ("Chitravati River",)), ("Kundu", 4, ("Kundu River", "Kundair")),
                   ("Musi", 3, ("Musi River",)), ("Munneru", 4, ("Munneru River",))]


def ap_political():
    its = []
    g = gn(["Amaravati", "Amravati"], "P", codes=("PPL", "PPLA2", "PPLA"), within="Andhra Pradesh")
    if g:
        its.append(item("Amaravati", "capital", ll=g[:2], desc="Capital of Andhra Pradesh", rank=1))
    for dist, hq, alt in AP_HQ:
        g = gn([hq] + list(alt), "P", codes=("PPLA2", "PPLA3", "PPLA", "PPL"), within=dist)
        if not g:
            missing.append(f"AP HQ: {hq}")
            continue
        new = " (new district, formed 31 Dec 2025)" if dist in ("Polavaram", "Markapuram") else ""
        its.append(item(hq, "hq", ll=g[:2], desc=f"Headquarters of {dist} district{new}", rank=2, terms=alt))
    return its


def ap_physical(rivers):
    its = []
    for name, kind, rank, names, terms in AP_PHYS:
        its.append(place(name, kind, rank=rank, names=names, classes="TL", codes=("MTS", "HLLS", "MT", "VAL"), terms=terms, label=True, within="Andhra Pradesh",
                         desc={"range": "Hill range (Eastern Ghats)", "plain": "Valley"}[kind]))
    for name, rank, names, desc in AP_PEAKS:
        its.append(place(name, "peak", desc=desc, rank=rank, names=names, classes="T", codes=("MT", "PK"), need_el=True, within="Andhra Pradesh"))
    for name, rank, cl, codes, desc in AP_WATER:
        its.append(place(name, "lake" if cl == "H" else "island", desc=desc, rank=rank, classes=cl, codes=codes, within="Andhra Pradesh"))
    for nm, (app, rank) in RIVERS_AP.items():
        if nm in rivers:
            its.append(item(app, "river", lines=rivers[nm], desc="River", rank=rank, terms=[nm, app.split(" (")[0]]))
    for name, rank, names in AP_RIVER_POINTS:
        its.append(place(name, "river", desc="River (mouth / course point)", rank=rank, names=names, classes="H", codes=("STM",), within="Andhra Pradesh"))
    return keep(its)


# ---------------------------------------------------------------- world
def world_political():
    its = []
    for x in ne("ne_10m_populated_places_simple"):
        p = x["properties"]
        if p.get("featurecla") != "Admin-0 capital" or p.get("adm0cap") != 1:
            continue
        country = p.get("adm0name") or p.get("sov0name")
        rank = 1 if p.get("scalerank", 9) <= 1 else 2 if p.get("scalerank", 9) <= 3 else 3
        its.append(item(p["name"], "capital", ll=(p["longitude"], p["latitude"]), desc=f"Capital of {country}", rank=rank, terms=()))
    return its


def world_physical(rivers_w):
    its = []
    for x in ne("ne_10m_geography_regions_polys"):
        p = x["properties"]
        cla, sr = p.get("featurecla"), p.get("scalerank", 9)
        kind = {"Range/mtn": "range", "Plateau": "plateau", "Desert": "desert", "Plain": "plain", "Basin": "plain", "Lowland": "plain",
                "Tundra": "plain", "Peninsula": None}.get(cla)
        if not kind or sr > 3 or not p.get("name"):
            continue
        g = shape(x["geometry"]).buffer(0)
        g = max(g.geoms, key=lambda q: q.area) if g.geom_type == "MultiPolygon" else g
        pt = polylabel(g, 0.2)
        nm = p["name"].title() if p["name"].isupper() else p["name"]
        nm = nm.replace(" Ra.", " Range").replace(" Mts.", " Mountains")
        its.append(item(nm, kind, ll=(pt.x, pt.y), desc=cla.replace("Range/mtn", "Mountain range"), rank=sr + 1, label=True))
    for x in ne("ne_10m_geography_regions_elevation_points"):
        p = x["properties"]
        if p.get("featurecla") != "mountain" or p.get("scalerank", 9) > 2 or not p.get("name"):
            continue
        c = x["geometry"]["coordinates"]
        its.append(item(p["name"], "peak", ll=c, desc="Peak", rank=p.get("scalerank", 2), el=p.get("elevation")))
    for x in ne("ne_10m_geography_marine_polys"):
        p = x["properties"]
        if p.get("scalerank") is None or p.get("scalerank") > 2 or not p.get("name"):
            continue
        g = shape(x["geometry"]).buffer(0)
        g = max(g.geoms, key=lambda q: q.area) if g.geom_type == "MultiPolygon" else g
        pt = polylabel(g, 0.3)
        nm = p["name"].title() if p["name"].isupper() else p["name"]
        its.append(item(nm, "sea", ll=(pt.x, pt.y), desc=(p.get("featurecla") or "sea").title(), rank=p["scalerank"] + 1, label=True))
    for nm, lines in rivers_w.items():
        its.append(item(nm, "river", lines=lines, desc="River", rank=2))
    return its


# ---------------------------------------------------------------- political colours
def colours(areas):
    geo = {a["n"]: unary_union([Polygon(r).buffer(0) for r in a["p"] if len(r) >= 3]) for a in areas}
    names = sorted(geo, key=lambda n: -geo[n].area)
    col = {}
    for n in names:
        near = {col[m] for m in col if geo[n].buffer(0.02).intersects(geo[m])}
        col[n] = next(c for c in range(8) if c not in near)
    lab = {}
    for n, g in geo.items():
        gg = max(g.geoms, key=lambda q: q.area) if g.geom_type == "MultiPolygon" else g
        try:
            p = polylabel(gg, 0.02)
        except Exception:
            p = gg.representative_point()
        lab[n] = rnd(p.x, p.y)
    return col, lab


def new_districts(M):
    """AP's 28 districts: Polavaram and Markapuram (formed 31 Dec 2025) cut from the 2022 map's 26, with their
    outlines from OpenStreetMap (tools/data/ap_new_districts.geojson, ODbL)."""
    new = {f["properties"]["name"]: shape(f["geometry"]).buffer(0) for f in J("tools/data/ap_new_districts.geojson")["features"]}
    if all(any(d["n"] == n for d in M["districts"]) for n in new):
        return
    cut = unary_union(list(new.values()))
    def rings(g):
        g = g.simplify(0.004, preserve_topology=True)
        polys = [g] if g.geom_type == "Polygon" else [x for x in getattr(g, "geoms", []) if x.geom_type == "Polygon"]
        return [[rnd(x, y) for x, y in p.exterior.coords] for p in polys if p.area > 0.0005]
    out = []
    for d in M["districts"]:
        if d["n"] in new:
            continue
        g = unary_union([Polygon(r).buffer(0) for r in d["p"] if len(r) >= 3])
        if g.intersects(cut) and g.intersection(cut).area > 0.002:
            d = {"n": d["n"], "p": rings(g.difference(cut.buffer(0.002)))}
        out.append(d)
    for n, g in new.items():
        out.append({"n": n, "p": rings(g)})
    M["districts"] = out
    if "OpenStreetMap" not in M["src"]:
        M["src"] += " AP's two new districts (Dec 2025): OpenStreetMap (ODbL)."


# ---------------------------------------------------------------- MCQs reachable from the map
ALLQ = []  # (id, raw stem + options) of every MCQ in the app, PYQs first
for b_ in range(1, 7):
    for r_, qs_ in J(f"{A}/mcq{b_}.json")["rows"].items():
        for q_ in qs_:
            ALLQ.append((q_["id"], q_.get("s", "") + " \n " + " \n ".join(q_.get("o", []))))
ALLQ.sort(key=lambda t: not t[0].startswith("y"))


_PHRASES = None


def phrase_index():
    """Every run of one to four words in the MCQs' questions and options -> the MCQs it is in (built once)."""
    global _PHRASES
    if _PHRASES is None:
        _PHRASES = collections.defaultdict(set)
        for n_, (i, t) in enumerate(ALLQ):
            words = re.findall(r"[\w'.-]+", t)
            for k in range(len(words)):
                for w in range(1, 5):
                    if k + w <= len(words):
                        _PHRASES[" ".join(words[k:k + w]).strip(".")].add(n_)
    return _PHRASES


def name_variants(n):
    """'Penna (Pennar)' -> Penna, Pennar; 'K2 (Godwin Austen)' -> K2, Godwin Austen; 'Mount Everest' also Everest."""
    out = set()
    for part in re.split(r"\s*[()/–]\s*|\s+-\s+", n):
        part = part.strip(" ,.")
        if len(part) >= 3 or part.isupper():
            out.add(part)
    for v in list(out):
        for pre in ("Mount ", "Mt. ", "Lake ", "River "):
            if v.startswith(pre) and len(v) > len(pre) + 3:
                out.add(v[len(pre):])
        for suf in (" Hills", " Glacier", " Range"):
            if v.endswith(suf) and len(v) - len(suf) >= 6:
                out.add(v[:-len(suf)])
    return out


def mcq_ids(names, cap=400):
    """Every MCQ whose question or options name the place (as written, or in capitals / title case for a longer
    name); a short name (5 letters or fewer) must match exactly, so 'Son' (the river) is not 'son'."""
    P = phrase_index()
    hits = set()
    for n in names:
        forms = {n} if len(n) <= 5 else {n, n.title(), n.upper()}
        for f in forms:
            hits |= P.get(f, set())
    return [ALLQ[k][0] for k in sorted(hits)][:cap]


# ---------------------------------------------------------------- places named in the MCQs
MCQ_KINDS = [  # layer id, title, GeoNames feature codes, symbol
    ("mcq_cities", "Cities and towns", {"P": ("PPLC", "PPLA", "PPLA2", "PPLA3", "PPL")}, "city"),
    ("mcq_history", "Historical sites, forts, caves and temples", {"S": ("HSTS", "RUIN", "ANS", "TMPL", "FT", "CSTL", "MNMT", "PAL", "CAVE", "SHRN", "MSQE", "CH"), "T": ("CAVE",)}, "site"),
    ("mcq_parks", "National parks, sanctuaries and reserves", {"L": ("PRK", "RESN", "RESW", "RESF", "RES")}, "park"),
    ("mcq_water", "Dams, reservoirs, lakes and waterfalls", {"H": ("RSV", "LK", "LKN", "LGN", "LKI", "WTRF", "CNL", "BAY", "GULF"), "S": ("DAM",)}, "lake"),
    ("mcq_coast", "Ports, islands and capes", {"S": ("PRT", "HBR"), "L": ("PRT",), "T": ("ISL", "ISLS", "CAPE", "PEN")}, "island"),
    ("mcq_relief", "Hills, peaks, passes and plateaus", {"T": ("MT", "MTS", "PK", "HLL", "HLLS", "PASS", "PLAT", "VAL", "GAP")}, "peak"),
    ("mcq_rivers", "Rivers", {"H": ("STM",)}, "river"),
]
COMMON = set("""india indian state states north south east west central great little lower upper new old river lake hill hills
temple fort port island city town nagar pur palli puram bad abad district taluk mandal village delhi east coast west coast
nanda rama sita krishna ganga lakshmi shiva vishnu buddha jain gandhi nehru raja rani maha sri shri durga kali surya chandra
bharat hindustan andhra pradesh telangana deccan canal samudram subcontinent valley mandi sagar""".split())
# the words that show an MCQ means the place, by layer
CONTEXT = {
    "mcq_cities": r"\b(city|cities|town|district|capital|located|situated|headquarter|municipal|metropolitan|port city|held at|founded)\b",
    "mcq_history": r"\b(fort|temple|cave|stupa|site|excavat|monument|mosque|palace|inscription|built|archaeolog|ruins|shrine|minar|tomb)\w*",
    "mcq_parks": r"\b(park|sanctuary|reserve|tiger|wildlife|biosphere|forest|ramsar)\w*",
    "mcq_water": r"\b(dam|reservoir|lake|canal|project|waterfall|falls|barrage|gulf|bay|irrigation)\w*",
    "mcq_coast": r"\b(port|island|cape|harbou?r|coast|archipelago)\w*",
    "mcq_relief": r"\b(hill|peak|mount|pass|plateau|range|valley|ghat|summit|highest)\w*",
    "mcq_rivers": r"\b(river|tributar|basin|flows|originat|confluence|delta)\w*",
}
TYPE_IN_NAME = re.compile(r"\b(Fort|Temple|Caves?|Stupa|Mosque|Palace|Minar|Masjid|Park|Sanctuary|Reserve|Dam|Reservoir|Lake|Canal|Falls|Barrage|Gulf|Bay|Port|Island|Islands|Cape|Hills?|Peak|Pass|Plateau|River)\b")
QTEXT = None


def add_mcq_places(M):
    """Layers of the places the MCQs name that no other map shows: GeoNames India entries of those kinds, named
    (with their capitals) in at least two MCQs; a name GeoNames gives to several places of the kind is left out
    unless one of them is a big town or a district / state seat."""
    on_map = {fold(v) for l in M["layers"] if not l["id"].startswith("mcq_") for it in l["i"] for v in name_variants(it["n"])}
    by_name = collections.defaultdict(list)
    for key, rows in GN.items():
        for r in rows:
            by_name[r[1]].append(r)
    cand = {}
    for name, rows in by_name.items():
        bare = re.sub(r"\s+(River|Lake|Fort|Island|Islands|Port|Hills?|Range|Valley|Dam|Reservoir|Canal)$", "", name)
        if (len(name) < 5 or not name[0].isupper() or fold(name) in on_map or fold(bare) in on_map or fold(name) in COMMON
                or not re.fullmatch(r"[A-Z][A-Za-z .'-]+", name) or re.match(r"(Right|Left|Bank|High Level|Low Level|Main|Branch|Link)\b", name)
                or name in ("Ganges", "Indus Valley", "Indian Subcontinent")):
            continue
        for lid, title, codes, sym in MCQ_KINDS:
            rs = [r for r in rows if r[7] in codes.get(r[6], ())]
            if not rs:
                continue
            if lid == "mcq_cities":
                rs = [r for r in rs if r[7] != "PPL" or int(r[14] or 0) >= 50000]
                if not rs:
                    continue
            big = [r for r in rs if r[7] in ("PPLC", "PPLA", "PPLA2") or int(r[14] or 0) >= 100000]
            if len(rs) > 1 and len(big) != 1 and len({(round(float(r[4])), round(float(r[5]))) for r in rs}) > 1:
                continue  # several places of that name far apart: not sure which one the MCQs mean
            pick = (big or rs)[0]
            cand.setdefault(name, (lid, sym, pick))
            break
    layers = {lid: [] for lid, *_ in MCQ_KINDS}
    for name, (lid, sym, r) in cand.items():
        ids = mcq_ids({name}, cap=2000)
        if len(ids) < 2:
            continue
        # the MCQs must use it as a place of its kind: most of them say so (or its name does: "Red Fort")
        global QTEXT
        if QTEXT is None:
            QTEXT = dict(ALLQ)
        ctx = re.compile(CONTEXT[lid], re.I)
        sure = [i for i in ids if ctx.search(QTEXT[i])]
        if not TYPE_IN_NAME.search(name):
            if len(sure) < 2 or len(sure) * 2 < len(ids):
                continue
            ids = sure
        ids = ids[:300]
        # a common English word in lower case is no place: skip names used mostly in lower case
        if len(phrase_index().get(name.lower(), ())) > 3 * len(ids):
            continue
        facts, page, _ = notes_for([name])
        ll = (float(r[5]), float(r[4]))
        kind = {"PRK": "park", "RESN": "park", "RESW": "park", "RESF": "park", "RES": "park", "DAM": "lake", "RSV": "lake", "WTRF": "lake",
                "PASS": "pass", "MT": "peak", "PK": "peak", "MTS": "range", "HLLS": "range", "PLAT": "plateau", "STM": "river",
                "ISL": "island", "ISLS": "island", "CAPE": "island", "PRT": "port", "HBR": "port"}.get(r[7], sym)
        it = {"t": "p", "n": name, "y": kind, "rk": 1 if len(ids) >= 15 else 2 if len(ids) >= 6 else 3, "ll": rnd(*ll), "f": facts, "q": ids,
              "d": f"Named in {len(ids)} of your MCQs"}
        if page:
            it["l"] = page
        layers[lid].append(it)
    out = []
    for lid, title, _, _ in MCQ_KINDS:
        its = sorted(layers[lid], key=lambda i: -len(i["q"]))
        if not its:
            continue
        ap = [i for i in its if AREA.get("Andhra Pradesh") is not None and AREA["Andhra Pradesh"].buffer(0.05).contains(Point(*i["ll"]))]
        out.append({"id": lid, "g": "Atlas: places in your MCQs", "t": f"India – {title.lower()}", "b": 4, "r": 0, "k": "places", "sc": "IN", "v": "IN", "o": "political",
                    "a": f"Places your MCQs name that the other maps do not show: {len(its)} {title.lower()}. Tap one to practise its MCQs.", "i": its})
        if len(ap) >= 3:
            out.append({"id": lid + "_ap", "g": "Atlas: places in your MCQs", "t": f"AP – {title.lower()}", "b": 4, "r": 0, "k": "places", "sc": "AP", "v": "AP", "o": "political",
                        "a": f"Andhra Pradesh's {title.lower()} named in your MCQs ({len(ap)}).", "i": ap})
    keep_ = [l for l in M["layers"] if not l["id"].startswith("mcq_")]
    first = [l for l in keep_ if l["id"].startswith("atlas_")]
    M["layers"] = first + out + [l for l in keep_ if not l["id"].startswith("atlas_")]
    print("MCQ places:", {l["id"]: len(l["i"]) for l in out})


AREA_ALIASES = {"Odisha": ("Orissa",), "Uttarakhand": ("Uttaranchal",), "Puducherry": ("Pondicherry",), "Tamil Nadu": ("Madras State",),
                "Jammu and Kashmir": ("Jammu & Kashmir", "J&K"), "YSR": ("Kadapa", "Cuddapah", "YSR Kadapa"), "Anantapuramu": ("Anantapur",),
                "Sri Potti Sriramulu Nellore": ("Nellore",), "NTR": ("NTR district",), "Konaseema": ("Konaseema", "Ambedkar Konaseema"),
                "Alluri Sitharama Raju": ("ASR district", "Alluri Sitarama Raju"), "Dadra and Nagar Haveli and Daman and Diu": ("Dadra and Nagar Haveli", "Daman and Diu"),
                "United States of America": ("USA", "United States", "U.S."), "United Kingdom": ("UK", "Britain", "England"), "Myanmar": ("Burma",),
                "Sri Lanka": ("Ceylon",), "Democratic Republic of the Congo": ("DR Congo", "Congo"), "Russia": ("Russian Federation", "USSR", "Soviet Union")}


def area_mcqs(M):
    """{'s': {state: [MCQ ids]}, 'd': {AP district: ...}, 'c': {country: ...}}: the MCQs naming each area."""
    out = {}
    for k, key in (("states", "s"), ("districts", "d"), ("countries", "c")):
        out[key] = {}
        for a_ in M[k]:
            n = a_["n"]
            names = {n} | set(AREA_ALIASES.get(n, ()))
            if key == "d" and n in ("Krishna", "Guntur", "Kurnool", "Chittoor", "Tirupati", "Eluru", "Kakinada", "Anakapalli", "Nandyal", "Bapatla", "Prakasam", "Palnadu", "Srikakulam", "Vizianagaram", "Visakhapatnam", "Polavaram", "Markapuram"):
                names = {n + " district", n + " District"} | ({n} if n not in ("Krishna", "Polavaram") else set())
            ids = mcq_ids(names, cap=600)
            if ids:
                out[key][n] = ids
    return out


def osm_extras(M):
    """What the free atlas data lacked, from OpenStreetMap (tools/data/osm_features.json, ODbL): the smaller rivers'
    whole courses (in place of a point) and a few places (Lonar Lake, Araku Valley, Hope Island)."""
    feats = J("tools/data/osm_features.json")["features"]
    skip = set()
    for lid, within in (("atlas_in_phy", None), ("atlas_ap_phy", "Andhra Pradesh")):
        l = next((x for x in M["layers"] if x["id"] == lid), None)
        if l is None:
            continue
        for name, f in feats.items():
            if name in skip:
                continue
            pt = Point(f["lon"], f["lat"])
            if within and not AREA[within].buffer(0.3).contains(pt):
                continue
            if lid == "atlas_in_phy" and f["kind"] != "river" and name not in ("Lonar Lake", "Pindari Glacier", "Saltoro Kangri"):
                continue
            old = next((i for i in l["i"] if i["n"] == name), None)
            if f["kind"] == "river" and f.get("geometry"):
                g = shape(f["geometry"]).simplify(0.01)
                ls = [g] if g.geom_type == "LineString" else list(getattr(g, "geoms", []))
                lines = [[v for c in x.coords for v in rnd(c[0], c[1])] for x in ls if len(x.coords) >= 2]
                rank = old["rk"] if old else 3
                new = item(name, "river", lines=lines, desc="River (its course from OpenStreetMap)", rank=rank, terms=[name + " River"])
            else:
                new = item(name, f["kind"], ll=(f["lon"], f["lat"]), desc=f.get("desc") or {"lake": "Lake", "plain": "Valley", "island": "Island"}.get(f["kind"], f["kind"].title()),
                           rank=3, el=f.get("el"), label=f["kind"] == "plain")
            if old:
                l["i"][l["i"].index(old)] = new
            else:
                l["i"].append(new)
    if "OpenStreetMap contributors" not in M["src"]:
        M["src"] += " Smaller rivers' courses and a few places: © OpenStreetMap contributors (ODbL)."
    if "Wikipedia" not in M["src"]:
        M["src"] += " Saltoro Kangri, Pindari Glacier: Wikipedia coordinates."


def link_mcqs(M):
    """Each place on every map (not the concept diagrams) gets every MCQ naming it, past papers first."""
    for l in M["layers"]:
        if l.get("v") == "D":
            continue
        for it in l["i"]:
            found = mcq_ids(name_variants(it["n"]))
            it["q"] = list(dict.fromkeys(it.get("q", []) + found))[:400]


def main():
    M = J(f"{A}/map.json")
    new_districts(M)
    for k in ("states", "districts"):
        for a_ in M[k]:
            AREA[a_["n"]] = unary_union([Polygon(r).buffer(0) for r in a_["p"] if len(r) >= 3])
    atlas = {"src": "Relief: ETOPO1 (NOAA). Lakes, glaciers, rivers, seas, ranges and capitals: Natural Earth (public domain). "
                     "Passes, peaks, hills, lakes, islands, capitals and headquarters: GeoNames (CC BY 4.0) and Wikidata.",
             "relief": {}, "col": {}, "lab": {}}
    for v, (f, tol, ma) in {"IN": ("etopo_in.csv", 0.04, 0.02), "AP": ("etopo_ap.csv", 0.012, 0.002), "W": ("etopo_w.csv", 0.35, 0.8)}.items():
        lons, lats, zz = grid(f)
        atlas["relief"][v] = {"sea": bands(lons, lats, zz, SEA, False, tol, ma, BOX[v]),
                              "land": bands(lons, lats, zz, LAND, True, tol, ma, BOX[v])}
    lakes = [shape(x["geometry"]) for x in ne("ne_10m_lakes") if (x["properties"].get("scalerank") or 9) <= 8]
    ice = [shape(x["geometry"]) for x in ne("ne_10m_glaciated_areas")]
    rv = collections.defaultdict(list)
    rv_rank = {}
    for x in ne("ne_10m_rivers_lake_centerlines"):
        n = x["properties"].get("name") or ""
        g = shape(x["geometry"])
        rv[n].append(g)
        rv_rank[n] = min(rv_rank.get(n, 99), x["properties"].get("scalerank") or 99)
    for v, (tl, rmax) in {"IN": (0.02, 8), "AP": (0.008, 9), "W": (0.15, 3)}.items():
        bx = BOX[v]
        atlas["relief"][v]["lakes"] = clip_rings(lakes, bx, tl, 0.001 if v != "W" else 0.3)
        atlas["relief"][v]["ice"] = clip_rings(ice, bx, tl * 2, 0.01 if v != "W" else 0.5)
        atlas["relief"][v]["rivers"] = [l for n, gs in rv.items() if rv_rank[n] <= rmax for l in lines_in(gs, bx, tl)]
    rivers_in = {n: lines_in(gs, BOX["IN"], 0.02) for n, gs in rv.items()}
    rivers_ap = {n: lines_in(gs, BOX["AP"], 0.008) for n, gs in rv.items()}
    WORLD_RIVERS = {"Nile": "Nile", "Amazonas": "Amazon", "Yangtze": "Yangtze", "Mississippi": "Mississippi", "Missouri": "Missouri",
                    "Yenisey": "Yenisei", "Ob": "Ob", "Lena": "Lena", "Congo": "Congo", "Niger": "Niger", "Volga": "Volga",
                    "Danube": "Danube", "Mekong": "Mekong", "Huang": "Huang He (Yellow River)", "Amur": "Amur", "Murray": "Murray",
                    "Paraná": "Parana", "Zambezi": "Zambezi", "Rhine": "Rhine", "Euphrates": "Euphrates", "Tigris": "Tigris",
                    "Indus": "Indus", "Ganges": "Ganga", "Brahmaputra": "Brahmaputra", "Mackenzie": "Mackenzie", "St. Lawrence": "St. Lawrence",
                    "Orinoco": "Orinoco", "Ayeyarwady": "Irrawaddy", "Salween": "Salween", "Orange": "Orange", "Limpopo": "Limpopo",
                    "Yukon": "Yukon", "Colorado": "Colorado", "Rio Grande": "Rio Grande", "Thames": "Thames", "Seine": "Seine", "Jordan": "Jordan"}
    rivers_w = collections.defaultdict(list)
    for n, app in WORLD_RIVERS.items():
        if n in rv:
            rivers_w[app] += lines_in(rv[n], BOX["W"], 0.1, k=2)
        else:
            missing.append(f"world river: {n}")
    # political colours and label points
    for k in ("states", "districts", "countries"):
        col, lab = colours(M[k])
        atlas["col"][k[0]] = col
        atlas["lab"][k[0]] = lab
    atlas["aq"] = area_mcqs(M)
    json.dump(atlas, open(f"{A}/atlas.json", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))

    # the six atlas layers, first in the map
    by = {l["id"]: l for l in M["layers"]}
    def br(i):
        return (by[i]["b"], by[i]["r"]) if i in by else (4, 0)
    L = [
        ("atlas_in_pol", "Atlas: India", "India – states, UTs and capitals", br("location"), "IN", "IN", "political", india_political(),
         "Political map: every state and union territory in its own colour, with its capital. Tap a capital for what your notes and PYQs say."),
        ("atlas_in_phy", "Atlas: India", "India – physical (relief, ranges, rivers, passes)", br("physio"), "IN", "IN", "physical", india_physical(rivers_in),
         "Physical map: land coloured by height (green low, brown high, white snow) and the sea by depth; ranges, plateaus, peaks, passes, lakes, glaciers, islands, seas and rivers."),
        ("atlas_ap_pol", "Atlas: Andhra Pradesh", "AP – 28 districts and headquarters", br("apdistricts"), "AP", "AP", "political", ap_political(),
         "Political map of Andhra Pradesh: the 28 districts in their own colours with their headquarters, and the capital Amaravati. Polavaram (from Alluri Sitharama Raju) and Markapuram (from Prakasam) were formed on 31 Dec 2025."),
        ("atlas_ap_phy", "Atlas: Andhra Pradesh", "AP – physical (hills, rivers, lakes, coast)", br("aphills"), "AP", "AP", "physical", ap_physical(rivers_ap),
         "Physical map of Andhra Pradesh: height colours, the Eastern Ghats' hill ranges, rivers, lakes and the coast."),
        ("atlas_w_pol", "Atlas: World", "World – countries and capitals", br("wgrid"), "W", "W", "political", world_political(),
         "Political map of the world: countries in their own colours with their capitals (zoom in for more labels)."),
        ("atlas_w_phy", "Atlas: World", "World – physical (relief, mountains, rivers, seas)", br("wrelief"), "W", "W", "physical", world_physical(rivers_w),
         "Physical map of the world: height and depth colours, the great mountain ranges, plateaus, deserts, peaks, rivers and seas."),
    ]
    new = [{"id": i, "g": g, "t": t, "b": b, "r": r, "k": "places", "sc": sc, "v": v, "o": o, "a": a, "i": its}
           for i, g, t, (b, r), sc, v, o, its, a in L]
    M["layers"] = new + [l for l in M["layers"] if not l["id"].startswith("atlas_")]
    if "ETOPO1" not in M["src"]:
        M["src"] += " Atlas: relief ETOPO1 (NOAA), Natural Earth, GeoNames."
    osm_extras(M)
    add_mcq_places(M)
    link_mcqs(M)
    json.dump(M, open(f"{A}/map.json", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
    for l in new:
        print(f"{l['id']}: {len(l['i'])} items, {sum(1 for it in l['i'] if it['f'])} with notes lines, {len({q for it in l['i'] for q in it['q']})} PYQs")
    print("not found:", "; ".join(missing) or "none")


if len(sys.argv) > 3 and sys.argv[3] == "relink":
    # another app's map (Rocket One-liners: its own notes pages and MCQ ids): start from the Group 2 app's map and atlas,
    # then point every place at THIS app's notes and MCQs. python3 tools/atlas_build.py <geo> <assets> relink
    _M = J("app/src/group2/assets/map.json")
    _At = J("app/src/group2/assets/atlas.json")
    _M["layers"] = [l for l in _M["layers"] if not l["id"].startswith("mcq_")]
    for a_ in _M["states"] + _M["districts"]:
        AREA[a_["n"]] = unary_union([Polygon(r).buffer(0) for r in a_["p"] if len(r) >= 3])
    for l in _M["layers"]:
        for it in l["i"]:
            facts, page, _ = notes_for(sorted(name_variants(it["n"])) or [it["n"]])
            it["f"] = facts
            it.pop("l", None)
            if page:
                it["l"] = page
            it["q"] = mcq_ids(name_variants(it["n"])) if l.get("v") == "D" else []
    add_mcq_places(_M)
    link_mcqs(_M)
    _At["aq"] = area_mcqs(_M)
    json.dump(_At, open(f"{A}/atlas.json", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
    json.dump(_M, open(f"{A}/map.json", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
    _ids = {q for l in _M["layers"] for it in l["i"] for q in it["q"]} | {q for k in _At["aq"].values() for v in k.values() for q in v}
    print("MCQs reachable from the map:", len(_ids), "of", len(ALLQ))
elif len(sys.argv) > 3 and sys.argv[3] == "link":
    # only re-link the map's places to the MCQs (after the MCQs change): python3 tools/atlas_build.py <geo> <assets> link
    _M = J(f"{A}/map.json")
    for a_ in _M["states"] + _M["districts"]:
        AREA[a_["n"]] = unary_union([Polygon(r).buffer(0) for r in a_["p"] if len(r) >= 3])
    osm_extras(_M)
    add_mcq_places(_M)
    link_mcqs(_M)
    _At = J(f"{A}/atlas.json")
    _At["aq"] = area_mcqs(_M)
    json.dump(_At, open(f"{A}/atlas.json", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
    json.dump(_M, open(f"{A}/map.json", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
else:
    main()
