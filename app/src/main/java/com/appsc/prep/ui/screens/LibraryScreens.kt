package com.appsc.prep.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.Clear
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.isNotesMcq
import com.appsc.prep.data.BookInfo
import com.appsc.prep.ui.components.Card
import com.appsc.prep.ui.components.PageList
import com.appsc.prep.ui.components.PracticeCard
import com.appsc.prep.ui.components.columnsFor
import com.appsc.prep.ui.components.gridItems
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.components.ProgressLine
import com.appsc.prep.ui.components.SectionHeader
import com.appsc.prep.ui.components.SectionItem
import com.appsc.prep.ui.components.StatBox
import com.appsc.prep.ui.components.studyTime
import com.appsc.prep.data.DayLog
import androidx.compose.material.icons.outlined.Timer
import com.appsc.prep.ui.components.Tag
import com.appsc.prep.ui.components.TopBar
import com.appsc.prep.ui.theme.C

private val bookColors = listOf(
    Color(0xFF6D4C41), Color(0xFF3949AB), Color(0xFF00897B),
    Color(0xFF2E7D32), Color(0xFF8E24AA), Color(0xFFD84315),
)

/** "1 MCQ", "5 MCQs". */
fun mcqCount(n: Int): String = if (n == 1) "1 MCQ" else "$n MCQs"

@Composable
private fun bookDone(b: BookInfo): Int {
    val store = LocalApp.current.store
    return b.rows.filter { !it.hidden }.sumOf { store.doneCount(b.id, it.index, it.subsectionCount) }
}

@Composable
fun BooksScreen(nav: Nav) {
    val app = LocalApp.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Notes")
        PageList(Modifier.fillMaxSize(), max = 1180.dp) { width ->
            if (app.repo.hasMcqNotes) item(key = "notes-mode") { NotesModeSwitch() }
            // Group 2: the official APPSC syllabus, line by line, with its MCQs, PYQs and the real papers
            if (app.repo.syllabus != null) item(key = "official-syllabus") { OfficialSyllabusCard(nav) }
            if (!app.repo.reader) item(key = "tricks") { TricksCard(nav) }
            if (app.repo.exams.isNotEmpty()) {
                // APPSC Complete: the subjects of each exam on their own, Group 1 then Group 2
                app.repo.exams.forEachIndexed { ei, exam ->
                    item(key = "exam$ei") {
                        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = if (ei == 0) 16.dp else 28.dp, bottom = 6.dp)) {
                            Text(exam.title.uppercase(), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 1.sp))
                            Text(exam.sub, style = TextStyle(fontSize = 13.sp, color = C.Muted))
                        }
                    }
                    gridItems(exam.subjects.withIndex().toList(), columnsFor(width, 460.dp, 2), spacing = 0.dp) { (si, sj) ->
                        ExamSubjectCard(sj, ei, si) { nav.exam(ei, si) }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
                return@PageList
            }
            item { SectionHeader("Combined Notes G1 + G2") }
            gridItems(app.repo.index, columnsFor(width, 460.dp, 2), spacing = 0.dp) { b ->
                val done = bookDone(b)
                Card(onClick = { nav.book(b.id) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(width = 46.dp, height = 58.dp).clip(RoundedCornerShape(8.dp)).background(bookColors[(b.id - 1) % 6]),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${b.id}", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.title, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                            Text(
                                "${b.units.size} topics · ${b.rows.count { !it.hidden }} sections · ${b.pages} pages",
                                style = TextStyle(fontSize = 12.sp, color = C.Muted),
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProgressLine(done / b.subsectionTotal.coerceAtLeast(1).toFloat(), Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text("${done * 100 / b.subsectionTotal.coerceAtLeast(1)}%", style = TextStyle(fontSize = 11.sp, color = C.Muted))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** (read, total) pages of these sections. */
@Composable
private fun sectionsDone(rows: List<Pair<Int, Int>>): Pair<Int, Int> {
    val app = LocalApp.current
    var done = 0
    var total = 0
    for ((b, r) in rows.distinct()) {
        val n = app.repo.rowInfo(b, r)?.subsectionCount ?: 0
        total += n
        done += app.store.doneCount(b, r, n)
    }
    return done to total
}

@Composable
private fun ExamSubjectCard(sj: com.appsc.prep.data.ExamSubject, exam: Int, index: Int, onClick: () -> Unit) {
    val (done, total) = sectionsDone(sj.groups.flatMap { it.rows })
    Card(onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(width = 46.dp, height = 58.dp).clip(RoundedCornerShape(8.dp)).background(bookColors[(index + exam * 3) % 6]),
                contentAlignment = Alignment.Center,
            ) {
                // the exam's own number (APPSC Group 2 has only Group 2)
                Text(if (LocalApp.current.repo.exams.getOrNull(exam)?.title?.endsWith("2") == true) "G2" else "G1", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(sj.title, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                Text(sj.sub, style = TextStyle(fontSize = 12.sp, color = C.Muted), modifier = Modifier.padding(top = 2.dp))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressLine(done / total.coerceAtLeast(1).toFloat(), Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text("${done * 100 / total.coerceAtLeast(1)}%", style = TextStyle(fontSize = 11.sp, color = C.Muted))
                }
            }
        }
    }
}

/** A subject of Group 1 or Group 2: its topics or syllabus items, each expandable to its sections. */
@Composable
fun ExamSubjectScreen(exam: Int, subject: Int, nav: Nav) {
    val app = LocalApp.current
    val e = app.repo.exams[exam]
    val sj = e.subjects[subject]
    Column(Modifier.fillMaxSize()) {
        TopBar("${e.title} · ${sj.title}", onBack = nav::back)
        PageList(Modifier.fillMaxSize()) {
            item {
                Column(Modifier.padding(20.dp)) {
                    Text(e.title.uppercase(), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
                    Text(sj.title, style = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = C.Strong))
                    Text(sj.sub, style = TextStyle(fontSize = 13.sp, color = C.Muted), modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(10.dp))
                    val (done, total) = sectionsDone(sj.groups.flatMap { it.rows })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressLine(done / total.coerceAtLeast(1).toFloat(), Modifier.weight(1f))
                        Spacer(Modifier.width(10.dp))
                        Text("$done / $total", style = TextStyle(fontSize = 12.sp, color = C.Muted))
                    }
                }
                HorizontalDivider(color = C.Line)
            }
            sj.groups.forEachIndexed { gi, g ->
                item(key = "g$gi") {
                    var open by rememberSaveable { mutableStateOf(sj.groups.size == 1) }
                    val (done, total) = sectionsDone(g.rows)
                    Column {
                        Row(
                            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                if (g.code.isNotBlank()) Tag(g.code)
                                Spacer(Modifier.height(3.dp))
                                Text(if (g.code.isNotBlank() && g.title.startsWith(g.code + ":")) g.title.substringAfter(": ") else g.title, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                                Text(
                                    if (g.rows.isEmpty() && g.see.isNotEmpty()) "Covered in " + g.see.mapNotNull { (b, r) -> app.repo.rowInfo(b, r)?.title?.substringBefore(" –")?.substringBefore(";")?.let { t -> if (g.see.all { it.first == b } && sj.groups.any { gg -> gg.rows.any { it.first == b } }) t else "${app.repo.index[b - 1].short} › $t" } }.joinToString(" · ")
                                    else "${g.rows.size} sections · $done/$total ${app.doneWord}" + if (g.see.isNotEmpty()) " · more in " + g.see.mapNotNull { (b, _) -> app.repo.index.getOrNull(b - 1)?.short }.distinct().joinToString(" · ") else "",
                                    style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = C.Muted),
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = C.Muted)
                        }
                        if (open) {
                            g.rows.forEachIndexed { i, (b, ri) ->
                                val r = app.repo.rowInfo(b, ri) ?: return@forEachIndexed
                                HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 16.dp))
                                SectionItem(
                                    number = "${i + 1}",
                                    title = r.title,
                                    meta = listOfNotNull(
                                        app.repo.index[b - 1].short,
                                        r.questionCount.takeIf { it > 0 }?.let { mcqCount(it) },
                                        "${app.store.shownCount(b, ri, r.subsectionCount)} subsections",
                                    ).joinToString(" · "),
                                    priority = app.repo.planRowByRef[b to ri]?.priority ?: "",
                                    done = app.store.shownDone(b, ri, r.subsectionCount),
                                    total = app.store.shownCount(b, ri, r.subsectionCount),
                                    onClick = { nav.dayRow(b, ri, com.appsc.prep.data.ListCtx.code(exam, subject)) },
                                    onPractice = if (r.questionCount > 0) ({ nav.quiz("row", b, ri) }) else null,
                                )
                            }
                            // sections of this line that belong to another subject (read and counted there): a link each
                            g.see.forEach { (b, ri) ->
                                val r = app.repo.rowInfo(b, ri) ?: return@forEach
                                HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 16.dp))
                                Row(
                                    Modifier.fillMaxWidth().clickable { nav.row(b, ri) }.padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Covered in ${app.repo.index[b - 1].short} › ${r.title}",
                                        style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Accent),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Muted)
                                }
                            }
                        }
                        HorizontalDivider(color = C.Line)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** A book: Topics (units), each expandable to its Sections (rows). */
@Composable
fun BookScreen(id: Int, nav: Nav) {
    val app = LocalApp.current
    val b = app.repo.index[id - 1]
    Column(Modifier.fillMaxSize()) {
        TopBar(b.short, onBack = nav::back)
        PageList(Modifier.fillMaxSize()) {
            item {
                Column(Modifier.padding(20.dp)) {
                    Text(b.title, style = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = C.Strong))
                    if (id == 6) app.repo.caUpTo?.let { upTo ->
                        Text(
                            "Covers news up to $upTo" + (if (app.repo.caDownloaded) " (updated online)" else "") + " · new items sit under \"Update\" at the end of each topic page",
                            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Green, fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        app.platform.caUpdate?.let { check ->
                            var note by remember { mutableStateOf("") }
                            var busy by remember { mutableStateOf(false) }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        note = "Checking…"
                                        check(true) { r ->
                                            busy = false
                                            note = when (r) {
                                                "new" -> "New current affairs downloaded. Loading them…".also { com.appsc.prep.platform.CaUpdater.onNew?.invoke() }
                                                "same" -> "You already have the latest current affairs."
                                                else -> "Could not check. Turn on the internet and try again."
                                            }
                                        }
                                    },
                                ) { Text("Check for new current affairs") }
                            }
                            if (note.isNotEmpty()) Text(note, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Body), modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val done = bookDone(b)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressLine(done / b.subsectionTotal.coerceAtLeast(1).toFloat(), Modifier.weight(1f))
                        Spacer(Modifier.width(10.dp))
                        Text("$done / ${b.subsectionTotal}", style = TextStyle(fontSize = 12.sp, color = C.Muted))
                    }
                }
                HorizontalDivider(color = C.Line)
            }
            b.units.forEachIndexed { ui, unit ->
                item(key = "u$ui") {
                    var open by rememberSaveable { mutableStateOf(b.units.size == 1) }
                    val rows = b.rows.filter { it.unitIndex == ui && !it.hidden }
                    val total = rows.sumOf { it.subsectionCount }
                    val done = rows.sumOf { app.store.doneCount(b.id, it.index, it.subsectionCount) }
                    Column {
                        Row(
                            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("TOPIC ${ui + 1}", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.6.sp))
                                    if (unit.code.isNotBlank()) Tag(unit.code)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(unit.title, style = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                                Text(
                                    "${rows.size} sections · $done/$total ${LocalApp.current.doneWord}",
                                    style = TextStyle(fontSize = 12.sp, color = C.Muted),
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = C.Muted)
                        }
                        if (open) {
                            rows.forEachIndexed { i, r ->
                                HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 16.dp))
                                SectionItem(
                                    number = "${i + 1}",
                                    title = r.title,
                                    meta = listOfNotNull(
                                        "pp ${r.p1}-${r.p2}",
                                        r.codes.firstOrNull(),
                                        r.questionCount.takeIf { it > 0 }?.let { mcqCount(it) },
                                        "${app.store.shownCount(b.id, r.index, r.subsectionCount)} subsections",
                                    ).joinToString(" · "),
                                    priority = app.repo.planRowByRef[b.id to r.index]?.priority ?: "",
                                    done = app.store.shownDone(b.id, r.index, r.subsectionCount),
                                    total = app.store.shownCount(b.id, r.index, r.subsectionCount),
                                    onClick = { nav.row(b.id, r.index) },
                                    onPractice = if (r.questionCount > 0) ({ nav.quiz("row", b.id, r.index) }) else null,
                                )
                            }
                            val general = b.unitQuestions[ui] ?: 0
                            if (general > 0) {
                                HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 16.dp))
                                Row(
                                    Modifier.fillMaxWidth().clickable { nav.quiz("unit", b.id, ui) }.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Quiz, null, tint = C.ExamInk, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        "Topic MCQs (not tied to one section) · $general",
                                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = C.ExamInk),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Faint)
                                }
                            }
                        }
                        HorizontalDivider(color = C.Line)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun ProgressScreen(nav: Nav) {
    val app = LocalApp.current
    val store = app.store
    val books = app.repo.index
    val total = books.sumOf { it.subsectionTotal }
    val done = books.sumOf { bookDone(it) }
    val daysDone = app.repo.plan.days.count { d ->
        val (dd, tt) = dayProgress(d)
        tt > 0 && dd >= tt
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Progress")
        PageList(Modifier.fillMaxSize()) { width ->
            if (app.repo.syllabus != null) item(key = "weak-lines") {
                Card(Modifier.padding(top = 10.dp), onClick = { nav.weak() }) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Weak syllabus lines", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                        Text(
                            "The official APPSC syllabus lines where your MCQ accuracy is lowest, to practise first.",
                            style = TextStyle(fontSize = 12.sp, color = C.Muted), modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            if (!app.repo.reader) item(key = "game") {
                androidx.compose.foundation.layout.Column {
                    com.appsc.prep.ui.components.GameCard(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp))
                    com.appsc.prep.ui.components.QuestsCard(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
                }
            }
            if (!app.repo.reader) item(key = "mcq-left") { McqLeft(nav) }
            if (!app.repo.reader) item { HorizontalDivider(color = C.Line) }
            item {
                Column(Modifier.padding(20.dp)) {
                    Text("Overall", style = TextStyle(fontSize = 13.sp, color = C.Muted))
                    Text(
                        "${if (total == 0) 0 else done * 100 / total}% of notes ${app.doneWord}",
                        style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.Ink),
                    )
                    Spacer(Modifier.height(10.dp))
                    ProgressLine(if (total == 0) 0f else done / total.toFloat())
                    Spacer(Modifier.height(18.dp))
                    // answers saved before 2.8 are for PYQs, now in the MCQ app ([isNotesMcq])
                    val mine = store.answers.filterKeys(::isNotesMcq)
                    val answered = mine.size
                    val right = mine.count { it.value }
                    val boxes: List<@Composable (Modifier) -> Unit> = listOf(
                        { m -> StatBox("$done", "subsections ${app.doneWord}", Icons.Outlined.TaskAlt, m) },
                        { m -> StatBox("$daysDone / ${app.repo.plan.days.size}", "days completed", Icons.Outlined.CalendarMonth, m) },
                        { m -> StatBox("${store.streak()}", "day streak", Icons.Outlined.LocalFireDepartment, m) },
                        { m -> StatBox("${store.saved.size}", "bookmarks", Icons.Outlined.AutoStories, m) },
                    )
                    val extra: List<@Composable (Modifier) -> Unit> = if (app.repo.reader) listOf(
                        { m -> StatBox("${store.marks.size}", "markers", Icons.Outlined.Edit, m) },
                        { m -> StatBox("${(total - done).let { (it * 0.75).toInt() / 60 }} h", "reading left", Icons.Outlined.Timer, m) },
                    ) else listOf(
                        { m -> StatBox("$answered", "MCQs answered", Icons.Outlined.Quiz, m) },
                        { m -> StatBox(if (answered == 0) "–" else "${right * 100 / answered}%", "MCQ accuracy", Icons.Outlined.TaskAlt, m) },
                    )
                    // 2 a row on a phone, 3 on a wide window
                    (boxes + extra).chunked(columnsFor(width, 300.dp, 3).coerceAtLeast(2)).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { it(Modifier.weight(1f)) } }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            item {
                if (!app.repo.reader) {
                    HorizontalDivider(color = C.Line)
                    McqResults(nav)
                }
                HorizontalDivider(color = C.Line)
                StudyActivity(width)
                HorizontalDivider(color = C.Line)
                SectionHeader("By subject")
            }
            gridItems(books, columnsFor(width, 420.dp, 2), spacing = 0.dp) { b ->
                val d = bookDone(b)
                Column(
                    Modifier.fillMaxWidth().clickable { nav.book(b.id) }.padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Row {
                        Text(b.short, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.Ink), modifier = Modifier.weight(1f))
                        Text("$d / ${b.subsectionTotal}", style = TextStyle(fontSize = 13.sp, color = C.Muted))
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressLine(d / b.subsectionTotal.coerceAtLeast(1).toFloat(), color = bookColors[(b.id - 1) % 6])
                }
            }
            if (!app.repo.reader) item(key = "trophies") {
                HorizontalDivider(color = C.Line)
                SectionHeader("Badges")
                com.appsc.prep.ui.components.TrophyShelf(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp))
            }
            item { HorizontalDivider(color = C.Line); BackupCard() }
            if (!app.repo.reader) item { HorizontalDivider(color = C.Line); EditsCard() }
            if (!app.repo.reader && app.store.mcqMarks.isNotEmpty()) item { HorizontalDivider(color = C.Line); McqMarksCard() }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/**
 * How much MCQ work is done and how much is left: the whole app, then each subject (done / total, left, wrong to
 * retry), and the pace the exam date asks for. Totals show at once (from the index); the done counts once the MCQ
 * ids are read.
 */
@Composable
private fun McqLeft(nav: Nav) {
    val app = LocalApp.current
    val store = app.store
    val ids by androidx.compose.runtime.produceState<Map<Int, List<String>>?>(null) { value = app.repo.mcqIds().first }
    val books = app.repo.index
    val totals = books.associate { b -> b.id to (ids?.get(b.id)?.size ?: b.rows.sumOf { it.questionCount }) }
    val total = totals.values.sum()
    fun n(x: Int) = "%,d".format(x)
    SectionHeader("MCQs: done and left")
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
        val all = ids
        if (all == null) {
            Text("${n(total)} MCQs in the app · counting yours…", style = TextStyle(fontSize = 14.sp, color = C.Muted))
            return@Column
        }
        val done = all.mapValues { (_, l) -> l.count { store.attempted(it) } }
        val wrong = all.mapValues { (_, l) -> l.count { store.needsPractice(it) } }
        val d = done.values.sum()
        val left = total - d
        Row(verticalAlignment = Alignment.Bottom) {
            Text(n(left), style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = C.Ink))
            Text("  MCQs left", style = TextStyle(fontSize = 15.sp, color = C.Muted), modifier = Modifier.padding(bottom = 5.dp))
        }
        Text(
            "${n(d)} done of ${n(total)} · ${if (total == 0) 0 else d * 100 / total}%",
            style = TextStyle(fontSize = 14.sp, color = C.Body), modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(8.dp))
        ProgressLine(if (total == 0) 0f else d / total.toFloat(), color = C.Green)
        Spacer(Modifier.height(10.dp))
        val today = java.time.LocalDate.now()
        val (examDate, examLabel) = app.repo.plan.nextExam(today)
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, examDate).toInt()
        val doneToday = store.activity[today.toString()]?.mcqs ?: 0
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(if (days > 0) n((left + days - 1) / days) else "–", if (days > 0) "needed a day · $days days to the exam" else "a day to finish", null, Modifier.weight(1f).fillMaxHeight())
            StatBox(n(doneToday), "practised today", null, Modifier.weight(1f).fillMaxHeight())
            StatBox(n(wrong.values.sum()), "to retry: wrong or answer seen", null, Modifier.weight(1f).fillMaxHeight())
        }
        Spacer(Modifier.height(14.dp))
        Text("BY SUBJECT", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Muted, letterSpacing = 0.8.sp))
        books.forEach { b ->
            val t = totals[b.id] ?: 0
            val dn = done[b.id] ?: 0
            if (t == 0) return@forEach
            Column(Modifier.fillMaxWidth().clickable { nav.book(b.id) }.padding(vertical = 9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(b.short, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.Ink), modifier = Modifier.weight(1f))
                    Text("${n(t - dn)} left", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (dn >= t) C.Green else C.Ink))
                }
                Text(
                    "${n(dn)} done of ${n(t)}" + ((wrong[b.id] ?: 0).takeIf { it > 0 }?.let { " · ${n(it)} to retry" } ?: ""),
                    style = TextStyle(fontSize = 12.sp, color = C.Muted), modifier = Modifier.padding(top = 1.dp, bottom = 6.dp),
                )
                ProgressLine(dn / t.toFloat(), color = bookColors[(b.id - 1) % 6])
            }
        }
    }
}

/**
 * The notes MCQs split by how they were solved: right at the first try, right on a retry (after a wrong answer or
 * after seeing the answer), still wrong, and answer seen but not solved on its own yet. The last two need practice.
 */
@Composable
private fun McqResults(nav: Nav) {
    val app = LocalApp.current
    val store = app.store
    // MCQs with no official key (or deleted by APPSC): viewed, never answered, and not ones to practise
    val unscored by androidx.compose.runtime.produceState(emptySet<String>()) { value = app.repo.mcqIds().second }
    val ids = (store.answers.keys + store.seen).filter(::isNotesMcq).filter { it !in unscored }
    val first = ids.count { store.answers[it] == true && it !in store.missed && it !in store.seen }
    val retry = ids.count { store.answers[it] == true && (it in store.missed || it in store.seen) }
    val wrong = ids.count { store.answers[it] == false }
    val peeked = ids.count { it in store.seen && it !in store.answers }
    val total = first + retry + wrong + peeked
    SectionHeader("MCQ results")
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
        val parts = listOf(
            Triple("Right first time", "Solved on your own at the first try", first) to C.Green,
            Triple("Right on a retry", "Wrong earlier or answer seen, then solved", retry) to C.Accent,
            Triple("Still wrong", "Wrong on the latest try", wrong) to C.High,
            Triple("Answer seen", "Answer shown before you picked, not solved on your own yet", peeked) to C.Med,
        )
        if (total > 0) {
            Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
                parts.filter { it.first.third > 0 }.forEach { (p, color) ->
                    Box(Modifier.weight(p.third.toFloat()).fillMaxSize().background(color))
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        parts.forEach { (p, color) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.first, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.Ink))
                    Text(p.second, style = TextStyle(fontSize = 12.sp, color = C.Muted))
                }
                Text("${p.third}", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = C.Ink))
            }
        }
        val need = wrong + peeked
        if (need > 0) {
            Spacer(Modifier.height(8.dp))
            PracticeCard(
                "MCQs to practise",
                "$need questions · still wrong or answer seen",
                attempted = null,
                onStart = { nav.quiz("need", 0, 0, "practice") },
            )
        }
    }
}

/** What was done each day: MCQs practised and time on notes and on MCQs. A record only, with no targets. */
@Composable
private fun StudyActivity(width: androidx.compose.ui.unit.Dp) {
    val store = LocalApp.current.store
    val reader = LocalApp.current.repo.reader // APPSC Reader: no MCQs
    val log = store.activity
    val today = store.dayLog()
    SectionHeader("Study activity")
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text("Today", style = TextStyle(fontSize = 13.sp, color = C.Muted))
        Spacer(Modifier.height(6.dp))
        val boxes: List<@Composable (Modifier) -> Unit> = if (reader) listOf(
            { m -> StatBox(studyTime(today.notesSec), "reading today", Icons.Outlined.AutoStories, m) },
            { m -> StatBox("${store.marks.count { java.time.Instant.ofEpochMilli(it.time).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == java.time.LocalDate.now() }}", "markers today", Icons.Outlined.Edit, m) },
            { m -> StatBox("${store.streak()}", "day streak", Icons.Outlined.LocalFireDepartment, m) },
        ) else listOf(
            { m -> StatBox("${today.mcqs}", "MCQs practised", Icons.Outlined.Quiz, m) },
            { m -> StatBox(studyTime(today.notesSec), "on notes", Icons.Outlined.AutoStories, m) },
            { m -> StatBox(studyTime(today.mcqSec), "on MCQs", Icons.Outlined.Timer, m) },
        )
        boxes.chunked(columnsFor(width, 300.dp, 3).coerceAtLeast(3)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { it(Modifier.weight(1f)) } }
        }
        SpentOn(java.time.LocalDate.now(), "Where today's time went")
        val days = log.filterValues { !it.empty }.toSortedMap(reverseOrder())
        if (days.isNotEmpty()) {
            val all = days.values.fold(DayLog()) { a, b -> a + b }
            Spacer(Modifier.height(10.dp))
            Text(
                if (reader) "All days: ${studyTime(all.notesSec)} reading" else
                    "All days: ${all.mcqs} MCQs · ${studyTime(all.totalSec)} in the app (notes ${studyTime(all.notesSec)}, MCQs ${studyTime(all.mcqSec)})",
                style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = C.Body),
            )
            Spacer(Modifier.height(12.dp))
            if (reader) ActivityRow("Day", "", "Reading", "", "Total", header = true)
            else ActivityRow("Day", "MCQs", "Notes", "MCQ time", "Total", header = true)
            var open by rememberSaveable { mutableStateOf<String?>(null) }
            days.entries.take(30).forEach { (d, l) ->
                val day = runCatching { java.time.LocalDate.parse(d) }.getOrNull()
                val date = day?.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM")) ?: d
                // tap a day: what its time went on
                ActivityRow(date, if (reader) "" else "${l.mcqs}", studyTime(l.notesSec), if (reader) "" else studyTime(l.mcqSec), studyTime(l.totalSec), open = open == d) {
                    open = if (open == d) null else d
                }
                if (open == d && day != null) SpentOn(day, null)
            }
            if (days.size > 30) {
                Text("Showing the last 30 days.", style = TextStyle(fontSize = 12.sp, color = C.Muted), modifier = Modifier.padding(top = 6.dp))
            }
        }
        Text(
            if (reader) "Time counts while you read notes (or listen to them); it pauses after 5 minutes without use." else
                "Time counts while you read notes (or listen to them) and practise MCQs; it pauses after 5 minutes without use.",
            style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, color = C.Muted),
            modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
        )
    }
}

/** What a day's study time went on: each notes page and each MCQ practice, longest first. */
@Composable
private fun SpentOn(day: java.time.LocalDate, title: String?) {
    val app = LocalApp.current
    val spent = app.store.spentOn(day).filterValues { it.sec >= 60 || it.mcqs > 0 }
    if (spent.isEmpty()) return
    // page titles need the books they are in
    val books = spent.keys.mapNotNull { it.split(':').getOrNull(if (it.startsWith("n:")) 1 else 2)?.toIntOrNull() }.toSet()
    val loaded by androidx.compose.runtime.produceState(emptyMap<Int, com.appsc.prep.data.Book>(), books) {
        value = books.filter { it in 1..6 }.associateWith { runCatching { app.repo.book(it) }.getOrNull() }.filterValues { it != null }.mapValues { it.value!! }
    }
    fun rowTitle(b: Int, r: Int) = app.repo.rowInfo(b, r)?.title ?: loaded[b]?.rows?.getOrNull(r)?.title ?: "Section"
    fun secTitle(b: Int, r: Int, s: Int) = loaded[b]?.rows?.getOrNull(r)?.secs?.getOrNull(s)?.title
    fun label(key: String): Pair<String, String?> {
        val p = key.split(':')
        val n = p.drop(1).map { it.toIntOrNull() }
        return if (p[0] == "n") {
            val (b, r, s) = Triple(n.getOrNull(0) ?: 0, n.getOrNull(1) ?: 0, n.getOrNull(2) ?: 0)
            (secTitle(b, r, s) ?: "Page ${s + 1}") to rowTitle(b, r)
        } else {
            val kind = p.getOrNull(1)
            val b = p.getOrNull(2)?.toIntOrNull() ?: 0
            val i = p.getOrNull(3)?.toIntOrNull() ?: 0
            val s = p.getOrNull(4)?.toIntOrNull() ?: -1
            when (kind) {
                "sub" -> (if (s < 0) "Section-wide MCQs" else secTitle(b, i, s) ?: "Subsection ${s + 1}") to rowTitle(b, i)
                "row" -> rowTitle(b, i) to "All MCQs of this section"
                "unit" -> (app.repo.index.getOrNull(b - 1)?.units?.getOrNull(i)?.title ?: "Unit") to "Unit MCQs"
                "day" -> "Day $i MCQs" to "Study plan"
                "need" -> "MCQs to practise" to "All subjects"
                else -> "MCQ practice" to null
            }
        }
    }
    val notes = spent.filterKeys { it.startsWith("n:") }.entries.sortedByDescending { it.value.sec }
    val mcqs = spent.filterKeys { it.startsWith("q:") }.entries.sortedByDescending { it.value.sec }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
        if (title != null) Text(title, style = TextStyle(fontSize = 13.sp, color = C.Muted), modifier = Modifier.padding(bottom = 4.dp))
        @Composable
        fun group(name: String, items: List<Map.Entry<String, com.appsc.prep.data.Spent>>, icon: androidx.compose.ui.graphics.vector.ImageVector) {
            if (items.isEmpty()) return
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                Icon(icon, null, tint = C.Accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(name, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent))
            }
            items.forEach { (k, v) ->
                val (main, under) = label(k)
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(main, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Ink), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (under != null) Text(under, style = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, color = C.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        studyTime(v.sec) + if (v.mcqs > 0) " · ${mcqCount(v.mcqs)}" else "",
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Ink),
                    )
                }
            }
        }
        group("Notes", notes, Icons.Outlined.AutoStories)
        group("MCQs", mcqs, Icons.Outlined.Quiz)
    }
}

@Composable
private fun ActivityRow(
    day: String, mcqs: String, notes: String, mcqTime: String, total: String, header: Boolean = false,
    open: Boolean = false, onClick: (() -> Unit)? = null,
) {
    val style = TextStyle(fontSize = 13.sp, fontWeight = if (header || open) FontWeight.SemiBold else FontWeight.Normal, color = if (header) C.Muted else C.Ink)
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1.6f), verticalAlignment = Alignment.CenterVertically) {
            Text(day, style = style)
            if (onClick != null) Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (open) "Hide" else "Show what the time went on", tint = C.Muted, modifier = Modifier.size(18.dp))
        }
        for (v in listOf(mcqs, notes, mcqTime, total)) {
            Text(v, style = style, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
    if (header) HorizontalDivider(color = C.Line)
}

@Composable
fun SavedScreen(nav: Nav) {
    val app = LocalApp.current
    val saved = app.store.saved
    // APPSC Reader: bookmarks and markers
    var showMarks by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Saved")
        if (app.repo.reader) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Bookmarks (${saved.size})", true to "Markers (${app.store.marks.size})").forEach { (m, label) ->
                    Text(
                        label,
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (showMarks == m) Color.White else C.Accent),
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(if (showMarks == m) C.AccentFill else C.AccentSoft)
                            .clickable { showMarks = m }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            if (showMarks) {
                MarkersList(nav)
                return@Column
            }
        }
        if (saved.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Bookmark, null, tint = C.Line, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("No bookmarks yet", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                Text(
                    "Use the bookmark icon while reading to save a subsection here.",
                    style = TextStyle(fontSize = 14.sp, color = C.Muted),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            return@Column
        }
        PageList(Modifier.fillMaxSize()) {
            items(saved, key = { it.id }) { s ->
                val p = s.id.split(':').map { it.toInt() }
                Row(
                    Modifier.fillMaxWidth().clickable { nav.read(p[0], p[1], p[2]) }.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, color = C.Ink))
                        Text(
                            "${app.repo.index[p[0] - 1].short} · ${s.rowTitle}",
                            style = TextStyle(fontSize = 12.sp, color = C.Muted),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Faint)
                }
                HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 20.dp))
            }
        }
    }
}

/** APPSC Reader: every marker, newest first, filtered by colour; tap to open its page. */
@Composable
private fun MarkersList(nav: Nav) {
    val app = LocalApp.current
    val store = app.store
    var pen by remember { mutableStateOf(-1) }
    val pens = com.appsc.prep.data.Markers.pens
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (listOf(-1) + pens.indices).forEach { i ->
            val n = if (i < 0) store.marks.size else store.marks.count { it.color == i }
            Text(
                if (i < 0) "All $n" else "${pens[i].use} $n",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (i < 0) C.Ink else pens[i].ink),
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
                    .background(if (i < 0) C.Surface else pens[i].fill)
                    .border(if (pen == i) 2.dp else 0.dp, if (pen == i) C.Ink else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { pen = i }.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
    val shown = store.marks.filter { pen < 0 || it.color == pen }
    if (shown.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No markers yet", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
            Text(
                "While reading, select some words and tap a colour: yellow for a key line, green for dates and numbers, " +
                    "pink for something confusing, blue to revise again.",
                style = TextStyle(fontSize = 14.sp, color = C.Muted),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        return
    }
    PageList(Modifier.fillMaxSize()) {
        items(shown, key = { "${it.page}|${it.text}" }) { m ->
            val p = m.page.split(':').map { it.toInt() }
            Row(
                Modifier.fillMaxWidth().clickable { nav.read(p[0], p[1], p[2]) }.padding(start = 20.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        m.text,
                        style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = C.Ink, background = pens[m.color.coerceIn(0, pens.size - 1)].fill),
                    )
                    Text(
                        "${app.repo.index[p[0] - 1].short} · ${m.title}",
                        style = TextStyle(fontSize = 12.sp, color = C.Muted),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                androidx.compose.material3.IconButton(onClick = { store.removeMark(m) }) {
                    Icon(androidx.compose.material.icons.Icons.Filled.Clear, "Remove marker", tint = C.Faint)
                }
            }
            HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 20.dp))
        }
    }
}

/** The MCQs the reader corrected (the pencil on the quiz screen): how many, and sending them on as one file. */
@Composable
private fun EditsCard() {
    val app = LocalApp.current
    val store = app.store
    var message by remember { mutableStateOf<String?>(null) }
    val save = app.platform.rememberSaveFile { ok -> message = if (ok) "Corrections saved." else "Not saved." }
    val n = store.edits.size
    Column(Modifier.padding(20.dp)) {
        Text("MCQ corrections", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
        Spacer(Modifier.height(6.dp))
        Text(
            "Found a wrong key or broken text? Tap the pencil at the top right of any MCQ to fix its answer, question, " +
                "options or explanation. Your fixes show at once and are kept in your backups. " +
                if (n == 0) "You have not corrected any MCQ yet." else "You have corrected $n MCQ${if (n == 1) "" else "s"}: share them to have them made in the app for good.",
            style = TextStyle(fontSize = 14.sp, color = C.Body),
        )
        if (n > 0) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.Button(
                    onClick = { app.platform.share("MCQ corrections", store.editsExport()) },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
                    modifier = Modifier.weight(1f),
                ) { Text("Share") }
                if (save != null) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { save("${app.repo.appName.replace(' ', '-')}-mcq-corrections-${java.time.LocalDate.now()}.json", store.editsExport()) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Save as file") }
                }
            }
        }
        message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = TextStyle(fontSize = 14.sp, color = C.Green))
        }
    }
}

/** The MCQ markers: how many MCQs carry them, and one button to take them all off (after a check). */
@Composable
private fun McqMarksCard() {
    val store = LocalApp.current.store
    var ask by remember { mutableStateOf(false) }
    val n = store.mcqMarks.size
    Column(Modifier.padding(20.dp)) {
        Text("MCQ markers", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
        Spacer(Modifier.height(6.dp))
        Text(
            "$n MCQ${if (n == 1) "" else "s"} marked. Marks show in practice and in Review all; take one MCQ's off with " +
                "\"Clear marks\" above its question.",
            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Muted),
        )
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.OutlinedButton(onClick = { ask = true }, shape = RoundedCornerShape(12.dp)) {
            Text("Clear all markers", color = C.High)
        }
    }
    if (ask) androidx.compose.material3.AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("Clear all MCQ markers?") },
        text = { Text("The marks on all $n MCQs are taken off. This cannot be undone.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { store.clearAllMcqMarks(); ask = false }) { Text("Clear all", color = C.High) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { ask = false }) { Text("Keep them") } },
    )
}

/** Save everything kept on this device to a file, and bring it back on a new phone or after reinstalling. */
@Composable
private fun BackupCard() {
    val app = LocalApp.current
    val store = app.store
    var message by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // text, is a problem
    val save = app.platform.rememberSaveFile { ok ->
        if (ok) store.backedUp()
        message = if (ok) "Backup saved. Keep the file somewhere safe (Drive, WhatsApp to yourself, email)." to false
        else "Backup not saved." to true
    }
    val open = app.platform.rememberOpenFile { text ->
        message = when (text) {
            null -> "No file opened." to true
            else -> runCatching { store.restore(text, app.repo.idMoves, app.repo.noteMoves, app.repo.mcqLinks).also { store.carryMerged(app.repo.merged); store.carryUnmerged(app.repo.unmerged) } }.fold(
                { r -> "Restored: ${r.read} pages ${app.doneWord}, ${r.saved} bookmarks, ${r.answers} MCQ answers, ${r.notes} own notes." to false },
                { (it.message ?: "Could not read this file.") to true },
            )
        }
    }
    if (save == null || open == null) return
    Column(Modifier.padding(20.dp)) {
        Text("Backup", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
        Spacer(Modifier.height(6.dp))
        Text(
            "Your read marks, bookmarks, MCQ answers and own notes are kept only on this device. Save a backup file " +
                "so you never lose them; restore it after reinstalling or on a new phone. Restoring adds to what is here - nothing is deleted.",
            style = TextStyle(fontSize = 14.sp, color = C.Body),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Last backup: " + (store.lastBackup?.let { java.time.LocalDate.parse(it).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy")) } ?: "never"),
            style = TextStyle(fontSize = 13.sp, color = if (store.lastBackup == null) C.High else C.Muted),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.Button(
                onClick = { save("${app.repo.appName.replace(' ', '-')}-backup-${java.time.LocalDate.now()}.json", store.backup()) },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.Green),
                modifier = Modifier.weight(1f),
            ) { Text("Back up now") }
            androidx.compose.material3.OutlinedButton(onClick = { open() }, modifier = Modifier.weight(1f)) { Text("Restore") }
        }
        message?.let { (text, bad) ->
            Spacer(Modifier.height(10.dp))
            Text(text, style = TextStyle(fontSize = 14.sp, color = if (bad) C.High else C.Green))
        }
    }
}

/**
 * APPSC Complete: which notes to read. MCQ notes: only what the MCQs test, page by page (the active notes);
 * full notes: everything, kept whole. Same pages either way, so marks, saved pages and links carry over.
 */
@Composable
private fun NotesModeSwitch() {
    val app = LocalApp.current
    val on = app.store.mcqNotes
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Chip).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(true to "MCQ notes", false to "Full notes").forEach { (mode, label) ->
                val sel = on == mode
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (sel) C.Card else C.Chip)
                        .clickable { app.store.useMcqNotes(mode); app.repo.mcqNotes = mode; app.store.skip = app.repo.emptyPages(mode) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = TextStyle(fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = if (sel) C.Accent else C.Muted))
                }
            }
        }
        Text(
            if (on) "Only the facts your MCQs test, as short bullets. The full notes are kept: switch any time."
            else "Everything, as it was. Switch to MCQ notes for just what the MCQs test.",
            style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, color = C.Muted),
            modifier = Modifier.padding(top = 6.dp, start = 4.dp),
        )
    }
}


/** Group 2: the way into the official syllabus (SyllabusScreen). */
@Composable
private fun OfficialSyllabusCard(nav: Nav) {
    val syl = LocalApp.current.repo.syllabus ?: return
    Card(Modifier.padding(top = 12.dp), onClick = { nav.syllabus() }) {
        Column(Modifier.padding(16.dp)) {
            Text("OFFICIAL APPSC SYLLABUS", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 1.sp))
            Text(
                "Prelims and Mains, line by line as APPSC wrote it (${syl.leaves.size} lines)",
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.Ink), modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                "Each line's notes, MCQs and PYQs, how often Group 2 asked it, and your accuracy" +
                    if (syl.papers.isNotEmpty()) " · the official ${syl.papers.size} papers" else "",
                style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, color = C.Muted), modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
