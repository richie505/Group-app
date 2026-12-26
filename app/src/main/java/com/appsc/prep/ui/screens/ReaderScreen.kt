package com.appsc.prep.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.NoteRow
import com.appsc.prep.data.SpeechText
import com.appsc.prep.data.Book
import com.appsc.prep.data.Saved
import com.appsc.prep.data.Subsection
import com.appsc.prep.data.TableBlock
import com.appsc.prep.data.TextBlock
import com.appsc.prep.data.UserNotes
import com.appsc.prep.data.subsectionId
import com.appsc.prep.ui.components.BlockView
import com.appsc.prep.ui.components.PageList
import com.appsc.prep.ui.components.PracticeCard
import com.appsc.prep.ui.components.practiceSets
import com.appsc.prep.ui.components.GooglePage
import com.appsc.prep.ui.components.Loading
import com.appsc.prep.ui.components.Playback
import com.appsc.prep.ui.components.SpeechPage
import com.appsc.prep.ui.components.DictionaryArea
import com.appsc.prep.ui.components.MeaningSheet
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.components.TopBar
import com.appsc.prep.ui.theme.C
import kotlinx.coroutines.launch

/** Position of a subsection within a book: (row, sec). */
private data class Pos(val row: Int, val sec: Int)

// a topic's one-pager pages and its full notes are read as two runs: next from a box is the next box, then the next topic
private fun NoteRow.run(full: Boolean) = secs.indices.filter { secs[it].full == full && !secs[it].empty }

private fun Book.next(p: Pos): Pos? {
    val full = rows[p.row].secs[p.sec].full
    rows[p.row].run(full).firstOrNull { it > p.sec }?.let { return Pos(p.row, it) }
    return (p.row + 1 until rows.size).firstOrNull { rows[it].run(false).isNotEmpty() }?.let { Pos(it, rows[it].run(false).first()) }
}

private fun Book.prev(p: Pos): Pos? {
    val full = rows[p.row].secs[p.sec].full
    rows[p.row].run(full).lastOrNull { it < p.sec }?.let { return Pos(p.row, it) }
    return (p.row - 1 downTo 0).firstOrNull { rows[it].run(false).isNotEmpty() }
        ?.let { r -> Pos(r, rows[r].run(false).last()) }
}

/** Where the page's Next / Previous goes: a page of this book, or (read from a plan day) the day's next topic. */
private data class Step(val book: Int, val row: Int, val sec: Int, val day: Int, val title: String, val topic: Boolean)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(bookId: Int, rowIndex: Int, secIndex: Int, nav: Nav, day: Int = 0) {
    val app = LocalApp.current
    val store = app.store
    val book = rememberBook(bookId)
    val mcq by androidx.compose.runtime.produceState(app.repo.cachedMcq(bookId), bookId) { value = app.repo.mcq(bookId) }
    var rowI by rememberSaveable { mutableStateOf(rowIndex) }
    var secI by rememberSaveable { mutableStateOf(secIndex) }
    var dayI by rememberSaveable { mutableStateOf(day) } // > 0: opened from this plan day
    var tocOpen by rememberSaveable { mutableStateOf(false) }
    var sizeMenu by remember { mutableStateOf(false) }
    var videoOpen by remember { mutableStateOf<String?>(null) }
    videoOpen?.let { com.appsc.prep.ui.components.VideoDialog(it) { videoOpen = null } }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    if (book == null) {
        Column(Modifier.fillMaxSize()) {
            TopBar("", onBack = nav::back)
            Loading()
        }
        return
    }
    // -1 / -2: the topic's first / last page (a plan day's next or previous topic)
    fun edge(r: Int, last: Boolean): Int {
        val run = book.rows[r].run(false).ifEmpty { book.rows[r].secs.indices.toList() }
        return if (last) run.last() else run.first()
    }
    if (secI < 0) secI = edge(rowI, secI == -2)
    val row = book.rows[rowI]
    val id = subsectionId(bookId, rowI, secI)
    val revision = app.repo.revision // APPSC Revision: the page's revision facts
    val sec = row.secs[secI.coerceIn(0, row.secs.size - 1)]
    val pos = Pos(rowI, secI)
    // the Slides editions: the page's notes are its lecture slides (full screen, landscape), opened from the page;
    // closed, back on the page of the part last shown, with its MCQs
    val slides = app.repo.slides
    var slidesFrom by rememberSaveable { mutableStateOf(-1) } // the page the slides were opened from; -1: closed
    if (slides != null && slidesFrom >= 0) {
        val lecParts = remember(bookId, rowI) { row.secs.indices.filter { j -> row.secs[j].let { !it.empty && it.blocks.isNotEmpty() } } }
        val k = lecParts.indexOf(slidesFrom)
        app.platform.BackHandler(enabled = true) { slidesFrom = -1 }
        app.platform.Slides(
            url = "lec/$slides/$bookId/$rowI.html" + if (k > 0) "#part=${k + 1}" else "",
            onPart = { n ->
                lecParts.getOrNull(n - 1)?.let { j ->
                    val sid = subsectionId(bookId, rowI, j)
                    if (!store.isDone(sid)) store.setDone(sid, true)
                    secI = j
                }
            },
            onNext = { slidesFrom = -1 },
            onPrev = { slidesFrom = -1 },
            onClose = { slidesFrom = -1 },
        )
        return
    }
    // Next / Previous: page by page through the topic; at the topic's end, opened from a plan day, on to the
    // day's next topic (then the next day's), as the topic page's own buttons do; otherwise on through the book
    val seq = remember(app.repo.plan) {
        app.repo.plan.days.filter { it.n >= 1 }.flatMap { d -> d.rows.map { Triple(d.n, it.book, it.row) } }
    }
    val at = if (dayI > 0) seq.indexOfFirst { it.first == dayI && it.second == bookId && it.third == rowI } else -1
    fun planStep(t: Triple<Int, Int, Int>?, last: Boolean) = t?.let { (d, b, r) ->
        Step(b, r, if (b == bookId) edge(r, last) else if (last) -2 else -1, d, app.repo.rowInfo(b, r)?.title ?: "", true)
    }
    fun bookStep(p: Pos?) = p?.let { Step(bookId, it.row, it.sec, dayI, book.rows[it.row].secs[it.sec].title, it.row != rowI) }
    val bookNext = book.next(pos)
    val bookPrev = book.prev(pos)
    // opened from a Group 2 subject list: at the topic's end, on to the list's next section (it may live in another book)
    val list = remember(dayI) { com.appsc.prep.data.ListCtx.of(dayI)?.let { app.repo.listRows(it) } }
    val li = list?.indexOf(bookId to rowI) ?: -1
    fun listStep(p: Pair<Int, Int>?, last: Boolean) = p?.let { (b, r) ->
        Step(b, r, if (b == bookId) edge(r, last) else if (last) -2 else -1, dayI, app.repo.rowInfo(b, r)?.title ?: "", true)
    }
    val next = if (at >= 0 && bookNext?.row != rowI) planStep(seq.getOrNull(at + 1), false)
        else if (li >= 0 && bookNext?.row != rowI) listStep(list!!.getOrNull(li + 1), false) else bookStep(bookNext)
    val prev = if (at >= 0 && bookPrev?.row != rowI) planStep(seq.getOrNull(at - 1), true)
        else if (li >= 0 && bookPrev?.row != rowI) listStep(list!!.getOrNull(li - 1), true) else bookStep(bookPrev)
    val scale = store.textScale

    // a new page opens at its top; back from a part's MCQs (or any screen) the page stays where it was
    var topOf by rememberSaveable { mutableStateOf(id) }
    LaunchedEffect(id) {
        store.rememberPosition(id)
        if (topOf != id) {
            topOf = id
            listState.scrollToItem(0)
        }
    }
    app.platform.BackHandler(enabled = tocOpen) { tocOpen = false }

    fun go(p: Pos) {
        rowI = p.row
        secI = p.sec
    }

    fun go(s: Step) {
        if (s.book == bookId) {
            rowI = s.row
            secI = s.sec
            dayI = s.day
        } else {
            nav.dayRead(s.book, s.row, s.sec, s.day)
        }
    }

    var keyTerm by remember { mutableStateOf<String?>(null) }
    keyTerm?.let { t -> MeaningSheet(t, onOpenNotes = { b, r, sx -> keyTerm = null; nav.read(b, r, sx) }) { keyTerm = null } }

    // ---- read aloud (one session for the app: it carries on with the screen locked) ----
    val speech = app.platform.speech
    val pb = speech?.playback?.value ?: Playback()
    val listening = pb.active
    val here = pb.pageId == id
    // listening to one part of the page only: the speech holds just that part's lines, from [partFrom] in [parts]
    var partOnly by remember(id) { mutableStateOf(-1) }
    var partFrom by remember(id) { mutableStateOf(0) }
    val part = if (here) pb.part + (if (partOnly >= 0) partFrom else 0) else 0
    // the page with the reader's own notes under the "Not in your sources" lines they fill
    // long tables in pieces (NoteParts.pieces), each piece its own part; [viewAt] = each shown block's place in the parts' view
    val viewStart = remember(id, sec) { var v = 0; sec.blocks.map { b -> v.also { v += com.appsc.prep.data.NoteParts.pieces(b).size } } }
    val shownAndView = remember(id, store.added, sec) {
        UserNotes.withAdded(sec.blocks, id, store.added).flatMap { (orig, b) ->
            val at = viewStart.getOrNull(orig) ?: -1
            if (orig >= 0 && b === sec.blocks.getOrNull(orig)) com.appsc.prep.data.NoteParts.pieces(b).mapIndexed { k, piece -> Triple(orig, piece, at + k) }
            else listOf(Triple(orig, b, at))
        }
    }
    val shown = remember(shownAndView) { shownAndView.map { it.first to it.second } }
    val viewAt = remember(shownAndView) { shownAndView.map { it.third } }
    val viewBlocks = remember(id, sec) { com.appsc.prep.data.NoteParts.view(sec.blocks).map { it.second } }
    val parts = remember(id, store.added, sec) {
        app.repo.abbreviations // short forms the notes define
        app.repo.checkedAcronyms
        SpeechText.parts(sec.title, shown.map { it.second }, bookId, row.title)
    }
    // the page in parts of about 300 characters (a heading with its short table or bullets), each with its own MCQs right after it
    val noteParts = remember(id, sec) { com.appsc.prep.data.NoteParts.split(viewBlocks) }
    val pageQs = mcq?.subQuestions(rowI, secI).orEmpty()
    val qPart = remember(id, pageQs.size, noteParts) { com.appsc.prep.data.NoteParts.assign(pageQs, viewBlocks, noteParts) }
    var googleFor by remember { mutableStateOf<Pair<String, String>?>(null) } // gap key, search
    var keepExplanation by remember { mutableStateOf<String?>(null) } // a simple explanation to keep with the page
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) } // gap key, text
    googleFor?.let { (key, q) ->
        GooglePage(q, onAdd = { copied -> googleFor = null; editing = key to listOfNotNull(store.added[key], copied.takeIf { it.isNotBlank() }).joinToString("\n") }) { googleFor = null }
    }
    // "Explain simply": Google's AI Mode rewrites this page for a class 6 reader
    var explain by remember { mutableStateOf(false) }
    if (explain) {
        GooglePage(
            sec.title,
            title = "Explain simply · ${sec.title}",
            url = com.appsc.prep.ui.components.googleAiUrl(simplePrompt(sec.title, plainText(sec.title, sec.blocks))),
            gemini = simplePrompt(sec.title, plainText(sec.title, sec.blocks), limit = 6000),
            onAdd = { text -> explain = false; if (text.isNotBlank()) keepExplanation = text },
        ) { explain = false }
    }
    keepExplanation?.let { text ->
        val pageKey = UserNotes.key(id, UserNotes.PAGE)
        AddNoteDialog(
            listOfNotNull(store.added[pageKey], text).joinToString("\n"), existing = store.added.containsKey(pageKey),
            onSave = { store.setAdded(pageKey, it); keepExplanation = null },
            onDelete = { store.setAdded(pageKey, null); keepExplanation = null },
        ) { keepExplanation = null }
    }
    editing?.let { (key, text) ->
        AddNoteDialog(text, existing = store.added.containsKey(key), onSave = { store.setAdded(key, it); editing = null }, onDelete = { store.setAdded(key, null); editing = null }) { editing = null }
    }

    fun page(p: Pos): SpeechPage {
        val s = book.rows[p.row].secs[p.sec]
        val pid = subsectionId(bookId, p.row, p.sec)
        val blocks = UserNotes.withAdded(s.blocks, pid, store.added).map { it.second }
        return SpeechPage(pid, s.title, SpeechText.parts(s.title, blocks, bookId, book.rows[p.row].title).map { it.second })
    }

    // the read-aloud lines of note part k: those of its blocks (the page title goes with part 1)
    fun partLines(k: Int): List<Int> = parts.indices.filter { j ->
        val at = parts[j].first
        if (at < 0) k == 0 else viewAt.getOrNull(at)?.let { it in noteParts[k] } == true
    }

    /** Read note part [k] only, then stop. */
    fun playPart(k: Int) {
        val s = speech ?: return
        val lines = partLines(k)
        if (lines.isEmpty()) return
        partOnly = k
        partFrom = lines.first()
        s.play(SpeechPage(id, sec.title, lines.map { parts[it].second }), 0, store.speechRate) { null }
    }

    fun play(from: Int) {
        val s = speech ?: return
        partOnly = -1
        var cursor = pos
        s.play(SpeechPage(id, sec.title, parts.map { it.second }), from, store.speechRate) {
            // then on through the book, page by page - unless the reader chose this subsection only
            if (store.speechThisPageOnly) null else book.next(cursor)?.let { cursor = it; page(it) }
        }
    }

    fun stopAndBack() {
        speech?.stop()
        nav.back()
    }

    // leaving the reader ends read-aloud (locking the screen or switching apps does not)
    app.platform.BackHandler(enabled = listening && !tocOpen) { stopAndBack() }
    LaunchedEffect(id) {
        // opened another page by hand while reading: read that one
        val now = speech?.playback?.value ?: return@LaunchedEffect
        if (now.playing && now.pageId != id) play(0)
    }
    // reading moved on from the page on screen (end of page, or several pages while the phone was locked):
    // follow it. A page opened by hand is not followed away from - it is read instead (above).
    var lastSpoken by remember { mutableStateOf(pb.pageId) }
    LaunchedEffect(pb.pageId) {
        val was = lastSpoken
        lastSpoken = pb.pageId
        if (!pb.active || was != id || pb.pageId == id) return@LaunchedEffect
        val (b, r, s) = pb.pageId.split(':').map { it.toIntOrNull() ?: return@LaunchedEffect }
        if (b == bookId) go(Pos(r, s))
    }
    // a mind map (revision app) is one item: where each of its read-aloud lines sits in it, px from its top
    val mapLines = remember(id) { mutableMapOf<Int, Float>() }
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(part, here) {
        if (!here) return@LaunchedEffect
        if (revision && sec.map.isNotEmpty()) {
            // keep the node being read on screen: scroll inside the map item (item 1; item 0 is the heading)
            val line = parts.getOrNull(part)?.first ?: -1
            if (line < 0) return@LaunchedEffect
            // a folded branch opens first, then its nodes report where they are: wait two frames
            repeat(2) { androidx.compose.runtime.withFrameNanos { } }
            val y = mapLines[line] ?: return@LaunchedEffect
            val info = listState.layoutInfo
            val mapItem = info.visibleItemsInfo.firstOrNull { it.index == 1 }
            val onScreen = mapItem != null && mapItem.offset + y in 0f..(info.viewportEndOffset - with(density) { 260.dp.toPx() })
            if (!onScreen) listState.animateScrollToItem(1, (y - with(density) { 120.dp.toPx() }).toInt().coerceAtLeast(0))
            return@LaunchedEffect
        }
        // keep the paragraph being read on screen (item 0 is the heading)
        val item = (parts.getOrNull(part)?.first ?: -1) + 1
        val info = listState.layoutInfo
        val seen = info.visibleItemsInfo.firstOrNull { it.index == item }
        if (seen == null || seen.offset < 0 || seen.offset + seen.size > info.viewportEndOffset - 220) {
            listState.animateScrollToItem(item)
        }
    }

    var visualAt by remember(bookId, rowI) { mutableStateOf(-1) } // >= 0: the visual notes viewer is open on this page
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(C.Card)) {
        // a wide window (Windows, tablets): the subsections stay listed on the left
        val wide = maxWidth >= 1100.dp
        Column(Modifier.fillMaxSize()) {
            TopBar(sec.title, onBack = ::stopAndBack) {
                // this page's explainer video (Group 2 pilot), full screen
                app.repo.videos["$bookId:$rowI:$secI"]?.let { v ->
                    IconButton(onClick = { speech?.stop(); videoOpen = v }) {
                        Icon(Icons.Filled.PlayCircle, "Watch video", tint = C.Accent)
                    }
                }
                val saved = store.isSaved(id)
                IconButton(onClick = { store.toggleSaved(Saved(id, sec.title, row.title)) }) {
                    Icon(
                        if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        "Bookmark", tint = if (saved) C.Accent else C.Ink,
                    )
                }
                IconButton(onClick = { store.toggleDone(id) }) {
                    val done = store.isDone(id)
                    Icon(
                        if (done) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        if (revision) "Mark as revised" else "Mark as read", tint = if (done) C.Green else C.Ink,
                    )
                }
                if (speech != null) {
                    IconButton(onClick = {
                        when {
                            !here -> play(0)
                            !pb.playing -> speech.resume()
                        }
                    }) { Icon(Icons.Outlined.Headphones, "Listen", tint = if (listening) C.Accent else C.Ink) }
                }
                Box {
                    IconButton(onClick = { sizeMenu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = C.Ink) }
                    DropdownMenu(expanded = sizeMenu, onDismissRequest = { sizeMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Larger text") },
                            leadingIcon = { Icon(Icons.Filled.Add, null) },
                            onClick = { store.changeTextScale(0.1f) },
                        )
                        DropdownMenuItem(
                            text = { Text("Smaller text") },
                            leadingIcon = { Icon(Icons.Filled.Remove, null) },
                            onClick = { store.changeTextScale(-0.1f) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (C.dark) "Light mode" else "Dark mode") },
                            leadingIcon = { Icon(if (C.dark) Icons.Filled.LightMode else Icons.Filled.DarkMode, null) },
                            onClick = { store.changeDarkMode(if (C.dark) "light" else "dark") },
                        )
                        DropdownMenuItem(
                            text = { Text("Explain simply") },
                            leadingIcon = { Icon(Icons.Outlined.Lightbulb, null) },
                            onClick = { sizeMenu = false; explain = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = {
                                sizeMenu = false
                                app.platform.share(sec.title, plainText(sec.title, sec.blocks))
                            },
                        )
                    }
                }
            }

            Row(Modifier.fillMaxSize()) {
            if (wide) {
                Column(Modifier.width(320.dp).fillMaxHeight().background(C.Surface)) {
                    Text(
                        row.title,
                        style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
                        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                    HorizontalDivider(color = C.Line)
                    TocList(row.secs, secI, isRead = { store.isDone(subsectionId(bookId, rowI, it)) }, compact = true) { i ->
                        go(Pos(rowI, i))
                        scope.launch { listState.scrollToItem(0) }
                    }
                }
                androidx.compose.material3.VerticalDivider(color = C.Line)
            }
            // APPSC Reader: markers on the selection, shown on the page
            val reader = app.repo.reader
            val onMark: ((String, Int) -> Unit)? = if (!reader) null else { text, color ->
                com.appsc.prep.data.Markers.pieces(text).forEach { piece ->
                    if (color < 0) store.clearMarks(id, piece) else store.addMark(id, piece, color, sec.title, row.title)
                }
            }
            val pageMarks = if (reader) store.marks.filter { it.page == id } else emptyList()
            androidx.compose.runtime.CompositionLocalProvider(com.appsc.prep.ui.components.LocalMarks provides pageMarks) {
            DictionaryArea({ b, r, s -> nav.read(b, r, s) }, Modifier.weight(1f).fillMaxHeight(), onMark = onMark) {
                PageList(Modifier.fillMaxSize(), state = listState, max = 880.dp) {
                    item(key = "head-$id") {
                        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                            Text(
                                row.title,
                                style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Accent, fontWeight = FontWeight.SemiBold),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            // APPSC Reader: the group of pages this one belongs to, and where it is in it
                            if (sec.group.isNotEmpty()) {
                                val inGroup = row.secs.indices.filter { row.secs[it].group == sec.group }
                                Text(
                                    "${sec.group} · ${inGroup.indexOf(secI) + 1} of ${inGroup.size}",
                                    style = TextStyle(fontSize = 13.sp, color = C.Muted),
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                sec.title,
                                style = TextStyle(fontSize = (24 * scale).sp, lineHeight = (31 * scale).sp, fontWeight = FontWeight.Bold, color = C.Strong),
                            )
                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(color = C.Line)
                            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                Text(
                                    "${book.short} · Page ${sec.page}",
                                    style = TextStyle(fontSize = 14.sp, color = C.Faint),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${(sec.wordCount / 180).coerceAtLeast(1)} min read",
                                    style = TextStyle(fontSize = 14.sp, color = C.Faint),
                                )
                            }
                            // visual notes: this topic's hand-drawn pages (a download per topic)
                            val vt = app.repo.visual[bookId to rowI]
                            val vs = app.platform.visual
                            if (vt != null && vs != null) {
                                HorizontalDivider(color = C.Line)
                                com.appsc.prep.ui.components.VisualNotesCard(vt, secI, vs) { visualAt = it }
                            }
                            if (revision && sec.blocks.isEmpty() && sec.map.isEmpty()) {
                                Text(
                                    "Nothing to revise on this page.",
                                    style = TextStyle(fontSize = 14.sp, color = C.Muted),
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                            }
                            HorizontalDivider(color = C.Line)
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    // the revision app draws the page as a mind map when it has one (tools/build_mindmap.py)
                    if (revision && sec.map.isNotEmpty()) item(key = "map-$id") {
                        com.appsc.prep.ui.components.MindMap(
                            sec.title, sec.map, scale,
                            reading = if (here) parts.getOrNull(part)?.first ?: -1 else -1,
                            onLine = { line, y -> mapLines[line] = y },
                            // listening: tap a node to read from it
                            onTap = if (listening) { line ->
                                val at = parts.indexOfFirst { it.first == line }
                                if (at >= 0) {
                                    if (here) { speech?.seek(at); speech?.resume() } else play(at)
                                }
                            } else null,
                        )
                    } else if (slides != null) item(key = "slides-$id") {
                        Button(
                            onClick = { slidesFrom = secI },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).height(64.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = C.NavyFill, contentColor = Color.White),
                        ) {
                            Text("▶  Watch slides", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        }
                    } else itemsIndexed(shown, key = { i, _ -> "$id-$i" }) { i, (orig, b) ->
                        val reading = here && parts.getOrNull(part)?.first == i
                        val vi = viewAt[i]
                        val pk = noteParts.indexOfFirst { vi in it }
                        if (noteParts.size > 1 && pk >= 0 && noteParts[pk].first == vi && (i == 0 || viewAt[i - 1] != vi)) {
                            PartHeader(
                                pk, noteParts.size, com.appsc.prep.data.NoteParts.title(viewBlocks, noteParts[pk]),
                                listening = here && partOnly == pk && pb.playing,
                                onListen = if (speech != null) { { if (here && partOnly == pk && pb.playing) speech.pause() else playPart(pk) } } else null,
                            )
                        }
                        Box(
                            Modifier
                                .padding(horizontal = 12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (reading) C.AccentSoft else Color.Transparent)
                                .then(
                                    if (listening) {
                                        Modifier.clickable {
                                            val at = parts.indexOfFirst { it.first == i }
                                            if (at < 0) return@clickable
                                            if (here && partOnly >= 0) {
                                                val lines = partLines(partOnly)
                                                if (at in lines) { speech?.seek(at - partFrom); speech?.resume() } else play(at)
                                            } else if (here) {
                                                speech?.seek(at)
                                                speech?.resume()
                                            } else play(at)
                                        }
                                    } else Modifier,
                                )
                                .padding(horizontal = 8.dp),
                        ) { BlockView(b, scale) }
                        val gapKey = UserNotes.key(id, orig)
                        if (UserNotes.isGap(b)) {
                            GapActions(
                                hasNote = store.added.containsKey(gapKey),
                                onSearch = { googleFor = gapKey to UserNotes.query(b) },
                                onAdd = { editing = gapKey to store.added[gapKey].orEmpty() },
                            )
                        }
                        // the end of a part: its MCQs
                        val lastOfPart = pk >= 0 && vi == noteParts[pk].last && (i == shown.lastIndex || viewAt[i + 1] != vi)
                        if (noteParts.size > 1 && lastOfPart) {
                            val mine = pageQs.filterIndexed { qi, _ -> qPart.getOrNull(qi) == pk }
                            val left = mine.count { !store.attempted(it.id) }
                            val wrong = mine.count { store.answers[it.id] == false }
                            PartPractice(pk, noteParts.size, mine.size, left, wrong) { mode -> nav.quiz("part", bookId, rowI, mode, sub = secI * 1000 + pk) }
                        }
                    }
                    item(key = "foot-$id") {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                            if (sec.coveredIn.isNotEmpty()) {
                                CoveredIn(sec.coveredIn) { b, r, s -> nav.read(b, r, s) }
                                Spacer(Modifier.height(16.dp))
                            }
                            // APPSC Reader: the page's harder words, tap for the simple meaning
                            if (reader) {
                                val words = remember(id) { app.repo.dictionary.hardWords(plainText(sec.title, sec.blocks)) }
                                if (words.isNotEmpty()) {
                                    Text("WORDS TO KNOW", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Green, letterSpacing = 0.8.sp))
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        words.forEach { w ->
                                            Text(
                                                w,
                                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Green),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(C.GreenSoft)
                                                    .clickable { keyTerm = w }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                }
                                if (pageMarks.isNotEmpty()) {
                                    Text(
                                        "${pageMarks.size} marker${if (pageMarks.size == 1) "" else "s"} on this page · Saved tab lists them all",
                                        style = TextStyle(fontSize = 13.sp, color = C.Muted),
                                    )
                                    Spacer(Modifier.height(16.dp))
                                }
                            }
                            // key terms of this page: tap for the meaning
                        val terms = app.repo.keyTerms[id].orEmpty()
                        if (terms.isNotEmpty()) {
                            Text("KEY TERMS", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                terms.forEach { t ->
                                    Text(
                                        t,
                                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.Accent),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(C.AccentSoft)
                                            .clickable { keyTerm = t }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                        if (sec.badges.isNotEmpty() || row.codes.isNotEmpty()) {
                                FlowRow(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Tags:", style = TextStyle(fontSize = 15.sp, color = C.Navy), modifier = Modifier.padding(top = 3.dp))
                                    sec.badges.forEach { BadgeTag(it) }
                                    row.codes.forEach { com.appsc.prep.ui.components.Tag(it) }
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                            val done = store.isDone(id)
                            Button(
                                onClick = {
                                    store.setDone(id, !done)
                                    if (!done && next != null) go(next)
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (done) C.GreenSoft else C.Accent, contentColor = if (done) C.Green else Color.White),
                            ) {
                                Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    when {
                                        done -> if (revision) "Revised ✓  (tap to undo)" else "Read ✓  (tap to undo)"
                                        next != null -> if (revision) "Mark as revised & next" else "Mark as read & next"
                                        else -> if (revision) "Mark as revised" else "Mark as read"
                                    },
                                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                            val subQs = mcq?.subQuestions(rowI, secI).orEmpty()
                            if (subQs.isNotEmpty()) {
                                // what of this subsection is not attempted, wrong or due for practice: the app's own
                                // MCQs and the past-paper questions apart, so the PYQs done can be seen
                                Spacer(Modifier.height(14.dp))
                                com.appsc.prep.ui.components.SplitPracticeCards(subQs, "This subsection's", sec.title, "sub") { k, mode ->
                                    nav.quiz(k, bookId, rowI, mode, sub = secI)
                                }
                            }
                            val qCount = app.repo.rowInfo(bookId, rowI)?.questionCount ?: 0
                            if (secI == row.secs.size - 1 && qCount > 0) {
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { nav.quiz("row", bookId, rowI) },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(
                                        "Practice all ${mcqCount(qCount)} of this section",
                                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.ExamInk),
                                    )
                                }
                            }
                            if (row.sources.isNotEmpty() && secI == row.secs.size - 1 && slides == null) {
                                Spacer(Modifier.height(16.dp))
                                SourcesBox(row.sources)
                            }
                            Spacer(Modifier.height(20.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clickable(enabled = prev != null) { prev?.let { go(it) } }
                                        .padding(vertical = 6.dp),
                                ) {
                                    if (prev != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = C.Navy)
                                            Text(if (prev.topic) "Previous topic" else "Previous", style = TextStyle(fontSize = 16.sp, color = C.Navy))
                                        }
                                        Text(
                                            prev.title,
                                            style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = C.Faint),
                                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 24.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clickable(enabled = next != null) { next?.let { go(it) } }
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.End,
                                ) {
                                    if (next != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(if (next.topic) "Next topic" else "Next", style = TextStyle(fontSize = 16.sp, color = C.Navy))
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Navy)
                                        }
                                        Text(
                                            next.title,
                                            style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = C.Faint),
                                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(end = 24.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(90.dp))
                        }
                    }
                }
            }
            } // markers
            }
        }

        // floating table-of-contents button (on a wide window the list is always on the left)
        if (!wide) Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = if (listening) 96.dp else 22.dp)
                .size(58.dp)
                .shadow(4.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(C.FabSoft)
                .clickable { tocOpen = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuOpen, "Table of content", tint = Color.White, modifier = Modifier.size(30.dp))
        }

        if (listening && speech != null) {
            PlayerBar(
                playing = pb.playing && here,
                position = if (partOnly >= 0 && here) "P${partOnly + 1} · ${pb.part + 1}/${partLines(partOnly).size}" else "${part + 1} / ${parts.size}",
                rate = store.speechRate,
                thisPageOnly = store.speechThisPageOnly,
                thisPart = partOnly >= 0 && here,
                onPlayPause = {
                    when {
                        !here -> play(0)
                        pb.playing -> speech.pause()
                        else -> speech.resume()
                    }
                },
                onPrev = { if (here) speech.seek(pb.part - 1) else play(0) },
                onNext = {
                    when {
                        here && partOnly >= 0 -> if (pb.part < partLines(partOnly).lastIndex) speech.seek(pb.part + 1) else if (partOnly < noteParts.lastIndex) playPart(partOnly + 1)
                        here && part < parts.lastIndex -> speech.seek(part + 1)
                        else -> next?.let { go(it) }
                    }
                },
                onRate = {
                    val rates = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
                    val r = rates[(rates.indexOf(store.speechRate) + 1) % rates.size]
                    store.changeSpeechRate(r)
                    speech.setRate(r)
                },
                // from one part: carry on through the page from here
                onScope = { if (partOnly >= 0 && here) play(part) else store.changeSpeechThisPageOnly(!store.speechThisPageOnly) },
                onClose = { speech.stop() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // table-of-contents drawer (subsections of this section)
        AnimatedVisibility(tocOpen, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { tocOpen = false },
            )
        }
        AnimatedVisibility(
            tocOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it },
        ) {
            Column(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.78f)
                    .background(C.Card)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Table of content", style = TextStyle(fontSize = 20.sp, color = C.Ink), modifier = Modifier.weight(1f))
                    IconButton(onClick = { tocOpen = false }) { Icon(Icons.Filled.Close, "Close", tint = C.Ink) }
                }
                Text(
                    row.title,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Muted),
                    modifier = Modifier.padding(horizontal = 20.dp),
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                HorizontalDivider(color = C.Ink, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp))
                TocList(row.secs, secI, isRead = { store.isDone(subsectionId(bookId, rowI, it)) }) { i ->
                    go(Pos(rowI, i))
                    tocOpen = false
                    scope.launch { listState.scrollToItem(0) }
                }
            }
        }

        // the visual notes viewer, over the whole screen; closing it opens the notes page it was showing
        val vt = app.repo.visual[bookId to rowI]
        val vs = app.platform.visual
        if (visualAt >= 0 && vt != null && vs != null) {
            com.appsc.prep.ui.components.VisualViewer(
                vt, row.title.substringBefore(" – ").substringBefore(" - "), row.secs.map { it.title }, visualAt, vs,
                onClose = { s -> visualAt = -1; if (s != secI && s in row.secs.indices) go(Pos(rowI, s)) },
            )
        }
    }
}

/** The section's subsections, the current one in blue and read ones ticked; [compact] for the side panel. */
/** "PART 2 OF 3" over the first block of a part, with the part's heading. */
@Composable
private fun PartHeader(k: Int, of: Int, title: String, listening: Boolean = false, onListen: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = if (k == 0) 4.dp else 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "PART ${k + 1} OF $of",
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp),
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(C.AccentSoft).padding(horizontal = 8.dp, vertical = 3.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(title, style = TextStyle(fontSize = 13.sp, color = C.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (onListen != null) {
            // listen to this part only
            Row(
                Modifier.padding(start = 8.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (listening) C.AccentFill else C.AccentSoft)
                    .clickable(onClick = onListen)
                    .semantics { contentDescription = if (listening) "Pause Part ${k + 1}" else "Listen to Part ${k + 1}" }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (listening) Icons.Filled.Pause else Icons.Outlined.Headphones, null, tint = if (listening) Color.White else C.Accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (listening) "Pause" else "Listen", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (listening) Color.White else C.Accent))
            }
        }
    }
}

/**
 * At the end of a part: practise the MCQs that come from it. The button opens the ones not attempted yet (so a
 * part left half-done picks up where it stopped); "All" and "Wrong" open every MCQ of the part or the wrong ones;
 * "Review" reads the part's attempted MCQs with their keys and explanations.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun PartPractice(k: Int, of: Int, n: Int, left: Int, wrong: Int, onPractise: (String) -> Unit) {
    val done = n > 0 && left == 0
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, if (n > 0) (if (done) C.Green else C.Accent) else C.Line, RoundedCornerShape(12.dp))
                .background(if (n > 0) (if (done) C.GreenSoft else C.AccentSoft) else C.Surface)
                .clickable(enabled = n > 0) { onPractise(if (done) "all" else "new") }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        n == 0 -> "Part ${k + 1}: no MCQs of its own"
                        done -> "Part ${k + 1} done · all $n MCQs attempted"
                        left < n -> "Practise Part ${k + 1} · $left left of $n"
                        else -> "Practise Part ${k + 1} · $n MCQ${if (n == 1) "" else "s"}"
                    },
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (n > 0) (if (done) C.Green else C.Accent) else C.Muted),
                )
                Text(
                    when {
                        done -> "Tap to practise them all again"
                        left in 1 until n -> "Only the ones you have not attempted" + if (k + 1 < of) " · then read Part ${k + 2}" else ""
                        k + 1 < of -> "Then read Part ${k + 2} below"
                        else -> "Last part of this page"
                    },
                    style = TextStyle(fontSize = 12.sp, color = C.Muted),
                )
            }
            if (n > 0) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = if (done) C.Green else C.Accent)
        }
        // the other ways in: every MCQ of the part, only the wrong ones, or the part's review (key + explanation)
        if (n > 0 && (left < n || wrong > 0)) FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            @Composable
            fun Chip(label: String, ink: Color, mode: String) = Text(
                label,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ink),
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, C.Line, RoundedCornerShape(14.dp)).background(C.Card)
                    .clickable { onPractise(mode) }.padding(horizontal = 12.dp, vertical = 6.dp),
            )
            if (!done) Chip("All $n", C.Accent, "all")
            if (wrong > 0) Chip("Wrong $wrong", C.High, "wrong")
            Chip("Review", C.Green, "review")
        }
    }
}

@Composable
private fun TocList(secs: List<Subsection>, current: Int, isRead: (Int) -> Boolean, compact: Boolean = false, onPick: (Int) -> Unit) {
    val tocState = rememberLazyListState(initialFirstVisibleItemIndex = (current - 2).coerceAtLeast(0))
    LazyColumn(state = tocState) {
        itemsIndexed(secs) { i, s ->
            if (s.empty && i != current) return@itemsIndexed
            if (s.group.isNotEmpty() && (i == 0 || secs[i - 1].group != s.group)) {
                Text(
                    s.group.uppercase(),
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = if (i == 0) 8.dp else 18.dp, bottom = 4.dp),
                )
            }
            val here = i == current
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (here && compact) C.AccentSoft else Color.Transparent)
                    .clickable { onPick(i) }
                    .padding(horizontal = 20.dp, vertical = if (compact) 10.dp else 14.dp),
            ) {
                Text(
                    "${i + 1}.  ${s.title}",
                    style = TextStyle(
                        fontSize = if (compact) 14.sp else 16.sp, lineHeight = if (compact) 20.sp else 23.sp,
                        color = if (here) C.Blue else C.Ink, fontWeight = if (here && compact) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    modifier = Modifier.weight(1f),
                )
                if (isRead(i)) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Filled.CheckCircle, null, tint = C.Green, modifier = Modifier.size(18.dp).padding(top = 3.dp))
                }
            }
            if (i < secs.size - 1) HorizontalDivider(color = if (compact) C.Line else C.Ink.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 20.dp))
        }
    }
}

@Composable
private fun SourcesBox(sources: List<String>) {
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(1.5.dp, C.Line, RoundedCornerShape(8.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Sources", style = TextStyle(fontSize = 17.sp, color = C.Navy), modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Filled.Remove else Icons.Filled.Add, null, tint = C.Navy, modifier = Modifier.size(26.dp))
        }
        if (open) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                sources.forEach {
                    Text(it, style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = C.Muted), modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}

/** Under a "Not in your sources" line: look it up on Google (inside the app), add or edit what was found. */
@Composable
private fun GapActions(hasNote: Boolean, onSearch: () -> Unit, onAdd: () -> Unit) {
    Row(Modifier.padding(start = 40.dp, end = 20.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Search Google",
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(C.AccentSoft).clickable(onClick = onSearch)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
        Text(
            if (hasNote) "Edit my note" else "Add to notes",
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Green),
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(C.GreenSoft).clickable(onClick = onAdd)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/** Type or paste what was found; it is kept on this phone and shown under the line as "Your note". */
@Composable
private fun AddNoteDialog(text: String, existing: Boolean, onSave: (String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf(text) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to notes") },
        text = {
            Column {
                Text(
                    "Paste or type what you found. It is shown, and read aloud, under this line.",
                    style = TextStyle(fontSize = 13.sp, color = C.Muted),
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onSave(value) }, enabled = value.isNotBlank()) { Text("Save") } },
        dismissButton = {
            Row {
                if (existing) androidx.compose.material3.TextButton(onClick = onDelete) { Text("Delete", color = Color(0xFFB91C1C)) }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** Pages that hold the facts this page no longer repeats (see tools/dedup_notes.py): tap to open. */
@Composable
private fun CoveredIn(refs: List<List<Int>>, open: (Int, Int, Int) -> Unit) {
    val app = LocalApp.current
    val pages by produceState(emptyList<Pair<List<Int>, String>>(), refs) {
        value = refs.mapNotNull { ref ->
            runCatching {
                val bk = app.repo.book(ref[0])
                val row = bk.rows[ref[1]]
                ref to "${bk.short} · ${row.secs[ref[2]].title}"
            }.getOrNull()
        }
    }
    if (pages.isEmpty()) return
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(C.SeeBg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text("ALSO COVERED IN", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.SeeInk, letterSpacing = 0.8.sp))
        Text(
            "Facts repeated here were kept on these pages only.",
            style = TextStyle(fontSize = 13.sp, color = C.Muted),
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
        )
        pages.forEach { (ref, label) ->
            Text(
                "→ $label",
                style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = C.SeeInk, fontWeight = FontWeight.Medium),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { open(ref[0], ref[1], ref[2]) }
                    .padding(vertical = 6.dp),
            )
        }
    }
}

private fun plainText(title: String, blocks: List<com.appsc.prep.data.Block>): String = buildString {
    appendLine(title)
    appendLine()
    for (b in blocks) {
        when (b) {
            is TextBlock -> {
                val t = b.runs.joinToString("") { it.text }
                when (b.kind) {
                    'b' -> appendLine("• $t")
                    's' -> appendLine("   – $t")
                    else -> appendLine(t)
                }
            }
            is TableBlock -> {
                (listOf(b.head) + b.rows).forEach { r ->
                    val line = r.joinToString(" | ") { c -> c.joinToString("") { it.text } }
                    if (line.isNotBlank()) appendLine(line)
                }
            }
        }
    }
}

@Composable
private fun PlayerBar(
    playing: Boolean,
    position: String,
    rate: Float,
    thisPageOnly: Boolean,
    thisPart: Boolean = false,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRate: () -> Unit,
    onScope: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .shadow(6.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(C.Card)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrev) { Icon(Icons.Filled.SkipPrevious, "Previous paragraph", tint = C.Ink) }
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(C.AccentFill).clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(28.dp))
        }
        IconButton(onClick = onNext) { Icon(Icons.Filled.SkipNext, "Next paragraph", tint = C.Ink) }
        Box(
            Modifier.clip(RoundedCornerShape(8.dp)).background(C.AccentSoft).clickable(onClick = onRate).padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text("${if (rate % 1f == 0f) rate.toInt() else rate}×", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = C.Accent))
        }
        // what happens at the end of the subsection: go on to the next one, or stop here
        Box(
            Modifier.padding(start = 6.dp).clip(RoundedCornerShape(8.dp))
                .background(if (thisPageOnly || thisPart) C.AccentFill else C.AccentSoft)
                .clickable(onClick = onScope)
                .semantics { contentDescription = if (thisPart) "Reading this part only. Tap to read on through the page" else if (thisPageOnly) "Reading this subsection only. Tap to read on through the book" else "Reading on through the book. Tap to read this subsection only" }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Text(if (thisPart) "This part" else if (thisPageOnly) "This page" else "Read on", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (thisPageOnly || thisPart) Color.White else C.Accent))
        }
        Text(
            position,
            style = TextStyle(fontSize = 13.sp, color = C.Muted),
            modifier = Modifier.weight(1f).padding(start = 10.dp),
        )
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Stop listening", tint = C.Muted) }
    }
}


/**
 * The question for "Explain simply": rewrite this page so a class 6 student understands it, with the page's text
 * (source tags out, cut at a sentence near 1,400 characters so the link stays short enough for Google).
 */
internal fun simplePrompt(title: String, text: String, limit: Int = 1400): String {
    var body = text.lines().drop(1).joinToString("\n").trim()
        .replace(Regex("""\[GK[^\]]*]"""), "")
        .replace(Regex("""\s?\((?:CDI|CDX|APP|APPCA|LENS|LENSD|CDCA|VIS|TH|IYB|APSES|SES|UPSC notes|PT365)[^()]*\)"""), "")
        .replace(Regex("""Not in your sources:[^\n]*"""), "")
        .replace(Regex("""[ \t]+"""), " ")
        .replace(Regex(""" +([.,;:])"""), "$1")
        .replace(Regex("""\n{2,}"""), "\n")
    if (body.length > limit) {
        val cut = body.lastIndexOf(". ", limit).takeIf { it > limit / 2 } ?: limit
        body = body.take(cut + 1)
    }
    return "Explain this in very simple English, as if to a class 6 student. Use short sentences and an everyday " +
        "example. Explain every difficult word. Then give 3 key points to remember for the APPSC exam.\n\n" +
        "Topic: $title\n\n$body"
}
