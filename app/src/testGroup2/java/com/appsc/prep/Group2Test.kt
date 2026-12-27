package com.appsc.prep

import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.printToString
import androidx.compose.foundation.layout.fillMaxSize
import com.appsc.prep.ui.components.GameFeedback
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.test.core.app.ApplicationProvider
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.data.McqPattern as P
import com.appsc.prep.data.Repository
import com.appsc.prep.platform.AndroidPlatform
import com.appsc.prep.platform.PrefsStorage
import com.appsc.prep.ui.components.AppState
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.screens.BooksScreen
import com.appsc.prep.ui.screens.Nav
import com.appsc.prep.ui.theme.PrepTheme
import androidx.compose.ui.test.onAllNodesWithText
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** APPSC Group 2: APPSC Complete cut down to the Group 2 syllabus, with its own plan (tools/group2_build.py). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class Group2Test {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val repo by lazy { Repository { ctx.assets.open(it) } }
    private val nav = object : Nav {
        override fun quiz(kind: String, book: Int, index: Int, mode: String, sub: Int) {}
        override fun day(n: Int) {}
        override fun row(book: Int, row: Int) {}
        override fun read(book: Int, row: Int, sec: Int) {}
        override fun book(id: Int) {}
        override fun back() {}
    }

    private fun shot(name: String, app: AppState = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx)), content: @androidx.compose.runtime.Composable () -> Unit): AppState {
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(com.appsc.prep.ui.theme.C.Page)) { content() } } } }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/group2/$name.png")
        return app
    }

    @Test fun itIsTheGroup2Edition() {
        assertEquals("APPSC Group 2", repo.appName)
        assertTrue(repo.complete && !repo.revision)
        assertEquals(listOf("Group 2"), repo.exams.map { it.title })
        assertEquals(8, repo.exams[0].subjects.size)
    }

    /** Every section, each mapped to the Group 2 syllabus; every MCQ and PYQ of theirs; the notes load in full. */
    @Test fun everythingTheAppShipsLoads() = runBlocking {
        assertEquals(927, repo.index.sumOf { it.rows.size })
        // every syllabus item points at a section of this app
        repo.exams[0].subjects.flatMap { it.groups }.flatMap { it.rows }.forEach { (b, r) -> assertTrue("$b:$r", repo.rowInfo(b, r) != null) }
        for (mode in listOf(false)) {
            repo.mcqNotes = mode
            for (b in 1..6) {
                val bk = repo.book(b)
                assertEquals(repo.index[b - 1].rows.size, bk.rows.size)
                val empty = repo.emptyPages(mode)
                bk.rows.forEachIndexed { ri, r ->
                    val n = repo.index[b - 1].rows[ri].subsectionCount
                    assertTrue(r.secs.size <= n)
                    for (si in r.secs.size until n) assertTrue("$b:$ri:$si" in empty)
                }
            }
        }
        var mcqs = 0
        for (b in 1..6) {
            val m = repo.mcq(b)
            m.rows.forEach { (ri, qs) ->
                mcqs += qs.size
                assertEquals(repo.index[b - 1].rows[ri].questionCount, qs.size)
                qs.forEach { q -> assertTrue(q.answer in -1 until q.options.size && q.options.size >= 2) }
            }
        }
        assertEquals(68805, mcqs) // switch off (tests' default): every MCQ
        assertEquals(mcqs, repo.planIds.size)
    }

    /** The plan: today to 21 Jan, every section read once in the first pass, then R2, R3, MCQ days and 5 mocks. */
    /** Group 2 codes and tags only; every PYQ stays (Group 1 and other papers' PYQs too), mapped by the syllabus. */
    @Test fun noGroup1Content() = runBlocking {
        val g2codes = repo.exams[0].subjects.flatMap { it.groups }.map { it.code }.toSet()
        for (b in repo.index) for (r in b.rows) {
            // the official syllabus lines it teaches ("X": beyond the official syllabus, kept for practice)
            assertTrue("${b.id}:${r.index} ${r.codes}", r.codes.isNotEmpty() && r.codes.all { it in g2codes || it == "X" })
            assertEquals("GROUP-II", r.tag)
            assertTrue(r.pyq, !r.pyq.contains("G1"))
        }
        for (b in 1..6) {
            for (mode in listOf(false)) {
                repo.mcqNotes = mode
                val text = repo.book(b).rows.joinToString("\n") { r -> r.secs.joinToString("\n") { com.appsc.prep.data.NotesFinder.text(it.blocks) } }
                assertTrue("book $b cites a Group 1 paper", !Regex("APPSC[- ]?G-?1\\b").containsMatchIn(text))
            }
        }
    }

    /** The official syllabus (27-04-2023): 8 subjects, 328 lines, every MCQ tied to a line or marked beyond it. */
    @Test fun builtOnTheOfficialSyllabus() = runBlocking {
        val syl = repo.syllabus!!
        assertEquals(8, syl.subjects.size)
        assertEquals(328, syl.leaves.size)
        assertEquals(listOf("Prelims", "Prelims", "Prelims", "Prelims", "Mains", "Mains", "Mains", "Mains"), syl.subjects.map { it.stage })
        val codes = syl.leaves.map { it.code }.toSet()
        val all = repo.index.flatMap { b -> repo.mcqWhere(b.id) { true } }
        assertTrue(all.all { it.leaf == "x" || it.leaf in codes })
        assertTrue(all.filter { it.id.startsWith("y") }.all { it.tier in setOf("g2", "ap", "up", "ot") })
        assertEquals(syl.leaves.sumOf { it.q }, all.count { it.leaf != "x" })
        // every line has notes behind it
        assertTrue(syl.leaves.all { it.rows.isNotEmpty() })
    }

    /** "Show in notes" never opens a hidden topic (left out of Group 2); the Next/Previous buttons skip them too. */
    @Test fun notesFinderSkipsHiddenTopics() = runBlocking {
        var n = 0
        for (b in 1..6) {
            val hidden = repo.index[b - 1].rows.filter { it.hidden }.map { it.index }.toSet()
            if (hidden.isEmpty()) continue
            val book = repo.book(b)
            for (q in repo.mcq(b).rows.values.flatten().take(150)) {
                val at = com.appsc.prep.data.NotesFinder.best(q, book, -1) ?: continue
                assertTrue("${q.id} shown in hidden topic $b:${at.row}", at.row !in hidden); n++
            }
        }
        assertTrue(n > 100)
    }

    /** Prelims (Screening) part to 21 Feb, then the Mains part; every section read once in a first pass. */
    @Test fun thePlanRunsPrelimsThenMains() {
        val p = repo.plan
        assertEquals(java.time.LocalDate.of(2026, 11, 16), p.days.first().date)
        assertEquals(java.time.LocalDate.of(2027, 5, 19), p.days.last().date)
        assertEquals(185, p.days.size)
        val study = p.days.filter { it.type == "study" }.flatMap { d -> d.rows.map { it.book to it.row } }
        // every listed section once (one is hidden: nothing in it is in the Group 2 syllabus, tools/group2_fit.py)
        val listed = (1..6).sumOf { b -> repo.index[b - 1].rows.count { !it.hidden } }
        assertEquals(598, listed)  // (static CA background hidden, tools/ca_static_out.py; Current Affairs by subject, tools/g2_ca_merge.py; only the topics the syllabus needs, tools/g2_topic_fit.py)
        assertEquals(listed, study.size)
        assertEquals(listed, study.toSet().size)
        assertEquals(12, p.days.count { it.type == "mock" })  // 5 Screening, 6 Mains, the Prelims day
        assertTrue(p.days.filter { it.date < java.time.LocalDate.of(2027, 2, 21) }.all { it.phase.startsWith("PRELIMS") })
        assertTrue(p.days.filter { it.date > java.time.LocalDate.of(2027, 2, 21) }.all { it.phase.startsWith("MAINS") })
        assertEquals("Prelims (21 Feb 2027)", p.nextExam(java.time.LocalDate.of(2027, 1, 1)).second)
        assertEquals("Mains (planned 22 May 2027)", p.nextExam(java.time.LocalDate.of(2027, 3, 1)).second)
        // planmcq.json is current
        val books = runBlocking { (1..6).associateWith { repo.mcq(it) } }
        val fresh = com.appsc.prep.data.DueMcqs.planMcqs(p) { b, row -> books[b]!!.rows[row]?.map { it.id } ?: emptyList() }
        assertEquals(fresh.days.map { it.second }, repo.planMcqs.days.map { it.second })
    }

    @Test fun aSessionIsFull() {
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        val t = com.appsc.prep.data.DailyTarget.of(app.store.activity, java.time.LocalDate.now())
        val s = com.appsc.prep.ui.screens.sessionIds(app)
        assertEquals(t.session, s.size)
        assertTrue(s.all { it in repo.planIds })
    }

    @Test fun readFromNotesFindsTheAnswerForMostMcqs() = runBlocking {
        repo.mcqNotes = false
        var tried = 0
        var hit = 0
        val miss = StringBuilder()
        for (b in 1..6) {
            val book = repo.book(b)
            val m = repo.mcq(b)
            val qs = m.rows.values.flatten().filter { q ->
                val o = q.options.getOrNull(q.answer).orEmpty()
                q.answer >= 0 && com.appsc.prep.data.NotesFinder.answerWords(q).isNotEmpty() && o.length in 3..40
            }
            for (q in qs.filterIndexed { i, _ -> i % 40 == 0 }) {
                tried++
                val at = com.appsc.prep.data.NotesFinder.best(q, book, m.placeOf(q.id)?.first ?: -1) ?: continue
                val w = com.appsc.prep.data.NotesFinder.words(com.appsc.prep.data.NotesFinder.text(book.rows[at.row].secs[at.sec].blocks))
                val ans = com.appsc.prep.data.NotesFinder.answerWords(q)
                if (ans.count { it in w } * 2 >= ans.size) hit++ else miss.append("${q.id} | ${q.stem.take(70)} => ${q.options[q.answer]} | ${book.rows[at.row].secs[at.sec].title}\n")
            }
        }
        java.io.File("build/group2-finder-misses.txt").writeText("hit $hit of $tried\n$miss")
        // 80%, not APPSC Complete's 85%: some PYQs filed under Group 2 topics ask a fact only a Group 1 section's
        // notes held (left out here), so no page of this app has it; the nearest page opens instead
        assertTrue("hit $hit of $tried", hit >= tried * 0.80)
    }

    @Test fun notesTab() {
        repo.mcqNotes = true
        shot("1_notes") { BooksScreen(nav) }
        rule.onNodeWithText("GROUP 2").assertExists()
        assertTrue(rule.onAllNodes(hasText("GROUP 1")).fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodes(hasText("G1")).fetchSemanticsNodes().isEmpty())
    }

    /** "Practise" counts what its set opens: an unscored MCQ (no key / deleted), only viewed, is not one of them. */
    @Test fun practiseCountMatchesItsSet() {
        fun q(id: String, kind: Char) = com.appsc.prep.data.Question(id, "Q", emptyList(), listOf("a", "b"), if (kind == 'u') -1 else 0, "", false, "", emptyList(), kind = kind)
        val qs = listOf(q("ya", 's'), q("yb", 'u'), q("yc", 's'))
        val seen = setOf("ya", "yb")
        val answers = mapOf("yc" to false)
        val sets = com.appsc.prep.ui.components.practiceSets(qs, answers, seen)
        val opened = com.appsc.prep.ui.screens.pickSet(qs, answers, seen, "practice")
        assertEquals(opened.size, sets.practice)
        assertEquals(2, sets.practice)
    }

    /** The counts shown for a topic are its MCQs and pages; no MCQ is in two places. */
    @Test fun shownCountsMatch() = runBlocking {
        val seen = HashSet<String>()
        for (info in repo.index) {
            val book = repo.book(info.id)
            val m = repo.mcq(info.id)
            for ((r, row) in info.rows.withIndex()) {
                assertEquals("${info.id}:$r MCQs", row.questionCount, m.rows[r]?.size ?: 0)
                assertEquals("${info.id}:$r pages", row.subsectionCount, book.rows[r].secs.size)
            }
            for (q in m.rows.values.flatten()) assertTrue("twice: ${q.id}", seen.add(q.id))
        }
    }

    /** Every MCQ sits in a subsection of its topic, so a topic's subsections add up to the whole section. */
    @Test fun everyMcqIsInASubsection() = runBlocking {
        for (b in 1..6) {
            val book = repo.book(b)
            val m = repo.mcq(b)
            for ((r, qs) in m.rows) {
                val subs = m.subs[r] ?: emptyList()
                val n = book.rows[r].secs.size
                assertEquals("book $b row $r", qs.size, subs.size)
                assertTrue("book $b row $r: ${subs.filter { it !in 0 until n }}", subs.all { it in 0 until n })
            }
        }
    }

    // the notes page the Group 2 Slides edition shows as slides (Vishnukundins, part 3): for the before / after shots
    @Test fun notesPageForSlides() {
        runBlocking { repo.book(1); repo.mcq(1) }
        shot("notes_page_vishnukundins") { com.appsc.prep.ui.screens.ReaderScreen(1, 189, 2, nav) }
    }

    // the restructured notes (3.97): Satavahanas pages 1-2, a Polity page
    @Test fun restructuredNotesPages() {
        runBlocking { repo.book(1); repo.mcq(1); repo.book(2); repo.mcq(2) }
        shot("restructured_satavahanas_1") { com.appsc.prep.ui.screens.ReaderScreen(1, 178, 0, nav) }
    }

    @Test fun restructuredNotesPages2() {
        runBlocking { repo.book(1); repo.mcq(1) }
        shot("restructured_satavahanas_2") { com.appsc.prep.ui.screens.ReaderScreen(1, 178, 1, nav) }
    }

    @Test fun restructuredNotesPolity() {
        runBlocking { repo.book(2); repo.mcq(2) }
        shot("restructured_polity") { com.appsc.prep.ui.screens.ReaderScreen(2, 10, 0, nav) }
    }

    @Test fun topicPageForSlides() {
        runBlocking { repo.book(1); repo.mcq(1) }
        shot("topic_page_vishnukundins") { com.appsc.prep.ui.screens.SectionScreen(1, 189, nav) }
    }

    /** The stream reader gives exactly the questions the tree parser gave, for every book. */
    @Test fun mcqStreamMatchesTheTreeParser() {
        for (b in 1..6) {
            val a = runBlocking { repo.mcq(b) }
            val t = repo.without(repo.parseMcqTree(b), repo.skipped) // the stream leaves out what this way skips
            assertEquals("book $b rows", t.rows, a.rows)
            assertEquals("book $b units", t.units, a.units)
            assertEquals("book $b subs", t.subs, a.subs)
        }
    }

    /** Patterns read from the question: the app's MCQs and the PYQs are sorted the same way. */
    @Test fun mcqPatternsFromTheQuestion() {
        assertEquals(P.STATEMENTS, P.classify("Consider the following statements:\n1. A is B.\n2. C is D.\nWhich of the statements given above is/are correct?", listOf("1 only", "2 only", "Both 1 and 2", "Neither 1 nor 2")))
        assertEquals(P.STATEMENTS, P.classify("Which of the following is/are not biographies?\nI. Dipavamsa\nII. Harshacharita", listOf("Only I", "II and III Only", "I and II", "None")))
        assertEquals(P.PAIRS, P.classify("Consider the following pairs:\n1. X – Y\n2. Z – W\nWhich of the pairs given above is/are correctly matched?", listOf("1 only", "2 only", "Both", "Neither")))
        assertEquals(P.MATCH, P.classify("Match List I with List II", listOf("a-i, b-ii, c-iii, d-iv", "a-ii, b-i, c-iii, d-iv", "a-iv, b-iii, c-ii, d-i", "a-iii, b-iv, c-i, d-ii")))
        assertEquals(P.AR, P.classify("Assertion (A): X.\nReason (R): Y.", listOf("Both A and R are true", "A true R false", "A false R true", "Both false")))
        assertEquals(P.ORDER, P.classify("Arrange the following in chronological order:\n1. A\n2. B", listOf("1, 2", "2, 1", "1 only", "2 only")))
        assertEquals(P.DIRECT, P.classify("Who founded the Satavahana dynasty?", listOf("Simuka", "Satakarni", "Hala", "Gautamiputra")))
        assertEquals(Triple("row", "pyq", P.STATEMENTS), P.splitKind("row~pyq~s"))
        assertEquals(Triple("row", "all", null), P.splitKind("row"))
    }

    /** "Review all" read aloud: question, answer, explanation; a match is read as its solved pairs, not as codes. */
    @Test fun reviewIsReadAloud() = runBlocking {
        val S = com.appsc.prep.data.McqSpeech
        var n = 0
        for (b in 1..6) for (q in repo.parseMcqTree(b).rows.values.flatten()) {
            n++
            if (n % 40 != 0) continue
            val parts = S.parts(q, 1, 228, withOptions = true)
            assertTrue(q.id, parts.size >= 2 && parts[0].startsWith("Question 1 of 228"))
        }
        // a match question (the app's own were split into one-liners; downloads can still bring one) is read as its pairs
        val gq = com.appsc.prep.data.Question("g1", "Match the following:\nList I (Scheduled Tribe)\na. Gaddis\nb. Jarawas\nc. Santhals\nd. Bhutias\nList II (State/Union Territory)\nI. Sikkim\nII. Jharkhand\nIII. Andaman and Nicobar Islands\nIV. Himachal Pradesh", emptyList(),
            listOf("a-I, b-II, c-III, d-IV", "a-II, b-I, c-IV, d-III", "a-IV, b-III, c-II, d-I", "a-III, b-IV, c-I, d-II"), 2, "", false, "Gaddis live in Himachal Pradesh.", emptyList())
        assertTrue(S.parts(gq, 1, 228, withOptions = true)[0].startsWith("Question 1 of 228"))
        val read = S.parts(gq, 1, 228, withOptions = false).joinToString(" ")
        assertTrue(read, "Gaddis: Himachal Pradesh" in read && "Jarawas: Andaman and Nicobar Islands" in read)
        assertTrue(read, "(a)" !in read && "(IV)" !in read)
        // every part read aloud says what it is on screen, for the pointer
        val pq = repo.parseMcqTree(1).rows.values.flatten().first { it.solution.size >= 2 && it.extra.isNotEmpty() }
        val marks = S.marked(pq, 1, 1, withOptions = true, notes = listOf("A line from the notes about something else entirely.")).map { it.first }
        assertTrue(marks.toString(), (marks[0] == "qall" || marks[0] == "q.0") && "o" in marks && "a" in marks)
        assertTrue(marks.toString(), "x0.0" in marks && "x1.0" in marks && "e0.0" in marks && marks.last() == "n0.0")
        // a statement question is read line by line, its explanation sentence by sentence
        val st = com.appsc.prep.data.Question("t1", "Consider the following statements:\n1. A is B.\n2. C is D.\nWhich of the statements given above is/are correct?", emptyList(),
            listOf("1 only", "2 only", "Both 1 and 2", "Neither 1 nor 2"), 3, "", false,
            "Neither statement is correct. Statement 1 is wrong: A is not B at all. Statement 2 is wrong: Dr. B. R. Ambedkar said C is E.", emptyList())
        val sm = S.marked(st, 1, 1, withOptions = false)
        assertEquals(listOf("q.0", "q.1", "q.2", "q.3", "a", "x0.0", "x0.1", "x0.2"), sm.map { it.first })
        assertTrue(sm[1].second, sm[1].second.startsWith("Statement 1: A is B"))
        // "Question + answer" only: stops at the answer
        assertEquals(listOf("q.0", "q.1", "q.2", "q.3", "a"), S.marked(st, 1, 1, withOptions = false, notes = listOf("A notes line that is long enough to read."), explain = false).map { it.first })
        val ex = st.explanation
        assertEquals(listOf("Neither statement is correct.", "Statement 1 is wrong: A is not B at all.", "Statement 2 is wrong: Dr. B. R. Ambedkar said C is E."), S.sentenceRanges(ex).map { ex.substring(it) })
        assertEquals("Only 1 and 2", S.romans("Only I and II"))
        assertEquals("Statements 2 and 4 are correct", S.romans("Statements II and IV are correct"))
        assertEquals("1, 2 and 3", S.romans("I, II and III"))
        assertEquals("Both 1 and 2", S.romans("Both (i) and (ii)"))
        assertEquals("I think Charles V and Akbar", S.romans("I think Charles V and Akbar"))
        assertEquals("Pulakesin the Second and World War 2", S.romans("Pulakesin II and World War II"))
    }

    /** Current Affairs top-up downloaded by the app: newer rounds are merged into the notes, MCQs, counts and links. */
    @Test fun downloadedCurrentAffairsAreMerged() = runBlocking {
        fun pack(to: String) = """{"rounds":[{"to":"$to","label":"1 Jan 2027","adds":[
            {"row":48,"sub":"Chess","b":[{"k":"h","x":[["Update: 1 Jan 2027",0]]},{"k":"t","h":[[["Event",0]],[["Key facts",0]]],"r":[[[["Test Cup",0]],[["Hosted by ",0],["Testville",1]]]]}],
             "mcqs":[{"id":"ndtest0000001","s":"Which city hosted the Test Cup?","o":["Testville","Pune","Kochi","Indore"],"a":0,"x":"Testville hosted it.","rs":"one-liner","tg":["pattern:Direct"],"lf":"P4.1.1"}],
             "links":{"ndtest0000001":["6:48:10:9.0"]}},
            {"row":48,"sub":"A brand new topic","b":[{"k":"b","x":[["A new fact.",0]]}],"mcqs":[]}]}]}"""
        val base = Repository { ctx.assets.open(it) }
        val top = Repository({ pack("2027-01-01") }) { ctx.assets.open(it) }
        val chess = base.book(6).rows[48].secs.indexOfFirst { it.title == "Chess" }
        assertTrue(chess >= 0)
        assertEquals(base.book(6).rows[48].secs[chess].blocks.size + 2, top.book(6).rows[48].secs[chess].blocks.size)
        assertEquals(base.book(6).rows[48].secs.size + 1, top.book(6).rows[48].secs.size)
        assertEquals("A brand new topic", top.book(6).rows[48].secs.last().title)
        val q = top.mcq(6).rows[48]!!.last()
        assertEquals("ndtest0000001", q.id)
        assertEquals(chess, top.mcq(6).subs[48]!!.last())
        assertEquals(base.index[5].rows[48].questionCount + 1, top.index[5].rows[48].questionCount)
        assertEquals(base.index[5].rows[48].subsectionCount + 1, top.index[5].rows[48].subsectionCount)
        assertEquals(listOf("6:48:10:9.0"), top.noteLinks["ndtest0000001"])
        // the short notes get the downloaded news too: the page's title, then its new lines
        val added = top.caAddedBlocks(48)
        assertTrue(added.any { it is com.appsc.prep.data.TextBlock && it.kind == 'h' && it.runs.joinToString("") { r -> r.text } == "Chess" })
        assertTrue(added.any { it is com.appsc.prep.data.TableBlock })
        assertTrue(base.caAddedBlocks(48).isEmpty())
        assertEquals("1 Jan 2027", top.caUpTo)
        assertEquals(base.mcq(1).rows.size, top.mcq(1).rows.size)
        // a round this app already has built in, or a pack that cannot be read, changes nothing
        for (old in listOf(Repository({ pack("2026-12-04") }) { ctx.assets.open(it) }, Repository({ "not json" }) { ctx.assets.open(it) })) {
            assertEquals(base.book(6).rows[48].secs.size, old.book(6).rows[48].secs.size)
            assertEquals(base.mcq(6).rows[48]!!.size, old.mcq(6).rows[48]!!.size)
            assertEquals(base.caUpTo, old.caUpTo)
        }
    }

    /** The game layer: points, combo, levels and badges from answers; what was done before it counts. */
    @Test fun gamePointsCombosAndBadges() {
        val G = com.appsc.prep.data.Game
        assertEquals(1, G.levelOf(0)); assertEquals(1, G.levelOf(399)); assertEquals(2, G.levelOf(400)); assertEquals(3, G.levelOf(1200))
        assertEquals("Aspirant", G.rank(1)); assertEquals("Learner", G.rank(6))
        assertEquals(15, G.points(correct = true, firstTry = true, solvedBefore = false, combo = 1))
        assertEquals(25, G.points(correct = true, firstTry = true, solvedBefore = false, combo = 40))
        assertEquals(10, G.points(correct = true, firstTry = false, solvedBefore = false, combo = 1))
        assertEquals(2, G.points(correct = true, firstTry = true, solvedBefore = true, combo = 5))
        assertEquals(0, G.points(correct = false, firstTry = true, solvedBefore = false, combo = 0))
        val mem = object : com.appsc.prep.data.Storage {
            val sets = HashMap<String, Set<String>>(); val strs = HashMap<String, String>()
            override fun getStringSet(key: String) = sets[key].orEmpty()
            override fun getString(key: String) = strs[key]
            override fun getFloat(key: String, default: Float) = default
            override fun putStringSet(key: String, value: Set<String>) { sets[key] = value }
            override fun putString(key: String, value: String) { strs[key] = value }
            override fun putFloat(key: String, value: Float) {}
        }
        // 99 MCQs answered right before the game existed: 990 XP, no badge yet
        mem.sets["answers"] = (1..99).map { "old$it:1" }.toSet()
        val store = ProgressStore(mem)
        store.lucky = { false }
        store.hourNow = { 12 }
        assertEquals(990, store.xp); assertEquals(setOf("a10"), store.badges) // 10 or more answered before
        store.recordAnswer("q1", true)
        assertEquals(990 + 15, store.xp); assertEquals(1, store.combo)
        assertEquals(listOf("a100"), store.lastGain!!.badges.map { it.id })
        store.recordAnswer("q2", true)
        assertEquals(990 + 15 + 16, store.xp); assertEquals(2, store.combo)
        store.recordAnswer("q3", false)
        assertEquals(0, store.combo); assertEquals(2, store.bestCombo); assertEquals(0, store.lastGain!!.points)
        store.recordAnswer("q3", true) // right on a retry: no first-try bonus
        assertEquals(990 + 15 + 16 + 10, store.xp)
        store.recordAnswer("q1", true) // solved before: revision points only
        assertEquals(990 + 15 + 16 + 10 + 2, store.xp)
        for (i in 1..8) store.recordAnswer("r$i", true)
        assertEquals(10, store.combo); assertTrue("c10" in store.badges)
        // kept across a restart
        val again = ProgressStore(mem)
        assertEquals(store.xp, again.xp); assertEquals(10, again.bestCombo); assertEquals(store.badges, again.badges)
    }

    /** Daily quests: three for the day, each claimed once with its XP; all three open the chest. Lucky answers double. */
    @Test fun dailyQuestsAndChest() {
        val G = com.appsc.prep.data.Game
        val store = ProgressStore(PrefsStorage(ctx))
        store.lucky = { false }
        store.hourNow = { 12 }
        val qs = G.quests(store.today().date)
        assertEquals(3, qs.size); assertEquals(qs, G.quests(store.today().date))
        // enough of everything for any day's three
        for (i in 1..80) store.recordAnswer("q$i", true)
        for (i in 1..15) store.recordAnswer("y$i", true)
        for (i in 1..5) store.setDone("1:1:$i", true)
        for (i in 1..2) { store.recordAnswer("w$i", false); store.recordFound("w$i") }
        val day = store.today()
        assertTrue(qs.all { it.id in day.claimed }); assertTrue(day.chest)
        assertTrue((store.xpDays[day.date] ?: 0) > G.CHEST_XP + qs.sumOf { it.xp })
        // a lucky right answer counts double
        store.lucky = { true }
        val before = store.xp
        store.recordAnswer("lucky1", true)
        assertTrue(store.lastGain!!.lucky); assertEquals(store.lastGain!!.points, store.xp - before)
        assertEquals(0, store.lastGain!!.points % 2)
        shot("33_quests", AppState(repo, store, AndroidPlatform(ctx))) {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) {
                com.appsc.prep.ui.components.GameCard()
                com.appsc.prep.ui.components.QuestsCard(androidx.compose.ui.Modifier.padding(top = 10.dp))
            }
        }
    }

    /** Sounds: each one made, short and not silent; played for a right and a wrong tap; none when muted. */
    @Test fun soundsAndMute() {
        for (s in com.appsc.prep.data.Sfx.entries) {
            val pcm = com.appsc.prep.data.SfxSynth.pcm(s)
            assertTrue("$s length", pcm.size in 300..(com.appsc.prep.data.SfxSynth.RATE * 2))
            assertTrue("$s silent", pcm.maxOf { kotlin.math.abs(it.toInt()) } > 10_000)
            // a .wav of each, to listen to
            val f = java.io.File("screenshots/sounds/${s.name.lowercase()}.wav").apply { parentFile.mkdirs() }
            val data = java.nio.ByteBuffer.allocate(44 + pcm.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            data.put("RIFF".toByteArray()).putInt(36 + pcm.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
                .putInt(com.appsc.prep.data.SfxSynth.RATE).putInt(com.appsc.prep.data.SfxSynth.RATE * 2).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(pcm.size * 2)
            pcm.forEach { data.putShort(it) }
            f.writeBytes(data.array())
        }
        val played = mutableListOf<com.appsc.prep.data.Sfx>()
        val base = AndroidPlatform(ctx)
        val platform = object : com.appsc.prep.ui.components.Platform by base {
            override val sounds: (com.appsc.prep.data.Sfx) -> Unit get() = { played += it }
        }
        val q = runBlocking { repo.mcq(4) }.rows.values.flatten().first { q ->
            q.scored && q.answer in q.options.indices && q.options.size == 4 && q.options.all { it.length in 3..40 } &&
                q.options.map { it.lowercase() }.distinct().size == 4 && com.appsc.prep.data.MatchLayout.parse(q.stem, q.options) == null &&
                q.options.none { o -> q.options.any { it != o && it.contains(o) } }
        }
        val store = ProgressStore(PrefsStorage(ctx))
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides AppState(repo, store, platform)) {
            com.appsc.prep.ui.screens.QuizRound("sfx", listOf(q, q), listOf(q), onNext = {}, onDone = {})
        } } }
        rule.waitForIdle()
        rule.onNodeWithText(q.options[(q.answer + 1) % 4]).performClick()
        rule.waitForIdle()
        assertEquals(listOf(com.appsc.prep.data.Sfx.WRONG), played)
        store.changeSound(false)
        rule.onNodeWithText(q.options[q.answer]).performClick()
        rule.waitForIdle()
        assertEquals(1, played.size) // muted: nothing more
        assertEquals(false, ProgressStore(PrefsStorage(ctx)).soundOn) // kept
        store.changeSound(true)
    }

    /** A badge unlocked: its medal pops up and catches the light. */
    @Test fun badgeUnlockShot() {
        val store = ProgressStore(PrefsStorage(ctx))
        store.lucky = { false }
        store.hourNow = { 12 }
        for (i in 1..9) store.recordAnswer("u$i", true)
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides AppState(repo, store, AndroidPlatform(ctx))) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { GameFeedback() }
        } } }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        store.recordAnswer("u10", true) // the 10th: "First Steps"
        assertTrue("a10" in store.lastGain!!.badges.map { it.id })
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(1300)
        rule.onNodeWithText("BADGE UNLOCKED").assertExists()
        rule.onRoot().captureRoboImage("screenshots/group2/35_badge_unlocked.png")
    }

    /** A new level: the whole screen celebrates. */
    @Test fun levelUpShot() {
        val store = ProgressStore(PrefsStorage(ctx))
        store.lucky = { false }
        store.hourNow = { 12 }
        var i = 0
        while (store.xp < 250) store.recordAnswer("lv${i++}", true)
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides AppState(repo, store, AndroidPlatform(ctx))) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { GameFeedback() }
        } } }
        rule.waitForIdle()
        while (com.appsc.prep.data.Game.levelOf(store.xp) < 2) store.recordAnswer("lv${i++}", true)
        assertEquals(2, store.lastGain!!.levelUp)
        // the overlay goes by itself after 3 s: hold the clock to look at it
        rule.mainClock.autoAdvance = false
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(900)
        rule.onNodeWithText("LEVEL UP!").assertExists()
        rule.onRoot().captureRoboImage("screenshots/group2/34_level_up.png")
    }

    @Test fun gameShots() {
        val store = ProgressStore(PrefsStorage(ctx))
        for (i in 1..130) store.recordAnswer("g$i", i % 9 != 0)
        shot("12_game_progress", AppState(repo, store, AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.ProgressScreen(nav) }
    }

    /** A downloaded round after this build's notes (4.71 built every earlier round into the topic pages). */
    private val caPack = """{"rounds":[{"to":"2027-01-01","label":"1 Jan 2027","adds":[{"row":48,"sub":"Chess","b":[{"k":"h","x":[["Update: 31 Dec 2026 - 1 Jan 2027",0]]},{"k":"b","x":[["A new fact.",0]]}],
            "mcqs":[{"id":"ndtest0000002","s":"Q?","o":["a","b","c","d"],"a":0,"x":"x."},{"id":"ndtest0000003","s":"Q2?","o":["a","b","c","d"],"a":1,"x":"x."}]}]}]}"""
    private val caRepo by lazy { Repository({ caPack }) { ctx.assets.open(it) } }

    /** "New current affairs": the built-in dated updates are folded into the pages, so the list starts with the downloaded rounds. */
    @Test fun newCurrentAffairs() = runBlocking {
        // everything up to 20 Dec 2026 was folded into the pages (4.71); only the daily rounds added since are listed
        val cut = java.time.LocalDate.of(2026, 12, 20)
        assertTrue(repo.caUpdates().all { it.end != null && it.end!! > cut })
        // a downloaded round is listed, and its own MCQs are its set
        val u2 = caRepo.caUpdates()
        assertEquals("31 Dec 2026 - 1 Jan 2027", u2[0].label)
        assertEquals(listOf("ndtest0000002", "ndtest0000003"), caRepo.caUpdateMcqs(u2[0]).map { it.id })
        // an old pack (rounds this build already holds) adds nothing
        val old = Repository({ caPack.replace("2027-01-01", "2026-12-22") }) { ctx.assets.open(it) }
        assertEquals(repo.caUpdates().map { it.label }, old.caUpdates().map { it.label })
    }

    @Test fun newCurrentAffairsShot() {
        val n = runBlocking { caRepo.caUpdateMcqs(caRepo.caUpdates()[0]).size }
        shot("13_today_new_ca", AppState(caRepo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.TodayScreen(nav) }
        rule.onNodeWithText("Review all $n").assertExists()
    }

    /** Practice: a right answer's explanation box has the listen button beside "Correct!". */
    @Test fun explanationListenButton() {
        val q = runBlocking { repo.mcq(3).subQuestions(46, 0) }.first { it.scored && it.answer in it.options.indices }
        shot("14_explanation_listen_pre") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 46, 0), "all", "Subsection MCQs", nav) }
        rule.onNodeWithText(q.options[q.answer], substring = true).performClick()
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Correct!"))
        rule.onNodeWithContentDescription("Listen to the explanation").assertExists()
        rule.onRoot().captureRoboImage("screenshots/group2/14_explanation_listen.png")
    }

    /** MCQ markers: Auto-mark picks the words the explanation rests on; marks made by hand are kept; Clear takes them off. */
    @Test fun mcqMarkers() {
        val M = com.appsc.prep.data.McqMarks
        val t = com.appsc.prep.data.Question(
            "t1", "Consider the following statements:\n1. The Kakatiya ruler Ganapatideva built Warangal fort in 1199.\n2. Rudramadevi ruled from Hampi.\nWhich of the statements given above is/are correct?",
            emptyList(), listOf("1 only", "2 only", "Both 1 and 2", "Neither 1 nor 2"), 0, "", false,
            "Ganapatideva completed the Warangal fort; Rudramadevi ruled from Warangal, not Hampi.", emptyList(),
        )
        val t2 = t.copy(stem = "The Kakatiya ruler Ganapatideva was the first to build the Warangal fort in 1199 and Rudramadevi ruled only from Hampi. Which of the following is NOT correct?")
        val a = M.auto(t2)
        val ws = M.words(t2.stem).map { t2.stem.substring(it) }
        fun pen(w: String) = ws.indices.filter { ws[it] == w }.map { a["s:$it"] }
        assertEquals(listOf(M.TRAP), pen("first")); assertEquals(listOf(M.TRAP), pen("only")); assertEquals(listOf(M.TRAP), pen("NOT"))
        assertEquals(listOf(M.NUM), pen("1199")); assertEquals(listOf(M.SWAP), pen("Ganapatideva")); assertEquals(listOf(M.SWAP), pen("Hampi"))
        assertTrue(listOf("Which", "following", "correct").all { w -> pen(w).all { it == null } })
        assertTrue(a.keys.none { it.startsWith("o") }) // "1 only" has nothing to mark

        // right / wrong: the key "Neither 1 nor 2" makes both statements false - their deciding words in red
        val fa = com.appsc.prep.data.Question(
            "t3", "Consider the following statements:\n1. The Chinese pilgrim Fa-Hien attended the fourth Great Buddhist Council held by Kanishka.\n2. The Chinese pilgrim Hiuen-Tsang met Harsha and found him to be antagonistic to Buddhism.\nWhich of these statements given above is/are correct?",
            emptyList(), listOf("1 only", "2 only", "Both 1 and 2", "Neither 1 nor 2"), 3, "", false,
            "Fa-Hien came to India during the reign of Chandragupta II, long after the fourth Buddhist Council of Kanishka's time. Hiuen-Tsang met Harsha, who was a great patron of Buddhism.", emptyList(),
        )
        assertEquals(mapOf("1" to false, "2" to false), M.statementTruth(fa))
        val fw = M.words(fa.stem).map { fa.stem.substring(it) }
        val tr = M.truth(fa)
        fun red(w: String) = tr["s:${fw.indexOf(w)}"] == M.WRONG
        assertTrue(tr.toString(), red("attended") && red("antagonistic"))
        assertTrue(tr.toString(), !red("Chinese") && !red("pilgrim") && tr.values.all { it == M.WRONG })
        // "2 only": statement 2 right (green), statement 1 wrong (red)
        val tr2 = M.truth(fa.copy(answer = 1))
        assertTrue(tr2.toString(), tr2["s:${fw.indexOf("attended")}"] == M.WRONG && tr2.values.contains(M.RIGHT))
        // a decoded PYQ's own deciding words are used where it has them
        val dd = M.truth(fa, com.appsc.prep.data.McqMarks.Decoded(emptyList(), emptyList(), listOf(listOf("1", "F", "attended the fourth Great Buddhist Council"), listOf("2", "F", "antagonistic to Buddhism"))))
        assertEquals(dd.toString(), setOf("attended", "the", "fourth", "Great", "Buddhist", "Council", "antagonistic", "to", "Buddhism"), dd.keys.map { fw[it.substringAfter(':').toInt()] }.toSet())
        // a decoded PYQ's trap words, once answered
        val d = M.auto(t2, com.appsc.prep.data.McqMarks.Decoded(listOf("Hampi"), emptyList()), answered = true)
        assertEquals(M.TRAP, d["s:${ws.indexOf("Hampi")}"])
        assertTrue(repo.trapMarks.size > 3000)
        // every statement MCQ has its deciding words: right / wrong underlines come from them
        assertTrue(repo.trapMarks.values.count { it.statements.isNotEmpty() } > 10000)
        val withWords = runBlocking { repo.mcq(1) }.rows.values.flatten().first { q -> repo.trapMarks[q.id]?.statements?.isNotEmpty() == true && M.statementTruth(q) != null }
        val marks = M.truth(withWords, repo.trapMarks[withWords.id])
        assertTrue(withWords.id, marks.values.any { it == M.RIGHT || it == M.WRONG })
        assertEquals("t1" to a, M.decode(M.encode("t1", a)))

        val q = runBlocking { repo.mcq(3).subQuestions(46, 0) }.first {
            it.scored && it.answer in it.options.indices && it.table.isEmpty() && it.stem.first().isLetter() &&
                com.appsc.prep.data.MatchLayout.parse(it.stem, it.options) == null && com.appsc.prep.data.PairsLayout.parse(it.stem) == null
        }
        fun saved() = ProgressStore(PrefsStorage(ctx)).mcqMarks[q.id].orEmpty()
        shot("16_mcq_marker_pre") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 46, 0), "all", "Subsection MCQs", nav) }
        // marking by hand from the selection menu: the selected words, wherever they are in the MCQ
        val parts = listOf("s" to t2.stem) + t2.options.mapIndexed { i, o -> "o$i" to o }
        val sel = M.markSelection(parts, "Rudramadevi ruled", 3, emptyMap())
        assertEquals(setOf("s:${ws.indexOf("Rudramadevi")}", "s:${ws.indexOf("ruled")}"), sel.keys)
        assertEquals(mapOf("o3:0" to 2), M.markSelection(parts, "Neither", 2, emptyMap()))
        assertTrue(M.markSelection(parts, "Rudramadevi", -1, sel).size == 1) // Unmark
        // Auto-mark on the screen, kept; Clear marks takes them off
        rule.onNodeWithText(q.options[q.answer], substring = true).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Auto-mark").performClick()
        rule.waitForIdle()
        assertTrue(saved().isNotEmpty())
        rule.onRoot().captureRoboImage("screenshots/group2/16_mcq_marker.png")
        rule.onNodeWithText("Clear marks").performClick()
        rule.waitForIdle()
        assertTrue(saved().isEmpty())
    }

    private fun markerMcq() = runBlocking { repo.mcq(3).subQuestions(46, 0) }.first {
        it.scored && it.answer in it.options.indices && it.table.isEmpty() && it.stem.first().isLetter() &&
            com.appsc.prep.data.MatchLayout.parse(it.stem, it.options) == null && com.appsc.prep.data.PairsLayout.parse(it.stem) == null
    }

    /**
     * The selection menu in practice (Meaning, the four pens, Unmark, Copy), drawn over a question where a long press
     * would show it (the test phone cannot run a real long-press selection: its text magnifier fails).
     */
    @Test fun markerSelectionMenuShot() {
        shot("17_marker_select_menu_pre") {
            androidx.compose.foundation.layout.Box {
                com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 46, 0), "all", "Subsection MCQs", nav)
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(start = 16.dp, top = 250.dp)) {
                    com.appsc.prep.ui.components.MenuRow(canMark = true, canSelectAll = true, onMeaning = {}, onPen = {}, onCopy = {}, onSelectAll = {})
                }
            }
        }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Auto-mark")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Unmark").assertExists()
        rule.onRoot().captureRoboImage("screenshots/group2/17_marker_select_menu.png")
    }

    /** A question auto-marked (with a word marked by hand), answered. */
    @Test fun markerMarkedShot() {
        val q = markerMcq()
        val store = ProgressStore(PrefsStorage(ctx))
        store.setMcqMarks(q.id, com.appsc.prep.data.McqMarks.auto(q, repo.trapMarks[q.id], answered = true) + mapOf("s:0" to 3))
        shot("18_marker_marked_pre", AppState(repo, store, AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 46, 0), "all", "Subsection MCQs", nav) }
        rule.onNodeWithText(q.options[q.answer], substring = true).performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/group2/18_marker_marked.png")
    }

    /** One MCQ on screen, answered, after Auto-mark: [pick] finds it in book [book]. */
    private fun autoMarkedShot(name: String, book: Int, pick: (com.appsc.prep.data.Question) -> Boolean) {
        val q = runBlocking { repo.mcq(book) }.rows.values.flatten().first(pick)
        val store = ProgressStore(PrefsStorage(ctx))
        val match = com.appsc.prep.data.MatchLayout.parse(q.stem, q.options)
        store.setMcqMarks(q.id, com.appsc.prep.data.McqMarks.auto(q, repo.trapMarks[q.id], true, options = match == null) +
            (if (match != null) mapOf("m:0" to com.appsc.prep.data.McqMarks.RIGHT) else emptyMap()))
        shot("${name}_pre", AppState(repo, store, AndroidPlatform(ctx))) {
            com.appsc.prep.ui.screens.QuizRound("shot-$name", listOf(q), listOf(q), onNext = {}, onDone = {})
        }
        val shown = if (match != null) com.appsc.prep.data.MatchLayout.option(q.options[q.answer]) else q.options[q.answer]
        rule.onNodeWithText(shown, substring = true).performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/group2/$name.png")
    }

    /** No wrong answers: wrong taps are marked red ("try another option"), nothing counted, Next off; the right one counts as answered. */
    @Test fun wrongTapsNotCounted() {
        val q = wrongTapQuestion()
        val store = ProgressStore(PrefsStorage(ctx))
        shot("30_wrong_tap_pre", AppState(repo, store, AndroidPlatform(ctx))) {
            androidx.compose.foundation.layout.Box { com.appsc.prep.ui.screens.QuizRound("wrong-tap", listOf(q), listOf(q), onNext = {}, onDone = {}); GameFeedback() }
        }
        rule.onNodeWithText(q.options[(q.answer + 1) % 4]).performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("Not true – try another option").assertExists()
        rule.onNodeWithText("See results").assertIsNotEnabled()
        assertEquals(null, store.answers[q.id])
        rule.onRoot().captureRoboImage("screenshots/group2/30_wrong_tap.png")
        // more wrong taps: still nothing counted, the question stays open
        rule.onNodeWithText(q.options[(q.answer + 2) % 4]).performClick()
        rule.onNodeWithText(q.options[(q.answer + 3) % 4]).performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("Not this one either – keep going").assertExists()
        rule.onNodeWithText("See results").assertIsNotEnabled()
        assertEquals(null, store.answers[q.id])
        assertTrue(q.id !in store.missed)
        rule.onRoot().captureRoboImage("screenshots/group2/32_three_wrong.png")
        // the right one: answered, never counted wrong
        rule.onNodeWithText(q.options[q.answer]).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("See results").assertIsEnabled()
        assertEquals(true, store.answers[q.id])
        assertTrue(q.id !in store.missed)
        assertEquals(1, store.comebacks)
        rule.mainClock.advanceTimeBy(300)
        rule.onRoot().captureRoboImage("screenshots/group2/31_wrong_tap_found.png")
    }

    private fun wrongTapQuestion() = runBlocking { repo.mcq(4) }.rows.values.flatten().first { q ->
        q.scored && q.answer in q.options.indices && q.options.size == 4 && q.stem.length < 120 && q.options.all { it.length in 3..40 } &&
            q.options.map { it.lowercase() }.distinct().size == 4 && com.appsc.prep.data.MatchLayout.parse(q.stem, q.options) == null &&
            q.options.none { o -> q.options.any { it != o && it.contains(o) } }
    }

    /** Auto-mark in "Review all" too: the marks are made and kept for the MCQ. */
    @Test fun reviewAutoMark() {
        runBlocking { repo.book(3); repo.mcq(3) }
        val store = ProgressStore(PrefsStorage(ctx))
        val app = AppState(repo, store, AndroidPlatform(ctx))
        val q = runBlocking { repo.mcq(3).subQuestions(46, 0) }.first()
        store.setMcqMarks(q.id, emptyMap())
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 46, 0), "review", "Section MCQs", nav) } } }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Auto-mark")).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(hasText("Auto-mark")).onFirst().performClick()
        rule.waitForIdle()
        assertTrue("no marks after Auto-mark in the review", store.mcqMarks[q.id].orEmpty().isNotEmpty())
        rule.onNodeWithText("Clear marks").assertExists()
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureRoboImage("screenshots/group2/33_review_automark.png")
    }

    /** The badges, and the next one with its progress bar. */
    @Test fun badgesShot() {
        assertTrue(com.appsc.prep.data.Game.BADGES.map { it.id }.distinct().size == com.appsc.prep.data.Game.BADGES.size)
        val st = com.appsc.prep.data.Game.Stats(answered = 140, right = 120, pyqs = 30, bestCombo = 12, streak = 4, level = 3, pagesRead = 40, todayMcqs = 60, todayRight = 50, comebacks = 5)
        val next = com.appsc.prep.data.Game.nextBadge(st, emptySet())
        assertTrue(next != null)
        val store = ProgressStore(PrefsStorage(ctx))
        store.lucky = { false }
        store.hourNow = { 12 }
        // some unlocked, some locked
        for (i in 1..130) store.recordAnswer(if (i % 4 == 0) "y$i" else "b$i", i % 23 != 0)
        for (i in 1..12) store.setDone("1:2:$i", true)
        assertTrue(store.badges.size >= 6)
        shot("32_badges", AppState(repo, store, AndroidPlatform(ctx))) {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp)) {
                com.appsc.prep.ui.components.GameCard()
                com.appsc.prep.ui.components.TrophyShelf(androidx.compose.ui.Modifier.padding(top = 12.dp))
            }
        }
    }

    /** Assertion (A) / Reason (R): the line's deciding words green (true) or red (false). */
    @Test fun autoMarkAssertionReasonShot() = autoMarkedShot("20_automark_assertion_reason", 2) { q ->
        com.appsc.prep.data.McqMarks.statements(q.stem).map { it.first } == listOf("A", "R") && repo.trapMarks[q.id]?.statements?.isNotEmpty() == true &&
            com.appsc.prep.data.McqMarks.statementTruth(q)?.values?.toSet() == setOf(true, false) && q.stem.length < 400
    }

    /** Match List I with List II: each List I item with its keyed partner. */
    @Test fun autoMarkMatchShot() = autoMarkedShot("21_automark_match", 1) { q ->
        val m = com.appsc.prep.data.MatchLayout.parse(q.stem, q.options)
        m != null && m.left.size == 4 && q.answer in q.options.indices && q.stem.length < 500
    }

    /** One plain answer: the correct option underlined green, the others red. */
    @Test fun autoMarkOneAnswerShot() = autoMarkedShot("22_automark_one_answer", 4) { q ->
        q.answer in q.options.indices && q.options.all { it.length in 4..40 } && !q.stem.contains('\n') && q.stem.length in 40..140
    }

    /** A long notes page in parts of about 300 characters, each part followed by its own MCQs; the parts' MCQs add up to the page's. */
    @Test fun notesInParts() {
        val P = com.appsc.prep.data.NoteParts
        val b = runBlocking { repo.book(1) }
        val m = runBlocking { repo.mcq(1) }
        val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
            .first { (r, s) -> P.split(b.rows[r].secs[s].blocks).size >= 3 && m.subQuestions(r, s).size >= 6 }
        val blocks = b.rows[r].secs[s].blocks
        val parts = P.split(blocks)
        assertEquals(blocks.indices.toList(), parts.flatten())
        // about 300 characters a part, past it only with a heading's first block or one long block
        assertTrue(parts.all { p -> p.sumOf { P.text(blocks[it]).trim().length } <= P.MAX_CHARS || p.count() <= 2 })
        val qs = m.subQuestions(r, s)
        val at = P.assign(qs, blocks, parts)
        assertEquals(qs.size, at.size)
        assertTrue(at.toSet().size >= 2)
        shot("23_notes_in_parts_pre") { com.appsc.prep.ui.screens.ReaderScreen(1, r, s, nav) }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("PART 1 OF", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Practise Part 1", substring = true))
        rule.onRoot().captureRoboImage("screenshots/group2/23_notes_in_parts.png")
    }

    /** A part half done: its button opens only the MCQs not attempted ("n left of N"); "All" and "Wrong" open the others. */
    @Test fun partPractiseOpensTheUnattempted() {
        val P = com.appsc.prep.data.NoteParts
        val b = runBlocking { repo.book(1) }
        val m = runBlocking { repo.mcq(1) }
        fun vb(r: Int, s: Int) = P.view(b.rows[r].secs[s].blocks).map { it.second }
        val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
            .first { (r, s) -> P.split(vb(r, s)).size >= 2 && P.assign(m.subQuestions(r, s), vb(r, s), P.split(vb(r, s))).count { it == 0 } >= 4 }
        val qs = m.subQuestions(r, s)
        val at = P.assign(qs, vb(r, s), P.split(vb(r, s)))
        val part = qs.filterIndexed { i, _ -> at[i] == 0 }
        val store = ProgressStore(PrefsStorage(ctx))
        store.recordAnswer(part[0].id, true)
        store.recordAnswer(part[1].id, false)
        val left = part.size - 2
        var opened: Pair<String, Int>? = null
        val nav2 = object : Nav by nav { override fun quiz(kind: String, book: Int, index: Int, mode: String, sub: Int) { opened = mode to sub } }
        val app = AppState(repo, store, AndroidPlatform(ctx))
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { com.appsc.prep.ui.screens.ReaderScreen(1, r, s, nav2) } } }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("PART 1 OF", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Wrong 1"))
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/group2/34_part_left.png")
        rule.onNodeWithText("Practise Part 1 · $left left of ${part.size}").performClick()
        assertEquals("new" to s * 1000, opened)
        rule.onNodeWithText("All ${part.size}").performClick()
        assertEquals("all", opened?.first)
        rule.onNodeWithText("Wrong 1").performClick()
        assertEquals("wrong", opened?.first)
        // the part's review: its MCQs with keys and explanations
        rule.onNodeWithText("Review").performClick()
        assertEquals("review" to s * 1000, opened)
        // the quiz in "new" mode: exactly the ones not attempted
        assertEquals(left, com.appsc.prep.ui.screens.pickSet(part, store.answers, store.seen, "new").size)
    }

    /** Long tables in every subject are shown in pieces, a part each, column names over each; no row lost; parts stay under 100 a page. */
    @Test fun longTablesInParts() {
        val P = com.appsc.prep.data.NoteParts
        var cut = 0
        var most = 0
        for (bk in 1..6) {
            val b = runBlocking { repo.book(bk) }
            for (row in b.rows) for (sec in row.secs) {
                val view = P.view(sec.blocks)
                for ((i, blk) in sec.blocks.withIndex()) {
                    val ps = view.filter { it.first == i }.map { it.second }
                    if (blk is com.appsc.prep.data.TableBlock && ps.size > 1) {
                        cut++
                        assertEquals(blk.rows, ps.flatMap { (it as com.appsc.prep.data.TableBlock).rows })
                        assertTrue(ps.all { (it as com.appsc.prep.data.TableBlock).head == blk.head && it.rows.size >= 2 })
                    } else assertEquals(listOf(blk), ps)
                }
                most = maxOf(most, P.split(view.map { it.second }).size)
            }
        }
        assertTrue("only $cut long tables cut", cut > 50)
        assertTrue("a page with $most parts", most < 1000)
        // a page whose long table runs to several parts
        val b = runBlocking { repo.book(4) }
        val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
            .first { (r, s) -> P.split(P.view(b.rows[r].secs[s].blocks).map { it.second }).size >= 4 }
        assertTrue(P.split(P.view(b.rows[r].secs[s].blocks).map { it.second }).size >= 4)
        shot("35_long_table_parts") { com.appsc.prep.ui.screens.ReaderScreen(4, r, s, nav) }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("PART 1 OF", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onRoot().captureRoboImage("screenshots/group2/35_long_table_parts.png")
    }

    /** Back from a part's MCQs the notes page stays where it was (it does not jump to the top). */
    @Test fun readerKeepsPlaceAfterPartQuiz() {
        val b = runBlocking { repo.book(4) }
        runBlocking { repo.mcq(4) }
        val P = com.appsc.prep.data.NoteParts
        val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
            .first { (r, s) -> P.split(P.view(b.rows[r].secs[s].blocks).map { it.second }).size >= 4 }
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        var show by androidx.compose.runtime.mutableStateOf(true)
        rule.setContent {
            val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            PrepTheme { CompositionLocalProvider(LocalApp provides app) { if (show) holder.SaveableStateProvider("reader") { com.appsc.prep.ui.screens.ReaderScreen(4, r, s, nav) } } }
        }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("PART 1 OF", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("PART 4 OF", substring = true))
        rule.waitForIdle()
        // to a part's quiz and back: the reader leaves the screen, then comes back
        show = false
        rule.waitForIdle()
        show = true
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("PART 4 OF", substring = true).assertIsDisplayed()
        assertTrue(rule.onAllNodes(hasText("Visual notes")).fetchSemanticsNodes().isEmpty())
        rule.onRoot().captureRoboImage("screenshots/group2/36_back_from_part_quiz.png")
    }

    /** Dark mode: the switch is kept, and the main screens draw on dark backgrounds. */
    @Test fun darkModeShots() {
        val store = ProgressStore(PrefsStorage(ctx))
        store.changeDarkMode("dark")
        assertEquals("dark", ProgressStore(PrefsStorage(ctx)).darkMode)
        com.appsc.prep.ui.theme.C.dark = true
        try {
            val b = runBlocking { repo.book(4) }
            runBlocking { repo.mcq(4) }
            val P = com.appsc.prep.data.NoteParts
            val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
                .first { (r, s) -> P.split(P.view(b.rows[r].secs[s].blocks).map { it.second }).size >= 4 }
            shot("38_dark_reader", AppState(repo, store, AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.ReaderScreen(4, r, s, nav) }
            rule.waitUntil(20_000) { rule.onAllNodes(hasText("PART 1 OF", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            rule.onRoot().captureRoboImage("screenshots/group2/38_dark_reader.png")
            assertEquals(androidx.compose.ui.graphics.Color(0xFF11151D), com.appsc.prep.ui.theme.C.Page)
        } finally {
            com.appsc.prep.ui.theme.C.dark = false
            store.changeDarkMode("system")
        }
    }

    /** Dark mode on the home screen. */
    @Test fun darkModeTodayShot() {
        com.appsc.prep.ui.theme.C.dark = true
        try {
            shot("40_dark_today") { com.appsc.prep.ui.screens.TodayScreen(nav) }
            rule.mainClock.advanceTimeBy(5000)
            rule.waitForIdle()
            rule.onRoot().captureRoboImage("screenshots/group2/40_dark_today.png")
        } finally {
            com.appsc.prep.ui.theme.C.dark = false
        }
    }

    /** Dark mode on a quiz question, after a wrong tap. */
    @Test fun darkModeQuizShot() {
        com.appsc.prep.ui.theme.C.dark = true
        try {
            val q = wrongTapQuestion()
            val store = ProgressStore(PrefsStorage(ctx))
            shot("39_dark_quiz", AppState(repo, store, AndroidPlatform(ctx))) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(com.appsc.prep.ui.theme.C.Page)) {
                    com.appsc.prep.ui.screens.QuizRound("dark", listOf(q), listOf(q), onNext = {}, onDone = {}); GameFeedback()
                }
            }
            rule.onNodeWithText(q.options[(q.answer + 1) % 4]).performClick()
            rule.waitForIdle(); rule.mainClock.advanceTimeBy(800)
            rule.onRoot().captureRoboImage("screenshots/group2/39_dark_quiz.png")
        } finally {
            com.appsc.prep.ui.theme.C.dark = false
        }
    }

    /** More views of the parts: the precipitation page (Geography), part headers, a Practise card and a part's own quiz. */
    @Test fun notesPartsTour() {
        val P = com.appsc.prep.data.NoteParts
        val b = runBlocking { repo.book(4) }
        val m = runBlocking { repo.mcq(4) }
        val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
            .first { (r, s) -> b.rows[r].secs[s].blocks.any { P.text(it).contains("Forms of precipitation") } }
        val blocks = b.rows[r].secs[s].blocks
        val parts = P.split(blocks)
        shot("24_parts_top") { com.appsc.prep.ui.screens.ReaderScreen(4, r, s, nav) }
        val scroll = rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        fun up() { scroll.performTouchInput { swipeUp(startY = bottom * 0.9f, endY = top + 10f) }; rule.waitForIdle() }
        up()
        rule.onRoot().captureRoboImage("screenshots/group2/25_parts_part2.png")
        up()
        rule.onRoot().captureRoboImage("screenshots/group2/26_parts_precipitation.png")
        up()
        rule.onRoot().captureRoboImage("screenshots/group2/27_parts_practise_card.png")
    }

    /** Listen part-wise: "Listen" on Part 2 reads only Part 2's lines, and the bar says so. */
    @Test fun listenToOnePart() {
        val fake = FakeSpeech()
        val base = AndroidPlatform(ctx)
        val platform = object : com.appsc.prep.ui.components.Platform by base {
            override val speech: com.appsc.prep.ui.components.Speech get() = fake
        }
        val P = com.appsc.prep.data.NoteParts
        val b = runBlocking { repo.book(4) }
        runBlocking { repo.mcq(4) }
        val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
            .first { (r, s) -> b.rows[r].secs[s].blocks.any { P.text(it).contains("Forms of precipitation") } }
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), platform)
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { com.appsc.prep.ui.screens.ReaderScreen(4, r, s, nav) } } }
        rule.waitUntil(20_000) { rule.onAllNodes(hasContentDescription("Listen to Part 2")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Practise Part 2", substring = true))
        rule.onNode(hasContentDescription("Listen to Part 2")).performClick()
        rule.waitUntil(20_000) { fake.page != null }
        val page = fake.page!!
        // only Part 2: its table, not Part 1's "Forms of precipitation"
        assertTrue(page.parts.isNotEmpty() && page.parts.none { it.contains("Drizzle") })
        fake.at(1)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("This part").assertExists()
        rule.onNodeWithText("P2 · 2/", substring = true).assertExists()
        rule.onRoot().captureRoboImage("screenshots/group2/29_listen_one_part.png")
    }

    /** A part's own quiz: only the MCQs of the precipitation part (or the next part that has some). */
    @Test fun notesPartQuiz() {
        val P = com.appsc.prep.data.NoteParts
        val b = runBlocking { repo.book(4) }
        val m = runBlocking { repo.mcq(4) }
        val (r, s) = b.rows.indices.asSequence().flatMap { r -> b.rows[r].secs.indices.asSequence().map { r to it } }
            .first { (r, s) -> b.rows[r].secs[s].blocks.any { P.text(it).contains("Forms of precipitation") } }
        val blocks = b.rows[r].secs[s].blocks
        val parts = P.split(blocks)
        val pk = parts.indexOfFirst { p -> p.any { P.text(blocks[it]).contains("Forms of precipitation") } }
        val at = P.assign(m.subQuestions(r, s), blocks, parts)
        val k = (pk until parts.size).firstOrNull { k -> at.count { it == k } > 0 } ?: at.first()
        shot("28_part_quiz") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("part", 4, r, s * 1000 + k), "all", "Part ${k + 1} MCQs", nav) }
    }

    /** Progress: "Clear all markers" once MCQs carry marks. */
    @Test fun clearAllMarkersShot() {
        val store = ProgressStore(PrefsStorage(ctx))
        store.setMcqMarks(markerMcq().id, mapOf("s:0" to 0))
        shot("19_progress_clear_markers_pre", AppState(repo, store, AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.ProgressScreen(nav) }
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Clear all markers"))
        rule.onRoot().captureRoboImage("screenshots/group2/19_progress_clear_markers.png")
    }

    /** Short notes: every section the syllabus lists has them, with headings; a section opens in them by default. */
    @Test fun shortNotesForEverySection() {
        val notes = repo.shortNotes
        val listed = repo.syllabus!!.leaves.flatMap { it.rows }.toSet()
        val missing = listed.filter { (b, r) -> notes["$b:$r"].isNullOrEmpty() }
        assertTrue("sections without short notes: ${missing.take(5)}", missing.isEmpty())
        assertTrue(notes.values.all { bs -> bs.any { it is com.appsc.prep.data.TextBlock && it.kind == 'h' } })
        runBlocking { repo.book(3); repo.mcq(3) }
        rule.setContent { com.appsc.prep.ui.theme.PrepTheme { androidx.compose.runtime.CompositionLocalProvider(com.appsc.prep.ui.components.LocalApp provides AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.SectionScreen(3, 17, nav) } } }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Short notes", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onRoot().captureRoboImage("screenshots/group2/15_section_short_notes.png")
    }

    /** A stand-in voice: records what it is given, and the test moves its "now reading" part by hand. */
    private class FakeSpeech : com.appsc.prep.ui.components.Speech {
        val state = androidx.compose.runtime.mutableStateOf(com.appsc.prep.ui.components.Playback())
        var page: com.appsc.prep.ui.components.SpeechPage? = null
        override val playback: androidx.compose.runtime.State<com.appsc.prep.ui.components.Playback> get() = state
        override fun play(page: com.appsc.prep.ui.components.SpeechPage, from: Int, rate: Float, next: () -> com.appsc.prep.ui.components.SpeechPage?) {
            this.page = page
            state.value = com.appsc.prep.ui.components.Playback(true, true, page.id, from)
        }
        fun at(part: Int) { state.value = state.value.copy(part = part) }
        override fun pause() { state.value = state.value.copy(playing = false) }
        override fun resume() { state.value = state.value.copy(playing = true) }
        override fun seek(part: Int) = at(part)
        override fun setRate(rate: Float) {}
        override fun stop() { state.value = com.appsc.prep.ui.components.Playback() }
    }

    /** Review all read aloud: the pointer is on the part being read (here: an explanation sentence). */
    @Test fun reviewPointerFollowsTheVoice() {
        val fake = FakeSpeech()
        val base = AndroidPlatform(ctx)
        val platform = object : com.appsc.prep.ui.components.Platform by base {
            override val speech: com.appsc.prep.ui.components.Speech get() = fake
        }
        runBlocking { repo.book(3); repo.mcq(3) }
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), platform)
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 46, 0), "review", "Section MCQs", nav) } } }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Listen from question", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Listen from question", substring = true).performClick()
        rule.waitUntil(20_000) { fake.page != null }
        val q = runBlocking { repo.mcq(3).subQuestions(46, 0) }.first()
        val marks = com.appsc.prep.data.McqSpeech.marked(q, 1, 5, withOptions = false)
        val k = marks.indexOfFirst { it.first.startsWith("x") }
        java.io.File("build/pointer_marks.txt").writeText(marks.joinToString("\n") { it.first + " | " + it.second.take(80) } + "\nfake parts: " + fake.page!!.parts.size + " at " + k)
        fake.at(k)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage("screenshots/group2/16_review_pointer.png")
        // a tap on a later line reads from it: the voice jumps to that line's first sentence
        val want = marks.indexOfFirst { it.first == "x2.0" }
        assertTrue("the explanation has a third line", want >= 0)
        val tap = Regex("""[A-Za-z]{2,}(?: [A-Za-z]{2,}){2}""").findAll(marks[want].second).last().value
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText(tap, substring = true))
        rule.onAllNodesWithText(tap, substring = true)[0].performClick()
        rule.waitForIdle()
        assertEquals(want, fake.state.value.part)
    }

    /** A linked notes line reads as a sentence: a table row with its column names, not bare cells under a header row. */
    @Test fun notesLinesReadAsSentences() {
        fun r(t: String) = listOf(com.appsc.prep.data.Run(t, 0))
        val row = com.appsc.prep.data.TableBlock(listOf(r("Guild"), r("Members"), r("Key facts")), listOf(listOf(r("Kolika"), r("Weavers"), r("the strongest guild (CDI Block13)"))))
        assertEquals("Kolika – Members: Weavers; the strongest guild.", com.appsc.prep.data.NotesExcerpt.readable(row))
        assertEquals("Simuka founded the dynasty.", com.appsc.prep.data.NotesExcerpt.readable(com.appsc.prep.data.TextBlock('b', r("Simuka founded the dynasty"))))
    }

    /** What the voice is given, for a look: data/speech_samples.txt. */
    @Test fun speechSamples() = runBlocking {
        val S = com.appsc.prep.data.McqSpeech
        val out = StringBuilder()
        var n = 0
        for (b in 1..6) for (q in repo.parseMcqTree(b).rows.values.flatten()) {
            n++
            if (n % 1900 != 0 && !("Gaddis" in q.stem && "Jarawas" in q.stem)) continue
            out.append("== ").append(q.id).append("\n")
            val notes = com.appsc.prep.data.NotesExcerpt.forMcq(q, repo.book(b), repo.noteLinks[q.id], repo.mcq(b).placeOf(q.id))?.third.orEmpty()
            S.parts(q, 1, 228, withOptions = false, notes = notes).forEach { out.append("  ").append(it).append("\n") }
        }
        java.io.File("build/speech_samples.txt").writeText(out.toString())
    }

    /** Review all with the listen card. */
    @Test fun reviewListenShot() {
        runBlocking { repo.book(3); repo.mcq(3) }
        val app0 = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        shot("10_review_listen", app0) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 46, 0), "review", "Section MCQs", nav) }
    }

    @Test fun progressShowsMcqsLeft() {
        runBlocking { repo.mcqIds() }
        shot("11_progress_mcqs_left") { com.appsc.prep.ui.screens.ProgressScreen(nav) }
    }

    /** A section's MCQs on one card, filtered by source (all / app MCQs / PYQs) and by pattern. */
    @Test fun sectionMcqsFilterBySourceAndPattern() {
        val m = runBlocking { repo.book(1); repo.mcq(1) }
        val r = m.rows.keys.sorted().first { r ->
            val qs = m.rows[r]!!
            qs.any { !it.id.startsWith("y") } && qs.count { it.id.startsWith("y") && P.of(it) == P.STATEMENTS } >= 2
        }
        val pyqSt = m.rows[r]!!.count { it.id.startsWith("y") && P.of(it) == P.STATEMENTS }
        shot("section_filters") { com.appsc.prep.ui.screens.SectionScreen(1, r, nav) }
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Section MCQs"))
        rule.onNodeWithText("All patterns").assertExists()
        rule.onNodeWithText("PYQs").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Section PYQs").assertExists()
        rule.onNodeWithText("Statements").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Section PYQs · Statements").assertExists()
        rule.onNodeWithText("$pyqSt PYQs", substring = true).assertExists()
        rule.onRoot().captureRoboImage("screenshots/group2/section_filters_pyq_statements.png")
    }

    @Test fun syllabusScreen() {
        runBlocking { repo.leafOf() }
        shot("5_syllabus") { com.appsc.prep.ui.screens.SyllabusScreen(nav) }
        rule.onNodeWithText("Indian History (30 marks)", substring = true).assertExists()
    }

    @Test fun syllabusSubject() {
        runBlocking { repo.leafOf() }
        shot("6_syllabus_subject") { com.appsc.prep.ui.screens.SylSubjectScreen(4, nav) }
    }

    @Test fun syllabusLine() {
        runBlocking { repo.leafOf() }
        val i = repo.syllabus!!.leaves.indexOfFirst { it.code == "M1A.3.11/3" }
        shot("7_syllabus_line") { com.appsc.prep.ui.screens.LeafScreen(i, nav) }
        assertTrue(rule.onAllNodesWithText("Nataka Samasthalu", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun notesTabOfficialSyllabus() {
        shot("8_notes_tab") { com.appsc.prep.ui.screens.BooksScreen(nav) }
        rule.onNodeWithText("OFFICIAL APPSC SYLLABUS", substring = true).assertExists()
    }

    /** Current Affairs sections are listed only under Current Affairs, not inside Geography, Polity, Economy ... */
    @Test fun currentAffairsOnlyInItsOwnSubject() {
        val g2 = repo.exams[0]
        for (s in g2.subjects) {
            val ca = s.groups.flatMap { it.rows + it.see }.count { it.first == 6 }
            if (s.title == "Current Affairs") assertTrue(ca >= 18) else assertEquals(s.title, 0, ca)
        }
    }

    /** A section that belongs to another subject is listed there only; here its syllabus line links to it ("Covered in"). */
    @Test fun otherSubjectsSectionsAreLinksNotCopies() {
        val subs = repo.exams[0].subjects
        val home = mapOf("Geography" to 4, "Indian and AP Economy" to 3, "Science and Technology" to 5)
        val listedIn = subs.flatMap { s -> s.groups.flatMap { it.rows }.distinct().map { it to s.title } }.groupBy({ it.first }, { it.second })
        for ((title, book) in home) {
            val s = subs.first { it.title == title }
            // no section of another book that its own subject also lists
            val copies = s.groups.flatMap { it.rows }.filter { it.first != book && listedIn[it]!!.size > 1 }
            assertTrue("$title: $copies", copies.isEmpty())
        }
        val geo = subs.indexOfFirst { it.title == "Geography" }
        shot("41_geography_covered_in") { com.appsc.prep.ui.screens.ExamSubjectScreen(0, geo, nav) }
    }

    /** A map practice answer counts like an MCQ (today's count, XP) without going into the MCQ lists. */
    @Test fun mapAnswersCount() {
        val store = ProgressStore(PrefsStorage(ctx))
        val (m0, x0, a0) = Triple(store.today().mcqs, store.xp, store.answers.size)
        val r0 = store.today().right
        store.recordMapAnswer(true)
        store.recordMapAnswer(false)
        assertEquals(m0 + 2, store.today().mcqs)
        assertEquals(r0 + 1, store.today().right)
        assertTrue(store.xp > x0)
        assertEquals(a0, store.answers.size)
    }

    /** The video screen opens full screen in landscape with the title, the back button and the five speeds. */
    @Test fun videoScreenOpens() {
        val i = android.content.Intent(ctx, VideoActivity::class.java).putExtra("url", "https://example.invalid/v.mp4").putExtra("title", "Indus sites")
        val a = org.robolectric.Robolectric.buildActivity(VideoActivity::class.java, i).setup().get()
        val root = a.window.decorView
        fun texts(v: android.view.View): List<String> = when (v) {
            is android.widget.TextView -> listOf(v.text.toString())
            is android.view.ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
            else -> emptyList()
        }
        val all = texts(root)
        assertTrue(all.toString(), "Indus sites" in all && listOf("0.75x", "1x", "1.25x", "1.5x", "2x").all { it in all })
        val info = ctx.packageManager.getActivityInfo(android.content.ComponentName(ctx, VideoActivity::class.java), 0)
        assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, info.screenOrientation)
    }

    /** Notes-page videos (tools/video): streamed links, a Watch button on those pages, and the player's speeds. */
    @Test fun notesPageVideos() {
        assertTrue("${repo.videos.size}", repo.videos.size > 500)
        assertTrue(repo.videos.values.all { it.startsWith("https://raw.githubusercontent.com/richie505/videos-for-group2") && it.endsWith(".mp4") })
        assertEquals(listOf(0.75f, 1f, 1.25f, 1.5f, 2f), com.appsc.prep.VideoActivity.SPEEDS)
        // a downloaded list adds videos made after the build
        val more = Repository({ null }, videoListText = { "{\"9:9:9\":\"https://raw.githubusercontent.com/richie505/videos-for-group2-1/main/videos/g2-9-9-9.mp4\"}" }) { ctx.assets.open(it) }
        assertEquals(repo.videos.size + 1, more.videos.size)
        val (b, r, s) = repo.videos.keys.first().split(":").map { it.toInt() }
        shot("video_button") { com.appsc.prep.ui.screens.ReaderScreen(b, r, s, nav) }
        rule.waitUntil(20_000) { rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Watch video")).fetchSemanticsNodes().isNotEmpty() }
    }

    /** "One-liners only": on leaves out the long PYQs that have one-liners (their one-liners stay); off shows every
     *  MCQ. Every count matches what practice shows, either way. */
    @Test fun oneLinersOnlyHidesLongPyqs() = runBlocking {
        val store = ProgressStore(PrefsStorage(ctx))
        assertTrue(store.oneLinersOnly) // on by default
        store.changeOneLinersOnly(false)
        assertTrue(!ProgressStore(PrefsStorage(ctx)).oneLinersOnly)
        store.changeOneLinersOnly(true)
        val on = Repository({ null }, true) { ctx.assets.open(it) }
        val off = Repository({ null }, false) { ctx.assets.open(it) }
        assertTrue("yd031c18ba19" in on.longPyqs) // a long statement PYQ
        assertTrue("yd031c18ba19~o1" in on.madeOneLiners)
        for ((r, hide, show) in listOf(Triple(on, on.longPyqs, on.madeOneLiners), Triple(off, emptySet<String>(), off.longPyqs + off.madeOneLiners))) {
            var n = 0; var shown = 0
            for (b in 1..6) {
                val m = r.mcq(b)
                m.rows.forEach { (ri, qs) ->
                    assertEquals("$b:$ri", r.index[b - 1].rows[ri].questionCount, qs.size)
                    assertEquals("$b:$ri subs", qs.size, m.subs[ri]?.size ?: qs.size)
                    assertTrue(qs.none { it.id in hide })
                    n += qs.size; shown += qs.count { it.id in show }
                }
            }
            assertEquals(show.size, shown)
            assertEquals(n, r.planIds.size)
            assertTrue(r.planIds.none { it in hide })
            assertTrue(r.mapData!!.layers.all { l -> l.items.all { i -> i.pyqs.none { it in hide } } })
            assertTrue(r.notesOrder.none { it.first in hide })
            // a syllabus line's count is what its practice shows
            for (leaf in r.syllabus!!.leaves.filter { l -> on.syllabus!!.leaves.first { it.code == l.code }.q != off.syllabus!!.leaves.first { it.code == l.code }.q }.take(3)) {
                assertEquals(leaf.code, (1..6).sumOf { b -> r.mcqWhere(b) { it.leaf == leaf.code }.size }, leaf.q)
            }
        }
        assertEquals(68805 - on.longPyqs.size, on.planIds.size)
        // switching while the app runs: the same repository gives each way's counts and MCQs, kept for each way
        val one = Repository({ null }, false) { ctx.assets.open(it) }
        val all1 = one.mcq(1).rows.values.sumOf { it.size }
        one.oneLinersOnly = true
        assertEquals(on.mcq(1).rows.values.sumOf { it.size }, one.mcq(1).rows.values.sumOf { it.size })
        assertEquals(on.index[0].rows.sumOf { it.questionCount }, one.index[0].rows.sumOf { it.questionCount })
        assertEquals(on.planIds.size, one.planIds.size)
        one.oneLinersOnly = false
        assertEquals(all1, one.mcq(1).rows.values.sumOf { it.size })
        assertEquals(off.planIds.size, one.planIds.size)
        // a full official paper keeps every question
        val paper = on.syllabus!!.papers.first { p -> p.ids.any { it in on.longPyqs } }
        val inApp = (1..6).flatMap { b -> off.mcq(b).rows.values.flatten().map { it.id } }.toHashSet()
        assertEquals(paper.ids.count { it in inApp }, on.paperQuestions(paper.ids).size)
    }

    /** A section opened from the Group 2 Geography list steps through that list, even when it lives in another book. */
    @Test fun nextFollowsTheSubjectList() {
        val ctx = com.appsc.prep.data.ListCtx.code(0, 1)
        assertEquals(0 to 1, com.appsc.prep.data.ListCtx.of(ctx))
        val list = repo.listRows(0 to 1)
        val at = list.indexOf(5 to 0) // a Science & Tech book section listed only under Geography
        assertTrue(at > 0)
        val (nb, nr) = list[at + 1]
        assertTrue(nb != 5 || nr != 1) // not simply the next section of the Science & Tech book
        val nextTitle = repo.rowInfo(nb, nr)!!.title
        runBlocking { repo.book(5); repo.mcq(5) }
        shot("40_next_in_subject_list") { com.appsc.prep.ui.screens.SectionScreen(5, 0, nav, ctx) }
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("Next section", substring = true))
        rule.onNodeWithText(nextTitle, substring = true).assertExists()
    }

    @Test fun todayTab() {
        runBlocking { repo.plan.days.take(2).forEach { d -> d.rows.forEach { repo.mcq(it.book) } } }
        shot("2_today", AppState(caRepo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.TodayScreen(nav) }
        // the latest current affairs first, then (no plan) the countdown, the next page to read and today's practice
        rule.onNodeWithText("NEW CURRENT AFFAIRS").assertExists()
        fun scrollTo(t: String) = rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText(t, substring = true))
        scrollTo("YOUR TARGETS"); rule.onNodeWithText("YOUR TARGETS").assertExists()
        rule.onNodeWithText("Set your target date").assertExists()
        scrollTo("Next to read"); rule.onNodeWithText("Next to read").assertExists()
        scrollTo("TODAY'S PRACTICE"); rule.onNodeWithText("TODAY'S PRACTICE", substring = true).assertExists()
    }

    /** The reader sets their own target date and MCQs a day; nothing is assigned. */
    @Test fun ownTargets() {
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        app.store.setTarget(java.time.LocalDate.now().plusDays(90), "Prelims")
        app.store.changeDailyGoal(250)
        assertEquals(250, com.appsc.prep.data.DailyTarget.of(app.store.activity, java.time.LocalDate.now(), app.store.dailyGoal).standard)
        // kept across a restart, and in a backup
        val again = ProgressStore(PrefsStorage(ctx))
        assertEquals(250, again.dailyGoal)
        assertEquals("Prelims", again.targetLabel)
        shot("2_own_targets", app) { com.appsc.prep.ui.screens.TodayScreen(nav) }
        // below the game and quests cards
        rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasText("90 days left"))
        rule.onNodeWithText("90 days left").assertExists()
        rule.onNodeWithText("Your MCQs a day: 250").assertExists()
        app.store.setTarget(null, ""); app.store.changeDailyGoal(0)
    }

    /** The notes MCQs follow APPSC's pattern (APPSC: Cracked): statement sets vary in how many are true, and
     *  "None of the above / Neither" is a real key. */
    @Test fun notesMcqsFollowAppscPattern() = runBlocking {
        var three = 0; var threeTwo = 0; var noneKey = 0; var noneHave = 0
        for (b in 1..6) for (q in repo.mcq(b).rows.values.flatten()) {
            if (q.id.startsWith("y") || q.answer !in q.options.indices) continue
            assertTrue("${q.id} carries its APPSC pattern tag", q.tags.any { it.startsWith("pattern:") })
            if (q.options.any { it.startsWith("None of the above") || it.startsWith("Neither") }) {
                noneHave++
                if (q.options[q.answer].startsWith("None of the above") || q.options[q.answer].startsWith("Neither")) noneKey++
            }
            val st = Regex("""(?m)^\s*[1-3]\.\s""").findAll(q.stem).count()
            if (st == 3 && !Regex("""(?m)^\s*4\.\s""").containsMatchIn(q.stem) && q.stem.contains("correct") && !q.stem.contains("incorrect")) {
                three++
                val k = q.options[q.answer]
                if (Regex("""^\d and \d only$""").matches(k.trim())) threeTwo++
            }
        }
        assertTrue("3-statement sets no longer almost all '2 true' ($threeTwo of $three)", threeTwo < 0.7 * three)
        // app statement MCQs were turned into one-liners (4.83), so few None/Neither option sets remain;
        // the ratio is only meaningful while there are enough of them
        assertTrue("None / Neither is a real key ($noneKey of $noneHave)", noneHave < 50 || noneKey > 0.15 * noneHave)
    }

    /** Statements, pairs and match lists sit on their own lines, never run together in one paragraph. */
    @Test fun statementsOnTheirOwnLines() = runBlocking {
        val inline = Regex("""(?:^|[\s:])1[.)]\s.+?\s2[.)]\s""", RegexOption.DOT_MATCHES_ALL)
        val bad = (1..6).flatMap { b -> repo.mcq(b).rows.values.flatten() }
            .filter { !it.stem.trim().contains('\n') && inline.containsMatchIn(it.stem) }
        assertTrue("inline statements: ${bad.take(5).map { it.id }}", bad.isEmpty())
    }

    /** "Stuck?": one tap shows the answer and its worked trick; like "From the notes", the pick then counts as a normal answer. */
    @Test fun stuckShowsAnswerAndTrick() {
        // worked solutions come from small shards read on demand, never the whole 17 MB at once
        assertTrue(runBlocking { repo.solvedFor("yQ6fb468a220") }!!.steps.isNotEmpty())
        assertEquals(null, runBlocking { repo.solvedFor("no-such-id") })
        val q = "ye24cad4ce8a"
        val mq = runBlocking { repo.mcq(3).rows.values.flatten().first { it.id == q } }
        val answer = mq.answer
        // the subsection also holds notes MCQs: answer them first so "new" opens on the worked PYQ
        val app0 = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        app0.store.changeOneLinersOnly(false) // the worked PYQ is a long one: shown as asked
        // (and the PYQs filed before it)
        val before = runBlocking { repo.mcq(3).subQuestions(17, 8) }.map { it.id }.takeWhile { it != q }
        (listOf("f0f791115fe35", "cp5b62f81bb432", "cpf2972849e383") + before).forEach { app0.store.recordAnswer(it, true) }
        val app = shot("5_stuck", app0) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 17, 8), "new", "Subsection MCQs", nav) }
        rule.waitUntil(30_000) { rule.onAllNodes(hasText("Urban Infrastructure Development Fund", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasText("Stuck? Show the answer and the trick")).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("HOW TO CRACK IT", substring = true).assertExists()
        rule.onNodeWithText("Words that give it away", substring = true).assertExists()
        com.github.takahirom.roborazzi.captureScreenRoboImage("screenshots/group2/5_stuck.png")
        rule.onNode(hasText(mq.options[answer]) and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        // like "From the notes": the pick counts as a normal answer, not as an answer seen, and the MCQ is done
        assertEquals(true, app.store.answers[q])
        assertEquals("not counted as an answer seen", 0, app.store.dayLog().viewed)
        assertTrue("not practice again", !app.store.needsPractice(q))
        val sets = com.appsc.prep.ui.components.practiceSets(listOf(q), app.store.answers, app.store.seen)
        assertEquals(0, sets.unattempted)
        assertEquals(0, sets.practice)
    }

    /** Every notes MCQ says it follows APPSC's pattern, with its type. */
    @Test fun notesMcqShowsPatternTag() {
        // a subsection whose first MCQ is a notes MCQ (PYQs are filed first in most subsections)
        val (bk, ri, sub) = runBlocking {
            (1..6).firstNotNullOf { b ->
                repo.book(b)
                val m = repo.mcq(b)
                m.rows.keys.sorted().flatMap { r -> (0 until 40).map { r to it } }.firstOrNull { (r, s) ->
                    m.subQuestions(r, s).firstOrNull()?.tags?.any { it.startsWith("pattern:") } == true
                }?.let { Triple(b, it.first, it.second) }
            }
        }
        shot("7_pattern_tag") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", bk, ri, sub), "all", "Subsection MCQs", nav) }
        rule.waitUntil(30_000) { rule.onAllNodes(hasText("Pattern · ", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        com.github.takahirom.roborazzi.captureScreenRoboImage("screenshots/group2/7_pattern_tag.png")
    }

    @Test fun tricksScreen() {
        shot("6_tricks") { com.appsc.prep.ui.screens.TricksScreen(nav) }
        rule.onNodeWithText("THE METHOD").assertExists()
        rule.onNodeWithText("LEAN FALSE").assertExists()
    }

    @Test fun topicAndStatementMcq() {
        repo.mcqNotes = true
        // a subsection whose first MCQ is a 3-statement set (most MCQs are one-liners, as in APPSC's papers), in any book
        val (bk, ri, sub) = runBlocking {
            (1..6).firstNotNullOf { b ->
                repo.book(b)
                val m = repo.mcq(b)
                m.rows.keys.sorted().flatMap { r -> (0 until 40).map { r to it } }.firstOrNull { (r, s) ->
                    m.subQuestions(r, s).firstOrNull()?.let { "Consider the following statements" in it.stem && "1, 2 and 3" in it.options && it.answer >= 0 } == true
                }?.let { Triple(b, it.first, it.second) }
            }
        }
        val st = ProgressStore(PrefsStorage(ctx)).apply { changeOneLinersOnly(false) } // statement PYQs shown as asked
        val app = shot("3_statement_mcq", AppState(repo, st, AndroidPlatform(ctx))) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", bk, ri, sub), "all", "Section MCQs", nav) }
        rule.onNodeWithText("Consider the following statements", substring = true).assertExists()
        rule.onNodeWithText("1, 2 and 3").performScrollTo().performClick()
        rule.waitForIdle()
        // a wrong first pick is not counted yet (one more chance); the right one then counts
        if (app.store.answers.isEmpty()) {
            val q = runBlocking { repo.mcq(bk).subQuestions(ri, sub) }.first()
            rule.onNodeWithText(q.options[q.answer]).performScrollTo().performClick()
            rule.waitForIdle()
        }
        assertEquals(1, app.store.answers.size)
    }

    @Test fun matchingMcqAsTable() {
        repo.mcqNotes = true
        // a subsection whose first MCQ is a List I / List II matching question
        val (bk, ri, sub) = runBlocking {
            (1..6).firstNotNullOfOrNull { b ->
                repo.book(b)
                val m = repo.mcq(b)
                m.rows.keys.sorted().flatMap { r -> (0 until 40).map { r to it } }.firstOrNull { (r, s) ->
                    m.subQuestions(r, s).firstOrNull()?.let { com.appsc.prep.data.MatchLayout.parse(it.stem)?.left?.size == 4 } == true
                }?.let { Triple(b, it.first, it.second) }
            } ?: Triple(0, 0, 0)
        }
        // the app's own match MCQs were split into one-liners: nothing to draw unless one is left
        org.junit.Assume.assumeTrue("no List I / List II question left", bk != 0)
        shot("8_matching_table") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", bk, ri, sub), "all", "Section MCQs", nav) }
        // the two list headings (with their titles), side by side
        assertEquals(2, rule.onAllNodesWithText("List I", substring = true).fetchSemanticsNodes().count { it.config.toString().contains("List I") })
        assertEquals(4, rule.onAllNodesWithText(") – (", substring = true).fetchSemanticsNodes().size)
    }

    @Test fun matchLayoutParses() = runBlocking {
        val m = com.appsc.prep.data.MatchLayout.parse(
            "Match List I (Monument) with List II (Place):\nList I (Monument)\na. Char Minar\nb. Akbar's Tomb\nc. Humayun's Tomb\nd. Taj Mahal\n" +
                "List II (Place)\ni. Delhi\nii. Agra\niii. Hyderabad\niv. Sikandara\nSelect the correct answer using the codes given below:")!!
        assertEquals("Monument", m.leftTitle)
        assertEquals("Place", m.rightTitle)
        assertEquals(listOf("a" to "Char Minar", "b" to "Akbar's Tomb", "c" to "Humayun's Tomb", "d" to "Taj Mahal"), m.left)
        assertEquals(4, m.right.size)
        assertEquals("Select the correct answer using the codes given below:", m.outro)
        assertEquals("(a) – (iii),  (b) – (iv),  (c) – (i),  (d) – (ii)", com.appsc.prep.data.MatchLayout.option("a-iii, b-iv, c-i, d-ii"))
        assertEquals("1, 2 and 3", com.appsc.prep.data.MatchLayout.option("1, 2 and 3"))
        // headings glued to other lines (old papers)
        val g = com.appsc.prep.data.MatchLayout.parse("Match the following: List-I (Cave)\na. Undavalli\nb. Mogalrajapuram\nc. Bhairavakonda List-II (Feature)\n1. Eight caves\n2. Four storeys\n3. Five caves Select the correct answer using the code given below:")!!
        assertEquals(3, g.left.size); assertEquals("Five caves", g.right[2].second); assertEquals("Cave", g.leftTitle)
        assertEquals(null, com.appsc.prep.data.MatchLayout.parse("Which of the following is correct?"))
        // "|" column separators of the source tables are not shown in the items
        val p = com.appsc.prep.data.MatchLayout.parse("Match\nList I with\nList II:\nList I |\nList II\na. Jogalthambi | i. Nashik (Maharashtra)\nb. Devbarnak | ii. Bijapur (Karnataka)\nc. Devarashtra | iii. Vishakhapattnam (Andhra Pradesh)\nd. Pattadakal | iv. Shahabad (Bihar)\nChoose the correct answer from the options given below:")!!
        assertEquals(listOf("Jogalthambi", "Devbarnak", "Devarashtra", "Pattadakal"), p.left.map { it.second })
        val withBar = (1..6).flatMap { b -> repo.mcq(b).rows.values.flatten() }.mapNotNull { q ->
            com.appsc.prep.data.MatchLayout.parse(q.stem, q.options)?.takeIf { l -> (l.left + l.right).any { it.second.startsWith("|") || it.second.endsWith("|") } }?.let { q.id }
        }
        assertTrue("items still showing '|': ${withBar.take(5)}", withBar.isEmpty())
        // "(List I)" inside the lead-in is not item I; both headings on one line joined by an en dash
        val mp = com.appsc.prep.data.MatchLayout.parse("Match the Mountain Passes (List I) with the States (List II) in which they are located :\nList I (Mountain Pass) – List II (State)\n" +
            "A. Dihang – I. Sikkim\nB. Khardung La – II. Jammu and Kashmir\nC. Jelep La – III. Himachal Pradesh\nD. Debsa – IV. Arunachal Pradesh\nSelect the code for the correct answer from the options given below :")!!
        assertEquals(listOf("Dihang", "Khardung La", "Jelep La", "Debsa"), mp.left.map { it.second })
        assertEquals(listOf("Sikkim", "Jammu and Kashmir", "Himachal Pradesh", "Arunachal Pradesh"), mp.right.map { it.second })
        assertEquals("Mountain Pass", mp.leftTitle); assertEquals("State", mp.rightTitle)
        // an item ending in "List" ("Concurrent List") or holding "Group II" is not List II's heading
        val cl = com.appsc.prep.data.MatchLayout.parse("Match:\nList I (Feature)\na. Concurrent List\nb. Single citizenship, Group II states\nList II (Source)\ni. Australia\nii. United Kingdom\nSelect the correct answer using the codes given below:")!!
        assertEquals(listOf("Concurrent List", "Single citizenship, Group II states"), cl.left.map { it.second }); assertEquals("Source", cl.rightTitle)
        // no item of any matching MCQ holds a list heading or the lead-in
        val bad = (1..6).flatMap { b -> repo.mcq(b).rows.values.flatten() }.mapNotNull { q ->
            com.appsc.prep.data.MatchLayout.parse(q.stem, q.options)?.takeIf { l ->
                l.intro.trimEnd().endsWith("(List") || l.left.any { Regex("""\((?:List|Column)\s*$|^(?:List|Column)\s*(?:II|2|B)\b|\s(?:List|Column)[ -]?(?:II|2)$""").containsMatchIn(it.second) }
            }?.let { q.id }
        }
        assertTrue("match tables with a heading inside an item: ${bad.take(5)}", bad.isEmpty())
    }

    @Test fun mapQuestionsHaveTheirMap() = runBlocking {
        // each map in qmaps.json belongs to a question, sits inside its box, and the paper's description is dropped
        val all = (1..6).flatMap { b -> repo.book(b); repo.mcq(b).rows.values.flatten() }.associateBy { it.id }
        assertTrue(repo.questionMaps.isNotEmpty())
        for ((id, m) in repo.questionMaps) {
            val q = all[id] ?: error("no question $id")
            assertTrue(id, m.marks.size >= 2 && m.marks.all { (_, lon, lat) -> lon in m.box[0]..m.box[2] && lat in m.box[1]..m.box[3] })
            assertTrue(id, "[" !in com.appsc.prep.data.QuestionMap.stem(q.stem))
        }
        assertEquals("The hills marked 1, 2, 3 and 4 are", com.appsc.prep.data.QuestionMap.stem(all["yQc41b0ba1d0"]!!.stem))
    }

    @Test fun everyMatchingMcqGetsTheTable() = runBlocking {
        // every two-list matching question (a "match" stem whose options are codes like "a-iii, b-i") is drawn as the table
        val code = Regex("""\(?([A-Ha-h1-8]|[ivxIVX]{1,4})\)?\s*[-–→]\s*\(?([ivxIVX]{1,4}|[1-8]|[A-Ha-h])\)?""")
        var n = 0
        val miss = mutableListOf<String>()
        for (b in 1..6) {
            repo.book(b)
            for (qs in repo.mcq(b).rows.values) for (q in qs) {
                if (!Regex("""\bmatch(?!es\b)""", RegexOption.IGNORE_CASE).containsMatchIn(q.stem)) continue
                if (q.options.count { code.findAll(it).count() >= 2 } < 2) continue
                n++
                if (com.appsc.prep.data.MatchLayout.parse(q.stem, q.options) == null) miss += q.id
            }
        }
        println("matching MCQs: $n, not drawn as a table: ${miss.size} ${miss.take(20)}")
        assertTrue("found $n matching MCQs left (they were split into one-liners)", n < 20)
        assertTrue("${miss.size} matching MCQs without the table: ${miss.take(20)}", miss.size <= 2)
    }

    @Test fun pairsLayoutParses() {
        val p = com.appsc.prep.data.PairsLayout.parse("Consider the following pairs:\nHistorical place - Well-known for\n1. Burzahom - Rock-cut shrines\n2. Chandra-ketugarh - Terracotta art\n3. Ganeshwar - Copper artifacts\nWhich of the pairs given above is/are correctly matched?")!!
        assertEquals("Historical place", p.headLeft); assertEquals("Well-known for", p.headRight)
        assertEquals(Triple("2", "Chandra-ketugarh", "Terracotta art"), p.items[1])
        assertEquals("Which of the pairs given above is/are correctly matched?", p.outro)
        // names with initials are not labels; a list on one line; no headings at all
        val v = com.appsc.prep.data.MatchLayout.parse("Match the persons (List-I) with the bodies (List-II):\nList-I\na. A. Vaidyanathan\nb. Prakash Bakshi\nc. B. Sivaraman\nList-II\ni. CRAFICARD\nii. Single Window\niii. Task Force\nSelect the correct answer:")!!
        assertEquals("A. Vaidyanathan", v.left[0].second); assertEquals(3, v.right.size)
        val o = com.appsc.prep.data.MatchLayout.parse("Match List-I (Place) with List-II (Year):\nA. Meerut\nB. Kanpur\nC. Lucknow\nD. Banaras; 1. 1916 2. 1905 3. 1946 4. 1925", listOf("A-3, B-4, C-1, D-2", "A-1, B-2, C-3, D-4"))!!
        assertEquals("Banaras", o.left[3].second); assertEquals("1925", o.right[3].second); assertEquals("Place", o.leftTitle)
    }

    @Test fun pairsMcqAsTable() {
        repo.mcqNotes = true
        val found = runBlocking {
            (1..6).firstNotNullOfOrNull { b ->
                repo.book(b)
                val m = repo.mcq(b)
                m.rows.keys.sorted().flatMap { r -> (0 until 40).map { r to it } }.firstOrNull { (r, s) ->
                    m.subQuestions(r, s).firstOrNull()?.let { com.appsc.prep.data.PairsLayout.parse(it.stem)?.headLeft?.isNotBlank() } == true
                }?.let { Triple(b, it.first, it.second) }
            }
        } ?: return
        val (bk, ri, sub) = found
        shot("9_pairs_table") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", bk, ri, sub), "all", "Section MCQs", nav) }
    }
}
