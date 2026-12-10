"""Group 2 Map tab: builds app/src/group2/assets/map.json from the Group 2 notes and MCQs.

Each map layer is one notes topic (a Geography or History section), so the map is a way into the notes:
- places (pins): named in the layer's list below; coordinates from the GeoNames gazetteer (checked to fall inside the
  state given), never typed in by hand;
- rivers (lines): Natural Earth river centre-lines;
- regions (shaded states or AP districts) for a concept such as "black soil" or "cotton": the states / districts that
  the notes name in the sentences about it;
- schematic overlays (monsoon branches, Tropic of Cancer, standard meridian) drawn as diagrams, marked "schematic".
Every item carries up to 3 sentences from the notes that mention it (with the notes page they come from) and the ids
of the past-paper questions (PYQs, ids "y...") that name it. Items the notes and PYQs never mention are left out.

Map data (downloaded once into <geo dir>, not shipped raw):
  india.geojson   India's districts with their states / UTs (Ladakh and J&K apart) https://github.com/udit-001/india-maps-data
                  (no licence stated in that repository), dissolved here into state outlines
  ap.geojson      AP's 26 districts (2022), same source
  rivers.geojson  Natural Earth 10m rivers (public domain)
  IN.zip          GeoNames India gazetteer (CC BY 4.0) https://download.geonames.org/export/dump/IN.zip
  countries.geojson  Natural Earth 110m countries (public domain)
  plates.json     PB2002 plate boundaries (ODC-BY) https://github.com/fraxen/tectonicplates

    python3 -X utf8 tools/map_build.py <geo dir> [assets dir=app/src/group2/assets]
"""
import io, json, os, re, sys, unicodedata, zipfile
from collections import Counter, defaultdict

from shapely.geometry import LineString, MultiLineString, Point, shape
from shapely.ops import unary_union
from shapely.prepared import prep

GEO = sys.argv[1]
A = sys.argv[2] if len(sys.argv) > 2 else "app/src/group2/assets"
BOX = (66.0, 5.5, 99.0, 37.5)  # lon/lat box of the map


def fold(s):
    s = unicodedata.normalize("NFKD", s)
    return "".join(c for c in s if not unicodedata.combining(c)).lower()


def key(s):
    return re.sub(r"[^a-z0-9]+", " ", fold(s)).strip()


# ---------------------------------------------------------------- layers
# Place lines: "Name | state | other names; ..." (state as in the DataMeet file, AP = Andhra Pradesh)
# Region lines (concepts): "Label = term; term; ..."  shaded by the states (IN) or AP districts (AP) the notes name with it.
# Row: a regex for the notes section (book, title) the layer belongs to.
L = []


def layer(id_, group, title, book, row, kind, items="", rivers="", scope="IN", overlay=None, view="IN", about="", more=()):
    L.append(dict(id=id_, group=group, title=title, book=book, row=row, kind=kind, items=items, rivers=rivers,
                  scope=scope, overlay=overlay, view=view, about=about, more=list(more)))


layer("location", "Geography: India", "Location, extent and standard time", 4, r"^India – Location, Extent", "places",
      """Indira Point | Andaman and Nicobar Islands | Pygmalion Point
Kanyakumari | Tamil Nadu | Cape Comorin
Kibithu | Arunachal Pradesh
Guhar Moti | Gujarat | Ghuar Mota; Sir Creek
Mirzapur | Uttar Pradesh
Prayagraj | Uttar Pradesh | Allahabad; Naini""", overlay="grid")
layer("himalaya", "Geography: India", "The Himalayas – ranges and passes", 4, r"Physiographic Division: the Himalayas", "places",
      """Zoji La | Jammu and Kashmir | Zojila
Banihal Pass | Jammu and Kashmir | Banihal; Jawahar Tunnel
Khardung La | Ladakh | Khardungla
Karakoram Pass | Ladakh
Rohtang Pass | Himachal Pradesh | Rohtang La; Rohtang
Bara Lacha La | Himachal Pradesh | Baralacha La
Shipki La | Himachal Pradesh
Mana Pass | Uttarakhand
Niti Pass | Uttarakhand
Lipulekh Pass | Uttarakhand | Lipu Lekh
Nathu La | Sikkim | Nathula
Jelep La | Sikkim
Bomdi La | Arunachal Pradesh | Bomdila
Kanchenjunga | Sikkim | Kangchenjunga
Nanda Devi | Uttarakhand
Kamet | Uttarakhand
Pir Panjal Range | Jammu and Kashmir | Pir Panjal
Dhauladhar Range | Himachal Pradesh | Dhauladhar
Zaskar Range | Ladakh | Zanskar Range; Zanskar
Siachen Glacier | Ladakh | Siachen
Gangotri Glacier | Uttarakhand | Gangotri""")
layer("physio", "Geography: India", "Plains, plateaus, hills and islands", 4, r"the Northern Plains, the Peninsular Plateau", "places",
      """Aravalli Range | Rajasthan | Aravalli; Aravallis
Guru Shikhar | Rajasthan
Vindhya Range | Madhya Pradesh | Vindhyas; Vindhya
Satpura Range | Madhya Pradesh | Satpura; Satpuras
Malwa Plateau | Madhya Pradesh | Malwa
Chota Nagpur Plateau | Jharkhand | Chotanagpur; Chota Nagpur
Western Ghats | Karnataka | Sahyadri; Sahyadris
Eastern Ghats | Odisha
Nilgiri Hills | Tamil Nadu | Nilgiris; Nilgiri
Anamudi | Kerala | Anai Mudi
Doddabetta | Tamil Nadu
Mahendragiri | Odisha
Garo Hills | Meghalaya
Khasi Hills | Meghalaya
Jaintia Hills | Meghalaya
Thar Desert | Rajasthan | Great Indian Desert; Thar
Rann of Kachchh | Gujarat | Rann of Kutch; Great Rann
Sundarbans | West Bengal | Sunderbans; Sundarban
Majuli | Assam
Barren Island | Andaman and Nicobar Islands
Narcondam Island | Andaman and Nicobar Islands | Narcondam""")
layer("apdistricts", "Geography: Andhra Pradesh", "AP – location, extent and districts", 4, r"^Andhra Pradesh – Location, Extent, Districts", "districts",
      """Amaravati | Andhra Pradesh
Visakhapatnam | Andhra Pradesh | Vizag
Vijayawada | Andhra Pradesh
Tirupati | Andhra Pradesh
Kurnool | Andhra Pradesh""", view="AP")
layer("aphills", "Geography: Andhra Pradesh", "AP – coastline, deltas and hill ranges", 4, r"^Andhra Pradesh – Coastline, Deltas, Hill Ranges", "places",
      """Nallamala Hills | Andhra Pradesh | Nallamala; Nallamalas
Seshachalam Hills | Andhra Pradesh | Seshachalam; Seshachala
Velikonda Range | Andhra Pradesh | Velikonda; Velikondas
Palkonda Hills | Andhra Pradesh | Palkonda; Palakonda Hills
Erramala Hills | Andhra Pradesh | Erramala; Erramalai
Horsley Hills | Andhra Pradesh
Araku Valley | Andhra Pradesh | Araku
Arma Konda | Andhra Pradesh | Armakonda; Sitamma Konda; Jindhagada
Anantagiri | Andhra Pradesh | Ananthagiri
Papi Hills | Andhra Pradesh | Papikondalu; Papikonda; Papi Kondalu
Kolleru Lake | Andhra Pradesh | Kolleru
Pulicat Lake | Andhra Pradesh | Pulicat
Sriharikota | Andhra Pradesh
Hope Island | Andhra Pradesh
Kakinada | Andhra Pradesh
Machilipatnam | Andhra Pradesh | Masulipatnam; Bandar
Borra Caves | Andhra Pradesh | Borra
Belum Caves | Andhra Pradesh | Belum
Gandikota | Andhra Pradesh""", view="AP")
layer("monsoon", "Geography: India", "Indian monsoon – mechanism and seasons", 4, r"^Indian Climate – Monsoon", "places",
      """Mawsynram | Meghalaya
Cherrapunji | Meghalaya | Sohra; Cherrapunjee
Thiruvananthapuram | Kerala | Trivandrum
Jaisalmer | Rajasthan
Leh | Ladakh""", overlay="monsoon", about="Arrows are schematic: the two branches of the south-west monsoon (June–September) and the retreating / north-east monsoon (October–December).")
layer("rainfall", "Geography: India", "Rainfall, drought and flood-prone areas", 4, r"^Rainfall Distribution, Variability", "regions",
      """Heavy rainfall = heavy rainfall; highest rainfall; over 200 cm; more than 200 cm; above 200 cm
Low rainfall = low rainfall; lowest rainfall; scanty rainfall; less than 50 cm; below 50 cm
Drought-prone = drought
Flood-prone = flood""")
layer("apclimate", "Geography: Andhra Pradesh", "AP – climate, rainfall, cyclones and droughts", 4, r"^Andhra Pradesh – Climate, Rainfall", "regions",
      """Cyclone-prone = cyclone; cyclones; storm surge
Drought-prone = drought; drought-prone; arid
Highest rainfall = highest rainfall; heaviest rainfall; maximum rainfall
Lowest rainfall = lowest rainfall; least rainfall; minimum rainfall""", scope="AP", view="AP")
layer("himrivers", "Geography: India", "Himalayan rivers – Indus, Ganga, Brahmaputra", 4, r"^Himalayan Drainage System", "rivers",
      """Gangotri | Uttarakhand
Yamunotri | Uttarakhand
Devprayag | Uttarakhand
Prayagraj | Uttar Pradesh | Allahabad; Sangam""",
      rivers="Indus; Jhelum; Chenab; Ravi; Beas; Sutlej; Ganges=Ganga; Yamuna; Ghaghara; Gandak; Son; Chambal; Betwa; Brahmaputra; Dihang=Brahmaputra; Tista=Teesta; Luhit=Lohit")
layer("penrivers", "Geography: India", "Peninsular rivers – east and west flowing", 4, r"^Peninsular Drainage", "rivers",
      """Amarkantak | Madhya Pradesh
Trimbakeshwar | Maharashtra | Trimbak
Mahabaleshwar | Maharashtra
Talakaveri | Karnataka | Talacauvery; Tala Kaveri""",
      rivers="Mahana Nadi=Mahanadi; Godavari; Krishna; Penner=Penna; Cauvery=Kaveri; Brahmani; Tungabhadra; Bhima; Wainganga; Indravati; Palar; Narmada; Tapi; Mahi")
layer("aprivers", "Geography: Andhra Pradesh", "AP rivers, reservoirs and canals", 4, r"^Andhra Pradesh Drainage", "rivers",
      """Polavaram | Andhra Pradesh | Polavaram Project; Indira Sagar
Nagarjuna Sagar Dam | Andhra Pradesh | Nagarjuna Sagar; Nagarjunasagar
Srisailam Dam | Andhra Pradesh | Srisailam
Prakasam Barrage | Andhra Pradesh
Dowleswaram | Andhra Pradesh | Dowleswaram Barrage; Sir Arthur Cotton Barrage
Pulichintala | Andhra Pradesh | Pulichintala Project
Somasila | Andhra Pradesh | Somasila Dam
Kandaleru | Andhra Pradesh | Kandaleru Reservoir
Gandikota Reservoir | Andhra Pradesh | Gandikota
Pattiseema | Andhra Pradesh
Tungabhadra Dam | Karnataka | Tungabhadra Reservoir
Gotta Barrage | Andhra Pradesh | Vamsadhara Project
Thotapalli | Andhra Pradesh | Thotapalli Barrage
Sunkesula | Andhra Pradesh | Sunkesula Barrage""",
      rivers="Godavari; Krishna; Penner=Penna; Tungabhadra", view="AP")
layer("soils", "Geography: India", "Soils of India", 4, r"^India – Soil Types", "regions",
      """Alluvial soil = alluvial => Punjab; Haryana; Uttar Pradesh; Bihar; West Bengal; Assam
Black soil = black soil; black soils; regur; black cotton => Maharashtra; Gujarat; Madhya Pradesh; Andhra Pradesh; Karnataka; Telangana; Tamil Nadu
Red and yellow soil = red soil; red soils; red and yellow => Tamil Nadu; Andhra Pradesh; Karnataka; Odisha; Chhattisgarh; Jharkhand
Laterite soil = laterite; lateritic => Kerala; Karnataka; Maharashtra; Odisha; Assam; Meghalaya; Madhya Pradesh; West Bengal
Arid / desert soil = arid soil; desert soil; arid soils; arid / desert => Rajasthan
Saline and alkaline soil = saline; alkaline; usar; reh; kallar => Gujarat; Uttar Pradesh; Rajasthan; Haryana; Punjab; Bihar
Peaty and marshy soil = peaty; marshy => Kerala; West Bengal; Odisha; Tamil Nadu; Bihar; Uttarakhand
Forest and mountain soil = forest soil; mountain soil; forest / mountain => Jammu and Kashmir; Himachal Pradesh; Uttarakhand; Sikkim; Arunachal Pradesh""",
      about="Shading follows the soils page's 'where found' rows: the main areas of each soil, by state.")
layer("apsoils", "Geography: Andhra Pradesh", "AP soils", 4, r"^Andhra Pradesh – Soil Types", "regions",
      """Red soils = red soil; red soils; red sandy; red loam; red earth
Black cotton soils = black soil; black soils; black cotton; regur
Alluvial / deltaic soils = alluvial; deltaic; delta
Coastal sandy soils = coastal sand; sandy soil; coastal sandy
Laterite soils = laterite; lateritic
Saline / alkaline soils = saline; alkaline""", scope="AP", view="AP")
layer("vegetation", "Geography: India", "Natural vegetation and forest cover", 4, r"^Natural Vegetation of India", "regions",
      """Tropical evergreen forests = evergreen => Kerala; Karnataka; Assam; Meghalaya; Manipur; Tripura; Nagaland; Arunachal Pradesh; Mizoram; Andaman and Nicobar Islands
Tropical deciduous forests = deciduous; monsoon forest => Madhya Pradesh; Chhattisgarh; Jharkhand; Odisha; Uttar Pradesh; Bihar; Uttarakhand
Thorn and scrub forests = thorn; scrub => Rajasthan; Punjab; Haryana; Gujarat; Andhra Pradesh
Mangrove forests = mangrove; mangroves => West Bengal; Odisha; Andhra Pradesh; Tamil Nadu; Goa; Andaman and Nicobar Islands
Montane forests = montane; alpine
Largest forest cover = largest forest cover; highest forest cover; maximum forest cover => Madhya Pradesh; Arunachal Pradesh; Chhattisgarh; Odisha; Maharashtra""",
      about="Shading follows the vegetation page's 'where in India' rows and the ISFR ranking.")
layer("minerals", "Geography: India", "Minerals of India – belts and mines", 4, r"^India – Rocks and Mineral Belts", "regions",
      """Iron ore = iron ore; haematite; hematite; magnetite
Coal = coal
Bauxite = bauxite
Manganese = manganese
Mica = mica
Copper = copper
Gold = gold
Uranium = uranium
Limestone = limestone""", more=[r"^Continental Resources", r"^Energy Resources"])
layer("apminerals", "Geography: Andhra Pradesh", "AP rocks and minerals", 4, r"^Andhra Pradesh – Rocks and Minerals", "regions",
      """Barytes = barytes; baryte
Limestone = limestone
Mica = mica
Coal = coal
Oil and natural gas = natural gas; oil and gas; crude oil; petroleum
Beach sand minerals = beach sand; ilmenite; monazite; heavy mineral
Uranium = uranium
Bauxite = bauxite
Manganese = manganese""", scope="AP", view="AP")
layer("mines", "Geography: India", "Mines, oil fields and power plants", 4, r"^Energy Resources", "places",
      """Jharia | Jharkhand
Raniganj | West Bengal
Singrauli | Madhya Pradesh
Neyveli | Tamil Nadu
Talcher | Odisha
Korba | Chhattisgarh
Bailadila | Chhattisgarh
Kudremukh | Karnataka
Kolar Gold Fields | Karnataka | Kolar
Hutti | Karnataka | Hutti Gold Mines
Khetri | Rajasthan
Zawar | Rajasthan
Digboi | Assam
Ankleshwar | Gujarat
Jaduguda | Jharkhand | Jadugoda
Mangampeta | Andhra Pradesh
Tummalapalle | Andhra Pradesh | Tummalapalli
Tarapur | Maharashtra
Kudankulam | Tamil Nadu | Koodankulam
Kaiga | Karnataka
Kalpakkam | Tamil Nadu
Narora | Uttar Pradesh
Rawatbhata | Rajasthan
Kakrapar | Gujarat
Kovvada | Andhra Pradesh
Bhadla | Rajasthan
Pavagada | Karnataka""")
layer("crops", "Geography: India", "Crops of India – where they grow", 4, r"^India – Agriculture: Major Food Crops", "regions",
      """Rice = rice; paddy
Wheat = wheat
Maize = maize
Millets = millet; millets; jowar; bajra; ragi
Pulses = pulses; gram; tur; arhar
Cotton = cotton
Sugarcane = sugarcane
Jute = jute
Tea = tea
Coffee = coffee
Rubber = rubber
Groundnut = groundnut
Coconut = coconut
Spices = pepper; cardamom; spices""", more=[r"^India – Agriculture: Commercial Crops", r"^India – Horticulture, Plantation Crops"])
layer("apcrops", "Geography: Andhra Pradesh", "AP crops, horticulture and aquaculture", 4, r"^Andhra Pradesh – Cropping Pattern", "regions",
      """Rice = rice; paddy
Cotton = cotton
Chillies = chilli; chillies; mirchi
Groundnut = groundnut
Tobacco = tobacco
Turmeric = turmeric
Sugarcane = sugarcane
Mango = mango
Banana = banana
Coconut = coconut
Oil palm = oil palm
Cashew = cashew
Aquaculture = aquaculture; shrimp; prawn; fish""", scope="AP", view="AP")
layer("industry", "Geography: India", "Industrial centres – steel, aluminium and more", 4, r"^India – Iron and Steel", "places",
      """Jamshedpur | Jharkhand
Bhilai | Chhattisgarh
Rourkela | Odisha
Durgapur | West Bengal
Bokaro | Jharkhand | Bokaro Steel City
Visakhapatnam | Andhra Pradesh | Vizag; Vizag Steel
Salem | Tamil Nadu
Toranagallu | Karnataka | Vijayanagar Steel; JSW
Bhadravati | Karnataka
Renukoot | Uttar Pradesh
Angul | Odisha
Hirakud | Odisha
Sri City | Andhra Pradesh
Penukonda | Andhra Pradesh
Kopparthy | Andhra Pradesh
Orvakal | Andhra Pradesh""")
layer("ports", "Geography: India", "Major ports", 4, r"^Transport in India – Waterways, Shipping, Ports", "places",
      """Kandla | Gujarat | Deendayal Port; Deendayal
Mumbai | Maharashtra | Bombay
Nhava Sheva | Maharashtra | Jawaharlal Nehru Port; JNPT
Mormugao | Goa | Marmagao
New Mangalore | Karnataka | Mangalore; Panambur
Kochi | Kerala | Cochin
Tuticorin | Tamil Nadu | Thoothukudi; V.O. Chidambaranar
Chennai | Tamil Nadu | Madras
Ennore | Tamil Nadu | Kamarajar Port
Visakhapatnam | Andhra Pradesh | Vizag
Paradip | Odisha | Paradeep
Haldia | West Bengal
Kolkata | West Bengal | Calcutta; Syama Prasad Mookerjee Port
Port Blair | Andaman and Nicobar Islands | Sri Vijaya Puram
Kakinada | Andhra Pradesh
Gangavaram | Andhra Pradesh
Krishnapatnam | Andhra Pradesh
Ramayapatnam | Andhra Pradesh
Machilipatnam | Andhra Pradesh | Masulipatnam
Mulapeta | Andhra Pradesh | Bhavanapadu""")
layer("aptribes", "Geography: Andhra Pradesh", "AP tribes – where they live", 4, r"^Andhra Pradesh – Sc and St Population", "regions",
      """Chenchu = chenchu; chenchus
Savara = savara; savaras; sora
Jatapu = jatapu
Gadaba = gadaba
Konda Reddi = konda reddi
Koya = koya; koyas
Yanadi = yanadi; yanadis
Yerukula = yerukula
Lambada / Sugali = lambada; sugali; lambadi
Konda Dora = konda dora
Bagata = bagata
Kondh = khond; kondh""", scope="AP", view="AP")
layer("parks", "Geography: India", "National parks, tiger reserves and Ramsar sites", 4, r"^India – Tiger Reserves, Elephant Reserves", "places",
      """Jim Corbett National Park | Uttarakhand | Corbett
Kaziranga National Park | Assam | Kaziranga
Gir National Park | Gujarat | Gir; Sasan Gir
Sundarbans National Park | West Bengal | Sundarbans
Kanha National Park | Madhya Pradesh | Kanha
Bandhavgarh National Park | Madhya Pradesh | Bandhavgarh
Ranthambore National Park | Rajasthan | Ranthambore; Ranthambhore
Periyar | Kerala | Periyar Tiger Reserve
Silent Valley National Park | Kerala | Silent Valley
Keoladeo National Park | Rajasthan | Keoladeo; Bharatpur
Hemis National Park | Ladakh | Hemis
Manas National Park | Assam | Manas
Simlipal | Odisha | Similipal
Nanda Devi National Park | Uttarakhand | Nanda Devi
Valley of Flowers | Uttarakhand
Chilika Lake | Odisha | Chilika; Chilka
Wular Lake | Jammu and Kashmir | Wular
Loktak Lake | Manipur | Loktak; Keibul Lamjao
Bhitarkanika | Odisha""")
layer("apparks", "Geography: Andhra Pradesh", "AP national parks, sanctuaries and Ramsar sites", 4, r"^Andhra Pradesh – National Parks", "places",
      """Papikonda National Park | Andhra Pradesh | Papikonda
Sri Venkateswara National Park | Andhra Pradesh | Sri Venkateswara
Rajiv Gandhi National Park | Andhra Pradesh | Rameswaram
Nagarjunasagar Srisailam Tiger Reserve | Andhra Pradesh | Nagarjunasagar-Srisailam; NSTR
Coringa Wildlife Sanctuary | Andhra Pradesh | Coringa
Krishna Wildlife Sanctuary | Andhra Pradesh | Krishna Sanctuary
Kolleru Lake | Andhra Pradesh | Kolleru
Pulicat Lake | Andhra Pradesh | Pulicat
Nelapattu Bird Sanctuary | Andhra Pradesh | Nelapattu
Rollapadu Wildlife Sanctuary | Andhra Pradesh | Rollapadu
Sri Lankamalleswara Wildlife Sanctuary | Andhra Pradesh | Lankamalleswara
Gundla Brahmeswaram Wildlife Sanctuary | Andhra Pradesh | Gundla Brahmeswaram
Kambalakonda Wildlife Sanctuary | Andhra Pradesh | Kambalakonda
Koundinya Wildlife Sanctuary | Andhra Pradesh | Koundinya
Sri Penusila Narasimha Wildlife Sanctuary | Andhra Pradesh | Penusila
Talakona | Andhra Pradesh""", view="AP")

# ---- World geography (view "W": the world map; places checked to fall in or near the country given, "-" = at sea)
# "Name @ lon,lat | other names": a region's label put by hand (a range, a desert, a cyclone belt), not a precise place.
# "Name ~ style | other names : lon lat, lon lat / lon lat, ...": a diagram line (warm / cold current, wind, low / high belt).
layer("wgrid", "Geography: World", "Latitudes, longitudes and time", 4, r"^Earth – Shape, Size, Geoid", "places",
      """Royal Observatory, Greenwich | United Kingdom | Greenwich
International Date Line @ 179.5,12 | Date Line""", overlay="worldgrid", view="W", scope="W",
      more=[r"^Motions of the Earth"], about="Lines: Equator, Tropics of Cancer and Capricorn, Arctic and Antarctic Circles, Prime Meridian (0°) and the 180° meridian the Date Line follows.")
layer("wplates", "Geography: World", "Plates, earthquakes and volcanoes", 4, r"^Volcanoes – Types", "places",
      """Mount Fuji | Japan | Fuji
Mount Etna | Italy | Etna
Mount Vesuvius | Italy | Vesuvius
Stromboli | Italy
Krakatoa | Indonesia | Krakatau
Mount Tambora | Indonesia | Tambora
Mount Pinatubo | Philippines | Pinatubo
Mauna Loa | United States of America
Kilauea | United States of America
Mount St. Helens | United States of America | St Helens
Mount Kilimanjaro | United Republic of Tanzania | Kilimanjaro
Cotopaxi | Ecuador
Popocatépetl | Mexico | Popocatepetl
Eyjafjallajökull | Iceland | Eyjafjallajokull
Mount Erebus | Antarctica | Erebus
Ring of Fire @ -160,35 | Pacific Ring of Fire; Circum-Pacific""", overlay="plates", view="W", scope="W",
      more=[r"^Earthquakes – Causes", r"^Folding, Faulting"], about="Red lines: the boundaries of the Earth's plates; most earthquakes and volcanoes lie along them (the Pacific Ring of Fire).")
layer("wrelief", "Geography: World", "Continents – mountains, plateaus, plains and deserts", 4, r"^World – Continents", "places",
      """Mount Everest | Nepal | Everest; Sagarmatha
K2 | Pakistan | Godwin-Austen
Aconcagua | Argentina
Denali | United States of America | Mount McKinley; McKinley
Mount Elbrus | Russia | Elbrus
Mont Blanc | France
Rocky Mountains @ -110,42 | Rockies
Andes @ -70,-20 | Andes Mountains
Alps @ 10,46.4 | Alpine
Atlas Mountains @ -5,32 | Atlas
Ural Mountains @ 59,58 | Urals; Ural
Appalachian Mountains @ -80,38 | Appalachians; Appalachian
Great Dividing Range @ 148,-28
Drakensberg @ 29.5,-29.5
Tibetan Plateau @ 88,33 | Tibet Plateau; Plateau of Tibet
Pamir Knot @ 73,38.5 | Pamir; Pamirs
Colorado Plateau @ -110.5,36.5
Brazilian Highlands @ -47,-15 | Brazilian Plateau
Sahara @ 10,23 | Sahara Desert
Kalahari Desert @ 22,-23 | Kalahari
Gobi Desert @ 105,43 | Gobi
Atacama Desert @ -69.5,-24 | Atacama
Arabian Desert @ 50,21 | Rub' al Khali; Rub al Khali
Great Victoria Desert @ 128,-28
Taklamakan Desert @ 83,39 | Taklamakan; Taklimakan
Patagonian Desert @ -69,-45 | Patagonia
Prairies @ -100,46 | Prairie
Pampas @ -62,-35
Steppes @ 62,48 | Steppe
Llanos @ -68,7""", view="W", scope="W")
layer("wwater", "Geography: World", "World rivers, lakes, seas, straits and canals", 4, r"^World – Major Rivers", "rivers",
      """Suez Canal | Egypt | Suez
Panama Canal | Panama
Kiel Canal | Germany | Kiel
Strait of Gibraltar | - | Gibraltar
Strait of Hormuz | - | Hormuz
Strait of Malacca | - | Malacca
Bab-el-Mandeb | - | Bab el-Mandeb; Bab al-Mandab
Bosphorus | Turkey | Bosporus
Dardanelles | Turkey
Bering Strait | - | Bering
Strait of Dover | - | Dover Strait; Dover
Palk Strait | - | Palk
Lake Baikal | Russia | Baikal
Lake Superior | United States of America | Superior
Lake Victoria | Uganda | Victoria
Caspian Sea | - | Caspian
Dead Sea | - 
Lake Titicaca | Peru | Titicaca
Lake Tanganyika | United Republic of Tanzania | Tanganyika
Aral Sea | Kazakhstan | Aral""",
      rivers="Nile; Amazonas=Amazon; Mississippi; Missouri; Yangtze; Chang Jiang=Yangtze; Huang=Hwang Ho; Congo; Niger; Zambezi; Danube; Rhine; Volga; Mekong; Murray; Lena; Yenisey; Mackenzie; St. Lawrence; Orinoco; Tigris; Euphrates; Parana; Amur; Colorado", view="W", scope="W")
layer("wocean", "Geography: World", "Ocean floor – trenches, ridges and banks", 4, r"^Oceans – Relief", "places",
      """Mariana Trench | - | Marianas Trench; Challenger Deep
Tonga Trench | - | Tonga
Puerto Rico Trench | - | Puerto Rico
Sunda Trench | - | Java Trench
Kuril–Kamchatka Trench | - | Kuril Trench
Atacama Trench | - | Peru–Chile Trench; Peru-Chile Trench
Mid-Atlantic Ridge @ -30,10 | Mid Atlantic Ridge
Carlsberg Ridge @ 62,6
Grand Banks @ -50,45 | Grand Bank
Dogger Bank @ 2.5,54.8""", view="W", scope="W")
layer("wwinds", "Geography: World", "Pressure belts and planetary winds", 4, r"^Atmospheric Pressure – Pressure Belts", "places",
      """Equatorial low (doldrums) ~ low | Doldrums; equatorial low; ITCZ : -180 0, 180 0
Subtropical highs (horse latitudes) ~ high | horse latitudes; subtropical high : -180 30, 180 30 / -180 -30, 180 -30
Subpolar lows ~ low | subpolar low; sub-polar low : -180 60, 180 60 / -180 -60, 180 -60
Trade winds ~ wind | trade winds; trades; north-east trade; south-east trade : -35 27, -48 8 / -140 27, -153 8 / 155 27, 142 8 / -15 -27, -28 -8 / -105 -27, -118 -8 / 95 -27, 82 -8
Westerlies ~ wind | westerlies; roaring forties; furious fifties : -60 35, -42 52 / 150 36, 168 52 / -5 -35, 15 -52 / 95 -35, 115 -52 / -150 -35, -130 -52
Polar easterlies ~ wind | polar easterlies : -20 82, -38 66 / 120 82, 102 66 / 60 -82, 42 -66 / -120 -82, -138 -66""", view="W", scope="W",
      about="Diagram: the pressure belts (purple = low, brown = high) and the planetary winds between them, bent by the Coriolis force (right in the north, left in the south).")
layer("wcurrents", "Geography: World", "Ocean currents – warm and cold", 4, r"^Ocean Movements", "places",
      """Gulf Stream ~ warm | Gulf Stream : -80 25, -79 30, -74 36, -65 40, -50 42
North Atlantic Drift ~ warm | North Atlantic Drift; North Atlantic Current : -45 45, -30 50, -15 55, 0 61, 10 66
Canary Current ~ cold | Canary : -12 40, -15 32, -18 25, -21 18
Labrador Current ~ cold | Labrador : -60 62, -55 55, -50 48, -52 43
North Equatorial Current ~ warm | North Equatorial Current : -20 14, -40 13, -60 14
Brazil Current ~ warm | Brazil Current; Brazilian Current : -35 -8, -38 -18, -45 -27, -52 -35
Benguela Current ~ cold | Benguela : 15 -34, 12 -25, 10 -15
Agulhas Current ~ warm | Agulhas : 40 -15, 35 -25, 28 -33, 20 -37
Kuroshio Current ~ warm | Kuroshio; Kuro Shio; Japan Current : 122 20, 127 28, 135 33, 145 36
Oyashio Current ~ cold | Oyashio; Oya Shio; Kurile Current : 160 52, 152 46, 145 42
California Current ~ cold | California Current : -125 45, -122 35, -115 25
Humboldt Current ~ cold | Humboldt; Peru Current; Peruvian Current : -75 -42, -76 -28, -80 -15, -82 -5
East Australian Current ~ warm | East Australian : 155 -15, 154 -25, 152 -33
West Australian Current ~ cold | West Australian : 112 -35, 110 -28, 110 -20
West Wind Drift ~ cold | West Wind Drift; Antarctic Circumpolar; circumpolar current : -60 -56, 0 -53, 60 -53, 120 -56, 178 -58
Somali Current ~ warm | Somali Current : 45 -2, 50 6, 53 11""", view="W", scope="W",
      about="Diagram: red arrows are warm currents (from the equator), blue arrows cold ones (towards the equator). Paths are drawn schematically.")
layer("wcyclones", "Geography: World", "Cyclones and their local names", 4, r"^Atmospheric Disturbances", "places",
      """Hurricanes @ -65,22 | hurricane; hurricanes
Typhoons @ 135,20 | typhoon; typhoons
Willy-willies @ 120,-18 | willy-willy; willy willy; willy-willies
Tropical cyclones (Bay of Bengal) @ 88,15 | Bay of Bengal cyclone; cyclones in the Bay of Bengal
Tornadoes @ -97,36 | tornado; tornadoes; Tornado Alley
Baguios @ 123,12 | baguio""", view="W", scope="W")
layer("wcoral", "Geography: World", "Coral reefs", 4, r"^Biological Characteristics of Oceans", "places",
      """Great Barrier Reef | Australia
Belize Barrier Reef | Belize | Belize
New Caledonia Barrier Reef @ 165.5,-21.5 | New Caledonia
Gulf of Mannar @ 79,9 | Gulf of Mannar
Lakshadweep @ 72.6,10.5 | Lakshadweep""", view="W", scope="W")

# ---- History
layer("ivc", "History: India", "Indus Valley sites in India", 1, r"^Indus Valley Civilization – Discovery", "places",
      """Lothal | Gujarat
Dholavira | Gujarat
Surkotada | Gujarat
Rangpur | Gujarat
Kalibangan | Rajasthan
Rakhigarhi | Haryana
Banawali | Haryana
Bhirrana | Haryana
Rupnagar | Punjab | Ropar
Alamgirpur | Uttar Pradesh
Sanauli | Uttar Pradesh | Sinauli
Daimabad | Maharashtra""")
layer("ashoka", "History: India", "Ashokan edicts", 1, r"^Ashokan Inscriptions", "places",
      """Girnar | Gujarat | Junagadh
Kalsi | Uttarakhand
Dhauli | Odisha
Jaugada | Odisha
Sopara | Maharashtra | Nala Sopara
Yerragudi | Andhra Pradesh | Erragudi; Yerragudi
Rajula Mandagiri | Andhra Pradesh
Maski | Karnataka
Brahmagiri | Karnataka
Sannati | Karnataka
Bairat | Rajasthan | Viratnagar
Rupnath | Madhya Pradesh
Sasaram | Bihar | Sahasram
Sarnath | Uttar Pradesh
Lauriya Nandangarh | Bihar
Rampurva | Bihar
Sanchi | Madhya Pradesh
Topra | Haryana""")
layer("buddhist", "History: India", "Buddhist sites", 1, r"^Spread and Decline of Buddhism", "places",
      """Bodh Gaya | Bihar | Bodhgaya
Sarnath | Uttar Pradesh
Kushinagar | Uttar Pradesh | Kusinara
Rajgir | Bihar | Rajagriha
Vaishali | Bihar
Nalanda | Bihar
Sanchi | Madhya Pradesh
Ajanta | Maharashtra | Ajanta Caves
Ellora | Maharashtra | Ellora Caves
Karla | Maharashtra | Karle; Karla Caves
Bhaja | Maharashtra
Bharhut | Madhya Pradesh""")
layer("apbuddhist", "History: Andhra Pradesh", "Buddhist sites of Andhra", 1, r"^Satavahana Art and Architecture", "places",
      """Amaravati | Andhra Pradesh | Dharanikota; Dhanyakataka
Nagarjunakonda | Andhra Pradesh | Vijayapuri; Sriparvata
Bhattiprolu | Andhra Pradesh
Salihundam | Andhra Pradesh
Thotlakonda | Andhra Pradesh
Bavikonda | Andhra Pradesh
Pavurallakonda | Andhra Pradesh
Sankaram | Andhra Pradesh | Bojjanakonda
Guntupalli | Andhra Pradesh | Jilakarragudem
Ghantasala | Andhra Pradesh
Jaggayyapeta | Andhra Pradesh
Chandavaram | Andhra Pradesh
Ramatheertham | Andhra Pradesh | Ramatirtham
Adurru | Andhra Pradesh
Gudivada | Andhra Pradesh
Goli | Andhra Pradesh""", view="AP")
layer("apdynasties", "History: Andhra Pradesh", "Capitals and forts of Andhra's dynasties", 1, r"^Satavahanas – Origin", "places",
      """Dharanikota | Andhra Pradesh | Dhanyakataka; Dhanyakatakam
Nagarjunakonda | Andhra Pradesh | Vijayapuri
Pedavegi | Andhra Pradesh | Vengi
Mukhalingam | Andhra Pradesh | Kalinganagara
Kondavidu | Andhra Pradesh | Kondaveedu
Addanki | Andhra Pradesh
Rajahmundry | Andhra Pradesh | Rajamahendravaram; Rajamundry
Penukonda | Andhra Pradesh
Chandragiri | Andhra Pradesh
Hampi | Karnataka | Vijayanagara
Warangal | Telangana | Orugallu
Golconda | Telangana | Golkonda
Kurnool | Andhra Pradesh
Gandikota | Andhra Pradesh
Udayagiri | Andhra Pradesh
Bobbili | Andhra Pradesh
Vizianagaram | Andhra Pradesh""", view="AP")
layer("aptemples", "History: Andhra Pradesh", "Temples, caves and art of Andhra", 1, r"^Vishnukundin Art and Architecture", "places",
      """Lepakshi | Andhra Pradesh
Srisailam | Andhra Pradesh
Tirumala | Andhra Pradesh | Tirupati
Srikalahasti | Andhra Pradesh | Sri Kalahasti; Kalahasti
Simhachalam | Andhra Pradesh
Draksharamam | Andhra Pradesh | Draksharama
Ahobilam | Andhra Pradesh
Mukhalingam | Andhra Pradesh
Annavaram | Andhra Pradesh
Mahanandi | Andhra Pradesh
Undavalli | Andhra Pradesh | Undavalli Caves
Mogalrajapuram | Andhra Pradesh
Bhairavakonda | Andhra Pradesh
Bhimavaram | Andhra Pradesh | Somarama
Samalkot | Andhra Pradesh | Kumararama; Samarlakota""", view="AP")
layer("apfreedom", "History: Andhra Pradesh", "Andhra in the freedom struggle", 1, r"^Andhra in the Freedom Movement", "places",
      """Chintapalle | Andhra Pradesh | Chintapalli
Krishnadevipeta | Andhra Pradesh
Rampachodavaram | Andhra Pradesh | Rampa
Chirala | Andhra Pradesh | Chirala-Perala; Perala
Pedanandipadu | Andhra Pradesh
Palnadu | Andhra Pradesh | Palnad
Machilipatnam | Andhra Pradesh | Masulipatnam
Kakinada | Andhra Pradesh | Cocanada
Rajahmundry | Andhra Pradesh | Rajamahendravaram
Nellore | Andhra Pradesh
Koilkuntla | Andhra Pradesh | Uyyalawada; Nossam""", view="AP")
layer("freedom", "History: India", "Freedom struggle – key places", 1, r"^Champaran, Ahmedabad Mill", "places",
      """Champaran | Bihar | Motihari; Bettiah
Kheda | Gujarat | Kaira
Bardoli | Gujarat
Dandi | Gujarat
Sabarmati | Gujarat | Sabarmati Ashram
Chauri Chaura | Uttar Pradesh
Amritsar | Punjab | Jallianwala Bagh
Meerut | Uttar Pradesh
Barrackpore | West Bengal
Jhansi | Uttar Pradesh
Lucknow | Uttar Pradesh
Kakori | Uttar Pradesh
Surat | Gujarat""")

# ---------------------------------------------------------------- notes text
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


SENT = []  # (book, row, sec, text)
CTX = []  # each line's heading: section title / sub-heading
TITLES = {}
ix = json.load(open(f"{A}/index.json", encoding="utf8"))
for b in range(1, 7):
    bk = json.load(open(f"{A}/book{b}.json", encoding="utf8"))
    rows = [r for u in bk["units"] for r in u["rows"]]
    for ri, row in enumerate(rows):
        TITLES[(b, ri)] = row["title"]
        if ix["books"][b - 1]["rows"][ri].get("hide"):
            continue
        for si, sec in enumerate(row["secs"]):
            head = sec.get("t", "")
            for bl in sec["b"]:
                if bl.get("k") == "h":
                    head = sec.get("t", "") + " / " + runs_text(bl.get("x", []))
                    continue
                for line in block_lines(bl):
                    for s in re.split(r"(?<=[.;!?])\s+(?=[A-Z(])", line):
                        s = re.sub(r"\s+", " ", s).strip()
                        if 25 <= len(s) <= 400:
                            SENT.append((b, ri, si, s))
                            CTX.append(fold(head))
SENT_F = [fold(s[3]) for s in SENT]
print(f"notes: {len(SENT)} sentences")

PYQ = []
for b in range(1, 7):
    m = json.load(open(f"{A}/mcq{b}.json", encoding="utf8"))
    for qs in m["rows"].values():
        for q in qs:
            if q["id"].startswith("y"):
                PYQ.append((q["id"], fold(q.get("s", "") + " " + " ".join(q.get("o", [])))))
print(f"PYQs: {len(PYQ)}")


def rx(terms):
    terms = [t for t in terms if t]
    return re.compile(r"(?<![a-z])(" + "|".join(re.escape(fold(t)) for t in sorted(terms, key=len, reverse=True)) + r")(?![a-z])")


def find_row(book, pat):
    for (b, r), t in TITLES.items():
        if b == book and re.search(pat, t, re.I) and not ix["books"][b - 1]["rows"][r].get("hide"):
            return r
    raise SystemExit(f"no section for {pat}")


def facts(pattern, row_pref, limit=3):
    """sentences naming the item: the layer's own section first, then anywhere in the notes"""
    own, other = [], []
    for i, f in enumerate(SENT_F):
        if pattern.search(f):
            (own if (SENT[i][0], SENT[i][1]) == row_pref else other).append(i)
    pick = sorted(own, key=lambda i: abs(len(SENT[i][3]) - 140))[:limit]
    if len(pick) < limit:
        pick += sorted(other, key=lambda i: abs(len(SENT[i][3]) - 140))[:limit - len(pick)]
    secs = Counter((SENT[i][0], SENT[i][1], SENT[i][2]) for i in own + other)
    return [[SENT[i][3], SENT[i][0], SENT[i][1], SENT[i][2]] for i in pick], (list(secs.most_common(1)[0][0]) if secs else None), len(own) + len(other)


def pyqs(pattern):
    return [i for i, t in PYQ if pattern.search(t)]


# ---------------------------------------------------------------- geometry
def rnd(c):
    return [round(c[0], 3), round(c[1], 3)]


def rings(g, tol):
    g = g.simplify(tol, preserve_topology=True)
    polys = [g] if g.geom_type == "Polygon" else list(getattr(g, "geoms", []))
    out = []
    for p in polys:
        if p.area * 1e4 < tol * tol * 2e4 and len(polys) > 1 and p.area < 0.002:
            continue  # specks
        out.append([rnd(c) for c in p.exterior.coords])
    return out


ALIAS = {}
_parts = defaultdict(list)
for f in json.load(open(f"{GEO}/india.geojson", encoding="utf8"))["features"]:
    _parts[f["properties"]["st_nm"]].append(shape(f["geometry"]).buffer(0))
STATES, STATE_GEOM = [], {}
for n, gs in sorted(_parts.items()):
    g = unary_union(gs).buffer(0.002).buffer(-0.002)
    STATE_GEOM[n] = g
    STATES.append({"n": n, "p": rings(g, 0.03)})
COUNTRY_GEOM, COUNTRIES = {}, []
for f in json.load(open(f"{GEO}/countries.geojson", encoding="utf8"))["features"]:
    n = f["properties"]["ADMIN"]
    g = shape(f["geometry"]).buffer(0)
    COUNTRY_GEOM[n] = g
    COUNTRIES.append({"n": n, "p": rings(g, 0.05)})
PLATES = []
for f in json.load(open(f"{GEO}/plates.json", encoding="utf8"))["features"]:
    g = shape(f["geometry"]).simplify(0.15)
    for ln in ([g] if g.geom_type == "LineString" else list(g.geoms)):
        PLATES.append([rnd(c) for c in ln.coords])
apd = json.load(open(f"{GEO}/ap.geojson", encoding="utf8"))
DISTRICTS, DIST_GEOM = [], {}
for f in apd["features"]:
    n = f["properties"]["district"]
    g = shape(f["geometry"]).buffer(0)
    DIST_GEOM[n] = g
    DISTRICTS.append({"n": n, "p": rings(g, 0.008)})
ap_geom = STATE_GEOM["Andhra Pradesh"]

# region names in the notes -> state / district names on the map
STATE_ALIASES = {
    "Andaman and Nicobar Islands": ["Andaman", "Nicobar"], "Odisha": ["Orissa"], "Tamil Nadu": ["Tamilnadu"],
    "Jammu and Kashmir": ["J&K", "Kashmir"], "Uttarakhand": ["Uttaranchal"], "Chhattisgarh": ["Chattisgarh"],
    "Puducherry": ["Pondicherry"], "Telangana": [], "Delhi": ["NCT of Delhi"], "Lakshadweep": [],
}
STATE_TERMS = {s["n"]: [s["n"]] + STATE_ALIASES.get(s["n"], []) for s in STATES}
AREA_TERMS = {  # regions the notes name -> the states they lie in
    "Indo-Gangetic|Gangetic plain|Ganga plain|Ganga basin": ["Punjab", "Haryana", "Uttar Pradesh", "Bihar", "West Bengal"],
    "Brahmaputra valley|Assam valley": ["Assam"], "Malwa": ["Madhya Pradesh"], "Bundelkhand": ["Uttar Pradesh", "Madhya Pradesh"],
    "Chota Nagpur|Chotanagpur": ["Jharkhand"], "Malabar": ["Kerala"], "Konkan": ["Maharashtra", "Goa"], "Vidarbha|Marathwada": ["Maharashtra"],
    "Saurashtra|Kutch|Kachchh": ["Gujarat"], "Thar|western Rajasthan|Marwar": ["Rajasthan"], "Sundarbans|Sunderbans": ["West Bengal"],
    "Rayalaseema|Coastal Andhra": ["Andhra Pradesh"], "Terai|Tarai": ["Uttar Pradesh", "Uttarakhand"], "Nilgiri": ["Tamil Nadu"],
    "Coorg|Kodagu|Chikmagalur": ["Karnataka"], "Darjeeling": ["West Bengal"], "Kashmir valley": ["Jammu and Kashmir"],
}
OLD13 = {  # the 13 districts before 2022, as most notes name them -> today's districts
    "Srikakulam": ["Srikakulam"], "Vizianagaram": ["Vizianagaram", "Parvathipuram Manyam"],
    "Visakhapatnam": ["Visakhapatnam", "Anakapalli", "Alluri Sitharama Raju"],
    "East Godavari": ["East Godavari", "Kakinada", "Konaseema"], "West Godavari": ["West Godavari", "Eluru"],
    "Krishna": ["Krishna", "NTR"], "Guntur": ["Guntur", "Palnadu", "Bapatla"], "Prakasam": ["Prakasam"],
    "Nellore": ["Sri Potti Sriramulu Nellore"], "Kadapa": ["YSR", "Annamayya"], "Kurnool": ["Kurnool", "Nandyal"],
    "Anantapur": ["Anantapuramu", "Sri Sathya Sai"], "Chittoor": ["Chittoor", "Tirupati"],
}
DIST_TERMS = {
    "Kadapa": ["Kadapa", "Cuddapah", "YSR Kadapa", "Y.S.R. Kadapa", "YSR district"], "Anantapur": ["Anantapur", "Anantapuramu", "Ananthapur"],
    "Nellore": ["Nellore", "SPS Nellore", "Sri Potti Sriramulu Nellore"], "Visakhapatnam": ["Visakhapatnam", "Vizag", "Visakha"],
    "Alluri Sitharama Raju": ["Alluri Sitharama Raju", "ASR district", "Paderu"], "Parvathipuram Manyam": ["Parvathipuram", "Manyam"],
    "Sri Sathya Sai": ["Sri Sathya Sai", "Puttaparthi"], "Konaseema": ["Konaseema", "Amalapuram"], "NTR": ["NTR district"],
    "Annamayya": ["Annamayya", "Rayachoti"], "Palnadu": ["Palnadu", "Palnad", "Narasaraopet"], "Nandyal": ["Nandyal"],
    "Eluru": ["Eluru"], "Bapatla": ["Bapatla"], "Kakinada": ["Kakinada"], "Anakapalli": ["Anakapalli"], "Tirupati": ["Tirupati district"],
}
REGION_RX = {}
if True:
    for n, t in STATE_TERMS.items():
        REGION_RX[("IN", n)] = (rx(t), [n])
    for t, states in AREA_TERMS.items():
        REGION_RX[("IN", t)] = (rx(t.split("|")), states)
    for old, new in OLD13.items():
        REGION_RX[("AP", old)] = (rx(DIST_TERMS.get(old, [old])), new)
    for d in DIST_GEOM:
        if d not in OLD13 and d not in [x for v in OLD13.values() for x in v if x != d]:
            pass
    for d, t in DIST_TERMS.items():
        if d not in OLD13:
            REGION_RX[("AP", d)] = (rx(t), [d])
    # names shared by a 2022 district and an old one (Krishna, Guntur...) are counted once, by the old name

# rivers
rv = json.load(open(f"{GEO}/rivers.geojson", encoding="utf8"))
RIV = defaultdict(list)
for f in rv["features"]:
    n = f["properties"].get("name") or ""
    g = shape(f["geometry"])
    lines = [g] if g.geom_type == "LineString" else list(g.geoms)
    for ln in lines:
        RIV[key(n)].append(ln)

# gazetteer
GZ = defaultdict(list)
with zipfile.ZipFile(f"{GEO}/IN.zip") as z:
    for line in io.TextIOWrapper(z.open("IN.txt"), encoding="utf8"):
        c = line.rstrip("\n").split("\t")
        lat, lon = float(c[4]), float(c[5])
        rec = (c[1], lat, lon, c[6], c[7], int(c[14] or 0))
        names = {c[1], c[2]} | set(c[3].split(",")) if c[3] else {c[1], c[2]}
        for nm in names:
            k = key(nm)
            if k:
                GZ[k].append(rec)
print(f"gazetteer: {len(GZ)} names")
FCLASS = {"S": 0, "H": 1, "T": 2, "L": 3, "P": 4, "A": 6, "V": 5, "R": 7, "U": 8}


def state_of(lon, lat):
    p = Point(lon, lat)
    for n, g in STATE_GEOM.items():
        if g.contains(p):
            return n
    n, d = min(((n, g.distance(p)) for n, g in STATE_GEOM.items()), key=lambda x: x[1])
    return n if d < 0.12 else None  # coastal / island points just off the outline


WD_CACHE = "tools/data/map_wikidata.json"
WD = json.load(open(WD_CACHE, encoding="utf8")) if os.path.exists(WD_CACHE) else {}


def wikidata(name):
    """[(label, lat, lon)]: Wikidata's best matches for a name that have coordinates (cached in tools/data)"""
    if name in WD:
        return WD[name]
    import time, urllib.parse, urllib.request
    ua = {"User-Agent": "appsc-study-app-map-builder/1.0"}
    def get(u):
        for _ in range(3):
            try:
                return json.load(urllib.request.urlopen(urllib.request.Request(u, headers=ua), timeout=30))
            except Exception:
                time.sleep(5)
        return {}
    resp = get("https://www.wikidata.org/w/api.php?action=wbsearchentities&language=en&format=json&limit=7&search="
               + urllib.parse.quote(name))
    if "search" not in resp:
        return []  # no answer (rate limit, network): not cached, asked again next run
    res = resp["search"]
    out = []
    if res:
        ents = get("https://www.wikidata.org/w/api.php?action=wbgetentities&props=claims|labels&languages=en&format=json&ids="
                   + "|".join(r["id"] for r in res)).get("entities", {})
        for r in res:
            for c in ents.get(r["id"], {}).get("claims", {}).get("P625", [])[:1]:
                v = c.get("mainsnak", {}).get("datavalue", {}).get("value")
                if v:
                    out.append([r.get("label", name), v["latitude"], v["longitude"]])
    WD[name] = out
    time.sleep(1.0)
    return out


def locate(names, state):
    want = ALIAS.get(state, state)
    best = None
    for rec in GZ.get(key(names[0]), []):  # 1. the exact name in GeoNames, inside the state
        name, lat, lon, fc, fcode, pop = rec
        if state_of(lon, lat) == want:
            score = (0 if key(name) == key(names[0]) else 1, FCLASS.get(fc, 9), -pop)
            if best is None or score < best[0]:
                best = (score, lat, lon, name)
    if best:
        return best
    for nm in names:  # 2. Wikidata (archaeological sites, dams, parks GeoNames lacks), inside the state
        for label, lat, lon in wikidata(nm):
            if key(nm) in key(label) and state_of(lon, lat) == want:
                return ((0,), lat, lon, label)
    for nm in names:  # 3. another name in GeoNames, or a GeoNames name that starts with it, inside the state
        ks = [key(nm)] + ([k for k in GZ if k.startswith(key(nm) + " ")][:50] if len(key(nm)) > 5 else [])
        for k in ks:
            for rec in GZ.get(k, []):
                name, lat, lon, fc, fcode, pop = rec
                if state_of(lon, lat) == want:
                    score = (FCLASS.get(fc, 9), -pop)
                    if best is None or score < best[0]:
                        best = (score, lat, lon, name)
        if best:
            return best
    return None


def locate_world(names, country):
    """Wikidata only (GeoNames here covers India): the first match with coordinates in or near the country ("-": at sea)"""
    for nm in names:
        for label, lat, lon in wikidata(nm):
            if key(nm) not in key(label):
                continue
            if country == "-":
                return ((0,), lat, lon, label)
            g = COUNTRY_GEOM.get(country)
            assert g is not None, country
            if g.distance(Point(lon, lat)) < 1.0:
                return ((0,), lat, lon, label)
    return None


STYLE = {"warm": ("#D23B2E", 1), "cold": ("#2563EB", 1), "wind": ("#0E7490", 1), "low": ("#7C3AED", 0), "high": ("#B45309", 0)}


# ---------------------------------------------------------------- build
out_layers, unresolved, dropped = [], [], []
for lay in L:
    row = find_row(lay["book"], lay["row"])
    rp = (lay["book"], row)
    rows_ok = {rp} | {(lay["book"], find_row(lay["book"], m)) for m in lay["more"]}
    items = []
    for line in [x.strip() for x in lay["items"].splitlines() if x.strip()]:
        if "~" in line.split(":")[0]:  # a diagram line: "Name ~ style | other names : lon lat, ... / ..."
            head, _, coords = line.partition(" : ")
            name, _, rest = head.partition("~")
            style, _, alts = rest.partition("|")
            name, style = name.strip(), style.strip()
            alts = [a.strip() for a in alts.split(";") if a.strip()]
            lines = [[[float(v) for v in pt.split()] for pt in seg.split(",")] for seg in coords.split("/")]
            pat = rx([name] + alts)
            fx, link, n = facts(pat, rp)
            col, arrow = STYLE[style]
            items.append({"t": "l", "n": name, "ln": [[rnd(c) for c in seg] for seg in lines], "f": fx, "l": link,
                          "q": pyqs(pat), "c": col, "ar": arrow})
            continue
        if "@" in line.split("|")[0]:  # a region's label placed by hand
            head, _, alts = line.partition("|")
            name, _, ll = head.partition("@")
            name = name.strip()
            lon, lat = [float(v) for v in ll.split(",")]
            alts = [a.strip() for a in alts.split(";") if a.strip()]
            pat = rx([name] + alts)
            fx, link, n = facts(pat, rp)
            q = pyqs(pat)
            if not fx and not q:
                dropped.append(f"{lay['id']}: {name} (not in the notes or PYQs)")
                continue
            items.append({"t": "p", "n": name, "ll": [lon, lat], "f": fx, "l": link, "q": q, "lab": 1})
            continue
        if "=" in line and "|" not in line:  # region concept
            label, terms = [x.strip() for x in line.split("=", 1)]
            terms, _, fixed = terms.partition("=>")
            terms = [t.strip() for t in terms.split(";") if t.strip()]
            fixed = [x.strip() for x in fixed.split(";") if x.strip()]
            pat = rx(terms)
            hits = [i for i, f in enumerate(SENT_F) if (SENT[i][0], SENT[i][1]) in rows_ok and (pat.search(f) or pat.search(CTX[i]))]
            if lay["scope"] == "AP":  # AP pages also come from the AP economy / history notes
                hits += [i for i, f in enumerate(SENT_F) if (SENT[i][0], SENT[i][1]) not in rows_ok and pat.search(f)
                         and re.search(r"andhra|\bap\b|rayalaseema|coastal andhra|north coastal", f)]
            def count(ix):
                c = Counter()
                for i in ix:
                    for (sc, n), (r_, names) in REGION_RX.items():
                        if sc == lay["scope"] and r_.search(SENT_F[i]):
                            for nm in names:
                                c[nm] += 1
                return c
            # lines that name the concept first; the lines under a heading naming it only when those name no area
            regions = count([i for i in hits if pat.search(SENT_F[i])]) or count(hits)
            if fixed:
                bad = [x for x in fixed if x not in STATE_GEOM and x not in DIST_GEOM]
                assert not bad, (label, bad)
                regions = Counter({x: 100 - k for k, x in enumerate(fixed)})
            fx, link, n = facts(pat, rp)
            # the facts shown are the sentences that also name a region, when there are such
            named = [i for i in hits if any(r_.search(SENT_F[i]) for (sc, _), (r_, _) in REGION_RX.items() if sc == lay["scope"])]
            if named:
                # lines that name the concept itself first, then lines under its heading
                pick = sorted(named, key=lambda i: (not pat.search(SENT_F[i]), abs(len(SENT[i][3]) - 160)))[:3]
                fx = [[SENT[i][3], SENT[i][0], SENT[i][1], SENT[i][2]] for i in pick]
            q = pyqs(pat)
            if not regions and not fx:
                dropped.append(f"{lay['id']}: {label} (not in the notes)")
                continue
            items.append({"t": "r", "n": label, "reg": [r for r, _ in regions.most_common()], "f": fx, "l": link, "q": q})
        else:  # place
            parts = [x.strip() for x in line.split("|")]
            name, state = parts[0], parts[1]
            alts = [a.strip() for a in parts[2].split(";")] if len(parts) > 2 and parts[2] else []
            loc = locate_world([name] + alts, state) if lay["scope"] == "W" else locate([name] + alts, state)
            pat = rx([name] + alts)
            fx, link, n = facts(pat, rp)
            q = pyqs(pat)
            if not fx and not q:
                dropped.append(f"{lay['id']}: {name} (not in the notes or PYQs)")
                continue
            if not loc:
                unresolved.append(f"{lay['id']}: {name} ({state})")
                continue
            items.append({"t": "p", "n": name, "ll": [round(loc[2], 3), round(loc[1], 3)], "f": fx, "l": link, "q": q})
    for spec in [x.strip() for x in lay["rivers"].split(";") if x.strip()]:
        ne, _, shown = spec.partition("=")
        shown = shown or ne
        lines = RIV.get(key(ne), [])
        if not lines:
            unresolved.append(f"{lay['id']}: river {ne}")
            continue
        geom = unary_union(lines).simplify(0.02)
        segs = [geom] if geom.geom_type == "LineString" else list(geom.geoms)
        pat = rx([shown, ne] + (["Ganges"] if shown == "Ganga" else []))
        fx, link, n = facts(pat, rp)
        items.append({"t": "l", "n": shown, "ln": [[rnd(c) for c in s.coords] for s in segs], "f": fx, "l": link, "q": pyqs(pat)})
    if not items and lay["kind"] != "districts":
        dropped.append(f"layer {lay['id']}: nothing left")
        continue
    out_layers.append({"id": lay["id"], "g": lay["group"], "t": lay["title"], "b": lay["book"], "r": row, "k": lay["kind"],
                       "sc": lay["scope"], "v": lay["view"], "o": lay["overlay"], "a": lay["about"], "i": items})

os.makedirs("tools/data", exist_ok=True)
json.dump(WD, open(WD_CACHE, "w", encoding="utf8"), ensure_ascii=False, indent=0)
data = {"src": "Boundaries and AP districts (2022): india-maps-data; countries and rivers: Natural Earth; plate boundaries: "
               "PB2002 (Bird 2003, via fraxen/tectonicplates, ODC-BY); places: GeoNames (CC BY 4.0) and Wikidata. "
               "Facts and questions: this app's notes and PYQs.",
        "states": STATES, "districts": DISTRICTS, "countries": COUNTRIES, "plates": PLATES, "layers": out_layers}
s = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
open(f"{A}/map.json", "w", encoding="utf8", newline="\n").write(s)
ni = sum(len(l["i"]) for l in out_layers)
print(f"map.json: {len(s) / 1e6:.2f} MB, {len(out_layers)} layers, {ni} items, "
      f"{sum(1 for l in out_layers for i in l['i'] if i['q'])} with PYQs")
for l in out_layers:
    kinds = Counter(i["t"] for i in l["i"])
    print(f"  {l['id']:12} {l['t'][:46]:46} {dict(kinds)}  pyqs {sum(len(i['q']) for i in l['i'])}"
          + (f"  regions {sum(1 for i in l['i'] if i['t'] == 'r' and i['reg'])}/{kinds.get('r', 0)}" if kinds.get("r") else ""))
print("UNRESOLVED (no gazetteer match inside the state):", unresolved)
print("LEFT OUT:", dropped)
