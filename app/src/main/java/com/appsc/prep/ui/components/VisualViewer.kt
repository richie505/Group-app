package com.appsc.prep.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.VisualTopic
import com.appsc.prep.ui.theme.C
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The topic's visual notes in a PDF-reader-style viewer: swipe or scroll through the pages, pinch or double-tap to
 * zoom, drag to pan, rotate the page, fit page / fit width / actual size, night and sepia page colours, lock the
 * screen's orientation, and a pages panel grouped by subsection. Tap the page to hide or show the bars.
 *
 * [secTitles] the topic's subsection titles (a page's title is its subsection's), [start] the page to open on;
 * [onClose] hears the subsection of the page shown last, so the notes can follow.
 */
@Composable
fun VisualViewer(
    topic: VisualTopic,
    topicTitle: String,
    secTitles: List<String>,
    start: Int,
    store: VisualStore,
    onClose: (sec: Int) -> Unit,
    initial: VisualSettings = VisualSettings.last,
) {
    val app = LocalApp.current
    var settings by remember { mutableStateOf(initial) }
    LaunchedEffect(settings) { VisualSettings.last = settings }
    val pager = rememberPagerState(initialPage = start.coerceIn(0, topic.pages.lastIndex)) { topic.pages.size }
    var page by rememberSaveable { mutableIntStateOf(start.coerceIn(0, topic.pages.lastIndex)) }
    var chrome by rememberSaveable { mutableStateOf(true) }
    var panel by rememberSaveable { mutableStateOf(Panel.None) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = page)
    val scope = rememberCoroutineScope()
    // one zoom for each page in single-page mode; reset when the fit or rotation changes
    val zooms = remember(settings.fit, settings.rotation) { androidx.compose.runtime.mutableStateMapOf<Int, PageZoom>() }

    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { if (!settings.continuous) page = it } }
    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { if (settings.continuous) page = it } }
    DisposableEffect(settings.orientation) {
        app.platform.lockOrientation(settings.orientation)
        onDispose { app.platform.lockOrientation(Orientation.Auto) }
    }
    app.platform.BackHandler(true) { if (panel != Panel.None) panel = Panel.None else onClose(topic.pages[page].sec) }

    fun goTo(i: Int) {
        val to = i.coerceIn(0, topic.pages.lastIndex)
        page = to
        scope.launch { if (settings.continuous) list.scrollToItem(to) else pager.scrollToPage(to) }
    }
    val filter = remember(settings.colour) { settings.colour.filter() }
    val bg = if (settings.colour == PageColour.Night) Color(0xFF101114) else Color(0xFF3A3D44)

    Box(Modifier.fillMaxSize().background(bg)) {
        if (!settings.continuous) {
            HorizontalPager(
                pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = zooms[pager.currentPage]?.locksPager != true,
                key = { it },
            ) { i ->
                val zoom = zooms.getOrPut(i) { PageZoom() }
                val img = rememberVisualImage(store, topic, i, 2048)
                ZoomPage(img, settings, zoom, filter, onTap = { chrome = !chrome })
            }
        } else {
            ContinuousPages(topic, store, settings, filter, list, onTap = { chrome = !chrome })
        }

        // top bar: back, where we are, pages panel, rotate, display settings
        AnimatedVisibility(chrome, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
            Row(
                Modifier.fillMaxWidth().background(Color(0xF2FFFFFF)).padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onClose(topic.pages[page].sec) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.Ink) }
                Column(Modifier.weight(1f)) {
                    val p = topic.pages[page]
                    Text(
                        secTitles.getOrElse(p.sec) { "" } + if (p.parts > 1) "  (${p.part + 1}/${p.parts})" else "",
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.Ink),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Visual notes · $topicTitle",
                        style = TextStyle(fontSize = 12.sp, color = C.Muted),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { panel = Panel.Pages }) { Icon(Icons.Filled.GridView, "Pages", tint = C.Ink) }
                IconButton(onClick = { settings = settings.copy(rotation = (settings.rotation + 90) % 360) }) {
                    Icon(Icons.Filled.RotateRight, "Rotate page", tint = C.Ink)
                }
                IconButton(onClick = { panel = if (panel == Panel.Display) Panel.None else Panel.Display }) {
                    Icon(Icons.Filled.Tune, "Display", tint = if (panel == Panel.Display) C.Accent else C.Ink)
                }
            }
        }

        // bottom bar: previous / next, page slider, page number
        AnimatedVisibility(
            chrome && panel != Panel.Display,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth().background(Color(0xF2FFFFFF)).padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { goTo(page - 1) }, enabled = page > 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous page", tint = if (page > 0) C.Ink else C.Faint)
                    }
                    var drag by remember { mutableStateOf<Float?>(null) }
                    Slider(
                        value = drag ?: page.toFloat(),
                        onValueChange = { drag = it },
                        onValueChangeFinished = { drag?.let { goTo(it.toInt()) }; drag = null },
                        valueRange = 0f..max(1, topic.pages.lastIndex).toFloat(),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = C.Accent, activeTrackColor = C.Accent, inactiveTrackColor = C.Line),
                    )
                    IconButton(onClick = { goTo(page + 1) }, enabled = page < topic.pages.lastIndex) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page", tint = if (page < topic.pages.lastIndex) C.Ink else C.Faint)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Page ${page + 1} of ${topic.pages.size}",
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Ink),
                        modifier = Modifier.weight(1f),
                    )
                    val z = zooms[page]?.scale ?: 1f
                    Text(
                        listOfNotNull(
                            settings.fit.label,
                            if (z > 1.01f) "${(z * 100).toInt()}%" else null,
                            if (settings.rotation != 0) "${settings.rotation}°" else null,
                            if (settings.continuous) "Scroll" else null,
                        ).joinToString(" · "),
                        style = TextStyle(fontSize = 12.sp, color = C.Muted),
                    )
                }
            }
        }

        // page number while the bars are hidden
        if (!chrome) {
            Text(
                "${page + 1} / ${topic.pages.size}",
                style = TextStyle(fontSize = 12.sp, color = Color.White),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                    .background(Color(0x99000000), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        AnimatedVisibility(
            panel == Panel.Display,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it }, exit = slideOutVertically { it },
        ) {
            DisplayPanel(settings, onChange = { settings = it }, onClose = { panel = Panel.None })
        }

        if (panel == Panel.Pages) {
            PagesPanel(topic, topicTitle, secTitles, store, page, onPick = { goTo(it); panel = Panel.None }, onClose = { panel = Panel.None })
        }
    }
}

private enum class Panel { None, Display, Pages }

enum class Fit(val label: String) { Page("Fit page"), Width("Fit width"), Actual("Actual size") }
enum class PageColour(val label: String) { Normal("Original"), Sepia("Sepia"), Night("Night") }
enum class Orientation(val label: String) { Auto("Auto-rotate"), Portrait("Portrait"), Landscape("Landscape") }

/** The viewer's display settings; the last ones are kept for the next topic opened. */
data class VisualSettings(
    val fit: Fit = Fit.Page,
    val rotation: Int = 0,
    val continuous: Boolean = false,
    val colour: PageColour = PageColour.Normal,
    val orientation: Orientation = Orientation.Auto,
) {
    companion object { var last = VisualSettings() }
}

/** Where the topic's page images live on the phone, and how they get there. */
interface VisualStore {
    /** True when the topic's pages are on the phone. */
    fun has(topic: VisualTopic): Boolean

    /** Page [file] of [topic], decoded no larger than [maxPx] on its long side; null if missing. Slow: call off the main thread. */
    fun load(topic: VisualTopic, file: String, maxPx: Int): ImageBitmap?

    /** Downloads the topic's pages; [progress] hears 0..1, [done] true when they are in (both on the main thread). */
    fun download(topic: VisualTopic, progress: (Float) -> Unit, done: (Boolean) -> Unit)

    fun delete(topic: VisualTopic)
}

private object ImageCache {
    private val map = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 40
    }
    // full pages are ~6 MB each in memory: keep a few, thumbnails are small
    private val big = object : LinkedHashMap<String, ImageBitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 5
    }
    @Synchronized fun get(k: String, large: Boolean) = (if (large) big else map)[k]
    @Synchronized fun put(k: String, large: Boolean, v: ImageBitmap) { (if (large) big else map)[k] = v }
}

@Composable
fun rememberVisualImage(store: VisualStore, topic: VisualTopic, index: Int, maxPx: Int): ImageBitmap? {
    val file = topic.pages[index].file
    val key = "${topic.pack}/$file@$maxPx"
    val large = maxPx > 600
    val img by produceState(ImageCache.get(key, large), key) {
        if (value == null) value = withContext(Dispatchers.IO) { store.load(topic, file, maxPx) }?.also { ImageCache.put(key, large, it) }
    }
    return img
}

/** A page's zoom: [scale] on top of the fit, [offset] from the centre in px. */
class PageZoom {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    /** Zoomed in: a one-finger drag pans the page instead of turning it. */
    val locksPager get() = scale > 1.01f
}

/** CSS hue-rotate(180deg) (cos = -1): luminance + cos * (identity - luminance). */
private fun hueRotate180(): ColorMatrix {
    val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
    return ColorMatrix(floatArrayOf(
        2 * lr - 1, 2 * lg, 2 * lb, 0f, 0f,
        2 * lr, 2 * lg - 1, 2 * lb, 0f, 0f,
        2 * lr, 2 * lg, 2 * lb - 1, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ))
}

private fun PageColour.filter(): ColorFilter? = when (this) {
    PageColour.Normal -> null
    // white paper turns dark, the inks keep their colours (invert, then turn the hues back)
    PageColour.Night -> ColorFilter.colorMatrix(
        ColorMatrix(floatArrayOf(
            -0.86f, 0f, 0f, 0f, 235f,
            0f, -0.86f, 0f, 0f, 235f,
            0f, 0f, -0.86f, 0f, 235f,
            0f, 0f, 0f, 1f, 0f,
        )).apply { timesAssign(hueRotate180()) },
    )
    PageColour.Sepia -> ColorFilter.colorMatrix(
        ColorMatrix(floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )).apply {
            // softer than full sepia: mix with the original
            val m = this.values
            val id = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
            for (k in m.indices) m[k] = 0.55f * m[k] + 0.45f * id[k]
        },
    )
}

/** One page: drawn rotated and fitted, pinch / double-tap to zoom, drag to pan when it is larger than the screen. */
@Composable
private fun ZoomPage(img: ImageBitmap?, settings: VisualSettings, zoom: PageZoom, filter: ColorFilter?, onTap: () -> Unit) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    val turned = settings.rotation % 180 != 0
    val iw = (img?.width ?: 1024).toFloat()
    val ih = (img?.height ?: 1536).toFloat()
    val rw = if (turned) ih else iw // the page's size once rotated
    val rh = if (turned) iw else ih
    val pad = 8f * density
    val cw = max(1f, box.width - 2 * pad)
    val ch = max(1f, box.height - 2 * pad)
    val base = when (settings.fit) {
        Fit.Page -> min(cw / rw, ch / rh)
        Fit.Width -> cw / rw
        Fit.Actual -> 1f
    }

    fun limits(scale: Float): Offset {
        val w = rw * base * scale
        val h = rh * base * scale
        return Offset(max(0f, (w - box.width) / 2 + pad), max(0f, (h - box.height) / 2 + pad))
    }
    fun clamp(o: Offset, scale: Float): Offset {
        val l = limits(scale)
        return Offset(o.x.coerceIn(-l.x, l.x), o.y.coerceIn(-l.y, l.y))
    }
    // fit width / actual size: start at the top of the page
    LaunchedEffect(box, settings.fit, settings.rotation, img != null) {
        if (box != IntSize.Zero && zoom.offset == Offset.Zero && settings.fit != Fit.Page) zoom.offset = Offset(0f, limits(zoom.scale).y)
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(base, rw, rh) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { p ->
                        if (zoom.scale > 1.01f) {
                            zoom.scale = 1f
                            zoom.offset = if (settings.fit == Fit.Page) Offset.Zero else Offset(0f, limits(1f).y)
                        } else {
                            val k = 2.5f
                            val c = Offset(box.width / 2f, box.height / 2f)
                            zoom.scale = k
                            zoom.offset = clamp((p - c) * (1 - k) + zoom.offset * k, k)
                        }
                    },
                )
            }
            .pointerInput(base, rw, rh) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent()
                        val fingers = ev.changes.count { it.pressed }
                        val pan = ev.calculatePan()
                        val l = limits(zoom.scale)
                        val overflows = l.x > 0.5f || l.y > 0.5f
                        if (fingers >= 2) {
                            val k = ev.calculateZoom()
                            val s = (zoom.scale * k).coerceIn(1f, 6f)
                            val kk = s / zoom.scale
                            val c = Offset(box.width / 2f, box.height / 2f)
                            val p = ev.calculateCentroid()
                            zoom.scale = s
                            zoom.offset = clamp((p - c) * (1 - kk) + zoom.offset * kk + pan, s)
                            ev.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (fingers == 1 && overflows && pan != Offset.Zero) {
                            val next = clamp(zoom.offset + pan, zoom.scale)
                            val moved = next - zoom.offset
                            // at the page's left / right edge a sideways drag turns the page instead
                            val sideways = abs(pan.x) > abs(pan.y)
                            if (!sideways || abs(moved.x) > 0.5f || zoom.locksPager) {
                                zoom.offset = next
                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            },
    ) {
        if (img == null) {
            Text("Loading page…", style = TextStyle(fontSize = 14.sp, color = Color.White), modifier = Modifier.align(Alignment.Center))
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val s = base * zoom.scale
                val w = iw * s
                val h = ih * s
                translate(size.width / 2 + zoom.offset.x, size.height / 2 + zoom.offset.y) {
                    rotate(settings.rotation.toFloat(), pivot = Offset.Zero) {
                        // paper shadow, then the page
                        drawRect(Color(0x33000000), topLeft = Offset(-w / 2 + 3, -h / 2 + 4), size = Size(w, h))
                        drawImage(
                            img,
                            dstOffset = androidx.compose.ui.unit.IntOffset((-w / 2).toInt(), (-h / 2).toInt()),
                            dstSize = IntSize(w.toInt(), h.toInt()),
                            filterQuality = FilterQuality.High,
                            colorFilter = filter,
                        )
                    }
                }
            }
        }
    }
}

/** Continuous mode: the pages one under another, as wide as the screen (or zoomed wider: pinch, then drag sideways). */
@Composable
private fun ContinuousPages(
    topic: VisualTopic,
    store: VisualStore,
    settings: VisualSettings,
    filter: ColorFilter?,
    list: androidx.compose.foundation.lazy.LazyListState,
    onTap: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    val h = rememberScrollState()
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }, onDoubleTap = { scale = if (scale > 1.01f) 1f else 2f }) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent()
                        if (ev.changes.count { it.pressed } >= 2) {
                            scale = (scale * ev.calculateZoom()).coerceIn(1f, 4f)
                            ev.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            },
    ) {
        val width = maxWidth * scale
        val turned = settings.rotation % 180 != 0
        Box(Modifier.fillMaxSize().horizontalScroll(h, enabled = scale > 1.01f)) {
            LazyColumn(
                state = list,
                modifier = Modifier.width(width).fillMaxSize(),
                contentPadding = PaddingValues(top = 76.dp, bottom = 110.dp, start = 8.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(topic.pages, key = { i, _ -> i }) { i, _ ->
                    val img = rememberVisualImage(store, topic, i, 2048)
                    val ratio = if (turned) 1536f / 1024f else 1024f / 1536f
                    Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(Color.White)) {
                        if (img != null) Canvas(Modifier.fillMaxSize()) {
                            val w = if (turned) size.height else size.width
                            val hh = if (turned) size.width else size.height
                            translate(size.width / 2, size.height / 2) {
                                rotate(settings.rotation.toFloat(), pivot = Offset.Zero) {
                                    drawImage(
                                        img,
                                        dstOffset = androidx.compose.ui.unit.IntOffset((-w / 2).toInt(), (-hh / 2).toInt()),
                                        dstSize = IntSize(w.toInt(), hh.toInt()),
                                        filterQuality = FilterQuality.High,
                                        colorFilter = filter,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DisplayPanel(s: VisualSettings, onChange: (VisualSettings) -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(Color.White)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Display", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = C.Ink), modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = C.Ink) }
        }
        Choice("Page layout", listOf("Single page" to !s.continuous, "Continuous scroll" to s.continuous)) {
            onChange(s.copy(continuous = it == 1))
        }
        Choice("Fit", Fit.entries.map { it.label to (s.fit == it) }) { onChange(s.copy(fit = Fit.entries[it])) }
        Choice("Rotate page", listOf(0, 90, 180, 270).map { "$it°" to (s.rotation == it) }) { onChange(s.copy(rotation = it * 90)) }
        Choice("Screen", Orientation.entries.map { it.label to (s.orientation == it) }) { onChange(s.copy(orientation = Orientation.entries[it])) }
        Choice("Page colour", PageColour.entries.map { it.label to (s.colour == it) }) { onChange(s.copy(colour = PageColour.entries[it])) }
    }
}

@Composable
private fun Choice(label: String, options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
    Text(label, style = TextStyle(fontSize = 13.sp, color = C.Muted), modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    Row(
        Modifier.fillMaxWidth().padding(end = 8.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, C.Line, RoundedCornerShape(10.dp)),
    ) {
        options.forEachIndexed { i, (text, on) ->
            Box(
                Modifier.weight(1f).height(40.dp).background(if (on) C.AccentSoft else Color.White).clickable { onPick(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text,
                    style = TextStyle(fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) C.Accent else C.Body),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Every page of the topic as thumbnails under its subsection's title; the current page outlined. */
@Composable
private fun PagesPanel(
    topic: VisualTopic,
    topicTitle: String,
    secTitles: List<String>,
    store: VisualStore,
    current: Int,
    onPick: (Int) -> Unit,
    onClose: () -> Unit,
) {
    // grid items: a heading for each subsection, then its pages
    val items = remember(topic) {
        buildList {
            topic.pages.forEachIndexed { i, p -> if (i == 0 || topic.pages[i - 1].sec != p.sec) add(-1 - p.sec); add(i) }
        }
    }
    val grid = rememberLazyGridState(initialFirstVisibleItemIndex = max(0, items.indexOf(current) - 3))
    Column(Modifier.fillMaxSize().background(Color(0xFFF4F5F8))) {
        Row(Modifier.fillMaxWidth().background(Color.White).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pages", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                Text("$topicTitle · ${topic.pages.size} pages", style = TextStyle(fontSize = 12.sp, color = C.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = C.Ink) }
        }
        HorizontalDivider(color = C.Line)
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp),
            state = grid,
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(items, span = { _, v -> if (v < 0) GridItemSpan(maxLineSpan) else GridItemSpan(1) }) { _, v ->
                if (v < 0) {
                    Text(
                        secTitles.getOrElse(-1 - v) { "" },
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Navy),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    val img = rememberVisualImage(store, topic, v, 320)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onPick(v) }) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1024f / 1536f)
                                .border(if (v == current) 3.dp else 1.dp, if (v == current) C.Accent else C.Line)
                                .background(Color.White),
                        ) {
                            if (img != null) androidx.compose.foundation.Image(
                                img, null, Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                filterQuality = FilterQuality.Medium,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${v + 1}", style = TextStyle(fontSize = 12.sp, color = if (v == current) C.Accent else C.Muted, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
    }
}

/** The notes page's entry: a thumbnail of the subsection's first drawn page and Open, or the topic's download. */
@Composable
fun VisualNotesCard(
    topic: VisualTopic,
    sec: Int,
    store: VisualStore,
    onOpen: (page: Int) -> Unit,
) {
    var have by remember(topic) { mutableStateOf(store.has(topic)) }
    var progress by remember(topic) { mutableStateOf<Float?>(null) }
    var failed by remember(topic) { mutableStateOf(false) }
    val first = topic.first(sec)
    val count = topic.count(sec)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(C.soft(Color(0xFFFFF8E6)))
            .border(1.dp, C.soft(Color(0xFFF2D58A)), RoundedCornerShape(12.dp))
            .clickable(enabled = have && first >= 0) { onOpen(first) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 54.dp, height = 80.dp).background(Color.White).border(1.dp, Color(0xFFE6D3A3))) {
            if (have && first >= 0) {
                val img = rememberVisualImage(store, topic, first, 240)
                if (img != null) androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            } else {
                Text("✎", style = TextStyle(fontSize = 26.sp, color = Color(0xFFB7791F)), modifier = Modifier.align(Alignment.Center))
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Visual notes", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = C.ink(Color(0xFF7A4B00))))
            val line = when {
                progress != null -> "Downloading… ${((progress ?: 0f) * 100).toInt()}%"
                failed -> "Could not download. Check the internet and try again."
                !have -> "${topic.pages.size} hand-drawn pages for this topic · ${topic.megabytes}"
                count > 0 -> "$count hand-drawn page${if (count > 1) "s" else ""} for this page · ${topic.pages.size} in the topic"
                else -> "${topic.pages.size} hand-drawn pages in this topic"
            }
            Text(line, style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, color = C.ink(Color(0xFF8A6A2E))))
            progress?.let {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { it }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    color = Color(0xFFB7791F), trackColor = Color(0xFFF2E2B8),
                )
            }
        }
        if (progress == null) {
            androidx.compose.material3.FilledTonalButton(
                onClick = {
                    if (have) onOpen(max(0, first)) else {
                        failed = false
                        progress = 0f
                        store.download(topic, { progress = it }) { ok -> progress = null; have = ok; failed = !ok }
                    }
                },
                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFB7791F), contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) { Text(if (have) "Open" else "Download") }
        }
    }
}
