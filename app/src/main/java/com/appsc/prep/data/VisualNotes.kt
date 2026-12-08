package com.appsc.prep.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Visual notes: hand-drawn pages made from the notes (tools/visual_notes_full.py draws them, tools/build_visual_index.py
 * writes assets/visual.json). The images are not in the app: each topic's pages are a small download ([VisualTopic.url]),
 * kept in the app's own files.
 */

/** One drawn page: it shows part [part] (from 0) of [parts] of subsection [sec]; its image is [file] (.webp). */
data class VisualPage(val sec: Int, val part: Int, val parts: Int, val file: String)

/** A topic's (syllabus row's) drawn pages, in the order of its subsections, and where to download them. */
data class VisualTopic(
    val book: Int,
    val row: Int,
    val pack: String,
    val packTitle: String,
    val url: String,
    val bytes: Long,
    val pages: List<VisualPage>,
) {
    val key get() = "$book-$row"

    /** The index in [pages] of subsection [sec]'s first page, or -1 when it has none. */
    fun first(sec: Int) = pages.indexOfFirst { it.sec == sec }
    fun count(sec: Int) = pages.count { it.sec == sec }

    val megabytes: String get() = "%.1f MB".format(bytes / 1_000_000.0)
}

object VisualIndex {
    /**
     * assets/visual.json: {"packs": {id: {"title", "url"}}, "topics": {"book:row": {"pack", "bytes", "pages": [[sec, part, parts, file], ...]}}}
     */
    fun parse(text: String): Map<Pair<Int, Int>, VisualTopic> {
        val root = Json.parseToJsonElement(text).jsonObject
        val packs = root["packs"]!!.jsonObject
        return root["topics"]!!.jsonObject.entries.associate { (k, v) ->
            val (b, r) = k.split(":").map { it.toInt() }
            val o = v.jsonObject
            val pack = o["pack"]!!.jsonPrimitive.content
            val p = packs[pack]!!.jsonObject
            (b to r) to VisualTopic(
                book = b, row = r, pack = pack,
                packTitle = p["title"]!!.jsonPrimitive.content,
                url = p["url"]!!.jsonPrimitive.content + "$b-$r.zip",
                bytes = o["bytes"]!!.jsonPrimitive.long,
                pages = (o["pages"] as JsonArray).map { e ->
                    val a = e.jsonArray
                    VisualPage(a[0].jsonPrimitive.int, a[1].jsonPrimitive.int, a[2].jsonPrimitive.int, a[3].jsonPrimitive.content)
                },
            )
        }
    }
}
