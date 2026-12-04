package com.appsc.prep.data

import android.util.JsonReader
import android.util.JsonToken
import java.io.InputStream

/**
 * Reads a book's MCQ file ({"rows":{"0":[q,...]},"units":{...},"subs":{"0":[0,1,...]}}) as a stream, one question
 * at a time. The files run to 20 MB: read whole and parsed into a JSON tree they need several times that in
 * memory at once, which closed the app on phones; streamed, only the questions themselves are held.
 */
object McqStream {
    fun read(input: InputStream, book: Int): BookMcq = JsonReader(input.bufferedReader()).use { r ->
        var rows: Map<Int, List<Question>> = emptyMap()
        var units: Map<Int, List<Question>> = emptyMap()
        var subs: Map<Int, List<Int>> = emptyMap()
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "rows" -> rows = questionMap(r, book)
                "units" -> units = questionMap(r, book)
                "subs" -> subs = intMap(r)
                else -> r.skipValue()
            }
        }
        r.endObject()
        BookMcq(rows, units, subs)
    }

    private fun questionMap(r: JsonReader, book: Int): Map<Int, List<Question>> {
        if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); return emptyMap() }
        val out = LinkedHashMap<Int, List<Question>>()
        r.beginObject()
        while (r.hasNext()) {
            val key = r.nextName().toInt()
            val list = ArrayList<Question>()
            r.beginArray()
            while (r.hasNext()) list += question(r, book)
            r.endArray()
            list.trimToSize()
            out[key] = list
        }
        r.endObject()
        return out
    }

    private fun intMap(r: JsonReader): Map<Int, List<Int>> {
        if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); return emptyMap() }
        val out = LinkedHashMap<Int, List<Int>>()
        r.beginObject()
        while (r.hasNext()) {
            val key = r.nextName().toInt()
            val list = ArrayList<Int>()
            r.beginArray()
            while (r.hasNext()) list += r.nextInt()
            r.endArray()
            list.trimToSize()
            out[key] = list
        }
        r.endObject()
        return out
    }

    /** a string value, whatever its JSON type (numbers and booleans as text; null, objects and arrays as "") */
    private fun str(r: JsonReader): String = when (r.peek()) {
        JsonToken.STRING, JsonToken.NUMBER -> r.nextString()
        JsonToken.BOOLEAN -> r.nextBoolean().toString()
        else -> { r.skipValue(); "" }
    }

    private fun strList(r: JsonReader): List<String> {
        if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); return emptyList() }
        val out = ArrayList<String>(4)
        r.beginArray()
        while (r.hasNext()) out += str(r)
        r.endArray()
        return if (out.isEmpty()) emptyList() else out.also { it.trimToSize() }
    }

    private fun table(r: JsonReader): List<List<String>> {
        if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); return emptyList() }
        val out = ArrayList<List<String>>()
        r.beginArray()
        while (r.hasNext()) out += strList(r)
        r.endArray()
        return out
    }

    private fun question(r: JsonReader, book: Int): Question {
        var id = ""; var stem = ""; var src = ""; var x = ""; var at = ""; var tq = ""; var lf = ""; var rl = ""
        var table: List<List<String>> = emptyList()
        var o: List<String> = emptyList(); var n: List<String> = emptyList()
        var xs: List<String> = emptyList(); var xa: List<String> = emptyList(); var tg: List<String> = emptyList()
        var a = -1; var kind = 's'; var ap = false; var cx = false
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "id" -> id = str(r)
                "s" -> stem = str(r)
                "t" -> table = table(r)
                "o" -> o = strList(r)
                "a" -> a = str(r).toIntOrNull() ?: -1
                "src" -> src = str(r)
                "ap" -> { ap = true; r.skipValue() }
                "x" -> x = str(r)
                "n" -> n = strList(r)
                "k" -> kind = str(r).firstOrNull() ?: 's'
                "at" -> at = str(r)
                "cx" -> { cx = true; r.skipValue() }
                "tq" -> tq = str(r)
                "xs" -> xs = strList(r)
                "xa" -> xa = strList(r)
                "tg" -> tg = strList(r)
                "lf" -> lf = str(r)
                "rl" -> rl = str(r)
                else -> r.skipValue()
            }
        }
        r.endObject()
        return Question(
            id = id, stem = stem, table = table, options = o,
            // flashcards: option 0 = "knew it", so a self-grade is checked like any answer
            answer = if (kind == 'f') 0 else a,
            source = src, appsc = ap, explanation = x, notes = n, kind = kind, answerText = at, cancelled = cx,
            book = book, technique = tq, solution = xs, extra = xa, tags = tg, leaf = lf, tier = rl,
        )
    }
}
