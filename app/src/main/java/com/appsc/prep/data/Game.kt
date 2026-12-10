package com.appsc.prep.data

/**
 * The game layer over practice: points (XP) for right answers, more for right-first-time and for a run of right
 * answers (combo); levels with rank names; badges for milestones. Pure rules - [ProgressStore] keeps the state.
 */
object Game {
    /** XP at which [level] starts: 0, 400, 1,200, 2,400, 4,000 ... (each level a little longer than the last). */
    fun floor(level: Int) = 200 * level * (level - 1)

    fun levelOf(xp: Int): Int {
        var l = 1
        while (floor(l + 1) <= xp) l++
        return l
    }

    private val RANKS = listOf(
        "Aspirant", "Learner", "Scholar", "Achiever", "Contender", "Ranker", "Topper", "Officer Trainee", "Group 2 Officer",
    )

    /** A rank name every five levels. */
    fun rank(level: Int) = RANKS[((level - 1) / 5).coerceIn(0, RANKS.lastIndex)]

    /**
     * Points for an answer: 10 for a right one, +5 when it is right at the first try, + the combo bonus (1 per right
     * answer in the run so far, up to 10). A question already solved earlier gives 2 (revision, so "practise again"
     * is not a points farm). A wrong answer gives none and ends the combo.
     */
    fun points(correct: Boolean, firstTry: Boolean, solvedBefore: Boolean, combo: Int): Int = when {
        !correct -> 0
        solvedBefore -> 2
        else -> 10 + (if (firstTry) 5 else 0) + (combo - 1).coerceIn(0, 10)
    }

    /**
     * [todayMcqs] / [todayRight]: answered and right today; [comebacks]: MCQs where a wrong tap was followed by finding
     * the right option; [hour]: the hour of the answer just given (0-23), -1 when not answering.
     */
    data class Stats(
        val answered: Int, val right: Int, val pyqs: Int, val bestCombo: Int, val streak: Int, val level: Int, val pagesRead: Int,
        val todayMcqs: Int = 0, val todayRight: Int = 0, val comebacks: Int = 0, val hour: Int = -1,
    )

    /** [goal]: (now, target) for the "next badge" progress bar; null for a badge with no count to show. */
    data class Badge(
        val id: String, val icon: String, val title: String, val how: String,
        val goal: ((Stats) -> Pair<Int, Int>)? = null, val earned: (Stats) -> Boolean,
    )

    private fun count(id: String, icon: String, title: String, how: String, target: Int, of: (Stats) -> Int) =
        Badge(id, icon, title, how, { it.let { st -> of(st) to target } }) { of(it) >= target }

    val BADGES: List<Badge> = listOf(
        // answering
        count("a10", "👣", "First Steps", "Answer 10 MCQs", 10) { it.answered },
        count("a100", "🎯", "First Hundred", "Answer 100 MCQs", 100) { it.answered },
        count("a500", "🏹", "Five Hundred", "Answer 500 MCQs", 500) { it.answered },
        count("a1k", "🥉", "Thousand Club", "Answer 1,000 MCQs", 1_000) { it.answered },
        count("a5k", "🥈", "Five Thousand", "Answer 5,000 MCQs", 5_000) { it.answered },
        count("a10k", "🥇", "Ten Thousand", "Answer 10,000 MCQs", 10_000) { it.answered },
        count("a25k", "🏆", "Quarter Lakh", "Answer 25,000 MCQs", 25_000) { it.answered },
        count("a50k", "👑", "Half Lakh", "Answer 50,000 MCQs", 50_000) { it.answered },
        count("a75k", "🌍", "Three-Quarter Lakh", "Answer 75,000 MCQs", 75_000) { it.answered },
        // right answers
        count("r500", "✅", "500 Right", "Get 500 MCQs right", 500) { it.right },
        count("r5k", "💯", "5,000 Right", "Get 5,000 MCQs right", 5_000) { it.right },
        count("r25k", "🏵️", "25,000 Right", "Get 25,000 MCQs right", 25_000) { it.right },
        // runs of right answers
        count("c5", "✨", "Warming Up", "5 right answers in a row", 5) { it.bestCombo },
        count("c10", "🔥", "On Fire", "10 right answers in a row", 10) { it.bestCombo },
        count("c25", "⚡", "Unstoppable", "25 right answers in a row", 25) { it.bestCombo },
        count("c50", "🌟", "Flawless Fifty", "50 right answers in a row", 50) { it.bestCombo },
        count("c100", "💎", "Perfect Hundred", "100 right answers in a row", 100) { it.bestCombo },
        // one day's work
        count("d50", "☀️", "Fifty Today", "Answer 50 MCQs in one day", 50) { it.todayMcqs },
        count("d100", "💪", "Century Day", "Answer 100 MCQs in one day", 100) { it.todayMcqs },
        count("d250", "🏋️", "Marathon Day", "Answer 250 MCQs in one day", 250) { it.todayMcqs },
        Badge("dperfect", "🎯", "Bullseye Day", "20 or more MCQs in a day, all right") { it.todayMcqs >= 20 && it.todayRight == it.todayMcqs },
        // not giving up after a wrong tap
        count("g25", "🔁", "Never Give Up", "Find the right answer after a wrong tap 25 times", 25) { it.comebacks },
        count("g250", "🦁", "Comeback Champion", "Find the right answer after a wrong tap 250 times", 250) { it.comebacks },
        // study days in a row
        count("s3", "📅", "Three-Day Habit", "Study 3 days in a row", 3) { it.streak },
        count("s7", "🗓️", "Full Week", "Study 7 days in a row", 7) { it.streak },
        count("s14", "🌿", "Two-Week Streak", "Study 14 days in a row", 14) { it.streak },
        count("s30", "🏅", "Thirty-Day Streak", "Study 30 days in a row", 30) { it.streak },
        count("s60", "🌳", "Sixty-Day Streak", "Study 60 days in a row", 60) { it.streak },
        count("s100", "🗿", "Hundred-Day Legend", "Study 100 days in a row", 100) { it.streak },
        // past papers
        count("p10", "📝", "First Papers", "Answer 10 past-paper questions", 10) { it.pyqs },
        count("p100", "📜", "Paper Chaser", "Answer 100 past-paper questions", 100) { it.pyqs },
        count("p1k", "📚", "PYQ Veteran", "Answer 1,000 past-paper questions", 1_000) { it.pyqs },
        count("p5k", "🎓", "PYQ Master", "Answer 5,000 past-paper questions", 5_000) { it.pyqs },
        // accuracy
        Badge("acc90", "🧠", "Sharp Mind", "90% accuracy over 500 or more MCQs", { it.answered.coerceAtMost(500) to 500 }) { it.answered >= 500 && it.right * 10 >= it.answered * 9 },
        Badge("acc95", "🦅", "Sharpshooter", "95% accuracy over 1,000 or more MCQs", { it.answered.coerceAtMost(1_000) to 1_000 }) { it.answered >= 1_000 && it.right * 20 >= it.answered * 19 },
        // notes
        count("n10", "📄", "First Pages", "Read 10 notes pages", 10) { it.pagesRead },
        count("n100", "📖", "Reader", "Read 100 notes pages", 100) { it.pagesRead },
        count("n500", "📗", "Bookworm", "Read 500 notes pages", 500) { it.pagesRead },
        count("n1k", "🏛️", "Well Read", "Read 1,000 notes pages", 1_000) { it.pagesRead },
        // when you study
        Badge("early", "🌅", "Early Bird", "Answer an MCQ before 6 am") { it.hour in 4..5 },
        Badge("night", "🦉", "Night Owl", "Answer an MCQ after 11 pm") { it.hour == 23 },
        // levels
        Badge("l5", "⭐", "Scholar", "Reach level 6", { (it.level - 1) to (6 - 1) }) { it.level >= 6 },
        Badge("l10", "🌠", "Achiever", "Reach level 11", { (it.level - 1) to (11 - 1) }) { it.level >= 11 },
        Badge("l20", "🚀", "Contender", "Reach level 21", { (it.level - 1) to (21 - 1) }) { it.level >= 21 },
        Badge("l30", "🏆", "Topper", "Reach level 31", { (it.level - 1) to (31 - 1) }) { it.level >= 31 },
        Badge("l40", "🎖️", "Group 2 Officer", "Reach level 41", { (it.level - 1) to (41 - 1) }) { it.level >= 41 },
    )

    /** Of the badges not yet earned, the one nearest to done (by share of its goal), with (now, target). */
    fun nextBadge(st: Stats, earned: Set<String>): Pair<Badge, Pair<Int, Int>>? =
        BADGES.filter { it.id !in earned && it.goal != null }
            .map { it to it.goal!!(st) }
            .filter { (_, g) -> g.second > 0 && g.first < g.second }
            .maxByOrNull { (_, g) -> g.first.toDouble() / g.second }

    /** Points for finding the right option after a wrong tap: something for not giving up, not a full answer. */
    const val FOUND_POINTS = 3

    /** What an answer earned, for the screen to celebrate: [seq] makes each one a new event. */
    data class Gain(
        val seq: Int, val correct: Boolean, val points: Int, val combo: Int, val levelUp: Int = 0, val badges: List<Badge> = emptyList(),
        /** the points were doubled by luck */
        val lucky: Boolean = false,
        /** daily quests completed by this answer, and the bonus chest when the third one is done */
        val quests: List<Quest> = emptyList(), val chest: Int = 0,
    )

    // ---- daily quests: three a day, the same all day, a bonus chest for all three ----

    /** One day's counts for the quests. */
    data class Day(
        val date: String, val mcqs: Int = 0, val right: Int = 0, val pyqs: Int = 0, val pages: Int = 0,
        val bestCombo: Int = 0, val comebacks: Int = 0, val claimed: Set<String> = emptySet(), val chest: Boolean = false,
    )

    data class Quest(val id: String, val icon: String, val title: String, val target: Int, val xp: Int, val of: (Day) -> Int)

    private val QUEST_POOL = listOf(
        Quest("m20", "📝", "Answer 20 MCQs", 20, 30) { it.mcqs },
        Quest("m40", "📝", "Answer 40 MCQs", 40, 50) { it.mcqs },
        Quest("m75", "📝", "Answer 75 MCQs", 75, 80) { it.mcqs },
        Quest("r15", "✅", "Get 15 MCQs right", 15, 30) { it.right },
        Quest("r30", "✅", "Get 30 MCQs right", 30, 50) { it.right },
        Quest("c6", "🔥", "6 right in a row", 6, 40) { it.bestCombo },
        Quest("c12", "🔥", "12 right in a row", 12, 60) { it.bestCombo },
        Quest("p5", "📜", "Answer 5 past-paper questions", 5, 40) { it.pyqs },
        Quest("p15", "📜", "Answer 15 past-paper questions", 15, 60) { it.pyqs },
        Quest("n2", "📖", "Mark 2 notes pages read", 2, 40) { it.pages },
        Quest("n5", "📖", "Mark 5 notes pages read", 5, 60) { it.pages },
        Quest("g2", "🔁", "Find the right answer after a miss 2 times", 2, 30) { it.comebacks },
    )

    /** XP in the chest for doing all three of the day's quests. */
    const val CHEST_XP = 100

    /**
     * The day's three quests, the same all day: one for answering, one for right answers or a run, one for past
     * papers, notes or not giving up - picked by the date, so each day has a new mix.
     */
    fun quests(date: String): List<Quest> {
        val h = date.hashCode().let { if (it < 0) -it else it }
        val a = QUEST_POOL.filter { it.id.startsWith("m") }
        val b = QUEST_POOL.filter { it.id.startsWith("r") || it.id.startsWith("c") }
        val c = QUEST_POOL.filter { it.id.startsWith("p") || it.id.startsWith("n") || it.id.startsWith("g") }
        return listOf(a[h % a.size], b[(h / 7) % b.size], c[(h / 49) % c.size])
    }

    /** 1 right first-time answer in [LUCKY_ONE_IN] (at random) has its points doubled. */
    const val LUCKY_ONE_IN = 12
}
