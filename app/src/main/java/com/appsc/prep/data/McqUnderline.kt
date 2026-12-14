package com.appsc.prep.data

/**
 * "Asked in the MCQs": the words of a notes page that are the answers to its MCQs, underlined on the page, so the
 * reader sees which facts the questions test. Worked out from the page's MCQs (their keyed options) each time.
 */
object McqUnderline {
    /** answers that name no fact: statement codes ("1 and 2", "Both A and R"), "All of the above", match codes */
    private val GENERIC = Regex(
        """^(both|neither|all|none|only|either|not|true|false|yes|no|a is|r is|\(a\)|\(r\)|statement|options?|code)\b|^[\divx]+([\s,]+(and|&)?\s*[\divx]+)*$|^[a-d]([\s,]+(and|&)?\s*[a-d])*$|[a-dA-D]\s*[-–]\s*[ivxIVX1-8]\b""",
        RegexOption.IGNORE_CASE,
    )
    private val STOP = setOf("the", "and", "india", "indian", "state", "states", "government", "act", "river", "city", "year", "years")

    /** the answer [a] as phrases to find on the page: itself, its part before "(...)", and for a long one its listed parts */
    fun pieces(a: String): List<String> {
        val t = a.trim().trimEnd('.', ';', ':', ',').trim()
        if (t.isEmpty() || GENERIC.containsMatchIn(t)) return emptyList()
        val out = mutableListOf(t)
        t.substringBefore('(').trim().takeIf { it != t }?.let { out += it }
        if (t.length > 40) out += t.split(Regex("""\s*[,;]\s*|\s+and\s+|\s*[()]\s*"""))
        return out.map { it.trim().trim('-', '–', '.', ',') }.filter { p ->
            p.length in 3..60 && p.lowercase() !in STOP && p.any(Char::isLetter) || (p.length >= 4 && p.all { it.isDigit() || it in ".,%" })
        }.distinct()
    }

    /** the phrases of [qs]' keyed answers, longest first (so "Gobind Sagar" wins over "Sagar") */
    fun terms(qs: List<Question>): List<String> =
        qs.flatMap { q -> q.options.getOrNull(q.answer)?.let { pieces(it) }.orEmpty() }.distinct().sortedByDescending { it.length }

    /** [text] with every whole-word, any-case occurrence of [terms] underlined (no two underlines overlap) */
    fun apply(text: androidx.compose.ui.text.AnnotatedString, terms: List<String>): androidx.compose.ui.text.AnnotatedString {
        if (terms.isEmpty() || text.isEmpty()) return text
        val plain = text.text.lowercase()
        val taken = BooleanArray(plain.length)
        val spans = mutableListOf<IntRange>()
        for (t in terms) {
            val f = t.lowercase()
            var i = plain.indexOf(f)
            while (i >= 0) {
                val e = i + f.length
                val okL = i == 0 || !plain[i - 1].isLetterOrDigit()
                val okR = e >= plain.length || !plain[e].isLetterOrDigit()
                if (okL && okR && (i until e).none { taken[it] }) {
                    for (k in i until e) taken[k] = true
                    spans += i until e
                }
                i = plain.indexOf(f, i + 1)
            }
        }
        if (spans.isEmpty()) return text
        return androidx.compose.ui.text.AnnotatedString.Builder(text).apply {
            spans.forEach { r -> addStyle(STYLE, r.first, r.last + 1) }
        }.toAnnotatedString()
    }

    private val STYLE = androidx.compose.ui.text.SpanStyle(
        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
        background = androidx.compose.ui.graphics.Color(0x22E07A2E),
    )
}
