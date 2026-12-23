package com.appsc.prep.ui.screens

import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.Book
import com.appsc.prep.data.subsectionId
import com.appsc.prep.ui.components.DoneIcon
import com.appsc.prep.ui.components.PageList
import com.appsc.prep.ui.components.Loading
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.components.PracticeCard
import com.appsc.prep.ui.components.practiceSets
import com.appsc.prep.ui.components.PriorityTag
import com.appsc.prep.ui.components.ProgressLine
import com.appsc.prep.ui.components.SectionHeader
import com.appsc.prep.ui.components.Tag
import com.appsc.prep.ui.components.TopBar
import com.appsc.prep.ui.components.annotated
import com.appsc.prep.ui.theme.C

@Composable
fun rememberBook(id: Int): Book? {
    val app = LocalApp.current
    val book by produceState(app.repo.cachedBook(id), id) { value = app.repo.book(id) }
    return book
}

/** A syllabus row: its subsections (■ headings) with read state. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionScreen(bookId: Int, rowIndex: Int, nav: Nav, day: Int = 0) {
    val app = LocalApp.current
    val info = app.repo.rowInfo(bookId, rowIndex)
    val book = rememberBook(bookId)
    val mcq by produceState(app.repo.cachedMcq(bookId), bookId) { value = app.repo.mcq(bookId) }
    Column(Modifier.fillMaxSize()) {
        TopBar(app.repo.index.getOrNull(bookId - 1)?.short ?: "Section", onBack = nav::back)
        if (book == null) {
            Loading()
            return@Column
        }
        val row = book.rows[rowIndex]
        val unit = book.units.getOrNull(row.unitIndex)
        val planRow = app.repo.planRowByRef[bookId to rowIndex]
        // APPSC Complete / One-liners: the one-pager's boxes count; the topic's full notes after them are extra
        val core = row.secs.count { !it.full }
        // pages with nothing the MCQs ask are left out (APPSC Complete)
        val shown = (0 until core).filter { !row.secs[it].empty }
        val done = shown.count { app.store.isDone(subsectionId(bookId, rowIndex, it)) }
        val firstUnread = shown.firstOrNull { !app.store.isDone(subsectionId(bookId, rowIndex, it)) } ?: shown.firstOrNull() ?: 0
        // Group 2: the section's short revision notes, shown first; one tap for the full notes (pages)
        val short by produceState<List<com.appsc.prep.data.Block>?>(null, bookId, rowIndex) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { app.repo.shortNotes["$bookId:$rowIndex"] }
        }
        val shortMode = short != null && app.store.shortNotes
        // the short notes as shown: Current Affairs gets the news downloaded since the app was built at the end
        val shortBlocks = remember(short, bookId, rowIndex) { short.orEmpty() + if (bookId == 6) app.repo.caAddedBlocks(rowIndex) else emptyList() }
        val speech = app.platform.speech
        val pb = speech?.playback?.value
        val shortId = "short:$bookId:$rowIndex"
        val readingShort = pb?.active == true && pb.pageId == shortId
        val shortParts = remember(shortBlocks) {
            app.repo.abbreviations
            app.repo.checkedAcronyms
            com.appsc.prep.data.SpeechText.parts(row.title, shortBlocks, bookId, row.title)
        }
        val readingBlock = if (readingShort) shortParts.getOrNull(pb!!.part)?.first ?: -1 else -1
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        androidx.compose.runtime.LaunchedEffect(readingBlock) { if (readingBlock >= 0) runCatching { listState.animateScrollToItem(1 + readingBlock) } }
        PageList(Modifier.fillMaxSize(), state = listState) {
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    if (unit != null) {
                        Text(
                            listOf(unit.code, unit.title).filter { it.isNotBlank() }.joinToString(" · "),
                            style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = C.Accent, fontWeight = FontWeight.SemiBold),
                            maxLines = 2,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        row.title,
                        style = TextStyle(fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = C.Strong),
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PriorityTag(planRow?.priority ?: "")
                        row.codes.forEach { Tag(it) }
                        if (row.tag.isNotBlank()) Tag(row.tag, C.AccentSoft, C.Accent)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        listOfNotNull(
                            "Book ${row.book} · pp ${row.p1}-${row.p2}",
                            row.pyq.takeIf { it.isNotBlank() }?.let { "Asked in past papers: $it" },
                        ).joinToString("   ·   "),
                        style = TextStyle(fontSize = 13.sp, color = C.Muted),
                    )
                    row.sub.forEach {
                        Text(it, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Muted), modifier = Modifier.padding(top = 4.dp))
                    }
                    row.see.forEach {
                        Text(
                            annotated(it, base = C.SeeInk, strong = C.SeeInk),
                            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressLine(if (shown.isEmpty()) 0f else done / shown.size.toFloat(), Modifier.weight(1f))
                        Spacer(Modifier.width(10.dp))
                        Text("$done / ${shown.size} ${LocalApp.current.doneWord}", style = TextStyle(fontSize = 12.sp, color = C.Muted))
                    }
                    if (short != null) {
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).clip(RoundedCornerShape(10.dp)).border(1.dp, C.Accent, RoundedCornerShape(10.dp))) {
                            val words = remember(short) {
                                short!!.sumOf { b ->
                                    when (b) {
                                        is com.appsc.prep.data.TextBlock -> b.runs.sumOf { r -> r.text.split(' ').size }
                                        is com.appsc.prep.data.TableBlock -> (b.rows + listOf(b.head)).sumOf { row -> row.sumOf { c -> c.sumOf { r -> r.text.split(' ').size } } }
                                    }
                                }
                            }
                            listOf(true to "Short notes · ${(words / 180).coerceAtLeast(1)} min", false to "Full notes · ${shown.size} pages").forEach { (on, label) ->
                                val sel = app.store.shortNotes == on
                                Box(
                                    Modifier.weight(1f).fillMaxHeight().background(if (sel) C.AccentFill else C.Card)
                                        .clickable { app.store.changeShortNotes(on) }.padding(vertical = 10.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text(label, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (sel) Color.White else C.Accent), maxLines = 1) }
                            }
                        }
                    }
                    if (shortMode && speech != null) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                when {
                                    !readingShort -> speech.play(com.appsc.prep.ui.components.SpeechPage(shortId, row.title, shortParts.map { it.second }), 0, app.store.speechRate) { null }
                                    pb?.playing == true -> speech.pause()
                                    else -> speech.resume()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (readingShort) C.Green else C.Accent),
                        ) {
                            Text(
                                when { !readingShort -> "🎧  Listen to the short notes"; pb?.playing == true -> "❚❚  Pause"; else -> "▶  Resume" },
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                        if (readingShort) Text(
                            "Stop", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.High),
                            modifier = Modifier.padding(top = 6.dp).clickable { speech.stop() },
                        )
                    }
                    if (!shortMode) Spacer(Modifier.height(14.dp))
                    if (!shortMode) Button(
                        onClick = { (if (day != 0) nav.dayRead(bookId, rowIndex, firstUnread, day) else nav.read(bookId, rowIndex, firstUnread)) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
                    ) {
                        Text(
                            when {
                                done == 0 -> "Start reading"
                                done >= core -> "Read again"
                                else -> "Continue reading"
                            },
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    val qCount = info?.questionCount ?: 0
                    if (qCount > 0) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { nav.quiz("row", bookId, rowIndex) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Quiz, null, tint = C.ExamInk, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Practice section MCQs ($qCount)",
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.ExamInk),
                            )
                        }
                    }
                }
                HorizontalDivider(color = C.Line)
                if (!shortMode) SectionHeader(if (app.repo.reader) "Full notes · ${shown.size} pages" else "Subsections (${shown.size})")
            }
            if (shortMode) {
                val blocks = shortBlocks
                items(blocks.size) { k ->
                    // the block being read aloud is highlighted, like the line in the notes reader
                    Column(
                        Modifier.padding(horizontal = 14.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (k == readingBlock) C.soft(Color(0xFFFFE9A8)) else Color.Transparent)
                            // listening: a tap on a block reads from it, as in the notes reader
                            .then(if (readingShort) Modifier.clickable { shortParts.indexOfFirst { it.first == k }.takeIf { it >= 0 }?.let { speech?.seek(it) } } else Modifier)
                            .padding(horizontal = 6.dp),
                    ) { com.appsc.prep.ui.components.BlockView(blocks[k], app.store.textScale) }
                }
                item {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                        val allDone = shown.isNotEmpty() && done >= shown.size
                        Button(
                            onClick = { shown.forEach { app.store.setDone(subsectionId(bookId, rowIndex, it), !allDone) } },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (allDone) C.Green else C.Accent),
                        ) { Text(if (allDone) "✓ Section revised" else "Mark this section revised", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { app.store.changeShortNotes(false) },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) { Text("Open the full notes (${shown.size} pages)", style = TextStyle(fontSize = 14.sp, color = C.Accent)) }
                    }
                    HorizontalDivider(color = C.Line)
                }
            }
            if (!shortMode) itemsIndexed(row.secs) { i, s ->
                if (s.empty) return@itemsIndexed
                Column {
                    val id = subsectionId(bookId, rowIndex, i)
                    if (i == core && s.full) SectionHeader("Full notes (${row.secs.size - core})")
                    // APPSC Reader: a heading over each group of pages
                    if (s.group.isNotEmpty() && (i == 0 || row.secs[i - 1].group != s.group)) {
                        Text(
                            s.group,
                            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = C.Accent),
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = if (i == 0) 4.dp else 18.dp, bottom = 2.dp),
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { (if (day != 0) nav.dayRead(bookId, rowIndex, i, day) else nav.read(bookId, rowIndex, i)) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${if (s.full) i - core + 1 else shown.indexOf(i) + 1}.",
                            style = TextStyle(fontSize = 15.sp, color = C.Muted),
                            modifier = Modifier.width(30.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                s.title,
                                style = TextStyle(
                                    fontSize = 15.sp, lineHeight = 21.sp, color = C.Ink,
                                    fontWeight = if (s.universal) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                            )
                            val subQs = mcq?.subQuestions(rowIndex, i).orEmpty()
                            val subIds = subQs.map { it.id }
                            val subQ = subIds.size
                            val subSets = practiceSets(subQs, app.store.answers, app.store.seen)
                            if (s.badges.isNotEmpty() || subQ > 0) {
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    s.badges.forEach { BadgeTag(it) }
                                    if (subQ > 0) {
                                        Tag(
                                            "Practice ${mcqCount(subQ)}",
                                            C.ExamBg, C.ExamInk,
                                            modifier = Modifier.clickable { nav.quiz("sub", bookId, rowIndex, sub = i) },
                                        )
                                        // what is left of it: not attempted, and answered wrong
                                        if (subSets.unattempted in 1 until subQ) {
                                            Tag("${subSets.unattempted} left", modifier = Modifier.clickable { nav.quiz("sub", bookId, rowIndex, "new", sub = i) })
                                        }
                                        if (subSets.wrong > 0) {
                                            Tag("${subSets.wrong} wrong", C.HighSoft, C.High, modifier = Modifier.clickable { nav.quiz("sub", bookId, rowIndex, "wrong", sub = i) })
                                        }
                                        // finished ones: their keys and explanations, without answering again
                                        val fin = subQ - subSets.unattempted
                                        if (subQ > 0) {
                                            Tag(
                                                if (fin == subQ) "✓ Finished" else "Review all",
                                                C.GreenSoft, C.Green,
                                                modifier = Modifier.clickable { nav.quiz("sub", bookId, rowIndex, "review", sub = i) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        DoneIcon(app.store.isDone(id))
                    }
                    HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 50.dp))
                }
            }
            val otherQ = mcq?.subCount(rowIndex, -1) ?: 0
            if (otherQ > 0) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { nav.quiz("sub", bookId, rowIndex, sub = -1) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Quiz, null, tint = C.ExamInk, modifier = Modifier.width(30.dp).size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Other MCQs of this section",
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.Ink),
                            )
                            Text(
                                "Filed under this section but not matched to one subsection",
                                style = TextStyle(fontSize = 12.sp, color = C.Muted),
                            )
                        }
                        Tag("Practice ${mcqCount(otherQ)}", C.ExamBg, C.ExamInk)
                    }
                    HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 50.dp))
                }
            }
            if ((info?.questionCount ?: 0) > 0) {
                item {
                    SectionHeader("Practice after reading")
                    // one card: all of the section's MCQs, or only the app's / the PYQs, of any one paper pattern
                    mcq?.rows?.get(rowIndex)?.let { qs ->
                        com.appsc.prep.ui.components.SplitPracticeCards(qs, "Section", info!!.title, "row") { k, mode ->
                            nav.quiz(k, bookId, rowIndex, mode)
                        }
                    }
                }
            }
            // on to the next topic (or back) without going back to the list: opened from a plan day, through the
            // plan's days (the day's next topic, then the next day's); otherwise through the subject
            item {
                val plan = app.repo.plan.days
                val (prev, next) = androidx.compose.runtime.remember(bookId, rowIndex, day) {
                    val seq = plan.filter { it.n >= 1 }.flatMap { d -> d.rows.map { Triple(d.n, it.book, it.row) } }
                    val at = seq.indexOfFirst { it.first == day && it.second == bookId && it.third == rowIndex }
                    fun step(t: Triple<Int, Int, Int>?, word: String): NavStep? = t?.let { (d, b, r) ->
                        NavStep(b, r, d, if (d == day) "$word topic" else "$word: Day $d", app.repo.rowInfo(b, r)?.title ?: "")
                    }
                    val list = com.appsc.prep.data.ListCtx.of(day)?.let { app.repo.listRows(it) }
                    val li = list?.indexOf(bookId to rowIndex) ?: -1
                    fun listStep(p: Pair<Int, Int>?, word: String) = p?.let { (b, r) -> NavStep(b, r, day, "$word section", app.repo.rowInfo(b, r)?.title ?: "") }
                    if (day > 0 && at >= 0) step(seq.getOrNull(at - 1), "Previous") to step(seq.getOrNull(at + 1), "Next")
                    // opened from a Group 2 subject list: through that list, whichever book each section lives in
                    else if (list != null && li >= 0) listStep(list.getOrNull(li - 1), "Previous") to listStep(list.getOrNull(li + 1), "Next")
                    else {
                        // the nearest listed topic that way: hidden topics (left out of Group 2) are skipped
                        fun near(from: Int, d: Int): NavStep? {
                            var r = from
                            while (r in book.rows.indices) {
                                val x = book.rows[r]
                                if (app.repo.rowInfo(bookId, r)?.hidden != true) return NavStep(bookId, r, 0, "", x.title)
                                r += d
                            }
                            return null
                        }
                        near(rowIndex - 1, -1)?.copy(label = "Previous section") to near(rowIndex + 1, 1)?.copy(label = "Next section")
                    }
                }
                val go = { s: NavStep -> if (s.day != 0) nav.dayRow(s.book, s.row, s.day) else nav.row(s.book, s.row) }
                if (prev != null || next != null) {
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (prev != null) {
                            OutlinedButton(
                                onClick = { go(prev) },
                                modifier = Modifier.weight(1f).height(64.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
                                    Text("← ${prev.label}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent))
                                    Text(prev.title, style = TextStyle(fontSize = 12.sp, color = C.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (next != null) {
                            Button(
                                onClick = { go(next) },
                                modifier = Modifier.weight(1f).height(64.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
                            ) {
                                Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                                    Text("${next.label} →", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White))
                                    Text(next.title, style = TextStyle(fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
fun BadgeTag(badge: String) = when (badge) {
    "APPSC" -> Tag("APPSC", C.ExamBg, C.ExamInk)
    "GROUP-II" -> Tag("Group-II", C.GreenSoft, C.Green)
    else -> Tag(badge.replaceFirstChar { it.uppercase() })
}

/** Where a topic's Next / Previous button goes: [day] > 0 keeps the reader inside the plan's day order. */
private data class NavStep(val book: Int, val row: Int, val day: Int, val label: String, val title: String)
