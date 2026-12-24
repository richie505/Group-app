package com.appsc.prep.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Group 2's Map tab (map.json, tools/map_build.py): state outlines, AP's districts, and one layer per notes topic
 * (Geography and History sections) with its places (pins), rivers (lines) and concepts (shaded states / districts).
 * Every item carries sentences from the notes that mention it (with their page) and the ids of the PYQs naming it.
 */
class MapData(
    val source: String,
    val states: List<MapArea>,
    val districts: List<MapArea>,
    val layers: List<MapLayer>,
    /** The world's countries (Natural Earth 110m) and the plates' boundary lines (PB2002), for the world view. */
    val countries: List<MapArea> = emptyList(),
    val plates: List<FloatArray> = emptyList(),
    /** The atlas base maps (atlas.json, tools/atlas_build.py): relief, lakes, glaciers, rivers; political colours. */
    val atlas: Atlas? = null,
) {
    /** The layer groups in file order ("Geography: India", "History: Andhra Pradesh" ...). */
    val groups: List<String> = layers.map { it.group }.distinct()

    companion object {
        /** A quiz index for an item ("map" quiz kind): layer * 1000 + item; item 999 = every PYQ of the layer. */
        fun quizIndex(layer: Int, item: Int) = layer * 1000 + item

        fun parse(e: JsonElement, atlasJson: JsonElement? = null, skip: Set<String> = emptySet()): MapData {
            val o = e.jsonObject
            fun areas(k: String) = o[k]?.jsonArray?.map { a ->
                MapArea(a.jsonObject.str("n"), a.jsonObject["p"]!!.jsonArray.map { ring -> pairs(ring.jsonArray) })
            }.orEmpty()
            return MapData(
                o.str("src"), areas("states"), areas("districts"),
                countries = areas("countries"),
                plates = o["plates"]?.jsonArray?.map { pairs(it.jsonArray) }.orEmpty(),
                atlas = atlasJson?.let { runCatching { Atlas.parse(it.jsonObject, skip) }.getOrNull() },
                layers =
                o["layers"]!!.jsonArray.map { l ->
                    val lo = l.jsonObject
                    MapLayer(
                        lo.str("id"), lo.str("g"), lo.str("t"), lo.int("b"), lo.int("r"), lo.str("k"), lo.str("sc"),
                        lo.str("v"), lo.str("o"), lo.str("a"),
                        shapes = lo["sh"]?.jsonArray?.map { sh ->
                            val so = sh.jsonObject
                            fun col(k: String) = so.str(k).removePrefix("#").toLongOrNull(16)?.let { it or 0xFF000000 }
                            MapShape(
                                kind = so.str("k").firstOrNull() ?: 'p', pts = pairs(so["p"]!!.jsonArray.chunked()),
                                r = (so["r"] as? JsonPrimitive)?.content?.toFloatOrNull() ?: 0f, fill = col("f"), stroke = col("s"),
                                width = (so["w"] as? JsonPrimitive)?.content?.toFloatOrNull() ?: 0.4f, dashed = so.int("d") == 1,
                                arrow = so.int("a") == 1, text = so.str("t"),
                            )
                        }.orEmpty(),
                        items =
                        lo["i"]!!.jsonArray.map { i ->
                            val io = i.jsonObject
                            MapItem(
                                type = io.str("t").firstOrNull() ?: 'p',
                                name = io.str("n"),
                                at = io["ll"]?.jsonArray?.let { it[0].jsonPrimitive.float to it[1].jsonPrimitive.float },
                                lines = io["ln"]?.jsonArray?.map { pairs(it.jsonArray) }.orEmpty(),
                                regions = io["reg"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                                facts = io["f"]?.jsonArray?.map { f ->
                                    val a = f.jsonArray
                                    MapFact(a[0].jsonPrimitive.content, a[1].jsonPrimitive.int, a[2].jsonPrimitive.int, a[3].jsonPrimitive.int)
                                }.orEmpty(),
                                page = (io["l"] as? JsonArray)?.let { Triple(it[0].jsonPrimitive.int, it[1].jsonPrimitive.int, it[2].jsonPrimitive.int) },
                                pyqs = io["q"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty().filter { it !in skip },
                                color = io.str("c").removePrefix("#").toLongOrNull(16)?.let { it or 0xFF000000 },
                                arrow = io.int("ar") == 1,
                                regionLabel = io.int("lab") == 1,
                                symbol = io.str("y"), desc = io.str("d"), rank = io.int("rk").takeIf { it > 0 } ?: 5,
                            )
                        },
                    )
                },
            )
        }

        /** A flat [x, y, x, y ...] array as [[x, y], ...]. */
        private fun JsonArray.chunked(): JsonArray =
            if (isNotEmpty() && this[0] is JsonArray) this else JsonArray(this.chunked(2).map { JsonArray(it) })

        /** [[lon, lat], ...] -> lon, lat, lon, lat ... */
        private fun pairs(a: JsonArray): FloatArray {
            val out = FloatArray(a.size * 2)
            a.forEachIndexed { i, p -> val xy = p.jsonArray; out[2 * i] = xy[0].jsonPrimitive.float; out[2 * i + 1] = xy[1].jsonPrimitive.float }
            return out
        }

        internal fun flat(a: JsonArray) = FloatArray(a.size) { a[it].jsonPrimitive.float }

        private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content ?: ""
        private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
    }
}

/** A state or district: its outline rings, each as lon, lat, lon, lat ... */
class MapArea(val name: String, val rings: List<FloatArray>)

/**
 * One map topic. kind: "places", "rivers", "regions", "districts"; scope: "IN" (regions are states) or "AP"
 * (regions are AP districts); view: "IN", "AP" or "W" (the world; where the map opens); overlay: "grid", "monsoon",
 * "worldgrid", "plates" or "".
 */
class MapLayer(
    val id: String, val group: String, val title: String, val book: Int, val row: Int, val kind: String,
    val scope: String, val view: String, val overlay: String, val about: String, val items: List<MapItem>,
    /** A concept diagram's drawing (view "D"): circles, shapes, lines and captions, drawn as they are. */
    val shapes: List<MapShape> = emptyList(),
) {
    val pyqCount: Int get() = items.flatMap { it.pyqs }.distinct().size
}

/** type: 'p' a place (at = lon to lat), 'l' a river (lines), 'r' a concept shading [regions]. */
class MapItem(
    val type: Char, val name: String, val at: Pair<Float, Float>?, val lines: List<FloatArray>, val regions: List<String>,
    val facts: List<MapFact>, val page: Triple<Int, Int, Int>?, val pyqs: List<String>,
    /** A diagram line's colour (ARGB; warm / cold current, wind, pressure belt) and whether it ends in an arrow. */
    val color: Long? = null, val arrow: Boolean = false,
    /** A label put on a region by hand (a desert, a range, a cyclone belt) rather than a surveyed place. */
    val regionLabel: Boolean = false,
    /** Atlas items: what it is (capital, hq, city, peak, pass, lake, glacier, island, river, range, plateau, desert,
     * plain, sea), a line about it ("Capital of Telangana", "Peak · 8,586 m") and how important it is (1 most). */
    val symbol: String = "", val desc: String = "", val rank: Int = 5,
)

/**
 * A piece of a concept diagram, in the diagram's own units (x 0..100 across, y 0..-120 down): kind 'c' a circle at
 * pts[0..1] with radius r, 'p' a closed shape, 'l' a line (arrow: ends in an arrowhead), 't' a caption.
 */
class MapShape(
    val kind: Char, val pts: FloatArray, val r: Float, val fill: Long?, val stroke: Long?, val width: Float,
    val dashed: Boolean, val arrow: Boolean, val text: String,
)

/** A sentence from the notes and the page (book, row, sec) it comes from. */
class MapFact(val text: String, val book: Int, val row: Int, val sec: Int)

/**
 * The atlas: for each view ("IN", "AP", "W") the sea-depth and land-height bands, lakes, glaciers and rivers; for the
 * political map a colour number for each state ('s'), AP district ('d') and country ('c'), and where its name goes.
 */
class Atlas(
    val views: Map<String, AtlasView>, val colors: Map<Char, Map<String, Int>>, val labels: Map<Char, Map<String, Pair<Float, Float>>>,
    /** The MCQs naming each state ('s'), AP district ('d') and country ('c'): tap one on any map to practise them. */
    val areaMcqs: Map<Char, Map<String, List<String>>> = emptyMap(),
) {
    companion object {
        fun parse(o: JsonObject, skip: Set<String> = emptySet()): Atlas {
            fun rings(a: JsonElement?) = a?.jsonArray?.map { MapData.flat(it.jsonArray) }.orEmpty()
            fun bands(a: JsonElement?) = a?.jsonArray?.map { b -> AtlasBand(b.jsonObject["e"]!!.jsonPrimitive.int, rings(b.jsonObject["r"])) }.orEmpty()
            val views = o["relief"]!!.jsonObject.mapValues { (_, v) ->
                val vo = v.jsonObject
                AtlasView(bands(vo["sea"]), bands(vo["land"]), rings(vo["lakes"]), rings(vo["ice"]), rings(vo["rivers"]))
            }
            val colors = o["col"]!!.jsonObject.entries.associate { (k, v) -> k[0] to v.jsonObject.mapValues { it.value.jsonPrimitive.int } }
            val labels = o["lab"]!!.jsonObject.entries.associate { (k, v) ->
                k[0] to v.jsonObject.mapValues { val a = it.value.jsonArray; a[0].jsonPrimitive.float to a[1].jsonPrimitive.float }
            }
            val aq = o["aq"]?.jsonObject?.entries?.associate { (k, v) -> k[0] to v.jsonObject.mapValues { e -> e.value.jsonArray.map { it.jsonPrimitive.content }.filter { it !in skip } } }.orEmpty()
            return Atlas(views, colors, labels, aq)
        }
    }
}

class AtlasView(val sea: List<AtlasBand>, val land: List<AtlasBand>, val lakes: List<FloatArray>, val ice: List<FloatArray>, val rivers: List<FloatArray>)

/** Everything at least [e] metres high (or, for the sea, at least -[e] deep): its rings, holes included. */
class AtlasBand(val e: Int, val rings: List<FloatArray>)

/** A state ('s'), AP district ('d') or country ('c') as a quiz index for the "maparea" quiz: kind * 10000 + its place in the list. */
object MapAreaQuiz {
    private val kinds = listOf('s', 'd', 'c')
    fun index(kind: Char, i: Int) = kinds.indexOf(kind) * 10000 + i
    fun ids(data: MapData, index: Int): List<String> {
        val kind = kinds.getOrNull(index / 10000) ?: return emptyList()
        val area = when (kind) { 's' -> data.states; 'd' -> data.districts; else -> data.countries }.getOrNull(index % 10000) ?: return emptyList()
        return data.atlas?.areaMcqs?.get(kind)?.get(area.name).orEmpty()
    }
}

/**
 * The map under a map-based question ("The hills marked 1, 2, 3 and 4 are ..."), from qmaps.json: the area shown
 * (lon/lat box) and the numbered marks where the paper's map had them. The paper's words describing its map
 * ("[Map of North-East India: 1 marked in ...]") are then not shown.
 */
class QuestionMap(val title: String, val box: FloatArray, val marks: List<Triple<String, Float, Float>>) {
    companion object {
        private val DESCRIBED = Regex("""\s*\[(?:Map|Outline map)\b[^\]]*\]""", RegexOption.IGNORE_CASE)

        fun parse(e: JsonElement): Map<String, QuestionMap> = e.jsonObject.mapValues { (_, v) ->
            val o = v.jsonObject
            QuestionMap(
                o["t"]?.jsonPrimitive?.content.orEmpty(),
                o["box"]!!.jsonArray.map { it.jsonPrimitive.float }.toFloatArray(),
                o["m"]!!.jsonArray.map { m -> m.jsonArray.let { Triple(it[0].jsonPrimitive.content, it[1].jsonPrimitive.float, it[2].jsonPrimitive.float) } },
            )
        }

        /** the stem without the words that described the paper's map */
        fun stem(stem: String) = stem.replace(DESCRIBED, "").trim()
    }
}
