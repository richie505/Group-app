package com.appsc.prep.data

/**
 * Markers on an MCQ: the reader marks words of the question and its options with the notes' marker pens, and
 * "Auto-mark" marks the words that make the answer right (the question's words that the explanation and the
 * correct option rest on). A mark is "part:word" -> pen, part "s" the question, "o0".."o3" the options, word the
 * index of the word in that text ([words]).
 */
object McqMarks {
    private val WORD = Regex("""[\p{L}\p{N}](?:[\p{L}\p{N}'’\-./%]*[\p{L}\p{N}%])?""")

    /** Each word of [text], as the characters to paint (punctuation around it left out). */
    fun words(text: String): List<IntRange> = WORD.findAll(text).map { it.range }.toList()

    /** The word at character [offset] of [text], or -1 (a space or punctuation). */
    fun wordAt(text: String, offset: Int): Int = words(text).indexOfFirst { offset in it.first..it.last + 1 }

    /** [this] with the words marked in [part] painted in their pen's colour. */
    fun paint(text: androidx.compose.ui.text.AnnotatedString, part: String, marks: Map<String, Int>): androidx.compose.ui.text.AnnotatedString {
        val mine = marks.filterKeys { it.substringBefore(':') == part }
        if (mine.isEmpty()) return text
        val ws = words(text.text)
        return androidx.compose.ui.text.AnnotatedString.Builder(text).apply {
            for ((k, pen) in mine) {
                val r = ws.getOrNull(k.substringAfter(':').toIntOrNull() ?: continue) ?: continue
                // a word marked next to a marked word: the space between them is painted too, so a phrase reads as one mark
                val next = ws.indexOf(r) + 1
                val joined = next < ws.size && mine["$part:$next"] == pen
                val end = if (joined) ws[next].first else r.last + 1
                addStyle(androidx.compose.ui.text.SpanStyle(background = Markers.pens[pen.coerceIn(0, Markers.pens.size - 1)].fill), r.first, end)
            }
        }.toAnnotatedString()
    }

    private val STOP = (
        "the a an of in on at to for and or is was were are be been by with which who whom whose what when where why how " +
            "from as its it that this these those there their they he she his her has have had not no nor but if then than " +
            "so such into about over under after before between during also only both either neither all any each other " +
            "following given below above correct incorrect statement statements consider choose select answer code codes " +
            "true false right wrong pair pairs matched match list option options among one two three four none more most " +
            "does did do can could would should may might will shall is/are was/were i ii iii iv v vi"
        ).split(" ").toSet()

    private fun norm(w: String) = w.lowercase().trimEnd('.', '\'', '’').removeSuffix("'s").let {
        if (it.length > 4 && it.endsWith("s") && !it.endsWith("ss")) it.dropLast(1) else it
    }

    private fun content(w: String) = norm(w).let { n -> n !in STOP && (n.length >= 3 || n.any { it.isDigit() }) }

    /** The options that only point at statements ("1 and 2 only", "Both", "All of the above"): nothing to mark in them. */
    private val CODE = Regex("""^[\s\d,()&a-dA-D]*(and|only|both|neither|nor|all|none|of|the|above|correct|incorrect|\s|\d|,|\(|\)|[a-dA-D]\b|[ivxIVX]+\b)*$""")

    /**
     * The words to mark in [q]: in the question, the words the explanation (and the correct option) also uses; in the
     * correct option, its own key words. Numbers and dates take the green pen, other words the yellow one.
     */
    fun auto(q: Question): Map<String, Int> {
        val ref = (listOf(q.explanation, q.answerText) + q.solution + q.extra + listOfNotNull(q.options.getOrNull(q.answer)))
            .joinToString(" ").replace("**", " ")
        val known = words(ref).map { ref.substring(it) }.filter(::content).map(::norm).toSet()
        val out = LinkedHashMap<String, Int>()
        fun pen(w: String) = if (w.any { it.isDigit() }) 1 else 0
        val stemWords = words(q.stem).map { q.stem.substring(it) }
        val hits = stemWords.withIndex().filter { (_, w) -> content(w) && norm(w) in known }
        val contentCount = stemWords.count(::content).coerceAtLeast(1)
        // when the explanation repeats most of the question, keep the words that carry the fact
        val keep = if (hits.size * 2 > contentCount) hits.filter { (_, w) -> w.any { it.isDigit() } || w[0].isUpperCase() || w.length >= 7 } else hits
        for ((i, w) in keep) out["s:$i"] = pen(w)
        val right = q.options.getOrNull(q.answer)
        if (right != null && !CODE.matches(right.trim())) {
            words(right).forEachIndexed { i, r -> val w = right.substring(r); if (content(w)) out["o${q.answer}:$i"] = pen(w) }
        }
        return out
    }

    /** One MCQ's marks as a stored line: "id\tpart:word=pen,…". */
    fun encode(id: String, marks: Map<String, Int>) = id + "\t" + marks.entries.joinToString(",") { "${it.key}=${it.value}" }

    fun decode(line: String): Pair<String, Map<String, Int>>? {
        val id = line.substringBefore('\t', "").ifEmpty { return null }
        val m = line.substringAfter('\t').split(',').mapNotNull { e ->
            val k = e.substringBefore('=', "")
            val v = e.substringAfter('=').toIntOrNull()
            if (k.contains(':') && v != null) k to v else null
        }.toMap()
        return if (m.isEmpty()) null else id to m
    }
}
