package com.appsc.prep.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.MapData
import com.appsc.prep.data.MapItem
import com.appsc.prep.data.MapLayer
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.components.TopBar
import com.appsc.prep.ui.theme.C
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Group 2's Map tab: the notes' places and concepts on a map of India and Andhra Pradesh (map.json,
 * tools/map_build.py). Pick a topic (one notes section each); tap a pin, a river or a shaded area for what the notes
 * say about it, then open that notes page or practise the PYQs that name it.
 */
@Composable
fun MapScreen(nav: Nav) {
    val app = LocalApp.current
    val data = remember { app.repo.mapData }
    Column(Modifier.fillMaxSize().background(C.Surface)) {
        TopBar("Map")
        if (data == null || data.layers.isEmpty()) {
            Text("No map in this app.", Modifier.padding(16.dp), color = C.Muted)
            return@Column
        }
        var group by rememberSaveable { mutableStateOf(data.groups.first()) }
        var layerIx by rememberSaveable { mutableIntStateOf(0) }
        var itemIx by rememberSaveable { mutableIntStateOf(-1) }
        var area by remember { mutableStateOf<String?>(null) }
        val layer = data.layers.getOrElse(layerIx) { data.layers.first() }
        // "find it on the map": the place asked, the tap's result, the score
        var quiz by remember(layer.id) { mutableStateOf<MapQuiz?>(null) }
        // outline practice: the names go, every place shows a number; name the asked number from four
        var outline by remember(layer.id) { mutableStateOf<OutlineQuiz?>(null) }
        var searching by remember { mutableStateOf(false) }
        var focus by remember { mutableIntStateOf(0) } // asks the map to zoom to the selected item
        val sfx = com.appsc.prep.ui.components.rememberSfx()
        fun pickLayer(i: Int) {
            layerIx = i
            // a concept map opens on its first concept, so the map is never blank
            itemIx = if (data.layers[i].kind == "regions") 0 else -1
            area = null
        }

        // topic groups, then the group's topics (the first chip finds a place by name)
        Row(Modifier.fillMaxWidth().background(C.Card), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Find a place",
                Modifier.padding(start = 12.dp).clip(RoundedCornerShape(16.dp)).background(C.AccentSoft).clickable { searching = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
            )
            Box(Modifier.weight(1f)) {
                ChipRow(data.groups, group, label = { it.replace(": ", " · ") }) { g ->
                    group = g
                    pickLayer(data.layers.indexOfFirst { it.group == g })
                }
            }
        }
        if (searching) PlaceSearch(data, onDismiss = { searching = false }) { li, ii ->
            searching = false
            group = data.layers[li].group
            layerIx = li; itemIx = ii; area = null; quiz = null; outline = null
            focus++
        }
        val inGroup = data.layers.withIndex().filter { it.value.group == group }
        ChipRow(inGroup.map { it.index }, layerIx, label = { data.layers[it].title }, small = true) { pickLayer(it) }

        // the base map under any topic: plain, political (states in colours) or physical (height and depth)
        var baseOverride by rememberSaveable(layer.id) { mutableStateOf<String?>(null) }
        val base = baseOverride ?: layer.overlay.takeIf { it == "political" || it == "physical" } ?: "plain"
        Box(Modifier.weight(1f).fillMaxWidth()) {
            MapCanvas(
                data, layer, outline?.target ?: if (quiz != null && quiz!!.result == null) -1 else itemIx, base,
                onItem = { i ->
                    val o = outline
                    if (o != null) { if (i in OutlineQuiz.numbered(layer, o.kind)) outline = OutlineQuiz.ask(layer, i, o) }
                    else { itemIx = i; area = null }
                },
                onArea = { if (outline == null) { itemIx = -1; area = it } },
                quizMode = quiz != null && quiz!!.result == null, focus = focus, outline = outline != null,
                only = outline?.kind?.let { OutlineQuiz.numbered(layer, it).toSet() },
                follow = outline?.target ?: -1,
                onPoint = { lon, lat ->
                    val q = quiz ?: return@MapCanvas
                    val t = layer.items[q.target].at!!
                    val km = distanceKm(lon, lat, t.first, t.second)
                    val ok = km <= quizRadius(layer.view, layer.items[q.target].regionLabel)
                    sfx(if (ok) com.appsc.prep.data.Sfx.RIGHT else com.appsc.prep.data.Sfx.WRONG)
                    app.store.recordMapAnswer(ok)
                    quiz = q.copy(result = km, right = q.right + if (ok) 1 else 0, asked = q.asked + 1, tapped = lon to lat)
                    itemIx = q.target
                },
            )
            if (layer.view != "D" && data.atlas != null) {
                Row(
                    Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.94f)).border(1.dp, MapLine, RoundedCornerShape(10.dp)).padding(3.dp),
                ) {
                    listOf("plain" to "Plain", "political" to "Political", "physical" to "Physical").forEach { (k, t) ->
                        val on = k == base
                        Text(
                            t,
                            Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) C.AccentFill else Color.Transparent)
                                .clickable { baseOverride = k }.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = TextStyle(fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) Color.White else MapBody),
                        )
                    }
                }
            }
            if (base == "physical" && layer.view != "D") ReliefKey(Modifier.align(Alignment.BottomStart).padding(8.dp))
            if (layer.kind == "regions" && outline == null) {
                // the concepts of a concept map, as a legend to pick from
                Column(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).width(150.dp).heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.94f))
                        .border(1.dp, MapLine, RoundedCornerShape(10.dp)).verticalScroll(rememberScrollState()).padding(6.dp),
                ) {
                    layer.items.forEachIndexed { i, it ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .background(if (i == itemIx) C.AccentSoft else Color.Transparent)
                                .clickable { itemIx = i; area = null }.padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(if (i == itemIx) REGION else MapMuted))
                            Spacer(Modifier.width(6.dp))
                            Text(it.name, style = TextStyle(fontSize = 12.sp, color = MapInk, fontWeight = if (i == itemIx) FontWeight.SemiBold else FontWeight.Normal))
                        }
                    }
                }
            }
        }

        val item = layer.items.getOrNull(itemIx)
        Column(
            Modifier.fillMaxWidth().heightIn(max = 340.dp).background(C.Card).border(1.dp, C.Line)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            when {
                outline != null -> OutlineCard(layer, outline!!, data, onPick = { k ->
                    val o = outline!!
                    val ok = k == o.target
                    sfx(if (ok) com.appsc.prep.data.Sfx.RIGHT else com.appsc.prep.data.Sfx.WRONG)
                    app.store.recordMapAnswer(ok) // counts like an MCQ: today's count, XP, quests
                    outline = o.copy(picked = k, right = o.right + if (ok) 1 else 0, asked = o.asked + 1)
                }, onNext = { outline = OutlineQuiz.next(layer, outline) }, onPrev = { outline = outline!!.prev?.copy(right = outline!!.right, asked = outline!!.asked) ?: outline }, onStop = { outline = null; itemIx = -1 })
                quiz != null -> QuizCard(layer, quiz!!, onNext = {
                    quiz = MapQuiz.next(layer, quiz)
                    itemIx = -1
                }, onPrev = { quiz = quiz!!.prev?.copy(right = quiz!!.right, asked = quiz!!.asked) ?: quiz; itemIx = -1 }, onStop = { quiz = null; itemIx = -1 })
                item != null -> ItemCard(layer, layerIx, itemIx, item, data, nav)
                area != null -> AreaCard(data, area!!, layer, nav)
                else -> LayerCard(
                    layer, layerIx, nav,
                    onQuiz = if (MapQuiz.places(layer).size >= 4) ({ quiz = MapQuiz.next(layer, null); itemIx = -1 }) else null,
                    onOutline = if (OutlineQuiz.numbered(layer).size >= 4) ({ k -> outline = OutlineQuiz.next(layer, null, k); itemIx = -1; area = null }) else null,
                )
            }
        }
    }
}

private val REGION = Color(0xFFE07A2E)
private val PIN = Color(0xFF3949AB)
private val RIVER = Color(0xFF2B7BB9)

@Composable
private fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, small: Boolean = false, onPick: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(C.Card).horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = if (small) 6.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { t ->
            val on = t == selected
            Text(
                label(t),
                Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) C.AccentFill else C.Chip).clickable { onPick(t) }
                    .padding(horizontal = 12.dp, vertical = if (small) 5.dp else 7.dp),
                style = TextStyle(fontSize = if (small) 12.sp else 13.sp, color = if (on) Color.White else C.Body, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
            )
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun LayerCard(layer: MapLayer, layerIx: Int, nav: Nav, onQuiz: (() -> Unit)? = null, onOutline: ((String?) -> Unit)? = null) {
    val counts = layer.items.groupingBy { it.type }.eachCount()
    val diagram = layer.items.count { it.type == 'l' && it.color != null }
    val what = if (layer.view == "D") "${layer.items.size} parts" else listOfNotNull(
        counts['p']?.let { "$it places" }, (counts['l'] ?: 0).minus(diagram).takeIf { it > 0 }?.let { "$it rivers" },
        diagram.takeIf { it > 0 }?.let { "$it diagram lines" }, counts['r']?.let { "$it concepts" },
    ).joinToString(" · ")
    Text(layer.title, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = C.Ink))
    Text(listOf(what, "${layer.pyqCount} MCQs").filter { it.isNotBlank() }.joinToString(" · "), style = TextStyle(fontSize = 13.sp, color = C.Muted))
    if (layer.about.isNotBlank()) Text(layer.about, Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = C.Body))
    Text(
        if (layer.view == "D") "Tap a part of the diagram for what your notes say about it." else "Tap a pin, river or shaded area for what your notes say about it.",
        Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = C.Body),
    )
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Action("Read the topic") { nav.row(layer.book, layer.row) }
        if (layer.pyqCount > 0) Action("Practise its MCQs (${layer.pyqCount})", filled = true) { nav.quiz("map", 0, MapData.quizIndex(layerIx, 999)) }
    }
    if (onOutline != null) {
        Row(Modifier.padding(top = 8.dp)) { Action(if (layer.view == "D") "Label it – blank diagram practice" else "Map practice – name the places", filled = true) { onOutline(null) } }
        // or one kind of feature at a time, as in the atlas's by-feature maps
        val kinds = OutlineQuiz.kinds(layer)
        if (kinds.isNotEmpty()) {
            Text("Or practise one kind at a time:", Modifier.padding(top = 8.dp), style = TextStyle(fontSize = 13.sp, color = C.Muted))
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                kinds.forEach { (k, n) -> Action("${featureLabel(k)} ($n)") { onOutline(k) } }
            }
        }
    }
    if (onQuiz != null) Row(Modifier.padding(top = 8.dp)) { Action("Find it on the map – quiz", filled = true, onClick = onQuiz) }
}

@Composable
private fun ItemCard(layer: MapLayer, layerIx: Int, itemIx: Int, item: MapItem, data: MapData, nav: Nav) {
    val kind = when {
        item.symbol.isNotBlank() -> SYMBOL_NAMES[item.symbol] ?: item.symbol.replaceFirstChar { it.uppercase() }
        item.type == 'l' && item.color != null -> "Diagram"
        item.type == 'l' -> "River"
        item.type == 'r' -> "Concept"
        item.regionLabel && layer.view == "D" -> "Part"
        item.regionLabel -> "Region"
        else -> "Place"
    }
    Text(item.name, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = C.Ink))
    Text("$kind · ${layer.title}", style = TextStyle(fontSize = 12.sp, color = C.Muted))
    if (item.desc.isNotBlank()) Text(item.desc, Modifier.padding(top = 4.dp), style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Accent))
    if (item.type == 'r') {
        Text(
            if (item.regions.isEmpty()) "The notes name no " + (if (layer.scope == "AP") "district" else "state") + " for it."
            else "Shaded: " + item.regions.joinToString(", ") + (if (layer.scope == "AP") " (districts the notes name with it)" else " (states the notes name with it)"),
            Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = REGION, fontWeight = FontWeight.Medium),
        )
    }
    item.facts.forEach { f ->
        Row(Modifier.padding(top = 6.dp).clickable { nav.read(f.book, f.row, f.sec) }) {
            Text("•", Modifier.padding(end = 6.dp), style = TextStyle(fontSize = 14.sp, color = C.Accent))
            Text(f.text, style = TextStyle(fontSize = 14.sp, color = C.Body, lineHeight = 19.sp))
        }
    }
    if (item.pyqs.isNotEmpty()) Text(
        "${item.pyqs.size} of your MCQs name it" + item.pyqs.count { it.startsWith("y") }.let { if (it > 0) " ($it past-paper)" else "" },
        Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = C.Body),
    )
    if (item.facts.isEmpty() && item.pyqs.isEmpty() && item.symbol.isNotBlank()) Text("Your notes and PYQs do not name it yet: a map fact to know.", Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = C.Muted))
    else if (item.facts.isEmpty()) Text("Asked in PYQs; the notes have no line on it yet.", Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = C.Muted))
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item.page?.let { (b, r, s) -> Action("Open notes") { nav.read(b, r, s) } }
        if (item.pyqs.isNotEmpty()) Action("Practise its MCQs (${item.pyqs.size})", filled = true) { nav.quiz("map", 0, MapData.quizIndex(layerIx, itemIx)) }
    }
}

/** A state, AP district or country tapped on the map: the MCQs that name it. */
@Composable
private fun AreaCard(data: MapData, name: String, layer: MapLayer, nav: Nav) {
    val (kind, ix) = data.districts.indexOfFirst { it.name == name }.takeIf { it >= 0 && (layer.view == "AP" || layer.scope == "AP") }?.let { 'd' to it }
        ?: data.states.indexOfFirst { it.name == name }.takeIf { it >= 0 }?.let { 's' to it }
        ?: data.countries.indexOfFirst { it.name == name }.takeIf { it >= 0 }?.let { 'c' to it }
        ?: data.districts.indexOfFirst { it.name == name }.let { 'd' to it }
    val ids = data.atlas?.areaMcqs?.get(kind)?.get(name).orEmpty()
    Text(name, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = C.Ink))
    Text(when (kind) { 's' -> "State / union territory"; 'd' -> "District of Andhra Pradesh"; else -> "Country" }, style = TextStyle(fontSize = 12.sp, color = C.Muted))
    Text(
        if (ids.isEmpty()) "None of your MCQs names it." else "${ids.size}${if (ids.size >= 600) "+" else ""} of your MCQs name it" + ids.count { it.startsWith("y") }.let { if (it > 0) " ($it past-paper)" else "" },
        Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Body),
    )
    if (ids.isNotEmpty() && ix >= 0) Row(Modifier.padding(top = 10.dp)) {
        Action("Practise its MCQs (${ids.size})", filled = true) { nav.quiz("maparea", 0, com.appsc.prep.data.MapAreaQuiz.index(kind, ix)) }
    }
}

@Composable
private fun Action(text: String, filled: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(10.dp)).background(if (filled) C.AccentFill else C.AccentSoft).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (filled) Color.White else C.Accent),
    )
}

// ------------------------------------------------------------------ the map

/** The lon/lat box a view opens on. */
private fun viewBox(v: String) = when (v) {
    "AP" -> floatArrayOf(76.6f, 12.5f, 84.9f, 19.3f)
    "W" -> floatArrayOf(-180f, -58f, 180f, 80f)
    "D" -> floatArrayOf(0f, -120f, 100f, 0f) // a concept diagram, 100 x 120 units
    else -> floatArrayOf(68f, 6.5f, 97.5f, 37.2f)
}

/** Equirectangular projection fitted to the canvas: lon/lat -> base pixels (before pan and zoom). */
private class Proj(size: IntSize, box: FloatArray, flat: Boolean = false) {
    private val k = if (flat) 1f else cos(Math.toRadians(((box[1] + box[3]) / 2).toDouble())).toFloat()
    private val s = min(size.width / ((box[2] - box[0]) * k), size.height / (box[3] - box[1])) * 0.96f
    private val ox = (size.width - (box[2] - box[0]) * k * s) / 2
    private val oy = (size.height - (box[3] - box[1]) * s) / 2
    private val lon0 = box[0]
    private val lat1 = box[3]
    fun x(lon: Float) = ox + (lon - lon0) * k * s
    fun y(lat: Float) = oy + (lat1 - lat) * s
    fun len(v: Float) = v * s
    fun lon(x: Float) = lon0 + (x - ox) / (k * s)
    fun lat(y: Float) = lat1 - (y - oy) / s
    fun path(rings: List<FloatArray>, close: Boolean) = Path().apply {
        rings.forEach { r ->
            moveTo(x(r[0]), y(r[1]))
            var i = 2
            while (i < r.size) { lineTo(x(r[i]), y(r[i + 1])); i += 2 }
            if (close) close()
        }
    }
}

@Composable
private fun MapCanvas(
    data: MapData, layer: MapLayer, itemIx: Int, base: String, onItem: (Int) -> Unit, onArea: (String) -> Unit,
    quizMode: Boolean = false, focus: Int = 0, onPoint: (Float, Float) -> Unit = { _, _ -> },
    /** Outline practice: no names anywhere, every place and river shows its number instead. */
    outline: Boolean = false,
    /** Practice of one kind of feature: only these items are drawn and tappable; null = all. */
    only: Set<Int>? = null,
    /** Map practice: the asked item, which the map moves to and zooms in on (-1: none). */
    follow: Int = -1,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    // one kind practised alone is numbered 1, 2, 3 ... among itself
    val onlyOrder = remember(only) { only?.sorted()?.withIndex()?.associate { it.value to it.index + 1 } }
    fun numberOf(i: Int) = onlyOrder?.get(i) ?: (i + 1)
    var zoom by remember(layer.id) { mutableFloatStateOf(1f) }
    var pan by remember(layer.id) { mutableStateOf(Offset.Zero) }
    val diagram = layer.view == "D"
    val proj = remember(size, layer.view) { if (size == IntSize.Zero) null else Proj(size, viewBox(layer.view), flat = diagram) }
    val shapePaths = remember(proj, layer.id) {
        proj?.let { p -> layer.shapes.map { sh -> sh to if (sh.kind == 'p' || sh.kind == 'l') p.path(listOf(sh.pts), sh.kind == 'p') else null } }
    }
    val world = layer.view == "W"
    // the world map is wide: on a phone it opens a little zoomed in, on Africa and Asia (pinch out for the whole world)
    androidx.compose.runtime.LaunchedEffect(proj, layer.id) {
        val p = proj ?: return@LaunchedEffect
        if (world && zoom == 1f && size.height > size.width) {
            val z = 1.8f
            pan = Offset(size.width / 2f - p.x(40f) * z, size.height / 2f - p.y(15f) * z)
            zoom = z
        }
    }
    androidx.compose.runtime.LaunchedEffect(focus, proj) {
        val p = proj ?: return@LaunchedEffect
        val it = layer.items.getOrNull(itemIx) ?: return@LaunchedEffect
        if (focus == 0) return@LaunchedEffect
        val at = it.at ?: it.lines.firstOrNull()?.let { l -> l[l.size / 2 / 2 * 2] to l[l.size / 2 / 2 * 2 + 1] } ?: return@LaunchedEffect
        val z = if (layer.view == "W") 4f else 3f
        zoom = z
        pan = Offset(size.width / 2f - p.x(at.first) * z, size.height / 2f - p.y(at.second) * z)
    }
    // map practice: each question brings its place into view (the middle of a river's longest stretch)
    androidx.compose.runtime.LaunchedEffect(follow, proj) {
        val p = proj ?: return@LaunchedEffect
        val it = layer.items.getOrNull(follow) ?: return@LaunchedEffect
        val at = it.at ?: it.lines.maxByOrNull { l -> l.size }?.let { l -> val k = l.size / 4 * 2; l[k] to l[k + 1] } ?: return@LaunchedEffect
        val z = maxOf(zoom, when (layer.view) { "W" -> 3f; "AP" -> 1.8f; "D" -> 1f; else -> 2.2f })
        val target = Offset(size.width / 2f - p.x(at.first) * z, size.height / 2f - p.y(at.second) * z)
        val from = pan; val z0 = zoom
        // a short glide rather than a jump
        val steps = 12
        for (s in 1..steps) {
            val f = s / steps.toFloat()
            zoom = z0 + (z - z0) * f
            pan = Offset(from.x + (target.x - from.x) * f, from.y + (target.y - from.y) * f)
            kotlinx.coroutines.delay(16)
        }
    }
    val statePaths = remember(proj) { proj?.let { p -> data.states.map { it.name to p.path(it.rings, true) } } }
    val countryPaths = remember(proj) { proj?.let { p -> data.countries.map { p.path(it.rings, true) } } }
    val platePaths = remember(proj, layer.overlay) { if (layer.overlay == "plates") proj?.let { p -> p.path(data.plates, false) } else null }
    val districtPaths = remember(proj) { proj?.let { p -> data.districts.map { it.name to p.path(it.rings, true) } } }
    val riverPaths = remember(proj, layer.id) { proj?.let { p -> layer.items.mapIndexed { i, it -> if (it.type == 'l') i to p.path(it.lines, false) else null }.filterNotNull() } }
    val overlay = remember(proj, layer.overlay) { proj?.let { overlayPaths(it, layer.overlay) } }
    val reliefKey = when (layer.view) { "AP" -> "AP"; "W" -> "W"; else -> "IN" }
    val relief = remember(proj, reliefKey) {
        val v = data.atlas?.views?.get(reliefKey)
        if (proj == null || v == null) null else ReliefPaths(
            v.sea.map { it.e to proj.path(it.rings, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } },
            v.land.map { it.e to proj.path(it.rings, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } },
            proj.path(v.lakes, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd },
            proj.path(v.ice, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd },
            proj.path(v.rivers, false),
        )
    }
    val reliefUnder = remember(proj, reliefKey) {
        val v = data.atlas?.views?.get("IN")
        if (proj == null || v == null || reliefKey != "AP") null else ReliefPaths(
            v.sea.map { it.e to proj.path(it.rings, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } },
            v.land.map { it.e to proj.path(it.rings, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } },
            Path(), Path(), Path(),
        )
    }
    val countryNames = remember { data.countries.map { it.name } }
    val gridStep = when (layer.view) { "W" -> 30; "AP" -> 1; else -> 5 }
    val gridBox = when (layer.view) { "W" -> floatArrayOf(-180f, -60f, 180f, 90f); "AP" -> floatArrayOf(75f, 11f, 87f, 21f); else -> floatArrayOf(60f, 0f, 105f, 40f) }
    val graticule = remember(proj, layer.view) {
        proj?.let { p ->
            Path().apply {
                var lon = kotlin.math.ceil(gridBox[0] / gridStep).toInt() * gridStep
                while (lon <= gridBox[2]) { moveTo(p.x(lon.toFloat()), p.y(gridBox[1])); lineTo(p.x(lon.toFloat()), p.y(gridBox[3])); lon += gridStep }
                var lat = kotlin.math.ceil(gridBox[1] / gridStep).toInt() * gridStep
                while (lat <= gridBox[3]) { moveTo(p.x(gridBox[0]), p.y(lat.toFloat())); lineTo(p.x(gridBox[2]), p.y(lat.toFloat())); lat += gridStep }
            }
        }
    }
    // the key lines the topic does not already draw
    val keyLines = remember(proj, layer.view, layer.overlay) {
        proj?.let { p -> if (layer.overlay == "grid" || layer.overlay == "worldgrid" || layer.view == "D") emptyList() else overlayPaths(p, if (layer.view == "W") "worldgrid" else "grid") }
    }
    val political = base == "political"
    val physical = base == "physical" && relief != null
    val measurer = rememberTextMeasurer()
    val hand = remember { androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(com.appsc.prep.R.font.kalam), androidx.compose.ui.text.font.Font(com.appsc.prep.R.font.kalam_bold, FontWeight.Bold)) }
    val showDistricts = layer.scope == "AP" || layer.view == "AP"
    val selected = layer.items.getOrNull(itemIx)
    val shaded = selected?.takeIf { it.type == 'r' }?.regions?.toSet().orEmpty()

    fun toBase(p: Offset) = (p - pan) / zoom

    Canvas(
        Modifier.fillMaxSize().clipToBounds().background(if (diagram) Color(0xFFFFFDF8) else Color(0xFFDCEBF5)).onSizeChanged { size = it }
            .pointerInput(layer.id) {
                detectTransformGestures { centroid, dPan, dZoom, _ ->
                    val z = (zoom * dZoom).coerceIn(1f, 12f)
                    val f = z / zoom
                    pan = centroid - (centroid - pan) * f + dPan
                    zoom = z
                }
            }
            .pointerInput(layer.id, proj, itemIx, quizMode, outline) {
                detectTapGestures(
                    onDoubleTap = { c ->
                        val z = (zoom * 2f).coerceAtMost(12f); val f = z / zoom
                        pan = c - (c - pan) * f; zoom = z
                    },
                    onTap = { tap ->
                        val p = proj ?: return@detectTapGestures
                        // the quiz: the tap is the answer
                        if (quizMode) { val b = toBase(tap); onPoint(p.lon(b.x), p.lat(b.y)); return@detectTapGestures }
                        val b = toBase(tap)
                        val touch = 26.dp.toPx() / zoom
                        // 1. the nearest pin
                        layer.items.withIndex().filter { it.value.type == 'p' && it.value.at != null && (only == null || it.index in only) }
                            .minByOrNull { (_, it) -> hypot(p.x(it.at!!.first) - b.x, p.y(it.at.second) - b.y) }
                            ?.takeIf { (_, it) -> hypot(p.x(it.at!!.first) - b.x, p.y(it.at.second) - b.y) < touch }
                            ?.let { onItem(it.index); return@detectTapGestures }
                        // 2. a river
                        layer.items.withIndex().filter { it.value.type == 'l' && (only == null || it.index in only) }.minByOrNull { (_, it) -> lineDistance(p, it.lines, b) }
                            ?.takeIf { (_, it) -> lineDistance(p, it.lines, b) < touch * 0.6f }
                            ?.let { onItem(it.index); return@detectTapGestures }
                        if (diagram) return@detectTapGestures
                        // 3. a shaded concept containing the tapped state / district, else just the area's name
                        val hit = if (world) data.countries.firstOrNull { inside(p, it.rings, b) }?.name
                        else (if (showDistricts) data.districts else emptyList()).firstOrNull { inside(p, it.rings, b) }?.name
                            ?: data.states.firstOrNull { inside(p, it.rings, b) }?.name
                        if (hit != null) {
                            val concept = layer.items.indexOfFirst { it.type == 'r' && hit in it.regions }
                            if (concept >= 0 && layer.items.getOrNull(itemIx)?.regions?.contains(hit) != true) onItem(concept)
                            else onArea(hit)
                        }
                    },
                )
            },
    ) {
        val p = proj ?: return@Canvas
        val px = 1f / zoom
        withTransform({ translate(pan.x, pan.y); scale(zoom, zoom, Offset.Zero) }) {
            // a concept diagram: its own drawing, no map
            // a concept diagram in a hand-drawn style: wobbly double strokes and hatched fills, like a sketch on paper
            shapePaths?.forEachIndexed { si, (sh, _) ->
                val w = (sh.width * 2.2f).dp.toPx() * px
                val stroke = Stroke(width = w, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    pathEffect = if (sh.dashed) PathEffect.dashPathEffect(floatArrayOf(8f * px, 6f * px)) else null)
                val wob = 1.3.dp.toPx() * px
                val pts: FloatArray = when (sh.kind) {
                    'c' -> {
                        // a circle as a closed ring of points
                        val n = 40; val cx = p.x(sh.pts[0]); val cy = p.y(sh.pts[1]); val r = p.len(sh.r)
                        FloatArray(2 * (n + 1)) { k -> val a = (k / 2) * 2 * Math.PI / n; if (k % 2 == 0) cx + (r * kotlin.math.cos(a)).toFloat() else cy + (r * kotlin.math.sin(a)).toFloat() }
                    }
                    'p', 'l' -> FloatArray(sh.pts.size) { k -> if (k % 2 == 0) p.x(sh.pts[k]) else p.y(sh.pts[k]) } + (if (sh.kind == 'p' && sh.pts.size >= 2) floatArrayOf(p.x(sh.pts[0]), p.y(sh.pts[1])) else floatArrayOf())
                    else -> return@forEachIndexed
                }
                if (pts.size < 4) return@forEachIndexed
                val closed = sh.kind != 'l'
                sh.fill?.let { f -> if (closed) hatch(roughPath(pts, si * 7 + 1, 0f), Color(f), 5.dp.toPx() * px, w * 0.55f) }
                sh.stroke?.let { c ->
                    drawPath(roughPath(pts, si * 7 + 2, wob), Color(c), style = stroke)
                    drawPath(roughPath(pts, si * 7 + 5, wob), Color(c).copy(alpha = 0.55f), style = Stroke(width = w * 0.7f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
            }
            // the world's countries: the whole map in the world view, India's neighbours elsewhere
            // the physical map: the sea's depth under everything
            if (physical && !diagram) {
                reliefUnder?.sea?.forEach { (e, path) -> drawPath(path, if (e <= -2000) DEEP2 else DEEP1) }
                relief!!.sea.forEach { (e, path) -> drawPath(path, if (e <= -2000) DEEP2 else DEEP1) }
            }
            if (!diagram) countryPaths?.forEachIndexed { ci, path ->
                val fill = when {
                    physical -> LOWLAND
                    political && world -> PALETTE[(data.atlas?.colors?.get('c')?.get(countryNames[ci]) ?: 0) % PALETTE.size]
                    world -> LAND
                    else -> NEIGHBOUR
                }
                drawPath(path, fill)
                if (!physical) drawPath(path, BORDER, style = Stroke(width = (if (world) 0.8f else 1f).dp.toPx() * px))
            }
            platePaths?.let { drawPath(it, Color(0xFFC62828), style = Stroke(width = 1.6.dp.toPx() * px)) }
            if (!world && !diagram) statePaths?.forEach { (n, path) ->
                val fill = when {
                    layer.scope == "IN" && n in shaded -> REGION.copy(alpha = 0.55f)
                    physical -> LOWLAND
                    political && !showDistricts -> PALETTE[(data.atlas?.colors?.get('s')?.get(n) ?: 0) % PALETTE.size]
                    political -> if (n == "Andhra Pradesh") LAND else NEIGHBOUR
                    else -> LAND
                }
                drawPath(path, fill)
            }
            if (showDistricts && political && !diagram) districtPaths?.forEach { (n, path) ->
                if (!(layer.scope == "AP" && n in shaded)) drawPath(path, PALETTE[(data.atlas?.colors?.get('d')?.get(n) ?: 0) % PALETTE.size])
            }
            // the physical map: land by height, glaciers, lakes and rivers
            if (physical && !diagram) {
                reliefUnder?.land?.forEach { (e, path) -> drawPath(path, HEIGHT[e] ?: LOWLAND) }
                relief!!.land.forEach { (e, path) -> drawPath(path, HEIGHT[e] ?: LOWLAND) }
                drawPath(relief.ice, Color.White.copy(alpha = 0.9f))
            }
            if ((physical || political) && !diagram && relief != null) {
                drawPath(relief.lakes, LAKE)
                if (physical) drawPath(relief.rivers, RIVER.copy(alpha = 0.75f), style = Stroke(width = 0.9.dp.toPx() * px))
            }
            if (physical && !diagram) countryPaths?.forEach { path -> drawPath(path, Color(0x99665544), style = Stroke(width = 0.9.dp.toPx() * px)) }
            if (!world && !diagram) statePaths?.forEach { (_, path) ->
                drawPath(path, if (physical) Color(0x99665544) else BORDER, style = Stroke(width = (if (political) 1.4f else 1.2f).dp.toPx() * px))
            }
            if (showDistricts) districtPaths?.forEach { (n, path) ->
                if (layer.scope == "AP" && n in shaded) drawPath(path, REGION.copy(alpha = 0.6f))
                drawPath(path, if (political) BORDER else DISTRICT, style = Stroke(width = 0.8.dp.toPx() * px))
            }
            // the atlas maps: a faint latitude / longitude grid, and the key lines (Tropic of Cancer, 82°30′E; Equator ...)
            if ((political || physical) && !diagram) {
                graticule?.let { drawPath(it, Color(0x55506070), style = Stroke(width = 0.7.dp.toPx() * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * px, 4f * px)))) }
                keyLines?.forEach { o -> drawPath(o.path, o.color, style = Stroke(width = o.width.dp.toPx() * px, pathEffect = if (o.dashed) PathEffect.dashPathEffect(floatArrayOf(10f * px, 7f * px)) else null)) }
            }
            overlay?.forEach { o -> drawPath(o.path, o.color, style = Stroke(width = o.width.dp.toPx() * px, pathEffect = if (o.dashed) PathEffect.dashPathEffect(floatArrayOf(10f * px, 7f * px)) else null)) }
            riverPaths?.forEach { (i, path) ->
                val it = layer.items[i]
                val c = it.color?.let { Color(it) } ?: RIVER
                drawPath(path, c.copy(alpha = if (i == itemIx) 1f else 0.8f), style = Stroke(width = (if (i == itemIx) 3.4f else if (it.color != null) 2.4f else 1.8f).dp.toPx() * px))
            }
        }
        // pins and labels are drawn at screen size (they do not grow with the zoom)
        fun sx(lon: Float) = p.x(lon) * zoom + pan.x
        fun sy(lat: Float) = p.y(lat) * zoom + pan.y
        val labelAll = layer.items.count { it.type == 'p' } <= 16 || zoom >= 2.2f
        val placed = mutableListOf<androidx.compose.ui.geometry.Rect>()
        // the political map's names: states, AP districts or countries (under the places' own labels)
        val nameSet = when {
            !political || diagram -> null
            world -> 'c'
            showDistricts -> 'd'
            else -> 's'
        }
        // the selected item's label first, then by importance, then the area names
        val atlasItems = layer.items.withIndex().filter { it.value.symbol.isNotBlank() && it.value.at != null && (only == null || it.index in only) }
        val order = atlasItems.sortedWith(compareBy({ it.index != itemIx }, { it.value.rank }))
        // first every symbol (each keeps its own spot free of labels), then the labels, most important first
        val shown = order.filter { (i, it) ->
            if (quizMode) return@filter false
            val c = Offset(sx(it.at!!.first), sy(it.at.second))
            !(c.x < -40 || c.y < -40 || c.x > size.width + 40 || c.y > size.height + 40) && (outline || !(it.regionLabel && i != itemIx && zoom < minZoom(it.rank, world)))
        }
        shown.forEach { (i, it) ->
            val c = Offset(sx(it.at!!.first), sy(it.at.second))
            if (it.regionLabel) {
                if (outline) { drawCircle(Color.White, 5f.dp.toPx(), c); drawCircle(if (i == itemIx) REGION else Color(0xFF455A64), 3.4f.dp.toPx(), c) }
                else return@forEach
            } else symbol(it.symbol, c, i == itemIx)
            val r = 6.dp.toPx()
            placed += androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r)
        }
        shown.forEach { (i, it) ->
            val on = i == itemIx
            val c = Offset(sx(it.at!!.first), sy(it.at.second))
            if (outline) { placeLabel(measurer, "${numberOf(i)}", c, false, if (on) REGION else NUMBER, numberStyle(on), placed, force = on); return@forEach }
            if (!on && zoom < minZoom(it.rank, world)) return@forEach
            val (color, style) = labelStyle(it.symbol, it.rank, on)
            placeLabel(measurer, it.name, c, it.regionLabel, color, style, placed, force = on)
        }
        if ((political || physical) && !diagram) {
            // degree labels on the grid, along the top and left edges
            val gs = TextStyle(fontSize = 9.sp, color = Color(0xFF506070), fontWeight = FontWeight.Medium)
            var lon = kotlin.math.ceil(gridBox[0] / gridStep).toInt() * gridStep
            while (lon <= gridBox[2]) {
                val x = sx(lon.toFloat())
                if (x in 30f..(size.width - 30f)) placeLabel(measurer, "${kotlin.math.abs(lon)}°${if (lon < 0) "W" else if (lon > 0) "E" else ""}", Offset(x, 10.dp.toPx() + 44.dp.toPx()), true, gs.color, gs, placed, force = false)
                lon += gridStep
            }
            var lat = kotlin.math.ceil(gridBox[1] / gridStep).toInt() * gridStep
            while (lat <= gridBox[3]) {
                val y = sy(lat.toFloat())
                if (y in 60f..(size.height - 20f)) placeLabel(measurer, "${kotlin.math.abs(lat)}°${if (lat < 0) "S" else if (lat > 0) "N" else ""}", Offset(16.dp.toPx(), y), true, gs.color, gs, placed, force = false)
                lat += gridStep
            }
            keyLines?.forEach { o -> o.label?.let { (ll, text) -> placeLabel(measurer, text, Offset(sx(ll.first), sy(ll.second)), false, o.color, TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = o.color), placed, force = false) } }
        }
        // the neighbours' names round India / AP
        if (political && !world && !diagram) data.atlas?.labels?.get('c')?.forEach { (n, ll) ->
            if (n == "India") return@forEach
            val c = Offset(sx(ll.first), sy(ll.second))
            if (c.x < 0 || c.y < 0 || c.x > size.width || c.y > size.height) return@forEach
            placeLabel(measurer, n.uppercase(), c, true, Color(0xFF7A7468), TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7A7468), letterSpacing = 1.2.sp), placed, force = false)
        }
        nameSet?.let { k ->
            val labels = data.atlas?.labels?.get(k).orEmpty()
            labels.forEach { (n, ll) ->
                val c = Offset(sx(ll.first), sy(ll.second))
                if (c.x < 0 || c.y < 0 || c.x > size.width || c.y > size.height) return@forEach
                if (k == 'c' && zoom < 1.6f && n.length > 9) return@forEach
                placeLabel(measurer, if (k == 'c') n else n.uppercase(), c, true, AREA_NAME, TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = AREA_NAME, letterSpacing = if (k == 'c') 0.sp else 0.6.sp), placed, force = false)
            }
        }
        layer.items.forEachIndexed { i, it ->
            if (it.symbol.isNotBlank() || (quizMode && i != itemIx) || (only != null && i !in only)) return@forEachIndexed
            val at = it.at ?: return@forEachIndexed
            val c = Offset(sx(at.first), sy(at.second))
            if (c.x < -40 || c.y < -40 || c.x > size.width + 40 || c.y > size.height + 40) return@forEachIndexed
            val on = i == itemIx
            val name = if (outline) "${numberOf(i)}" else it.name
            if (it.regionLabel && diagram) {
                // a part of a diagram: a small dot and its name, handwritten
                drawCircle(Color.White, (if (on) 7f else 5f).dp.toPx(), c)
                drawCircle(if (on) REGION else MapInk, (if (on) 5f else 3.2f).dp.toPx(), c)
                handLabel(measurer, name, c + Offset(7.dp.toPx(), -11.dp.toPx()), on, if (on) REGION else if (outline) NUMBER else Color(0xFF1E1E1E), hand)
                return@forEachIndexed
            }
            if (it.regionLabel) {
                drawCircle(if (on) REGION else Color(0xFF6D28D9), (if (on) 8f else 6f).dp.toPx(), c, style = Stroke(width = 2.dp.toPx()))
                label(measurer, name, c + Offset(9.dp.toPx(), -8.dp.toPx()), on, if (outline && !on) NUMBER else Color(0xFF6D28D9))
                return@forEachIndexed
            }
            drawCircle(Color.White, (if (on) 9 else 6).dp.toPx(), c)
            drawCircle(if (on) REGION else PIN, (if (on) 7f else 4.5f).dp.toPx(), c)
            if (labelAll || on || outline) label(measurer, name, c + Offset(7.dp.toPx(), -8.dp.toPx()), on, if (outline && !on) NUMBER else MapInk)
        }
        // a diagram's arrowheads and captions, at screen size
        layer.shapes.forEach { sh ->
            if (sh.kind == 'l' && sh.arrow && sh.pts.size >= 4) {
                val n = sh.pts.size
                val a = Offset(sx(sh.pts[n - 4]), sy(sh.pts[n - 3])); val b = Offset(sx(sh.pts[n - 2]), sy(sh.pts[n - 1]))
                val u = (b - a) / (b - a).getDistance().coerceAtLeast(1f); val h = 9.dp.toPx()
                drawPath(Path().apply {
                    moveTo(b.x, b.y); lineTo(b.x - h * u.x + h * 0.55f * u.y, b.y - h * u.y - h * 0.55f * u.x)
                    lineTo(b.x - h * u.x - h * 0.55f * u.y, b.y - h * u.y + h * 0.55f * u.x); close()
                }, sh.stroke?.let { Color(it) } ?: MapMuted)
            }
            if (sh.kind == 't' && !(outline && layer.items.any { i -> i.name.length > 2 && sh.text.contains(i.name, ignoreCase = true) })) handLabel(measurer, sh.text, Offset(sx(sh.pts[0]), sy(sh.pts[1])), false, sh.stroke?.let { Color(it) } ?: MapMuted, hand)
        }
        // arrow heads on diagram lines (currents, winds), at screen size
        layer.items.forEachIndexed { i, it ->
            if (it.type == 'l' && it.arrow) it.lines.forEach { r ->
                if (r.size < 4) return@forEach
                val n = r.size
                val a = Offset(sx(r[n - 4]), sy(r[n - 3])); val b = Offset(sx(r[n - 2]), sy(r[n - 1]))
                val d = b - a; val len = d.getDistance().coerceAtLeast(1f); val u = d / len
                val h = (if (i == itemIx) 12 else 9).dp.toPx()
                val c = it.color?.let { Color(it) } ?: RIVER
                val head = Path().apply {
                    moveTo(b.x, b.y)
                    lineTo(b.x - h * u.x + h * 0.55f * u.y, b.y - h * u.y - h * 0.55f * u.x)
                    lineTo(b.x - h * u.x - h * 0.55f * u.y, b.y - h * u.y + h * 0.55f * u.x)
                    close()
                }
                drawPath(head, c)
            }
        }
        val labelLines = layer.items.count { it.type == 'l' } <= 16
        layer.items.forEachIndexed { i, it ->
            // an atlas river: its name on the visible middle of its line, fitted among the other labels
            if (it.type == 'l' && outline && it.lines.isNotEmpty() && (only == null || i in only)) {
                val r = it.lines.maxBy { l -> l.size }
                val vis = (0 until r.size / 2).map { k -> Offset(sx(r[2 * k]), sy(r[2 * k + 1])) }.filter { o -> o.x in 0f..size.width.toFloat() && o.y in 0f..size.height.toFloat() }
                val at = vis.getOrNull(vis.size / 2) ?: return@forEachIndexed
                placeLabel(measurer, "${numberOf(i)}", at, true, if (i == itemIx) REGION else NUMBER, numberStyle(i == itemIx), placed, force = i == itemIx)
                return@forEachIndexed
            }
            if (it.type == 'l' && it.symbol.isNotBlank() && it.lines.isNotEmpty()) {
                if (quizMode || (i != itemIx && zoom < minZoom(it.rank, world))) return@forEachIndexed
                val r = it.lines.maxBy { l -> l.size }
                val vis = (0 until r.size / 2).map { k -> Offset(sx(r[2 * k]), sy(r[2 * k + 1])) }.filter { o -> o.x in 0f..size.width.toFloat() && o.y in 0f..size.height.toFloat() }
                val at = vis.getOrNull(vis.size / 2) ?: return@forEachIndexed
                val (color, style) = labelStyle("river", it.rank, i == itemIx)
                placeLabel(measurer, it.name, at, false, color, style, placed, force = i == itemIx)
                return@forEachIndexed
            }
            if (it.type == 'l' && (i == itemIx || zoom >= 1.6f || labelLines) && it.lines.isNotEmpty()) {
                val r = it.lines.maxBy { l -> l.size }
                val m = (r.size / 4) * 2
                label(measurer, it.name, Offset(sx(r[m]), sy(r[m + 1])), i == itemIx, it.color?.let { c -> Color(c) } ?: RIVER)
            }
        }
        overlay?.forEach { o -> o.label?.let { (ll, text) -> label(measurer, text, Offset(sx(ll.first), sy(ll.second)), false, o.color) } }
    }
}

private val LAND = Color(0xFFF7F3EA)
private val NUMBER = Color(0xFFB3261E)

/** What is drawn on the map is always on a light, printed-atlas ground: dark ink there, in dark mode too. */
private val MapInk = Color(0xFF12203A)
private val MapBody = Color(0xFF3B4659)
private val MapMuted = Color(0xFF6B7488)
private val MapLine = Color(0xFFD5DAE3)

private fun numberStyle(on: Boolean) = TextStyle(fontSize = if (on) 15.sp else 12.sp, fontWeight = FontWeight.Bold, color = if (on) REGION else NUMBER)

/**
 * Outline practice (owner, 18 Dec 2026: the outline-map atlas "in the app for practice"): the map with no names, every
 * place and river numbered (its place in the layer, 1 up); the asked number is picked out and its name chosen from
 * four. Tapping any number asks that one.
 */
private data class OutlineQuiz(
    val target: Int, val options: List<Int>, val picked: Int? = null, val right: Int = 0, val asked: Int = 0,
    val done: Set<Int> = emptySet(), val prev: OutlineQuiz? = null,
    /** One kind of feature only (rivers, ranges, plateaus ...), as featureOf names it; null = everything. */
    val kind: String? = null,
) {
    companion object {
        /** What carries a number: places with a point and rivers / lines. */
        fun numbered(layer: MapLayer, kind: String? = null) = layer.items.indices.filter {
            (layer.items[it].at != null || (layer.items[it].type == 'l' && layer.items[it].lines.isNotEmpty())) && (kind == null || featureOf(layer.items[it]) == kind)
        }

        /** The kind of feature an item is: its atlas symbol, "river" for a line, else "place". */
        fun featureOf(i: MapItem) = if (i.type == 'l' && i.color == null) "river" else i.symbol.ifBlank { "place" }

        /** The kinds a layer can be practised by on their own (at least 4 of each), most first; empty if only one. */
        fun kinds(layer: MapLayer): List<Pair<String, Int>> {
            val k = numbered(layer).groupingBy { featureOf(layer.items[it]) }.eachCount().filter { it.value >= 4 }.toList().sortedByDescending { it.second }
            return if (k.size >= 2) k else emptyList()
        }

        fun ask(layer: MapLayer, target: Int, q: OutlineQuiz?, kind: String? = q?.kind): OutlineQuiz {
            val all = numbered(layer, kind)
            val t = layer.items[target]
            // the wrong options: the same kind of place first, never the same name
            val others = all.filter { it != target && layer.items[it].name != t.name }.shuffled()
                .sortedBy { if (layer.items[it].symbol == t.symbol) 0 else 1 }.distinctBy { layer.items[it].name }.take(3)
            return OutlineQuiz(target, (others + target).shuffled(), null, q?.right ?: 0, q?.asked ?: 0, q?.done.orEmpty(), q?.copy(prev = q.prev?.copy(prev = null)), kind)
        }

        fun next(layer: MapLayer, q: OutlineQuiz?, kind: String? = q?.kind): OutlineQuiz {
            val all = numbered(layer, kind)
            val done = (q?.done.orEmpty() + listOfNotNull(q?.target?.takeIf { q.picked != null })).let { if (it.size >= all.size) emptySet() else it }
            return ask(layer, (all - done).random(), q?.copy(done = done), kind)
        }
    }
}

@Composable
private fun OutlineCard(layer: MapLayer, q: OutlineQuiz, data: MapData, onPick: (Int) -> Unit, onNext: () -> Unit, onPrev: () -> Unit, onStop: () -> Unit) {
    val t = layer.items[q.target]
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (layer.view == "D") "LABEL THE DIAGRAM" else "MAP PRACTICE" + (q.kind?.let { " · " + featureLabel(it).uppercase() } ?: ""), Modifier.weight(1f), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
        Text("Score ${q.right} / ${q.asked} · ${q.done.size} of ${OutlineQuiz.numbered(layer, q.kind).size} done", style = TextStyle(fontSize = 13.sp, color = C.Muted))
    }
    Text(remember(layer.id, q.target) { outlineQuestion(layer, t, data) }, Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = C.Ink))
    Text("It is marked in orange (number ${if (q.kind != null) OutlineQuiz.numbered(layer, q.kind).indexOf(q.target) + 1 else q.target + 1}) · tap any number to try that one", style = TextStyle(fontSize = 13.sp, color = C.Muted))
    q.options.forEach { k ->
        val o = layer.items[k]
        val done = q.picked != null
        val bg = when {
            done && k == q.target -> C.Green.copy(alpha = 0.16f)
            done && k == q.picked -> C.High.copy(alpha = 0.14f)
            else -> C.Chip
        }
        Text(
            o.name,
            Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(bg)
                .clickable(enabled = !done) { onPick(k) }.padding(horizontal = 12.dp, vertical = 10.dp),
            style = TextStyle(fontSize = 15.sp, fontWeight = if (done && k == q.target) FontWeight.Bold else FontWeight.Medium, color = C.Ink),
        )
    }
    if (q.picked != null) {
        val ok = q.picked == q.target
        Text(if (ok) "✓ Right – ${t.name}" else "✗ It is ${t.name}", Modifier.padding(top = 8.dp), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (ok) C.Green else C.High))
        if (t.desc.isNotBlank()) Text(t.desc, Modifier.padding(top = 2.dp), style = TextStyle(fontSize = 13.sp, color = C.Body))
    }
    QuizButtons(answered = q.picked != null, onPrev = if (q.prev != null) onPrev else null, onNext = onNext)
    Row(Modifier.padding(top = 6.dp)) { Action("Show the names", onClick = onStop) }
}

/** A kind of feature as a practice button says it. */
private fun featureLabel(k: String) = mapOf(
    "river" to "Rivers", "range" to "Mountain ranges", "plateau" to "Plateaus", "pass" to "Passes", "peak" to "Peaks",
    "lake" to "Lakes", "glacier" to "Glaciers", "island" to "Islands", "desert" to "Deserts", "plain" to "Plains",
    "sea" to "Seas and gulfs", "capital" to "Capitals", "hq" to "District headquarters", "city" to "Cities",
    "site" to "Historical sites", "park" to "Parks and sanctuaries", "port" to "Ports", "place" to "Places",
)[k] ?: k.replaceFirstChar { it.uppercase() }

/** The Previous / Skip / Next row of the map practice, as in the MCQs: Next once answered, Skip before. */
@Composable
private fun QuizButtons(answered: Boolean, onPrev: (() -> Unit)?, onNext: () -> Unit) {
    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.OutlinedButton(
            onClick = { onPrev?.invoke() }, enabled = onPrev != null, modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
        ) { Text("Previous", color = if (onPrev != null) C.Ink else C.Faint, maxLines = 1, style = TextStyle(fontSize = 14.sp)) }
        if (!answered) androidx.compose.material3.OutlinedButton(
            onClick = onNext, modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
        ) { Text("Skip", color = C.Muted, maxLines = 1, style = TextStyle(fontSize = 14.sp)) }
        androidx.compose.material3.Button(
            onClick = onNext, enabled = answered, modifier = Modifier.weight(1.4f).height(44.dp), shape = RoundedCornerShape(12.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = C.AccentFill, contentColor = Color.White,
                disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f),
            ),
        ) { Text("Next", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)) }
    }
}

/**
 * The outline question, asked by what the place is ("What is the capital of Himachal Pradesh?"), from its line in
 * the atlas; a line that would give the name away, or says nothing about the place, gives the plain kind of place.
 */
private fun outlineQuestion(layer: MapLayer, t: MapItem, data: MapData): String {
    val d = t.desc.trim()
    // where it lies: the country on a world map, the district on an AP map, else the State
    val where = t.at?.let { (lon, lat) ->
        when (layer.view) {
            "W" -> data.countries.firstOrNull { insideLonLat(it.rings, lon, lat) }?.name
            "AP" -> data.districts.firstOrNull { insideLonLat(it.rings, lon, lat) }?.name?.let { "$it district" }
            "D" -> null
            else -> data.states.firstOrNull { insideLonLat(it.rings, lon, lat) }?.name
        }
    }
    Regex("^Capital of (.+)$", RegexOption.IGNORE_CASE).find(d)?.let { return "What is the capital of ${it.groupValues[1]}?" }
    Regex("^Headquarters of (.+)$", RegexOption.IGNORE_CASE).find(d)?.let { return "Which town is the headquarters of ${it.groupValues[1]}?" }
    val kind = mapOf(
        "capital" to "capital", "hq" to "district headquarters", "city" to "city", "peak" to "peak", "pass" to "pass",
        "lake" to "lake", "glacier" to "glacier", "island" to "island", "river" to "river", "range" to "mountain range",
        "plateau" to "plateau", "desert" to "desert", "plain" to "plain", "sea" to "sea or gulf", "site" to "historical site",
        "park" to "national park or sanctuary", "port" to "port",
    )[t.symbol] ?: if (t.type == 'l') "river" else if (layer.view == "D") "part" else "place"
    // a height or length from the atlas line ("Pass · 3,549 m" -> "3,549 m high")
    val size = Regex("([0-9][0-9,.]*\\s*(?:m|km))\\b").find(d)?.groupValues?.get(1)
    val sized = when {
        size == null -> ""
        size.endsWith("km") -> ", $size long,"
        else -> ", $size high,"
    }
    val inWhere = if (where != null && where !in t.name) " in $where" else ""
    return if (layer.view == "D") "Which $kind of the diagram is marked?" else "Which $kind$inWhere$sized is marked on the map?"
}

/** Whether a lon/lat point lies in an area (even-odd over its lon/lat rings). */
private fun insideLonLat(rings: List<FloatArray>, lon: Float, lat: Float): Boolean {
    var c = false
    rings.forEach { r ->
        var j = r.size - 2
        var i = 0
        while (i < r.size) {
            val xi = r[i]; val yi = r[i + 1]; val xj = r[j]; val yj = r[j + 1]
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) c = !c
            j = i
            i += 2
        }
    }
    return c
}

/** "Find it on the map": the place asked ([target], an item index), the answer's distance in km once tapped. */
private data class MapQuiz(val target: Int, val result: Float? = null, val right: Int = 0, val asked: Int = 0, val tapped: Pair<Float, Float>? = null, val done: Set<Int> = emptySet(), val prev: MapQuiz? = null) {
    companion object {
        /** The places a quiz can ask: anything with a point on the map (not the seas, which are too large to tap). */
        fun places(layer: MapLayer) = layer.items.indices.filter { layer.items[it].at != null && layer.items[it].symbol != "sea" }

        fun next(layer: MapLayer, q: MapQuiz?): MapQuiz {
            val all = places(layer)
            val done = (q?.done.orEmpty() + listOfNotNull(q?.target)).let { if (it.size >= all.size) emptySet() else it }
            val pick = (all - done).random()
            return MapQuiz(pick, null, q?.right ?: 0, q?.asked ?: 0, null, done, q?.copy(prev = q.prev?.copy(prev = null)))
        }
    }
}

/** How near a tap must be to count: closer on the AP map, wider on the world's; a region's label more loosely. */
private fun quizRadius(view: String, region: Boolean) = (when (view) { "W" -> 600f; "AP" -> 35f; else -> 120f }) * (if (region) 2.5f else 1f)

private fun distanceKm(lon1: Float, lat1: Float, lon2: Float, lat2: Float): Float {
    val r = 6371.0
    val dLat = Math.toRadians((lat2 - lat1).toDouble()); val dLon = Math.toRadians((lon2 - lon1).toDouble())
    val a = kotlin.math.sin(dLat / 2).let { it * it } + kotlin.math.cos(Math.toRadians(lat1.toDouble())) * kotlin.math.cos(Math.toRadians(lat2.toDouble())) * kotlin.math.sin(dLon / 2).let { it * it }
    return (2 * r * kotlin.math.asin(kotlin.math.sqrt(a))).toFloat()
}

@Composable
private fun QuizCard(layer: MapLayer, q: MapQuiz, onNext: () -> Unit, onPrev: () -> Unit, onStop: () -> Unit) {
    val t = layer.items[q.target]
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("FIND IT ON THE MAP", Modifier.weight(1f), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
        Text("Score ${q.right} / ${q.asked}", style = TextStyle(fontSize = 13.sp, color = C.Muted))
    }
    Text("Where is ${t.name}?", Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = C.Ink))
    Text((SYMBOL_NAMES[t.symbol] ?: "Place") + " · tap its place on the map", style = TextStyle(fontSize = 13.sp, color = C.Muted))
    q.result?.let { km ->
        val ok = km <= quizRadius(layer.view, t.regionLabel)
        Text(
            if (ok) "✓ Right – ${km.toInt()} km from the spot" else "✗ ${km.toInt()} km off – it is shown on the map now",
            Modifier.padding(top = 8.dp), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (ok) C.Green else C.High),
        )
        if (t.desc.isNotBlank()) Text(t.desc, Modifier.padding(top = 2.dp), style = TextStyle(fontSize = 13.sp, color = C.Body))
    }
    QuizButtons(answered = q.result != null, onPrev = if (q.prev != null) onPrev else null, onNext = onNext)
    Row(Modifier.padding(top = 6.dp)) { Action("Stop the quiz", onClick = onStop) }
}

/** Finds a place by name in every map (atlas first), and opens it. */
@Composable
private fun PlaceSearch(data: MapData, onDismiss: () -> Unit, onPick: (Int, Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    val hits = remember(text) {
        if (text.trim().length < 2) emptyList() else {
            val t = text.trim().lowercase()
            data.layers.withIndex().flatMap { (li, l) -> l.items.withIndex().filter { it.value.name.lowercase().contains(t) }.map { Triple(li, it.index, it.value) } }
                .sortedWith(compareBy({ !it.third.name.lowercase().startsWith(t) }, { !data.layers[it.first].id.startsWith("atlas_") }, { it.third.rank }))
                .distinctBy { it.third.name to data.layers[it.first].group }.take(40)
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).clip(RoundedCornerShape(16.dp)).background(C.Card).padding(16.dp)) {
            Text("Find a place", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = C.Ink))
            androidx.compose.material3.OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text("A state, capital, river, pass, peak ...") },
            )
            Column(Modifier.padding(top = 8.dp).verticalScroll(rememberScrollState())) {
                hits.forEach { (li, ii, it) ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(li, ii) }.padding(vertical = 8.dp)) {
                        Text(it.name, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                        Text(listOfNotNull(it.desc.takeIf { d -> d.isNotBlank() }, data.layers[li].title).joinToString(" · "), style = TextStyle(fontSize = 12.sp, color = C.Muted))
                    }
                }
                if (text.trim().length >= 2 && hits.isEmpty()) Text("Not on the maps.", style = TextStyle(fontSize = 13.sp, color = C.Muted))
            }
        }
    }
}

/** A line through the points with a little hand-drawn wobble: each segment bent at its middle by a fixed jitter. */
private fun roughPath(pts: FloatArray, seed: Int, wob: Float): Path = Path().apply {
    var rnd = seed * 1103515245 + 12345
    fun jitter(): Float { rnd = rnd * 1103515245 + 12345; return ((rnd ushr 8) and 0xFFFF) / 65535f * 2f - 1f }
    moveTo(pts[0] + jitter() * wob * 0.5f, pts[1] + jitter() * wob * 0.5f)
    var i = 2
    while (i + 1 < pts.size) {
        val x0 = pts[i - 2]; val y0 = pts[i - 1]; val x1 = pts[i]; val y1 = pts[i + 1]
        val len = hypot(x1 - x0, y1 - y0)
        if (wob > 0f && len > 6f * wob) {
            val nx = -(y1 - y0) / len; val ny = (x1 - x0) / len
            val b = jitter() * wob * min(2.2f, len / (25f * wob))
            quadraticTo((x0 + x1) / 2 + nx * b, (y0 + y1) / 2 + ny * b, x1 + jitter() * wob * 0.4f, y1 + jitter() * wob * 0.4f)
        } else lineTo(x1, y1)
        i += 2
    }
}

/** A hatched fill (sloping parallel strokes over a light wash), the sketch style of Excalidraw. */
private fun DrawScope.hatch(path: Path, color: Color, gap: Float, w: Float) {
    drawPath(path, color.copy(alpha = color.alpha * 0.28f))
    val b = path.getBounds()
    clipPath(path) {
        var x = b.left - b.height
        while (x < b.right) {
            drawLine(color.copy(alpha = color.alpha * 0.75f), Offset(x, b.bottom), Offset(x + b.height * 0.9f, b.top), strokeWidth = w)
            x += gap
        }
    }
}

/** A diagram's caption in handwriting, on a faint paper patch. */
private fun DrawScope.handLabel(m: androidx.compose.ui.text.TextMeasurer, text: String, at: Offset, strong: Boolean, color: Color, family: androidx.compose.ui.text.font.FontFamily) {
    val r = m.measure(text, TextStyle(fontFamily = family, fontSize = if (strong) 15.sp else 13.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal, color = color))
    val p = if (at.x + r.size.width > size.width - 4f) Offset(at.x - r.size.width - 14.dp.toPx(), at.y) else at
    drawRect(Color(0xFFFFFDF8).copy(alpha = 0.8f), p - Offset(2f, 0f), Size(r.size.width + 4f, r.size.height.toFloat()))
    drawText(r, topLeft = p)
}
private val LOWLAND = Color(0xFFA9CF8E)
private val DEEP1 = Color(0xFFA8CCE8)
private val DEEP2 = Color(0xFF86B3DC)
private val LAKE = Color(0xFF7DB8E3)
private val AREA_NAME = Color(0xFF5B5346)
/** Land height colours, from the 200 m band up (a school atlas's: green lowlands to brown mountains and snow). */
private val HEIGHT = mapOf(
    200 to Color(0xFFD3E29C), 500 to Color(0xFFF1E2A4), 1000 to Color(0xFFE8C07F), 2000 to Color(0xFFCD955E),
    3000 to Color(0xFFA6683F), 4500 to Color(0xFFEDE9E4),
)
/** The political map's fills: soft colours, neighbours never the same. */
private val PALETTE = listOf(
    Color(0xFFF6D7A7), Color(0xFFC9E4C5), Color(0xFFF7C6C7), Color(0xFFC7D8F0), Color(0xFFE8D4F2), Color(0xFFFCE9A9), Color(0xFFCDEBE4), Color(0xFFF2D0B4),
)
private val SYMBOL_NAMES = mapOf(
    "capital" to "Capital", "hq" to "District headquarters", "city" to "City", "peak" to "Peak", "pass" to "Pass", "lake" to "Lake",
    "glacier" to "Glacier", "island" to "Island", "river" to "River", "range" to "Range / hills", "plateau" to "Plateau",
    "desert" to "Desert", "plain" to "Plain / lowland", "sea" to "Sea / gulf / strait",
    "site" to "Historical site", "park" to "National park / sanctuary / reserve", "port" to "Port",
)

private class ReliefPaths(val sea: List<Pair<Int, Path>>, val land: List<Pair<Int, Path>>, val lakes: Path, val ice: Path, val rivers: Path)

/** From which zoom an item's label shows: the most important at once, the rest as you zoom in. */
private fun minZoom(rank: Int, world: Boolean) = if (world) when (rank) { 1, 2 -> 1f; 3 -> 1.9f; 4 -> 3f; else -> 4.5f }
else when (rank) { 1, 2 -> 1f; 3 -> 1.5f; 4 -> 2.2f; else -> 3f }

private fun labelStyle(symbol: String, rank: Int, on: Boolean): Pair<Color, TextStyle> {
    val c = when (symbol) {
        "range" -> Color(0xFF7A4A1E); "plateau" -> Color(0xFF9A5B12); "desert" -> Color(0xFFA0651A); "plain" -> Color(0xFF2E6B2E)
        "sea" -> Color(0xFF1F5C99); "river", "lake", "glacier" -> Color(0xFF1F6FB0); "peak" -> Color(0xFF6D3B1F); "pass" -> Color(0xFF6B2D8C)
        "capital" -> Color(0xFFB3261E); "site" -> Color(0xFF8D3B2A); "park" -> Color(0xFF2E6B2E); "port" -> Color(0xFF1565C0); else -> MapInk
    }
    val italic = symbol in setOf("range", "plateau", "desert", "plain", "sea", "river", "lake", "glacier")
    val size = when { on -> 13.sp; rank <= 1 -> 12.sp; rank == 2 -> 11.sp; else -> 10.sp }
    return (if (on) REGION else c) to TextStyle(
        fontSize = size, color = if (on) REGION else c, fontWeight = if (on || rank <= 2) FontWeight.Bold else FontWeight.Medium,
        fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
        letterSpacing = if (symbol in setOf("range", "sea") && rank <= 2) 0.8.sp else 0.sp,
    )
}

/** An atlas symbol at screen size: a star for a capital, a triangle for a peak, a diamond for a pass ... */
private fun DrawScope.symbol(kind: String, c: Offset, on: Boolean) {
    val s = (if (on) 1.45f else 1f) * 1.dp.toPx()
    fun poly(vararg pts: Float, fill: Color) {
        val p = Path().apply { moveTo(c.x + pts[0] * s, c.y + pts[1] * s); var i = 2; while (i < pts.size) { lineTo(c.x + pts[i] * s, c.y + pts[i + 1] * s); i += 2 }; close() }
        drawPath(p, Color.White, style = Stroke(width = 3f * s)); drawPath(p, fill)
    }
    when (kind) {
        "capital" -> {
            val star = FloatArray(20)
            for (k in 0 until 10) { val r = if (k % 2 == 0) 7f else 3f; val a = Math.toRadians(-90.0 + k * 36.0); star[2 * k] = (r * kotlin.math.cos(a)).toFloat(); star[2 * k + 1] = (r * kotlin.math.sin(a)).toFloat() }
            poly(*star, fill = if (on) REGION else Color(0xFFC62828))
        }
        "hq" -> poly(-4f, -4f, 4f, -4f, 4f, 4f, -4f, 4f, fill = if (on) REGION else Color(0xFF37474F))
        "city" -> { drawCircle(Color.White, 5f * s, c); drawCircle(if (on) REGION else Color(0xFF455A64), 3.4f * s, c) }
        "peak" -> poly(0f, -6f, 5.5f, 4f, -5.5f, 4f, fill = if (on) REGION else Color(0xFF6D3B1F))
        "pass" -> poly(0f, -5f, 4f, 0f, 0f, 5f, -4f, 0f, fill = if (on) REGION else Color(0xFF6B2D8C))
        "lake", "river" -> { drawCircle(Color.White, 5.5f * s, c); drawCircle(if (on) REGION else Color(0xFF1F6FB0), 3.8f * s, c) }
        "glacier" -> { drawCircle(Color(0xFF1F6FB0), 5.5f * s, c); drawCircle(Color.White, 3.8f * s, c) }
        "island" -> { drawCircle(Color.White, 5.5f * s, c); drawCircle(if (on) REGION else Color(0xFF2E7D32), 3.8f * s, c) }
        // a historical site: a small fort (battlements), a park: a tree, a port: an anchor-blue square
        "site" -> poly(-5f, 4f, -5f, -4f, -3f, -4f, -3f, -2f, -1f, -2f, -1f, -4f, 1f, -4f, 1f, -2f, 3f, -2f, 3f, -4f, 5f, -4f, 5f, 4f, fill = if (on) REGION else Color(0xFF8D3B2A))
        "park" -> { poly(0f, -6f, 5f, 2f, -5f, 2f, fill = if (on) REGION else Color(0xFF2E7D32)); drawRect(Color(0xFF5D4037), c + Offset(-1f * s, 2f * s), Size(2f * s, 3f * s)) }
        "port" -> poly(-4f, -4f, 4f, -4f, 4f, 4f, -4f, 4f, fill = if (on) REGION else Color(0xFF1565C0))
        else -> if (on) drawCircle(REGION, 5f * s, c, style = Stroke(width = 2f * s))
    }
}

/** A label beside its point (or centred on it for a region), skipped if it would cover one already drawn. */
private fun DrawScope.placeLabel(
    m: androidx.compose.ui.text.TextMeasurer, text: String, at: Offset, centred: Boolean, color: Color, style: TextStyle,
    placed: MutableList<androidx.compose.ui.geometry.Rect>, force: Boolean,
) {
    val r = m.measure(text, style.copy(color = color))
    val w = r.size.width.toFloat(); val h = r.size.height.toFloat()
    val candidates = if (centred) listOf(Offset(at.x - w / 2, at.y - h / 2))
    else listOf(Offset(at.x + 8.dp.toPx(), at.y - h / 2), Offset(at.x - w - 8.dp.toPx(), at.y - h / 2), Offset(at.x - w / 2, at.y - h - 6.dp.toPx()), Offset(at.x - w / 2, at.y + 6.dp.toPx()))
    val pick = candidates.firstOrNull { p ->
        val rect = androidx.compose.ui.geometry.Rect(p, Size(w, h))
        p.x >= 0 && p.y >= 0 && p.x + w <= size.width && p.y + h <= size.height && placed.none { it.overlaps(rect) }
    } ?: if (force) candidates.first() else return
    placed += androidx.compose.ui.geometry.Rect(pick - Offset(2f, 1f), Size(w + 4f, h + 2f))
    // a soft white halo so names read over any colour
    drawText(m.measure(text, style.copy(color = Color.White.copy(alpha = 0.9f))), topLeft = pick + Offset(0.8f, 0.8f))
    drawText(m.measure(text, style.copy(color = Color.White.copy(alpha = 0.9f))), topLeft = pick - Offset(0.8f, 0.8f))
    drawText(r, topLeft = pick)
}

/** The physical map's key: land height and sea depth colours. */
@Composable
private fun ReliefKey(modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.92f)).border(1.dp, MapLine, RoundedCornerShape(8.dp)).padding(6.dp),
    ) {
        Text("Height (m)", style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MapBody))
        Row(verticalAlignment = Alignment.CenterVertically) {
            (listOf(0 to LOWLAND) + HEIGHT.entries.map { it.key to it.value }).forEach { (e, c) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(width = 22.dp, height = 9.dp).background(c).border(0.5.dp, Color(0x22000000)))
                    Text(if (e >= 1000) "${e / 1000}k" else "$e", style = TextStyle(fontSize = 8.sp, color = MapMuted))
                }
            }
        }
        Text("Sea depth", Modifier.padding(top = 2.dp), style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MapBody))
        Row {
            listOf("0–200" to Color(0xFFDCEBF5), "200–2k" to DEEP1, "2k+" to DEEP2).forEach { (t, c) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(width = 30.dp, height = 9.dp).background(c).border(0.5.dp, Color(0x22000000)))
                    Text(t, style = TextStyle(fontSize = 8.sp, color = MapMuted))
                }
            }
        }
    }
}
private val NEIGHBOUR = Color(0xFFEDE8DD)
private val BORDER = Color(0xFFB9B1A3)
private val DISTRICT = Color(0xFFCBBFAE)

private fun DrawScope.label(m: androidx.compose.ui.text.TextMeasurer, text: String, at: Offset, strong: Boolean, color: Color = MapInk) {
    val r = m.measure(text, TextStyle(fontSize = if (strong) 13.sp else 11.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium, color = color))
    // a label that would run off the right edge goes to the left of its point
    val p = if (at.x + r.size.width > size.width - 4f) Offset(at.x - r.size.width - 14.dp.toPx(), at.y) else at
    drawRect(Color.White.copy(alpha = 0.78f), p - Offset(2f, 1f), Size(r.size.width + 4f, r.size.height + 2f))
    drawText(r, topLeft = p)
}

private class Overlay(val path: Path, val color: Color, val width: Float, val dashed: Boolean, val label: Pair<Pair<Float, Float>, String>?)

/** Schematic overlays: the Tropic of Cancer and the standard meridian; the monsoon's branches as arrows. */
private fun overlayPaths(p: Proj, kind: String): List<Overlay> {
    fun line(vararg ll: Float) = Path().apply {
        moveTo(p.x(ll[0]), p.y(ll[1]))
        var i = 2
        while (i < ll.size) { lineTo(p.x(ll[i]), p.y(ll[i + 1])); i += 2 }
    }
    fun arrow(c: Color, text: String, vararg ll: Float): Overlay {
        val path = line(*ll)
        val n = ll.size
        // the head: two short strokes back from the last point
        val x1 = p.x(ll[n - 2]); val y1 = p.y(ll[n - 1]); val x0 = p.x(ll[n - 4]); val y0 = p.y(ll[n - 3])
        val len = hypot(x1 - x0, y1 - y0).coerceAtLeast(1f)
        val ux = (x1 - x0) / len; val uy = (y1 - y0) / len
        val h = 14f
        path.moveTo(x1, y1); path.lineTo(x1 - h * ux + h * 0.55f * uy, y1 - h * uy - h * 0.55f * ux)
        path.moveTo(x1, y1); path.lineTo(x1 - h * ux - h * 0.55f * uy, y1 - h * uy + h * 0.55f * ux)
        return Overlay(path, c, 2.6f, false, (ll[0] to ll[1]) to text)
    }
    return when (kind) {
        "grid" -> listOf(
            Overlay(line(67f, 23.44f, 98f, 23.44f), Color(0xFFC62828), 1.6f, true, (68.4f to 24.1f) to "Tropic of Cancer 23°30′N"),
            Overlay(line(82.5f, 6f, 82.5f, 37f), Color(0xFF6D28D9), 1.6f, true, (82.8f to 9.2f) to "Standard meridian 82°30′E"),
        )
        "worldgrid" -> {
            val lat = Color(0xFFC62828); val lon = Color(0xFF6D28D9)
            listOf(
                Overlay(line(-180f, 0f, 180f, 0f), lat, 1.8f, false, (-178f to 3.5f) to "Equator 0°"),
                Overlay(line(-180f, 23.44f, 180f, 23.44f), lat, 1.3f, true, (-178f to 27f) to "Tropic of Cancer 23°30′N"),
                Overlay(line(-180f, -23.44f, 180f, -23.44f), lat, 1.3f, true, (-178f to -20f) to "Tropic of Capricorn 23°30′S"),
                Overlay(line(-180f, 66.56f, 180f, 66.56f), lat, 1.3f, true, (-178f to 70f) to "Arctic Circle 66°30′N"),
                Overlay(line(-180f, -66.56f, 180f, -66.56f), lat, 1.3f, true, null),
                Overlay(line(0f, -58f, 0f, 80f), lon, 1.6f, false, (1.5f to -40f) to "Prime Meridian 0°"),
                Overlay(line(179.6f, -58f, 179.6f, 80f), lon, 1.6f, true, (150f to -50f) to "180° (Date Line)"),
            )
        }
        "monsoon" -> {
            val sw = Color(0xFF0E7490); val ne = Color(0xFFB45309)
            listOf(
                arrow(sw, "Arabian Sea branch (SW monsoon)", 62f, 9f, 68f, 12.5f, 72.5f, 16.5f, 75.5f, 20.5f),
                arrow(sw, "", 64f, 15f, 69f, 19f, 73f, 23.5f),
                arrow(sw, "Bay of Bengal branch", 84f, 8.5f, 88f, 14f, 90.5f, 21f, 89.5f, 25.2f),
                arrow(sw, "", 89f, 25.8f, 85f, 26.6f, 80.5f, 28.2f, 76.5f, 30.3f),
                arrow(ne, "NE / retreating monsoon (Oct–Dec)", 91.5f, 23.5f, 87f, 18.5f, 82.5f, 14f, 79.8f, 10.6f),
            )
        }
        else -> emptyList()
    }
}

private fun lineDistance(p: Proj, lines: List<FloatArray>, b: Offset): Float {
    var best = Float.MAX_VALUE
    lines.forEach { r ->
        var i = 2
        while (i < r.size) {
            best = min(best, segDist(b, Offset(p.x(r[i - 2]), p.y(r[i - 1])), Offset(p.x(r[i]), p.y(r[i + 1]))))
            i += 2
        }
    }
    return best
}

private fun segDist(q: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val t = (((q - a).x * ab.x + (q - a).y * ab.y) / max(ab.x * ab.x + ab.y * ab.y, 1e-6f)).coerceIn(0f, 1f)
    return (q - (a + ab * t)).getDistance()
}

/** Whether base point b lies in the area (even-odd over its rings). */
private fun inside(p: Proj, rings: List<FloatArray>, b: Offset): Boolean {
    var inside = false
    rings.forEach { r ->
        var j = r.size - 2
        var i = 0
        while (i < r.size) {
            val xi = p.x(r[i]); val yi = p.y(r[i + 1]); val xj = p.x(r[j]); val yj = p.y(r[j + 1])
            if ((yi > b.y) != (yj > b.y) && b.x < (xj - xi) * (b.y - yi) / (yj - yi) + xi) inside = !inside
            j = i
            i += 2
        }
    }
    return inside
}

/** The map under a map-based question: the physical base map of its area with the paper's numbered marks. */
@Composable
fun QuestionMapView(data: MapData, m: com.appsc.prep.data.QuestionMap, modifier: Modifier = Modifier) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val proj = remember(size) { if (size == IntSize.Zero) null else Proj(size, m.box) }
    val v = data.atlas?.views?.get("IN")
    val relief = remember(proj) {
        if (proj == null || v == null) null else ReliefPaths(
            v.sea.map { it.e to proj.path(it.rings, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } },
            v.land.map { it.e to proj.path(it.rings, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd } },
            proj.path(v.lakes, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd },
            proj.path(v.ice, true).apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd },
            proj.path(v.rivers, false),
        )
    }
    val states = remember(proj) { proj?.let { p -> data.states.map { p.path(it.rings, true) } } }
    val countries = remember(proj) { proj?.let { p -> data.countries.map { p.path(it.rings, true) } } }
    val measurer = rememberTextMeasurer()
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFDCEBF5)).onSizeChanged { size = it },
        ) {
            val p = proj ?: return@Canvas
            relief?.sea?.forEach { (e, path) -> drawPath(path, if (e <= -2000) DEEP2 else DEEP1) }
            countries?.forEach { drawPath(it, LOWLAND) }
            states?.forEach { drawPath(it, LOWLAND) }
            relief?.let { r ->
                r.land.forEach { (e, path) -> drawPath(path, HEIGHT[e] ?: LOWLAND) }
                drawPath(r.ice, Color.White.copy(alpha = 0.9f))
                drawPath(r.lakes, LAKE)
                drawPath(r.rivers, RIVER.copy(alpha = 0.75f), style = Stroke(width = 1.dp.toPx()))
            }
            countries?.forEach { drawPath(it, Color(0x99665544), style = Stroke(width = 1.dp.toPx())) }
            states?.forEach { drawPath(it, Color(0xAA554433), style = Stroke(width = 1.2.dp.toPx())) }
            // the paper's numbered marks
            val r = 11.dp.toPx()
            m.marks.forEach { (n, lon, lat) ->
                val c = Offset(p.x(lon), p.y(lat))
                drawCircle(Color.White, r, c)
                drawCircle(Color(0xFFB71C1C), r, c, style = Stroke(width = 2.dp.toPx()))
                val t = measurer.measure(n, TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C)))
                drawText(t, topLeft = c - Offset(t.size.width / 2f, t.size.height / 2f))
            }
        }
        Text(
            (if (m.title.isNotBlank()) m.title + " · " else "") + "marks placed as on the paper's map",
            style = TextStyle(fontSize = 12.sp, color = MapMuted), modifier = Modifier.padding(top = 4.dp),
        )
    }
}
