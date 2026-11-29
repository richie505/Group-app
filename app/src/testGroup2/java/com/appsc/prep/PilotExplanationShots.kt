package com.appsc.prep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.data.Repository
import com.appsc.prep.platform.AndroidPlatform
import com.appsc.prep.platform.PrefsStorage
import com.appsc.prep.ui.components.AppState
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.screens.Nav
import com.appsc.prep.ui.theme.PrepTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pilot of the long structured PYQ explanations (data/pyqx/pilot/pilot.json): the "Stuck?" view, then the answer. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h2400dp-xxhdpi")
class PilotExplanationShots {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val nav = object : Nav {
        override fun quiz(kind: String, book: Int, index: Int, mode: String, sub: Int) {}
        override fun day(n: Int) {}
        override fun row(book: Int, row: Int) {}
        override fun read(book: Int, row: Int, sec: Int) {}
        override fun book(id: Int) {}
        override fun back() {}
    }

    private fun pilot(name: String, b: Int, r: Int, s: Int, id: String) {
        val app = AppState(Repository { ctx.assets.open(it) }, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        app.repo.mcqNotes = true
        // the subsection quiz opens on its first question: that is the one answered (id names the question it was chosen for)
        val q = runBlocking { app.repo.book(b); app.repo.mcq(b).subQuestions(r, s).let { qs -> qs.firstOrNull { it.id == id }?.takeIf { qs.first() == it } ?: qs.first() } }
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", b, r, s), "all", "PYQs", nav) } } }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        rule.onNode(hasText("Stuck? Show the answer and the trick")).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/pilot/${name}_1_stuck.png")
        rule.onNode(hasText(com.appsc.prep.data.MatchLayout.option(q.options[q.answer]), substring = true) and hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(500); rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/pilot/${name}_2_answer.png")
    }

    @Test fun statements() = pilot("1_statements_ndc", 3, 43, 5, "y8825d17315f")
    @Test fun matching() = pilot("2_matching_devarashtra", 1, 10, 1, "y9b28bfc044d")
    @Test fun chronology() = pilot("3_chronology_franchise", 2, 140, 0, "y1b03f324d09")
    @Test fun currentAffairs() = pilot("4_current_quad", 6, 6, 57, "ydbe1f0775ad")
    @Test fun assertionReason() = pilot("5_ar_diamond", 5, 18, 1, "y90dbcb1b455")
}
