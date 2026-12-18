#!/usr/bin/env python3
"""Maps for every subject (owner, 18 Dec 2026: "like that do for all the subjects too" -> "maps for every subject").

Adds to the app's Map tab (map.json, ids s_*) one map per place-based topic of Polity, Society, Economy, Science &
Technology and Current Affairs: High Courts and their benches, tribes by state, India's neighbourhood projects,
irrigation projects, AP's industrial nodes and ports, ISRO centres, nuclear plants, DRDO ranges, refineries and
oil fields, solar parks, observatories and labs, places in the news. As in tools/map_build.py:
- the places are listed here by name only; coordinates come from GeoNames (India, checked to fall inside the state
  given), Natural Earth populated places (the world) or the Wikidata cache - never typed in;
- each item carries up to 3 notes sentences that name it (with their notes page) and the ids of all MCQs that name it;
- items that neither the notes nor the MCQs name are left out (and listed when the tool runs).
Current Affairs maps are found, not listed: the towns (GeoNames, India) and cities (Natural Earth, world) that the
Current Affairs notes name, each linked to the Current Affairs MCQs that name it.
Rerunning replaces the s_* layers; run tools/map_features.py after it (by-feature maps) as before.

    python3 tools/map_subjects.py <geo dir with IN.zip, ne_10m_populated_places_simple.geojson> [assets]
"""
import collections, io, json, os, re, sys, unicodedata, zipfile

from shapely.geometry import Point, Polygon
from shapely.ops import unary_union

GEO = sys.argv[1]
A = sys.argv[2] if len(sys.argv) > 2 else "app/src/group2/assets"
J = lambda p: json.load(open(p, encoding="utf8"))


def fold(s):
    s = unicodedata.normalize("NFKD", s or "")
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in s if not unicodedata.combining(c)).lower()).strip()


# ---------------------------------------------------------------- the maps
# Place lines: "Name | state or country | at=name to look up (default: Name) | also=other names; ..."
# Region lines (view IN): "Name = state; state | also=other names"
S = []


def layer(id_, group, title, view, kind, lines, about="", book=None, symbol=""):
    S.append(dict(id=id_, g=group, t=title, v=view, k=kind, lines=lines, a=about, book=book, y=symbol))


layer("s_highcourts", "Polity", "High Courts – seats and benches", "IN", "places", """
Allahabad High Court | Uttar Pradesh | at=Prayagraj; Allahabad
Bombay High Court | Maharashtra | at=Mumbai
Calcutta High Court | West Bengal | at=Kolkata
Madras High Court | Tamil Nadu | at=Chennai
Delhi High Court | Delhi | at=New Delhi
Karnataka High Court | Karnataka | at=Bengaluru; Bangalore
Kerala High Court | Kerala | at=Kochi; Ernakulam
Gujarat High Court | Gujarat | at=Ahmedabad
Madhya Pradesh High Court | Madhya Pradesh | at=Jabalpur
Rajasthan High Court | Rajasthan | at=Jodhpur
Orissa High Court | Odisha | at=Cuttack | also=Odisha High Court
Patna High Court | Bihar | at=Patna
Punjab and Haryana High Court | Chandigarh | at=Chandigarh
Gauhati High Court | Assam | at=Guwahati | also=Guwahati High Court
Andhra Pradesh High Court | Andhra Pradesh | at=Amaravati | also=AP High Court
Telangana High Court | Telangana | at=Hyderabad
Himachal Pradesh High Court | Himachal Pradesh | at=Shimla
Jammu & Kashmir and Ladakh High Court | Jammu and Kashmir | at=Srinagar | also=High Court of Jammu and Kashmir
Jharkhand High Court | Jharkhand | at=Ranchi
Chhattisgarh High Court | Chhattisgarh | at=Bilaspur
Uttarakhand High Court | Uttarakhand | at=Nainital
Sikkim High Court | Sikkim | at=Gangtok
Tripura High Court | Tripura | at=Agartala
Meghalaya High Court | Meghalaya | at=Shillong
Manipur High Court | Manipur | at=Imphal
Supreme Court of India | Delhi | at=New Delhi | also=Supreme Court
Lucknow bench | Uttar Pradesh | at=Lucknow | also=Lucknow Bench
Nagpur bench | Maharashtra | at=Nagpur | also=Nagpur Bench
Aurangabad bench | Maharashtra | at=Aurangabad; Chhatrapati Sambhajinagar | also=Aurangabad Bench
Goa bench (Panaji) | Goa | at=Panaji | also=Goa Bench; Panaji Bench
Madurai bench | Tamil Nadu | at=Madurai | also=Madurai Bench
Dharwad bench | Karnataka | at=Dharwad | also=Dharwad Bench
Kalaburagi bench | Karnataka | at=Kalaburagi; Gulbarga | also=Kalaburagi Bench; Gulbarga Bench
Gwalior bench | Madhya Pradesh | at=Gwalior | also=Gwalior Bench
Indore bench | Madhya Pradesh | at=Indore | also=Indore Bench
Jaipur bench | Rajasthan | at=Jaipur | also=Jaipur Bench
Jalpaiguri circuit bench | West Bengal | at=Jalpaiguri | also=Jalpaiguri Bench
Port Blair circuit bench | Andaman and Nicobar Islands | at=Port Blair | also=Port Blair Bench
Kohima bench | Nagaland | at=Kohima | also=Kohima Bench
Aizawl bench | Mizoram | at=Aizawl | also=Aizawl Bench
Itanagar bench | Arunachal Pradesh | at=Itanagar | also=Itanagar Bench
Kurnool (High Court seat proposed) | Andhra Pradesh | at=Kurnool | also=High Court bench in Kurnool; judicial capital
""", about="The seat of each High Court and its benches (the Supreme Court in New Delhi). Several cover more than one state or UT.",
      book=2, symbol="site")
layer("s_tribes", "Society", "Tribes of India – where they live", "IN", "regions", """
Gonds = Madhya Pradesh; Chhattisgarh; Maharashtra; Odisha; Telangana | also=Gond
Bhils = Rajasthan; Gujarat; Madhya Pradesh; Maharashtra | also=Bhil
Santhals = Jharkhand; West Bengal; Odisha; Bihar | also=Santhal; Santal
Mundas = Jharkhand; Odisha; West Bengal | also=Munda
Oraons = Jharkhand; Chhattisgarh; Odisha | also=Oraon; Kurukh
Khasi and Garo = Meghalaya | also=Khasis; Garos
Nagas = Nagaland; Manipur | also=Naga
Mizos = Mizoram | also=Mizo
Bodos = Assam | also=Bodo
Todas = Tamil Nadu | also=Toda
Chenchus = Andhra Pradesh; Telangana | also=Chenchu
Jarawa, Onge, Sentinelese = Andaman and Nicobar Islands | also=Jarawas; Onge; Sentinelese; Shompen
Tharus = Uttar Pradesh; Uttarakhand | also=Tharu
Gaddis = Himachal Pradesh | also=Gaddi
Baigas = Madhya Pradesh; Chhattisgarh | also=Baiga
""", about="Where the main tribes the notes name live, by state.", book=2)
layer("s_neighbours", "Polity", "India's neighbourhood – ports, projects and flashpoints", "W", "places", """
Chabahar port | Iran | at=Chabahar | also=Chabahar
Gwadar port | Pakistan | at=Gwadar | also=Gwadar
Hambantota port | Sri Lanka | at=Hambantota | also=Hambantota
Sittwe port (Kaladan project) | Myanmar | at=Sittwe | also=Sittwe; Kaladan
Mongla port | Bangladesh | at=Mongla | also=Mongla
Chittagong port | Bangladesh | at=Chittagong; Chattogram | also=Chittagong; Chattogram
Kathmandu | Nepal | at=Kathmandu
Thimphu | Bhutan | at=Thimphu
Colombo | Sri Lanka | at=Colombo
Male | Maldives | at=Male
Dhaka | Bangladesh | at=Dhaka
Naypyidaw | Myanmar | at=Naypyidaw; Nay Pyi Taw
Kabul | Afghanistan | at=Kabul
Islamabad | Pakistan | at=Islamabad
Beijing | China | at=Beijing
Port Louis (Agalega) | Mauritius | at=Port Louis | also=Agalega
Victoria (Assumption Island) | Seychelles | at=Victoria | also=Assumption Island
Duqm | Oman | at=Duqm
Djibouti | Djibouti | at=Djibouti
""", about="Capitals of the neighbours and the ports and projects the notes name in India's foreign policy.", book=2,
      symbol="city")
layer("s_irrigation", "Economy", "Irrigation and multipurpose projects", "IN", "places", """
Bhakra Nangal | Himachal Pradesh | at=Bhakra | also=Bhakra-Nangal; Bhakra Dam; Gobind Sagar
Hirakud | Odisha | at=Hirakud | also=Hirakud Dam
Damodar Valley | Jharkhand | at=Maithon | also=DVC; Damodar Valley Corporation
Sardar Sarovar | Gujarat | at=Kevadia; Kevadiya; Ekta Nagar; Navagam | also=Sardar Sarovar Dam; Narmada Dam
Tehri | Uttarakhand | at=Tehri | also=Tehri Dam
Nagarjuna Sagar | Andhra Pradesh | at=Nagarjuna Sagar; Vijayapuri South | also=Nagarjunasagar
Srisailam | Andhra Pradesh | at=Srisailam | also=Srisailam Dam
Polavaram | Andhra Pradesh | at=Polavaram | also=Indira Sagar
Tungabhadra Dam | Karnataka | at=Hospet; Hosapete | also=Tungabhadra project
Mettur Dam | Tamil Nadu | at=Mettur | also=Stanley Reservoir
Kosi project | Bihar | at=Birpur | also=Kosi barrage
Gandak project | Bihar | at=Valmikinagar; Valmiki Nagar; Bagaha | also=Gandak barrage
Rihand Dam | Uttar Pradesh | at=Pipri | also=Govind Ballabh Pant Sagar
Koyna | Maharashtra | at=Koynanagar | also=Koyna Dam
Ukai | Gujarat | at=Ukai | also=Ukai Dam
Kaleshwaram | Telangana | at=Kaleshwaram; Kaleswaram; Mahadevpur | also=Kaleshwaram Lift
Indira Gandhi Canal | Rajasthan | at=Hanumangarh | also=Rajasthan Canal
Ken-Betwa link | Madhya Pradesh | at=Daudhan; Chhatarpur | also=Ken-Betwa; Ken Betwa
Galeru-Nagari | Andhra Pradesh | at=Nagari | also=Galeru Nagari
Handri-Neeva | Andhra Pradesh | at=Kurnool | also=Handri Neeva; HNSS
Pattiseema | Andhra Pradesh | at=Pattiseema | also=Pattiseema lift
Veligonda | Andhra Pradesh | at=Markapur | also=Veligonda project
""", about="Irrigation and multipurpose river projects the Economy notes name.", book=3, symbol="lake")
layer("s_apeconomy", "Economy", "AP – industrial nodes, ports, SEZs and airports", "AP", "places", """
Sri City | Andhra Pradesh | at=Sri City; Varadaiahpalem | also=Sricity
Visakhapatnam (railway zone, steel plant) | Andhra Pradesh | at=Visakhapatnam | also=South Coast Railway; Vizag Steel; RINL
Kakinada SEZ | Andhra Pradesh | at=Kakinada | also=Kakinada port
Krishnapatnam port | Andhra Pradesh | at=Krishnapatnam | also=Krishnapatnam
Gangavaram port | Andhra Pradesh | at=Gangavaram
Machilipatnam port | Andhra Pradesh | at=Machilipatnam | also=Bandar port
Ramayapatnam port | Andhra Pradesh | at=Ramayapatnam
Mulapeta port | Andhra Pradesh | at=Mulapeta; Mulapeta | also=Mulapeta
Bhogapuram airport | Andhra Pradesh | at=Bhogapuram | also=Bhogapuram
Orvakal node | Andhra Pradesh | at=Orvakal | also=Orvakal
Kopparthy node | Andhra Pradesh | at=Kopparthy; Kopparthi; Kopparti | also=Kopparthy
Penukonda (Kia plant) | Andhra Pradesh | at=Penukonda | also=Kia Motors; Kia India
Donakonda | Andhra Pradesh | at=Donakonda
Amaravati capital region | Andhra Pradesh | at=Amaravati | also=Amaravati; CRDA
Anakapalli (ArcelorMittal steel) | Andhra Pradesh | at=Anakapalli | also=ArcelorMittal; Nakkapalli
Tirupati (Sri Venkateswara) | Andhra Pradesh | at=Tirupati
""", about="The places of AP's economy the notes name: industrial nodes on the corridors, ports, SEZs, airports.", book=3,
      symbol="port")
layer("s_isro", "Science & Tech", "ISRO centres and launch sites", "IN", "places", """
Satish Dhawan Space Centre, Sriharikota | Andhra Pradesh | at=Sriharikota | also=SDSC; SHAR; Sriharikota
Vikram Sarabhai Space Centre, Thiruvananthapuram | Kerala | at=Thiruvananthapuram | also=VSSC
Thumba launch station | Kerala | at=Thumba; Tumba; Veli | also=TERLS; Thumba
ISRO headquarters, Bengaluru | Karnataka | at=Bengaluru; Bangalore | also=ISRO HQ; Antariksh Bhavan
U R Rao Satellite Centre, Bengaluru | Karnataka | at=Bengaluru; Bangalore | also=URSC; ISRO Satellite Centre; ISAC
Space Applications Centre, Ahmedabad | Gujarat | at=Ahmedabad | also=SAC
Physical Research Laboratory, Ahmedabad | Gujarat | at=Ahmedabad | also=PRL
ISRO Propulsion Complex, Mahendragiri | Tamil Nadu | at=Mahendragiri | also=IPRC
Liquid Propulsion Systems Centre, Valiamala | Kerala | at=Valiamala; Valiyamala; Nedumangad | also=LPSC
Kulasekarapattinam spaceport | Tamil Nadu | at=Kulasekarapattinam; Kulasekharapatnam | also=Kulasekarapattinam
National Remote Sensing Centre, Hyderabad | Telangana | at=Hyderabad | also=NRSC
Master Control Facility, Hassan | Karnataka | at=Hassan | also=MCF
Indian Deep Space Network, Byalalu | Karnataka | at=Byalalu | also=IDSN
Indian Institute of Remote Sensing, Dehradun | Uttarakhand | at=Dehradun | also=IIRS
Challakere (ISRO and DRDO campus) | Karnataka | at=Challakere
""", about="ISRO's centres, launch pads and tracking stations the notes name.", book=5, symbol="site")
layer("s_nuclear", "Science & Tech", "Nuclear power plants and atomic centres", "IN", "places", """
Tarapur | Maharashtra | at=Tarapur | also=TAPS
Rawatbhata | Rajasthan | at=Rawatbhata | also=RAPS; Rajasthan Atomic
Kalpakkam | Tamil Nadu | at=Kalpakkam | also=MAPS; IGCAR; PFBR
Narora | Uttar Pradesh | at=Narora | also=NAPS
Kakrapar | Gujarat | at=Kakrapar | also=KAPS
Kaiga | Karnataka | at=Kaiga
Kudankulam | Tamil Nadu | at=Kudankulam | also=Koodankulam; KKNPP
Gorakhpur (Haryana) | Haryana | at=Gorakhpur | also=GHAVP; Gorakhpur Haryana
Mahi Banswara | Rajasthan | at=Banswara | also=Mahi Banswara
Chutka | Madhya Pradesh | at=Chutka
Jaitapur | Maharashtra | at=Jaitapur
Kovvada | Andhra Pradesh | at=Kovvada
Mithi Virdi | Gujarat | at=Mithi Virdi; Mithivirdi; Mithi Virdi
BARC, Trombay | Maharashtra | at=Trombay | also=Bhabha Atomic Research Centre; BARC
Jaduguda uranium mine | Jharkhand | at=Jaduguda; Jadugora | also=Jaduguda
Tummalapalle uranium | Andhra Pradesh | at=Tummalapalle
""", about="Nuclear power stations (working and planned) and atomic research and uranium sites the notes name.", book=5,
      symbol="site")
layer("s_defence", "Science & Tech", "DRDO ranges, labs and defence sites", "IN", "places", """
Integrated Test Range, Chandipur | Odisha | at=Chandipur | also=ITR; Chandipur
Dr APJ Abdul Kalam Island | Odisha | at=Wheeler Island; Abdul Kalam Island | also=Wheeler Island; Kalam Island
Pokhran | Rajasthan | at=Pokhran; Pokaran | also=Pokhran-II; Pokaran
DRDO labs, Hyderabad (DRDL, RCI) | Telangana | at=Hyderabad | also=DRDL; Research Centre Imarat; Missile Complex
Aeronautical Development Agency, Bengaluru | Karnataka | at=Bengaluru; Bangalore | also=ADA; ADE; HAL
CVRDE, Avadi | Tamil Nadu | at=Avadi | also=CVRDE; Heavy Vehicles Factory
DRDO labs, Pune | Maharashtra | at=Pune | also=ARDE; HEMRL; R&DE
Karwar naval base (Project Seabird) | Karnataka | at=Karwar | also=INS Kadamba; Project Seabird
Rambilli naval base (Project Varsha) | Andhra Pradesh | at=Rambilli | also=Project Varsha; INS Varsha
Cochin Shipyard | Kerala | at=Kochi | also=Cochin Shipyard; INS Vikrant
Visakhapatnam (Eastern Naval Command) | Andhra Pradesh | at=Visakhapatnam | also=Eastern Naval Command; INS Arihant; Ship Building Centre
""", about="Missile test ranges, defence laboratories and naval bases the notes name.", book=5, symbol="site")
layer("s_energy", "Science & Tech", "Oil fields, refineries and solar parks", "IN", "places", """
Digboi | Assam | at=Digboi
Jamnagar | Gujarat | at=Jamnagar | also=Jamnagar refinery
Barauni | Bihar | at=Barauni
Mathura refinery | Uttar Pradesh | at=Mathura | also=Mathura refinery
Panipat refinery | Haryana | at=Panipat
Koyali (Gujarat refinery) | Gujarat | at=Koyali | also=Koyali
Paradip refinery | Odisha | at=Paradip; Paradeep | also=Paradip refinery
Numaligarh | Assam | at=Numaligarh
Bina refinery | Madhya Pradesh | at=Bina
Barmer (Mangala oil field) | Rajasthan | at=Barmer | also=Mangala; Barmer refinery; Pachpadra
Ankleshwar | Gujarat | at=Ankleshwar | also=Ankaleshwar
Mumbai High | Maharashtra | at=Mumbai | also=Bombay High
Krishna-Godavari basin | Andhra Pradesh | at=Kakinada | also=KG basin; KG-D6; Krishna Godavari basin
Bhadla solar park | Rajasthan | at=Bhadla
Pavagada solar park | Karnataka | at=Pavagada | also=Shakti Sthala
Kurnool solar park | Andhra Pradesh | at=Kurnool | also=Kurnool Ultra Mega Solar; Panyam
Rewa solar | Madhya Pradesh | at=Rewa | also=Rewa Ultra Mega Solar
Khavda renewable park | Gujarat | at=Khavda | also=Khavda
Kamuthi solar | Tamil Nadu | at=Kamuthi | also=Kamuthi
Muppandal wind farm | Tamil Nadu | at=Muppandal | also=Muppandal
""", about="Oil fields, refineries and the big solar and wind parks the notes name.", book=5, symbol="port")
layer("s_labs", "Science & Tech", "Observatories, telescopes and research centres", "IN", "places", """
Giant Metrewave Radio Telescope | Maharashtra | at=Narayangaon; Khodad | also=GMRT
Devasthal telescope | Uttarakhand | at=Devasthal; Nainital | also=Devasthal; ARIES
Hanle observatory | Ladakh | at=Hanle | also=Hanle; Indian Astronomical Observatory; MACE
India-based Neutrino Observatory | Tamil Nadu | at=Theni; Pottipuram | also=INO; Neutrino Observatory
LIGO-India, Hingoli | Maharashtra | at=Hingoli | also=LIGO-India; LIGO India
Kodaikanal Solar Observatory | Tamil Nadu | at=Kodaikanal | also=Kodaikanal
Indian Institute of Science, Bengaluru | Karnataka | at=Bengaluru; Bangalore | also=IISc
TIFR, Mumbai | Maharashtra | at=Mumbai | also=Tata Institute of Fundamental Research; TIFR
CCMB, Hyderabad | Telangana | at=Hyderabad | also=Centre for Cellular and Molecular Biology; CCMB
National Chemical Laboratory, Pune | Maharashtra | at=Pune | also=NCL Pune
Indian Agricultural Research Institute | Delhi | at=New Delhi | also=IARI; Pusa Institute
Central Rice Research Institute, Cuttack | Odisha | at=Cuttack | also=CRRI; NRRI
National Institute of Oceanography, Goa | Goa | at=Panaji; Dona Paula | also=NIO
Maitri and Bharati (Antarctica) | Antarctica | at=- | also=Maitri; Bharati; Dakshin Gangotri
""", about="Telescopes, observatories and research institutes the Science notes name.", book=5, symbol="site")

# ---------------------------------------------------------------- notes and MCQs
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


def block_lines(bl):
    if bl.get("k") == "t":
        return [" · ".join(runs_text(c) for c in row) for row in bl.get("r", [])]
    return [runs_text(bl.get("x", []))]


ix = J(f"{A}/index.json")
SENT = []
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
                for line in block_lines(bl):
                    for s in re.split(r"(?<=[.;!?])\s+(?=[A-Z(])", line):
                        s = re.sub(r"\s+", " ", re.sub(r"\*\*", "", s)).strip()
                        if 25 <= len(s) <= 400:
                            SENT.append((b, ri, si, s, " " + fold(s) + " "))
MCQ = []
for b in range(1, 7):
    for r, qs in J(f"{A}/mcq{b}.json")["rows"].items():
        for q in qs:
            MCQ.append((q["id"], b, " " + fold(q.get("s", "") + " " + " ".join(q.get("o", []))) + " "))
print(f"notes {len(SENT)} sentences, {len(MCQ)} MCQs")


def hits(terms, texts, book=None):
    ts = [" " + fold(t) + " " for t in terms if len(fold(t)) >= 3]
    return [x for x in texts if (book is None or x[1 if len(x) == 3 else 0] == book) and any(t in x[-1] for t in ts)]


def facts_for(terms, book):
    hs = hits(terms, SENT)
    own = [h for h in hs if h[0] == book]
    pick = sorted(own, key=lambda h: abs(len(h[3]) - 140))[:3]
    if len(pick) < 3:
        pick += sorted([h for h in hs if h[0] != book], key=lambda h: abs(len(h[3]) - 140))[:3 - len(pick)]
    secs = collections.Counter((h[0], h[1], h[2]) for h in (own or hs))
    return [[h[3], h[0], h[1], h[2]] for h in pick], (list(secs.most_common(1)[0][0]) if secs else None)


# ---------------------------------------------------------------- places
M = J(f"{A}/map.json")
STATE_GEOM = {s["n"]: unary_union([Polygon(r).buffer(0) for r in s["p"] if len(r) >= 4]) for s in M["states"]}
GZ = collections.defaultdict(list)
with zipfile.ZipFile(f"{GEO}/IN.zip") as z:
    for line in io.TextIOWrapper(z.open("IN.txt"), encoding="utf8"):
        c = line.rstrip("\n").split("\t")
        rec = (c[1], float(c[4]), float(c[5]), c[6], c[7], int(c[14] or 0))
        for nm in {c[1], c[2]} | (set(c[3].split(",")) if c[3] else set()):
            if fold(nm):
                GZ[fold(nm)].append(rec)
NE = collections.defaultdict(list)
for f in J(f"{GEO}/ne_10m_populated_places_simple.geojson")["features"]:
    p = f["properties"]
    for nm in {p["name"], p.get("nameascii") or "", p.get("namealt") or ""} | set((p.get("namealt") or "").split("|")):
        if fold(nm):
            NE[fold(nm)].append((p["name"], p["latitude"], p["longitude"], p["adm0name"], p.get("pop_max") or 0))
WD = J("tools/data/map_wikidata.json") if os.path.exists("tools/data/map_wikidata.json") else {}
FRANK = {"P": 0, "S": 1, "A": 2, "T": 3, "H": 4, "L": 5, "V": 6, "R": 7, "U": 8}


def near_state(lon, lat, st):
    g = STATE_GEOM.get(st)
    return g is not None and g.distance(Point(lon, lat)) < 0.15


EXIST = {}
for L_ in M["layers"]:
    if not L_["id"].startswith(("s_", "f_")):
        for it_ in L_["i"]:
            if it_.get("ll"):
                EXIST.setdefault(fold(it_["n"]), it_["ll"])


def geocode_in(names, state):
    for n in names:
        if fold(n) in EXIST and near_state(EXIST[fold(n)][0], EXIST[fold(n)][1], state):
            return EXIST[fold(n)]
        recs = [r for r in GZ.get(fold(n), []) if near_state(r[2], r[1], state)]
        if recs:
            r = sorted(recs, key=lambda r: (FRANK.get(r[3], 9), -r[5]))[0]
            return [round(r[2], 3), round(r[1], 3)]
    return None


def geocode_world(names, country):
    for n in names:
        if fold(n) in EXIST:
            return EXIST[fold(n)]
        recs = [r for r in NE.get(fold(n), []) if fold(country) in fold(r[3]) or fold(r[3]) in fold(country)]
        if recs:
            r = max(recs, key=lambda r: r[4])
            return [round(r[2], 3), round(r[1], 3)]
        for label, lat, lon in WD.get(n, []):
            return [round(lon, 3), round(lat, 3)]
    return None


def parse(line):
    parts = [p.strip() for p in line.split("|")]
    name, where = parts[0], parts[1] if len(parts) > 1 else ""
    at, also = [name], []
    for p in parts[2:]:
        if p.startswith("at="):
            at = [x.strip() for x in p[3:].split(";") if x.strip()]
        elif p.startswith("also="):
            also = [x.strip() for x in p[5:].split(";") if x.strip()]
    return name, where, at, also


def place_terms(name, at, also):
    base = re.sub(r"\s*\(.*?\)", "", name)
    t = [base] + also
    # a place named by a building there ("Satish Dhawan Space Centre, Sriharikota"): the part before the comma too
    if "," in base:
        t.append(base.split(",")[0])
    return [x for x in dict.fromkeys(t) if len(fold(x)) >= 3]


out, missing, unnamed = [], [], []
for spec in S:
    items = []
    for line in [l for l in spec["lines"].strip().split("\n") if l.strip()]:
        if spec["k"] == "regions":
            head, *rest = [p.strip() for p in line.split("|")]
            name, states = [x.strip() for x in head.split("=")]
            also = [x.strip() for x in rest[0][5:].split(";")] if rest else []
            terms = [name] + also
            f, link = facts_for(terms, spec["book"])
            q = [h[0] for h in hits(terms, MCQ)]
            if not f and not q:
                unnamed.append((spec["id"], name))
                continue
            items.append({"t": "r", "n": name, "reg": [s.strip() for s in states.split(";")], "f": f, "l": link, "q": q})
            continue
        name, where, at, also = parse(line)
        terms = place_terms(name, at, also)
        f, link = facts_for(terms, spec["book"])
        q = [h[0] for h in hits(terms, MCQ)]
        if not f and not q:
            unnamed.append((spec["id"], name))
            continue
        ll = geocode_in(at, where) if where in STATE_GEOM else geocode_world(at, where)
        if ll is None:
            missing.append((spec["id"], name, where))
            continue
        it = {"t": "p", "n": name, "ll": ll, "f": f, "l": link, "q": q, "y": spec["y"] if spec["y"] == "city" else "", "rk": 2,
              "d": where if spec["v"] == "W" else ""}
        items.append(it)
    if len(items) < 3:
        print("skipped (too few named):", spec["id"], len(items))
        continue
    rows = collections.Counter(tuple(i["l"][:2]) for i in items if i.get("l"))
    b, r = rows.most_common(1)[0][0] if rows else (spec["book"], 0)
    out.append({"id": spec["id"], "g": spec["g"], "t": spec["t"], "b": b, "r": r, "k": spec["k"],
                "sc": "W" if spec["v"] == "W" else "IN", "v": spec["v"], "o": None, "a": spec["a"], "i": items})

# ---------------------------------------------------------------- Current Affairs: places the CA notes name
STOP = {"india", "andhra pradesh", "delhi", "new", "union", "north", "south", "east", "west", "central", "national",
        "state", "city", "district", "the", "bharat", "ganga", "rama", "sita", "krishna", "godavari", "mission", "power",
        "gold", "silver", "bank", "nagar", "raja", "rani", "chandra", "surya", "indra", "agni", "prithvi", "akash",
        "dhruv", "arjun", "vikram", "shakti", "garuda", "tejas", "kavach", "pinaka", "nag", "sagar", "deep", "kalam",
        "gandhi", "nehru", "patel", "bose", "tagore", "modi", "shah", "naidu", "jagan", "lokesh", "pawan", "kumar",
        "singh", "rao", "reddy", "sharma", "mumbai indians", "chennai super kings", "goa", "kerala", "punjab",
        "manipur", "assam", "bihar", "sikkim", "mizoram", "tripura", "nagaland", "meghalaya", "haryana", "gujarat",
        "rajasthan", "odisha", "jharkhand", "telangana", "karnataka", "tamil nadu", "maharashtra", "uttarakhand",
        "ladakh", "lakshadweep", "puducherry", "chandigarh", "georgia", "jordan", "chad", "victoria", "hope", "nice",
        "split", "male", "university", "march", "may", "june", "july", "august", "valley", "said", "mali", "lima",
        "salem", "tel", "aden", "may", "nome", "bern", "orange", "mysore", "gaya", "una", "mau", "ara", "rewa",
        "deoghar", "jind", "palam", "ambala", "kota", "bhuj", "dhar", "sagar", "satna", "datia", "bina", "betul",
        "tonk", "sikar", "churu", "bundi", "pali", "nadia", "malda", "hooghly", "howrah", "darjeeling", "kalimpong",
        "dhule", "beed", "latur", "akola", "wardha", "amravati", "jalna", "parbhani", "nanded", "satara", "sangli",
        "kolar", "mandya", "hassan", "udupi", "bidar", "raichur", "koppal", "gadag", "haveri", "dharwad", "bellary",
        "tumkur", "chitradurga", "davangere", "shimoga", "karwar", "kollam", "kannur", "wayanad", "idukki", "alappuzha",
        "anand", "kalyan", "bali", "khanna", "mango", "rath", "hilsa", "bela", "wani", "guna", "rohini", "loni", "hamilton",
        "salvador", "penugonda", "santiago", "victoria", "cali", "kalyani", "mira", "uran", "ramagundam", "bhadrachalam"}
STATE_NAMES = {fold(s) for s in STATE_GEOM}
CA = [s for s in SENT if s[0] == 6]
CA_MCQ = [q for q in MCQ if q[1] == 6]


def ca_layer(id_, title, view, cands, about):
    seen, items = set(), []
    for key, (name, ll, desc) in cands.items():
        t = " " + key + " "
        sents = [s for s in CA if t in s[4]]
        if not sents or key in seen:
            continue
        seen.add(key)
        q = [x[0] for x in CA_MCQ if t in x[2]]
        if not q and len(sents) < 2:
            continue
        pick = sorted(sents, key=lambda s: abs(len(s[3]) - 140))[:3]
        secs = collections.Counter((s[0], s[1], s[2]) for s in sents)
        items.append({"t": "p", "n": name, "ll": ll, "f": [[s[3], s[0], s[1], s[2]] for s in pick],
                      "l": list(secs.most_common(1)[0][0]), "q": q, "y": "city", "rk": 2, "d": desc})
    items.sort(key=lambda it: -len(it["q"]))
    items = items[:120]
    rows = collections.Counter(tuple(i["l"][:2]) for i in items)
    b, r = rows.most_common(1)[0][0] if rows else (6, 0)
    print(f"{id_}: {len(items)} places")
    return {"id": id_, "g": "Current Affairs", "t": title, "b": b, "r": r, "k": "places", "sc": "W" if view == "W" else "IN",
            "v": view, "o": None, "a": about, "i": items}


# India: towns of 50,000+ people, and AP towns of 20,000+ (GeoNames populated places)
india = {}
with zipfile.ZipFile(f"{GEO}/IN.zip") as z:
    for line in io.TextIOWrapper(z.open("IN.txt"), encoding="utf8"):
        c = line.rstrip("\n").split("\t")
        if c[6] != "P":
            continue
        pop = int(c[14] or 0)
        k = fold(c[1])
        ap = c[10] == "02"  # GeoNames admin1 02: Andhra Pradesh
        if (pop >= 50000 or (ap and pop >= 20000)) and len(k) >= 4 and k not in STOP and k not in STATE_NAMES:
            st = next((n for n, g in STATE_GEOM.items() if g.distance(Point(float(c[5]), float(c[4]))) < 0.05), None)
            if st and (k not in india or pop > india[k][3]):
                india[k] = (c[2] or c[1], [round(float(c[5]), 3), round(float(c[4]), 3)], st, pop)
ap_c = {k: (v[0], v[1], v[2]) for k, v in india.items() if v[2] == "Andhra Pradesh"}
in_c = {k: (v[0], v[1], v[2]) for k, v in india.items() if v[2] != "Andhra Pradesh"}
# world: capitals and cities of 2 million+ (Natural Earth), outside India
world = {}
for f in J(f"{GEO}/ne_10m_populated_places_simple.geojson")["features"]:
    p = f["properties"]
    k = fold(p["name"])
    if p["adm0name"] == "India" or len(k) < 4 or k in STOP:
        continue
    if p.get("adm0cap") == 1 or (p.get("pop_max") or 0) >= 2_000_000:
        if k not in world or (p.get("pop_max") or 0) > world[k][3]:
            world[k] = ((p.get("nameascii") or p["name"]).replace(",  ", ", "), [round(p["longitude"], 3), round(p["latitude"], 3)], p["adm0name"], p.get("pop_max") or 0)
w_c = {k: (v[0], v[1], v[2]) for k, v in world.items()}
out.append(ca_layer("s_ca_india", "Places in the news – India", "IN", in_c,
                    "Towns and cities the Current Affairs notes name, each with the news line and the Current Affairs MCQs that name it."))
out.append(ca_layer("s_ca_ap", "Places in the news – Andhra Pradesh", "AP", ap_c,
                    "AP towns the Current Affairs notes name."))
out.append(ca_layer("s_ca_world", "Places in the news – world", "W", w_c,
                    "World capitals and big cities the Current Affairs notes name (summits, visits, agreements)."))

M["layers"] = [L for L in M["layers"] if not L["id"].startswith("s_")]
# before the by-feature copies (f_*), which tools/map_features.py appends last
f_layers = [L for L in M["layers"] if L["id"].startswith("f_")]
M["layers"] = [L for L in M["layers"] if not L["id"].startswith("f_")] + out + f_layers
json.dump(M, open(f"{A}/map.json", "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
print(f"{len(out)} subject layers, {sum(len(L['i']) for L in out)} items")
for L in out:
    print(f"  {L['id']}: {len(L['i'])}")
if unnamed:
    print("not named in notes or MCQs (left out):", "; ".join(f"{a}/{b}" for a, b in unnamed))
if missing:
    print("no coordinates (left out):", "; ".join(f"{a}/{b} ({c})" for a, b, c in missing))
