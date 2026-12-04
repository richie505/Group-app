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

    data class Stats(val answered: Int, val right: Int, val pyqs: Int, val bestCombo: Int, val streak: Int, val level: Int, val pagesRead: Int)

    data class Badge(val id: String, val icon: String, val title: String, val how: String, val earned: (Stats) -> Boolean)

    val BADGES: List<Badge> = listOf(
        Badge("a100", "🎯", "First Hundred", "Answer 100 MCQs") { it.answered >= 100 },
        Badge("a500", "🏹", "Five Hundred", "Answer 500 MCQs") { it.answered >= 500 },
        Badge("a1k", "🥉", "Thousand Club", "Answer 1,000 MCQs") { it.answered >= 1_000 },
        Badge("a5k", "🥈", "Five Thousand", "Answer 5,000 MCQs") { it.answered >= 5_000 },
        Badge("a10k", "🥇", "Ten Thousand", "Answer 10,000 MCQs") { it.answered >= 10_000 },
        Badge("a25k", "🏆", "Quarter Lakh", "Answer 25,000 MCQs") { it.answered >= 25_000 },
        Badge("a50k", "👑", "Half Lakh", "Answer 50,000 MCQs") { it.answered >= 50_000 },
        Badge("c10", "🔥", "On Fire", "10 right answers in a row") { it.bestCombo >= 10 },
        Badge("c25", "⚡", "Unstoppable", "25 right answers in a row") { it.bestCombo >= 25 },
        Badge("c50", "🌟", "Flawless Fifty", "50 right answers in a row") { it.bestCombo >= 50 },
        Badge("c100", "💎", "Perfect Hundred", "100 right answers in a row") { it.bestCombo >= 100 },
        Badge("s3", "📅", "Three-Day Habit", "Study 3 days in a row") { it.streak >= 3 },
        Badge("s7", "🗓️", "Full Week", "Study 7 days in a row") { it.streak >= 7 },
        Badge("s30", "🏅", "Thirty-Day Streak", "Study 30 days in a row") { it.streak >= 30 },
        Badge("p100", "📜", "Paper Chaser", "Answer 100 past-paper questions") { it.pyqs >= 100 },
        Badge("p1k", "📚", "PYQ Veteran", "Answer 1,000 past-paper questions") { it.pyqs >= 1_000 },
        Badge("p5k", "🎓", "PYQ Master", "Answer 5,000 past-paper questions") { it.pyqs >= 5_000 },
        Badge("acc90", "🧠", "Sharp Mind", "90% accuracy over 500 or more MCQs") { it.answered >= 500 && it.right * 10 >= it.answered * 9 },
        Badge("n100", "📖", "Reader", "Read 100 notes pages") { it.pagesRead >= 100 },
        Badge("n1k", "🏛️", "Well Read", "Read 1,000 notes pages") { it.pagesRead >= 1_000 },
        Badge("l5", "⭐", "Scholar", "Reach level 6") { it.level >= 6 },
        Badge("l10", "🌠", "Achiever", "Reach level 11") { it.level >= 11 },
        Badge("l20", "🚀", "Contender", "Reach level 21") { it.level >= 21 },
    )

    /** What an answer earned, for the screen to celebrate: [seq] makes each one a new event. */
    data class Gain(val seq: Int, val correct: Boolean, val points: Int, val combo: Int, val levelUp: Int = 0, val badges: List<Badge> = emptyList())
}
