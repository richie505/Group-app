package com.appsc.prep.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.appsc.prep.ui.components.studyClock
import com.appsc.prep.ui.screens.BookScreen
import com.appsc.prep.ui.screens.BooksScreen
import com.appsc.prep.ui.screens.ExamSubjectScreen
import com.appsc.prep.ui.screens.DayScreen
import com.appsc.prep.ui.screens.McqsScreen
import com.appsc.prep.ui.screens.Nav
import com.appsc.prep.ui.screens.PlanScreen
import com.appsc.prep.ui.screens.ProgressScreen
import com.appsc.prep.ui.screens.QuizScreen
import com.appsc.prep.ui.screens.QuizSource
import com.appsc.prep.ui.screens.ReaderScreen
import com.appsc.prep.ui.screens.SavedScreen
import com.appsc.prep.ui.screens.SectionScreen
import com.appsc.prep.ui.screens.TodayScreen

/** Routes and screens shared by the Android app and the Windows app; each draws its own tab bar. */
data class Tab(val route: String, val label: String, val icon: ImageVector)

val tabs = listOf(
    Tab("today", "Today", Icons.Outlined.Home),
    Tab("books", "Notes", Icons.AutoMirrored.Outlined.MenuBook),
    Tab("progress", "Progress", Icons.Outlined.BarChart),
    Tab("saved", "Saved", Icons.Outlined.BookmarkBorder),
)

/** APPSC Complete's tabs: an MCQs tab with the daily target and due MCQs ([McqsScreen]) after Plan. */
val completeTabs = tabs.take(2) + Tab("mcqs", "MCQs", Icons.Outlined.Quiz) + tabs.drop(2)

/** Group 2: a Map tab after Notes when the app ships map.json ([com.appsc.prep.ui.screens.MapScreen]). */
val mapTab = Tab("map", "Map", Icons.Outlined.Map)

/** The tab bar of an app: APPSC Complete's tabs, with the Map tab when the app has a map. */
fun tabsOf(complete: Boolean, hasMap: Boolean): List<Tab> =
    if (!complete) tabs else if (hasMap) completeTabs.take(2) + mapTab + completeTabs.drop(2) else completeTabs

/** Whether the tab bar shows on this route (hidden while reading or practising). */
fun showTabs(route: String?): Boolean =
    route in completeTabs.map { it.route } || route == "map" || route?.startsWith("day/") == true || route?.startsWith("exam/") == true ||
        route?.startsWith("row/") == true || route?.startsWith("book/") == true || route == "syl" ||
        route?.startsWith("syl/") == true || route?.startsWith("leaf/") == true || route == "weak" || route == "tricks"

/** The tab a route belongs to. */
fun tabFor(route: String?): String = completeTabs.firstOrNull { it.route == route }?.route ?: when {
    route == "map" || route?.startsWith("quiz/map") == true -> "map"
    route?.startsWith("quiz/due") == true || route?.startsWith("quiz/session") == true -> "today"
    route?.startsWith("day/") == true || route?.startsWith("quiz/day") == true -> "plan"
    route?.startsWith("quiz/need") == true || route == "weak" -> "progress"
    else -> "books"
}

fun NavHostController.openTab(route: String) {
    // Today, or the tab already open: straight back to its own first screen (not to a section saved from before)
    val here = currentBackStackEntry?.destination?.route
    if (route == "today" || tabFor(here) == route) {
        if (route == "today") {
            if (!popBackStack("today", inclusive = false)) navigate("today") { launchSingleTop = true }
        } else if (here != route && !popBackStack(route, inclusive = false)) {
            navigate(route) { popUpTo("today"); launchSingleTop = true }
        }
        return
    }
    navigate(route) {
        popUpTo("today") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

class NavImpl(private val nav: NavHostController) : Nav {
    override fun quiz(kind: String, book: Int, index: Int, mode: String, sub: Int) =
        nav.navigate("quiz/$kind/$book/$index/$mode?s=$sub")
    override fun day(n: Int) = nav.navigate("day/$n")
    override fun exam(exam: Int, subject: Int) = nav.navigate("exam/$exam/$subject")
    override fun row(book: Int, row: Int) = nav.navigate("row/$book/$row")
    override fun dayRow(book: Int, row: Int, day: Int) = nav.navigate("row/$book/$row?d=$day")
    override fun read(book: Int, row: Int, sec: Int) = nav.navigate("read/$book/$row/$sec")
    override fun dayRead(book: Int, row: Int, sec: Int, day: Int) = nav.navigate("read/$book/$row/$sec?d=$day")
    override fun book(id: Int) = nav.navigate("book/$id")
    override fun syllabus() = nav.navigate("syl")
    override fun sylSubject(i: Int) = nav.navigate("syl/$i")
    override fun leaf(i: Int) = nav.navigate("leaf/$i")
    override fun weak() = nav.navigate("weak")
    override fun tricks() = nav.navigate("tricks")
    override fun back() {
        nav.popBackStack()
    }
}

@Composable
fun AppNavHost(nav: NavHostController, actions: Nav) {
    NavHost(
        nav, startDestination = "today",
        // pages slide in from the right and settle; going back slides them out the other way
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(260)) { it / 5 } },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) + androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(260)) { -it / 12 } },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(260)) { -it / 12 } },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) + androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(260)) { it / 5 } },
        modifier = Modifier.studyClock(
        route = { nav.currentBackStackEntry?.destination?.route },
        what = {
            nav.currentBackStackEntry?.let { e ->
                val a = e.arguments
                spentKey(e.destination.route, { a?.getInt(it) ?: 0 }, { a?.getString(it) })
            }
        },
    )) {
        composable("today") { TodayScreen(actions) }
        composable("plan") { PlanScreen(actions) }
        composable("mcqs") { McqsScreen(actions) }
        composable("books") { BooksScreen(actions) }
        composable("progress") { ProgressScreen(actions) }
        composable("saved") { SavedScreen(actions) }
        composable("map") { com.appsc.prep.ui.screens.MapScreen(actions) }
        composable(
            "quiz/{k}/{b}/{i}/{m}?s={s}",
            listOf(
                navArgument("k") { type = NavType.StringType },
                navArgument("b") { type = NavType.IntType },
                navArgument("i") { type = NavType.IntType },
                navArgument("m") { type = NavType.StringType },
                navArgument("s") { type = NavType.IntType; defaultValue = -1 },
            ),
        ) {
            val a = it.arguments!!
            val app = com.appsc.prep.ui.components.LocalApp.current
            val src = QuizSource(a.getString("k")!!, a.getInt("b"), a.getInt("i"), a.getInt("s"))
            val (baseKind, fSrc, fPat) = com.appsc.prep.data.McqPattern.splitKind(src.kind)
            val baseTitle = when (baseKind) {
                "day" -> "Day ${src.index} MCQs"
                "dayapp" -> "Day ${src.index}: app MCQs"
                "daypyq" -> "Day ${src.index}: PYQs"
                "sub" -> if (src.sub < 0) "Other MCQs" else "Subsection MCQs"
                "row" -> "Section MCQs"
                "subapp" -> "Subsection: app MCQs"
                "subpyq" -> "Subsection: PYQs"
                "rowapp" -> "Section: app MCQs"
                "rowpyq" -> "Section: PYQs"
                "need" -> "MCQs to practise"
                "canew" -> "New current affairs"
                "due" -> if (src.index == 0) "Due MCQs" else "Day ${src.index}: due MCQs"
                "session" -> "Session ${src.index}"
                "read" -> "From the notes you've read"
                "leaf", "leafpyq", "leafg2" -> app.repo.syllabus?.leaves?.getOrNull(src.index)?.let { l ->
                    "${l.code}" + when (baseKind) { "leafpyq" -> " · PYQs"; "leafg2" -> " · Group 2 PYQs"; else -> " · MCQs" }
                } ?: "Syllabus MCQs"
                "paper" -> app.repo.syllabus?.papers?.getOrNull(src.index)?.name ?: "Official paper"
                "map" -> app.repo.mapData?.layers?.getOrNull(src.index / 1000)?.let { l ->
                    (l.items.getOrNull(src.index % 1000)?.name ?: l.title) + " · MCQs"
                } ?: "Map MCQs"
                "maparea" -> app.repo.mapData?.let { d ->
                    val k = src.index / 10000; val i = src.index % 10000
                    (when (k) { 0 -> d.states; 1 -> d.districts; else -> d.countries }.getOrNull(i)?.name ?: "Map") + " · MCQs"
                } ?: "Map MCQs"
                else -> "MCQ Practice"
            }
            val title = baseTitle + when (fSrc) { "app" -> " · app MCQs"; "pyq" -> " · PYQs"; else -> "" } + (fPat?.let { " · ${it.label}" } ?: "")
            QuizScreen(src, a.getString("m")!!, title, actions)
        }
        composable(
            "exam/{e}/{s}",
            listOf(navArgument("e") { type = NavType.IntType }, navArgument("s") { type = NavType.IntType }),
        ) {
            ExamSubjectScreen(it.arguments!!.getInt("e"), it.arguments!!.getInt("s"), actions)
        }
        composable("syl") { com.appsc.prep.ui.screens.SyllabusScreen(actions) }
        composable("syl/{s}", listOf(navArgument("s") { type = NavType.IntType })) {
            com.appsc.prep.ui.screens.SylSubjectScreen(it.arguments!!.getInt("s"), actions)
        }
        composable("leaf/{i}", listOf(navArgument("i") { type = NavType.IntType })) {
            com.appsc.prep.ui.screens.LeafScreen(it.arguments!!.getInt("i"), actions)
        }
        composable("weak") { com.appsc.prep.ui.screens.WeakLeavesScreen(actions) }
        composable("tricks") { com.appsc.prep.ui.screens.TricksScreen(actions) }
        composable("day/{n}", listOf(navArgument("n") { type = NavType.IntType })) {
            DayScreen(it.arguments!!.getInt("n"), actions)
        }
        composable("book/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
            BookScreen(it.arguments!!.getInt("id"), actions)
        }
        composable(
            "row/{b}/{r}?d={d}",
            listOf(
                navArgument("b") { type = NavType.IntType },
                navArgument("r") { type = NavType.IntType },
                navArgument("d") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) {
            SectionScreen(it.arguments!!.getInt("b"), it.arguments!!.getInt("r"), actions, it.arguments!!.getInt("d"))
        }
        composable(
            "read/{b}/{r}/{s}?d={d}",
            listOf(
                navArgument("b") { type = NavType.IntType },
                navArgument("r") { type = NavType.IntType },
                navArgument("s") { type = NavType.IntType },
                navArgument("d") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) {
            ReaderScreen(it.arguments!!.getInt("b"), it.arguments!!.getInt("r"), it.arguments!!.getInt("s"), actions, it.arguments!!.getInt("d"))
        }
    }
}

/** The page or MCQ practice a screen is on, for the study-time record ([com.appsc.prep.data.Spent]). */
fun spentKey(route: String?, int: (String) -> Int, str: (String) -> String?): String? = when {
    route == null -> null
    route.startsWith("read/") -> "n:${int("b")}:${int("r")}:${int("s")}"
    route.startsWith("quiz/") -> "q:${str("k")}:${int("b")}:${int("i")}:${int("s")}"
    else -> null
}
