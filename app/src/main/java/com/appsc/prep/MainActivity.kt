package com.appsc.prep

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.data.Repository
import com.appsc.prep.platform.AndroidPlatform
import com.appsc.prep.platform.PrefsStorage
import com.appsc.prep.platform.ReadAloud
import com.appsc.prep.ui.AppNavHost
import com.appsc.prep.ui.NavImpl
import com.appsc.prep.ui.openTab
import com.appsc.prep.ui.showTabs
import com.appsc.prep.ui.tabFor
import com.appsc.prep.ui.completeTabs
import com.appsc.prep.ui.tabs
import com.appsc.prep.ui.components.AppState
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.theme.C
import com.appsc.prep.ui.theme.PrepTheme

class MainActivity : ComponentActivity() {
    override fun onDestroy() {
        // closing the app ends read-aloud
        ReadAloud.onStart = null
        if (isFinishing) ReadAloud.shutdown()
        super.onDestroy()
    }

    /** The notes and MCQs read so far, kept while the app runs: the One-liners switch rebuilds the screens, not the data. */
    private companion object { var shared: Repository? = null }

    private var startedAt = 0L
    private var reloadPending = false

    /** A newer pack: rebuilt with it now if the app has just opened, else the next time it comes to the front. */
    private fun checkCa(fresh: Boolean) {
        com.appsc.prep.platform.CaUpdater.check(applicationContext, force = false) { r ->
            if (r != "new") return@check
            val justOpened = android.os.SystemClock.elapsedRealtime() - startedAt < 20_000
            shared = null // a new current affairs pack: everything is read again with it
            if (justOpened && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) recreate() else reloadPending = true
        }
    }

    override fun onResume() {
        super.onResume()
        if (reloadPending) {
            reloadPending = false
            recreate()
            return
        }
        // back in the app after a while: look again (the check itself waits 10 minutes between looks)
        if (android.os.SystemClock.elapsedRealtime() - startedAt > 20_000) { startedAt = android.os.SystemClock.elapsedRealtime(); checkCa(fresh = false) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        startedAt = android.os.SystemClock.elapsedRealtime()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.appsc.prep.platform.AndroidPlatform.setOrientation = { requestedOrientation = it }
        // light-only app: no automatic darkening by the phone's "dark mode for apps" (see themes.xml)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.decorView.isForceDarkAllowed = false
        // read-aloud shows a notification (with Pause/Stop) while it runs: ask once on Android 13+
        ReadAloud.init(this).onStart = {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val store = ProgressStore(PrefsStorage(applicationContext))
        val app = AppState(
            // "One-liners only" is applied as the notes and MCQs are read, so every count matches what practice shows
            (shared ?: Repository({ com.appsc.prep.platform.CaUpdater.read(applicationContext) },
                videoListText = { com.appsc.prep.platform.VideoUpdater.read(applicationContext) }) { applicationContext.assets.open(it) }
                .also { shared = it }).also { it.oneLinersOnly = store.oneLinersOnly },
            store,
            AndroidPlatform(applicationContext),
        )
        // current affairs top-up: a quiet check for newer news on every open (at most every 10 minutes); a new
        // round is loaded at once, so it shows without closing the app
        com.appsc.prep.platform.CaUpdater.onNew = { runOnUiThread { shared = null; recreate() } }
        // the One-liners switch: the same notes and MCQs, the screens rebuilt for the other way
        com.appsc.prep.platform.CaUpdater.onSwitch = { runOnUiThread { recreate() } }
        if (app.repo.caUpTo != null) checkCa(fresh = true)
        // the list of notes-page videos made since this app was built (shown from the next start)
        if (app.repo.videos.isNotEmpty()) com.appsc.prep.platform.VideoUpdater.check(applicationContext)
        app.repo.mcqNotes = app.store.mcqNotes // APPSC Complete: the MCQ notes, or the full notes
        lifecycleScope.launch {
            val mcq = app.store.mcqNotes
            // read off the main thread, set on it (the lists observe it)
            app.store.skip = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.repo.emptyPages(mcq) }
            // weak one-fact MCQs pass their "needs revision" on to the statement MCQ they became
            val merged = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.repo.merged }
            app.store.carryMerged(merged)
            // and a statement MCQ taken apart again passes its answers on to its one-fact MCQs
            app.store.carryUnmerged(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.repo.unmerged })
        }
        // the notes and the dictionary read in the background once the first screen is up: a Meaning lookup is then quick
        lifecycleScope.launch {
            kotlinx.coroutines.delay(800)
            app.repo.warmNotes()
        }
        setContent {
            // light or dark screens: the reader's choice, or the phone's setting
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val dark = when (app.store.darkMode) { "dark" -> true; "light" -> false; else -> systemDark }
            if (com.appsc.prep.ui.theme.C.dark != dark) com.appsc.prep.ui.theme.C.dark = dark
            androidx.compose.runtime.LaunchedEffect(dark) {
                window.decorView.setBackgroundColor(if (dark) 0xFF11151D.toInt() else 0xFFFFFFFF.toInt())
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            PrepTheme {
                CompositionLocalProvider(LocalApp provides app) { AppRoot() }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val nav = rememberNavController()
    val actions = remember(nav) { NavImpl(nav) }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    Column(
        Modifier
            .fillMaxSize()
            .background(C.Page)
            .systemBarsPadding(),
    ) {
        Box(Modifier.weight(1f)) { AppNavHost(nav, actions) }
        if (showTabs(route)) {
            HorizontalDivider(color = C.Line)
            NavigationBar(containerColor = C.Card, tonalElevation = 0.dp, modifier = Modifier.height(68.dp)) {
                val current = tabFor(route)
                val app = LocalApp.current
                // APPSC Complete: the MCQs tab shows what is left today (target + due)
                // APPSC Complete: what is left of today's standard target (never the whole backlog)
                val left = if (app.repo.complete) {
                    val t = androidx.compose.runtime.remember(java.time.LocalDate.now(), app.store.dailyGoal) {
                        com.appsc.prep.data.DailyTarget.of(app.store.activity, java.time.LocalDate.now(), app.store.dailyGoal)
                    }
                    (t.standard - app.store.dayLog().mcqs).coerceAtLeast(0)
                } else 0
                com.appsc.prep.ui.tabsOf(app.repo.complete, app.repo.hasMap).forEach { t ->
                    NavigationBarItem(
                        selected = current == t.route,
                        onClick = { nav.openTab(t.route) },
                        icon = {
                            if (t.route == "mcqs" && left > 0) {
                                BadgedBox(badge = { Badge { Text(if (left > 999) "999+" else "$left") } }) { Icon(t.icon, t.label) }
                            } else {
                                Icon(t.icon, t.label)
                            }
                        },
                        label = { Text(t.label, style = TextStyle(fontSize = 12.sp)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = C.Accent,
                            selectedTextColor = C.Accent,
                            indicatorColor = C.AccentSoft,
                            unselectedIconColor = C.Muted,
                            unselectedTextColor = C.Muted,
                        ),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
