package com.appsc.prep.data

import java.time.LocalDate

/**
 * A styled piece of text. [flags]: 1 = bold, 2 = italic, 4 = muted (e.g. [GK]),
 * 8 = the full form added after a short form (" (Scheduled Tribes)"), shown but not read aloud.
 */
data class Run(val text: String, val flags: Int) {
    val bold get() = flags and 1 != 0
    val italic get() = flags and 2 != 0
    val muted get() = flags and 4 != 0
    val fullForm get() = flags and 8 != 0
}

sealed interface Block

/**
 * [kind]: 'h' heading inside a page, 'b' bullet, 's' sub-bullet, 'p' paragraph, 'x' exam angle,
 * 'a' see-also / cross reference, 'n' grey note.
 */
data class TextBlock(val kind: Char, val runs: List<Run>) : Block

data class TableBlock(val head: List<List<Run>>, val rows: List<List<List<Run>>>) : Block

/** A ■ heading in the notes, with its content. */
/** A mind-map node: [kind] 'h' branch, 'b' fact, 'g' a table's columns, 't' table row, 'x' exam angle. */
data class MapNode(val runs: List<Run>, val kind: Char, val children: List<MapNode>)

data class Subsection(
    val title: String,
    val badges: List<String>,
    val page: Int,
    val blocks: List<Block>,
    val universal: Boolean,
    /** [book, row, sec] of the pages that now hold the facts this page used to repeat (tools/dedup_notes.py). */
    val coveredIn: List<List<Int>> = emptyList(),
    /** The revision app's mind map of this page (tools/build_mindmap.py): its branches, empty when not built. */
    val map: List<MapNode> = emptyList(),
    /** APPSC Complete / One-liners: a page of the topic's full notes, after its one-pager's boxes (not in progress). */
    val full: Boolean = false,
    /** APPSC Complete: a page with nothing the MCQs ask (tools/trim_notes.py): hidden, and counted as read. */
    val empty: Boolean = false,
    /** APPSC Reader: the heading of the group of pages this page opens or continues (tools/reader_build.py). */
    val group: String = "",
) {
    val wordCount: Int by lazy {
        blocks.sumOf { b ->
            when (b) {
                is TextBlock -> b.runs.sumOf { r -> r.text.count { it == ' ' } + 1 }
                is TableBlock -> (b.rows + listOf(b.head)).sumOf { row ->
                    row.sumOf { cell -> cell.sumOf { r -> r.text.count { it == ' ' } + 1 } }
                }
            }
        }
    }
}

/** A syllabus row (shown as a "Section" in the app). */
data class NoteRow(
    val book: Int,
    val index: Int,
    val unitIndex: Int,
    val codes: List<String>,
    val tag: String,
    val title: String,
    val sub: List<String>,
    val pyq: String,
    val p1: Int,
    val p2: Int,
    val secs: List<Subsection>,
    val sources: List<String>,
    val see: List<List<Run>>,
)

/** A UNIT (shown as a "Topic" in the app). */
data class NoteUnit(val code: String, val title: String)

data class Book(
    val id: Int,
    val title: String,
    val short: String,
    val pages: Int,
    val units: List<NoteUnit>,
    val rows: List<NoteRow>,
)

// ---- lightweight catalogue (index.json) ----

data class RowInfo(
    val book: Int,
    val index: Int,
    val unitIndex: Int,
    val codes: List<String>,
    val title: String,
    val tag: String,
    val pyq: String,
    val p1: Int,
    val p2: Int,
    val subsectionCount: Int,
    val questionCount: Int,
    /** Group 1 Prelims: a section with nothing the syllabus asks (every page beyond it): not listed. */
    val hidden: Boolean = false,
)

data class BookInfo(
    val id: Int,
    val title: String,
    val short: String,
    val pages: Int,
    val units: List<NoteUnit>,
    val rows: List<RowInfo>,
    val unitQuestions: Map<Int, Int>,
) {
    val subsectionTotal: Int get() = rows.sumOf { it.subsectionCount }
}

// ---- 90-day plan ----

data class PlanRow(
    val codes: List<String>,
    val topic: String,
    val pages: String,
    val pyq: String,
    val priority: String,
    val book: Int,
    val row: Int,
    /** How much of the topic's MCQs are due by this day, in twentieths (an MCQ at index i when i % 20 < share). */
    val share: Int = 20,
)

data class PlanTask(val time: String, val block: String, val task: String)

data class PlanDay(
    val n: Int,
    val date: LocalDate,
    val dow: String,
    val phase: String,
    val focus: String,
    val brief: List<String>,
    val left: String,
    val type: String,
    val rows: List<PlanRow>,
    val tasks: List<PlanTask>,
)

data class BufferItem(val dates: String, val work: String)

data class Plan(
    val start: LocalDate,
    val exam: LocalDate,
    val examLabel: String,
    val days: List<PlanDay>,
    val buffer: List<BufferItem>,
    /** optional exam stages (e.g. Group 2 Prelims, then Mains): the countdown follows the next one */
    val stages: List<Pair<LocalDate, String>> = emptyList(),
    /** Group 2: each run of study days gets the same number of MCQs ([DueMcqs.planMcqs]) */
    val spread: Boolean = false,
) {
    fun nextExam(today: LocalDate): Pair<LocalDate, String> =
        stages.firstOrNull { !it.first.isBefore(today) } ?: (exam to examLabel)
}

fun subsectionId(book: Int, row: Int, sec: Int) = "$book:$row:$sec"

/** Subsection ids changed in notes [version]: old id -> new id; [merged]: old ids merged into another page. */
data class IdMoves(
    val version: String,
    val map: Map<String, String>,
    val merged: Set<String>,
    /** New id -> the old ids it was made from: read when all of them were read (topics re-sorted by angle). */
    val sources: Map<String, List<String>> = emptyMap(),
    /** From an earlier ids [version] that already used these pages' ids: old id -> the new ids it became. */
    val expand: Map<String, Map<String, List<String>>> = emptyMap(),
)

/** Rounds of moved note keys ("2:61:0#8" -> "2:61:0#7") from rewriting pages (tools/restructure_import.py), in order. */
data class NoteMoves(val rounds: List<Pair<String, Map<String, String>>>) {
    /** A round's id may name it in both apps ("complete-full-1|oneliner-full-1"): applied under any of them. */
    val ids get() = rounds.flatMap { it.first.split('|') }

    /** Moves [keys] through the rounds not in [applied]; notes that land on one key are kept together, in order. */
    fun apply(notes: Map<String, String>, applied: Collection<String>): Map<String, String> =
        rounds.filter { r -> r.first.split('|').none { it in applied } }.fold(notes) { acc, (_, m) ->
            acc.entries.groupBy({ (k, _) -> m[k] ?: k }, { it.value }).mapValues { (_, v) -> v.joinToString("\n") }
        }
}

// ---- MCQ practice (MCQs written from the notes) ----

data class Question(
    val id: String,
    val stem: String,
    val table: List<List<String>>,
    val options: List<String>,
    val answer: Int,
    val source: String,
    val appsc: Boolean,
    val explanation: String,
    val notes: List<String>,
    /** 's' scored, 'f' flashcard (answer only, self-graded), 'u' unscored (no official key / cancelled). */
    val kind: Char = 's',
    val answerText: String = "",
    val cancelled: Boolean = false,
    /** Book (subject) the question is filed under: 1 History … 6 Current Affairs. Drives the MCQ technique hints. */
    val book: Int = 0,
    /** The exam technique the question trains. */
    val technique: String = "",
    /** Structured explanation: the solution bullets and the additional-information bullets (with **bold**). */
    val solution: List<String> = emptyList(),
    val extra: List<String> = emptyList(),
    /** Key tags shown as chips beside the source: "outdated", "added" (correct option added), "disputed". */
    val tags: List<String> = emptyList(),
    /** Group 2: the official syllabus leaf it is asked under (e.g. "P1.1.3/2"), "x" beyond the syllabus, "" unknown. */
    val leaf: String = "",
    /** A PYQ's paper: "g2" APPSC Group 2, "ap" other APPSC, "up" UPSC, "ot" other exams; "" for the app's own MCQs. */
    val tier: String = "",
) {
    val scored get() = kind != 'u'
}

/** Group 2's official syllabus (APPSC, 27-04-2023): subject (paper section) -> unit -> phrase -> leaf. */
data class Syllabus(val source: String, val subjects: List<SylSubject>, val papers: List<RealPaper>) {
    val leaves: List<SylLeaf> by lazy { subjects.flatMap { it.leaves } }
    fun leaf(code: String) = leaves.firstOrNull { it.code == code }
}

data class SylSubject(val code: String, val stage: String, val paper: String, val title: String, val marks: Int, val units: List<SylUnit>) {
    val leaves get() = units.flatMap { u -> u.phrases.flatMap { it.leaves } }
}

data class SylUnit(val code: String, val title: String, val phrases: List<SylPhrase>)

data class SylPhrase(val code: String, val text: String, val leaves: List<SylLeaf>)

/**
 * One leaf of the official syllabus: its sections (book, row), MCQs ([q]), PYQs ([pyq]), PYQs from Group 2 papers ([g2])
 * and the years Group 2 asked it ([years]); [pri] HIGH / MED / LIGHT from marks and how often it was asked.
 */
data class SylLeaf(
    val code: String, val text: String, val phrase: String, val rows: List<Pair<Int, Int>>,
    val q: Int, val pyq: Int, val g2: Int, val years: List<Int>, val pri: String,
)

/** A full official Group 2 paper in the app (its questions by id, in the paper's order). */
data class RealPaper(val id: String, val name: String, val stage: String, val ids: List<String>)

/** MCQs of one book: by notes row (Section) and by unit (Topic, general questions). */
data class BookMcq(
    val rows: Map<Int, List<Question>>,
    val units: Map<Int, List<Question>>,
    /** Per row, parallel to rows[row]: the subsection each question belongs to (-1 = section only). */
    val subs: Map<Int, List<Int>> = emptyMap(),
) {
    fun subQuestions(row: Int, sec: Int): List<Question> {
        val qs = rows[row] ?: return emptyList()
        val s = subs[row] ?: return emptyList()
        return qs.filterIndexed { i, _ -> s.getOrNull(i) == sec }
    }

    fun subCount(row: Int, sec: Int): Int = subs[row]?.count { it == sec } ?: 0

    /** Where a question is filed: (row, subsection or -1). */
    private val places: Map<String, Pair<Int, Int>> by lazy {
        buildMap { rows.forEach { (r, qs) -> qs.forEachIndexed { i, q -> put(q.id, r to (subs[r]?.getOrNull(i) ?: -1)) } } }
    }

    fun placeOf(id: String): Pair<Int, Int>? = places[id]
}

/** APPSC Complete's Notes tab: an exam (Group 1, Group 2) and its subjects, each a list of syllabus groups. */
data class Exam(val title: String, val sub: String, val subjects: List<ExamSubject>)

data class ExamSubject(val title: String, val sub: String, val groups: List<ExamGroup>)

/** A topic (Group 1) or a syllabus item (Group 2) and its sections, as (book, row). */
/** A syllabus line (or topic) of an exam's subject: its sections, each listed once; [see] = sections listed under
 *  another line that also cover this one (shown as "Covered in"). */
/**
 * A topic opened from a Group 1 / Group 2 subject list carries that list in the "day" slot of its route as a negative
 * code, so its Next / Previous (and the reader's, at a topic's end) follow the list, not the book the topic lives in.
 */
object ListCtx {
    fun code(exam: Int, subject: Int) = -(1000 + exam * 100 + subject)
    fun of(d: Int): Pair<Int, Int>? = if (d <= -1000) ((-d - 1000) / 100) to ((-d - 1000) % 100) else null
}

data class ExamGroup(val title: String, val code: String, val rows: List<Pair<Int, Int>>, val see: List<Pair<Int, Int>> = emptyList())


/** A worked solution of a question of the latest papers: the method, the tricks used, the steps to the key, the words
 *  that support the trick (with why), and the one fact to remember. */
data class Solved(val method: String, val tricks: List<String>, val steps: List<String>, val keys: List<Pair<String, String>>, val fact: String)
