package com.appsc.prep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.data.Repository
import com.appsc.prep.platform.AndroidPlatform
import com.appsc.prep.platform.PrefsStorage
import com.appsc.prep.ui.components.AppState
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.theme.PrepTheme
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

/**
 * Rocket Prep Group 2: Rocket Prep's notes and MCQs in the Group 2 app's structure, statement MCQs in the pre-2022
 * APPSC pattern, Group 2's Current Affairs (tools/rocketg2_build.py). Rerun the tool and update the counts when the
 * Rocket content changes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RocketG2Test {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val repo by lazy { Repository { ctx.assets.open(it) } }
    private val nav = object : com.appsc.prep.ui.screens.Nav {
        override fun quiz(kind: String, book: Int, index: Int, mode: String, sub: Int) {}
        override fun day(n: Int) {}
        override fun row(book: Int, row: Int) {}
        override fun read(book: Int, row: Int, sec: Int) {}
        override fun book(id: Int) {}
        override fun back() {}
    }

    companion object {
        val TOPICS = listOf(42, 41, 20, 59, 33, 129)
        val PAGES = listOf(182, 143, 72, 199, 82, 1468)
        const val ROCKET_MCQS = 18_360 // books 1-5: 15,350 one-liners + 3,010 Rocket Prep MCQs kept as they were
        const val CA_MCQS = 12_128 // book 6: Group 2's Current Affairs MCQs
        const val MCQS = ROCKET_MCQS + CA_MCQS
        val CLOSING = Regex("""^(Which of the \w+ given above is/are (correct|incorrect|correctly matched|incorrectly matched)\?|Select the correct answer using the code given below:)$""")

        /** Book 5 pages outside the Group 2 syllabus (general physics, chemistry, biology): left out of the app. */
        val DROPPED = listOf(
            "SI base units, dimensions and definitions", "Newton's laws and momentum", "Surface tension and capillarity",
            "Reflection and mirrors", "Allotropes of carbon", "Polymers and their monomers", "Blood groups and Rh factor",
            "Vitamins", "Kingdoms of life", "Endocrine glands and hormones",
        )

        /** "1 only", "1 and 3 only", "1, 2 and 3", "Both 1 and 2", "Neither 1 nor 2" -> the items, else null */
        fun codeSet(o: String, n: Int): Set<Int>? {
            val t = o.trim()
            if (t == "All of the above") return (1..n).toSet() // a few Group 2 Current Affairs MCQs keep these
            if (t == "None of the above") return emptySet()
            if (n == 2) return mapOf("1 only" to setOf(1), "2 only" to setOf(2), "Both 1 and 2" to setOf(1, 2), "Neither 1 nor 2" to emptySet<Int>())[t]
            val m = Regex("""^(\d+(?:, \d+)*)(?: and (\d+))?( only)?$""").find(t) ?: return null
            val xs = m.groupValues[1].split(", ").map { it.toInt() } + listOfNotNull(m.groupValues[2].toIntOrNull())
            if (xs != xs.sorted() || xs.distinct().size != xs.size || xs.any { it !in 1..n }) return null
            val all = xs.size == n
            if (all == (m.groupValues[3].isNotEmpty())) return null // "only" on every code but the one with all items
            if (xs.size > 1 && m.groupValues[2].isEmpty()) return null
            return xs.toSet()
        }
    }

    private fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { content() } } }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/rocketg2/$name.png")
    }

    @Test fun edition() = runBlocking {
        assertEquals("Rocket Prep Group 2", repo.appName)
        assertTrue(repo.complete && !repo.oneliner && !repo.revision)
        assertEquals(listOf("Group 2"), repo.exams.map { it.title })
        // Rocket content: no Group 2 short notes, no daily Current Affairs download
        assertTrue(repo.shortNotes.isEmpty())
        assertEquals(null, repo.caUpTo)
        assertTrue(repo.caUpdates().isEmpty())
        // the Group 2 app's books, and every syllabus group of the Notes tab opens a topic of this app
        assertEquals(listOf("History", "Constitution & Society", "Economy", "Geography", "Science & Tech", "Current Affairs"), repo.index.map { it.short })
        repo.exams.flatMap { it.subjects }.flatMap { it.groups }.flatMap { it.rows }
            .forEach { (b, r) -> assertTrue("$b:$r", repo.rowInfo(b, r)?.hidden == false) }
    }

    /** Books, topics, pages and MCQs; every MCQ on a page of its topic, with an official Group 2 leaf. */
    @Test fun countsAndLeaves() = runBlocking {
        assertEquals(TOPICS, repo.index.map { b -> b.rows.count { !it.hidden } })
        val codes = repo.syllabus!!.leaves.map { it.code }.toSet()
        assertEquals(328, codes.size)
        val ids = HashSet<String>()
        var total = 0
        for (b in 1..6) {
            val notes = repo.book(b)
            assertEquals("book $b pages", PAGES[b - 1], notes.rows.sumOf { it.secs.size })
            assertEquals("book $b pages (index)", PAGES[b - 1], repo.index[b - 1].rows.sumOf { it.subsectionCount })
            val m = repo.mcq(b)
            for ((row, qs) in m.rows) {
                assertEquals("book $b row $row count", repo.rowInfo(b, row)?.questionCount, qs.size)
                val subs = m.subs[row].orEmpty()
                assertEquals(qs.size, subs.size)
                assertTrue("book $b row $row: pages", subs.all { it in notes.rows[row].secs.indices })
                for (q in qs) {
                    total++
                    assertTrue("${q.id}: one id", ids.add(q.id))
                    assertTrue("${q.id}: leaf '${q.leaf}'", q.leaf in codes)
                    assertEquals(4, q.options.size)
                    assertTrue(q.answer in 0..3)
                }
            }
            if (b == 5) assertEquals(ROCKET_MCQS, total)
        }
        assertEquals(MCQS, total)
        assertEquals(MCQS, repo.syllabus!!.leaves.sumOf { it.q })
        // the pages left out are not in the app
        val titles = (1..6).flatMap { b -> repo.book(b).rows.flatMap { r -> r.secs.map { it.title } } }.toSet()
        DROPPED.forEach { assertTrue("dropped page '$it' is in the app", it !in titles) }
        // books 1-4: the pages outside the syllabus are kept, marked
        assertEquals(55, (1..4).sumOf { b -> repo.book(b).rows.sumOf { r -> r.secs.count { "Beyond syllabus" in it.badges } } })
    }

    /** Statement MCQs in the pre-2022 pattern: numbered statements, the closing line, code options. */
    @Test fun statementMcqsInPre2022Pattern() = runBlocking {
        var converted = 0
        for (b in 1..6) for (q in repo.mcq(b).rows.values.flatten()) {
            val past = q.id.startsWith("y") || q.id.startsWith("pq")
            if (!past) assertTrue("${q.id}: Statement A option ${q.options}", q.options.none { "Statement A" in it })
            if (past || "pattern:Statements" !in q.tags) continue
            converted++
            val lines = q.stem.lines()
            assertTrue("${q.id}: closing '${lines.last()}'", CLOSING.matches(lines.last()))
            val n = lines.count { Regex("""^\d+\. """).containsMatchIn(it) }
            assertTrue("${q.id}: statements", n >= 2)
            val sets = q.options.map { codeSet(it, n) }
            assertTrue("${q.id}: codes ${q.options}", sets.none { it == null })
            assertEquals("${q.id}: 4 different codes", 4, sets.distinct().size)
        }
        assertTrue("only $converted", converted >= 1_000) // statement MCQs kept where no one-liner passed
    }

    /** planmcq.json is built from these MCQs and the plan; the plan has Group 2's two stages and dates. */
    @Test fun plan() = runBlocking {
        val books = (1..6).associateWith { repo.mcq(it) }
        val fresh = com.appsc.prep.data.DueMcqs.planMcqs(repo.plan) { b, row -> books[b]!!.rows[row]?.map { it.id } ?: emptyList() }
        assertEquals(fresh.days.map { it.second }, repo.planMcqs.days.map { it.second })
        assertEquals(MCQS, repo.planIds.size)
        assertEquals(java.time.LocalDate.of(2026, 11, 16), repo.plan.days.first().date)
        assertEquals(java.time.LocalDate.of(2027, 5, 19), repo.plan.days.last().date)
        val study = repo.plan.days.filter { it.type == "study" }.flatMap { d -> d.rows.map { it.book to it.row } }
        assertEquals(study.size, study.distinct().size)
        assertEquals(TOPICS.sum(), study.size)
    }

    /** The Map tab, as in Group 2, its places linked to this app's MCQs. */
    @Test fun mapReachesTheseMcqs() = runBlocking {
        val data = repo.mapData!!
        val ids = (1..6).flatMap { b -> repo.mcq(b).rows.values.flatten().map { it.id } }.toSet()
        val linked = data.layers.flatMap { l -> l.items.flatMap { it.pyqs } }.toSet() + data.atlas!!.areaMcqs.values.flatMap { it.values.flatten() }
        assertTrue("map MCQs not in the app: ${(linked - ids).take(5)}", (linked - ids).isEmpty())
        assertTrue("only ${linked.size}", linked.size >= 5_000)
    }

    @Test fun shotToday() { shot("1_today") { com.appsc.prep.ui.screens.TodayScreen(nav) } }

    @Test fun shotNotes() {
        shot("2_notes") { com.appsc.prep.ui.screens.BooksScreen(nav) }
        rule.onAllNodes(hasText("GROUP 2")).fetchSemanticsNodes().isNotEmpty().let(::assertTrue)
    }

    @Test fun shotSubject() { shot("3_subject_history") { com.appsc.prep.ui.screens.ExamSubjectScreen(0, 0, nav) } }

    @Test fun shotBook() { shot("3b_book_geography") { com.appsc.prep.ui.screens.BookScreen(4, nav) } }

    @Test fun shotTopic() {
        runBlocking { repo.book(1); repo.mcq(1) }
        shot("4_topic") { com.appsc.prep.ui.screens.SectionScreen(1, 0, nav) }
    }

    @Test fun shotStatementMcq() {
        runBlocking { repo.book(1); repo.mcq(1) }
        shot("5_statement_mcq") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 1, 5, 1), "all", "Subsection MCQs", nav) }
    }

    @Test fun shotSyllabus() { shot("6_syllabus") { com.appsc.prep.ui.screens.SyllabusScreen(nav) } }

    @Test fun shotMcqsTab() { shot("7_mcqs_tab") { com.appsc.prep.ui.screens.McqsScreen(nav) } }
}
