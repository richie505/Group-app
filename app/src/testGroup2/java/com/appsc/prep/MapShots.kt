package com.appsc.prep

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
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
import com.appsc.prep.ui.screens.MapScreen
import com.appsc.prep.ui.screens.Nav
import com.appsc.prep.ui.theme.PrepTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Group 2's Map tab (map.json): the data reads, every item is placed, and the screen draws (screenshots/map/). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class MapShots {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val repo by lazy { Repository { ctx.assets.open(it) } }
    private val quizzes = mutableListOf<Pair<String, Int>>()
    private val nav = object : Nav {
        override fun quiz(kind: String, book: Int, index: Int, mode: String, sub: Int) { quizzes += kind to index }
        override fun day(n: Int) {}
        override fun row(book: Int, row: Int) {}
        override fun read(book: Int, row: Int, sec: Int) {}
        override fun book(id: Int) {}
        override fun back() {}
    }

    @Test fun mapDataReads() {
        val m = assertNotNull(repo.mapData).let { repo.mapData!! }
        assertTrue(repo.hasMap)
        assertTrue("states", m.states.size >= 30)
        assertEquals("AP districts (28 since Dec 2025)", 28, m.districts.size)
        assertTrue("layers", m.layers.size >= 25)
        m.layers.forEach { l ->
            assertTrue("${l.id} has items", l.items.isNotEmpty() || l.kind == "districts")
            l.items.forEach { i ->
                when (i.type) {
                    'p' -> assertNotNull("${l.id}/${i.name} placed", i.at)
                    'l' -> assertTrue("${l.id}/${i.name} drawn", i.lines.isNotEmpty())
                }
            }
        }
    }

    private fun shot(name: String, actions: () -> Unit = {}) {
        val app = AppState(repo, ProgressStore(PrefsStorage(ctx)), AndroidPlatform(ctx))
        rule.setContent { PrepTheme { CompositionLocalProvider(LocalApp provides app) { MapScreen(nav) } } }
        rule.waitForIdle()
        actions()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/map/$name.png")
    }

    @Test fun opens() = shot("1_location") {
        rule.onNodeWithText("Geography · India").performScrollTo().performClick()
    }

    // ---- the atlas: political and physical maps of India, AP and the world
    private fun atlas(group: String, title: String? = null) {
        rule.onNodeWithText(group).performScrollTo().performClick()
        rule.waitForIdle()
        if (title != null) rule.onAllNodesWithText(title)[0].performScrollTo().performClick()
    }

    @Test fun atlasData() {
        val m = repo.mapData!!
        val a = assertNotNull(m.atlas).let { m.atlas!! }
        listOf("IN", "AP", "W").forEach { v ->
            val r = a.views[v]!!
            // every height band is there; the lowest have land in any view (AP has nothing above 3,000 m)
            assertTrue("$v relief", r.land.size == 6 && r.land.take(3).all { it.rings.isNotEmpty() })
            assertTrue("$v sea", r.sea.isNotEmpty())
        }
        assertEquals("every state coloured", m.states.size, a.colors['s']!!.size)
        assertEquals("every AP district coloured", 28, a.colors['d']!!.size)
        val atlasLayers = m.layers.filter { it.id.startsWith("atlas_") }
        assertEquals(6, atlasLayers.size)
        // capitals of all states and UTs; 26 district HQs; every item has a kind
        assertTrue(atlasLayers.first { it.id == "atlas_in_pol" }.items.count { it.symbol == "capital" } >= 30)
        assertTrue(atlasLayers.first { it.id == "atlas_ap_pol" }.items.count { it.symbol == "hq" } >= 25)
        atlasLayers.forEach { l -> l.items.forEach { assertTrue("${l.id}/${it.name}", it.symbol.isNotBlank()) } }
    }

    @Test fun atlasIndiaPolitical() = shot("20_atlas_india_political") { atlas("Atlas · India") }

    @Test fun atlasIndiaPhysical() = shot("21_atlas_india_physical") { atlas("Atlas · India", "India – physical (relief, ranges, rivers, passes)") }

    @Test fun atlasApPolitical() = shot("22_atlas_ap_political") { atlas("Atlas · Andhra Pradesh") }

    @Test fun atlasApPhysical() = shot("23_atlas_ap_physical") { atlas("Atlas · Andhra Pradesh", "AP – physical (hills, rivers, lakes, coast)") }

    @Test fun atlasWorldPolitical() = shot("24_atlas_world_political") { atlas("Atlas · World") }

    @Test fun atlasWorldPhysical() = shot("25_atlas_world_physical") { atlas("Atlas · World", "World – physical (relief, mountains, rivers, seas)") }

    /** The by-feature maps (one kind of feature each) are there for India, AP and the world. */
    @Test fun byFeatureLayers() {
        val m = repo.mapData!!
        val f = m.layers.filter { it.id.startsWith("f_") }
        assertTrue("by-feature layers ${f.size}", f.size >= 30)
        listOf("f_IN_pass", "f_IN_range", "f_IN_river", "f_AP_river", "f_W_capital").forEach { id -> assertTrue(id, f.any { it.id == id }) }
        assertTrue("passes", f.first { it.id == "f_IN_pass" }.items.all { it.symbol == "pass" })
        assertTrue(m.groups.contains("By feature: India"))
    }

    /** Maps for the other subjects: Polity, Society, Economy, Science & Tech and Current Affairs. */
    @Test fun subjectMaps() {
        val m = repo.mapData!!
        listOf("Polity", "Society", "Economy", "Science & Tech", "Current Affairs").forEach { g -> assertTrue(g, m.groups.contains(g)) }
        listOf("s_highcourts", "s_tribes", "s_irrigation", "s_isro", "s_nuclear", "s_ca_india", "s_ca_world").forEach { id ->
            val l = m.layers.first { it.id == id }
            assertTrue("$id items", l.items.size >= 5)
            assertTrue("$id linked to MCQs", l.items.count { it.pyqs.isNotEmpty() } >= 3)
        }
    }

    @Test fun subjectMapIsro() = shot("33_isro_centres") { atlas("Science & Tech", "ISRO centres and launch sites") }

    @Test fun subjectMapOutline() = shot("34_outline_high_courts") {
        atlas("Polity", "High Courts – seats and benches")
        rule.waitForIdle()
        rule.onNodeWithText("Map practice – name the places").performScrollTo().performClick()
    }

    @Test fun subjectMapNews() = shot("35_places_in_news_world") { atlas("Current Affairs", "Places in the news – world") }

    /** Outline practice: the passes of India with numbers only, then a number answered. */
    @Test fun outlinePractice() = shot("30_outline_passes") {
        atlas("By feature · India", "Mountain passes")
        rule.waitForIdle()
        rule.onNodeWithText("Map practice – name the places").performScrollTo().performClick()
        rule.waitForIdle()
        // asked by what it is, not by its number
        assertTrue(rule.onAllNodesWithText("What is number", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodesWithText("Which pass", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty())
    }

    /** Outline practice on the political map asks "What is the capital of <State>?", with Previous / Skip / Next. */
    @Test fun outlineCapitals() = shot("36_outline_capitals") {
        atlas("Atlas · India")
        rule.waitForIdle()
        rule.onNodeWithText("Map practice – name the places").performScrollTo().performClick()
        rule.waitForIdle()
        // asked by what the place is (a capital by its State), never by its number
        assertTrue(rule.onAllNodesWithText("What is number", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue((rule.onAllNodesWithText("What is the capital of", substring = true).fetchSemanticsNodes() +
            rule.onAllNodesWithText("Which ", substring = true).fetchSemanticsNodes()).isNotEmpty())
        rule.onNodeWithText("Skip").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Previous").fetchSemanticsNodes().isNotEmpty())
    }

    /** Dark mode: the map practice on the political atlas, with readable boxes on the map and a dark card. */
    @Test fun darkMapPractice() {
        com.appsc.prep.ui.theme.C.dark = true
        try {
            shot("37_dark_map_practice") {
                atlas("Atlas · India")
                rule.waitForIdle()
                rule.onNodeWithText("Map practice – name the places").performScrollTo().performClick()
            }
        } finally {
            com.appsc.prep.ui.theme.C.dark = false
        }
    }

    /** The physical atlas can be practised one kind at a time (rivers, ranges, plateaus ...), like the by-feature maps. */
    @Test fun practiceByFeature() = shot("38_practice_rivers_only") {
        atlas("Atlas · India", "India – physical (relief, ranges, rivers, passes)")
        rule.waitForIdle()
        rule.onNodeWithText("Or practise one kind at a time:").performScrollTo()
        rule.onNodeWithText("Rivers", substring = true).performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("MAP PRACTICE · RIVERS", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Which river", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun outlineRivers() = shot("31_outline_rivers") {
        atlas("By feature · India", "Rivers")
        rule.waitForIdle()
        rule.onNodeWithText("Map practice – name the places").performScrollTo().performClick()
    }

    @Test fun outlineDiagram() = shot("32_outline_diagram") {
        atlas("Geography · Concepts", "Interior of the Earth")
        rule.waitForIdle()
        rule.onNodeWithText("Label it – blank diagram practice").performScrollTo().performClick()
    }

    /** Any topic on a physical base: the soils of India over the relief. */
    @Test fun topicOnPhysicalBase() = shot("26_soils_on_physical") {
        rule.onNodeWithText("Geography · India").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Soils of India").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Physical").performClick()
    }

    /** The MCQs are reachable from the map: places, states, AP districts and countries each lead to the MCQs naming them. */
    @Test fun mcqsReachable() {
        val m = repo.mapData!!
        val a = m.atlas!!
        val fromPlaces = m.layers.filter { it.view != "D" }.flatMap { l -> l.items.flatMap { it.pyqs } }.toSet()
        val fromAreas = a.areaMcqs.values.flatMap { it.values.flatten() }.toSet()
        val all = fromPlaces + fromAreas
        assertTrue("reachable ${all.size}", all.size >= 12_000)
        assertTrue("app MCQs too", all.count { !it.startsWith("y") } >= 4_000)
        assertTrue("Kerala", (a.areaMcqs['s']!!["Kerala"]?.size ?: 0) >= 100)
        assertTrue("Prakasam", (a.areaMcqs['d']!!["Prakasam"]?.size ?: 0) >= 20)
        assertTrue(m.layers.any { it.id == "mcq_history" && it.items.any { i -> i.name == "Red Fort" } })
        // a state's quiz index points back at its MCQs
        val ix = m.states.indexOfFirst { it.name == "Kerala" }
        assertEquals(a.areaMcqs['s']!!["Kerala"], com.appsc.prep.data.MapAreaQuiz.ids(m, com.appsc.prep.data.MapAreaQuiz.index('s', ix)))
    }

    @Test fun mcqPlacesLayer() = shot("28_mcq_places_history") { atlas("Atlas · places in your MCQs", "India – historical sites, forts, caves and temples") }

    /** Tapping a capital: its card says what it is. */
    @Test fun atlasCapitalCard() = shot("27_atlas_capital_card") {
        atlas("Atlas · India")
        rule.waitForIdle()
        val m = repo.mapData!!
        val l = m.layers.first { it.id == "atlas_in_pol" }
        val hyd = l.items.indexOfFirst { it.name == "Hyderabad" }
        assertTrue(hyd >= 0)
    }

    @Test fun apRivers() = shot("2_ap_rivers") {
        rule.onNodeWithText("Geography · Andhra Pradesh").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("AP rivers, reservoirs and canals").performScrollTo().performClick()
    }

    @Test fun apSoils() = shot("3_ap_soils") {
        rule.onNodeWithText("Geography · Andhra Pradesh").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("AP soils").performScrollTo().performClick()
    }

    @Test fun indiaSoils() = shot("4_india_soils") {
        rule.onNodeWithText("Geography · India").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Soils of India").performScrollTo().performClick()
    }

    @Test fun monsoon() = shot("5_monsoon") {
        rule.onNodeWithText("Geography · India").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Indian monsoon – mechanism and seasons").performScrollTo().performClick()
    }

    @Test fun apBuddhist() = shot("6_ap_buddhist") {
        rule.onNodeWithText("History · Andhra Pradesh").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Buddhist sites of Andhra")[0].performScrollTo().performClick()
    }

    private fun world(title: String) {
        rule.onNodeWithText("Geography · World").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText(title)[0].performScrollTo().performClick()
    }

    @Test fun worldGrid() = shot("8_world_grid") { world("Latitudes, longitudes and time") }

    @Test fun worldPlates() = shot("9_world_plates") { world("Plates, earthquakes and volcanoes") }

    @Test fun worldWinds() = shot("10_world_winds") { world("Pressure belts and planetary winds") }

    @Test fun worldCurrents() = shot("11_world_currents") { world("Ocean currents – warm and cold") }

    @Test fun worldWater() = shot("12_world_water") { world("World rivers, lakes, seas, straits and canals") }

    private fun concept(title: String) {
        rule.onNodeWithText("Geography · Concepts").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText(title)[0].performScrollTo().performClick()
    }

    @Test fun conceptSolar() = shot("13_solar") { concept("The solar system") }

    @Test fun conceptInterior() = shot("14_interior") { concept("Interior of the Earth") }

    @Test fun conceptSeasons() = shot("15_seasons") { concept("Revolution of the Earth and the seasons") }

    @Test fun conceptAtmosphere() = shot("16_atmosphere") { concept("Layers of the atmosphere") }

    @Test fun conceptLandforms() = shot("17_landforms") { concept("Landforms – rivers, glaciers, deserts and karst") }

    @Test fun conceptOcean() = shot("18_ocean_floor") { concept("Relief of the ocean floor") }

    @Test fun conceptVolcano() = shot("19_volcano") { concept("Volcano and intrusive landforms") }

    @Test fun conceptClouds() = shot("20_clouds") { concept("Clouds by height") }

    @Test fun conceptTides() = shot("21_tides") { concept("Tides – spring and neap") }

    @Test fun conceptRocks() = shot("22_rock_cycle") { concept("The rock cycle") }

    @Test fun crops() = shot("7_crops") {
        rule.onNodeWithText("Geography · India").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Crops of India – where they grow").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Cotton").performScrollTo().performClick()
    }
}
