package com.appsc.prep.ui.screens

import com.appsc.prep.ui.components.studyTime
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.PlanDay
import com.appsc.prep.data.PlanRow
import com.appsc.prep.ui.components.Card
import com.appsc.prep.ui.components.PageList
import com.appsc.prep.ui.components.gridItems
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.components.PracticeCard
import com.appsc.prep.ui.components.practiceSets
import com.appsc.prep.ui.components.ProgressLine
import com.appsc.prep.ui.components.SectionHeader
import com.appsc.prep.ui.components.SectionItem
import com.appsc.prep.ui.components.Tag
import com.appsc.prep.ui.components.TopBar
import com.appsc.prep.ui.theme.C
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

interface Nav {
    fun quiz(kind: String, book: Int, index: Int, mode: String = "new", sub: Int = -1)
    /** APPSC Complete: a subject of Group 1 or Group 2 (Repository.exams). */
    fun exam(exam: Int, subject: Int) {}
    fun day(n: Int)
    fun row(book: Int, row: Int)
    /** A topic opened from plan day [day]: its Next / Previous go through the plan's days, not the subject. */
    fun dayRow(book: Int, row: Int, day: Int) = row(book, row)
    fun read(book: Int, row: Int, sec: Int)
    /** A page read from plan day [day]: Next / Previous at a topic's end go to the day's next topic, not the book's.
     *  [sec] -1 = the topic's first page, -2 = its last. */
    fun dayRead(book: Int, row: Int, sec: Int, day: Int) = read(book, row, maxOf(sec, 0))
    fun book(id: Int)
    fun back()
    /** Group 2: the official syllabus, one of its subjects, one leaf (index in Syllabus.leaves), the weak leaves. */
    fun syllabus() {}
    fun sylSubject(i: Int) {}
    fun leaf(i: Int) {}
    fun weak() {}
    /** The tested tricks (APPSC: Cracked). */
    fun tricks() {}
}

private val dateFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")

/** (done, total) subsections across a day's rows. */
@Composable
fun dayProgress(day: PlanDay): Pair<Int, Int> {
    val app = LocalApp.current
    var done = 0
    var total = 0
    for (r in day.rows) {
        val n = app.repo.rowInfo(r.book, r.row)?.subsectionCount ?: 0
        // the pages that show (APPSC Complete hides those with nothing for the MCQs)
        total += app.store.shownCount(r.book, r.row, n)
        done += app.store.shownDone(r.book, r.row, n)
    }
    return done to total
}

@Composable
fun TodayScreen(nav: Nav) {
    val app = LocalApp.current
    val today = LocalDate.now()
    val plan = app.repo.plan
    val day = app.repo.dayFor(today)
    val afterPlan = today.isAfter(plan.days.last().date)
    val beforePlan = today.isBefore(plan.days.first().date)
    val (examDate, examLabel) = plan.nextExam(today)
    val daysToExam = ChronoUnit.DAYS.between(today, examDate).coerceAtLeast(0)

    PageList(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 4.dp)) {
                Text(today.format(dateFmt), style = TextStyle(fontSize = 13.sp, color = C.Muted))
                Text(
                    app.repo.appName,
                    style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.Ink),
                )
                if (!app.repo.reader) {
                    com.appsc.prep.ui.components.GameCard(Modifier.padding(top = 12.dp))
                    com.appsc.prep.ui.components.QuestsCard(Modifier.padding(top = 10.dp))
                }
                val log = app.store.dayLog(today)
                if (!log.empty) {
                    Text(
                        if (app.repo.reader) "Today so far: ${studyTime(log.notesSec)} reading" else
                            "Today so far: ${log.mcqs} MCQs · notes ${studyTime(log.notesSec)} · MCQs ${studyTime(log.mcqSec)}",
                        style = TextStyle(fontSize = 13.sp, color = C.Body),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        // the latest current affairs (built in or downloaded) and their MCQs
        item(key = "ca-new") { CaNewCard(nav) }
        // no plan: the countdown, where you stopped, the next page to read, and today's practice (note by note)
        item { TargetsCard() }
        item { ContinueCard(nav) }
        item { NextToReadCard(nav) }
        if (app.repo.complete) item { PracticeTodayCard(nav) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/**
 * The reader's own targets, set by them: a target date (for an exam, or to finish the notes) and MCQs a day.
 * Nothing is assigned: until a date is set the card asks for one. With a date: days left, and the notes pages a day
 * that finish the unread ones by then.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TargetsCard() {
    val app = LocalApp.current
    val store = app.store
    val today = LocalDate.now()
    val date = store.targetDate
    var editDate by remember { mutableStateOf(false) }
    var editGoal by remember { mutableStateOf(false) }
    val unread = remember(store.done) { app.repo.notesOrder.map { it.second }.filter { !it.endsWith(":-1") }.distinct().count { it !in store.done } }
    Box(
        Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF3949AB))))
            .padding(18.dp),
    ) {
        Column {
            Text("YOUR TARGETS", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC7D2FE), letterSpacing = 0.8.sp))
            if (date == null) {
                Text("Set your target date", style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White), modifier = Modifier.padding(top = 4.dp))
                Text("Pick the day you are aiming for (your exam, or when you want the notes done).", style = TextStyle(fontSize = 13.sp, color = Color(0xFFE0E7FF)))
            } else {
                val left = ChronoUnit.DAYS.between(today, date)
                Text(
                    if (left > 0) "$left days left" else if (left == 0L) "Today is the day" else "${-left} days past",
                    style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White),
                )
                Text(
                    (store.targetLabel.ifEmpty { "Target" }) + " · " + date.format(DateTimeFormatter.ofPattern("d MMM yyyy")),
                    style = TextStyle(fontSize = 14.sp, color = Color(0xFFE0E7FF)),
                )
                if (left > 0 && unread > 0) {
                    val perDay = (unread + left - 1) / left
                    Text(
                        "$unread notes pages unread · about $perDay a day to finish by then",
                        style = TextStyle(fontSize = 13.sp, color = Color(0xFFE0E7FF)),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Text(
                if (store.dailyGoal > 0) "Your MCQs a day: ${store.dailyGoal}" else "MCQs a day: not set (the app suggests one from your recent days)",
                style = TextStyle(fontSize = 13.sp, color = Color(0xFFE0E7FF)),
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { editDate = true },
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Text(if (date == null) "Set date" else "Change date") }
                androidx.compose.material3.OutlinedButton(
                    onClick = { editGoal = true },
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Text("MCQs a day") }
            }
        }
    }
    if (editDate) {
        val zone = java.time.ZoneOffset.UTC
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = (date ?: today.plusMonths(3)).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        var label by remember { mutableStateOf(store.targetLabel) }
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { editDate = false },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    state.selectedDateMillis?.let { store.setTarget(java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate(), label) }
                    editDate = false
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (date != null) androidx.compose.material3.TextButton(onClick = { store.setTarget(null, ""); editDate = false }) { Text("Clear") }
                    androidx.compose.material3.TextButton(onClick = { editDate = false }) { Text("Cancel") }
                }
            },
        ) {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(40) },
                    label = { Text("What for (e.g. Prelims, finish notes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                )
                androidx.compose.material3.DatePicker(state = state, title = null, showModeToggle = true)
            }
        }
    }
    if (editGoal) {
        var text by remember { mutableStateOf(if (store.dailyGoal > 0) store.dailyGoal.toString() else "") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editGoal = false },
            title = { Text("MCQs a day") },
            text = {
                Column {
                    Text("Your own daily target. Leave it empty to let the app suggest one from your recent days.", style = TextStyle(fontSize = 14.sp, color = C.Body))
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = text,
                        onValueChange = { v -> text = v.filter { it.isDigit() }.take(4) },
                        label = { Text("MCQs") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    )
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(100, 200, 300, 500).forEach { n ->
                            androidx.compose.material3.AssistChip(onClick = { text = n.toString() }, label = { Text("$n") })
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { store.changeDailyGoal(text.toIntOrNull() ?: 0); editGoal = false }) { Text("Save") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { editGoal = false }) { Text("Cancel") } },
        )
    }
}

/** Days to the next exam (Group 2: Prelims, then Mains). */
@Composable
private fun CountdownCard(daysToExam: Long, examLabel: String) {
    Box(
        Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF3949AB))))
            .padding(18.dp),
    ) {
        Column {
            Text("Exam countdown", style = TextStyle(fontSize = 13.sp, color = Color(0xFFC7D2FE), fontWeight = FontWeight.Medium))
            Text("$daysToExam days", style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White))
            Text(examLabel, style = TextStyle(fontSize = 14.sp, color = Color(0xFFE0E7FF)))
        }
    }
}

/** The first notes page not read yet, from where you stopped (in book order), so you go note by note. */
@Composable
private fun NextToReadCard(nav: Nav) {
    val app = LocalApp.current
    val done = app.store.done
    val next = remember(done, app.store.lastRead) {
        val pages = app.repo.notesOrder.map { it.second }.distinct().filter { !it.endsWith(":-1") }
        val from = app.store.lastRead?.let { pages.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        (pages.drop(from) + pages.take(from)).firstOrNull { it !in done }
    } ?: return
    val p = next.split(':').mapNotNull { it.toIntOrNull() }
    if (p.size != 3) return
    val info = app.repo.rowInfo(p[0], p[1]) ?: return
    Card(onClick = { nav.read(p[0], p[1], p[2]) }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(C.GreenSoft),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = C.Green) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Next to read", style = TextStyle(fontSize = 12.sp, color = C.Muted))
                Text(info.title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Faint)
        }
    }
}

@Composable
private fun HeroCard(
    day: PlanDay,
    daysToExam: Long,
    examLabel: String,
    beforePlan: Boolean,
    afterPlan: Boolean,
    nav: Nav,
) {
    val (done, total) = dayProgress(day)
    Box(
        Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF3949AB))))
            .clickable { nav.day(day.n) }
            .padding(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        beforePlan -> "Starts ${day.date.format(DateTimeFormatter.ofPattern("d MMM"))}"
                        afterPlan -> "Plan complete"
                        else -> "Today's target"
                    },
                    style = TextStyle(fontSize = 13.sp, color = Color(0xFFC7D2FE), fontWeight = FontWeight.Medium),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "$daysToExam days to exam",
                    style = TextStyle(fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x33FFFFFF))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Day ${day.n} of ${LocalApp.current.repo.plan.days.size}",
                style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White),
            )
            Text(
                listOf(prettyPhase(day), day.focus.titleCase()).filter { it.isNotBlank() }.joinToString(" · "),
                style = TextStyle(fontSize = 14.sp, color = Color(0xFFE0E7FF)),
            )
            if (total > 0) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressLine(done / total.toFloat(), Modifier.weight(1f), color = Color(0xFFFBBF24))
                    Spacer(Modifier.width(10.dp))
                    Text("$done / $total", style = TextStyle(fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.SemiBold))
                }
                Text(
                    "subsections ${LocalApp.current.doneWord} · exam $examLabel",
                    style = TextStyle(fontSize = 12.sp, color = Color(0xFFC7D2FE)),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ContinueCard(nav: Nav) {
    val app = LocalApp.current
    val last = app.store.lastRead ?: return
    val parts = last.split(':').mapNotNull { it.toIntOrNull() }
    if (parts.size != 3) return
    val info = app.repo.rowInfo(parts[0], parts[1]) ?: return
    Card(onClick = { nav.read(parts[0], parts[1], parts[2]) }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(C.AccentSoft),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = C.Accent) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Continue reading", style = TextStyle(fontSize = 12.sp, color = C.Muted))
                Text(
                    info.title,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = C.Ink),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Faint)
        }
    }
}

/** Topics -> Sections list plus the schedule for a day. */
fun LazyListScope.dayBody(day: PlanDay, nav: Nav, showBrief: Boolean) {
    // the day's notes read aloud, one topic after another (the phone's Indian English voice)
    if (day.rows.isNotEmpty()) item(key = "listen") { ListenDayCard(day) }
    if (showBrief && day.brief.isNotEmpty()) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                day.brief.forEach {
                    Text(
                        it,
                        style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Muted),
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
    if (day.rows.isNotEmpty()) {
        item(key = "topics-${day.n}") {
            val app = LocalApp.current
            // group consecutive rows by topic (book + unit)
            val groups = mutableListOf<Pair<Pair<Int, Int>, MutableList<PlanRow>>>()
            for (r in day.rows) {
                val unit = app.repo.rowInfo(r.book, r.row)?.unitIndex ?: -1
                val key = r.book to unit
                if (groups.lastOrNull()?.first == key) groups.last().second += r else groups += key to mutableListOf(r)
            }
            Column {
                SectionHeader(
                    when (day.type) {
                        "revision" -> "Revise today"
                        "practice" -> "Today's MCQ topics"
                        else -> "Today's topics"
                    },
                )
                groups.forEachIndexed { gi, (key, rows) ->
                    TopicCard(gi + 1, key.first, key.second, rows, nav, day.n)
                }
            }
        }
    }
    if (day.rows.isNotEmpty()) {
        item(key = "mcq-${day.n}") { DayPracticeCard(day, nav) }
    }
    if (day.tasks.isNotEmpty()) {
        item(key = "sched-${day.n}") { ScheduleCard(day) }
    }
}

@Composable
private fun TopicCard(number: Int, book: Int, unit: Int, rows: List<PlanRow>, nav: Nav, dayN: Int) {
    val app = LocalApp.current
    val bookInfo = app.repo.index.getOrNull(book - 1)
    val unitInfo = bookInfo?.units?.getOrNull(unit)
    Card {
        Column {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "TOPIC $number · ${bookInfo?.short ?: ""}".uppercase(),
                        style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.6.sp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        unitInfo?.title ?: "",
                        style = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = C.Ink),
                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!unitInfo?.code.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Tag(unitInfo!!.code)
                }
            }
            rows.forEachIndexed { i, r ->
                val info = app.repo.rowInfo(r.book, r.row)
                val all = info?.subsectionCount ?: 0
                val total = app.store.shownCount(r.book, r.row, all)
                HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 16.dp))
                SectionItem(
                    number = "${i + 1}",
                    title = info?.title ?: r.topic,
                    meta = listOfNotNull(
                        r.pages.takeIf { it.isNotBlank() }?.let { "pp $it" },
                        info?.questionCount?.takeIf { it > 0 }?.let { mcqCount(it) },
                        "$total subsections",
                    ).joinToString(" · "),
                    priority = r.priority,
                    done = app.store.shownDone(r.book, r.row, all),
                    total = total,
                    onClick = { nav.dayRow(r.book, r.row, dayN) },
                    onPractice = if ((info?.questionCount ?: 0) > 0) ({ nav.quiz("row", r.book, r.row) }) else null,
                )
            }
        }
    }
}

@Composable
private fun DayPracticeCard(day: PlanDay, nav: Nav) {
    val app = LocalApp.current
    val share = if (app.repo.plan.spread) spreadIds(app, day.n) else null
    val total = share?.size ?: day.rows.sumOf { app.repo.rowInfo(it.book, it.row)?.questionCount ?: 0 }
    if (total == 0) return
    // the day's questions, to count what is left to try and what was got wrong
    val pool = rememberPool(QuizSource("day", 0, day.n))
    val ids = pool?.map { it.id }
    SectionHeader("MCQ practice")
    // one card: all of today's MCQs, or only the app's / the PYQs, of any one paper pattern
    if (pool != null) {
        com.appsc.prep.ui.components.SplitPracticeCards(
            pool, "Today's", "today's sections", "day",
            allSubtitle = if (share != null) "${ids?.size ?: total} questions: today's even share (any left from earlier topics, then today's)"
            else "${ids?.size ?: total} questions on today's sections",
        ) { k, mode ->
            nav.quiz(k, 0, day.n, mode)
        }
    }
    // APPSC Complete: today's practice counts only today's own MCQs; what is due from earlier days shows here too
    if (app.repo.complete && day.date == LocalDate.now()) {
        val status = rememberDueStatus()
        CountCard(
            icon = Icons.Outlined.EventBusy,
            title = "Due MCQs",
            count = status.due,
            subtitle = "Not attempted yet from earlier plan days, from Day 1. The same as in the MCQs tab.",
            ink = C.High,
            bg = C.HighSoft,
            onClick = if (status.due > 0) ({ nav.quiz("due", 0, 0) }) else null,
        )
    }
}

@Composable
private fun ScheduleCard(day: PlanDay) {
    var open by rememberSaveable(day.n) { mutableStateOf(false) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader("Daily schedule", Modifier.weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = C.Muted, modifier = Modifier.padding(top = 12.dp))
        }
        if (open) {
            Card {
                Column(Modifier.padding(vertical = 6.dp)) {
                    day.tasks.forEachIndexed { i, t ->
                        if (i > 0) HorizontalDivider(color = C.Line, modifier = Modifier.padding(start = 16.dp))
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Icon(Icons.Outlined.Schedule, null, tint = C.Accent, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    listOf(t.time, t.block).filter { it.isNotBlank() }.joinToString("  ·  "),
                                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Ink),
                                )
                                Text(t.task, style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DayScreen(n: Int, nav: Nav) {
    val app = LocalApp.current
    val days = app.repo.plan.days
    var current by rememberSaveable { mutableStateOf(n) }
    val day = days.first { it.n == current }
    Column(Modifier.fillMaxSize()) {
        TopBar("Day ${day.n}", onBack = nav::back) {
            IconButton(onClick = { current-- }, enabled = current > 1) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day")
            }
            IconButton(onClick = { current++ }, enabled = current < days.size) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day")
            }
        }
        PageList(Modifier.fillMaxSize()) {
            item(key = "head-${day.n}") {
                val (done, total) = dayProgress(day)
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(
                        "${day.date.format(dateFmt)} · ${day.left}",
                        style = TextStyle(fontSize = 13.sp, color = C.Muted),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        day.focus.titleCase().ifBlank { prettyPhase(day) },
                        style = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = C.Strong),
                    )
                    Spacer(Modifier.height(6.dp))
                    Tag(prettyPhase(day), C.AccentSoft, C.Accent)
                    if (total > 0) {
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressLine(done / total.toFloat(), Modifier.weight(1f))
                            Spacer(Modifier.width(10.dp))
                            Text("$done / $total ${LocalApp.current.doneWord}", style = TextStyle(fontSize = 12.sp, color = C.Muted))
                        }
                    }
                }
                HorizontalDivider(color = C.Line)
            }
            dayBody(day, nav, showBrief = true)
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun PlanScreen(nav: Nav) {
    val app = LocalApp.current
    val plan = app.repo.plan
    val todayN = app.repo.dayFor(LocalDate.now()).n
    val state = rememberLazyListState()
    // the days in their phases (Phase 1 first pass, revision, mocks ...)
    val groups = remember(plan) {
        val out = mutableListOf<Pair<String, MutableList<PlanDay>>>()
        plan.days.forEach { d ->
            val phase = phaseGroup(d)
            if (out.lastOrNull()?.first != phase) out += phase to mutableListOf()
            out.last().second += d
        }
        out
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("${app.repo.plan.days.size}-Day Plan")
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // a grid of days on a wide window, a list on a phone
        val cols = com.appsc.prep.ui.components.columnsFor(minOf(maxWidth, 1180.dp), 340.dp, 3)
        LaunchedEffect(cols) {
            // open at today: its row, counting each phase's heading
            var index = 0
            for ((_, days) in groups) {
                index++
                val at = days.indexOfFirst { it.n == todayN }
                if (at >= 0) { index += at / cols; break }
                index += (days.size + cols - 1) / cols
            }
            state.scrollToItem((index - 1).coerceAtLeast(0))
        }
        PageList(Modifier.fillMaxSize(), state = state, max = 1180.dp) {
            groups.forEach { (phase, days) ->
                item(key = "ph-$phase") { SectionHeader(phase) }
                gridItems(days, cols, spacing = 8.dp, padding = PaddingValues(horizontal = if (cols > 1) 12.dp else 0.dp)) { d -> DayItem(d, d.n == todayN) { nav.day(d.n) } }
            }
            item(key = "buffer") {
                Column {
                    SectionHeader(
                        "Final buffer · " + plan.days.last().date.plusDays(1).format(DateTimeFormatter.ofPattern("d MMM")) +
                            " – " + plan.exam.minusDays(1).format(DateTimeFormatter.ofPattern("d MMM")),
                    )
                    plan.buffer.forEach { b ->
                        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                            Text(b.dates, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.Accent), modifier = Modifier.width(92.dp))
                            Text(b.work, style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = C.Body))
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        }
    }
}

@Composable
private fun DayItem(d: PlanDay, isToday: Boolean, onClick: () -> Unit) {
    val (done, total) = dayProgress(d)
    val complete = total > 0 && done >= total
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isToday) C.AccentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    when {
                        complete -> C.Green
                        isToday -> C.Accent
                        else -> C.Chip
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (complete) {
                Icon(Icons.Filled.CheckCircle, null, tint = Color.White, modifier = Modifier.size(22.dp))
            } else {
                Text(
                    "${d.n}",
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (isToday) Color.White else C.Ink),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${d.dow}, ${d.date.format(DateTimeFormatter.ofPattern("d MMM"))}",
                    style = TextStyle(fontSize = 12.sp, color = C.Muted),
                )
                if (isToday) Tag("TODAY", C.Accent, Color.White)
                if (d.type == "sunday") Tag("Review", C.MedSoft, C.Med)
                if (d.type == "mock") Tag("Mock", C.HighSoft, C.High)
            }
            Text(
                dayTitle(d),
                style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = C.Ink),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (total > 0) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressLine(done / total.toFloat(), Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text("${d.rows.size} sections", style = TextStyle(fontSize = 11.sp, color = C.Muted))
                }
            }
        }
    }
}

private fun dayTitle(d: PlanDay): String = when (d.type) {
    "mock" -> d.brief.firstOrNull() ?: "Mock test"
    "sunday" -> "Weekly review + Current Affairs"
    else -> d.focus.titleCase().ifBlank { d.brief.firstOrNull() ?: "" }
}

private fun phaseGroup(d: PlanDay): String = when {
    d.phase.contains("PHASE 1") || d.type == "sunday" && d.n <= 70 -> "Phase 1 · First pass"
    d.phase.contains("R3") -> "Phase 3 · R3 revision"
    d.phase.contains("PHASE 2") -> "Phase 2 · R2 revision"
    d.phase.contains("PHASE 4") -> "Phase 4 · MCQs and mocks"
    d.phase.contains("PHASE 3") -> "Phase 3 · Mocks"
    else -> d.phase.titleCase()
}

fun prettyPhase(d: PlanDay): String = when (d.type) {
    "sunday" -> "Weekly review"
    "revision" -> if (d.phase.contains("R3")) "R3 revision" else "R2 revision"
    "practice" -> "MCQ practice"
    "mock" -> "Mock test"
    else -> "First pass"
}

fun String.titleCase(): String =
    lowercase().split(" ").joinToString(" ") { w ->
        when {
            w == "&" || w == "+" -> w
            w in setOf("ir", "ca", "r2", "r3") -> w.uppercase()
            w.startsWith("(") -> w
            else -> w.replaceFirstChar { it.uppercase() }
        }
    }.replace("Ir ", "IR ")

/**
 * Today's practice (APPSC Complete): the minimum / standard / stretch targets from the reader's own recent days
 * ([com.appsc.prep.data.DailyTarget]), done in sessions; what was answered on its own vs viewed; the next step.
 */
@Composable
private fun PracticeTodayCard(nav: Nav) {
    val app = LocalApp.current
    val store = app.store
    val today = LocalDate.now()
    val t = remember(today, store.dailyGoal) { com.appsc.prep.data.DailyTarget.of(store.activity, today, store.dailyGoal) }
    val log = store.dayLog(today)
    val done = log.mcqs
    val sessionsDone = (done / t.session).coerceAtMost(t.sessions)
    // this app's MCQs only: a backup also holds other apps' answers, and one-fact MCQs since merged
    val summary = remember(store.hist) { app.repo.planIds.let { ids -> com.appsc.prep.data.PracticeSummary.of(store.hist) { ids.isEmpty() || it in ids } } }
    Card {
        Column(Modifier.padding(16.dp)) {
            Text("TODAY'S PRACTICE", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                Text("$done", style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = C.Ink))
                Text(" of ${t.standard} MCQs", style = TextStyle(fontSize = 15.sp, color = C.Muted), modifier = Modifier.padding(bottom = 5.dp))
            }
            Spacer(Modifier.height(8.dp))
            ProgressLine((done / t.standard.toFloat()).coerceAtMost(1f))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Minimum" to t.minimum, "Standard" to t.standard, "Stretch (optional)" to t.stretch).forEach { (label, n) ->
                    Text(
                        (if (done >= n) "✓ " else "") + "$label $n",
                        style = TextStyle(fontSize = 12.sp, fontWeight = if (done >= n) FontWeight.SemiBold else FontWeight.Normal, color = if (done >= n) C.Green else C.Muted),
                    )
                }
            }
            val message = when {
                done >= t.stretch -> "Excellent day. Everything beyond this is a bonus: rest is part of preparation."
                done >= t.standard -> "Standard target done. Well done: stop here, or take an optional stretch session."
                done >= t.minimum -> "Minimum done: today counts. One more session if you have the energy."
                sessionsDone > 0 -> "Session $sessionsDone done. Good progress: take a short break, then the next one."
                else -> "${t.sessions} sessions of ${t.session} make today's standard. Start with one."
            }
            Text(message, style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body), modifier = Modifier.padding(top = 10.dp))
            if (log.mcqs > 0) {
                val own = log.own
                val acc = if (own > 0) log.correct * 100 / own else 0
                Text(
                    "Today: $own answered on your own · $acc% right" + (if (log.viewed > 0) " · ${log.viewed} answers viewed first" else ""),
                    style = TextStyle(fontSize = 13.sp, color = C.Muted),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            val next = sessionsDone + 1
            androidx.compose.material3.Button(
                onClick = { nav.quiz("session", 0, next, "all") },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
            ) {
                Text(
                    if (next <= t.sessions) "Start session $next of ${t.sessions} · ${t.session} MCQs" else "Optional stretch session · ${t.session} MCQs",
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
            }
            Text(
                "Each session starts with the MCQs due for revision (wrong or only viewed), then new ones: the notes you've read first, then book order. " +
                    "Nothing carries over to tomorrow.",
                style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, color = C.Muted),
                modifier = Modifier.padding(top = 8.dp),
            )
            if (summary.tried + summary.viewedOnly > 0) {
                HorizontalDivider(color = C.Line, modifier = Modifier.padding(vertical = 12.dp))
                Text(
                    "On your own: ${summary.tried} MCQs · ${if (summary.tried > 0) summary.right * 100 / summary.tried else 0}% right now · " +
                        "${summary.mastered} mastered · ${summary.revise} to revise · ${summary.viewedOnly} only viewed",
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = C.Body),
                )
            }
        }
    }
}
