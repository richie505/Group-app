package com.appsc.prep

import androidx.compose.foundation.background
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.data.Repository
import com.appsc.prep.platform.AndroidPlatform
import com.appsc.prep.platform.PrefsStorage
import com.appsc.prep.ui.components.AppState
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.theme.PrepTheme
import com.appsc.prep.ui.screens.Nav
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** APPSC Complete (src/complete/assets) with today's app: both exams, every MCQ and PYQ, the main screens open. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class AppscTest {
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

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(com.appsc.prep.ui.theme.C.Page)) { content() } } } }
        rule.waitForIdle()
    }

    @Test fun bothExamsEveryMcq() = runBlocking {
        assertEquals("APPSC Complete", repo.appName)
        assertEquals(listOf("Group 1", "Group 2"), repo.exams.map { it.title })
        var n = 0
        for (b in 1..6) {
            val m = repo.mcq(b)
            m.rows.forEach { (ri, qs) -> assertEquals("$b:$ri", repo.index[b - 1].rows[ri].questionCount, qs.size); n += qs.size }
            assertTrue(repo.book(b).rows.isNotEmpty())
        }
        assertEquals(162695, n) // APPSC's 84,178, Group 2's one-liners (14,106) and PYQs / current affairs it lacked, APPSC's own one-liners
        assertTrue(repo.plan.days.isNotEmpty())
        assertEquals(n, repo.planIds.size)
    }

    /** What APPSC takes from Group 2 (tools/appsc_from_g2.py): one-liners and the switch, updated MCQs, the map. */
    @Test fun followsGroup2() = runBlocking {
        val on = Repository({ null }, true) { ctx.assets.open(it) }
        assertTrue(on.longPyqs.size > 8000 && on.madeOneLiners.size > 14000)
        for (b in 1..6) on.mcq(b).rows.forEach { (ri, qs) ->
            assertEquals("$b:$ri", on.index[b - 1].rows[ri].questionCount, qs.size)
            assertTrue(qs.none { it.id in on.longPyqs })
        }
        assertEquals(on.planIds.size, 162695 - on.longPyqs.size)
        val map = repo.mapData!!
        assertTrue(map.layers.size > 100)
        val ids = (1..6).flatMap { b -> repo.mcq(b).rows.values.flatten().map { it.id } }.toHashSet()
        assertTrue(map.layers.all { l -> l.items.all { i -> i.pyqs.all { it in ids } } })
        assertTrue(map.layers.all { l -> l.items.all { i -> i.page == null || repo.index[i.page!!.first - 1].rows.size > i.page!!.second } })
    }

    @Test fun mainScreensOpen() {
        show { com.appsc.prep.ui.screens.BooksScreen(nav) }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("History", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun mcqsTabAndQuizOpen() {
        show { com.appsc.prep.ui.screens.McqsScreen(nav) }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("MCQs", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun sectionQuizOpens() {
        show { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("row", 1, 0), "all", "Section MCQs", nav) }
        rule.waitUntil(30_000) { rule.onAllNodes(hasText("Question 1 of", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }
}
