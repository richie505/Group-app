package com.appsc.prep.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import java.time.LocalDate

/** Loads the bundled notes and plan from assets ([open] reads one by name). Books are loaded lazily and cached. */
class Repository(
    private val caPackText: () -> String? = { null },
    /** "One-liners only" (ProgressStore.oneLinersOnly). On: the long PYQs that have one-liners made from them are
     *  left out (their one-liners stay). Off: every MCQ, the long PYQs with their one-liners. Applied everywhere - practice sets,
     *  section / subsection / syllabus counts, the plan, the map - so every count matches what shows. A full
     *  official paper always has all its questions ([paperQuestions]). It can be changed while the app runs: what
     *  depends on it is kept for each way ([byMode]), so switching back and forth is instant. */
    @Volatile var oneLinersOnly: Boolean = false,
    /** The downloaded video list (VideoUpdater), merged over the built-in one ([videos]). */
    private val videoListText: () -> String? = { null },
    private val open: (String) -> InputStream,
) {

    // ---- Current Affairs top-up downloaded by the app (tools/ca_topup.py publishes data/catopup/ca_update.json) ----

    /** One page's additions of a top-up round: blocks for the page titled [sub] of book 6's [row], and its MCQs. */
    private class CaAdd(val row: Int, val sub: String, val blocks: List<JsonObject>, val mcqs: JsonArray, val links: Map<String, List<String>>, val k: Int = -1)
    private class CaRound(val to: String, val label: String, val adds: List<CaAdd>)

    /**
     * The rounds of the downloaded pack that are newer than the notes built into this app (edition.json "caIso").
     * A pack that cannot be read is ignored: the app then shows its built-in notes.
     */
    private val caRounds: List<CaRound> by lazy {
        runCatching {
            val built = (edition?.get("caIso") as? JsonPrimitive)?.content ?: return@runCatching emptyList()
            val text = caPackText() ?: return@runCatching emptyList()
            Json.parseToJsonElement(text).jsonObject["rounds"]!!.jsonArray.map { r ->
                CaRound(r.str("to"), r.str("label"), r.jsonObject["adds"]!!.jsonArray.map { a ->
                    CaAdd(
                        a.intOr("row", -1), a.str("sub"), a.jsonObject["b"]!!.jsonArray.map { it.jsonObject },
                        (a.jsonObject["mcqs"] as? JsonArray) ?: JsonArray(emptyList()),
                        (a.jsonObject["links"] as? JsonObject)?.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } } ?: emptyMap(),
                        a.intOr("k", -1),
                    )
                })
            }.filter { it.to > built && it.to.length == 10 }.sortedBy { it.to }
        }.getOrDefault(emptyList())
    }

    /** The titles of each row's pages once the downloaded rounds are in: the built-in ones, then the new pages. */
    private fun caTitles(row: Int, builtIn: List<String>): List<String> {
        val t = builtIn.toMutableList()
        for (r in caRounds) for (a in r.adds) if (a.row == row && a.sub !in t) t += a.sub
        return t
    }

    private fun withCa(book: Book): Book {
        if (book.id != 6 || caRounds.isEmpty()) return book
        return runCatching {
            val rows = book.rows.toMutableList()
            for (r in caRounds) for (a in r.adds) {
                val row = rows.getOrNull(a.row) ?: continue
                val blocks = a.blocks.map(::parseBlock)
                val k = row.secs.indexOfFirst { it.title == a.sub }
                val secs = if (k >= 0) row.secs.mapIndexed { i, s -> if (i == k) s.copy(blocks = s.blocks + blocks) else s }
                else row.secs + Subsection(a.sub, emptyList(), 1, blocks, universal = false)
                rows[a.row] = row.copy(secs = secs)
            }
            book.copy(rows = rows)
        }.getOrDefault(book)
    }

    private fun withCa(m: BookMcq, bookId: Int): BookMcq {
        if (bookId != 6 || caRounds.isEmpty()) return m
        return runCatching {
            val rows = m.rows.toMutableMap()
            val subs = m.subs.toMutableMap()
            val builtIn = HashMap<Int, List<String>>()
            val have = m.rows.values.flatten().mapTo(HashSet()) { it.id }
            for (r in caRounds) for (a in r.adds) {
                if (a.mcqs.isEmpty()) continue
                val titles = caTitles(a.row, builtIn.getOrPut(a.row) { caBuiltInTitles(a.row) ?: return@runCatching m })
                val k = titles.indexOf(a.sub)
                val qs = parseMcq(kotlinx.serialization.json.buildJsonObject { put("rows", kotlinx.serialization.json.buildJsonObject { put(a.row.toString(), a.mcqs) }) }, 6)
                    .rows[a.row].orEmpty().filter { have.add(it.id) }
                rows[a.row] = rows[a.row].orEmpty() + qs
                subs[a.row] = subs[a.row].orEmpty() + List(qs.size) { k }
            }
            BookMcq(rows, m.units, subs)
        }.getOrDefault(m)
    }

    /** The built-in page titles of a Current Affairs row, read once from book6.json (only when a pack is in). */
    private val caBookTitles: Map<Int, List<String>> by lazy {
        runCatching {
            var i = 0
            buildMap {
                readJson("book6.json").jsonObject["units"]!!.jsonArray.forEach { u ->
                    u.jsonObject["rows"]!!.jsonArray.forEach { r -> put(i++, r.jsonObject["secs"]!!.jsonArray.map { it.str("t") }) }
                }
            }
        }.getOrDefault(emptyMap())
    }
    private fun caBuiltInTitles(row: Int): List<String>? = caBookTitles[row]

    private fun withCa(index: List<BookInfo>): List<BookInfo> {
        if (caRounds.isEmpty()) return index
        return runCatching {
            index.map { b ->
                if (b.id != 6) b else b.copy(rows = b.rows.map { ri ->
                    val adds = caRounds.flatMap { it.adds }.filter { it.row == ri.index }
                    if (adds.isEmpty()) ri else ri.copy(
                        subsectionCount = caTitles(ri.index, caBuiltInTitles(ri.index) ?: return@runCatching index).size,
                        questionCount = ri.questionCount + adds.sumOf { it.mcqs.size },
                    )
                })
            }
        }.getOrDefault(index)
    }

    /** Visual notes: each topic's hand-drawn pages, downloaded on demand (assets/visual.json; none: empty). */
    /** What depends on [oneLinersOnly] (index, plan MCQs, syllabus, map ...), read once for each way. */
    private class Box(val v: Any?)
    private val modeVals = Array(2) { arrayOfNulls<Box>(8) }

    @Suppress("UNCHECKED_CAST")
    private fun <T> byMode(slot: Int, f: () -> T): T {
        val m = modeVals[if (oneLinersOnly) 1 else 0]
        m[slot]?.let { return it.v as T }
        return synchronized(m) { (m[slot] ?: Box(f()).also { m[slot] = it }).v as T }
    }

    val visual: Map<Pair<Int, Int>, VisualTopic> by lazy {
        runCatching { VisualIndex.parse(open("visual.json").bufferedReader().use { it.readText() }) }.getOrDefault(emptyMap())
    }

    val plan: Plan by lazy { parsePlan(readJson("plan.json")) }
    val index: List<BookInfo> get() = byMode(0) {
        withCa(parseIndex(readJson("index.json"))).also { books ->
            // the notes finder never shows a hidden topic (left out of Group 2)
            NotesFinder.hiddenRows = books.associate { b -> b.id to b.rows.filter { it.hidden }.map { it.index }.toSet() }
        }
    }

    /** Key terms of each notes page ("book:row:sec" -> terms), from tools/build_key_terms.py. */
    val keyTerms: Map<String, List<String>> by lazy {
        runCatching { readJson("keyterms.json").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } } }
            .getOrDefault(emptyMap())
    }

    /** Offline word meanings (WordNet) for "Meaning" on selected text. */
    val dictionary by lazy { abbreviations; Dictionary(open) }

    /** A place in the notes whose heading mentions a word. */
    data class NoteHit(val book: Int, val row: Int, val sec: Int, val title: String, val where: String)

    /** Up to [limit] notes subsections whose heading mentions [term] (whole words), headings starting with it first. */
    suspend fun findInNotes(term: String, limit: Int = 6): List<NoteHit> = withContext(Dispatchers.Default) {
        val t = term.trim()
        if (t.length < 3) return@withContext emptyList()
        // s.144 finds "Section 144", 84th amendment finds "Eighty-fourth Amendment" ...
        val re = NotesTerms.parse(t)?.regex ?: return@withContext emptyList()
        val hits = mutableListOf<Pair<Int, NoteHit>>()
        for (b in 1..6) {
            val bk = book(b)
            bk.rows.forEachIndexed { ri, r ->
                r.secs.forEachIndexed { si, s ->
                    val m = re.find(s.title) ?: return@forEachIndexed
                    hits += m.range.first to NoteHit(b, ri, si, s.title, "${bk.short} · ${r.title}")
                }
            }
        }
        hits.sortedBy { it.first }.take(limit).map { it.second }
    }

    /**
     * What the notes say about a selected term: up to [limit] lines that mention it (s.144 = Sec 144 = Section 144,
     * 84th Amendment = Eighty-fourth Amendment ... see [NotesTerms]), each cut to the sentence with it, with where
     * it is. Lines that start with the term ("84th Amendment (2001): ...") come first, then lines under a heading
     * that names it, then the rest in book order.
     */
    suspend fun notesAbout(selection: String, limit: Int = 4): Pair<String, List<Dictionary.NoteDefinition>>? =
        withContext(Dispatchers.Default) {
            val term = NotesTerms.parse(selection) ?: return@withContext null
            val all = noteLines()
            // a word of the selection that the matching lines must contain: most lines are skipped without the regex
            val key = Regex("[A-Za-z0-9]{3,}").findAll(selection).map { it.value }.maxByOrNull { it.length }
            fun scan(lines: List<NoteLine>): List<Triple<Int, Int, Dictionary.NoteDefinition>> {
                val found = mutableListOf<Triple<Int, Int, Dictionary.NoteDefinition>>() // score, order, line
                lines.forEachIndexed { order, l ->
                    val m = term.regex.find(l.text) ?: return@forEachIndexed
                    val text = sentence(l.text, m.range)
                    if (text.isBlank()) return@forEachIndexed
                    val heading = term.regex.containsMatchIn(l.heading)
                    // the line opens with the term > a heading names it > the rest; lines that only open a list last
                    val score = (if (m.range.first <= 3) 0 else 2) + (if (heading) 0 else 1) + (if (text.length < 45) 4 else 0)
                    found += Triple(score, order, Dictionary.NoteDefinition(text, l.where))
                }
                return found
            }
            // the quick pass; if the word is spelled otherwise in the notes (84th = Eighty-fourth), every line
            val found = (if (key != null) scan(all.filter { it.text.contains(key, ignoreCase = true) }) else emptyList())
                .ifEmpty { scan(all) }
            val seen = HashSet<String>()
            term.display to found.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
                .filter { seen.add(it.text.lowercase()) }.take(limit)
        }

    /** One line of the notes for [notesAbout]: its text, where it is, and its section and subsection titles. */
    class NoteLine(val text: String, val where: String, val heading: String)

    @Volatile private var lineIndex: List<NoteLine>? = null
    private val lineMutex = Mutex()

    /** Every line of the six books, read once ([warmNotes] does it when the app opens). */
    suspend fun noteLines(): List<NoteLine> = lineIndex ?: lineMutex.withLock {
        lineIndex ?: withContext(Dispatchers.Default) {
            val out = ArrayList<NoteLine>(200_000)
            for (b in 1..6) {
                val bk = book(b)
                for (r in bk.rows) for (s in r.secs) {
                    val where = "${bk.short} · ${r.title}"
                    val heading = s.title + "\n" + r.title
                    for (blk in s.blocks) {
                        val lines = when (blk) {
                            // grey "Not in your sources: ..." notes say what the notes lack: not a meaning
                            is TextBlock -> listOf(blk.runs.filterNot { it.muted && it.text.trimStart().startsWith("Not in your sources") }.joinToString("") { it.text })
                            is TableBlock -> blk.rows.map { row -> row.joinToString(" - ") { c -> c.joinToString("") { it.text } } }
                        }
                        for (line in lines) if (line.isNotBlank()) out += NoteLine(line, where, heading)
                    }
                }
            }
            out
        }.also { lineIndex = it }
    }

    /** Reads the notes in the background so the first "Meaning" lookup finds them ready. */
    suspend fun warmNotes() {
        // today's subjects' MCQs first (the day's practice opens on them), then the notes' lines
        runCatching { for (b in dayFor(LocalDate.now()).rows.map { it.book }.distinct()) mcq(b) }
        runCatching { noteLines(); dictionary }
    }

    private fun sentence(line: String, hit: IntRange): String {
        // sentence ends: ". " or "; " outside brackets, and not after an abbreviation (Art. 21, Sec. 144, Dr. X)
        val ends = mutableListOf<Int>()
        var depth = 0
        for (i in line.indices) {
            when (line[i]) {
                '(', '[' -> depth++
                ')', ']' -> depth = (depth - 1).coerceAtLeast(0)
                '.', ';' -> if (depth == 0 && i + 1 < line.length && line[i + 1] == ' ' && !abbreviationBefore(line, i)) ends += i + 1
            }
        }
        val from = (listOf(0) + ends).last { it <= hit.first }
        val to = ends.firstOrNull { it > hit.last } ?: line.length
        var t = SpeechText.withoutCitations(line.substring(from, to).trim())
        if (t.length > 320) {
            val at = t.indexOf(line.substring(hit.first, hit.last + 1)).coerceAtLeast(0)
            val a = (at - 140).coerceAtLeast(0)
            t = (if (a > 0) "…" else "") + t.substring(a, (a + 300).coerceAtMost(t.length)).trim() + (if (a + 300 < t.length) "…" else "")
        }
        return t.trimEnd(';', ' ')
    }

    private val ABBREVIATIONS = setOf(
        "art", "arts", "sec", "secs", "s", "ss", "no", "nos", "dr", "smt", "sri", "st", "vs", "v", "e.g", "i.e", "etc", "govt",
        "ltd", "cl", "para", "ch", "vol", "fig", "approx", "est", "c", "b", "d", "r", "mr", "mrs", "prof", "jr", "sr", "co",
    )

    private fun abbreviationBefore(line: String, dot: Int): Boolean {
        if (line[dot] != '.') return false
        val word = line.substring(0, dot).takeLastWhile { it.isLetter() || it == '.' }.lowercase()
        // initials such as "M.S. Gore", "T.K. Oommen"
        return word in ABBREVIATIONS || (word.length == 1 && line[dot - 1].isUpperCase())
    }

    /** Short forms the notes define (tools/build_abbreviations.py), for read-aloud. */
    val abbreviations: Map<String, List<String>> by lazy {
        runCatching {
            readJson("abbr.json").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } }
        }.getOrDefault(emptyMap()).also { SpeechText.fromNotes = it }
    }

    /**
     * Subsections merged or renumbered when repeated topics were merged (tools/merge_topics.py):
     * old "book:row:sec" -> new id, for [ProgressStore.migrate].
     */
    val idMoves: IdMoves by lazy {
        runCatching {
            val o = readJson("moved.json").jsonObject
            IdMoves(
                o.str("v"), o["m"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content }, o.strList("g").toSet(),
                (o["r"] as? JsonObject)?.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } } ?: emptyMap(),
                (o["x"] as? JsonObject)?.mapValues { (_, m) ->
                    m.jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } }
                } ?: emptyMap(),
            )
        }.getOrDefault(IdMoves("", emptyMap(), emptySet()))
    }

    /** APPSC Complete <-> One-liners: an MCQ id of the other app -> this app's (tools/build_mcq_links.py). */
    val mcqLinks: Map<String, List<String>> by lazy {
        runCatching { readJson("mcqlinks.json").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } } }
            .getOrDefault(emptyMap())
    }

    /**
     * An own MCQ -> the notes lines that state its answer, checked one by one (tools/notelink.py):
     * "book:row:sec:block" or "book:row:sec:block.tableRow". The book icon shows these instead of a guess.
     */
    /** The latest papers' worked solutions (solved.json, tools/solved_asset.py): method, tricks, steps, key words, fact. */
    val solved: Map<String, Solved> by lazy {
        runCatching { parseSolved(readJson("solved.json")) }.getOrDefault(emptyMap())
    }

    private fun parseSolved(root: JsonElement): Map<String, Solved> = root.jsonObject.mapValues { (_, v) ->
        val o = v.jsonObject
        Solved(
            method = (o["m"] as? JsonPrimitive)?.content ?: "",
            tricks = (o["t"] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList(),
            steps = (o["s"] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList(),
            keys = (o["k"] as? JsonArray)?.map { k -> k.jsonArray.let { it[0].jsonPrimitive.content to (it.getOrNull(1)?.jsonPrimitive?.content ?: "") } } ?: emptyList(),
            fact = (o["f"] as? JsonPrimitive)?.content ?: "",
        )
    }

    /** the last few shards of worked solutions read ([solvedFor]) */
    private val solvedShards = object : LinkedHashMap<Int, Map<String, Solved>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Map<String, Solved>>?) = size > 6
    }
    private val hasSolvedShards: Boolean by lazy { runCatching { open("solved/000.json").close() }.isSuccess }

    /**
     * A question's worked solution. Group 2 ships them as 128 small files (assets/solved/NNN.json,
     * tools/solved_shard.py) read on demand, off the main thread: its 45,000 solutions in one 17 MB file closed
     * the app when they were all loaded at once. Other editions still read their small solved.json.
     */
    suspend fun solvedFor(id: String): Solved? {
        if (!hasSolvedShards) return withContext(Dispatchers.IO) { solved[id] }
        val n = id.sumOf { it.code } % 128
        synchronized(solvedShards) { solvedShards[n] }?.let { return it[id] }
        val part = withContext(Dispatchers.IO) {
            runCatching { parseSolved(readJson("solved/%03d.json".format(n))) }.getOrDefault(emptyMap())
        }
        synchronized(solvedShards) { solvedShards[n] = part }
        return part[id]
    }

    val noteLinks: Map<String, List<String>> by lazy {
        runCatching { readJson("notelinks.json").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } } }
            .getOrDefault(emptyMap()).let { base -> if (caRounds.isEmpty()) base else base + caRounds.flatMap { r -> r.adds.flatMap { it.links.entries } }.associate { it.key to it.value } }
    }

    val noteMoves: NoteMoves by lazy {
        runCatching {
            NoteMoves(
                readJson("notemoves.json").jsonArray.map { r ->
                    r.str("id") to r.jsonObject["m"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content }
                },
            )
        }.getOrDefault(NoteMoves(emptyList()))
    }

    /** Short forms checked against the notes (tools/build_acronyms.py), for full forms and read-aloud. */
    val checkedAcronyms: Map<String, List<Pair<String, List<String>>>> by lazy {
        runCatching {
            readJson("acronyms.json").jsonObject.mapValues { (_, v) ->
                v.jsonArray.map { s -> s.jsonArray[0].jsonPrimitive.content to s.jsonArray[1].jsonArray.map { it.jsonPrimitive.content } }
            }
        }.getOrDefault(emptyMap()).also { SpeechText.checked = it }
    }

    /**
     * The revision edition (APPSC Revision) ships edition.json and rev{n}.json: for every page of the notes, the
     * facts its MCQs test (tools/build_revision_mcq.py). Its pages are read from those.
     */
    private val edition: JsonObject? by lazy { runCatching { readJson("edition.json").jsonObject }.getOrNull() }

    val revision: Boolean by lazy { edition != null && (edition!!["edition"] as? JsonPrimitive)?.content !in setOf("complete", "oneliner", "reader") }

    /** APPSC Reader: the full notes for reading only (no MCQs), with simple meanings (simple.json) and markers. */
    /** Group 2: the day the Current Affairs notes cover up to ("4 Dec 2026"; tools/ca_topup.py moves it), or null. */
    val caUpTo: String? by lazy { caRounds.lastOrNull()?.label ?: (edition?.get("caUpTo") as? JsonPrimitive)?.content }
    /** One update of the Current Affairs notes: its dates ("15 Nov - 4 Dec 2026"), the pages it added to (row, page,
     *  "Section › Page") and, for a downloaded one, the ids of its MCQs. */
    data class CaUpdate(val label: String, val end: java.time.LocalDate?, val pages: List<Triple<Int, Int, String>>, val mcqIds: Set<String>)

    private val CA_HEAD = Regex("""^Update:\s*(.+)$""")
    private val CA_MONTHS = mapOf("jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6, "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12)

    /** "15 Nov - 4 Dec 2026" -> 4 Dec 2026 (the last day of the span). */
    private fun caEnd(label: String): java.time.LocalDate? = runCatching {
        val m = Regex("""(\d{1,2})\s+([A-Za-z]{3})[a-z]*\.?\s+(\d{4})\s*$""").find(label.trim())!!
        java.time.LocalDate.of(m.groupValues[3].toInt(), CA_MONTHS[m.groupValues[2].lowercase()]!!, m.groupValues[1].toInt())
    }.getOrNull()

    /**
     * Every update of the Current Affairs notes, newest first: the list built into the app (edition.json "caUpdates",
     * kept by tools/ca_topup.py) and the downloaded rounds. Small: no notes or MCQs are read for it.
     */
    suspend fun caUpdates(): List<CaUpdate> = runCatching {
        if (caUpTo == null) return@runCatching emptyList<CaUpdate>()
        val built = (edition?.get("caUpdates") as? JsonArray)?.map { u ->
            val label = u.str("label")
            CaUpdate(label, caEnd(label), u.jsonObject["pages"]!!.jsonArray.map { p ->
                val a = p.jsonArray
                Triple(a[0].jsonPrimitive.int, a[1].jsonPrimitive.int, a[2].jsonPrimitive.content)
            }, u.strList("ids").toSet())
        }.orEmpty()
        val downloaded = caRounds.map { r ->
            val label = r.adds.firstNotNullOfOrNull { a ->
                a.blocks.firstOrNull { (it["k"] as? JsonPrimitive)?.content == "h" }?.let { h ->
                    CA_HEAD.find(runs(h["x"]).joinToString("") { it.text }.trim())?.groupValues?.get(1)?.trim()
                }
            } ?: r.label
            CaUpdate(label, caEnd(label) ?: runCatching { java.time.LocalDate.parse(r.to) }.getOrNull(), r.adds.map { a ->
                val k = a.k.takeIf { it >= 0 } ?: caTitles(a.row, caBuiltInTitles(a.row) ?: emptyList()).indexOf(a.sub)
                Triple(a.row, k, (index.getOrNull(5)?.rows?.getOrNull(a.row)?.title ?: "").substringBefore(" - ").trim() + " › " + a.sub)
            }, r.adds.flatMap { a -> a.mcqs.map { q -> q.str("id") } }.toSet())
        }
        (built + downloaded).sortedByDescending { it.end ?: java.time.LocalDate.MIN }
    }.getOrDefault(emptyList())

    /** The MCQs of an update (read only when it is practised). */
    suspend fun caUpdateMcqs(u: CaUpdate): List<Question> = mcq(6).rows.values.flatten().filter { it.id in u.mcqIds }

    /** True when news downloaded after this app was built is in the notes. */
    val caDownloaded: Boolean get() = caRounds.isNotEmpty()

    val reader: Boolean by lazy { (edition?.get("edition") as? JsonPrimitive)?.content == "reader" }

    /** APPSC Complete (the three apps in one) or APPSC One-liners (its MCQs as one-liners): the MCQs tab and due MCQs. */
    val complete: Boolean by lazy { (edition?.get("edition") as? JsonPrimitive)?.content in setOf("complete", "oneliner") }

    /** The Slides editions: the notes are the topic's lecture slides, lec/<this>/<book>/<row>.html ("g1" / "g2"); null elsewhere. */
    val slides: String? by lazy { (edition?.get("slides") as? JsonPrimitive)?.content }

    /** APPSC One-liners: every MCQ one line, four short options, no explanation. */
    val oneliner: Boolean by lazy { (edition?.get("edition") as? JsonPrimitive)?.content == "oneliner" }

    /** APPSC Complete: each plan day's MCQ ids (planmcq.json, tools/build_plan_mcq.py); empty elsewhere. */
    val planMcqs: DueMcqs.PlanMcqs get() = byMode(1) {
        val ids = runCatching { readJson("planmcq.json").jsonArray.map { d -> d.jsonArray.map { it.jsonPrimitive.content } } }.getOrDefault(emptyList())
        val skip = skipped
        DueMcqs.PlanMcqs(plan.days.zip(if (skip.isEmpty()) ids else ids.map { d -> d.filter { it !in skip } }))
    }

    /**
     * Every MCQ id with its notes page ("book:row:sub"), in the order of the books (topic, then subsection): practice
     * follows the notes, not a plan. Read once, ids only.
     */
    val notesOrder: List<Pair<String, String>> get() = byMode(2) { val s = skipped; if (s.isEmpty()) notesOrderAll else notesOrderAll.filter { it.first !in s } }

    private val notesOrderAll: List<Pair<String, String>> by lazy {
        runCatching {
            index.flatMap { b ->
                val o = readJson("mcq${b.id}.json").jsonObject
                val rows = o["rows"]!!.jsonObject
                val subs = (o["subs"] as? JsonObject)
                rows.entries.sortedBy { it.key.toInt() }.flatMap { (r, qs) ->
                    val sb = subs?.get(r)?.jsonArray?.map { it.jsonPrimitive.int }
                    qs.jsonArray.mapIndexed { i, q -> q.jsonObject["id"]!!.jsonPrimitive.content to "${b.id}:$r:${sb?.getOrNull(i) ?: -1}" }
                }
            }
        }.getOrDefault(emptyList())
    }

    /** APPSC Complete: every MCQ id in this app (all of them are on a plan day); empty elsewhere. */
    /** PYQs kept as asked that have one-liners made from them (ids "<id>~o1" ...): hidden with "One-liners only". */
    val longPyqs: Set<String> by lazy { ol.orig }

    /** The one-liners made from MCQs (ids "<id>~oN"). */
    val madeOneLiners: Set<String> by lazy { ol.made }

    /** oneliners.json (tools/build_oneliners.py): what each way leaves out, and how many per section / syllabus line. */
    private class OneLiners(val orig: Set<String>, val made: Set<String>, val c: Map<String, Map<String, Int>>) {
        fun n(k: String, key: String) = c[k]?.get(key) ?: 0
    }
    private val ol: OneLiners by lazy {
        runCatching {
            val o = readJson("oneliners.json").jsonObject
            fun ids(k: String) = o[k]!!.jsonArray.map { it.jsonPrimitive.content }.toHashSet()
            OneLiners(ids("orig"), ids("made"), listOf("rowsO", "rowsM", "leavesO", "leavesOP", "leavesM").associateWith { k ->
                o[k]?.jsonObject?.mapValues { it.value.jsonPrimitive.int }.orEmpty()
            })
        }.getOrDefault(OneLiners(emptySet(), emptySet(), emptyMap()))
    }

    /** What this way of practising leaves out: the long PYQs (one-liners on), nothing (off). */
    val skipped: Set<String> get() = if (oneLinersOnly) ol.orig else emptySet()

    val planIds: Set<String> get() = byMode(3) { planMcqs.days.flatMap { it.second }.toHashSet() }

    /** Name of this edition: "APPSC Prep", "APPSC Revision" or "APPSC Complete" (edition.json). */
    val appName: String get() = (edition?.get("name") as? JsonPrimitive)?.content ?: "APPSC Prep"

    /** APPSC Complete: the Notes tab's Group 1 / Group 2 blocks (tools/build_exams.py); empty in the other apps. */
    /** The sections of an exam subject's list in their order, each once, hidden topics left out (Next / Previous). */
    fun listRows(ctx: Pair<Int, Int>): List<Pair<Int, Int>> =
        exams.getOrNull(ctx.first)?.subjects?.getOrNull(ctx.second)?.groups.orEmpty()
            .flatMap { it.rows }.distinct().filter { (b, r) -> rowInfo(b, r)?.hidden != true }

    val exams: List<Exam> by lazy {
        runCatching {
            readJson("exams.json").jsonArray.map { e ->
                val o = e.jsonObject
                Exam(o.str("title"), o.str("sub"), o["subjects"]!!.jsonArray.map { sj ->
                    val so = sj.jsonObject
                    ExamSubject(so.str("title"), so.str("sub"), so["groups"]!!.jsonArray.map { g ->
                        val go = g.jsonObject
                        val pair = { x: JsonElement -> x.jsonArray[0].jsonPrimitive.int to x.jsonArray[1].jsonPrimitive.int }
                        ExamGroup(go.str("title"), go.str("code"), go["rows"]!!.jsonArray.map(pair),
                            (go["see"] as? JsonArray)?.map(pair) ?: emptyList())
                    })
                })
            }
        }.getOrDefault(emptyList())
    }

    /** Group 2: the official syllabus tree and the full real papers (syllabus.json); null in the other apps. */
    val syllabus: Syllabus? get() = byMode(4) {
        runCatching {
            val o = readJson("syllabus.json").jsonObject
            Syllabus(
                o.str("source"),
                o["subjects"]!!.jsonArray.map { s ->
                    SylSubject(s.str("code"), s.str("stage"), s.str("paper"), s.str("title"), s.intOr("marks"),
                        s.jsonObject["units"]!!.jsonArray.map { u ->
                            SylUnit(u.str("code"), u.str("title"), u.jsonObject["phrases"]!!.jsonArray.map { p ->
                                SylPhrase(p.str("code"), p.str("text"), p.jsonObject["leaves"]!!.jsonArray.map { l ->
                                    SylLeaf(
                                        l.str("code"), l.str("text"), p.str("text"),
                                        l.jsonObject["rows"]!!.jsonArray.map { x -> x.jsonArray[0].jsonPrimitive.int to x.jsonArray[1].jsonPrimitive.int },
                                        l.intOr("q") - (if (oneLinersOnly) ol.n("leavesO", l.str("code")) else 0),
                                        l.intOr("pyq") - (if (oneLinersOnly) ol.n("leavesOP", l.str("code")) else 0), l.intOr("g2"),
                                        l.jsonObject["years"]?.jsonArray?.map { it.jsonPrimitive.int } ?: emptyList(), l.str("pri"),
                                    )
                                })
                            })
                        })
                },
                o["papers"]?.jsonArray?.map { p -> RealPaper(p.str("id"), p.str("name"), p.str("stage"), p.strList("ids")) } ?: emptyList(),
            )
        }.getOrNull()
    }

    /** Group 2: every MCQ's id -> its official leaf (read once from all the books). */
    suspend fun leafOf(): Map<String, String> = leafMap ?: index.flatMap { b -> mcqWhere(b.id) { true } }
        .associate { it.id to it.leaf }.also { leafMap = it }
    @Volatile private var leafMap: Map<String, String>? = null

    /** the notes of the books opened last (at most 3 kept; the least recently used is dropped) */
    private val books: MutableMap<Int, Book> = java.util.Collections.synchronizedMap(object : LinkedHashMap<Int, Book>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Book>?) = size > 3
    })
    private val mutex = Mutex()

    /**
     * APPSC Complete: the notes written from the MCQs (mbook*.json, the active notes) instead of the full notes
     * (book*.json, kept whole: switch back at any time). Same pages and ids, so progress and links stay.
     */
    @Volatile var mcqNotes = false
        set(v) {
            if (field == v) return
            field = v
            books.clear()
            lineIndex = null
            NotesFinder.clear()
        }

    /** APPSC Complete: each statement MCQ's id -> the one-fact MCQs it was made from (merged.json). */
    val merged: Map<String, List<String>> by lazy {
        runCatching {
            readJson("merged.json").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } }
        }.getOrDefault(emptyMap())
    }

    /** APPSC Complete: a 3-statement MCQ taken apart again -> its one-fact MCQs (unmerged.json). */
    val unmerged: Map<String, List<String>> by lazy {
        runCatching {
            readJson("unmerged.json").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.content } }
        }.getOrDefault(emptyMap())
    }

    /** APPSC Complete: the ids of the pages with nothing for the MCQs, in the MCQ notes or the full notes (empty.json). */
    fun emptyPages(mcq: Boolean): Set<String> = runCatching {
        val o = readJson("empty.json").jsonObject[if (mcq && hasMcqNotes) "mcq" else "full"]!!.jsonArray
        o.map { it.jsonPrimitive.content }.toSet()
    }.getOrDefault(emptySet())

    val hasMcqNotes: Boolean by lazy { runCatching { open("mbook1.json").close(); true }.getOrDefault(false) }

    suspend fun book(id: Int): Book = mutex.withLock {
        books[id] ?: withContext(Dispatchers.IO) {
            withCa(parseBook(readJson(if (revision) "rev$id.json" else if (mcqNotes && hasMcqNotes) "mbook$id.json" else "book$id.json")))
        }.also { books[id] = it }
    }

    fun cachedBook(id: Int): Book? = books[id]


    /**
     * The MCQs of the books used last: at most [MCQ_BOOKS] are kept (a book's MCQs take tens of MB), the least
     * recently used one is dropped. Screens hold their own reference while they show a book.
     */
    private companion object { const val MCQ_BOOKS = 2 }

    private val mcqs: MutableMap<Int, BookMcq> = java.util.Collections.synchronizedMap(object : LinkedHashMap<Int, BookMcq>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, BookMcq>?) = size > MCQ_BOOKS
    })

    suspend fun mcq(id: Int): BookMcq = mutex.withLock {
        val k = mcqKey(id)
        // one-liners on: made from the book already read for "off" when there is one (no second read)
        mcqs[k] ?: (if (oneLinersOnly) mcqs[id]?.let { without(it, skipped) } else null)?.also { mcqs[k] = it }
            ?: withContext(Dispatchers.IO) { readMcq(id) }.also { mcqs[k] = it }
    }

    fun cachedMcq(id: Int): BookMcq? = mcqs[mcqKey(id)]

    /** A book's MCQs are kept apart for each way of practising ([oneLinersOnly]). */
    private fun mcqKey(id: Int) = if (oneLinersOnly) id + 100 else id

    /**
     * Reads mcq<id>.json as a stream, question by question: the file (up to 20 MB) is never held as one string or
     * as a JSON tree, so opening a book's MCQs needs only the memory of the questions themselves.
     */
    private fun readMcq(id: Int): BookMcq = withCa(McqStream.read(open("mcq$id.json"), id), id).let { val s = skipped; if (s.isEmpty()) it else without(it, s) }

    /** A book's MCQs without [skip] (rows, their subsections in step, units). */
    internal fun without(b: BookMcq, skip: Set<String>): BookMcq {
        val rows = HashMap<Int, List<Question>>(); val subs = HashMap<Int, List<Int>>()
        b.rows.forEach { (r, qs) ->
            val s = b.subs[r]
            val keep = qs.indices.filter { qs[it].id !in skip }
            rows[r] = keep.map { qs[it] }
            if (s != null) subs[r] = keep.map { s.getOrElse(it) { -1 } }
        }
        return BookMcq(rows, b.units.mapValues { (_, qs) -> qs.filter { it.id !in skip } }, subs)
    }

    /** A full official paper's questions in its order, every one of them (also with "One-liners only"). */
    suspend fun paperQuestions(ids: List<String>): List<Question> {
        val want = ids.toHashSet()
        val got = HashMap<String, Question>()
        for (b in index) {
            withContext(Dispatchers.IO) { withCa(McqStream.read(open("mcq${b.id}.json"), b.id), b.id) }.rows.values.flatten()
                .forEach { if (it.id in want) got[it.id] = it }
        }
        return ids.mapNotNull { got[it] }
    }

    /**
     * A book's section MCQs that pass [keep]. A book not loaded yet is read and dropped again, not kept, so going
     * through every book holds one book's MCQs at a time.
     */
    suspend fun mcqWhere(id: Int, keep: (Question) -> Boolean): List<Question> {
        val book = mutex.withLock { mcqs[mcqKey(id)] } ?: withContext(Dispatchers.IO) { readMcq(id) }
        return book.rows.values.flatten().filter(keep)
    }

    /** Group 2: the trap words of the decoded APPSC PYQs (question id -> traps; tools/build_trapmarks.py). Empty elsewhere. */
    val trapMarks: Map<String, McqMarks.Decoded> by lazy {
        runCatching {
            readJson("trapmarks.json").jsonObject.mapValues { (_, v) ->
                val o = v.jsonObject
                fun list(k: String) = o[k]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
                McqMarks.Decoded(list("t"), list("q"), o["st"]?.jsonArray?.map { st -> st.jsonArray.map { it.jsonPrimitive.content } }.orEmpty(), noTruth = o["nt"] != null)
            }
        }.getOrDefault(emptyMap())
    }

    /** Group 2: each section's short revision notes ("book:row" -> blocks; tools/revnotes.py asset). Empty elsewhere. */
    val shortNotes: Map<String, List<Block>> by lazy {
        runCatching { readJson("revnotes.json").jsonObject.mapValues { (_, v) -> v.jsonArray.map { parseBlock(it.jsonObject) } } }
            .getOrDefault(emptyMap())
    }

    /** Current Affairs (book 6): the news downloaded since the app was built for row [row], each with its page's title. */
    fun caAddedBlocks(row: Int): List<Block> = runCatching {
        caRounds.flatMap { r -> r.adds.filter { it.row == row } }.flatMap { a ->
            listOf<Block>(TextBlock('h', listOf(Run(a.sub, 0)))) + a.blocks.map { parseBlock(it) }.filterNot { b ->
                b is TextBlock && b.kind == 'h' && b.runs.joinToString("") { it.text }.trim().startsWith("Update:")
            }.let { listOf<Block>(TextBlock('n', listOf(Run("New: " + (caRounds.first { r -> a in r.adds }.label), 0)))) + it }
        }
    }.getOrDefault(emptyList())

    /** Every section MCQ's id by book, and the ids with no official key: read once (book by book), then kept. */
    @Volatile private var idCache: Pair<Map<Int, List<String>>, Set<String>>? = null
    suspend fun mcqIds(): Pair<Map<Int, List<String>>, Set<String>> {
        idCache?.let { return it }
        val unscored = HashSet<String>()
        val byBook = LinkedHashMap<Int, List<String>>()
        for (b in index) byBook[b.id] = mcqWhere(b.id) { if (!it.scored) unscored.add(it.id); true }.map { it.id }.distinct()
        return (byBook to unscored).also { idCache = it }
    }

    /** Group 2: the Map tab's data (map.json, tools/map_build.py); null in the other apps. */
    /** maps drawn under map-based questions (qmaps.json), by question id */
    val questionMaps: Map<String, QuestionMap> by lazy { runCatching { QuestionMap.parse(readJson("qmaps.json")) }.getOrNull().orEmpty() }
    val mapData: MapData? get() = byMode(5) { runCatching { MapData.parse(readJson("map.json"), runCatching { readJson("atlas.json") }.getOrNull(), skipped) }.getOrNull() }


    /** Whether this app has a Map tab (checked without reading the map). */
    /** Explainer videos of notes pages (videos.json: "book:row:sub" -> "asset:video/<id>.mp4" or a link; tools/video). */
    val videos: Map<String, String> by lazy {
        fun parse(e: JsonElement) = e.jsonObject.mapValues { it.value.jsonPrimitive.content }
        val built = runCatching { parse(readJson("videos.json")) }.getOrDefault(emptyMap())
        val more = runCatching { videoListText()?.let { parse(Json.parseToJsonElement(it)) } }.getOrNull().orEmpty()
        built + more
    }

    val hasMap: Boolean by lazy { runCatching { open("map.json").close(); true }.getOrDefault(false) }

    /** APPSC Complete: extra copies of the same MCQ (tools/dup_report.py), left out of daily sessions. */
    val duplicates: Set<String> by lazy {
        runCatching { readJson("dups.json").jsonObject.keys }.getOrDefault(emptySet())
    }

    fun rowInfo(book: Int, row: Int): RowInfo? = index.getOrNull(book - 1)?.rows?.getOrNull(row)

    /** The plan's priority / past-paper figure for a notes row, if the plan lists it. */
    val planRowByRef: Map<Pair<Int, Int>, PlanRow> by lazy {
        buildMap { plan.days.forEach { d -> d.rows.forEach { r -> putIfAbsent(r.book to r.row, r) } } }
    }

    /** Index of the plan day for a date (clamped to the plan). */
    fun dayFor(date: LocalDate): PlanDay {
        val days = plan.days
        return days.firstOrNull { it.date == date }
            ?: if (date.isBefore(days.first().date)) days.first() else days.last()
    }

    private fun readJson(name: String): JsonElement =
        open(name).bufferedReader().use { Json.parseToJsonElement(it.readText()) }

    // ---- parsing ----

    private fun JsonElement.str(key: String): String =
        (this.jsonObject[key] as? JsonPrimitive)?.content ?: ""

    private fun JsonElement.intOr(key: String, def: Int = 0): Int =
        (this.jsonObject[key] as? JsonPrimitive)?.content?.toIntOrNull() ?: def

    private fun JsonElement.strList(key: String): List<String> =
        (this.jsonObject[key] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()

    private fun runs(e: JsonElement?): List<Run> = when (e) {
        null -> emptyList()
        is JsonPrimitive -> listOf(Run(e.content, 0))
        is JsonArray -> e.map { r ->
            val a = r.jsonArray
            Run(a[0].jsonPrimitive.content, a[1].jsonPrimitive.int)
        }
        else -> emptyList()
    }

    private fun parseBook(root: JsonElement): Book {
        val id = root.intOr("id")
        abbreviations // short forms the notes define, for the full forms added to the text
        checkedAcronyms
        val units = mutableListOf<NoteUnit>()
        val rows = mutableListOf<NoteRow>()
        root.jsonObject["units"]!!.jsonArray.forEachIndexed { ui, u ->
            units += NoteUnit(u.str("code"), u.str("title"))
            u.jsonObject["rows"]!!.jsonArray.forEach { r ->
                val secs = r.jsonObject["secs"]!!.jsonArray.map { s ->
                    Subsection(
                        title = s.str("t"),
                        badges = s.strList("badges").let { b -> if (hasMcqNotes) b - "Full notes" else b },
                        page = s.intOr("p"),
                        blocks = s.jsonObject["b"]!!.jsonArray.map { b -> parseBlock(b.jsonObject) }.let { plain ->
                            // full forms are extras: if they fail on a phone, show the page without them
                            try {
                                Acronyms.annotate(plain, id, context = r.str("title") + " " + s.str("t"))
                            } catch (e: Exception) {
                                if (SpeechText.strict) throw e
                                plain
                            }
                        },
                        universal = s.jsonObject.containsKey("u"),
                        coveredIn = (s.jsonObject["cov"] as? JsonArray)?.map { c -> c.jsonArray.map { it.jsonPrimitive.int } } ?: emptyList(),
                        map = (s.jsonObject["m"] as? JsonArray)?.map { mapNode(it.jsonObject) } ?: emptyList(),
                        // APPSC Complete: a topic's boxes and its full-notes pages are one list of subsections
                        full = s.jsonObject.containsKey("f") && !hasMcqNotes,
                        group = (s.jsonObject["g"] as? JsonPrimitive)?.content ?: "",
                        empty = s.jsonObject["b"]!!.jsonArray.let { b ->
                            b.size == 1 && b[0].jsonObject["k"]?.jsonPrimitive?.content == "n" &&
                                (b[0].jsonObject["x"] as? JsonArray)?.firstOrNull()?.jsonArray?.firstOrNull()?.jsonPrimitive?.content?.startsWith("No MCQ") == true
                        },
                    )
                }
                rows += NoteRow(
                    book = id, index = rows.size, unitIndex = ui,
                    codes = r.strList("codes"), tag = r.str("tag"), title = r.str("title"),
                    sub = r.strList("sub"), pyq = r.str("pyq"), p1 = r.intOr("p1"), p2 = r.intOr("p2"),
                    secs = secs, sources = r.strList("src"),
                    see = (r.jsonObject["see"] as? JsonArray)?.map { runs(it) } ?: emptyList(),
                )
            }
        }
        return Book(id, root.str("title"), root.str("short"), root.intOr("pages"), units, rows)
    }

    private fun mapNode(o: JsonObject): MapNode = MapNode(
        runs = runs(o["x"]),
        kind = (o["k"] as? JsonPrimitive)?.content?.firstOrNull() ?: 'b',
        children = (o["c"] as? JsonArray)?.map { mapNode(it.jsonObject) } ?: emptyList(),
    )

    private fun parseBlock(b: JsonObject): Block {
        val kind = (b["k"] as JsonPrimitive).content
        return if (kind == "t") {
            TableBlock(
                head = b["h"]!!.jsonArray.map { runs(it) },
                rows = b["r"]!!.jsonArray.map { row -> row.jsonArray.map { runs(it) } },
            )
        } else {
            TextBlock(kind.first(), runs(b["x"]))
        }
    }

    /** the tree parser the stream reader ([McqStream]) replaced; kept to check the two agree (tests) */
    internal fun parseMcqTree(id: Int): BookMcq = parseMcq(readJson("mcq$id.json"), id)

    private fun parseMcq(root: JsonElement, book: Int): BookMcq {
        fun list(e: JsonElement): List<Question> = e.jsonArray.map { q ->
            val o = q.jsonObject
            val kind = (o["k"] as? JsonPrimitive)?.content?.firstOrNull() ?: 's'
            Question(
                id = q.str("id"),
                stem = q.str("s"),
                table = (o["t"] as? JsonArray)?.map { r -> r.jsonArray.map { it.jsonPrimitive.content } } ?: emptyList(),
                options = q.strList("o"),
                // flashcards: option 0 = "knew it", so a self-grade is checked like any answer
                answer = if (kind == 'f') 0 else q.intOr("a", -1),
                source = q.str("src"),
                appsc = o.containsKey("ap"),
                explanation = q.str("x"),
                notes = q.strList("n"),
                kind = kind,
                answerText = q.str("at"),
                cancelled = o.containsKey("cx"),
                book = book,
                technique = q.str("tq"),
                solution = q.strList("xs"),
                extra = q.strList("xa"),
                tags = q.strList("tg"),
                leaf = q.str("lf"),
                tier = q.str("rl"),
            )
        }
        fun map(key: String): Map<Int, List<Question>> =
            (root.jsonObject[key] as? JsonObject)?.entries?.associate { (k, v) -> k.toInt() to list(v) } ?: emptyMap()
        val subs = (root.jsonObject["subs"] as? JsonObject)?.entries
            ?.associate { (k, v) -> k.toInt() to v.jsonArray.map { it.jsonPrimitive.int } } ?: emptyMap()
        return BookMcq(map("rows"), map("units"), subs)
    }

    private fun parseIndex(root: JsonElement): List<BookInfo> =
        root.jsonObject["books"]!!.jsonArray.map { b ->
            val id = b.intOr("id")
            BookInfo(
                id = id, title = b.str("title"), short = b.str("short"), pages = b.intOr("pages"),
                units = b.jsonObject["units"]!!.jsonArray.map { NoteUnit(it.str("code"), it.str("title")) },
                rows = b.jsonObject["rows"]!!.jsonArray.mapIndexed { i, r ->
                    RowInfo(
                        book = id, index = i, unitIndex = r.intOr("u"), codes = r.strList("codes"),
                        title = r.str("title"), tag = r.str("tag"), pyq = r.str("pyq"),
                        p1 = r.intOr("p1"), p2 = r.intOr("p2"), subsectionCount = r.intOr("n"),
                        questionCount = r.intOr("q") - (if (oneLinersOnly) ol.n("rowsO", "$id:$i") else 0),
                        hidden = (r.jsonObject["hide"] as? JsonPrimitive)?.booleanOrNull == true,
                    )
                },
                unitQuestions = (b.jsonObject["uq"] as? JsonObject)?.entries
                    ?.associate { (k, v) -> k.toInt() to v.jsonPrimitive.int } ?: emptyMap(),
            )
        }

    private fun parsePlan(root: JsonElement): Plan {
        val days = root.jsonObject["days"]!!.jsonArray.map { d ->
            PlanDay(
                n = d.intOr("n"),
                date = LocalDate.parse(d.str("date")),
                dow = d.str("dow"),
                phase = d.str("phase"),
                focus = d.str("focus"),
                brief = d.strList("brief"),
                left = d.str("left"),
                type = d.str("type"),
                rows = d.jsonObject["rows"]!!.jsonArray.mapNotNull { r ->
                    val ref = r.jsonObject["ref"] as? JsonArray ?: return@mapNotNull null
                    PlanRow(
                        codes = r.strList("codes"), topic = r.str("topic"), pages = r.str("p"),
                        pyq = r.str("pyq"), priority = r.str("pri"),
                        book = ref[0].jsonPrimitive.int, row = ref[1].jsonPrimitive.int,
                        share = (r.jsonObject["q"] as? JsonPrimitive)?.int ?: 20,
                    )
                },
                tasks = d.jsonObject["tasks"]!!.jsonArray.map { t ->
                    PlanTask(t.str("time"), t.str("block"), t.str("task"))
                },
            )
        }
        return Plan(
            start = LocalDate.parse(root.str("start")),
            exam = LocalDate.parse(root.str("exam")),
            examLabel = root.str("examLabel"),
            days = days,
            buffer = root.jsonObject["buffer"]!!.jsonArray.map { BufferItem(it.str("dates"), it.str("work")) },
            stages = root.jsonObject["stages"]?.jsonArray?.map { LocalDate.parse(it.str("date")) to it.str("label") } ?: emptyList(),
            spread = (root.jsonObject["spread"] as? JsonPrimitive)?.content == "true",
        )
    }
}
