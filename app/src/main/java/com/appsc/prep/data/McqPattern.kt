package com.appsc.prep.data

/**
 * The paper pattern of an MCQ, read from the question itself, so the app's own MCQs and the PYQs are sorted the
 * same way: a statement set ("Consider the following statements ... 1. ... 2. ..."), pairs ("... correctly
 * matched"), a two-list match, Assertion–Reason, an order / sequence question, or a direct question.
 */
enum class McqPattern(val code: String, val label: String) {
    DIRECT("d", "Direct"),
    STATEMENTS("s", "Statements"),
    PAIRS("p", "Pairs"),
    MATCH("m", "Match"),
    AR("a", "Assertion–Reason"),
    ORDER("o", "Order"),
    ;

    companion object {
        fun byCode(c: String) = entries.firstOrNull { it.code == c }

        private val NUMBERED = Regex("""(?m)^\s*\(?(?:1|i|I)[.)]\s""")
        private val NUMBERED2 = Regex("""(?m)^\s*\(?(?:2|ii|II)[.)]\s""")
        private val STATEMENT_WORD = Regex("""\bstatements?\b""", RegexOption.IGNORE_CASE)
        private const val TOK = """\(?(?:[1-6]|i{1,3}|iv|vi?|[a-f])\)?"""
        private val COMBO = Regex("""^\s*(?:only\s+)?$TOK(?:\s*(?:,|and|&)\s*$TOK)*(?:\s*only)?\s*$|^\s*(?:both|neither|all|none)\b.*$""", RegexOption.IGNORE_CASE)
        private val RX_AR = Regex("""\bassertion\b.*\breason\b""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val RX_PAIRS = Regex("""\bpairs?\b|correctly\s+matched|incorrectly\s+matched|right\s+match""", RegexOption.IGNORE_CASE)
        private val RX_MATCH = Regex("""^\s*(?:match\b|choose the option that correctly matches)|\blist[\s–-]*(?:i|1)\b.*\blist[\s–-]*(?:ii|2)\b""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val CODE = Regex("""\(?([A-Ha-h]|[ivxIVX]{1,4})\)?\s*[-–→]\s*\(?([ivxIVX]{1,4}|[1-8])\)?""")
        private val RX_ORDER = Regex("""chronolog|correct\s+(?:order|sequence)|\barrange\b|ascending|descending|from\s+(?:north|south|east|west)\s+to|sequence\s+of""", RegexOption.IGNORE_CASE)

        private val HOW_MANY = Regex("""how\s+many\s+of\s+the\s+above""", RegexOption.IGNORE_CASE)

        private val cache = java.util.concurrent.ConcurrentHashMap<String, McqPattern>()

        // a pattern is only a label: a regex failure on an odd question (very long stem) must never close the app
        fun of(q: Question): McqPattern = cache.getOrPut(q.id) {
            try { classify(q.stem.take(4000), q.options) } catch (t: Throwable) { DIRECT }
        }

        fun classify(stem: String, options: List<String>): McqPattern {
            if (RX_AR.containsMatchIn(stem)) return AR
            val codes = options.count { CODE.findAll(it).count() >= 2 }
            if (RX_MATCH.containsMatchIn(stem) || codes >= 2) return MATCH
            if (RX_PAIRS.containsMatchIn(stem)) return PAIRS
            if (RX_ORDER.containsMatchIn(stem)) return ORDER
            val numbered = NUMBERED.containsMatchIn(stem) && NUMBERED2.containsMatchIn(stem)
            val combos = options.count { COMBO.matches(it) }
            if (numbered || (STATEMENT_WORD.containsMatchIn(stem) && combos >= 2) || HOW_MANY.containsMatchIn(stem)) return STATEMENTS
            return DIRECT
        }

        /** "row~pyq~s" -> ("row", "pyq", STATEMENTS); a plain kind has no filter. */
        fun splitKind(kind: String): Triple<String, String, McqPattern?> {
            val p = kind.split('~')
            return Triple(p[0], p.getOrNull(1) ?: "all", p.getOrNull(2)?.let(::byCode))
        }

        fun filter(qs: List<Question>, source: String, pattern: McqPattern?, isPyq: (Question) -> Boolean): List<Question> =
            qs.filter { q ->
                (source == "all" || isPyq(q) == (source == "pyq")) && (pattern == null || of(q) == pattern)
            }
    }
}
