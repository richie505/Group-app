package com.appsc.prep

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.data.Repository
import com.appsc.prep.platform.AndroidPlatform
import com.appsc.prep.platform.PrefsStorage
import com.appsc.prep.platform.VisualFiles
import com.appsc.prep.ui.components.AppState
import com.appsc.prep.ui.components.Fit
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.components.PageColour
import com.appsc.prep.ui.components.VisualSettings
import com.appsc.prep.ui.components.VisualViewer
import com.appsc.prep.ui.screens.Nav
import com.appsc.prep.ui.theme.PrepTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipFile

/**
 * Visual notes (Prelims Geography prototype): the notes page's card and the viewer. The page images are not in the
 * repo: point VISUAL_ZIPS at the folder tools/build_visual_index.py wrote the topic zips to, else the shots are skipped.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class VisualNotesShots {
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
    private val topic get() = repo.visual[4 to 0]!! // The Universe and the Solar System: 16 pages

    /** Unpacks the topic's zip where the app keeps downloaded pages. */
    private fun install() {
        val zips = System.getenv("VISUAL_ZIPS")
        assumeTrue("VISUAL_ZIPS not set", zips != null && File(zips, "4-0.zip").exists())
        val dir = File(ctx.filesDir, "visual/geo/4-0").apply { mkdirs() }
        ZipFile(File(zips, "4-0.zip")).use { z -> z.entries().asSequence().forEach { e -> File(dir, e.name).outputStream().use { z.getInputStream(e).copyTo(it) } } }
    }

    private fun shot(name: String, settle: Long = 1500, content: @Composable () -> Unit) {
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { content() } } }
        settle(settle)
        if (!name.endsWith("_placeholder")) rule.onRoot().captureRoboImage("screenshots/visual/$name.png")
    }

    private fun settle(ms: Long = 1500) {
        // the pages decode off the main thread
        repeat(6) {
            rule.waitForIdle()
            Thread.sleep(ms / 6)
            rule.mainClock.advanceTimeBy(400)
        }
        rule.waitForIdle()
    }

    private fun viewer(name: String, settings: VisualSettings = VisualSettings(), start: Int = 0) {
        install()
        val row = kotlinx.coroutines.runBlocking { repo.book(4) }.rows[0]
        shot(name) {
            VisualViewer(topic, "The Universe and the Solar System", row.secs.map { it.title }, start, VisualFiles(ctx), onClose = {}, initial = settings)
        }
    }

    @Test fun indexMatchesTheNotes() = kotlinx.coroutines.runBlocking {
        val all = repo.visual.values.filter { it.pack == "geo" }
        assertEquals(1025, all.sumOf { it.pages.size })
        for (t in all) {
            val row = repo.book(t.book).rows[t.row]
            assertTrue(row.title, row.codes.isNotEmpty())
            t.pages.forEach { assertTrue("${t.key} ${it.sec}", it.sec in row.secs.indices && it.part < it.parts) }
        }
    }

    @Test fun cardBeforeDownload() {
        File(ctx.filesDir, "visual").deleteRecursively()
        shot("01_notes_page_download_card") { com.appsc.prep.ui.screens.ReaderScreen(4, 0, 0, nav) }
    }

    @Test fun cardDownloaded() {
        install()
        shot("02_notes_page_open_card") { com.appsc.prep.ui.screens.ReaderScreen(4, 0, 0, nav) }
    }

    @Test fun fitPage() = viewer("03_viewer_fit_page")

    @Test fun zoomed() {
        viewer("04_viewer_pinch_zoom_placeholder")
        rule.onRoot().performTouchInput { doubleClick(Offset(width * 0.3f, height * 0.35f)) }
        settle(600)
        rule.onRoot().captureRoboImage("screenshots/visual/04_viewer_zoomed_2_5x.png")
    }

    @Test fun rotated() = viewer("05_viewer_rotated_90", VisualSettings(rotation = 90, fit = Fit.Width))

    @Test fun night() = viewer("07_viewer_night_mode", VisualSettings(colour = PageColour.Night), start = 3)

    @Test fun sepia() = viewer("08_viewer_sepia", VisualSettings(colour = PageColour.Sepia), start = 5)

    @Test fun displayPanel() {
        viewer("09_viewer_display_settings_placeholder", start = 1)
        rule.onNodeWithContentDescription("Display").performClick()
        settle(600)
        rule.onRoot().captureRoboImage("screenshots/visual/09_viewer_display_settings.png")
    }

    @Test fun pagesPanel() {
        viewer("10_viewer_pages_panel_placeholder", start = 6)
        rule.onNodeWithContentDescription("Pages").performClick()
        settle(2500)
        rule.onRoot().captureRoboImage("screenshots/visual/10_viewer_pages_panel.png")
    }

    @Test fun continuous() = viewer("11_viewer_continuous_scroll", VisualSettings(continuous = true, fit = Fit.Width), start = 2)

    @Test fun fullScreen() {
        viewer("12_viewer_full_screen_placeholder", start = 2)
        rule.onRoot().performTouchInput { click(Offset(width * 0.5f, height * 0.5f)) }
        settle(1200)
        rule.onRoot().captureRoboImage("screenshots/visual/12_viewer_full_screen.png")
    }

    @Test @Config(qualifiers = "w860dp-h400dp-xxhdpi")
    fun landscapeFitWidth() = viewer("06_viewer_landscape_fit_width", VisualSettings(fit = Fit.Width), start = 1)

    @Test @Config(qualifiers = "w860dp-h400dp-xxhdpi")
    fun landscapeFitPage() = viewer("06b_viewer_landscape_fit_page", VisualSettings(fit = Fit.Page), start = 1)
}
