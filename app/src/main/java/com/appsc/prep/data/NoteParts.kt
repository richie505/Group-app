package com.appsc.prep.data

/**
 * A notes page cut into small parts of about [MAX_CHARS] characters (whole blocks, every heading a new part), each with the
 * MCQs of the page that come from it - to read a part and practise its MCQs straight after. A page this short stays
 * one part. Worked out on the fly from the page itself, so nothing kept on the device (read marks, bookmarks,
 * markers, notes links) changes.
 */
object NoteParts {
    /** About one heading with its short table or few bullets ("Forms of precipitation" + its five rows). */
    const val MAX_CHARS = 300

    fun text(b: Block): String = when (b) {
        is TextBlock -> b.runs.joinToString("") { it.text }
        is TableBlock -> (listOf(b.head) + b.rows).joinToString(" ") { row -> row.joinToString(" ") { cell -> cell.joinToString("") { it.text } } }
        else -> ""
    }

    /**
     * The parts of a page: index ranges into [blocks]. Every heading starts a part; a part ends before the block that
     * would take it over [MAX_CHARS]. A heading keeps at least the block after it, and one block longer than the limit
     * (a big table) stays whole. A page this short is one part.
     */
    fun split(blocks: List<Block>): List<IntRange> {
        if (blocks.isEmpty()) return emptyList()
        val n = blocks.map { text(it).trim().length }
        if (n.sum() <= MAX_CHARS) return listOf(blocks.indices)
        val heading = blocks.map { (it as? TextBlock)?.kind == 'h' }
        val out = ArrayList<IntRange>()
        var start = 0
        var have = 0
        for (i in blocks.indices) {
            val onlyHeading = i - start == 1 && heading[start]
            if (i > start && !onlyHeading && (heading[i] || have + n[i] > MAX_CHARS)) {
                out += start until i
                start = i
                have = 0
            }
            have += n[i]
        }
        out += start until blocks.size
        // a scrap of a last part (a line or two, no heading of its own) goes with the one before
        if (out.size > 1 && !heading[out.last().first] && out.last().sumOf { n[it] } < 60) {
            val last = out.removeAt(out.size - 1)
            out[out.size - 1] = out.last().first..last.last
        }
        return out
    }

    /** A part's name: its first heading, else its first words. */
    fun title(blocks: List<Block>, part: IntRange): String {
        val h = part.firstOrNull { (blocks[it] as? TextBlock)?.kind == 'h' }?.let { text(blocks[it]).trim() }
        if (!h.isNullOrBlank()) return h
        // a part that opens with a table: its first column, not the column names
        (blocks[part.first] as? TableBlock)?.let { tb ->
            val firsts = tb.rows.mapNotNull { r -> r.firstOrNull()?.joinToString("") { it.text }?.trim()?.takeIf { it.isNotEmpty() } }
            if (firsts.isNotEmpty()) {
                val t = firsts.take(3).joinToString(", ")
                return if (firsts.size > 3) "$t…" else t
            }
        }
        val t = part.joinToString(" ") { text(blocks[it]) }.trim().split(Regex("""\s+""")).take(7).joinToString(" ")
        return if (t.isEmpty()) "Part" else "$t…"
    }

    private val STOP = setOf("the", "a", "an", "of", "in", "on", "at", "to", "for", "and", "or", "is", "was", "were", "are", "be", "by",
        "with", "from", "as", "it", "that", "this", "which", "who", "what", "following", "statements", "statement", "correct",
        "consider", "given", "above", "below", "select", "answer", "code", "codes", "only", "both", "not", "none", "all")

    private fun tokens(s: String) = Regex("""[\p{L}\p{N}]+""").findAll(s.lowercase()).map { it.value }
        .filter { it !in STOP && (it.length >= 3 || it.any(Char::isDigit)) }.map { if (it.length > 4 && it.endsWith("s")) it.dropLast(1) else it }.toSet()

    /** For each of [qs] (the page's MCQs) the part it comes from: the part sharing the most words with it, the first on a tie. */
    fun assign(qs: List<Question>, blocks: List<Block>, parts: List<IntRange>): List<Int> {
        if (parts.size <= 1) return qs.map { 0 }
        val pt = parts.map { r -> tokens(r.joinToString(" ") { text(blocks[it]) }) }
        // a word in every part tells the parts nothing apart
        val everywhere = pt.reduce { a, b -> a intersect b }
        return qs.map { q ->
            val t = tokens(listOf(q.stem, q.options.getOrNull(q.answer).orEmpty(), q.explanation).joinToString(" ")) - everywhere
            pt.indices.maxByOrNull { p -> (t intersect pt[p]).size * 1000 - p } ?: 0
        }
    }
}
