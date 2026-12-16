package com.appsc.prep.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.composed
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.ProgressStore
import com.appsc.prep.data.Repository
import com.appsc.prep.ui.theme.C

/** What differs between the Android and Windows apps. */
/** A preloadable web page ([Platform.rememberWebHolder]). */
interface WebHolder {
    /** Starts loading [url] unless it is already there (or loading). */
    fun load(url: String)

    @Composable
    fun Show(modifier: Modifier)

    /** The HTTP error the site answered the page with (403: Google refused it), or null. */
    val refusedCode: Int? get() = null

    /** Loads the page again. */
    fun retry() {}

    /** Goes back a page; false when there is none (then Back closes what shows the page). */
    fun goBack(): Boolean = false

    /** What is selected on the page (or was last) and its paragraphs ([WebText]). */
    fun pageText(done: (WebText) -> Unit) = done(WebText("", emptyList()))
}

interface Platform {
    /** True on Windows: wider layout and keyboard shortcuts. */
    val desktop: Boolean
    fun share(title: String, text: String)

    /**
     * A web page kept alive while the screen shows (not rebuilt on each open) that can start loading before it is
     * shown: the MCQ search sheet preloads Google's results for the question on screen. Null: none (Windows).
     */
    @Composable
    fun rememberWebHolder(): WebHolder? = null
    @Composable
    fun BackHandler(enabled: Boolean, onBack: () -> Unit)

    /** Keyboard keys while this screen shows (Windows only): "1".."9", "Left", "Right". True if handled. */
    @Composable
    fun Shortcuts(onKey: (String) -> Boolean)

    /**
     * A web page shown inside the app (Google search from the Meaning card). [back] is set to a function that
     * goes back one page and returns true, or returns false when there is nothing to go back to.
     * [selected], when given, is set to a function that hands back the page's text: what is selected, if anything,
     * and its paragraphs (to pick from, since the copy menu does not show inside the app).
     * Default (Windows): a note and a button that opens the page in the browser.
     */
    @Composable
    fun WebPage(
        url: String,
        modifier: Modifier,
        back: MutableState<(() -> Boolean)?>,
        selected: MutableState<(((WebText) -> Unit) -> Unit)?>?,
    ) {
        val uri = androidx.compose.ui.platform.LocalUriHandler.current
        Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Search results open in your web browser.", style = TextStyle(fontSize = 15.sp, color = C.Muted))
            OutlinedButton(onClick = { uri.openUri(url) }) { Text("Open in browser") }
        }
    }

    /**
     * A topic's lecture slides (the Slides editions, tools/lecture_app.py): [url] an asset page ("lec/g1/1/5.html#part=2"),
     * full screen in landscape, tap for the next slide. [onPart] hears each part of the notes shown (its number from 1),
     * [onNext] / [onPrev] the end / start of the lecture passed, [onClose] its close button.
     */
    @Composable
    fun Slides(url: String, onPart: (Int) -> Unit, onNext: () -> Unit, onPrev: () -> Unit, onClose: () -> Unit) {
        Column(Modifier.padding(24.dp)) { Text("The slides open in the phone app.", style = TextStyle(fontSize = 15.sp, color = C.Muted)) }
    }

    /**
     * Saves text to a file the reader picks (phone storage, Drive ...): returns a function taking the suggested
     * file name and the text; [done] hears whether it was saved. Null where files cannot be picked.
     */
    @Composable
    fun rememberSaveFile(done: (Boolean) -> Unit): ((String, String) -> Unit)? = null

    /** Opens a file the reader picks: returns a function to start it; [got] hears the text, or null if none. */
    @Composable
    fun rememberOpenFile(got: (String?) -> Unit): (() -> Unit)? = null

    /**
     * Opens [url] in the phone's browser (a Chrome tab), where the reader is signed in to Google: Google's sign-in
     * does not work inside an app's own web view, and some of its pages work better there.
     */
    fun openInBrowser(url: String) {}

    /**
     * Sends [prompt] to Gemini: the Gemini app when it is installed, else gemini.google.com with the prompt
     * copied to paste. Returns a message for the reader, or null.
     */
    fun askGemini(prompt: String): String? = null

    /**
     * Current Affairs top-up: checks for news added since the app was built and downloads it ([done] hears "new",
     * "same", "offline" or "skip"); null where the app cannot download (the button is then hidden).
     */
    val caUpdate: ((force: Boolean, done: (String) -> Unit) -> Unit)? get() = null

    /** Read-aloud engine, or null where there is none (the reader then hides the Listen button). */
    val speech: Speech? get() = null

    /** Plays a sound effect ([com.appsc.prep.data.Sfx]); null where the app has no sound (the desktop app). */
    val sounds: ((com.appsc.prep.data.Sfx) -> Unit)? get() = null

    /** Visual notes on this device (downloaded per topic), or null where there are none (their card is then hidden). */
    val visual: VisualStore? get() = null

    /** Holds the screen in portrait or landscape while the visual notes viewer shows ([Orientation.Auto]: the phone decides). */
    fun lockOrientation(mode: Orientation) {}
}

/** Text taken from a web page: the [selection] ("" if none) and the page's [paragraphs]. */
data class WebText(val selection: String, val paragraphs: List<String>)

/** One subsection to read aloud: its id ("book:row:sec"), title and the parts (paragraphs) to speak. */
data class SpeechPage(val id: String, val title: String, val parts: List<String>)

/** Where read-aloud is: [active] while a session runs (playing or paused), the page and part being read. */
data class Playback(val active: Boolean = false, val playing: Boolean = false, val pageId: String = "", val part: Int = 0)

/**
 * Read-aloud for the notes. One session for the whole app: it keeps reading into the next pages (from [play]'s
 * `next`) with the screen locked or the app in the background, until [stop] or the app is closed.
 */
interface Speech {
    val playback: State<Playback>

    /** Reads [page] from part [from], then each page `next()` gives until it returns null. */
    fun play(page: SpeechPage, from: Int, rate: Float, next: () -> SpeechPage?)
    fun pause()
    fun resume()

    /** Jumps to a part of the current page. */
    fun seek(part: Int)
    fun setRate(rate: Float)
    fun stop()

    /** The phone's voices for reading: (id, label), Indian English first; empty where it cannot list them. */
    fun voices(onReady: (List<Pair<String, String>>) -> Unit) = onReady(emptyList())
    /** The chosen voice ("" = the phone's default Indian English voice). */
    val voice: String get() = ""
    fun setVoice(id: String) {}
    /** Opens the phone's text-to-speech settings, to install more Indian English voices. */
    fun installVoices() {}

    /** Saving an audiobook: [chapters] (file name, parts to speak) recorded with the chosen voice into [folder]. */
    val download: State<DownloadState>? get() = null
    fun saveAudiobook(folder: String, chapters: List<Pair<String, List<String>>>) {}
    fun cancelAudiobook() {}
}

/** An audiobook being saved: chapter [done] of [total]; [savedTo] the folder once finished, [error] if it failed. */
data class DownloadState(
    val active: Boolean = false, val done: Int = 0, val total: Int = 0, val current: String = "",
    val savedTo: String = "", val error: String = "", val folder: String = "",
)

class AppState(val repo: Repository, val store: ProgressStore, val platform: Platform) {
    /** "read" in the notes app, "revised" in the revision app (progress labels). */
    val doneWord: String get() = if (repo.revision) "revised" else "read"

    init {
        store.migrate(repo.idMoves)
        store.migrateNotes(repo.noteMoves)
    }
}

val LocalApp = staticCompositionLocalOf<AppState> { error("AppState not provided") }

@Composable
fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = C.Ink)
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Text(
                title,
                // a long title next to the quiz's four buttons: smaller, so it fits
                style = if (title.length > 13) MaterialThemeTitle.copy(fontSize = 17.sp) else MaterialThemeTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            actions()
        }
        HorizontalDivider(color = C.Line)
    }
}

private val MaterialThemeTitle get() = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, color = C.Ink)

@Composable
fun Tag(text: String, bg: Color = C.Chip, fg: Color = C.Muted, modifier: Modifier = Modifier) {
    Text(
        text,
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = fg),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        maxLines = 1,
    )
}

@Composable
fun PriorityTag(priority: String) {
    when (priority.uppercase()) {
        "HIGH" -> Tag("HIGH", C.HighSoft, C.High)
        "MED" -> Tag("MED", C.MedSoft, C.Med)
        "LIGHT" -> Tag("LIGHT", C.LightSoft, C.Light)
        "" -> {}
        else -> Tag(priority)
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = C.Accent) {
    // the bar glides to its new length
    val shown by androidx.compose.animation.core.animateFloatAsState(fraction.coerceIn(0f, 1f), androidx.compose.animation.core.tween(450), label = "progress")
    LinearProgressIndicator(
        progress = { shown },
        modifier = modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = if (fraction >= 1f) C.Green else color,
        trackColor = C.Chip,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
fun DoneIcon(done: Boolean, size: Int = 22) {
    if (done) {
        Icon(Icons.Filled.CheckCircle, "Done", tint = C.Green, modifier = Modifier.size(size.dp))
    } else {
        Icon(Icons.Outlined.Circle, "Not done", tint = C.Line, modifier = Modifier.size(size.dp))
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Muted, letterSpacing = 1.sp),
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp),
    )
}

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(
        modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, C.Line, RoundedCornerShape(14.dp))
            .background(C.Card)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) { content() }
}

/** One syllabus row ("Section") in a list, with its progress. */
@Composable
fun SectionItem(
    number: String?,
    title: String,
    meta: String,
    priority: String,
    done: Int,
    total: Int,
    onClick: () -> Unit,
    onPractice: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (total > 0 && done >= total) C.GreenSoft else C.AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            if (total > 0 && done >= total) {
                Icon(Icons.Filled.CheckCircle, null, tint = C.Green, modifier = Modifier.size(20.dp))
            } else {
                Text(number ?: "", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = C.Accent))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = C.Ink))
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PriorityTag(priority)
                Text(meta, style = TextStyle(fontSize = 12.sp, color = C.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (total > 0) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressLine(done / total.toFloat(), Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text("$done/$total", style = TextStyle(fontSize = 11.sp, color = C.Muted))
                }
            }
        }
        if (onPractice != null) {
            IconButton(onClick = onPractice) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(C.ExamBg),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Quiz, "Practice MCQs", tint = C.ExamInk, modifier = Modifier.size(20.dp)) }
            }
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Faint)
        }
    }
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = C.Accent)
    }
}

@Composable
fun StatBox(value: String, label: String, icon: ImageVector?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(C.Surface)
            .padding(14.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, tint = C.Accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(6.dp))
        }
        Text(value, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = C.Ink))
        Text(label, style = TextStyle(fontSize = 12.sp, color = C.Muted))
    }
}

/** Entry point to an MCQ practice set. [attempted] = (attempted, correct, total) when known. */
/** The width a page's content uses: on a wide window (Windows, tablets) lists keep this width, centred. */
val LocalPageWidth = androidx.compose.runtime.compositionLocalOf { 10_000.dp }

/** How many columns of cards at least [min] wide fit a page [width] wide (1 on phones, up to [most]). */
fun columnsFor(width: Dp, min: Dp, most: Int = 3): Int = (width / min).toInt().coerceIn(1, most)

/**
 * A screen's scrolling list. On a window wider than [max] the content stays [max] wide and centred, by padding
 * inside the list - so the mouse wheel scrolls it from anywhere in the window. On a phone it is a plain list.
 * [content] gets the content width, to lay cards out in columns ([columnsFor], [gridItems]).
 */
@Composable
fun PageList(
    modifier: Modifier = Modifier,
    state: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    max: Dp = 1040.dp,
    content: androidx.compose.foundation.lazy.LazyListScope.(width: Dp) -> Unit,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val side = ((maxWidth - max) / 2).coerceAtLeast(0.dp)
        val width = minOf(maxWidth, max)
        CompositionLocalProvider(LocalPageWidth provides width) {
            androidx.compose.foundation.lazy.LazyColumn(
                Modifier.fillMaxSize(),
                state = state,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = side),
            ) { content(width) }
        }
    }
}

/** [items] in rows of [columns] cards of equal width (a grid inside a [PageList]). */
fun <T> androidx.compose.foundation.lazy.LazyListScope.gridItems(
    items: List<T>,
    columns: Int,
    spacing: Dp = 12.dp,
    padding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
    card: @Composable (T) -> Unit,
) {
    val rows = items.chunked(columns.coerceAtLeast(1))
    items(rows.size) { r ->
        Row(Modifier.fillMaxWidth().padding(padding), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            rows[r].forEach { Box(Modifier.weight(1f)) { card(it) } }
            repeat(columns - rows[r].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * How many of a practice pool are not tried yet, answered wrong (latest attempt), need practice (wrong, or the
 * answer was seen before picking) and in all.
 */
data class PracticeSets(val unattempted: Int, val wrong: Int, val total: Int, val practice: Int = wrong)

/** [PracticeSets] for these question ids from the reader's answers. */
/** The sets of these MCQs; "Practise" counts what the practise set opens: scored MCQs only (one with no official key or
 *  deleted by APPSC, only viewed, is not one to practise - it was counted before and the set then opened empty). */
fun practiceSets(qs: List<com.appsc.prep.data.Question>, answers: Map<String, Boolean>, seen: Set<String>) =
    practiceSets(qs.map { it.id }, answers, seen, qs.filterNot { it.scored }.map { it.id }.toSet())

fun practiceSets(ids: List<String>, answers: Map<String, Boolean>, seen: Set<String>, unscored: Set<String> = emptySet()) = PracticeSets(
    unattempted = ids.count { it !in answers && it !in seen },
    wrong = ids.count { answers[it] == false },
    total = ids.size,
    practice = ids.count { it !in unscored && com.appsc.prep.data.needsPractice(it, answers, seen) },
)

@Composable
private fun SetChip(label: String, count: Int, ink: Color, bg: Color, modifier: Modifier, onClick: () -> Unit) {
    val on = count > 0
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) bg else C.Chip)
            .clickable(enabled = on, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$count", style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (on) ink else C.Faint))
        Text(
            label,
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (on) ink else C.Faint),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun PracticeCard(
    title: String,
    subtitle: String,
    attempted: Triple<Int, Int, Int>?,
    onStart: () -> Unit,
    onWrong: (() -> Unit)? = null,
    sets: PracticeSets? = null,
    onSet: (String) -> Unit = {},
) {
    Card(onClick = onStart) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(C.ExamBg),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Quiz, null, tint = C.ExamInk) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.Ink))
                    Text(subtitle, style = TextStyle(fontSize = 13.sp, color = C.Muted))
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Faint)
            }
            if (sets != null) {
                // the reader picks the set: questions not tried yet, the ones got wrong, the ones to practise
                // (wrong, or answered after seeing the answer), or all of them
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SetChip("Unattempted", sets.unattempted, C.Accent, C.AccentSoft, Modifier.weight(1f)) { onSet("new") }
                    SetChip("Incorrect", sets.wrong, C.High, C.HighSoft, Modifier.weight(1f)) { onSet("wrong") }
                    SetChip("Practise", sets.practice, C.Med, C.MedSoft, Modifier.weight(1f)) { onSet("practice") }
                    SetChip("All", sets.total, C.ExamInk, C.ExamBg, Modifier.weight(1f)) { onSet("all") }
                }
                // every MCQ of the set with its key, your answer (if any) and the explanation - read them, no need to
                // answer them all again
                if (sets.total > 0) {
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.material3.Button(
                        onClick = { onSet("review") },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.Green),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Review all ${sets.total} · answers & explanations",
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                }
            }
            if (attempted != null && attempted.third > 0) {
                val (a, c, t) = attempted
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressLine(a / t.toFloat(), Modifier.weight(1f), color = C.ExamInk)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "$a/$t done" + if (a > 0) " · ${c * 100 / a}%" else "",
                        style = TextStyle(fontSize = 12.sp, color = C.Muted),
                    )
                }
                if (onWrong != null && sets == null && a - c > 0) {
                    Text(
                        "Retry ${a - c} wrong answers",
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.High),
                        modifier = Modifier.padding(top = 10.dp).clickable(onClick = onWrong),
                    )
                }
            }
        }
    }
}


/** A past-paper question (PYQ): its id starts with "y"; the app's own MCQs do not. */
fun isPyq(q: com.appsc.prep.data.Question) = q.id.startsWith("y")

/** Where a set of PYQs was asked: "APPSC 5 · UPSC 2 · other PSCs 3". */
fun pyqDepth(qs: List<com.appsc.prep.data.Question>): String {
    val upsc = Regex("""UPSC|I\.A\.S|\bIAS\b|\bCSE\b|Civil Services""")
    val a = qs.count { "APPSC" in it.source }
    val u = qs.count { "APPSC" !in it.source && upsc.containsMatchIn(it.source) }
    val o = qs.size - a - u
    return listOfNotNull("APPSC $a".takeIf { a > 0 }, "UPSC $u".takeIf { u > 0 }, "other PSCs $o".takeIf { o > 0 }).joinToString(" · ")
}

/**
 * One practice card for a set of MCQs, filtered by where they come from (all / the app's own MCQs / PYQs) and by
 * paper pattern ([com.appsc.prep.data.McqPattern]: direct, statements, pairs, match, assertion–reason, order).
 * Each chip shows how many questions it holds; the card's sets (unattempted, incorrect, practise, review) follow
 * the chips. A quiz opened from a filter has the kind "row~pyq~s" (see [com.appsc.prep.data.McqPattern.splitKind]).
 */
@Composable
fun SplitPracticeCards(
    qs: List<com.appsc.prep.data.Question>,
    what: String,
    title: String,
    kind: String, // "sub", "row" or "day"
    allSubtitle: String? = null,
    onQuiz: (kind: String, mode: String) -> Unit,
) {
    val store = LocalApp.current.store
    var chosen by androidx.compose.runtime.saveable.rememberSaveable(kind, title) { androidx.compose.runtime.mutableStateOf("all") }
    var pat by androidx.compose.runtime.saveable.rememberSaveable(kind, title) { androidx.compose.runtime.mutableStateOf("") }
    val own = androidx.compose.runtime.remember(qs) { qs.count { !isPyq(it) } }
    val pyqs = qs.size - own
    val src = if (own == 0 && chosen == "app" || pyqs == 0 && chosen == "pyq") "all" else chosen
    val bySrc = androidx.compose.runtime.remember(qs, src) { com.appsc.prep.data.McqPattern.filter(qs, src, null, ::isPyq) }
    val counts = androidx.compose.runtime.remember(bySrc) { bySrc.groupingBy { com.appsc.prep.data.McqPattern.of(it) }.eachCount() }
    val p = com.appsc.prep.data.McqPattern.byCode(pat)?.takeIf { (counts[it] ?: 0) > 0 }
    val part = androidx.compose.runtime.remember(bySrc, p) { if (p == null) bySrc else bySrc.filter { com.appsc.prep.data.McqPattern.of(it) == p } }
    Column {
        if (own > 0 && pyqs > 0) {
            FilterRow {
                FilterPill("All", qs.size, src == "all") { chosen = "all" }
                FilterPill("App MCQs", own, src == "app") { chosen = "app" }
                FilterPill("PYQs", pyqs, src == "pyq") { chosen = "pyq" }
            }
            Spacer(Modifier.height(6.dp))
        }
        if (counts.size > 1) {
            FilterRow {
                FilterPill("All patterns", bySrc.size, p == null) { pat = "" }
                for (pt in com.appsc.prep.data.McqPattern.entries) counts[pt]?.let { n ->
                    FilterPill(pt.label, n, p == pt) { pat = pt.code }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        val k = if (src == "all" && p == null) kind else "$kind~$src~${p?.code ?: ""}"
        val label = "$what " + when (src) { "app" -> "app MCQs"; "pyq" -> "PYQs"; else -> "MCQs" } + (p?.let { " · ${it.label}" } ?: "")
        val pq = part.filter(::isPyq)
        val sub = if (src == "all" && p == null && allSubtitle != null) allSubtitle
        else "${part.size} ${if (src == "pyq") "PYQs" else "questions"}" + (if (pq.isNotEmpty()) " · ${pyqDepth(pq)}" else "") + " · $title"
        val ids = part.map { it.id }
        val stats = store.quizStats(ids)
        PracticeCard(
            title = label,
            subtitle = sub,
            attempted = Triple(stats.first, stats.second, ids.size),
            onStart = { onQuiz(k, "new") },
            onWrong = { onQuiz(k, "wrong") },
            sets = practiceSets(part, store.answers, store.seen),
            onSet = { mode -> onQuiz(k, mode) },
        )
    }
}

@Composable
private fun FilterRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun FilterPill(label: String, count: Int, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) C.AccentFill else C.Chip)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else C.Ink), maxLines = 1, softWrap = false)
        Spacer(Modifier.width(6.dp))
        Text("$count", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (on) Color.White.copy(alpha = 0.85f) else C.Muted), maxLines = 1)
    }
}


/** A card that sinks a little while pressed and springs back: the app's tap feel. */
fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed && enabled) 0.97f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 900f), label = "press",
    )
    this.graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), enabled = enabled, onClick = onClick)
}
