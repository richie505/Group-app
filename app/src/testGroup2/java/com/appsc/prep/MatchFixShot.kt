package com.appsc.prep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h1400dp-xxhdpi")
class MatchFixShot {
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

    @Test fun mapQuestion() {
        val app = AppState(Repository { ctx.assets.open(it) }, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        val (s, i) = runBlocking {
            app.repo.book(4)
            (0 until 60).firstNotNullOf { s -> app.repo.mcq(4).subQuestions(29, s).indexOfFirst { it.id == "yQc41b0ba1d0" }.takeIf { it >= 0 }?.let { s to it } }
        }
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 4, 29, s), "all", "Section MCQs", nav) } } }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        repeat(i) { rule.onNode(hasText("Skip")).performClick(); rule.waitForIdle(); rule.mainClock.advanceTimeBy(800); rule.waitForIdle() }
        rule.onRoot().captureRoboImage("screenshots/pilot/10_map_question.png")
    }

    @Test fun mountainPasses() {
        val app = AppState(Repository { ctx.assets.open(it) }, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        val (s, i) = runBlocking {
            app.repo.book(4)
            (0 until 60).firstNotNullOf { s -> app.repo.mcq(4).subQuestions(28, s).indexOfFirst { it.id == "cp25c2ffc48cc1~1" }.takeIf { it >= 0 }?.let { s to it } }
        }
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { com.appsc.prep.ui.screens.QuizScreen(com.appsc.prep.ui.screens.QuizSource("sub", 4, 28, s), "all", "PYQs", nav) } } }
        rule.waitForIdle(); rule.mainClock.advanceTimeBy(1000); rule.waitForIdle()
        repeat(i) { rule.onNode(hasText("Skip")).performClick(); rule.waitForIdle(); rule.mainClock.advanceTimeBy(800); rule.waitForIdle() }
        rule.onRoot().captureRoboImage("screenshots/pilot/9_match_mountain_passes.png")
    }
}
