package com.appsc.prep.platform

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.appsc.prep.data.VisualTopic
import com.appsc.prep.ui.components.VisualStore
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Visual notes on the phone: each topic's pages are downloaded once (a zip of WebP pages, tools/build_visual_index.py)
 * into the app's own files, visual/<pack>/<book>-<row>/pNNN.webp. Nothing about the reader is sent: a plain download.
 */
class VisualFiles(context: Context) : VisualStore {
    private val root = File(context.applicationContext.filesDir, "visual")
    private val main = Handler(Looper.getMainLooper())

    private fun dir(t: VisualTopic) = File(root, "${t.pack}/${t.key}")

    override fun has(topic: VisualTopic): Boolean {
        val d = dir(topic)
        return topic.pages.all { File(d, it.file + ".webp").exists() }
    }

    override fun load(topic: VisualTopic, file: String, maxPx: Int): ImageBitmap? = runCatching {
        val f = File(dir(topic), "$file.webp")
        if (!f.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()

    override fun download(topic: VisualTopic, progress: (Float) -> Unit, done: (Boolean) -> Unit) {
        Thread {
            val ok = runCatching {
                val c = URL(topic.url).openConnection() as HttpURLConnection
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                c.instanceFollowRedirects = true // GitHub release files redirect to their storage
                try {
                    if (c.responseCode != 200) return@runCatching false
                    val total = c.contentLengthLong.takeIf { it > 0 } ?: topic.bytes
                    val tmp = File(root, "${topic.pack}/.${topic.key}.part").apply { deleteRecursively(); mkdirs() }
                    var read = 0L
                    var shown = -1
                    val counted = object : java.io.FilterInputStream(c.inputStream) {
                        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { n ->
                            if (n > 0) {
                                read += n
                                val pct = (read * 100 / total).toInt()
                                if (pct != shown) { shown = pct; main.post { progress(pct / 100f) } }
                            }
                        }
                    }
                    ZipInputStream(counted).use { zip ->
                        while (true) {
                            val e = zip.nextEntry ?: break
                            val name = File(e.name).name // no folders from the zip
                            if (!e.isDirectory && name.endsWith(".webp")) File(tmp, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                    val d = dir(topic)
                    d.deleteRecursively()
                    tmp.renameTo(d) && has(topic)
                } finally {
                    c.disconnect()
                }
            }.getOrDefault(false)
            main.post { done(ok) }
        }.start()
    }

    override fun delete(topic: VisualTopic) {
        dir(topic).deleteRecursively()
    }
}
