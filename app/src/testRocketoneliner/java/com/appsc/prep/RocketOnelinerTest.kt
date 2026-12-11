package com.appsc.prep

import androidx.test.core.app.ApplicationProvider
import com.appsc.prep.data.Repository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.appsc.prep.platform.PrefsStorage
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.platform.AndroidPlatform
import com.appsc.prep.ui.components.AppState
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.theme.PrepTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.robolectric.annotation.GraphicsMode

/**
 * APPSC Rocket One-liners: Group 1 and Group 2 topics, each with the one-liners made from its Rocket lecture notes
 * (tools/rocket_oneliner.py). Rerun the tool and update [MCQS] when the Rocket notes change.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RocketOnelinerTest {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val nav = object : com.appsc.prep.ui.screens.Nav {
        override fun quiz(kind: String, book: Int, index: Int, mode: String, sub: Int) {}
        override fun day(n: Int) {}
        override fun row(book: Int, row: Int) {}
        override fun read(book: Int, row: Int, sec: Int) {}
        override fun book(id: Int) {}
        override fun back() {}
    }

    private fun show(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { content() } } }
        rule.waitForIdle()
    }

    /** The Map tab, as in the Group 2 app, its places linked to Rocket's own MCQs and notes (atlas_build.py relink). */
    @Test fun mapReachesRocketMcqs() = runBlocking {
        val data = repo.mapData!!
        assertTrue(repo.hasMap && data.atlas != null)
        val ids = (1..6).flatMap { b -> repo.mcq(b).rows.values.flatten().map { it.id } }.toSet()
        val linked = data.layers.flatMap { l -> l.items.flatMap { it.pyqs } }.toSet() + data.atlas!!.areaMcqs.values.flatMap { it.values.flatten() }
        assertTrue("map MCQs not in the app: ${(linked - ids).take(5)}", (linked - ids).isEmpty())
        assertTrue("only ${linked.size} MCQs reachable", linked.size >= 20_000)
        assertTrue((data.atlas!!.areaMcqs['s']?.get("Kerala")?.size ?: 0) >= 100)
        show("r3_map") { com.appsc.prep.ui.screens.MapScreen(nav) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/rocketoneliner/r3_map.png")
    }

    /** Rocket content only: no Group 2 short notes; a topic opens in its Rocket notes. */
    @Test fun rocketNotesOnly() {
        assertTrue(repo.shortNotes.isEmpty())
        runBlocking { repo.book(3); repo.mcq(3) }
        show("r1_section") { com.appsc.prep.ui.screens.SectionScreen(3, 17, nav) }
        rule.mainClock.advanceTimeBy(1000)
        rule.onRoot().captureRoboImage("screenshots/rocketoneliner/r1_section.png")
    }

    @Test fun progressShowsMcqsLeft() {
        runBlocking { repo.mcqIds() }
        show("r2_progress") { com.appsc.prep.ui.screens.ProgressScreen(nav) }
        rule.onNodeWithText("MCQS: DONE AND LEFT", substring = true).assertExists()
        rule.onRoot().captureRoboImage("screenshots/rocketoneliner/r2_progress.png")
    }

    @Test fun reviewHasListenAndRevise() {
        runBlocking { repo.book(3); repo.mcq(3) }
        show("r3_review") { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 3, 17, 0), "review", "Section MCQs", nav) }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("LISTEN AND REVISE", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onRoot().captureRoboImage("screenshots/rocketoneliner/r3_review.png")
    }

    private val repo by lazy { Repository { ApplicationProvider.getApplicationContext<android.content.Context>().assets.open(it) } }

    companion object {
        const val MCQS = 86_353 // Group 2 topics only, Rocket content only: Rocket's own Current Affairs (tools/rocket_only_g2.py)
    }

    @Test fun edition() {
        assertEquals("APPSC Rocket One-liners", repo.appName)
        assertTrue(repo.oneliner && repo.complete && !repo.revision)
        assertEquals(listOf("Group 2"), repo.exams.map { it.title })
        // every syllabus line of both exams points at a topic of this app
        repo.exams.flatMap { it.subjects }.flatMap { it.groups }.flatMap { it.rows }
            .forEach { (b, r) -> assertTrue("$b:$r", repo.rowInfo(b, r) != null && repo.rowInfo(b, r)?.hidden == false) }
    }

    /** Like the Group 2 app: every one-liner under an official syllabus line, Current Affairs updates listed. */
    @Test fun syllabusAndCurrentAffairs() = runBlocking {
        val syl = repo.syllabus!!
        val codes = syl.leaves.map { it.code }.toSet()
        var n = 0
        for (b in 1..6) for (q in repo.mcq(b).rows.values.flatten()) {
            n++
            assertTrue("${q.id}: syllabus line '${q.leaf}'", q.leaf in codes)
        }
        assertEquals(MCQS, n)
        assertEquals(MCQS, syl.leaves.sumOf { it.q })
        // Rocket's own Current Affairs: no Group 2 app news, no daily download
        assertEquals(null, repo.caUpTo)
        assertTrue(repo.caUpdates().isEmpty())
        // Group 2 topics, and all of Rocket's Current Affairs topics
        assertEquals(706, repo.index.sumOf { b -> b.rows.count { !it.hidden } })
        assertEquals(116, repo.index[5].rows.count { !it.hidden })
    }

    /** The MCQ count; every MCQ one line with 4 different options and an answer, filed under a page of its topic. */
    @Test fun everyMcqHasFourDistinctOptions() = runBlocking {
        var total = 0
        val ids = HashSet<String>()
        for (b in 1..6) {
            val book = repo.mcq(b)
            val notes = repo.book(b)
            for ((row, qs) in book.rows) {
                assertEquals("book $b row $row count", repo.rowInfo(b, row)?.questionCount, qs.size)
                val subs = book.subs[row].orEmpty()
                assertEquals("book $b row $row pages", qs.size, subs.size)
                assertTrue("book $b row $row: pages in range", subs.all { it in 0 until notes.rows[row].secs.size })
                for (q in qs) {
                    total++
                    assertTrue("${q.id}: one id", ids.add(q.id))
                    assertTrue("${q.id}: one line", '\n' !in q.stem && q.stem.isNotBlank() && q.stem.length <= 160)
                    assertEquals("${q.id}: 4 options", 4, q.options.size)
                    assertEquals("${q.id}: 4 distinct options ${q.options}", 4, q.options.map { it.trim().lowercase() }.distinct().size)
                    assertTrue("${q.id}: no blank option", q.options.none { it.isBlank() || "**" in it })
                    assertTrue("${q.id}: answer", q.answer in 0..3)
                    assertTrue("${q.id}: explanation", q.explanation.isNotBlank())
                }
            }
        }
        assertEquals(MCQS, total)
    }

    /** planmcq.json is built from these MCQs and the plan (tools/rocket_oneliner.py runs tools/build_plan_mcq.py). */
    @Test fun planMcqFileIsCurrent() = runBlocking {
        val books = (1..6).associateWith { repo.mcq(it) }
        val fresh = com.appsc.prep.data.DueMcqs.planMcqs(repo.plan) { b, row -> books[b]!!.rows[row]?.map { it.id } ?: emptyList() }
        assertEquals(fresh.days.map { it.second }, repo.planMcqs.days.map { it.second })
        assertEquals(MCQS, repo.planIds.size)
    }
}
