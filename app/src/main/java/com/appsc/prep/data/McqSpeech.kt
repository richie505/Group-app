package com.appsc.prep.data

/**
 * An MCQ as read aloud in "Review all" (listen and revise): the question, then its answer, then the explanation,
 * each a part to speak. A two-list match is read as its solved pairs ("Gaddis: Himachal Pradesh"), since option codes
 * ("a - IV, b - III") mean nothing by ear. The wrong options are read only when [withOptions] is on.
 */
object McqSpeech {
    private val CODE = Regex("""\(?([A-Ha-h1-8]|[ivxIVX]{1,4})\)?\s*[-–→]\s*\(?([ivxIVX]{1,4}|[1-8]|[A-Ha-h])\)?""")

    private fun plain(s: String) = s.replace("**", "").replace(Regex("""[*_`#>|]+"""), " ").replace(Regex("""[ \t]+"""), " ").trim()

    private val ROMAN = mapOf("i" to 1, "ii" to 2, "iii" to 3, "iv" to 4, "v" to 5, "vi" to 6, "vii" to 7, "viii" to 8, "ix" to 9, "x" to 10)
    private fun num(r: String) = ROMAN[r.lowercase()]?.toString() ?: r
    // II, III, IV, VI ... standing alone are always numbers; a lone I or V only where it is a label
    private val MULTI = Regex("""(?<![A-Za-z0-9])(II|III|IV|VI|VII|VIII|IX)(?![A-Za-z0-9])""")
    private val PAREN = Regex("""\((i{1,3}|iv|vi{0,3}|ix|x|I{1,3}|IV|VI{0,3}|IX|X)\)""")
    private val SINGLE_AFTER = Regex("""(?<![A-Za-z])((?:[Ss]tatements?|[Ll]ists?|[Oo]nly|[Bb]oth|[Nn]either|nor|and|or|[Oo]ptions?|[Pp]airs?|[Cc]olumn|[Gg]roup|[Ss]et)[ -]|, |[0-9] and )(I|V)(?![A-Za-z0-9.'’])""")
    private val SINGLE_BEFORE = Regex("""(?<![A-Za-z0-9'’])(I|V)(?=(?:,| and| or| only| alone| &)(?: [0-9]|$| only| alone))""")
    private val LINE_LABEL = Regex("""(?m)^\s*\(?(i{1,3}|iv|vi{0,3}|ix|x|I{1,3}|IV|VI{0,3}|IX|X|[1-9])[.)]\s+""")
    private val CODES = Regex("""(?:Correct (?:code|match|answer)\s*[:–-]\s*)?(?:\(?[a-hA-H]\)?\s*[-–→]\s*\(?(?:[ivx]{1,4}|[IVX]{1,4}|[1-8])\)?[,;]?\s*){2,}[–—:-]?\s*""")

    /** Roman numerals as numbers ("Only I and II" -> "Only 1 and 2"), so the voice does not say "eye" or "eye eye". */
    private val KEEP_NUMBER = setOf(
        "Statement", "Statements", "List", "Lists", "Only", "Both", "Neither", "Column", "Group", "Set", "Option", "Options", "Pair", "Pairs",
        "Part", "Phase", "Schedule", "Article", "Chapter", "Paper", "Class", "Type", "Stage", "Tier", "Table", "Category", "Zone", "Level",
        "Mains", "Prelims", "War", "Plan", "Section", "Mark", "Block", "Unit", "Volume", "Grade", "Round", "And", "Or",
    )
    private val ORDINAL = mapOf("II" to "the Second", "III" to "the Third", "IV" to "the Fourth", "VI" to "the Sixth", "VII" to "the Seventh", "VIII" to "the Eighth", "IX" to "the Ninth")
    private val REGNAL = Regex("""\b([A-Z][a-z]+) (II|III|IV|VI|VII|VIII|IX)(?![A-Za-z0-9])""")

    fun romans(text: String): String {
        // a ruler's number: "Pulakesin II" -> "Pulakesin the Second"
        var t = REGNAL.replace(text) { if (it.groupValues[1] in KEEP_NUMBER) it.value else it.groupValues[1] + " " + ORDINAL[it.groupValues[2]] }
        t = MULTI.replace(t) { num(it.value) }
        t = PAREN.replace(t) { num(it.groupValues[1]) }
        // "1 and I", "Only I", "I and 2": repeat, since each change can make the next lone I a label
        repeat(3) {
            t = SINGLE_AFTER.replace(t) { it.groupValues[1] + num(it.groupValues[2]) }
            t = SINGLE_BEFORE.replace(t) { num(it.value) }
        }
        return t
    }

    /** What the eye skips but a voice trips on: codes, bracketed option numbers, signs and short forms. */
    private fun tidy(text: String): String {
        var t = text.replace("⚠", "").replace("→", ", ")
        t = CODES.replace(t, "")
        t = romans(t)
        t = t.replace(Regex("""(?<![A-Za-z0-9)])\((\d)\)"""), "$1").replace(Regex("""[,;.]?\s*\bSo\s*\.?\s*$"""), ".")
            .replace(Regex("""\bis\s*/\s*are\b"""), "is or are").replace(Regex("""\bstatement\s*/\s*statements\b"""), "statement or statements")
            .replace(Regex("""\be\.g\.,?"""), "for example,").replace(Regex("""\bi\.e\.,?"""), "that is,")
            .replace(Regex("""\bvs\.?(?![A-Za-z])"""), "versus").replace(Regex("""\bviz\.?(?![A-Za-z])"""), "namely")
            .replace(Regex("""\s[–—]\s"""), ", ").replace(Regex("""\s=\s"""), " is ").replace(" & ", " and ")
            .replace(Regex("""~\s*(?=\d)"""), "about ").replace(Regex(""",\s*,"""), ",")
        return t
    }

    private fun say(text: String, book: Int): String {
        val p = tidy(plain(text)).replace(Regex("""\s+"""), " ").trim()
        return runCatching { SpeechText.speakable(p, book) }.getOrDefault(p).ifBlank { p }
    }

    /** Numbered statements of a stem, each said as "Statement 2: ..." (two or more labelled lines). */
    private fun stemText(q: Question): String {
        val lines = q.stem.lines().filter { it.isNotBlank() }
        val labelled = lines.count { LINE_LABEL.containsMatchIn(it) }
        val word = if (Regex("statement", RegexOption.IGNORE_CASE).containsMatchIn(q.stem) && !Regex("""\bList\b""").containsMatchIn(q.stem)) "Statement " else ""
        return lines.joinToString(" ") { l ->
            val line = (if (labelled >= 2) LINE_LABEL.replace(l) { "$word${num(it.groupValues[1])}: " } else l).trim().trimEnd('–', '—', '-', ' ')
            if (line.endsWith('.') || line.endsWith('?') || line.endsWith(':')) line else "$line."
        }.trimEnd('.') + q.table.joinToString("") { row -> ". " + row.joinToString(", ") }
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
        if (out.size >= 2) return out
        // a bare code in List I's order: "3 4 2 1", "iii, iv, ii, i"
        val bare = option.split(Regex("""[^A-Za-z0-9]+""")).filter { it.isNotEmpty() }
        if (bare.size == m.left.size && bare.size >= 2 && bare.all { it.lowercase() in r }) {
            return m.left.mapIndexed { i, a -> a.second to r[bare[i].lowercase()]!! }
        }
        return null
    }

    fun parts(q: Question, n: Int, total: Int, withOptions: Boolean, notes: List<String> = emptyList()): List<String> =
        marked(q, n, total, withOptions, notes).map { it.second }

    /**
     * The parts to speak, each with what it is on screen, so the review can point at it while it is read:
     * "q" the question, "o" the options, "a" the answer, "x0".. the explanation's lines, "e0".. the additional
     * information, "n0".. the lines from the notes.
     */
    fun marked(q: Question, n: Int, total: Int, withOptions: Boolean, notes: List<String> = emptyList()): List<Pair<String, String>> = buildList<Pair<String, String>> {
        val match = runCatching { MatchLayout.parse(q.stem, q.options) }.getOrNull()
        val solved = match?.let { m -> q.options.getOrNull(q.answer)?.let { pairs(m, it) } }
        val stem = if (match != null && solved != null) {
            val titles = listOf(match.leftTitle, match.rightTitle).filter { it.isNotBlank() }
            (match.intro.ifBlank { "Match the following" }).trimEnd(':', '.', ' ') + (if (titles.size == 2) ": ${titles[0]} with ${titles[1]}" else "") + "."
        } else stemText(q)
        add("q" to say("Question $n of $total. $stem", q.book))
        if (withOptions && solved == null && q.kind != 'f' && q.options.isNotEmpty()) {
            add("o" to say("Options. " + q.options.mapIndexed { i, o -> "${i + 1}: ${o.trimEnd('.')}" }.joinToString(". ") + ".", q.book))
        }
        val answer = when {
            q.kind == 'f' -> "Answer: " + q.answerText.removePrefix("ANS.").trim()
            !q.scored || q.answer !in q.options.indices -> "This question has no official answer."
            solved != null -> "Answer. " + solved.joinToString(". ") { "${it.first.trimEnd('.')}: ${it.second.replace(Regex("""\s+Codes?\b.*$"""), "").trimEnd('.')}" } + "."
            else -> "Answer: option ${q.answer + 1}. ${q.options[q.answer].trimEnd('.')}."
        }
        add("a" to say(answer, q.book))
        // the explanation as shown: the solution bullets (else the one-line explanation), then the additional information
        val codeOnly = solved != null && Regex("""^\s*Correct (?:code|match)""").containsMatchIn(q.explanation)
        val why = if (q.solution.isNotEmpty()) q.solution else listOf(q.explanation).filter { it.isNotBlank() && !codeOnly }
        why.forEachIndexed { i, line -> add("x$i" to say((if (i == 0) "Explanation. " else "") + line.trim().let { if (it.endsWith('.') || it.endsWith('?')) it else "$it." }, q.book)) }
        q.extra.forEachIndexed { i, line ->
            val l = line.trim().removePrefix("⚠").trim()
            add("e$i" to say((if (i == 0) "Additional information. " else "") + (if (l.endsWith('.') || l.endsWith('?')) l else "$l."), q.book))
        }
        // the notes lines under the explanation, unless they only repeat it
        val said = (why + q.extra).joinToString(" ").lowercase()
        notes.withIndex().filter { it.value.trimEnd('.').lowercase() !in said }.take(3).forEachIndexed { i, (at, line) ->
            // a whole linked table is long: keep its first sentences
            val short = if (line.length <= 420) line else line.take(420).substringBeforeLast(". ", line.take(420)) + "."
            add("n$at" to say((if (i == 0) "From your notes. " else "") + short.trimEnd('…', ' ').let { if (it.endsWith('.')) it else "$it." }, q.book))
        }
    }.filter { it.second.isNotBlank() }
}
