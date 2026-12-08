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

    /** A decoded APPSC PYQ's trap words (a change of them makes a statement false) and the qualifiers that matter. */
    data class Decoded(val traps: List<String>, val qualifiers: List<String>)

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
     * Once [answered], a decoded APPSC PYQ's own trap words ([decoded]) are marked pink too (they give the answer away).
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
        if (answered && decoded != null) {
            fun mark(phrases: List<String>, pen: Int) {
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
            mark(decoded.qualifiers, QUAL)
            mark(decoded.traps, TRAP)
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
