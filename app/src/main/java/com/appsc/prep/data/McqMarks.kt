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
                val style = when (pen) {
                    RIGHT -> androidx.compose.ui.text.SpanStyle(background = RIGHT_FILL, color = RIGHT_INK, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                    WRONG -> androidx.compose.ui.text.SpanStyle(background = WRONG_FILL, color = WRONG_INK, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                    else -> androidx.compose.ui.text.SpanStyle(background = com.appsc.prep.ui.theme.C.soft(Markers.pens[pen.coerceIn(0, Markers.pens.size - 1)].fill))
                }
                addStyle(style, r.first, end)
            }
        }.toAnnotatedString()
    }

    /**
     * A decoded APPSC PYQ: its trap words (a change of them makes a statement false), the qualifiers that matter, and
     * each statement (or option) with its truth and the decisive words: [label, "T"/"F", decisive phrase].
     */
    data class Decoded(val traps: List<String>, val qualifiers: List<String>, val statements: List<List<String>> = emptyList(), val noTruth: Boolean = false)

    /** Auto-mark's right / wrong underlines: the words that make a statement (or option) right, or wrong. */
    const val RIGHT = 10
    const val WRONG = 11
    private val RIGHT_FILL get() = com.appsc.prep.ui.theme.C.soft(androidx.compose.ui.graphics.Color(0xFFC8F2D0))
    private val RIGHT_INK get() = com.appsc.prep.ui.theme.C.ink(androidx.compose.ui.graphics.Color(0xFF0B6B2B))
    private val WRONG_FILL get() = com.appsc.prep.ui.theme.C.soft(androidx.compose.ui.graphics.Color(0xFFFFD2D2))
    private val WRONG_INK get() = com.appsc.prep.ui.theme.C.ink(androidx.compose.ui.graphics.Color(0xFFB3141B))

    /** The colour key: fill, ink, what it means. */
    val key: List<Triple<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color, String>> by lazy {
        listOf(
            Triple(RIGHT_FILL, RIGHT_INK, "Underlined green: makes it right"),
            Triple(WRONG_FILL, WRONG_INK, "Underlined red: makes it wrong"),
        ) + legend.map { (pen, label) -> Triple(Markers.pens[pen].fill, Markers.pens[pen].ink, label) }
    }

    /** The pens Auto-mark uses, and what each colour means on an MCQ. */
    const val SWAP = 0 // yellow: names, places, authorities, institutions - what APPSC swaps
    const val NUM = 1 // green: numbers, dates, Articles, fractions - what APPSC alters
    const val TRAP = 2 // pink: extremes, superlatives and firsts, NOT / EXCEPT - and a decoded PYQ's trap words
    const val QUAL = 3 // blue: comparisons, direction, sequence and scope words
    val legend = listOf(TRAP to "Traps: extremes, superlatives, NOT", SWAP to "Swap points: names, authorities", NUM to "Numbers & dates", QUAL to "Comparisons & scope")

    private fun set(vararg w: String) = w.joinToString(" ").split(" ").filter { it.isNotEmpty() }.toSet()

    private val NEG = set("not no never neither nor none without cannot can't isn't wasn't doesn't don't except excepting",
        "incorrect false wrong odd untrue invalid unmatched mismatched")
    private val EXTREME = set("only all always every entirely exclusively solely sole completely wholly must invariably",
        "necessarily absolutely alone totally fully whole universally universal compulsorily mandatory automatically any")
    private val SUPER = set("first last largest highest lowest oldest newest biggest smallest longest shortest tallest deepest",
        "earliest latest most least maximum minimum best worst top foremost greatest fastest richest poorest youngest",
        "nearest farthest hottest coldest wettest driest heaviest lightest densest second third")
    private val NOT_EST = set("interest forest west suggest request protest harvest honest modest digest contest test manifest",
        "invest arrest rest chest guest nest pest quest crest conquest southwest northwest midwest pretest priest unrest")
    private val QUALS = set("more less fewer greater higher lower larger smaller before after earlier later prior since until",
        "above below increase increased increases decrease decreased decreases rise rose fall fell north south east west",
        "northern southern eastern western upstream downstream both either mainly mostly largely partly partially some many",
        "majority minority usually generally often rarely sometimes also unless within beyond between than instead",
        "directly indirectly simultaneously respectively")
    private val NUM_WORDS = set("one two three four five six seven eight nine ten eleven twelve hundred thousand lakh crore",
        "million billion half third quarter twice thrice double triple fourth fifth sixth seventh eighth ninth tenth")
    private val AUTH = set("president governor prime minister chief speaker chairman chairperson parliament lok rajya sabha",
        "assembly council court justice judge commission commissioner cabinet union centre central state rbi sebi niti",
        "cag upsc appsc eci bank ministry board authority tribunal committee collector panchayat municipality",
        "comptroller attorney advocate solicitor election finance planning nabard sidbi isro drdo who unesco imf")
    private val GENERIC_CAPS = set("which consider select choose statement statements list code codes the a an in of who what",
        "when where why how match given following assertion reason answer correct incorrect both neither none all these",
        "this that it its options option pair pairs column only")

    /**
     * The trap points of [q] as APPSC builds them (the decoding of its PYQs): in pink the extremes ("only", "all",
     * "never"), superlatives and firsts, and the NOT / EXCEPT a question turns on; in yellow the names, places and
     * authorities it swaps; in green the numbers and dates it alters; in blue comparison, direction and scope words.
     * A decoded APPSC PYQ's own trap words ([decoded]) are marked pink too, and every statement gets its right / wrong
     * underline ([truth]) - this shows the answer, so it is the reader's choice to tap it before answering.
     */
    fun auto(q: Question, decoded: Decoded? = null, answered: Boolean = false, options: Boolean = true): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        fun scan(part: String, text: String, names: Boolean) {
            val ws = words(text)
            ws.forEachIndexed { i, r ->
                val w = text.substring(r)
                val l = w.lowercase().trimEnd('.')
                val lineStart = r.first == 0 || text.substring(0, r.first).trimEnd(' ', '\t').let { it.isEmpty() || it.endsWith("\n") }
                val afterStop = i > 0 && text.substring(ws[i - 1].last + 1, r.first).let { '.' in it || '?' in it || ':' in it || '\n' in it }
                // the "1." / "II." that numbers a statement is not a fact
                if (lineStart && (l.all { it.isDigit() } || l.matches(Regex("[ivx]+|[a-d]")))) return@forEachIndexed
                val pen = when {
                    l in NEG || w == "NOT" || w == "EXCEPT" -> TRAP
                    l in EXTREME || l in SUPER || (l.length >= 6 && l.endsWith("est") && l !in NOT_EST) -> TRAP
                    l.any { it.isDigit() } || l in NUM_WORDS || Regex("\\d+(st|nd|rd|th)").matches(l) -> NUM
                    // "given below" / "the codes below" point at the options, not a fact
                    l in QUALS && !(l in setOf("below", "above") && i > 0 && text.substring(ws[i - 1]).lowercase() in setOf("given", "codes", "list", "statements")) -> QUAL
                    names && l in AUTH -> SWAP
                    names && w[0].isUpperCase() && !lineStart && !afterStop && l !in GENERIC_CAPS && l !in STOP && !l.matches(Regex("[ivx]+")) -> SWAP
                    else -> null
                }
                if (pen != null) out["$part:$i"] = pen
            }
        }
        scan("s", q.stem, names = true)
        if (options) q.options.forEachIndexed { i, o ->
            // "1 and 2 only" points at statements: nothing of its own to mark; a sentence option is read like a statement
            if (!CODE.matches(o.trim())) scan("o$i", o, names = o.length > 40)
        }
        fun phraseMark(phrases: List<String>, pen: Int) {
            val parts = listOf("s" to q.stem) + if (options) q.options.mapIndexed { i, o -> "o$i" to o } else emptyList()
            for (ph in phrases) for ((part, text) in parts) {
                var at = text.indexOf(ph, ignoreCase = true)
                while (at >= 0) {
                    val end = at + ph.length
                    words(text).forEachIndexed { i, r -> if (r.first < end && r.last >= at) out["$part:$i"] = pen }
                    at = text.indexOf(ph, end, ignoreCase = true)
                }
            }
        }
        if (decoded != null) {
            phraseMark(decoded.qualifiers, QUAL)
            phraseMark(decoded.traps, TRAP)
        }
        out.putAll(truth(q, decoded, options))
        return out
    }

    /** The numbered statements of a question: label ("1", "II", "a") and the characters of its line. */
    fun statements(stem: String): List<Pair<String, IntRange>> {
        val out = ArrayList<Pair<String, IntRange>>()
        var pos = 0
        val lines = stem.split('\n')
        for ((k, line) in lines.withIndex()) {
            val ar = AR_LINE.find(line)
            val m = Regex("""^\s*\(?(\d{1,2}|[IVXivx]{1,4}|[a-dA-D])[.)]\s+\S""").find(line)
            if (ar != null) {
                val w = ar.groupValues[1].lowercase()
                val label = when {
                    w.startsWith("assert") -> "A"
                    w.startsWith("reason") -> "R"
                    ar.groupValues[3].uppercase() in setOf("I", "1") -> "A"
                    else -> "R"
                }
                // "Statement I :" alone on its line: the statement is the next line
                val next = lines.getOrNull(k + 1)
                val end = if (line.substring(ar.range.last + 1).isBlank() && next != null && AR_LINE.find(next) == null) pos + line.length + 1 + next.length else pos + line.length
                out += label to (pos until end)
            } else if (m != null) out += m.groupValues[1].uppercase() to (pos until pos + line.length)
            pos += line.length + 1
        }
        return if (out.size >= 2) out else emptyList()
    }

    /**
     * Which statements are true, from the keyed option ("1 only", "Both 1 and 2", "Neither 1 nor 2", "I, II and IV"),
     * turned round when the question asks for the incorrect ones; null when the key does not say.
     */
    fun statementTruth(q: Question): Map<String, Boolean>? {
        val labels = statements(q.stem).map { it.first }
        if (labels.isEmpty()) return null
        if (labels == listOf("A", "R")) return arTruth(q)
        val opt = q.options.getOrNull(q.answer)?.trim() ?: return null
        if (!CODE.matches(opt)) return null
        // match-the-list / ordering questions: the items are list entries, not statements
        if (Regex("""\bmatch\b|\blist[\s-]*(i|1)\b|\bcodes?\s*:?\s*a\s*b\s*c""", RegexOption.IGNORE_CASE).containsMatchIn(q.stem) ||
            q.options.any { Regex("""\s*\d(\s*[-–]?\s*\d){2,}\s*""").matches(it) }) return null
        // "A-2, B-3 ..." options: a match-the-list question, its A-D items are list entries, not statements
        if (q.options.any { o -> Regex("""\b[A-Da-d]\s*[-–—:]\s*(?:\d|[ivxIVX]+)\b""").findAll(o).count() >= 2 }) return null
        val named = Regex("""\b(\d{1,2}|[IVXivx]{1,4}|[a-dA-D])\b""").findAll(opt).map { it.value.uppercase() }.filter { it in labels }.toSet()
        val low = opt.lowercase()
        val listed = when {
            named.isNotEmpty() && !low.startsWith("neither") && !low.startsWith("none") -> named
            low.startsWith("neither") || low.startsWith("none") -> emptySet()
            low.startsWith("both") || low.startsWith("all") -> labels.toSet()
            else -> return null
        }
        // the question's own lines (before or after the statements) say whether it asks for the correct or the wrong ones
        val stLines = statements(q.stem).map { q.stem.substring(it.second.first, it.second.last + 1) }.toSet()
        val ask = q.stem.lines().filter { it.isNotBlank() && it !in stLines }.joinToString(" ").lowercase()
        if (Regex("""\bhow many\b""").containsMatchIn(ask)) return null
        val negative = Regex("""\bnot (correct|true|right|properly|rightly)|\bincorrect(ly)?\b|\bfalse\b|\bwrong(ly)?\b|\bnot correctly|\bmis-?matched\b|\buntrue\b""").containsMatchIn(ask)
        return labels.associateWith { (it in listed) != negative }
    }

    /** "Assertion (A):" / "Reason (R):" / "Statement-I:" / "Statement-II:" lines. */
    private val AR_LINE = Regex("""^\s*(?:(assertion|reason(?:ing)?)\s*\(?([AR])?\)?|statement[\s-]*(I{1,2}|1|2)\b)\s*[:.\-–]""", RegexOption.IGNORE_CASE)

    /** Assertion (A) / Reason (R): the truth of each, from the keyed option ("A is true, but R is false"). */
    private fun arTruth(q: Question): Map<String, Boolean>? {
        var t = q.options.getOrNull(q.answer)?.lowercase() ?: return null
        t = t.replace("‘", "").replace("’", "").replace("'", "")
            .replace(Regex("""assertion\s*\(?a\)?"""), "a").replace(Regex("""reason(ing)?\s*\(?r\)?"""), "r")
            .replace("(a)", "a").replace("(r)", "r")
            .replace(Regex("""statement[\s-]*(ii|2)\b"""), "r").replace(Regex("""statement[\s-]*(i|1)\b"""), "a")
            .replace(Regex("""\b(incorrect|wrong|not true|not correct)\b"""), "false").replace(Regex("""\b(correct|right)\b"""), "true")
        if (Regex("""(both )?a and r (are|is) (individually )?false|neither a nor r""").containsMatchIn(t)) return mapOf("A" to false, "R" to false)
        if (Regex("""(both )?a and r (are|is) (individually )?true""").containsMatchIn(t)) return mapOf("A" to true, "R" to true)
        val m = Regex("""\ba is (true|false)\b.*\br is (true|false)\b""").find(t) ?: return null
        return mapOf("A" to (m.groupValues[1] == "true"), "R" to (m.groupValues[2] == "true"))
    }

    private fun simple(w: String) = w.lowercase().trimEnd('.', '\'', '’').removeSuffix("'s").let { if (it.length > 4 && it.endsWith("s") && !it.endsWith("ss")) it.dropLast(1) else it }

    /**
     * The right / wrong underlines: in each statement, the words that make it true (green) or false (red) - a decoded
     * PYQ's own decisive words where there are some, else the statement's key words that the explanation confirms
     * (true) or does not (false); for a one-answer question, the correct option in green.
     */
    fun truth(q: Question, decoded: Decoded? = null, options: Boolean = true): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        // the explanation disagrees with the key (found while writing the deciding words): no green / red at all
        if (decoded?.noTruth == true) return out
        val stems = statements(q.stem)
        // "how many statements are correct": the key gives only a count; the deciding-words job decided each one
        val tv = statementTruth(q) ?: decoded?.statements?.takeIf { d -> stems.isNotEmpty() && d.size == stems.size && d.all { it.size >= 3 && it[1] in setOf("T", "F") } }
            ?.let { d -> stems.mapIndexed { i, (label, _) -> label to (d[i][1] == "T") }.toMap() }
        val swords = words(q.stem)
        fun markIn(range: IntRange, phrase: String, pen: Int): Boolean {
            val line = q.stem.substring(range.first, range.last + 1)
            val at = line.indexOf(phrase, ignoreCase = true)
            if (phrase.length < 2 || at < 0) return false
            val a = range.first + at
            val e = a + phrase.length
            swords.forEachIndexed { i, r -> if (r.first < e && r.last >= a) out["s:$i"] = pen }
            return true
        }
        if (stems.isNotEmpty() && tv != null) {
            val decodedSt = decoded?.statements.orEmpty().filter { it.size >= 3 && !it[0].startsWith("opt") && "->" !in it[0] }
            val ref = (listOf(q.explanation, q.answerText) + q.solution + q.extra).joinToString(" ").replace("**", " ")
            val known = words(ref).map { simple(ref.substring(it)) }.toSet()
            val perLine = stems.map { (_, r) -> swords.filter { it.first >= r.first && it.last <= r.last }.map { simple(q.stem.substring(it)) }.toSet() }
            val shared = perLine.flatten().groupingBy { it }.eachCount().filterValues { it >= 2 }.keys
            stems.forEachIndexed { n, (label, range) ->
                val right = tv[label] ?: return@forEachIndexed
                val pen = if (right) RIGHT else WRONG
                // the decoding's decisive words for this statement (same order as the question's statements)
                val d = decodedSt.getOrNull(n)?.takeIf { decodedSt.size == stems.size }
                if (d != null && d[2].split(Regex("""\s*(?:\.\.\.|…)\s*""")).map { markIn(range, it.trim(), pen) }.any { it }) return@forEachIndexed
                // else: the key words of the statement, the ones the explanation backs (true) or does not (false)
                val idx = swords.indices.filter { swords[it].first > range.first + 3 && swords[it].last <= range.last }
                fun salient(i: Int): Boolean {
                    val w = q.stem.substring(swords[i])
                    val l = w.lowercase()
                    return l !in STOP && l !in GENERIC_CAPS && (w.any { it.isDigit() } || w[0].isUpperCase() || l.length >= 6 || l in EXTREME || l in SUPER || l in NEG || l in QUALS)
                }
                // words every statement shares ("The Chinese pilgrim ...") are the setting, not what decides it
                val key = idx.filter(::salient).filter { simple(q.stem.substring(swords[it])) !in shared }.ifEmpty { idx.filter(::salient) }
                val pick = if (right) key.filter { simple(q.stem.substring(swords[it])) in known }.ifEmpty { key }
                else key.filter { simple(q.stem.substring(swords[it])) !in known }.ifEmpty { key }
                pick.take(5).forEach { out["s:$it"] = pen }
            }
        } else if (options && q.answer in q.options.indices && !CODE.matches(q.options[q.answer].trim())) {
            // one answer: the correct option green; a decoded PYQ's wrong options in red at their decisive words
            val o = q.options[q.answer]
            words(o).forEachIndexed { i, r -> val l = o.substring(r).lowercase(); if (l !in STOP) out["o${q.answer}:$i"] = RIGHT }
            // the other options: underlined red (a decoded PYQ's deciding words below narrow it to those words)
            q.options.forEachIndexed { k, t ->
                if (k != q.answer && !CODE.matches(t.trim())) words(t).forEachIndexed { i, r -> if (t.substring(r).lowercase() !in STOP) out["o$k:$i"] = WRONG }
            }
            for (d in decoded?.statements.orEmpty()) {
                val k = d.getOrNull(0)?.removePrefix("opt")?.toIntOrNull()?.minus(1) ?: continue
                if (k == q.answer || k !in q.options.indices || d.getOrNull(1) != "F") continue
                val t = q.options[k]
                val at = t.indexOf(d.getOrNull(2).orEmpty(), ignoreCase = true)
                if (d.getOrNull(2).isNullOrBlank() || at < 0) continue
                val e = at + d[2].length
                out.keys.removeAll { it.startsWith("o$k:") }
                words(t).forEachIndexed { i, r -> if (r.first < e && r.last >= at) out["o$k:$i"] = WRONG }
            }
        }
        return out
    }

    private val STOP = set("the a an of in on at to for and or is was were are be by with from as it that this these those")

    /** The options that only point at statements ("1 and 2 only", "Both", "All of the above"): nothing to mark in them. */
    private val CODE = Regex("""^[\s\d,()&a-dA-D]*(and|only|both|neither|nor|all|none|of|the|above|correct|incorrect|\s|\d|,|\(|\)|[a-dA-D]\b|[ivxIVX]+\b)*$""", RegexOption.IGNORE_CASE)

    /**
     * [marks] with the words of a selection marked in [pen] (-1 takes their marks off). [parts] are the MCQ's texts
     * ("s" the question, "o0".. the options); a selection over several of them comes as several lines, and each line
     * is marked where it is found first.
     */
    fun markSelection(parts: List<Pair<String, String>>, selection: String, pen: Int, marks: Map<String, Int>): Map<String, Int> {
        val out = marks.toMutableMap()
        for (piece in selection.split('\n').map { it.trim() }.filter { it.isNotEmpty() }) {
            for ((part, text) in parts) {
                val at = text.indexOf(piece)
                if (at < 0) continue
                val end = at + piece.length
                words(text).forEachIndexed { i, r ->
                    if (r.first < end && r.last >= at) { if (pen < 0) out.remove("$part:$i") else out["$part:$i"] = pen }
                }
                break
            }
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
