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
        fun pickLayer(i: Int) {
            layerIx = i
            // a concept map opens on its first concept, so the map is never blank
            itemIx = if (data.layers[i].kind == "regions") 0 else -1
            area = null
        }

        // topic groups, then the group's topics
        ChipRow(data.groups, group, label = { it.replace(": ", " · ") }) { g ->
            group = g
            pickLayer(data.layers.indexOfFirst { it.group == g })
        }
        val inGroup = data.layers.withIndex().filter { it.value.group == group }
        ChipRow(inGroup.map { it.index }, layerIx, label = { data.layers[it].title }, small = true) { pickLayer(it) }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            MapCanvas(data, layer, itemIx, onItem = { itemIx = it; area = null }, onArea = { itemIx = -1; area = it })
            if (layer.kind == "regions") {
                // the concepts of a concept map, as a legend to pick from
                Column(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).width(150.dp).heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.94f))
                        .border(1.dp, C.Line, RoundedCornerShape(10.dp)).verticalScroll(rememberScrollState()).padding(6.dp),
                ) {
                    layer.items.forEachIndexed { i, it ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .background(if (i == itemIx) C.AccentSoft else Color.Transparent)
                                .clickable { itemIx = i; area = null }.padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(if (i == itemIx) REGION else C.Faint))
                            Spacer(Modifier.width(6.dp))
                            Text(it.name, style = TextStyle(fontSize = 12.sp, color = C.Ink, fontWeight = if (i == itemIx) FontWeight.SemiBold else FontWeight.Normal))
                        }
                    }
                }
            }
        }

        val item = layer.items.getOrNull(itemIx)
        Column(
            Modifier.fillMaxWidth().heightIn(max = 300.dp).background(Color.White).border(1.dp, C.Line)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            when {
                item != null -> ItemCard(layer, layerIx, itemIx, item, data, nav)
                area != null -> {
                    Text(area!!, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = C.Ink))
                    Text(
                        "Not part of this topic. Pick a pin" + (if (layer.kind == "regions") " or a concept" else "") + " to see what the notes say.",
                        style = TextStyle(fontSize = 13.sp, color = C.Muted),
                    )
                }
                else -> LayerCard(layer, layerIx, nav)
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
        Modifier.fillMaxWidth().background(Color.White).horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = if (small) 6.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { t ->
            val on = t == selected
            Text(
                label(t),
                Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) C.Accent else C.Chip).clickable { onPick(t) }
                    .padding(horizontal = 12.dp, vertical = if (small) 5.dp else 7.dp),
                style = TextStyle(fontSize = if (small) 12.sp else 13.sp, color = if (on) Color.White else C.Body, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
            )
        }
    }
}

@Composable
private fun LayerCard(layer: MapLayer, layerIx: Int, nav: Nav) {
    val counts = layer.items.groupingBy { it.type }.eachCount()
    val diagram = layer.items.count { it.type == 'l' && it.color != null }
    val what = if (layer.view == "D") "${layer.items.size} parts" else listOfNotNull(
        counts['p']?.let { "$it places" }, (counts['l'] ?: 0).minus(diagram).takeIf { it > 0 }?.let { "$it rivers" },
        diagram.takeIf { it > 0 }?.let { "$it diagram lines" }, counts['r']?.let { "$it concepts" },
    ).joinToString(" · ")
    Text(layer.title, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = C.Ink))
    Text(listOf(what, "${layer.pyqCount} PYQs").filter { it.isNotBlank() }.joinToString(" · "), style = TextStyle(fontSize = 13.sp, color = C.Muted))
    if (layer.about.isNotBlank()) Text(layer.about, Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = C.Body))
    Text(
        if (layer.view == "D") "Tap a part of the diagram for what your notes say about it." else "Tap a pin, river or shaded area for what your notes say about it.",
        Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = C.Body),
    )
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Action("Read the topic") { nav.row(layer.book, layer.row) }
        if (layer.pyqCount > 0) Action("Practise its PYQs (${layer.pyqCount})", filled = true) { nav.quiz("map", 0, MapData.quizIndex(layerIx, 999)) }
    }
}

@Composable
private fun ItemCard(layer: MapLayer, layerIx: Int, itemIx: Int, item: MapItem, data: MapData, nav: Nav) {
    val kind = when {
        item.type == 'l' && item.color != null -> "Diagram"
        item.type == 'l' -> "River"
        item.type == 'r' -> "Concept"
        item.regionLabel && layer.view == "D" -> "Part"
        item.regionLabel -> "Region"
        else -> "Place"
    }
    Text(item.name, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = C.Ink))
    Text("$kind · ${layer.title}", style = TextStyle(fontSize = 12.sp, color = C.Muted))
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
    if (item.facts.isEmpty()) Text("Asked in PYQs; the notes have no line on it yet.", Modifier.padding(top = 6.dp), style = TextStyle(fontSize = 13.sp, color = C.Muted))
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item.page?.let { (b, r, s) -> Action("Open notes") { nav.read(b, r, s) } }
        if (item.pyqs.isNotEmpty()) Action("PYQs (${item.pyqs.size})", filled = true) { nav.quiz("map", 0, MapData.quizIndex(layerIx, itemIx)) }
    }
}

@Composable
private fun Action(text: String, filled: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(10.dp)).background(if (filled) C.Accent else C.AccentSoft).clickable(onClick = onClick)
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
private fun MapCanvas(data: MapData, layer: MapLayer, itemIx: Int, onItem: (Int) -> Unit, onArea: (String) -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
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
    val statePaths = remember(proj) { proj?.let { p -> data.states.map { it.name to p.path(it.rings, true) } } }
    val countryPaths = remember(proj) { proj?.let { p -> data.countries.map { p.path(it.rings, true) } } }
    val platePaths = remember(proj, layer.overlay) { if (layer.overlay == "plates") proj?.let { p -> p.path(data.plates, false) } else null }
    val districtPaths = remember(proj) { proj?.let { p -> data.districts.map { it.name to p.path(it.rings, true) } } }
    val riverPaths = remember(proj, layer.id) { proj?.let { p -> layer.items.mapIndexed { i, it -> if (it.type == 'l') i to p.path(it.lines, false) else null }.filterNotNull() } }
    val overlay = remember(proj, layer.overlay) { proj?.let { overlayPaths(it, layer.overlay) } }
    val measurer = rememberTextMeasurer()
    val showDistricts = layer.scope == "AP" || layer.view == "AP"
    val selected = layer.items.getOrNull(itemIx)
    val shaded = selected?.takeIf { it.type == 'r' }?.regions?.toSet().orEmpty()

    fun toBase(p: Offset) = (p - pan) / zoom

    Canvas(
        Modifier.fillMaxSize().clipToBounds().background(if (diagram) Color(0xFFFCFCFA) else Color(0xFFDCEBF5)).onSizeChanged { size = it }
            .pointerInput(layer.id) {
                detectTransformGestures { centroid, dPan, dZoom, _ ->
                    val z = (zoom * dZoom).coerceIn(1f, 12f)
                    val f = z / zoom
                    pan = centroid - (centroid - pan) * f + dPan
                    zoom = z
                }
            }
            .pointerInput(layer.id, proj, itemIx) {
                detectTapGestures(
                    onDoubleTap = { c ->
                        val z = (zoom * 2f).coerceAtMost(12f); val f = z / zoom
                        pan = c - (c - pan) * f; zoom = z
                    },
                    onTap = { tap ->
                        val p = proj ?: return@detectTapGestures
                        val b = toBase(tap)
                        val touch = 26.dp.toPx() / zoom
                        // 1. the nearest pin
                        layer.items.withIndex().filter { it.value.type == 'p' && it.value.at != null }
                            .minByOrNull { (_, it) -> hypot(p.x(it.at!!.first) - b.x, p.y(it.at.second) - b.y) }
                            ?.takeIf { (_, it) -> hypot(p.x(it.at!!.first) - b.x, p.y(it.at.second) - b.y) < touch }
                            ?.let { onItem(it.index); return@detectTapGestures }
                        // 2. a river
                        layer.items.withIndex().filter { it.value.type == 'l' }.minByOrNull { (_, it) -> lineDistance(p, it.lines, b) }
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
            shapePaths?.forEach { (sh, path) ->
                val stroke = Stroke(width = (sh.width * 2.2f).dp.toPx() * px, pathEffect = if (sh.dashed) PathEffect.dashPathEffect(floatArrayOf(8f * px, 6f * px)) else null)
                when (sh.kind) {
                    'c' -> {
                        val c = Offset(p.x(sh.pts[0]), p.y(sh.pts[1])); val r = p.len(sh.r)
                        sh.fill?.let { drawCircle(Color(it), r, c) }
                        sh.stroke?.let { drawCircle(Color(it), r, c, style = stroke) }
                    }
                    'p', 'l' -> if (path != null) {
                        sh.fill?.let { if (sh.kind == 'p') drawPath(path, Color(it)) }
                        sh.stroke?.let { drawPath(path, Color(it), style = stroke) }
                    }
                }
            }
            // the world's countries: the whole map in the world view, India's neighbours elsewhere
            if (!diagram) countryPaths?.forEach { path ->
                drawPath(path, if (world) LAND else NEIGHBOUR)
                drawPath(path, BORDER, style = Stroke(width = (if (world) 0.8f else 1f).dp.toPx() * px))
            }
            platePaths?.let { drawPath(it, Color(0xFFC62828), style = Stroke(width = 1.6.dp.toPx() * px)) }
            if (!world && !diagram) statePaths?.forEach { (n, path) ->
                drawPath(path, if (layer.scope == "IN" && n in shaded) REGION.copy(alpha = 0.55f) else LAND)
                drawPath(path, BORDER, style = Stroke(width = 1.2.dp.toPx() * px))
            }
            if (showDistricts) districtPaths?.forEach { (n, path) ->
                if (layer.scope == "AP" && n in shaded) drawPath(path, REGION.copy(alpha = 0.6f))
                drawPath(path, DISTRICT, style = Stroke(width = 0.8.dp.toPx() * px))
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
        layer.items.forEachIndexed { i, it ->
            val at = it.at ?: return@forEachIndexed
            val c = Offset(sx(at.first), sy(at.second))
            if (c.x < -40 || c.y < -40 || c.x > size.width + 40 || c.y > size.height + 40) return@forEachIndexed
            val on = i == itemIx
            if (it.regionLabel && diagram) {
                // a part of a diagram: a small dot and its name
                drawCircle(Color.White, (if (on) 7f else 5f).dp.toPx(), c)
                drawCircle(if (on) REGION else C.Ink, (if (on) 5f else 3.2f).dp.toPx(), c)
                label(measurer, it.name, c + Offset(7.dp.toPx(), -8.dp.toPx()), on, if (on) REGION else C.Ink)
                return@forEachIndexed
            }
            if (it.regionLabel) {
                drawCircle(if (on) REGION else Color(0xFF6D28D9), (if (on) 8f else 6f).dp.toPx(), c, style = Stroke(width = 2.dp.toPx()))
                label(measurer, it.name, c + Offset(9.dp.toPx(), -8.dp.toPx()), on, Color(0xFF6D28D9))
                return@forEachIndexed
            }
            drawCircle(Color.White, (if (on) 9 else 6).dp.toPx(), c)
            drawCircle(if (on) REGION else PIN, (if (on) 7f else 4.5f).dp.toPx(), c)
            if (labelAll || on) label(measurer, it.name, c + Offset(7.dp.toPx(), -8.dp.toPx()), on)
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
                }, sh.stroke?.let { Color(it) } ?: C.Muted)
            }
            if (sh.kind == 't') label(measurer, sh.text, Offset(sx(sh.pts[0]), sy(sh.pts[1])), false, sh.stroke?.let { Color(it) } ?: C.Muted)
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
private val NEIGHBOUR = Color(0xFFEDE8DD)
private val BORDER = Color(0xFFB9B1A3)
private val DISTRICT = Color(0xFFCBBFAE)

private fun DrawScope.label(m: androidx.compose.ui.text.TextMeasurer, text: String, at: Offset, strong: Boolean, color: Color = C.Ink) {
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
