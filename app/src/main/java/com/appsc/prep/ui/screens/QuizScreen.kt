@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.appsc.prep.ui.screens

import androidx.compose.ui.semantics.contentDescription
import com.appsc.prep.ui.components.pressable
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.Question
import com.appsc.prep.data.edited
import com.appsc.prep.ui.components.McqEditor
import com.appsc.prep.ui.components.McqSearchSheet
import com.appsc.prep.data.Techniques
import com.appsc.prep.data.needsPractice
import com.appsc.prep.ui.components.Loading
import com.appsc.prep.ui.components.GameFeedback
import com.appsc.prep.ui.components.PageList
import com.appsc.prep.ui.components.DictionaryArea
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.components.ProgressLine
import com.appsc.prep.ui.components.Tag
import com.appsc.prep.ui.components.TopBar
import com.appsc.prep.ui.theme.C


/**
 * Where the questions come from. kind: "row" (book, index), "unit" (book, index), "day" (day number), "due"
 * (index = plan day, 0 = every day before today: [duePool]).
 */
data class QuizSource(val kind: String, val book: Int, val index: Int, val sub: Int = -1)

/** Loads the question pool for a quiz source; null while loading. */
@Composable
fun rememberPool(src: QuizSource): List<Question>? {
    val app = LocalApp.current
    // "row~pyq~s": the section's PYQs of one pattern ([com.appsc.prep.data.McqPattern])
    val (baseKind, fSrc, fPat) = com.appsc.prep.data.McqPattern.splitKind(src.kind)
    val oneLiners = app.store.oneLinersOnly
    val pool by produceState<List<Question>?>(null, src, oneLiners) {
        val all: List<Question> = when (baseKind) {
            "row" -> app.repo.mcq(src.book).rows[src.index] ?: emptyList()
            "sub" -> app.repo.mcq(src.book).subQuestions(src.index, src.sub)
            // one part (about 300 characters) of a notes page: sub = page * 100 + part ([com.appsc.prep.data.NoteParts])
            "part" -> {
                val page = src.sub / 1000 // page * 1000 + part
                val qs = app.repo.mcq(src.book).subQuestions(src.index, page)
                val blocks = com.appsc.prep.data.NoteParts.view(app.repo.book(src.book).rows.getOrNull(src.index)?.secs?.getOrNull(page)?.blocks.orEmpty()).map { it.second }
                val parts = com.appsc.prep.data.NoteParts.split(blocks)
                val at = com.appsc.prep.data.NoteParts.assign(qs, blocks, parts)
                qs.filterIndexed { i, _ -> at[i] == src.sub % 1000 }
            }
            // the app's own MCQs or the past-paper questions (ids "y") of a subsection / section, apart
            "subapp", "subpyq" -> app.repo.mcq(src.book).subQuestions(src.index, src.sub).filter { com.appsc.prep.ui.components.isPyq(it) == (baseKind == "subpyq") }
            "rowapp", "rowpyq" -> (app.repo.mcq(src.book).rows[src.index] ?: emptyList()).filter { com.appsc.prep.ui.components.isPyq(it) == (baseKind == "rowpyq") }
            "unit" -> app.repo.mcq(src.book).units[src.index] ?: emptyList()
            "due" -> duePool(app, src.index)
            // the news MCQs of a Current Affairs update (0 = the newest), from the Today tab's "New current affairs"
            "canew" -> app.repo.caUpdates().getOrNull(src.index)?.let { app.repo.caUpdateMcqs(it) } ?: emptyList()
            // the MCQs of the notes pages marked read, in book order
            "read" -> questions(app, readIds(app))
            // Group 2: an official syllabus leaf's MCQs (all / PYQs / Group 2 PYQs), across every section that has them
            "leaf", "leafpyq", "leafg2" -> app.repo.syllabus?.leaves?.getOrNull(src.index)?.let { l ->
                app.repo.index.flatMap { b -> app.repo.mcqWhere(b.id) { it.leaf == l.code } }
                    .filter { q -> baseKind == "leaf" || (com.appsc.prep.ui.components.isPyq(q) && (baseKind == "leafpyq" || q.tier == "g2")) }
            } ?: emptyList()
            // Group 2: a full official paper, in the paper's order
            "paper" -> app.repo.syllabus?.papers?.getOrNull(src.index)?.let { questions(app, it.ids) } ?: emptyList()
            // Group 2's Map tab: the PYQs naming a place / river / concept (index = layer * 1000 + item; item 999 = the whole topic)
            // a state, AP district or country tapped on the map: the MCQs naming it
            "maparea" -> app.repo.mapData?.let { questions(app, com.appsc.prep.data.MapAreaQuiz.ids(it, src.index)) } ?: emptyList()
            "map" -> app.repo.mapData?.layers?.getOrNull(src.index / 1000)?.let { l ->
                questions(app, (l.items.getOrNull(src.index % 1000)?.let { listOf(it) } ?: l.items).flatMap { it.pyqs }.distinct())
            } ?: emptyList()
            // today's practice session: due revision first, then new MCQs in the plan's order ([DailyTarget])
            "session" -> questions(app, sessionIds(app))
            // every book's MCQs that need practice ([needsPractice])
            "need" -> app.repo.index.flatMap { b ->
                app.repo.mcqWhere(b.id) { it.scored && needsPractice(it.id, app.store.answers, app.store.seen) }
            }.distinctBy { it.id }
            // a plan day: every MCQ of its sections, in the day's order (read straight from those books: quick);
            // "dayapp" / "daypyq": only the app's own MCQs / only the past-paper questions
            else -> {
                val day = app.repo.plan.days.first { it.n == src.index }
                val seen = HashSet<String>()
                // Group 2 ([com.appsc.prep.data.Plan.spread]): a study day's own even share of MCQs, as in the MCQs tab
                val share = if (app.repo.plan.spread) spreadIds(app, day.n) else null
                (share?.let { questions(app, it) }
                    ?: day.rows.flatMap { r -> app.repo.mcq(r.book).rows[r.row] ?: emptyList() }.filter { seen.add(it.id) })
                    .filter { baseKind == "day" || com.appsc.prep.ui.components.isPyq(it) == (baseKind == "daypyq") }
            }
        }
        // "One-liners only": a long PYQ that has one-liners is left out (a full official paper keeps every question)
        val shown = if (oneLiners && baseKind != "paper") all.filter { it.id !in app.repo.longPyqs } else all
        value = if (fSrc == "all" && fPat == null) shown
        else com.appsc.prep.data.McqPattern.filter(shown, fSrc, fPat) { com.appsc.prep.ui.components.isPyq(it) }
    }
    return pool
}

/** A spread plan's study day: its MCQ ids from planmcq.json; null on other days (they practise their topics). */
fun spreadIds(app: com.appsc.prep.ui.components.AppState, day: Int): List<String>? =
    app.repo.planMcqs.days.firstOrNull { it.first.n == day }?.takeIf { it.first.type == "study" && it.second.isNotEmpty() }?.second

/** These MCQs (by id) in the given order; reads one book at a time ([com.appsc.prep.data.Repository.mcqWhere]). */
private suspend fun questions(app: com.appsc.prep.ui.components.AppState, ids: List<String>): List<Question> {
    val want = ids.toHashSet()
    val q = app.repo.index.flatMap { b -> app.repo.mcqWhere(b.id) { it.id in want } }.associateBy { it.id }
    return ids.mapNotNull { q[it] }
}

/** The next practice session's MCQ ids (its size from today's targets). */
fun sessionIds(app: com.appsc.prep.ui.components.AppState): List<String> {
    val today = java.time.LocalDate.now()
    val dups = app.repo.duplicates
    // the notes you have read first (their MCQs, in book order), then the rest in book order: practice follows the notes
    val all = app.repo.notesOrder.ifEmpty { app.repo.planMcqs.days.flatMap { d -> d.second.map { it to "" } } }
    val done = app.store.done
    val order = (all.filter { it.second in done } + all.filterNot { it.second in done }).map { it.first }.filter { it !in dups }
    val inApp = order.toHashSet()
    val t = com.appsc.prep.data.DailyTarget.of(app.store.activity, today, app.store.dailyGoal)
    val revision = com.appsc.prep.data.DailyTarget.dueRevision(app.store.hist, today) { it in inApp }
    return com.appsc.prep.data.DailyTarget.session(t.session, revision, order) { app.store.attempted(it) || it in app.store.hist }
}

/** The MCQ ids of the notes pages marked read ([com.appsc.prep.data.ProgressStore.done]), in book order. */
fun readIds(app: com.appsc.prep.ui.components.AppState): List<String> =
    app.store.done.let { d -> app.repo.notesOrder.filter { it.second in d }.map { it.first } }

/** Due MCQs: not tried yet, from the plan days before today (oldest first), or from plan day [day] alone. */
suspend fun duePool(app: com.appsc.prep.ui.components.AppState, day: Int = 0): List<Question> {
    val today = java.time.LocalDate.now()
    val ids = app.repo.planMcqs.days.filter { (d, _) -> d.date.isBefore(today) && (day == 0 || d.n == day) }
        .flatMap { it.second }.filter { !app.store.attempted(it) }
    return questions(app, ids)
}

/**
 * mode: "new" = unattempted ones, "wrong" = answered wrong, "practice" = wrong or answered after seeing the answer
 * ([needsPractice]), "all" = every question in order, "review" = every question of the set (answered or not) with its key and explanation
 * (read, not answered again). The whole section comes in one run.
 */
fun pickSet(pool: List<Question>, answers: Map<String, Boolean>, seen: Set<String>, mode: String): List<Question> {
    val chosen = when (mode) {
        "wrong" -> pool.filter { answers[it.id] == false }
        "practice" -> pool.filter { it.scored && needsPractice(it.id, answers, seen) }
        "new" -> pool.filter { it.id !in answers && it.id !in seen }.ifEmpty { pool }
        // the finished ones (answered, or answer seen), each with its key and explanation, to read through
        "review" -> pool
        else -> pool
    }
    return chosen
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun QuizScreen(src: QuizSource, mode: String, title: String, nav: Nav) {
    val app = LocalApp.current
    val store = app.store
    val pool = rememberPool(src)
    var currentMode by rememberSaveable { mutableStateOf(mode) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    // the pencil at the top right: correct the MCQ on screen (its key, text, options, explanation)
    val canEdit = remember { mutableStateOf(false) }
    val editOpen = remember { mutableStateOf(false) }
    // the magnifier: Google for the MCQ on screen, in a sheet from the bottom
    val shown = remember { mutableStateOf<Question?>(null) }
    var searching by remember { mutableStateOf(false) }
    var explaining by remember { mutableStateOf(false) } // opened from the explanation: its text can replace it
    var reading by remember { mutableStateOf(false) } // the book icon: the MCQ's notes page over the quiz

    Column(Modifier.fillMaxSize().background(C.Card)) {
        TopBar(title, onBack = nav::back) {
            if (shown.value != null) {
                // stuck: read the notes page this MCQ comes from (the topic's full notes), without leaving the quiz
                IconButton(onClick = { reading = true }) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, "Read from the notes", tint = C.Accent)
                }
                // copy: the MCQ on screen (question and options) to paste anywhere, in one tap
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                val context = androidx.compose.ui.platform.LocalContext.current
                IconButton(onClick = {
                    shown.value?.let { q ->
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(com.appsc.prep.ui.components.mcqCopyText(q)))
                        android.widget.Toast.makeText(context, "MCQ copied", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) { Icon(Icons.Filled.ContentCopy, "Copy this MCQ", tint = C.Accent) }
                IconButton(onClick = { searching = true }) { Icon(Icons.Filled.Search, "Search Google for this MCQ", tint = C.Accent) }
                com.appsc.prep.ui.components.SoundToggle()
            }
            if (canEdit.value) {
                IconButton(onClick = { editOpen.value = true }) { Icon(Icons.Filled.Edit, "Correct this MCQ", tint = C.Accent) }
            }
        }
        // Google's results for the question on screen start loading a moment after it shows, so the sheet opens on them
        val results = app.platform.rememberWebHolder()
        val ai = app.platform.rememberWebHolder()
        LaunchedEffect(shown.value?.id) {
            val q = shown.value ?: return@LaunchedEffect
            kotlinx.coroutines.delay(2500) // only for a question one stays on: not a search for every one skipped past
            results?.load(com.appsc.prep.ui.components.googleUrl(com.appsc.prep.ui.components.mcqQuery(q)))
        }
        // the notes page of the question on screen is found while it shows, so the book icon opens at once
        LaunchedEffect(shown.value?.id) {
            val q = shown.value ?: return@LaunchedEffect
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    val book = app.repo.book(q.book)
                    com.appsc.prep.data.NotesFinder.best(q, book, app.repo.mcq(q.book).placeOf(q.id)?.first ?: -1, app.repo.mcq(q.book).placeOf(q.id)?.second ?: -1)
                }
            }
        }
        if (reading) shown.value?.let { q -> NotesPeek(q) { reading = false } }
        if (searching) shown.value?.let { q ->
            McqSearchSheet(
                q, results, ai,
                startAi = explaining,
                onUse = if (explaining) { text ->
                    // kept as the reader's correction of this MCQ (undo / share it like any other)
                    app.store.setEdit(q.id, com.appsc.prep.data.McqEdit(q.stem, q.options, q.answer, text.trim(), q.kind == 'u' && q.answer < 0))
                } else null,
            ) { searching = false; explaining = false }
        }
        if (pool == null) {
            Loading()
            return@Column
        }
        if (pool.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("No MCQs for this section yet.", style = TextStyle(fontSize = 16.sp, color = C.Muted))
            }
            return@Column
        }
        // every MCQ here already finished: "Practise" opens the review of them (key + explanation) instead of
        // running them all again; "Practise again" there runs them as a quiz
        LaunchedEffect(pool) {
            if (currentMode == "new" && round == 0 && pool.isNotEmpty() && pool.all { store.attempted(it.id) }) currentMode = "review"
        }
        // freeze the set for this round
        val set = remember(pool, round, currentMode) { pickSet(pool, store.answers, store.seen, currentMode) }
        if (set.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (currentMode == "practice") "Nothing left to practise here." else "Nothing left in this set — no wrong answers to retry.",
                    style = TextStyle(fontSize = 16.sp, color = C.Muted),
                )
            }
            return@Column
        }
        // on a wide window the whole quiz (progress, question, buttons) stays in one centred column
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                if (currentMode == "review") {
                    androidx.compose.runtime.SideEffect { canEdit.value = false }
                    ReviewList(
                        set = set.map { it.edited(store.edits[it.id]) },
                        pool = pool,
                        onNext = { m -> currentMode = m; round++ },
                        onOpenNotes = { b, r, sec -> nav.read(b, r, sec) },
                        // the MCQ on screen, for the top bar's copy / notes / search, as in practice
                        onShow = { q -> shown.value = q },
                    )
                    return@Box
                }
                QuizRound(
                    key = "$round-$currentMode",
                    set = set,
                    pool = pool,
                    onNext = { m ->
                        currentMode = m
                        round++
                    },
                    onDone = nav::back,
                    onOpenNotes = { b, r, sec -> nav.read(b, r, sec) },
                    onPeek = { reading = true },
                    canEdit = canEdit,
                    editOpen = editOpen,
                    shown = shown,
                    onGoogleExplain = { explaining = true; searching = true },
                )
                // the game layer: burst and points for a right answer, banner for a level or badge
                GameFeedback()
            }
        }
    }
}

@Composable
internal fun QuizRound(
    key: String,
    set: List<Question>,
    pool: List<Question>,
    onNext: (String) -> Unit,
    onDone: () -> Unit,
    onOpenNotes: (book: Int, row: Int, sec: Int) -> Unit = { _, _, _ -> },
    /** The book icon's notes page over the quiz (the explanation's "Open this page in the notes"). */
    onPeek: (() -> Unit)? = null,
    canEdit: androidx.compose.runtime.MutableState<Boolean>? = null,
    editOpen: androidx.compose.runtime.MutableState<Boolean>? = null,
    shown: androidx.compose.runtime.MutableState<Question?>? = null,
    onGoogleExplain: (() -> Unit)? = null,
) {
    val app = LocalApp.current
    val store = app.store
    var index by rememberSaveable(key) { mutableIntStateOf(0) }
    val picks = remember(key) { mutableStateListOf<Int>().apply { repeat(set.size) { add(-1) } } }
    val revealed = remember(key) { mutableStateListOf<String>() } // answers shown before picking (not scored)
    // wrong options tapped per question: the question stays open until the right one is found
    val tries = remember(key) { androidx.compose.runtime.mutableStateMapOf<Int, List<Int>>() }
    val listState = rememberLazyListState()
    // a new question slides in from the side it comes from (and the page turn is heard)
    val slide = remember(key) { androidx.compose.animation.core.Animatable(0f) }
    var lastIndex by remember(key) { mutableIntStateOf(index) }
    val turn = com.appsc.prep.ui.components.rememberSfx()
    LaunchedEffect(index) {
        listState.scrollToItem(0)
        if (index != lastIndex) {
            val dir = if (index > lastIndex) 1f else -1f
            lastIndex = index
            turn(com.appsc.prep.data.Sfx.FLIP)
            slide.snapTo(dir)
            slide.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 420f))
        }
    }

    val edits = store.edits
    if (index >= set.size) {
        androidx.compose.runtime.SideEffect { canEdit?.value = false; shown?.value = null }
        Results(set.map { it.edited(edits[it.id]) }, picks, pool, onNext, onDone)
        return
    }
    // the reader's own correction, if any, is what is shown and scored
    val q = set[index].edited(edits[set[index].id])
    androidx.compose.runtime.SideEffect { canEdit?.value = q.kind != 'f'; shown?.value = q }
    if (editOpen?.value == true && q.kind != 'f') {
        McqEditor(q, edited = q.id in edits, onDismiss = { editOpen?.value = false }) { e ->
            store.setEdit(q.id, e)
            editOpen?.value = false
            // already answered: the result follows the corrected key
            val p = picks[index]
            if (p >= 0 && q.id !in revealed) {
                val now = set[index].edited(e)
                if (now.scored) store.recordAnswer(q.id, p == now.answer) else store.markSeen(q.id, viewed = false)
            }
        }
    }
    val picked = picks[index]
    val answered = picked >= 0
    val qMarks = store.mcqMarks[q.id].orEmpty()

    val tried = tries[index].orEmpty()
    val sfx = com.appsc.prep.ui.components.rememberSfx()
    fun pick(i: Int) {
        if (answered || q.kind == 'f' || i !in q.options.indices || i in tried) return
        // no wrong answers: a wrong tap is marked (the answer not shown) and nothing is counted; the reader keeps
        // trying until the right option, which then counts as the answer
        if (q.kind != 'u' && q.scored && q.answer in q.options.indices && i != q.answer) {
            sfx(com.appsc.prep.data.Sfx.WRONG)
            store.recordPick(q.id, i)
            tries[index] = tried + i
            return
        }
        if (tried.isNotEmpty()) {
            picks[index] = i // found after wrong taps: counted as answered (right), never as wrong
            store.recordPick(q.id, i)
            store.recordAnswer(q.id, true)
            store.recordFound(q.id) // the "find the right answer after a miss" quest and comeback badges
            sfx(com.appsc.prep.data.Sfx.RIGHT)
            return
        }
        picks[index] = i
        store.recordPick(q.id, i)
        // an answer seen first ("Show the answer") is practice: attempted, not scored
        // like "From the notes": after "Stuck?" the pick counts as a normal answer (no "answer seen" mark), so it is done
        if (q.kind == 'u') store.markSeen(q.id, viewed = false) else store.recordAnswer(q.id, i == q.answer)
        sfx(if (q.kind == 'u' || i == q.answer) com.appsc.prep.data.Sfx.RIGHT else com.appsc.prep.data.Sfx.WRONG)
    }
    app.platform.Shortcuts { k ->
        when {
            k == "Left" && index > 0 -> index--
            k == "Right" -> index++
            k.length == 1 && k[0] in '1'..'9' -> pick(k[0] - '1')
            else -> return@Shortcuts false
        }
        true
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Question ${index + 1} of ${set.size}",
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
                    modifier = Modifier.weight(1f),
                )
                val score = set.indices.count { set[it].scored && picks[it] >= 0 && picks[it] == set[it].answer }
                com.appsc.prep.ui.components.ComboChip()
                Text("Score $score", style = TextStyle(fontSize = 13.sp, color = C.Muted))
            }
            Spacer(Modifier.height(6.dp))
            ProgressLine((index + if (answered) 1 else 0) / set.size.toFloat())
        }
        // select words, then a pen colour beside Meaning marks them ("Unmark" takes them off)
        val markSel: ((String, Int) -> Unit)? = if (q.kind == 'f') null else { text, pen ->
            val parts = listOf("s" to q.stem) + q.options.mapIndexed { i, o -> "o$i" to optText(o, com.appsc.prep.data.MatchLayout.parse(q.stem, q.options)) }
            store.setMcqMarks(q.id, com.appsc.prep.data.McqMarks.markSelection(parts, text, pen, store.mcqMarks[q.id].orEmpty()))
        }
        DictionaryArea(onOpenNotes, Modifier.weight(1f).graphicsLayer { translationX = slide.value * size.width * 0.35f; alpha = 1f - kotlin.math.abs(slide.value) * 0.6f }, onMark = markSel) {
            PageList(Modifier.fillMaxSize(), state = listState, max = 900.dp) {
                item(key = "q-${q.id}") {
                  androidx.compose.runtime.CompositionLocalProvider(
                    LocalMcqMark provides (if (q.kind == 'f') null else MarkCtx(qMarks, false, 0) { store.setMcqMarks(q.id, it) }),
                  ) {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(vertical = 6.dp),
                        ) {
                            if (q.appsc) Tag("APPSC", C.ExamBg, C.ExamInk)
                            when {
                                q.kind == 'f' -> Tag("Flashcard", C.AccentSoft, C.Accent)
                                q.cancelled -> Tag("Cancelled", C.HighSoft, C.High)
                                q.kind == 'u' -> Tag("No key", C.MedSoft, C.Med)
                            }
                            if (q.source.isNotBlank()) Tag(q.source)
                            if (q.kind != 'f') Tag("Pattern · " + com.appsc.prep.data.McqPattern.of(q).label, C.ExamBg, C.ExamInk)
                            for (tg in q.tags) when (tg) {
                                "outdated" -> Tag("⚠ Outdated", C.HighSoft, C.High)
                                "added" -> Tag("Option added", C.AccentSoft, C.Accent)
                                "disputed" -> Tag("Disputed", C.MedSoft, C.Med)
                                "updated" -> Tag("Updated to latest", C.GreenSoft, C.Green)
                                "repaired" -> Tag("Repaired from the paper", C.AccentSoft, C.Accent)
                                "optgen" -> Tag("Options written by the app", C.MedSoft, C.Med)
                                else -> {}
                            }
                            if (q.id in edits) Tag("Corrected by you", C.GreenSoft, C.Green)
                        }
                        val match = remember(q.id, q.stem) { com.appsc.prep.data.MatchLayout.parse(q.stem, q.options) }
                        if (q.kind != 'f') MarkerBar(
                            count = qMarks.size,
                            onAuto = {
                                // the trap points; a decoded APPSC PYQ's own trap words once it is answered
                                val auto = com.appsc.prep.data.McqMarks.auto(q, app.repo.trapMarks[q.id], answered, options = match == null) +
                                    (if (match != null) mapOf("m:0" to com.appsc.prep.data.McqMarks.RIGHT) else emptyMap())
                                store.setMcqMarks(q.id, auto + qMarks) // the reader's own marks stay as they are
                            },
                            onClear = { store.setMcqMarks(q.id, emptyMap()) },
                        )
                        // a map-based question: its map drawn, in place of the words describing the paper's map
                        val qmap = app.repo.questionMaps[q.id]?.takeIf { app.repo.mapData != null }
                        StemText(if (qmap != null) com.appsc.prep.data.QuestionMap.stem(q.stem) else q.stem, match, TextStyle(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium, color = C.Strong), keyOption = q.options.getOrNull(q.answer))
                        if (qmap != null) QuestionMapView(app.repo.mapData!!, qmap, Modifier.padding(top = 12.dp))
                        if (q.table.isNotEmpty()) QuestionTable(q.table)
                        Spacer(Modifier.height(14.dp))
                        when (q.kind) {
                            'f' -> Flashcard(q, picked) { knew ->
                                picks[index] = if (knew) 0 else 1
                                store.recordAnswer(q.id, knew)
                            }
                            'u' -> {
                                q.options.forEachIndexed { i, opt -> OptionCard(i, optText(opt, match), picked, answer = q.answer) { pick(i) } }
                                if (answered) {
                                    Spacer(Modifier.height(8.dp))
                                    UnscoredNote(q)
                                    if (onGoogleExplain != null) {
                                        Text(
                                            "Add Google's explanation ›",
                                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
                                            modifier = Modifier.padding(top = 10.dp).clickable { onGoogleExplain() },
                                        )
                                    }
                                } else HintBox(q) { revealed += q.id }
                            }
                            else -> {
                                if (!answered && tried.isNotEmpty()) TryAgain(tried, q.options.size)
                                q.options.forEachIndexed { i, opt -> OptionCard(i, optText(opt, match), picked, q.answer, tried = i in tried) { pick(i) } }
                                if (answered) {
                                    Spacer(Modifier.height(8.dp))
                                    Explanation(q, picked == q.answer, picked, onOpenNotes, onGoogleExplain, onPeek, listen = true)
                                } else HintBox(q) { revealed += q.id }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                  }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { index-- },
                enabled = index > 0,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
            ) { Text("Previous", color = if (index > 0) C.Ink else C.Faint, maxLines = 1, style = TextStyle(fontSize = 14.sp)) }
            if (!answered) {
                OutlinedButton(
                    onClick = { index++ },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                ) { Text("Skip", color = C.Muted, maxLines = 1, style = TextStyle(fontSize = 14.sp)) }
            }
            Button(
                onClick = { index++ },
                enabled = answered,
                modifier = Modifier.weight(1.4f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
                // before an answer it stays readable (in dark mode too): soft accent, not grey on grey
                colors = ButtonDefaults.buttonColors(
                    containerColor = C.AccentFill, contentColor = Color.White,
                    disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f),
                ),
            ) {
                Text(
                    if (index == set.size - 1) "See results" else "Next",
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

/** After a wrong tap: not this one, try another (the answer is not shown; wrong taps are not counted). */
@Composable
private fun TryAgain(tried: List<Int>, options: Int) {
    val left = options - tried.size
    val scale = remember { androidx.compose.animation.core.Animatable(0.85f) }
    LaunchedEffect(tried.size) {
        scale.snapTo(0.85f)
        scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f))
    }
    Row(
        Modifier.padding(bottom = 6.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(RoundedCornerShape(12.dp)).background(C.HighSoft).border(1.dp, C.High, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "Not true. Try another option" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("✗", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = C.High))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                if (tried.size == 1) "Not true – try another option" else "Not this one either – keep going",
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = C.High),
            )
            Text(
                "Option ${tried.joinToString(", ") { "${it + 1}" }} ruled out · $left left. Wrong taps are not counted – find the right one.",
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = C.Ink),
            )
        }
    }
}

@Composable
private fun OptionCard(i: Int, text: String, picked: Int, answer: Int, tried: Boolean = false, onClick: () -> Unit) {
    val answered = picked >= 0
    val isAnswer = i == answer
    val isPicked = i == picked || tried // a wrong option tapped earlier stays marked after the answer is shown
    val (bg, border, ink) = when {
        !answered && tried -> Triple(C.HighSoft, C.High, C.High)
        answered && answer < 0 && isPicked -> Triple(C.AccentSoft, C.Accent, C.Accent)
        answered && isAnswer -> Triple(C.GreenSoft, C.Green, C.Green)
        answered && isPicked -> Triple(C.HighSoft, C.High, C.High)
        else -> Triple(C.Card, C.Line, C.Ink)
    }
    // answered just now: the wrong pick shakes, the right option pulses (not when an answered MCQ is shown again)
    val wasAnswered = remember { answered }
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    val pulse = remember { androidx.compose.animation.core.Animatable(1f) }
    // a wrong tap while the question is open: it shakes
    LaunchedEffect(tried) {
        if (tried && !answered) for (x in listOf(-10f, 9f, -7f, 5f, -3f, 0f)) shake.animateTo(x, androidx.compose.animation.core.tween(45))
    }
    LaunchedEffect(answered) {
        if (!answered || wasAnswered) return@LaunchedEffect
        if (isPicked && !isAnswer && answer >= 0) {
            for (x in listOf(-10f, 9f, -7f, 5f, -3f, 0f)) shake.animateTo(x, androidx.compose.animation.core.tween(45))
        } else if (isAnswer) {
            pulse.animateTo(1.04f, androidx.compose.animation.core.tween(120))
            pulse.animateTo(1f, androidx.compose.animation.core.tween(160))
        }
    }
    // the options come in one after another
    val enter = remember { androidx.compose.animation.core.Animatable(if (wasAnswered) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (enter.value < 1f) {
            kotlinx.coroutines.delay(40L * i)
            enter.animateTo(1f, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
    }
    val bgShown by androidx.compose.animation.animateColorAsState(bg, androidx.compose.animation.core.tween(220), label = "optBg")
    val borderShown by androidx.compose.animation.animateColorAsState(border, androidx.compose.animation.core.tween(220), label = "optBorder")
    Row(
        Modifier
            .padding(vertical = 5.dp)
            .fillMaxWidth()
            .graphicsLayer {
                translationX = shake.value * density
                translationY = (1f - enter.value) * 18 * density
                alpha = enter.value
                scaleX = pulse.value; scaleY = pulse.value
            }
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, borderShown, RoundedCornerShape(12.dp))
            .background(bgShown)
            .pressable(enabled = !answered && !tried, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if ((answered && (isAnswer || isPicked)) || (tried && !answered)) border else C.Chip),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${i + 1}",
                style = TextStyle(
                    fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    color = if ((answered && (isAnswer || isPicked)) || (tried && !answered)) Color.White else C.Muted,
                ),
            )
        }
        Spacer(Modifier.width(12.dp))
        val layout = remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
        Text(
            com.appsc.prep.data.McqMarks.paint(androidx.compose.ui.text.AnnotatedString(text), "o$i", LocalMcqMark.current?.marks.orEmpty()),
            style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = ink),
            onTextLayout = { layout.value = it },
            modifier = Modifier.weight(1f),
        )
        if (answered && isAnswer) Icon(Icons.Filled.CheckCircle, null, tint = C.Green, modifier = Modifier.size(22.dp))
        if (isPicked && !isAnswer && answer >= 0 && (answered || tried)) Icon(Icons.Filled.Cancel, null, tint = C.High, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Flashcard(q: Question, picked: Int, onGrade: (Boolean) -> Unit) {
    var revealed by rememberSaveable(q.id) { mutableStateOf(picked >= 0) }
    if (!revealed) {
        OutlinedButton(
            onClick = { revealed = true },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text("Show answer", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Accent)) }
        Text(
            "This paper printed only the answer, so there are no options. Recall it, then check.",
            style = TextStyle(fontSize = 13.sp, color = C.Muted),
            modifier = Modifier.padding(top = 8.dp),
        )
        return
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.AccentSoft).padding(16.dp),
    ) {
        Text("ANSWER", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
        Text(
            q.answerText.removePrefix("ANS.").trim().ifBlank { "—" },
            style = TextStyle(fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, color = C.Navy),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    Spacer(Modifier.height(12.dp))
    if (picked < 0) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onGrade(false) },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Didn't know", color = C.High) }
            Button(
                onClick = { onGrade(true) },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.Green),
            ) { Text("I knew it") }
        }
    } else {
        Text(
            if (picked == 0) "Marked as known" else "Marked as not known — it will come back in \"Retry wrong answers\"",
            style = TextStyle(fontSize = 14.sp, color = if (picked == 0) C.Green else C.High, fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun UnscoredNote(q: Question) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.MedSoft).padding(14.dp),
    ) {
        Text(
            if (q.cancelled) "Cancelled by APPSC — practice only" else "No official answer key",
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = C.Med),
        )
        Text(
            if (q.cancelled && q.answer >= 0) "APPSC deleted this question. The bank's suggested answer is shown in green; it is not scored."
            else "This question is not scored. Check the answer in your notes.",
            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** "Review all" read aloud: what is being read now ("q", "o", "a", "x0", "e1", "n0" - [com.appsc.prep.data.McqSpeech.marked]); "" when not listening. */
private val LocalReading = androidx.compose.runtime.compositionLocalOf { "" }

/** While listening: a tap on a line reads from there (the line's mark), as in the notes reader; null when not listening. */
private val LocalReadFrom = androidx.compose.runtime.compositionLocalOf<((String) -> Unit)?> { null }

/** The MCQ being marked: its markers, whether the marker is on, its pen, and how to save a change. */
internal class MarkCtx(val marks: Map<String, Int>, val on: Boolean, val pen: Int, val set: (Map<String, Int>) -> Unit)

/** The markers of the MCQ on screen (null where an MCQ's words cannot be marked). */
private val LocalMcqMark = androidx.compose.runtime.compositionLocalOf<MarkCtx?> { null }

/**
 * Above the question: Auto-mark (the APPSC trap points) and Clear marks, and the colour key once the MCQ has marks.
 * Words are marked by hand from the selection menu (select words, then a pen colour beside Meaning).
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun MarkerBar(count: Int, onAuto: () -> Unit, onClear: () -> Unit) {
    @Composable
    fun Chip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
        Row(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, C.Line, RoundedCornerShape(16.dp))
                .background(C.Card)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = C.Muted, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = C.Muted))
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        Chip("Auto-mark", androidx.compose.material.icons.Icons.Filled.AutoAwesome, onAuto)
        if (count > 0) Chip("Clear marks", androidx.compose.material.icons.Icons.Filled.Close, onClear)
    }
    if (count > 0) FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        com.appsc.prep.data.McqMarks.key.forEach { (fill, ink, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(fill).border(1.dp, ink, CircleShape))
                Spacer(Modifier.width(4.dp))
                Text(label, style = TextStyle(fontSize = 11.sp, color = C.Muted))
            }
        }
    }
}

/** The first part read aloud for [mark] ("x1" -> "x1.0"; "q.2" -> "q.2"), or -1. */
private fun partOf(marks: List<String>, mark: String) = marks.indexOfFirst { it == mark || it.startsWith("$mark.") }

/**
 * The pointer while listening: the part being read is kept in view and, when [paint], highlighted as a block. A part
 * read sentence by sentence ("x0.2") is in view through its line's mark ("x0"); its sentence is painted by [reading].
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.readingMark(mark: String, paint: Boolean = true): Modifier {
    val now = LocalReading.current
    val on = mark.isNotEmpty() && (now == mark || now.startsWith("$mark."))
    val req = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val room = with(androidx.compose.ui.platform.LocalDensity.current) { 320.dp.toPx() }
    // like the notes reader: the line being read is scrolled up into the upper part of the screen, clear of the
    // buttons at the bottom (the area asked to be in view runs well below the line)
    LaunchedEffect(on, now) {
        if (on) runCatching {
            req.bringIntoView(androidx.compose.ui.geometry.Rect(0f, -24f, size.width.toFloat(), size.height + room))
        }
    }
    val readFrom = LocalReadFrom.current
    val tap = if (readFrom != null && mark.isNotEmpty() && mark != "q") Modifier.pointerInput(mark, readFrom) { detectTapGestures { readFrom(mark) } } else Modifier
    return this.onSizeChanged { size = it }.bringIntoViewRequester(req).then(tap)
        .then(if (on) Modifier.clip(RoundedCornerShape(6.dp)).background(if (paint) READING else READING_LINE) else Modifier)
}

/** The part being read: a whole line or block, and inside a line the sentence being spoken. */
private val READING get() = C.soft(Color(0xFFFFE08A))
private val READING_LINE get() = C.soft(Color(0xFFFFF4C9))
private val READING_SENTENCE get() = C.soft(Color(0xFFFFD43B))

/** [this] with the sentence of line [mark] being read highlighted (the same sentences [com.appsc.prep.data.McqSpeech] speaks). */
@Composable
private fun androidx.compose.ui.text.AnnotatedString.reading(mark: String): androidx.compose.ui.text.AnnotatedString {
    val now = LocalReading.current
    if (mark.isEmpty() || !now.startsWith("$mark.")) return this
    val k = now.substring(mark.length + 1).toIntOrNull() ?: return this
    val r = remember(text) { com.appsc.prep.data.McqSpeech.sentenceRanges(text) }.getOrNull(k) ?: return this
    return androidx.compose.ui.text.AnnotatedString.Builder(this).apply {
        addStyle(SpanStyle(background = READING_SENTENCE), r.first, (r.last + 1).coerceAtMost(length))
    }.toAnnotatedString()
}

@Composable
private fun Explanation(q: Question, correct: Boolean, picked: Int, onOpenNotes: (Int, Int, Int) -> Unit, onGoogle: (() -> Unit)? = null, onPeek: (() -> Unit)? = null, review: Boolean = false, listen: Boolean = false) {
    // in practice: the explanation read aloud on request (answer, explanation, additional information, notes lines),
    // with the same pointer as Review all; it stops when the next question shows
    val app = LocalApp.current
    val speech = if (listen) app.platform.speech else null
    val pb = speech?.playback?.value
    val pageId = "x:${q.id}"
    val reading = pb?.active == true && pb.pageId == pageId
    var marks by remember(q.id) { mutableStateOf(emptyList<String>()) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.DisposableEffect(q.id) { onDispose { if (speech?.playback?.value?.pageId == pageId) speech.stop() } }
    fun listenNow() {
        val sp = speech ?: return
        scope.launch {
            app.repo.abbreviations
            app.repo.checkedAcronyms
            val notes = runCatching {
                com.appsc.prep.data.NotesExcerpt.forMcq(q, app.repo.book(q.book), app.repo.noteLinks[q.id], app.repo.mcq(q.book).placeOf(q.id))?.third
            }.getOrNull().orEmpty()
            // what the box shows: from the answer on (not the question, which was just read on screen)
            val parts = com.appsc.prep.data.McqSpeech.marked(q, 1, 1, withOptions = false, notes = notes, explain = true)
                .filter { !it.first.startsWith("q") && it.first != "o" }
            marks = parts.map { it.first }
            sp.play(com.appsc.prep.ui.components.SpeechPage(pageId, "Explanation", parts.map { it.second }), 0, app.store.speechRate) { null }
        }
    }
    val readFromHere: ((String) -> Unit)? = if (reading) { m -> partOf(marks, m).takeIf { it >= 0 }?.let { speech?.seek(it) } } else LocalReadFrom.current
    androidx.compose.runtime.CompositionLocalProvider(
        LocalReading provides (if (reading) marks.getOrNull(pb!!.part).orEmpty() else LocalReading.current),
        LocalReadFrom provides readFromHere,
    ) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (correct || review) C.GreenSoft else C.HighSoft)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (correct && !review) "Correct!" else "Answer: (${q.answer + 1}) ${q.options.getOrElse(q.answer) { "" }}",
                style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = if (correct || review) C.Green else C.High),
                modifier = Modifier.weight(1f).readingMark("a"),
            )
            if (speech != null) {
                IconButton(
                    onClick = { if (!reading) listenNow() else if (pb?.playing == true) speech.pause() else speech.resume() },
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(if (reading) C.AccentFill else C.Card),
                ) {
                    Icon(
                        if (reading && pb?.playing == true) Icons.Filled.Pause else androidx.compose.material.icons.Icons.Outlined.Headphones,
                        if (reading && pb?.playing == true) "Pause" else "Listen to the explanation",
                        tint = if (reading) Color.White else C.Accent,
                    )
                }
            }
        }
        if (q.solution.isNotEmpty()) {
            Solution(q, correct, picked)
        } else if (q.explanation.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text("EXPLANATION", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Muted, letterSpacing = 0.8.sp))
            // a wrong answer: the sentence that says why the picked option is wrong is highlighted
            val why = remember(q.id, picked, correct) {
                if (correct || picked < 0) null else com.appsc.prep.data.WrongPick.sentence(q.explanation, q.stem, q.options, q.answer, picked)
            }
            if (why != null) {
                Text(
                    "Highlighted: why option (${picked + 1}) is wrong",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.High),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            val md = remember(q.id, q.explanation) {
                if (com.appsc.prep.data.MarkdownText.looksLike(q.explanation)) com.appsc.prep.data.MarkdownText.blocks(q.explanation) else null
            }
            // pasted markdown (tables, **bold**, # headings, - bullets) laid out like the notes
            if (md != null) {
                if (why != null) {
                    Text(
                        q.explanation.substring(why.first, why.last + 1).replace("**", "").replace("|", " "),
                        style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = C.ink(Color(0xFF7F1D1D))),
                        modifier = Modifier.padding(top = 4.dp).background(C.soft(Color(0xFFFFD9D9))),
                    )
                }
                Column(Modifier.padding(top = 2.dp).readingMark("x0")) { md.forEach { com.appsc.prep.ui.components.BlockView(it, 0.875f) } }
            } else Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    append(q.explanation)
                    if (why != null) {
                        addStyle(
                            androidx.compose.ui.text.SpanStyle(background = C.soft(Color(0xFFFFD9D9)), fontWeight = FontWeight.SemiBold, color = C.ink(Color(0xFF7F1D1D))),
                            why.first, why.last + 1,
                        )
                    }
                }.reading("x0"),
                style = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = C.Body),
                modifier = Modifier.padding(top = 4.dp).readingMark("x0", paint = false),
            )
        }
        if (q.solution.isEmpty() && q.extra.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("ADDITIONAL INFORMATION", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
            q.extra.forEachIndexed { i, it -> Bullet(it, C.Ink, "e$i") }
        }
        FromNotes(q, onOpenNotes, onPeek)
        if (q.technique.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("WHAT THIS QUESTION TRAINS", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
            Text(q.technique, style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body), modifier = Modifier.padding(top = 4.dp))
        }
        val oneliner = LocalApp.current.repo.oneliner
        val review = remember(q.id, picked) { if (oneliner) emptyList() else Techniques.review(q, picked) }
        if (review.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("WHY IT WENT WRONG · TECHNIQUE", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
            review.forEach {
                Text("• $it", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body), modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (onGoogle != null) {
            Text(
                "Replace this explanation with Google's ›",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
                modifier = Modifier.padding(top = 10.dp).clickable { onGoogle() },
            )
        }
        if (q.notes.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("EXAM NOTE", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.ExamInk, letterSpacing = 0.8.sp))
            q.notes.forEach {
                Text("• $it", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body), modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
    }
}

/** **bold** marks in an explanation bullet as bold spans. */
private fun boldRuns(text: String, color: Color) = androidx.compose.ui.text.buildAnnotatedString {
    text.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = color)) { append(part) }
        else append(part)
    }
}

/** Coaching-app style explanation: the correct option, the solution bullets, then additional information. */
@Composable
private fun Solution(q: Question, correct: Boolean, picked: Int) {
    val ink = C.Ink
    Spacer(Modifier.height(10.dp))
    Text("SOLUTION", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Muted, letterSpacing = 0.8.sp))
    if (q.answer in q.options.indices) {
        Text(
            boldRuns("The correct answer is **Option (${q.answer + 1})** i.e. **${q.options[q.answer]}**", ink),
            style = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = C.Body),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    // a wrong answer: the sentence that says why the picked option is wrong
    val why = remember(q.id, picked, correct) {
        if (correct || picked < 0) null else com.appsc.prep.data.WrongPick.sentence(q.explanation, q.stem, q.options, q.answer, picked)
    }
    if (why != null) {
        Text(
            "Why option (${picked + 1}) is wrong: " + q.explanation.substring(why.first, why.last + 1),
            style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = C.ink(Color(0xFF7F1D1D))),
            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).background(C.soft(Color(0xFFFFD9D9))).padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
    q.solution.forEachIndexed { i, it -> Bullet(it, ink, "x$i") }
    if (q.extra.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text("ADDITIONAL INFORMATION", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
        q.extra.forEachIndexed { i, it -> Bullet(it, ink, "e$i") }
    }
}

@Composable
private fun Bullet(text: String, ink: Color, mark: String = "") {
    androidx.compose.foundation.layout.Row(Modifier.padding(top = 5.dp).readingMark(mark, paint = false)) {
        Text("•", style = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = C.Body), modifier = Modifier.padding(end = 8.dp))
        Text(boldRuns(text, ink).reading(mark), style = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = C.Body))
    }
}

/**
 * "Stuck?": one tap shows the answer and the trick that gets there - for the latest papers their worked solution
 * (method, steps, the words that give it away, the fact to remember), else the tested techniques of APPSC: Cracked.
 * Like "From the notes", picking afterwards counts as a normal answer (no "answer seen" mark), so it is done.
 */
@Composable
private fun HintBox(q: Question, onReveal: () -> Unit) {
    val app = LocalApp.current
    // read off the main thread, one small shard at a time ([com.appsc.prep.data.Repository.solvedFor])
    val solvedState = androidx.compose.runtime.produceState<com.appsc.prep.data.Solved?>(null, q.id) { value = app.repo.solvedFor(q.id) }
    val solved = solvedState.value
    val hints = remember(q.id) { Techniques.hints(q) }
    val hasAnswer = q.answer in q.options.indices
    if (!hasAnswer && hints.isEmpty() && q.technique.isBlank() && solved == null) return
    var open by rememberSaveable(q.id) { mutableStateOf(false) }
    Spacer(Modifier.height(10.dp))
    if (!open) {
        OutlinedButton(
            onClick = { open = true; if (hasAnswer) onReveal() },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text("Stuck? Show the answer and the trick", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Accent)) }
        return
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.AccentSoft).padding(14.dp)) {
        if (hasAnswer) {
            Text("ANSWER", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Green, letterSpacing = 0.8.sp))
            Text(
                "(${q.answer + 1}) ${q.options[q.answer]}",
                style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = C.Green),
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
        }
        if (solved != null) {
            Text(
                "HOW TO CRACK IT · ${solved.method.uppercase()}",
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp),
            )
            if (solved.tricks.isNotEmpty()) {
                Text(
                    "Tricks: " + solved.tricks.joinToString(" · "),
                    style = TextStyle(fontSize = 12.sp, color = C.Muted), modifier = Modifier.padding(top = 2.dp),
                )
            }
            solved.steps.forEachIndexed { i, st ->
                Text("${i + 1}. $st", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body), modifier = Modifier.padding(top = 4.dp))
            }
            if (solved.keys.isNotEmpty()) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = C.Ink)) { append("Words that give it away: ") }
                        solved.keys.forEachIndexed { i, (w, why) ->
                            if (i > 0) append("  ·  ")
                            withStyle(SpanStyle(background = C.soft(Color(0xFFFEF3C7)), textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline, fontWeight = FontWeight.SemiBold, color = C.ink(Color(0xFF92400E)))) { append(w) }
                            if (why.isNotBlank()) append(" — $why")
                        }
                    },
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = C.Body),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (solved.fact.isNotBlank()) {
                Text("✓ Remember: ${solved.fact}", style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = C.Green), modifier = Modifier.padding(top = 6.dp))
            }
        } else {
            Text("THE TRICK", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
            if (q.technique.isNotBlank()) {
                Text("This question: ${q.technique}", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = C.Ink), modifier = Modifier.padding(top = 4.dp))
            }
            hints.forEach {
                Text("• $it", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body), modifier = Modifier.padding(top = 4.dp))
            }
            if (hasAnswer && q.explanation.isNotBlank()) {
                Text("Why: ${q.explanation}", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body), modifier = Modifier.padding(top = 6.dp))
            }
        }
        Text(
            "Now pick it: it counts like any answer (no \"answer seen\" mark), so it won't come back.",
            style = TextStyle(fontSize = 12.sp, color = C.Muted),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private fun optText(opt: String, match: com.appsc.prep.data.MatchLayout?) = if (match != null) com.appsc.prep.data.MatchLayout.option(opt) else opt

/** The question text; a "Match List I with List II" question is drawn as the paper's two-list table. */
@Composable
private fun StemText(stem: String, match: com.appsc.prep.data.MatchLayout?, style: TextStyle, keyOption: String? = null) {
    if (match == null) {
        val pairs = remember(stem) { com.appsc.prep.data.PairsLayout.parse(stem) }
        if (pairs == null) {
            // listening: the line being read ("q.2") is highlighted
            val now = LocalReading.current
            val at = if (now.startsWith("q.")) now.substring(2).toIntOrNull() else null
            val readFrom = LocalReadFrom.current
            val layout = remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
            val mk = LocalMcqMark.current
            if (at == null) Text(
                com.appsc.prep.data.McqMarks.paint(androidx.compose.ui.text.AnnotatedString(stem), "s", mk?.marks.orEmpty()),
                style = style,
                onTextLayout = { layout.value = it },
            ) else Text(
                com.appsc.prep.data.McqMarks.paint(buildAnnotatedString {
                    append(stem)
                    var pos = 0
                    var n = 0
                    for (line in stem.split("\n")) {
                        if (line.isNotBlank()) {
                            if (n == at) addStyle(SpanStyle(background = READING), pos, pos + line.length)
                            n++
                        }
                        pos += line.length + 1
                    }
                }, "s", mk?.marks.orEmpty()),
                style = style,
                // a tap on a statement line reads from it
                onTextLayout = { layout.value = it },
                modifier = Modifier.pointerInput(stem, readFrom) {
                    detectTapGestures { pos ->
                        val l = layout.value ?: return@detectTapGestures
                        val before = stem.substring(0, l.getOffsetForPosition(pos).coerceIn(0, stem.length))
                        val line = before.split("\n").filter { it.isNotBlank() }.size - (if (before.substringAfterLast("\n").isBlank()) 0 else 1)
                        readFrom?.invoke("q.${line.coerceAtLeast(0)}")
                    }
                },
            )
        } else {
            if (pairs.intro.isNotBlank()) Text(pairs.intro, style = style)
            PairsTable(pairs)
            if (pairs.outro.isNotBlank()) Text(pairs.outro, style = style, modifier = Modifier.padding(top = 10.dp))
        }
        return
    }
    if (match.intro.isNotBlank()) Text(match.intro, style = style)
    // after Auto-mark: each List I item with its keyed partner from List II
    MatchTable(match, if (LocalMcqMark.current?.marks?.containsKey("m:0") == true && keyOption != null) matchKey(match, keyOption) else null)
    if (match.outro.isNotBlank()) Text(match.outro, style = style.copy(fontWeight = FontWeight.Normal, fontSize = style.fontSize * 0.94f), modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun PairsTable(p: com.appsc.prep.data.PairsLayout) {
    val cell = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = C.Ink)
    val head = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, color = C.Navy, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    val lab = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = C.Muted, fontWeight = FontWeight.SemiBold)
    @Composable
    fun Divider() = Box(Modifier.width(1.dp).fillMaxHeight().background(C.Line))
    Column(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, C.Line, RoundedCornerShape(10.dp)),
    ) {
        if (p.headLeft.isNotBlank()) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(C.AccentSoft)) {
                Box(Modifier.width(40.dp))
                Divider()
                Text(p.headLeft, style = head, modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 8.dp))
                Divider()
                Text(p.headRight, style = head, modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 8.dp))
            }
        }
        p.items.forEachIndexed { r, (l, a, b) ->
            if (r > 0 || p.headLeft.isNotBlank()) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(if (r % 2 == 1) C.Surface else C.Card)) {
                Text("$l.", style = lab.copy(textAlign = TextAlign.Center), modifier = Modifier.width(40.dp).padding(vertical = 8.dp))
                Divider()
                Text(a, style = cell, modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp))
                Divider()
                Text(b, style = cell, modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp))
            }
        }
    }
}

@Composable
/** The keyed option of a match question ("3 4 2 1", "A-3, B-4 ...") as List I label -> List II label; null when it cannot be read. */
private fun matchKey(m: com.appsc.prep.data.MatchLayout, opt: String): Map<String, String>? {
    val norm = { x: String -> x.trim('(', ')', ' ', '.').uppercase() }
    val pairs = Regex("""\(?([A-Ha-h1-8]|[ivxIVX]{1,4})\)?\s*[-–→]\s*\(?([ivxIVX]{1,4}|[1-8]|[A-Ha-h])\)?""").findAll(opt).toList()
    if (pairs.size >= 2) return pairs.associate { norm(it.groupValues[1]) to norm(it.groupValues[2]) }
    val toks = Regex("""[ivxIVX]{1,4}|\d|[A-Ha-h]""").findAll(opt).map { norm(it.value) }.toList()
    if (toks.size != m.left.size) return null
    return m.left.mapIndexed { i, (l, _) -> norm(l) to toks[i] }.toMap()
}

@Composable
private fun MatchTable(m: com.appsc.prep.data.MatchLayout, key: Map<String, String>? = null) {
    val cell = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = C.Ink)
    val head = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, color = C.Navy, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    val lab = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, color = C.Muted, fontWeight = FontWeight.SemiBold)
    @Composable
    fun Divider() = Box(Modifier.width(1.dp).fillMaxHeight().background(C.Line))
    Column(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, C.Line, RoundedCornerShape(10.dp)),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(C.AccentSoft)) {
            Text(
                "List I" + if (m.leftTitle.isNotBlank()) "\n(${m.leftTitle})" else "",
                style = head, modifier = Modifier.weight(1.1f).padding(horizontal = 6.dp, vertical = 8.dp),
            )
            Divider()
            Text(
                "List II" + if (m.rightTitle.isNotBlank()) "\n(${m.rightTitle})" else "",
                style = head, modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
        for (r in 0 until maxOf(m.left.size, m.right.size)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(if (r % 2 == 1) C.Surface else C.Card)) {
                Row(Modifier.weight(1.1f).padding(horizontal = 8.dp, vertical = 8.dp)) {
                    m.left.getOrNull(r)?.let { (l, t) ->
                        Text("$l.", style = lab, modifier = Modifier.width(28.dp))
                        Column {
                            Text(t, style = cell)
                            key?.get(l.trim('(', ')', ' ', '.').uppercase())?.let { k ->
                                // List II's own label as printed ("iii", "3")
                                val partner = m.right.firstOrNull { it.first.trim('(', ')', ' ', '.').uppercase() == k }?.first?.trim('(', ')', ' ', '.') ?: k
                                Text(
                                    "→ $partner",
                                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.ink(Color(0xFF0B6B2B)), textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                                    modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(4.dp)).background(C.soft(Color(0xFFC8F2D0))).padding(horizontal = 4.dp),
                                )
                            }
                        }
                    }
                }
                Divider()
                Row(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp)) {
                    m.right.getOrNull(r)?.let { (l, t) ->
                        Text("$l.", style = lab, modifier = Modifier.width(34.dp))
                        Text(t, style = cell)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionTable(rows: List<List<String>>) {
    val cols = rows.maxOf { it.size }
    Box(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, C.Line, RoundedCornerShape(10.dp))
            .horizontalScroll(rememberScrollState()),
    ) {
        Column {
            rows.forEachIndexed { ri, r ->
                Row(Modifier.height(IntrinsicSize.Min).background(if (ri == 0) C.AccentSoft else if (ri % 2 == 0) C.Surface else C.Card)) {
                    for (c in 0 until cols) {
                        Text(
                            r.getOrElse(c) { "" },
                            style = TextStyle(
                                fontSize = 14.sp, lineHeight = 19.sp, color = if (ri == 0) C.Navy else C.Body,
                                fontWeight = if (ri == 0) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            modifier = Modifier.width(if (cols <= 2) 160.dp else 130.dp).fillMaxHeight().padding(8.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The finished MCQs of a section / subsection / day, one after another: the question, every option with the key in
 * green, how it went the latest time, and the explanation - to read through instead of answering them all again.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ReviewList(
    set: List<Question>,
    pool: List<Question>,
    onNext: (String) -> Unit,
    onOpenNotes: (book: Int, row: Int, sec: Int) -> Unit,
    onShow: (Question?) -> Unit = {},
) {
    val store = LocalApp.current.store
    var filter by rememberSaveable { mutableStateOf("all") }
    val right = set.count { store.answers[it.id] == true }
    val wrong = set.count { store.answers[it.id] == false }
    val notAnswered = set.size - right - wrong
    val left = pool.size - pool.count { store.attempted(it.id) }
    val shownSet = when (filter) {
        "wrong" -> set.filter { store.answers[it.id] == false }
        "right" -> set.filter { store.answers[it.id] == true }
        "seen" -> set.filter { it.id !in store.answers }
        else -> set
    }
    // one MCQ at a time, like the quiz: Previous / Next at the bottom
    var pos by rememberSaveable(filter) { mutableStateOf(0) }
    val at = pos.coerceIn(0, (shownSet.size - 1).coerceAtLeast(0))
    val current = shownSet.getOrNull(at)
    androidx.compose.runtime.SideEffect { onShow(current) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // listen and revise: each MCQ read aloud (question, answer, explanation), one after another; the screen follows
    val app = LocalApp.current
    val speech = app.platform.speech
    val pb = speech?.playback?.value
    var mine by remember { mutableStateOf(false) }
    var withOptions by rememberSaveable { mutableStateOf(false) }
    var chooseVoice by remember { mutableStateOf(false) }
    val ours = mine && pb?.active == true
    // what each part of an MCQ being read is on screen, for the pointer
    val spoken = remember { androidx.compose.runtime.mutableStateMapOf<String, List<String>>() }
    fun listen(from: Int) {
        val sp = speech ?: return
        val list = shownSet
        if (from !in list.indices) return
        val opts = withOptions
        val explain = store.listenExplain
        scope.launch {
            app.repo.abbreviations
            app.repo.checkedAcronyms
            // "From your notes" is read too: the same lines the explanation shows
            val bookIds = list.map { it.book }.distinct().take(2)
            val books = bookIds.associateWith { app.repo.book(it) }
            val filed = list.filter { it.book in books }.associate { it.id to app.repo.mcq(it.book).placeOf(it.id) }
            fun page(i: Int): com.appsc.prep.ui.components.SpeechPage {
                val q = list[i]
                val notes = if (!explain) emptyList() else runCatching {
                    books[q.book]?.let { com.appsc.prep.data.NotesExcerpt.forMcq(q, it, app.repo.noteLinks[q.id], filed[q.id])?.third }
                }.getOrNull().orEmpty()
                val marked = com.appsc.prep.data.McqSpeech.marked(q, i + 1, list.size, opts, notes, explain)
                spoken[q.id] = marked.map { it.first }
                return com.appsc.prep.ui.components.SpeechPage("q:${q.id}", "MCQ ${i + 1} of ${list.size}", marked.map { it.second })
            }
            var cursor = from
            mine = true
            sp.play(page(from), 0, store.speechRate) {
                cursor += 1
                if (cursor < list.size) page(cursor) else null
            }
        }
    }
    fun stopListening() {
        if (mine) speech?.stop()
        mine = false
    }
    fun go(to: Int) {
        pos = to
        scope.launch { listState.scrollToItem(1) }
        if (ours) listen(to)
    }
    // the screen shows the MCQ being read
    LaunchedEffect(pb?.pageId, ours) {
        if (ours) {
            val i = shownSet.indexOfFirst { "q:${it.id}" == pb?.pageId }
            if (i >= 0 && i != pos) {
                pos = i
                listState.scrollToItem(1)
            }
        }
    }
    LaunchedEffect(filter) { if (mine && pb?.active == true && shownSet.none { "q:${it.id}" == pb.pageId }) stopListening() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { stopListening() } }
    if (chooseVoice) VoiceDialog { chooseVoice = false }
    Column(Modifier.fillMaxSize()) {
    // long-press any text of the review (question, options, explanation) for Meaning / Copy, as in the quiz
    DictionaryArea(onOpenNotes, Modifier.weight(1f)) {
    PageList(Modifier.fillMaxSize(), state = listState, max = 900.dp) {
        item(key = "review-head") {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = C.Green, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (left == 0) "All ${pool.size} finished" else "Review all ${set.size} · ${pool.size - left} finished",
                        style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = C.Ink),
                    )
                }
                Text(
                    "Every MCQ here with its answer and explanation, answered or not — read through them, no need to answer.",
                    style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    @Composable
                    fun chip(label: String, n: Int, key: String, ink: Color, bg: Color, m: Modifier) {
                        val on = filter == key
                        Column(
                            m.clip(RoundedCornerShape(10.dp))
                                .background(if (on) bg else C.Chip)
                                .border(1.5.dp, if (on) ink else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable(enabled = n > 0 || key == "all") { filter = key }
                                .padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$n", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (n > 0) ink else C.Faint))
                            Text(label, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (n > 0) ink else C.Faint), maxLines = 1)
                        }
                    }
                    chip("All", set.size, "all", C.ExamInk, C.ExamBg, Modifier.weight(1f))
                    chip("Correct", right, "right", C.Green, C.GreenSoft, Modifier.weight(1f))
                    chip("Wrong", wrong, "wrong", C.High, C.HighSoft, Modifier.weight(1f))
                    chip("Not answered", notAnswered, "seen", C.Med, C.MedSoft, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (left > 0) {
                        Button(
                            onClick = { onNext("new") },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                        ) { Text("Practise $left left", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1) }
                    }
                    if (wrong > 0) {
                        OutlinedButton(
                            onClick = { onNext("wrong") },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                        ) { Text("Retry $wrong wrong", color = C.High, style = TextStyle(fontSize = 13.sp), maxLines = 1) }
                    }
                    OutlinedButton(
                        onClick = { onNext("all") },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                    ) { Text("Practise again", color = C.Ink, style = TextStyle(fontSize = 13.sp), maxLines = 1) }
                }
                if (speech != null && shownSet.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.AccentSoft).padding(12.dp)) {
                        Text("LISTEN AND REVISE", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
                        Text(
                            if (ours) "Reading question ${at + 1} of ${shownSet.size}: the question, its answer" + (if (store.listenExplain) ", then the explanation." else ".")
                            else "Hear every question here with its answer" + (if (store.listenExplain) " and explanation" else "") + ", one after another. Keeps playing with the screen locked.",
                            style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Body),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        // what to hear: a quick question-and-answer run, or with the explanation
                        Spacer(Modifier.height(8.dp))
                        Text("WHAT TO HEAR", style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = C.Muted, letterSpacing = 0.6.sp))
                        Row(Modifier.padding(top = 4.dp).fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(10.dp)).background(C.Card).border(1.dp, C.Accent, RoundedCornerShape(10.dp))) {
                            listOf(false to "Question + answer", true to "Question + answer + explanation").forEach { (ex, label) ->
                                val on = store.listenExplain == ex
                                Box(
                                    Modifier.weight(1f).fillMaxHeight().background(if (on) C.AccentFill else Color.Transparent)
                                        .clickable { if (!on) { store.changeListenExplain(ex); if (ours) listen(at) } }
                                        .padding(horizontal = 6.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(label, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else C.Accent, textAlign = TextAlign.Center))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            @Composable
                            fun pill(label: String, on: Boolean = false, onClick: () -> Unit) = Text(
                                label,
                                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else C.Accent),
                                modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(if (on) C.AccentFill else C.Card)
                                    .border(1.dp, C.Accent, RoundedCornerShape(18.dp)).clickable(onClick = onClick)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                            when {
                                ours && pb?.playing == true -> pill("❚❚  Pause", on = true) { speech.pause() }
                                ours -> pill("▶  Resume", on = true) { speech.resume() }
                                else -> pill("▶  Listen from question ${at + 1}", on = true) { listen(at) }
                            }
                            if (ours) pill("■  Stop") { stopListening() }
                            val rates = listOf(0.8f, 1f, 1.25f, 1.5f, 1.75f)
                            pill("Speed ${store.speechRate.toString().removeSuffix(".0")}×") {
                                val r = rates[(rates.indexOfFirst { it >= store.speechRate - 0.01f }.coerceAtLeast(0) + 1) % rates.size]
                                store.changeSpeechRate(r)
                                speech.setRate(r)
                            }
                            pill(if (withOptions) "Options: read" else "Options: skip") {
                                withOptions = !withOptions
                                if (ours) listen(at)
                            }
                            pill("Voice") { chooseVoice = true }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        shownSet.getOrNull(at)?.let { q ->
            val i = at
            item(key = "rv-${q.id}") {
                val result = store.answers[q.id]
                Column(
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp)).border(1.dp, C.Line, RoundedCornerShape(14.dp))
                        .background(C.Card).padding(14.dp),
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag("Question ${i + 1} of ${shownSet.size}", C.AccentSoft, C.Accent)
                        when (result) {
                            true -> Tag("✓ You got it right", C.GreenSoft, C.Green)
                            false -> Tag("✗ You answered wrong", C.HighSoft, C.High)
                            null -> if (q.id in store.seen) Tag("Answer seen", C.MedSoft, C.Med) else Tag("Not attempted", C.Chip, C.Muted)
                        }
                        if (q.appsc) Tag("APPSC", C.ExamBg, C.ExamInk)
                        if (q.source.isNotBlank()) Tag(q.source)
                        if (q.kind != 'f') Tag("Pattern · " + com.appsc.prep.data.McqPattern.of(q).label, C.ExamBg, C.ExamInk)
                            for (tg in q.tags) when (tg) {
                            "outdated" -> Tag("⚠ Outdated", C.HighSoft, C.High)
                            "added" -> Tag("Option added", C.AccentSoft, C.Accent)
                            "disputed" -> Tag("Disputed", C.MedSoft, C.Med)
                                "updated" -> Tag("Updated to latest", C.GreenSoft, C.Green)
                                "repaired" -> Tag("Repaired from the paper", C.AccentSoft, C.Accent)
                                "optgen" -> Tag("Options written by the app", C.MedSoft, C.Med)
                                else -> {}
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val match = remember(q.id, q.stem) { com.appsc.prep.data.MatchLayout.parse(q.stem, q.options) }
                    val readingNow = if (ours && pb?.pageId == "q:${q.id}") spoken[q.id]?.getOrNull(pb.part).orEmpty() else ""
                    val readFrom: ((String) -> Unit)? = if (readingNow.isEmpty()) null else { m ->
                        val i = partOf(spoken[q.id].orEmpty(), m)
                        if (i >= 0) speech?.seek(i)
                    }
                    // Auto-mark in the review too: the same marks as in the quiz (kept per MCQ)
                    val rMarks = store.mcqMarks[q.id].orEmpty()
                    if (q.kind != 'f') MarkerBar(
                        count = rMarks.size,
                        onAuto = {
                            val auto = com.appsc.prep.data.McqMarks.auto(q, app.repo.trapMarks[q.id], true, options = match == null) +
                                (if (match != null) mapOf("m:0" to com.appsc.prep.data.McqMarks.RIGHT) else emptyMap())
                            store.setMcqMarks(q.id, auto + rMarks)
                        },
                        onClear = { store.setMcqMarks(q.id, emptyMap()) },
                    )
                    androidx.compose.runtime.CompositionLocalProvider(LocalReading provides readingNow, LocalReadFrom provides readFrom, LocalMcqMark provides MarkCtx(rMarks, false, 0) { store.setMcqMarks(q.id, it) }) {
                    Column(Modifier.fillMaxWidth().readingMark("qall").readingMark("q", paint = false)) {
                        val qmap = app.repo.questionMaps[q.id]?.takeIf { app.repo.mapData != null }
                        StemText(if (qmap != null) com.appsc.prep.data.QuestionMap.stem(q.stem) else q.stem, match, TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium, color = C.Strong), keyOption = q.options.getOrNull(q.answer))
                        if (qmap != null) QuestionMapView(app.repo.mapData!!, qmap, Modifier.padding(top = 12.dp))
                        if (q.table.isNotEmpty()) QuestionTable(q.table)
                    }
                    Spacer(Modifier.height(8.dp))
                    when {
                        q.kind == 'f' -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.AccentSoft).padding(14.dp)) {
                            Text("ANSWER", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp))
                            Text(q.answerText.removePrefix("ANS.").trim().ifBlank { "—" }, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.Navy))
                        }
                        else -> {
                            // the option picked the latest time (kept since 3.54): a wrong pick shows in red beside the key
                            val mine = store.picks[q.id]?.takeIf { it in q.options.indices }
                            val shownPick = mine ?: if (q.answer >= 0) q.answer else -1
                            Column(Modifier.readingMark("o")) {
                                q.options.forEachIndexed { oi, opt -> OptionCard(oi, optText(opt, match), picked = shownPick, answer = q.answer) {} }
                            }
                            if (mine != null && q.scored && mine != q.answer) {
                                Text(
                                    "Your answer: (${mine + 1}) ${q.options[mine]}",
                                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.High),
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (!q.scored) UnscoredNote(q)
                            else Explanation(q, correct = mine == null || mine == q.answer, picked = mine ?: q.answer, onOpenNotes = onOpenNotes, review = mine == null || mine == q.answer)
                        }
                    }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    }
    if (shownSet.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { go(at - 1) },
                enabled = at > 0,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Previous", color = if (at > 0) C.Ink else C.Faint, maxLines = 1, style = TextStyle(fontSize = 14.sp)) }
            if (speech != null) {
                // listen from here / pause, always in reach
                IconButton(
                    onClick = { if (!ours) listen(at) else if (pb?.playing == true) speech.pause() else speech.resume() },
                    modifier = Modifier.size(50.dp).clip(CircleShape).background(if (ours) C.AccentFill else C.AccentSoft),
                ) {
                    Icon(
                        if (ours && pb?.playing == true) androidx.compose.material.icons.Icons.Filled.Pause else androidx.compose.material.icons.Icons.Outlined.Headphones,
                        if (ours && pb?.playing == true) "Pause listening" else "Listen to these MCQs",
                        tint = if (ours) Color.White else C.Accent,
                    )
                }
            }
            Text("${at + 1} / ${shownSet.size}", style = TextStyle(fontSize = 14.sp, color = C.Muted))
            Button(
                onClick = { go(at + 1) },
                enabled = at < shownSet.size - 1,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
            ) { Text("Next", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)) }
        }
    }
    }
}

@Composable
private fun Results(
    set: List<Question>,
    picks: List<Int>,
    pool: List<Question>,
    onNext: (String) -> Unit,
    onDone: () -> Unit,
) {
    val store = LocalApp.current.store
    val correct = set.indices.count { set[it].scored && picks[it] == set[it].answer }
    val wrong = set.indices.count { set[it].scored && picks[it] >= 0 && picks[it] != set[it].answer }
    val unscored = set.count { !it.scored }
    val skipped = set.size - correct - wrong - unscored
    val (attempted, poolCorrect) = store.quizStats(pool.map { it.id })
    val remaining = pool.size - attempted
    val poolWrong = pool.count { store.answers[it.id] == false }
    val poolPractice = pool.count { it.scored && store.needsPractice(it.id) }
    PageList(Modifier.fillMaxSize(), max = 900.dp) {
        item {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.size(120.dp).clip(CircleShape).background(C.AccentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$correct/${set.size - unscored}", style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, color = C.Accent))
                }
                Spacer(Modifier.height(12.dp))
                // APPSC net score: +1 correct, -1/3 wrong
                val net = correct - wrong / 3f
                Text(
                    "Net score ${"%.2f".format(net)} with 1/3 negative",
                    style = TextStyle(fontSize = 15.sp, color = C.Ink, fontWeight = FontWeight.Medium),
                )
                Text(
                    "$correct correct · $wrong wrong · $skipped skipped" + if (unscored > 0) " · $unscored unscored" else "",
                    style = TextStyle(fontSize = 13.sp, color = C.Muted),
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(18.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Surface).padding(14.dp),
                ) {
                    Text("This set's MCQs", style = TextStyle(fontSize = 13.sp, color = C.Muted))
                    Text(
                        "$attempted of ${pool.size} attempted · ${if (attempted == 0) 0 else poolCorrect * 100 / attempted}% accuracy",
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Ink),
                    )
                    Spacer(Modifier.height(8.dp))
                    ProgressLine(attempted / pool.size.toFloat())
                }
                Spacer(Modifier.height(18.dp))
                if (pool.isNotEmpty()) {
                    // every MCQ of the set with its key and explanation, answered or not, to read through
                    Button(
                        onClick = { onNext("review") },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (remaining == 0) C.Green else C.ExamInk),
                    ) {
                        Text(
                            if (remaining == 0) "Finished all $attempted · review answers" else "Review all ${pool.size} · answers & explanations",
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (remaining > 0) {
                    Button(
                        onClick = { onNext("new") },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
                    ) { Text("Practise the $remaining unattempted", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)) }
                    Spacer(Modifier.height(10.dp))
                }
                if (poolWrong > 0) {
                    OutlinedButton(
                        onClick = { onNext("wrong") },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Retry wrong answers ($poolWrong)", color = C.High) }
                    Spacer(Modifier.height(10.dp))
                }
                if (poolPractice > 0) {
                    OutlinedButton(
                        onClick = { onNext("practice") },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Practise the ones that need it ($poolPractice)", color = C.Med) }
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedButton(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Done", color = C.Ink) }
            }
        }
        item {
            Text(
                "REVIEW",
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Muted, letterSpacing = 1.sp),
                modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 4.dp),
            )
        }
        set.forEachIndexed { i, q ->
            item(key = "r-${q.id}-$i") {
                val ok = q.scored && picks[i] == q.answer
                Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Icon(
                        if (ok) Icons.Filled.CheckCircle else Icons.Filled.Cancel, null,
                        tint = if (ok) C.Green else if (picks[i] < 0) C.Faint else C.High,
                        modifier = Modifier.size(20.dp).padding(top = 2.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(q.stem, style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Ink), maxLines = 3)
                        Text(
                            when {
                                q.kind == 'f' -> "Answer: ${q.answerText}"
                                !q.scored -> if (q.cancelled) "Cancelled by APPSC" else "No official key"
                                else -> "Answer: ${q.options.getOrElse(q.answer) { "" }}"
                            },
                            style = TextStyle(fontSize = 13.sp, color = C.Green),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** "From your notes": the lines of the question's own notes page that explain the right answer, and a link to it. */
@Composable
private fun FromNotes(q: Question, onOpenNotes: (Int, Int, Int) -> Unit, onPeek: (() -> Unit)? = null) {
    val app = LocalApp.current
    // the same page the book icon opens: the one holding the answer's fact
    val found by androidx.compose.runtime.produceState<Triple<Int, Int, List<String>>?>(null, q.id) {
        value = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val book = app.repo.book(q.book)
                com.appsc.prep.data.NotesExcerpt.forMcq(q, book, app.repo.noteLinks[q.id], app.repo.mcq(q.book).placeOf(q.id))
            }
        }.getOrNull()
    }
    val (row, sec, lines) = found ?: return
    Spacer(Modifier.height(10.dp))
    Text("FROM YOUR NOTES", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Green, letterSpacing = 0.8.sp))
    lines.forEachIndexed { li, it ->
        Row(Modifier.padding(top = 5.dp).readingMark("n$li", paint = false).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(C.Green))
            Spacer(Modifier.width(8.dp))
            Text(androidx.compose.ui.text.AnnotatedString(it).reading("n$li"), style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = C.Body))
        }
    }
    Text(
        "Open this page in the notes ›",
        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
        modifier = Modifier.padding(top = 6.dp).clickable { onPeek?.invoke() ?: onOpenNotes(q.book, row, sec) },
    )
}

/**
 * The notes page an MCQ comes from, over the quiz (its place in the quiz is kept): the topic's full notes when it
 * has them, starting at the page that best explains the question; arrows step through the topic's other pages.
 */
@Composable
private fun NotesPeek(q: Question, onClose: () -> Unit) {
    val app = LocalApp.current
    // the checked notes lines of this MCQ, when it has them (else the page found by its words)
    val found by androidx.compose.runtime.produceState<Triple<com.appsc.prep.data.NoteRow, List<Int>, List<Triple<Int, Int, com.appsc.prep.data.Block>>?>?>(null, q.id) {
        value = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val book = app.repo.book(q.book)
                val link = com.appsc.prep.data.NotesFinder.linked(app.repo.noteLinks[q.id], book)
                val (rowAt, secAt) = if (link != null) {
                    link.first to link.second.first().first
                } else {
                    val filed = app.repo.mcq(q.book).placeOf(q.id)
                    // the page that holds the answer's fact (anywhere in the subject), then the rest of its topic
                    val at = com.appsc.prep.data.NotesFinder.best(q, book, filed?.first ?: -1, filed?.second ?: -1) ?: return@withContext null
                    at.row to at.sec
                }
                val r = book.rows[rowAt]
                // pages with nothing for the MCQs are hidden in the notes, so here too
                Triple(r, listOf(secAt) + r.secs.indices.filter { it != secAt && !r.secs[it].empty }, link?.second)
            }
        }.getOrNull()
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(C.Card)) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Back to the MCQ", tint = C.Ink) }
                Text(
                    "From the notes",
                    style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = C.Ink),
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
            }
            androidx.compose.material3.HorizontalDivider(color = C.Line)
            val f = found
            if (f == null) {
                Text(
                    "No notes page found for this MCQ.",
                    style = TextStyle(fontSize = 15.sp, color = C.Muted),
                    modifier = Modifier.padding(20.dp),
                )
                return@Column
            }
            val (row, order, linkedKeys) = f
            val pages = order.sorted()
            // first: only the key points of this MCQ (its facts' lines, from any page of the topic); the whole page on request
            val keys = remember(q.id, linkedKeys) { linkedKeys ?: com.appsc.prep.data.NotesFinder.keyLines(q, row, order.first()) }
            var whole by remember(q.id, keys) { mutableStateOf(keys.isEmpty()) }
            if (!whole) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
                    // the answer first, as a reference answer reads ("The correct answer is (c) …"), then why
                    if (q.answer in q.options.indices && q.kind == 's') {
                        Text(
                            buildAnnotatedString {
                                append("The correct answer is ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("(${q.answer + 1}) ${q.options[q.answer]}") }
                                append(".")
                            },
                            style = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, color = C.Ink),
                        )
                        if (q.explanation.isNotBlank() && q.explanation.lines().none { Regex("""^\s*Statement \d:""").containsMatchIn(it) }) {
                            Text(q.explanation.trim(), style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = C.Body), modifier = Modifier.padding(top = 8.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Text(row.title.uppercase(), style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.6.sp))
                    Text(
                        if (linkedKeys != null) "From your notes" else "Key points for this MCQ",
                        style = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = C.Ink),
                        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                    )
                    var lastSec = -1
                    keys.forEach { (si, _, blk) ->
                        if (si != lastSec) {
                            Text(
                                row.secs[si].title,
                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.Muted),
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            )
                            lastSec = si
                        }
                        Box(Modifier.fillMaxWidth().background(C.soft(Color(0xFFFFF4C2)), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp)) {
                            com.appsc.prep.ui.components.BlockView(blk, 0.95f)
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
                androidx.compose.material3.HorizontalDivider(color = C.Line)
                TextButton(onClick = { whole = true }, modifier = Modifier.fillMaxWidth().padding(8.dp)) { Text("Show the whole page ›") }
                return@Column
            }
            var at by remember(q.id) { mutableIntStateOf(order.first()) }
            val sec = row.secs[at]
            val scroll = androidx.compose.foundation.rememberScrollState()
            LaunchedEffect(at) { scroll.scrollTo(0) }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(row.title.uppercase(), style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.6.sp))
                Text(
                    sec.title,
                    style = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = C.Ink),
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                )
                // the lines with the answer (or, for a code answer, the question's facts): marked, so the eye finds them at once
                val marked = remember(q.id, at) { com.appsc.prep.data.NotesFinder.marked(q, sec.blocks) }
                sec.blocks.forEachIndexed { bi, blk ->
                    val hit = bi in marked
                    Box(if (hit) Modifier.fillMaxWidth().background(C.soft(Color(0xFFFFF4C2)), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp) else Modifier) {
                        com.appsc.prep.ui.components.BlockView(blk, 0.95f)
                    }
                }
            }
            androidx.compose.material3.HorizontalDivider(color = C.Line)
            val i = pages.indexOf(at)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (keys.isNotEmpty()) TextButton(onClick = { whole = false }) { Text("‹ Key points") }
                TextButton(onClick = { at = pages[i - 1] }, enabled = i > 0) { Text("‹ Previous") }
                Text(
                    "${i + 1} of ${pages.size}",
                    style = TextStyle(fontSize = 13.sp, color = C.Muted),
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                TextButton(onClick = { at = pages[i + 1] }, enabled = i < pages.lastIndex) { Text("Next ›") }
            }
        }
    }
}
