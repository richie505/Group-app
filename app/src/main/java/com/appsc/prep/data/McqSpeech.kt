package com.appsc.prep.data

/**
 * An MCQ as read aloud in "Review all" (listen and revise): the question, then its answer, then the explanation,
 * each a part to speak. A two-list match is read as its solved pairs ("Gaddis: Himachal Pradesh"), since option codes
 * ("a - IV, b - III") mean nothing by ear. The wrong options are read only when [withOptions] is on.
 */
object McqSpeech {
    private val CODE = Regex("""\(?([A-Ha-h1-8]|[ivxIVX]{1,4})\)?\s*[-–→]\s*\(?([ivxIVX]{1,4}|[1-8]|[A-Ha-h])\)?""")

    private fun plain(s: String) = s.replace("**", "").replace(Regex("""[*_`#>|]+"""), " ").replace(Regex("""\s+"""), " ").trim()

    private fun say(text: String, book: Int): String {
        val p = plain(text)
        return runCatching { SpeechText.speakable(p, book) }.getOrDefault(p).ifBlank { p }
    }

    /** The pairs a code option stands for ("a - IV, b - III" -> Gaddis: Himachal Pradesh ...), or null. */
    fun pairs(m: MatchLayout, option: String): List<Pair<String, String>>? {
        val l = m.left.associate { it.first.trim('(', ')', '.', ' ').lowercase() to it.second }
        val r = m.right.associate { it.first.trim('(', ')', '.', ' ').lowercase() to it.second }
        val out = ArrayList<Pair<String, String>>()
        for (c in CODE.findAll(option)) {
            val a = l[c.groupValues[1].lowercase()] ?: return null
            val b = r[c.groupValues[2].lowercase()] ?: return null
            out.add(a to b)
        }
        return out.takeIf { it.size >= 2 }
    }

    fun parts(q: Question, n: Int, total: Int, withOptions: Boolean): List<String> = buildList {
        val match = runCatching { MatchLayout.parse(q.stem, q.options) }.getOrNull()
        val solved = match?.let { m -> q.options.getOrNull(q.answer)?.let { pairs(m, it) } }
        val stem = if (match != null && solved != null) {
            val titles = listOf(match.leftTitle, match.rightTitle).filter { it.isNotBlank() }
            (match.intro.ifBlank { "Match the following" }).trimEnd(':', '.', ' ') + (if (titles.size == 2) ": ${titles[0]} with ${titles[1]}" else "") + "."
        } else q.stem.lines().filter { it.isNotBlank() }.joinToString(". ") { it.trim().trimEnd('.') } +
            q.table.joinToString("") { row -> ". " + row.joinToString(", ") }
        add(say("Question $n of $total. $stem", q.book))
        if (withOptions && solved == null && q.kind != 'f' && q.options.isNotEmpty()) {
            add(say("Options. " + q.options.mapIndexed { i, o -> "${i + 1}: ${o.trimEnd('.')}" }.joinToString(". ") + ".", q.book))
        }
        val answer = when {
            q.kind == 'f' -> "Answer: " + q.answerText.removePrefix("ANS.").trim()
            !q.scored || q.answer !in q.options.indices -> "This question has no official answer."
            solved != null -> "Answer. " + solved.joinToString(". ") { "${it.first.trimEnd('.')}: ${it.second.trimEnd('.')}" } + "."
            else -> "Answer: option ${q.answer + 1}. ${q.options[q.answer].trimEnd('.')}."
        }
        add(say(answer, q.book))
        val why = q.explanation.ifBlank { q.solution.take(4).joinToString(" ") }
        if (why.isNotBlank()) add(say(why, q.book))
    }.filter { it.isNotBlank() }
}
