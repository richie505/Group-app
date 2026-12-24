package com.appsc.prep.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/** A saved subsection: id is "book:row:sec". */
data class Saved(val id: String, val title: String, val rowTitle: String)

/**
 * One day's study record: MCQs practised (and answered right), seconds spent on notes and on MCQs, and how many of
 * the MCQs had their answer viewed before trying (from 3.05; older days have 0).
 */
data class DayLog(val mcqs: Int = 0, val correct: Int = 0, val notesSec: Int = 0, val mcqSec: Int = 0, val viewed: Int = 0) {
    val totalSec get() = notesSec + mcqSec
    val empty get() = mcqs == 0 && totalSec == 0

    operator fun plus(o: DayLog) = DayLog(mcqs + o.mcqs, correct + o.correct, notesSec + o.notesSec, mcqSec + o.mcqSec, viewed + o.viewed)

    /** Each field's larger value: the same device's log seen twice (an older and a newer backup) counts once. */
    fun latest(o: DayLog) = DayLog(maxOf(mcqs, o.mcqs), maxOf(correct, o.correct), maxOf(notesSec, o.notesSec), maxOf(mcqSec, o.mcqSec), maxOf(viewed, o.viewed))

    /** Answered on its own (not viewed first). */
    val own get() = mcqs - viewed

    fun encode() = "$mcqs\t$correct\t$notesSec\t$mcqSec\t$viewed"

    companion object {
        fun decode(p: List<String>): DayLog? {
            val n = p.take(5).map { it.toIntOrNull() ?: return null }
            return if (n.size < 4) null else DayLog(n[0], n[1], n[2], n[3], n.getOrElse(4) { 0 })
        }
    }
}

/**
 * Time (and MCQs) on one thing in a day. [key]: "n:book:row:sec" a notes page (read or listened to),
 * "q:kind:book:index:sub" an MCQ practice ([com.appsc.prep.ui.screens.QuizSource]).
 */
data class Spent(val sec: Int = 0, val mcqs: Int = 0) {
    operator fun plus(o: Spent) = Spent(sec + o.sec, mcqs + o.mcqs)
    fun latest(o: Spent) = Spent(maxOf(sec, o.sec), maxOf(mcqs, o.mcqs))
}

/** Wrong on the latest attempt, or its answer was seen before picking and not answered on its own since. */
fun needsPractice(id: String, answers: Map<String, Boolean>, seen: Set<String>) =
    answers[id] == false || (id in seen && id !in answers && id !in Stuck.ids)

/** MCQs whose answer was shown by "Stuck?" and then picked: done, not scored, and never practice again (ProgressStore.stuck). */
object Stuck {
    @Volatile var ids: Set<String> = emptySet()
}

/**
 * Whether an answered id is one of the app's MCQs: answers saved before 2.8 are for PYQs (now in the MCQ app) and have
 * bare 12-hex ids; the notes MCQs' ids have a prefix ("n…", APPSC Complete's "ca…", APPSC One-liners' "o…").
 */
fun isNotesMcq(id: String) = !Regex("[0-9a-f]{12}").matches(id)

/** Read/done state, bookmarks, last position and reader settings, kept in [Storage]. */
class ProgressStore(private val prefs: Storage) {

    var done by mutableStateOf(prefs.getStringSet(KEY_DONE).toSet())
        private set
    var saved by mutableStateOf(decodeSaved(prefs.getStringSet(KEY_SAVED)))
        private set
    var activeDates by mutableStateOf(prefs.getStringSet(KEY_DATES).toSet())
        private set
    var lastRead by mutableStateOf(prefs.getString(KEY_LAST))
        private set
    /** MCQ answers: question id -> answered correctly (latest attempt). */
    var answers by mutableStateOf(
        prefs.getStringSet(KEY_ANSWERS).associate { it.substringBefore(':') to it.endsWith(":1") },
    )
        private set
    /** The option picked on the latest attempt: question id -> option index (shown again in the finished-MCQs review). */
    var picks by mutableStateOf(
        prefs.getStringSet(KEY_PICKS).mapNotNull { e -> e.substringAfterLast(':').toIntOrNull()?.let { e.substringBeforeLast(':') to it } }.toMap(),
    )
        private set
    /** Unscored questions (no key / cancelled) that have been attempted. */
    var seen by mutableStateOf(prefs.getStringSet(KEY_SEEN).toSet())
        private set
    /** Questions ever answered wrong (kept after a later right answer: "right on a retry"). Before 2.59 only the latest wrong ones. */
    var missed by mutableStateOf(prefs.getStringSet(KEY_MISSED).toSet() + answers.filterValues { !it }.keys)
        private set
    /**
     * Each MCQ's attempts (right / wrong on its own, answer viewed first) and when ([McqHist]): what mastery, the
     * revision queue and the "answered on its own" counts are worked out from. Built once from the older records.
     */
    var hist by mutableStateOf(loadHist())
        private set

    /** MCQs answered after "Stuck?" showed the answer: attempted (in [seen]), not scored, not counted, not practice. */
    var stuck by mutableStateOf(
        prefs.getStringSet(KEY_STUCK).toSet().let { s ->
            if (prefs.getString(KEY_STUCK_MIGRATED) == null) {
                // 3.85 kept these as plain "seen" with no history (an answer viewed earlier has a 'V' in its history)
                val was = seen - answers.keys - hist.keys
                prefs.putString(KEY_STUCK_MIGRATED, "1")
                prefs.putStringSet(KEY_STUCK, s + was)
                s + was
            } else s
        }.also { Stuck.ids = it },
    )
        private set

    /** The answer was shown by "Stuck?" and then picked: done for good, without counting anywhere. */
    fun markStuck(questionId: String) {
        stuck = stuck + questionId
        Stuck.ids = stuck
        prefs.putStringSet(KEY_STUCK, stuck)
        if (questionId !in seen) {
            seen = seen + questionId
            prefs.putStringSet(KEY_SEEN, seen)
        }
    }

    private fun loadHist(): Map<String, McqHist> {
        val kept = prefs.getStringSet(KEY_HIST).mapNotNull { McqHist.decode(it) }.toMap()
        if (kept.isNotEmpty() || (answers.isEmpty() && seen.isEmpty())) return kept
        return fillHist(kept, answers.keys + seen).also { saveHist(it) }
    }

    /** [ids] without a history yet get one from the older records (dated yesterday: due for revision today). */
    private fun fillHist(h: Map<String, McqHist>, ids: Collection<String>): Map<String, McqHist> {
        val day = LocalDate.now().minusDays(1)
        val out = HashMap(h)
        for (id in ids) if (id !in out) McqHist.fromOld(answers[id], id in seen, id in missed, day)?.let { out[id] = it }
        return out
    }

    private fun saveHist(h: Map<String, McqHist>) = prefs.putStringSet(KEY_HIST, h.map { (k, v) -> v.encode(k) }.toSet())

    private fun addHist(id: String, o: Char) {
        val today = LocalDate.now()
        val h = (hist[id] ?: McqHist("", today)).add(o, today)
        hist = hist + (id to h)
        saveHist(hist)
    }

    fun mastery(id: String) = Mastery.of(hist[id])

    /**
     * APPSC Complete: three one-fact MCQs became one statement MCQ ([merged]: new id -> the old ids). The new one is
     * a new question, so it is not counted as answered; but when one of its old MCQs needed revision (answered wrong,
     * or its answer only viewed), the new one is marked so too, and comes back in the next sessions. Runs on every
     * start and after a restore; MCQs that already have their own history are left alone. Returns how many it marked.
     */
    fun carryMerged(merged: Map<String, List<String>>): Int {
        if (merged.isEmpty() || hist.isEmpty()) return 0
        val add = HashMap<String, McqHist>()
        for ((id, olds) in merged) {
            if (id in hist) continue
            val weak = olds.mapNotNull { hist[it] }.filter { Mastery.of(it).let { m -> m == Mastery.REVISE || m == Mastery.LEARNING } }
            if (weak.isEmpty()) continue
            val wrong = weak.any { Mastery.of(it) == Mastery.REVISE }
            add[id] = McqHist(if (wrong) "W" else "V", weak.maxOf { it.last })
        }
        if (add.isEmpty()) return 0
        hist = hist + add
        saveHist(hist)
        return add.size
    }

    /**
     * The other way: a 3-statement MCQ taken apart into its one-fact MCQs again ([unmerged]). What was answered on
     * the statement MCQ passes to each one-fact MCQ that has nothing of its own: wrong -> needs revision, right ->
     * right, only viewed -> viewed. Runs once per MCQ (a one-fact MCQ with its own history is left alone).
     */
    fun carryUnmerged(unmerged: Map<String, List<String>>): Int {
        if (unmerged.isEmpty() || hist.isEmpty()) return 0
        val add = HashMap<String, McqHist>()
        val ans = HashMap<String, Boolean>()
        for ((id, olds) in unmerged) {
            val h = hist[id] ?: continue
            val last = h.outcomes.last()
            for (o in olds) if (o !in hist && o !in add) {
                add[o] = McqHist(last.toString(), h.last)
                answers[id]?.let { if (o !in answers) ans[o] = it }
            }
        }
        if (add.isEmpty()) return 0
        hist = hist + add
        saveHist(hist)
        if (ans.isNotEmpty()) {
            answers = answers + ans
            prefs.putStringSet(KEY_ANSWERS, answers.map { (k, v) -> "$k:${if (v) 1 else 0}" }.toSet())
        }
        return add.size
    }

    /** The reader's own target: a date ("2027-02-21") and what it is for ("Prelims"); null until set. */
    var targetDate by mutableStateOf(prefs.getString(KEY_TARGET_DATE)?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() })
        private set
    var targetLabel by mutableStateOf(prefs.getString(KEY_TARGET_LABEL) ?: "")
        private set
    /** The reader's own MCQs a day; 0 = not set. */
    var dailyGoal by mutableStateOf(prefs.getString(KEY_DAILY_GOAL)?.toIntOrNull() ?: 0)
        private set

    fun setTarget(date: java.time.LocalDate?, label: String) {
        targetDate = date
        targetLabel = label.trim()
        prefs.putString(KEY_TARGET_DATE, date?.toString() ?: "")
        prefs.putString(KEY_TARGET_LABEL, targetLabel)
    }

    fun changeDailyGoal(n: Int) {
        dailyGoal = n.coerceIn(0, 5000)
        prefs.putString(KEY_DAILY_GOAL, dailyGoal.toString())
    }

    /** APPSC Complete: read the MCQ notes (true, the default) or the full notes. */
    var mcqNotes by mutableStateOf(prefs.getString(KEY_NOTES_MODE) != "full")
        private set

    fun useMcqNotes(on: Boolean) {
        mcqNotes = on
        prefs.putString(KEY_NOTES_MODE, if (on) "mcq" else "full")
    }

    var textScale by mutableFloatStateOf(prefs.getFloat(KEY_SCALE, 1f))
        private set
    /** Read-aloud speed (1 = normal). */
    var speechRate by mutableFloatStateOf(prefs.getFloat(KEY_RATE, 1f))
        private set

    /** Light or dark screens: "system" (follow the phone, the default), "light" or "dark". */
    var darkMode by mutableStateOf(prefs.getString(KEY_DARK) ?: "system")
        private set

    fun changeDarkMode(mode: String) {
        darkMode = mode
        prefs.putString(KEY_DARK, mode)
    }

    /** Practice as one-liners only (the default): a long statement / match PYQ that has one-liners made from it is
     *  left out of practice sets; off brings the PYQs as asked back (owner, 24 Dec 2026). */
    var oneLinersOnly by mutableStateOf(prefs.getString(KEY_ONELINERS) != "0")
        private set

    fun changeOneLinersOnly(on: Boolean) {
        oneLinersOnly = on
        prefs.putString(KEY_ONELINERS, if (on) "1" else "0")
    }

    /** Sound effects on (the default) or muted. */
    var soundOn by mutableStateOf(prefs.getString(KEY_SOUND) != "0")
        private set

    fun changeSound(on: Boolean) {
        soundOn = on
        prefs.putString(KEY_SOUND, if (on) "1" else "0")
    }

    /** A section opens in its short revision notes (true, the default) or its full notes. */
    var shortNotes by mutableStateOf(prefs.getString(KEY_SHORT_NOTES) != "0")
        private set

    fun changeShortNotes(on: Boolean) {
        shortNotes = on
        prefs.putString(KEY_SHORT_NOTES, if (on) "1" else "0")
    }

    /** Review all read aloud: with the explanation (true) or only the question and its answer. */
    var listenExplain by mutableStateOf(prefs.getString(KEY_LISTEN_EXPLAIN) != "0")
        private set

    fun changeListenExplain(on: Boolean) {
        listenExplain = on
        prefs.putString(KEY_LISTEN_EXPLAIN, if (on) "1" else "0")
    }

    /**
     * Moves read marks, bookmarks and the last position to the new subsection ids once per notes version
     * ([Repository.idMoves]). A merged page's read mark is dropped: the page it went into keeps its own mark.
     */
    fun migrate(moves: IdMoves) {
        val from = prefs.getString(KEY_IDS)
        if (moves.version.isEmpty() || from == moves.version) return
        val map = moves.map
        val expand = moves.expand[from]
        if (expand != null) {
            // a page that became several (a topic's one page -> its subsections): read, they all are
            done = done.flatMap { expand[it] ?: listOf(it) }.toSet()
            prefs.putStringSet(KEY_DONE, done)
        } else if (map.isNotEmpty()) {
            val before = done
            done = done.filter { it !in moves.merged }.map { map[it] ?: it }.toSet() +
                moves.sources.filter { (_, olds) -> olds.isNotEmpty() && olds.all { it in before } }.keys
            prefs.putStringSet(KEY_DONE, done)
            saved = saved.map { s -> map[s.id]?.let { s.copy(id = it) } ?: s }.distinctBy { it.id }
            prefs.putStringSet(KEY_SAVED, saved.mapIndexed { i, s -> "$i\t${s.id}\t${s.title}\t${s.rowTitle}" }.toSet())
            lastRead?.let { l -> map[l]?.let { rememberPosition(it) } }
            // markers go with their page; a page that is gone takes its markers with it
            if (marks.isNotEmpty()) {
                marks = marks.filter { it.page !in moves.merged }.map { m -> map[m.page]?.let { m.copy(page = it) } ?: m }
                saveMarks()
            }
        }
        prefs.putString(KEY_IDS, moves.version)
    }

    /** Rounds of [NoteMoves] already applied to [added]. */
    private var noteRounds = prefs.getStringSet(KEY_NOTE_ROUNDS).toSet()

    /** Keeps the reader's own notes under their gap lines after pages were rewritten ([NoteMoves]). */
    fun migrateNotes(moves: NoteMoves) {
        if (noteRounds.containsAll(moves.ids)) return
        if (added.isNotEmpty()) {
            added = moves.apply(added, noteRounds)
            prefs.putStringSet(KEY_ADDED, added.map { (k, v) -> "$k\t${v.replace("\n", "\\n")}" }.toSet())
        }
        noteRounds = noteRounds + moves.ids
        prefs.putStringSet(KEY_NOTE_ROUNDS, noteRounds)
    }

    fun changeSpeechRate(rate: Float) {
        speechRate = rate
        prefs.putFloat(KEY_RATE, rate)
    }

    /** Read-aloud stops at the end of the subsection instead of going on through the book. */
    var speechThisPageOnly by mutableStateOf(prefs.getString(KEY_SPEECH_SCOPE) == "page")
        private set

    fun changeSpeechThisPageOnly(only: Boolean) {
        speechThisPageOnly = only
        prefs.putString(KEY_SPEECH_SCOPE, if (only) "page" else "book")
    }

    /** What the reader added under "Not in your sources" lines ([UserNotes]): "book:row:sec#block" -> text. */
    var added by mutableStateOf(
        prefs.getStringSet(KEY_ADDED).associate { it.substringBefore('\t') to it.substringAfter('\t').replace("\\n", "\n") },
    )
        private set

    fun setAdded(key: String, text: String?) {
        added = if (text.isNullOrBlank()) added - key else added + (key to text.trim())
        prefs.putStringSet(KEY_ADDED, added.map { (k, v) -> "$k\t${v.replace("\n", "\\n")}" }.toSet())
    }

    /** The reader's corrections of MCQs (answer key, text, options, explanation): question id -> [McqEdit]. */
    var edits by mutableStateOf(prefs.getStringSet(KEY_EDITS).mapNotNull { McqEdit.decode(it) }.toMap())
        private set

    /** Saves (or, with null, takes back) the reader's correction of one MCQ. */
    fun setEdit(id: String, edit: McqEdit?) {
        edits = if (edit == null) edits - id else edits + (id to edit)
        prefs.putStringSet(KEY_EDITS, edits.map { (k, v) -> v.encode(k) }.toSet())
    }

    /** Markers on MCQs (the question's and the options' words): question id -> ("part:word" -> pen). */
    var mcqMarks by mutableStateOf(prefs.getStringSet(KEY_MCQ_MARKS).mapNotNull { McqMarks.decode(it) }.toMap())
        private set

    private fun saveMcqMarks() = prefs.putStringSet(KEY_MCQ_MARKS, mcqMarks.map { (k, v) -> McqMarks.encode(k, v) }.toSet())

    /** Sets one MCQ's markers ([marks] empty takes them all off). */
    fun setMcqMarks(id: String, marks: Map<String, Int>) {
        mcqMarks = if (marks.isEmpty()) mcqMarks - id else mcqMarks + (id to marks)
        saveMcqMarks()
    }

    /** Takes the markers off every MCQ. */
    fun clearAllMcqMarks() {
        mcqMarks = emptyMap()
        saveMcqMarks()
    }

    /** All corrections as one JSON list, to send on (they can then be made in the app's own MCQs). */
    fun editsExport(): String = "[\n" + edits.toSortedMap().map { (k, v) -> v.encode(k) }.joinToString(",\n") + "\n]"

    fun isDone(id: String) = id in done

    fun setDone(id: String, value: Boolean) {
        if (value == (id in done)) return
        done = if (value) done + id else done - id
        prefs.putStringSet(KEY_DONE, done)
        if (value) {
            markActive()
            val levelBefore = Game.levelOf(xp)
            val q = dayChange { it.copy(pages = it.pages + 1) }
            if (q.first.isNotEmpty()) finishReward(true, 0, levelBefore, quests = q) else saveGame()
        }
    }

    fun toggleDone(id: String) = setDone(id, id !in done)

    /** APPSC Complete: pages of the notes in use with nothing for the MCQs; hidden, so they count as read. */
    var skip: Set<String> by mutableStateOf(emptySet())

    /** Pages of a topic that show (the hidden ones left out). */
    fun shownCount(book: Int, row: Int, total: Int): Int =
        if (skip.isEmpty()) total else (0 until total).count { subsectionId(book, row, it) !in skip }

    /** Pages of a topic read, of those that show ([shownCount]). */
    fun shownDone(book: Int, row: Int, total: Int): Int =
        (0 until total).count { subsectionId(book, row, it).let { id -> id in done && id !in skip } }

    fun doneCount(book: Int, row: Int, total: Int): Int =
        (0 until total).count { subsectionId(book, row, it).let { id -> id in done || id in skip } }

    // ---- the game layer ([Game]): points, combo, badges ----

    /** Points so far. Before the game existed: 10 for every MCQ already answered right. */
    var xp by mutableStateOf(0)
        private set
    /** Right answers in a row now, and the longest run so far. */
    var combo by mutableStateOf(0)
        private set
    var bestCombo by mutableStateOf(0)
        private set
    /** MCQs where a wrong tap was followed by finding the right option ("Never Give Up" badges). */
    var comebacks by mutableStateOf(0)
        private set
    /** Today's counts for the daily quests ([Game.quests]), and what has been claimed. */
    var gameDay by mutableStateOf(Game.Day(LocalDate.now().toString()))
        private set
    /** XP earned on each of the last days ("yyyy-mm-dd" -> XP), for the week's chart. */
    var xpDays by mutableStateOf(emptyMap<String, Int>())
        private set
    /** The hour now (0-23), for the Early Bird / Night Owl badges; tests set it. */
    var hourNow: () -> Int = { java.time.LocalTime.now().hour }
    /** Whether this right answer is a lucky one (points doubled); tests set it. */
    var lucky: () -> Boolean = { kotlin.random.Random.nextInt(Game.LUCKY_ONE_IN) == 0 }

    /** Today's quest counts (a new day starts from nothing). */
    fun today(): Game.Day = LocalDate.now().toString().let { t -> if (gameDay.date == t) gameDay else Game.Day(t) }

    private fun saveDay() {
        val d = gameDay
        prefs.putString(KEY_GAMEDAY, listOf(d.date, d.mcqs, d.right, d.pyqs, d.pages, d.bestCombo, d.comebacks, d.claimed.joinToString(","), if (d.chest) 1 else 0).joinToString("|"))
        prefs.putStringSet(KEY_XPDAYS, xpDays.map { (k, v) -> "$k:$v" }.toSet())
    }

    private fun loadDay() {
        prefs.getString(KEY_GAMEDAY)?.split('|')?.takeIf { it.size >= 9 }?.let { p ->
            val n = { i: Int -> p[i].toIntOrNull() ?: 0 }
            gameDay = Game.Day(p[0], n(1), n(2), n(3), n(4), n(5), n(6), p[7].split(',').filter { it.isNotBlank() }.toSet(), p[8] == "1")
        }
        xpDays = prefs.getStringSet(KEY_XPDAYS).mapNotNull { l -> l.split(':').takeIf { it.size == 2 }?.let { it[0] to (it[1].toIntOrNull() ?: 0) } }.toMap()
    }

    /** Points into the total and into today's column of the week. */
    private fun addXp(n: Int) {
        if (n <= 0) return
        xp += n
        val t = LocalDate.now()
        val key = t.toString()
        val cut = t.minusDays(30).toString()
        xpDays = (xpDays + (key to (xpDays[key] ?: 0) + n)).filterKeys { it >= cut }
    }

    /** Changes today's counts, then claims the quests that are now done (and the chest after all three). */
    private fun dayChange(change: (Game.Day) -> Game.Day): Pair<List<Game.Quest>, Int> {
        var d = change(today())
        val done = Game.quests(d.date).filter { it.id !in d.claimed && it.of(d) >= it.target }
        done.forEach { addXp(it.xp) }
        d = d.copy(claimed = d.claimed + done.map { it.id })
        var chest = 0
        if (!d.chest && Game.quests(d.date).all { it.id in d.claimed }) {
            chest = Game.CHEST_XP
            addXp(chest)
            d = d.copy(chest = true)
        }
        gameDay = d
        saveDay()
        return done to chest
    }

    /** Ids of the badges unlocked. */
    var badges by mutableStateOf(emptySet<String>())
        private set
    /** The latest answer's reward, for the quiz to show; null until an answer is given in this run of the app. */
    var lastGain by mutableStateOf<Game.Gain?>(null)
        private set

    fun gameStats(hour: Int = -1): Game.Stats {
        // (the day log is set up after the game is loaded: during that first load, today counts as empty)
        val today = runCatching { ownLog[LocalDate.now().toString()] }.getOrNull() ?: DayLog()
        return Game.Stats(
            answered = answers.size, right = answers.count { it.value }, pyqs = answers.keys.count { it.startsWith("y") },
            bestCombo = bestCombo, streak = streak(), level = Game.levelOf(xp), pagesRead = done.size,
            todayMcqs = today.mcqs, todayRight = today.correct, comebacks = comebacks, hour = hour,
        )
    }

    private fun saveGame() {
        prefs.putString(KEY_GAME, "$xp|$combo|$bestCombo|$comebacks")
        prefs.putStringSet(KEY_BADGES, badges)
    }

    private fun loadGame() {
        val saved = prefs.getString(KEY_GAME)?.split('|')?.mapNotNull { it.toIntOrNull() }
        if (saved != null && saved.size >= 3) {
            xp = saved[0]; combo = saved[1]; bestCombo = saved[2]; comebacks = saved.getOrElse(3) { 0 }
            badges = prefs.getStringSet(KEY_BADGES).toSet()
        } else {
            // first run with the game: what was already done counts, and its badges come without fanfare
            xp = answers.count { it.value } * 10
            badges = gameStats().let { st -> Game.BADGES.filter { it.earned(st) }.map { it.id }.toSet() }
            saveGame()
        }
    }

    init { loadGame(); loadDay() }

    private fun finishReward(correct: Boolean, pts: Int, levelBefore: Int, lucky: Boolean = false, quests: Pair<List<Game.Quest>, Int> = emptyList<Game.Quest>() to 0) {
        val st = gameStats(hour = hourNow())
        val fresh = Game.BADGES.filter { it.id !in badges && it.earned(st) }
        if (fresh.isNotEmpty()) badges = badges + fresh.map { it.id }
        val level = Game.levelOf(xp)
        lastGain = Game.Gain((lastGain?.seq ?: 0) + 1, correct, pts, combo, if (level > levelBefore) level else 0, fresh, lucky, quests.first, quests.second)
        saveGame()
    }

    fun recordAnswer(questionId: String, correct: Boolean) {
        val solvedBefore = answers[questionId] == true
        val firstTry = questionId !in answers && questionId !in seen && questionId !in missed
        val levelBefore = Game.levelOf(xp)
        combo = if (correct) combo + 1 else 0
        if (combo > bestCombo) bestCombo = combo
        val base = Game.points(correct, firstTry, solvedBefore, combo)
        val luck = correct && firstTry && !solvedBefore && lucky()
        val pts = if (luck) base * 2 else base
        addXp(pts)
        logToday { it.copy(mcqs = it.mcqs + 1, correct = it.correct + if (correct) 1 else 0) }
        practising?.let { spendToday(it, Spent(mcqs = 1)) }
        answers = answers + (questionId to correct)
        prefs.putStringSet(KEY_ANSWERS, answers.map { (k, v) -> "$k:${if (v) 1 else 0}" }.toSet())
        addHist(questionId, if (correct) 'R' else 'W')
        if (!correct && questionId !in missed) {
            missed = missed + questionId
            prefs.putStringSet(KEY_MISSED, missed)
        }
        markActive()
        val q = dayChange { d ->
            d.copy(mcqs = d.mcqs + 1, right = d.right + if (correct) 1 else 0, pyqs = d.pyqs + if (questionId.startsWith("y")) 1 else 0,
                bestCombo = maxOf(d.bestCombo, combo))
        }
        finishReward(correct, pts, levelBefore, luck, q)
    }

    /**
     * A map practice answer (outline map or "find it on the map"): counted like an MCQ (today's MCQs, XP, combo,
     * quests, the day's score), but kept out of the MCQ lists (answered, wrong, revision), which hold real MCQs only.
     */
    fun recordMapAnswer(correct: Boolean) {
        val levelBefore = Game.levelOf(xp)
        combo = if (correct) combo + 1 else 0
        if (combo > bestCombo) bestCombo = combo
        val pts = Game.points(correct, true, false, combo)
        addXp(pts)
        logToday { it.copy(mcqs = it.mcqs + 1, correct = it.correct + if (correct) 1 else 0) }
        practising?.let { spendToday(it, Spent(mcqs = 1)) }
        markActive()
        val q = dayChange { d -> d.copy(mcqs = d.mcqs + 1, right = d.right + if (correct) 1 else 0, bestCombo = maxOf(d.bestCombo, combo)) }
        finishReward(correct, pts, levelBefore, false, q)
    }

    /**
     * The right option found after a wrong tap on this MCQ (the wrong tap was recorded as its answer): a few points
     * for not giving up, the comeback count; the answer stays wrong and the combo stays broken.
     */
    fun recordFound(questionId: String) {
        val levelBefore = Game.levelOf(xp)
        comebacks++
        addXp(Game.FOUND_POINTS)
        val q = dayChange { it.copy(comebacks = it.comebacks + 1) }
        finishReward(true, Game.FOUND_POINTS, levelBefore, quests = q)
    }

    /** [viewed]: the answer was shown before picking (not an MCQ without a key, which can only be practised). */
    fun markSeen(questionId: String, viewed: Boolean = false) {
        logToday { it.copy(mcqs = it.mcqs + 1, viewed = it.viewed + if (viewed) 1 else 0) }
        practising?.let { spendToday(it, Spent(mcqs = 1)) }
        if (viewed) addHist(questionId, 'V')
        if (questionId in seen) return
        seen = seen + questionId
        prefs.putStringSet(KEY_SEEN, seen)
        markActive()
    }

    /** Keeps the option picked for this MCQ (its latest attempt). */
    fun recordPick(questionId: String, option: Int) {
        if (option < 0 || picks[questionId] == option) return
        picks = picks + (questionId to option)
        prefs.putStringSet(KEY_PICKS, picks.map { (k, v) -> "$k:$v" }.toSet())
    }

    fun attempted(questionId: String) = questionId in answers || questionId in seen

    fun needsPractice(questionId: String) = needsPractice(questionId, answers, seen)

    /** (attempted, correct) among the given questions; unscored ones count as attempted only. */
    fun quizStats(ids: List<String>): Pair<Int, Int> {
        var attempted = 0
        var correct = 0
        for (id in ids) {
            val a = answers[id]
            if (a != null || id in seen) attempted++ // once, answered and seen alike
            if (a == true) correct++
        }
        return attempted to correct
    }

    /** Markers on the notes (APPSC Reader), newest first. */
    var marks by mutableStateOf(prefs.getStringSet(KEY_MARKS).mapNotNull { Mark.decode(it) }.sortedByDescending { it.time })
        private set

    private fun saveMarks() = prefs.putStringSet(KEY_MARKS, marks.map { it.encode() }.toSet())

    fun marksOn(page: String) = marks.filter { it.page == page }

    /** Marks [text] on [page] in [color]; marking the same words again changes their colour. */
    fun addMark(page: String, text: String, color: Int, title: String, rowTitle: String, now: Long = System.currentTimeMillis()) {
        val t = text.trim()
        if (t.length < 2) return
        marks = listOf(Mark(page, t, color, now, title, rowTitle)) + marks.filterNot { it.page == page && it.text == t }
        saveMarks()
    }

    /** Takes off every marker on [page] that overlaps [text] (or all of them on the page for null). */
    fun clearMarks(page: String, text: String? = null) {
        val t = text?.trim()
        marks = marks.filterNot { m -> m.page == page && (t == null || m.text.contains(t) || t.contains(m.text)) }
        saveMarks()
    }

    fun removeMark(mark: Mark) {
        marks = marks - mark
        saveMarks()
    }

    fun isSaved(id: String) = saved.any { it.id == id }

    fun toggleSaved(item: Saved) {
        saved = if (isSaved(item.id)) saved.filterNot { it.id == item.id } else listOf(item) + saved
        prefs.putStringSet(KEY_SAVED, saved.mapIndexed { i, s -> "$i\t${s.id}\t${s.title}\t${s.rowTitle}" }.toSet())
    }

    fun rememberPosition(id: String) {
        lastRead = id
        prefs.putString(KEY_LAST, id)
    }

    /** Tables too wide for the screen show as one card per row (true) or as the full table, panned sideways. */
    var tableCards by mutableStateOf(prefs.getString(KEY_TABLE_VIEW) != "table")
        private set

    fun changeTableCards(cards: Boolean) {
        tableCards = cards
        prefs.putString(KEY_TABLE_VIEW, if (cards) "cards" else "table")
    }

    fun changeTextScale(delta: Float) {
        textScale = (textScale + delta).coerceIn(0.85f, 1.45f)
        prefs.putFloat(KEY_SCALE, textScale)
    }

    /** Consecutive days (ending today or yesterday) on which something was marked done. */
    fun streak(today: LocalDate = LocalDate.now()): Int {
        var d = if (today.toString() in activeDates) today else today.minusDays(1)
        var n = 0
        while (d.toString() in activeDates) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** This device's id, telling its activity log apart from other devices' (brought in by a restore). */
    private val device: String = prefs.getString(KEY_DEVICE) ?: java.util.UUID.randomUUID().toString().take(8).also {
        prefs.putString(KEY_DEVICE, it)
    }

    /** Day ("2026-10-11") -> what was done on this device. */
    private var ownLog by mutableStateOf(
        prefs.getStringSet(KEY_LOG).mapNotNull { l -> l.split('\t').let { p -> DayLog.decode(p.drop(1))?.let { p[0] to it } } }.toMap(),
    )

    /** Device -> day -> log, from other devices' backups. */
    private var otherLogs by mutableStateOf(decodeOthers(prefs.getStringSet(KEY_LOGS)))

    /** Day ("2026-10-11") -> MCQs practised and time spent, on this device and the restored ones together. */
    val activity: Map<String, DayLog>
        get() {
            val all = ownLog.toMutableMap()
            for (log in otherLogs.values) for ((d, l) in log) all[d] = (all[d] ?: DayLog()) + l
            return all
        }

    fun dayLog(day: LocalDate = LocalDate.now()) = activity[day.toString()] ?: DayLog()

    /** Adds [seconds] of study today, on the notes or on MCQs; [what] is the page or practice ([Spent]). */
    fun addStudyTime(notes: Boolean, seconds: Int, what: String? = null) {
        if (seconds <= 0) return
        logToday { if (notes) it.copy(notesSec = it.notesSec + seconds) else it.copy(mcqSec = it.mcqSec + seconds) }
        if (what != null) spendToday(what, Spent(sec = seconds))
    }

    /** The MCQ practice on screen ("q:..."), so answered MCQs are counted under it. Set by the study clock. */
    var practising: String? = null

    /** Day -> what -> time and MCQs, on this device. */
    private var ownSpent by mutableStateOf(decodeSpent(prefs.getStringSet(KEY_SPENT)))

    /** Device -> day -> what -> time and MCQs, from other devices' backups. */
    private var otherSpent by mutableStateOf(
        prefs.getStringSet(KEY_SPENT_OTHER).mapNotNull { l -> l.split('\t').takeIf { it.size >= 5 }?.let { it[0] to it.drop(1).joinToString("\t") } }
            .groupBy({ it.first }, { it.second }).mapValues { (_, v) -> decodeSpent(v) },
    )

    /** What the time of a day went on (notes pages and MCQ practices), on all devices together. */
    fun spentOn(day: LocalDate = LocalDate.now()): Map<String, Spent> {
        val d = day.toString()
        val all = (ownSpent[d] ?: emptyMap()).toMutableMap()
        for (dev in otherSpent.values) for ((k, v) in dev[d] ?: emptyMap()) all[k] = (all[k] ?: Spent()) + v
        return all
    }

    private fun spendToday(what: String, add: Spent) {
        val t = LocalDate.now().toString()
        val day = ownSpent[t] ?: emptyMap()
        ownSpent = ownSpent + (t to day + (what to (day[what] ?: Spent()) + add))
        prefs.putStringSet(KEY_SPENT, encodeSpent(ownSpent).toSet())
    }

    private fun encodeSpent(m: Map<String, Map<String, Spent>>) =
        m.flatMap { (d, w) -> w.map { (k, v) -> "$d\t$k\t${v.sec}\t${v.mcqs}" } }

    private fun decodeSpent(raw: Collection<String>): Map<String, Map<String, Spent>> =
        raw.mapNotNull { l ->
            val p = l.split('\t')
            if (p.size < 4) null else Triple(p[0], p[1], Spent(p[2].toIntOrNull() ?: return@mapNotNull null, p[3].toIntOrNull() ?: 0))
        }.groupBy { it.first }.mapValues { (_, v) -> v.associate { it.second to it.third } }

    private fun logToday(change: (DayLog) -> DayLog) {
        val t = LocalDate.now().toString()
        ownLog = ownLog + (t to change(ownLog[t] ?: DayLog()))
        prefs.putStringSet(KEY_LOG, ownLog.map { (d, l) -> "$d\t${l.encode()}" }.toSet())
    }

    private fun encodeOthers() = otherLogs.flatMap { (dev, log) -> log.map { (d, l) -> "$dev\t$d\t${l.encode()}" } }

    private fun decodeOthers(raw: Collection<String>): Map<String, Map<String, DayLog>> =
        raw.mapNotNull { l -> l.split('\t').let { p -> if (p.size < 6) null else DayLog.decode(p.drop(2))?.let { Triple(p[0], p[1], it) } } }
            .groupBy { it.first }.mapValues { (_, v) -> v.associate { it.second to it.third } }

    private fun markActive() {
        val t = LocalDate.now().toString()
        if (t !in activeDates) {
            activeDates = activeDates + t
            prefs.putStringSet(KEY_DATES, activeDates)
        }
    }

    /**
     * Everything kept for the reader, as one JSON file to save outside the app: read marks, bookmarks, MCQ answers,
     * study days, own notes, last page and reader settings.
     */
    fun backup(): String = kotlinx.serialization.json.buildJsonObject {
        fun set(key: String, v: Collection<String>) = put(key, kotlinx.serialization.json.JsonArray(v.sorted().map { kotlinx.serialization.json.JsonPrimitive(it) }))
        put("app", kotlinx.serialization.json.JsonPrimitive(BACKUP_APP))
        put("format", kotlinx.serialization.json.JsonPrimitive(1))
        put("ids", kotlinx.serialization.json.JsonPrimitive(prefs.getString(KEY_IDS) ?: ""))
        set("done", done)
        set("saved", saved.mapIndexed { i, x -> "$i\t${x.id}\t${x.title}\t${x.rowTitle}" })
        set("dates", activeDates)
        set("answers", answers.map { (k, v) -> "$k:${if (v) 1 else 0}" })
        set("seen", seen)
        set("stuck", stuck)
        set("picks", picks.map { (k, v) -> "$k:$v" })
        set("missed", missed)
        set("hist", hist.map { (k, v) -> v.encode(k) })
        set("noteRounds", noteRounds)
        set("added", added.map { (k, v) -> "$k\t${v.replace("\n", "\\n")}" })
        set("edits", edits.map { (k, v) -> v.encode(k) })
        set("marks", marks.map { it.encode() })
        set("mcqMarks", mcqMarks.map { (k, v) -> McqMarks.encode(k, v) })
        lastRead?.let { put("last", kotlinx.serialization.json.JsonPrimitive(it)) }
        put("device", kotlinx.serialization.json.JsonPrimitive(device))
        set("log", ownLog.map { (d, l) -> "$device\t$d\t${l.encode()}" } + encodeOthers())
        set("spent", encodeSpent(ownSpent).map { "$device\t$it" } + otherSpent.flatMap { (dev, m) -> encodeSpent(m).map { "$dev\t$it" } })
        put("scale", kotlinx.serialization.json.JsonPrimitive(textScale))
        put("rate", kotlinx.serialization.json.JsonPrimitive(speechRate))
        targetDate?.let { put("targetDate", kotlinx.serialization.json.JsonPrimitive(it.toString())) }
        if (targetLabel.isNotEmpty()) put("targetLabel", kotlinx.serialization.json.JsonPrimitive(targetLabel))
        if (dailyGoal > 0) put("dailyGoal", kotlinx.serialization.json.JsonPrimitive(dailyGoal))
    }.toString()

    /** Day of the last backup ("2026-10-04"), or null. */
    var lastBackup by mutableStateOf(prefs.getString(KEY_BACKUP))
        private set

    fun backedUp(today: LocalDate = LocalDate.now()) {
        lastBackup = today.toString()
        prefs.putString(KEY_BACKUP, today.toString())
    }

    /** What a restore brought in. */
    data class Restored(val read: Int, val saved: Int, val answers: Int, val notes: Int)

    /**
     * Adds a [backup] to what is on this device: nothing here is lost, and where both have the same item (an MCQ
     * answer, an own note) the backup's wins. Ids from an older notes version are moved with [moves] first.
     * Throws [IllegalArgumentException] when [text] is not a backup of this app.
     */
    fun restore(
        text: String,
        moves: IdMoves,
        noteMoves: NoteMoves = NoteMoves(emptyList()),
        mcqLinks: Map<String, List<String>> = emptyMap(),
    ): Restored {
        val o = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(text) as kotlinx.serialization.json.JsonObject }.getOrNull()
        require(o != null && (o["app"] as? kotlinx.serialization.json.JsonPrimitive)?.content == BACKUP_APP) { "This file is not an APPSC Prep backup." }
        fun list(key: String): List<String> =
            (o[key] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: emptyList()
        fun str(key: String) = (o[key] as? kotlinx.serialization.json.JsonPrimitive)?.content
        // a backup made before the notes were regrouped uses the old page ids
        val expand = moves.expand[str("ids")]
        val old = expand == null && str("ids") != moves.version && moves.map.isNotEmpty()
        fun id(x: String) = if (old) moves.map[x] ?: x else x

        val read = list("done").toSet()
        val newDone = if (expand != null) {
            read.flatMap { expand[it] ?: listOf(it) }.toSet() - done
        } else {
            list("done").filter { !(old && it in moves.merged) }.map(::id).toSet() +
                (if (old) moves.sources.filter { (_, olds) -> olds.isNotEmpty() && olds.all { it in read } }.keys else emptySet()) - done
        }
        done = done + newDone
        prefs.putStringSet(KEY_DONE, done)

        val incoming = decodeSaved(list("saved").toSet()).map { it.copy(id = id(it.id)) }.filter { s -> saved.none { it.id == s.id } }
        saved = saved + incoming
        prefs.putStringSet(KEY_SAVED, saved.mapIndexed { i, x -> "$i\t${x.id}\t${x.title}\t${x.rowTitle}" }.toSet())

        activeDates = activeDates + list("dates")
        prefs.putStringSet(KEY_DATES, activeDates)

        // the other app's MCQs (APPSC Complete <-> One-liners, mcqlinks.json): an MCQ's result goes to the questions
        // made from it, or the questions' to the MCQ they came from (right only if all of them were right)
        fun linked(id: String) = mcqLinks[id] ?: listOf(id)
        val inAnswers = HashMap<String, Boolean>()
        list("answers").filter { ':' in it }.forEach { a ->
            val ok = a.endsWith(":1")
            linked(a.substringBefore(':')).forEach { inAnswers[it] = (inAnswers[it] ?: true) && ok }
        }
        answers = answers + inAnswers
        prefs.putStringSet(KEY_ANSWERS, answers.map { (k, v) -> "$k:${if (v) 1 else 0}" }.toSet())
        // picked options: this device's own latest pick wins
        val inPicks = list("picks").mapNotNull { e -> e.substringAfterLast(':').toIntOrNull()?.let { e.substringBeforeLast(':') to it } }.toMap()
        if (inPicks.isNotEmpty()) {
            picks = inPicks + picks
            prefs.putStringSet(KEY_PICKS, picks.map { (k, v) -> "$k:$v" }.toSet())
        }
        stuck = stuck + list("stuck").flatMap(::linked)
        Stuck.ids = stuck
        prefs.putStringSet(KEY_STUCK, stuck)
        seen = seen + list("seen").flatMap(::linked)
        prefs.putStringSet(KEY_SEEN, seen)
        missed = missed + list("missed").flatMap(::linked) + inAnswers.filterValues { !it }.keys
        prefs.putStringSet(KEY_MISSED, missed)
        // practice histories: the longer (or, as long, the later) one of each MCQ; then any answer without one
        val inHist = list("hist").mapNotNull { McqHist.decode(it) }.flatMap { (k, v) -> linked(k).map { it to v } }.toMap()
        val merged = HashMap(hist)
        for ((k, v) in inHist) {
            val h = merged[k]
            if (h == null || v.outcomes.length > h.outcomes.length || (v.outcomes.length == h.outcomes.length && v.last > h.last)) merged[k] = v
        }
        // a backup with histories: only answers lack one; an older one: answers and answers seen (all it kept)
        hist = fillHist(merged, inAnswers.keys + (if (o.containsKey("hist")) emptyList() else list("seen").flatMap(::linked)))
        saveHist(hist)

        // notes saved before pages were rewritten sit under other gap indices: move them as this device's were
        val inNotes = noteMoves.apply(
            list("added").filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t').replace("\\n", "\n") },
            list("noteRounds"),
        )
        added = added + inNotes
        prefs.putStringSet(KEY_ADDED, added.map { (k, v) -> "$k\t${v.replace("\n", "\\n")}" }.toSet())

        // MCQ corrections: the backup's wins where both have one
        val inEdits = list("edits").mapNotNull { McqEdit.decode(it) }.toMap()
        if (inEdits.isNotEmpty()) {
            edits = edits + inEdits
            prefs.putStringSet(KEY_EDITS, edits.map { (k, v) -> v.encode(k) }.toSet())
        }

        // markers: the backup's are added (the same words on the same page take the backup's colour)
        val inMarks = list("marks").mapNotNull { Mark.decode(it) }.map { it.copy(page = id(it.page)) }
        if (inMarks.isNotEmpty()) {
            marks = (inMarks + marks.filterNot { m -> inMarks.any { it.page == m.page && it.text == m.text } }).sortedByDescending { it.time }
            saveMarks()
        }

        // MCQ markers: the backup's are added (an MCQ marked in both keeps the backup's)
        val inMcq = list("mcqMarks").mapNotNull { McqMarks.decode(it) }.toMap()
        if (inMcq.isNotEmpty()) {
            mcqMarks = mcqMarks + inMcq
            saveMcqMarks()
        }

        // other devices' activity logs; this device's own log here is always the newest
        val inLogs = decodeOthers(list("log")).filterKeys { it != device }
        if (inLogs.isNotEmpty()) {
            otherLogs = (otherLogs.keys + inLogs.keys).associateWith { dev ->
                val a = otherLogs[dev] ?: emptyMap()
                val b = inLogs[dev] ?: emptyMap()
                (a.keys + b.keys).associateWith { d -> (a[d] ?: DayLog()).latest(b[d] ?: DayLog()) }
            }
            prefs.putStringSet(KEY_LOGS, encodeOthers().toSet())
        }

        val inSpent = list("spent").mapNotNull { l -> l.split('\t').takeIf { it.size >= 5 }?.let { it[0] to it.drop(1).joinToString("\t") } }
            .filter { it.first != device }.groupBy({ it.first }, { it.second }).mapValues { (_, v) -> decodeSpent(v) }
        if (inSpent.isNotEmpty()) {
            otherSpent = (otherSpent.keys + inSpent.keys).associateWith { dev ->
                val a = otherSpent[dev] ?: emptyMap()
                val b = inSpent[dev] ?: emptyMap()
                (a.keys + b.keys).associateWith { d ->
                    val x = a[d] ?: emptyMap()
                    val y = b[d] ?: emptyMap()
                    (x.keys + y.keys).associateWith { k -> (x[k] ?: Spent()).latest(y[k] ?: Spent()) }
                }
            }
            prefs.putStringSet(KEY_SPENT_OTHER, otherSpent.flatMap { (dev, m) -> encodeSpent(m).map { "$dev\t$it" } }.toSet())
        }

        if (lastRead == null) str("last")?.let { rememberPosition(id(it)) }
        // the reader's own targets, if this phone has none yet
        if (targetDate == null) str("targetDate")?.let { d -> runCatching { java.time.LocalDate.parse(d) }.getOrNull()?.let { setTarget(it, str("targetLabel") ?: "") } }
        if (dailyGoal == 0) str("dailyGoal")?.toIntOrNull()?.let { changeDailyGoal(it) }
        return Restored(newDone.size, incoming.size, inAnswers.size, inNotes.size)
    }

    private fun decodeSaved(raw: Set<String>): List<Saved> =
        raw.mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 4) null else (p[0].toIntOrNull() ?: 0) to Saved(p[1], p[2], p[3])
        }.sortedBy { it.first }.map { it.second }

    private companion object {
        const val KEY_DONE = "done"
        const val KEY_SAVED = "saved"
        const val KEY_DATES = "dates"
        const val KEY_LAST = "last"
        const val KEY_SCALE = "scale"
        const val KEY_TABLE_VIEW = "table_view"
        const val KEY_RATE = "speech_rate"
        const val KEY_SPEECH_SCOPE = "speech_scope"
        const val KEY_DARK = "dark_mode"
        const val KEY_TARGET_DATE = "target_date"
        const val KEY_TARGET_LABEL = "target_label"
        const val KEY_DAILY_GOAL = "daily_goal"
        const val KEY_ANSWERS = "answers"
        const val KEY_SEEN = "seen"
        const val KEY_STUCK = "stuck"
        const val KEY_STUCK_MIGRATED = "stuck_migrated"
        const val KEY_PICKS = "picks"
        const val KEY_HIST = "mcq_hist"
        const val KEY_NOTES_MODE = "notes_mode"
        const val KEY_MISSED = "missed"
        const val KEY_GAME = "game"
        const val KEY_LISTEN_EXPLAIN = "listen_explain"
        const val KEY_SHORT_NOTES = "short_notes"
        const val KEY_BADGES = "game_badges"
        const val KEY_GAMEDAY = "game_day"
        const val KEY_SOUND = "sound_on"
        const val KEY_ONELINERS = "oneliners_only"
        const val KEY_XPDAYS = "game_xp_days"
        const val KEY_IDS = "ids_version"
        const val KEY_ADDED = "added_notes"
        const val KEY_EDITS = "mcq_edits"
        const val KEY_MARKS = "marks"
        const val KEY_MCQ_MARKS = "mcq_marks"
        const val BACKUP_APP = "APPSC Prep backup"
        const val KEY_BACKUP = "last_backup"
        const val KEY_DEVICE = "device_id"
        const val KEY_NOTE_ROUNDS = "note_rounds"
        const val KEY_LOG = "activity_log"
        const val KEY_LOGS = "activity_other"
        const val KEY_SPENT = "spent_on"
        const val KEY_SPENT_OTHER = "spent_on_other"
    }
}
