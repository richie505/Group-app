package com.appsc.prep.platform

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Current Affairs top-up: downloads the small update pack (the news added since this app was built, with its MCQs)
 * that tools/ca_topup.py publishes, and keeps it in the app's own files. The notes show it from the next start
 * ([com.appsc.prep.data.Repository] merges it). Nothing about the reader is sent: it is a plain download.
 */
object CaUpdater {
    const val URL_PACK = "https://raw.githubusercontent.com/richie505/Group-app/claude/prep-app-android-321u0c/data/catopup/ca_update.json"
    private const val FILE = "ca_update.json"
    private const val PREFS = "ca_update"
    private const val EVERY_MS = 10 * 60 * 1000L

    /** Set by the open screen: loads a newly downloaded pack straight away (the app is rebuilt with it). */
    @Volatile var onNew: (() -> Unit)? = null

    /** Rebuilds the screens after the One-liners switch (MainActivity), keeping what is read. */
    @Volatile var onSwitch: (() -> Unit)? = null

    fun file(context: Context) = File(context.filesDir, FILE)

    /** The pack on the phone, or null. */
    fun read(context: Context): String? = runCatching { file(context).takeIf { it.exists() }?.readText() }.getOrNull()

    private val TO = Regex(""""to"\s*:\s*"(\d{4}-\d{2}-\d{2})"""")
    private fun latest(text: String?) = text?.let { t -> TO.findAll(t).map { it.groupValues[1] }.maxOrNull() } ?: ""

    /**
     * Checks for a newer pack ([force]: now; else at most every 6 hours). [done] hears, on the main thread:
     * "new" (a newer pack was saved), "same" (nothing newer), "offline" (could not download), "skip" (checked recently).
     */
    fun check(context: Context, force: Boolean, done: (String) -> Unit = {}) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val main = Handler(Looper.getMainLooper())
        if (!force && System.currentTimeMillis() - prefs.getLong("at", 0) < EVERY_MS) return done("skip")
        Thread {
            val result = runCatching {
                val c = URL(URL_PACK).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000
                c.readTimeout = 20_000
                c.setRequestProperty("Cache-Control", "no-cache")
                val text = try {
                    if (c.responseCode != 200) return@runCatching "offline"
                    c.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    c.disconnect()
                }
                // a pack must look like one, and only a newer one replaces what the phone has
                if (!text.trimStart().startsWith("{") || !text.contains("\"rounds\"") || text.length > 8_000_000) return@runCatching "offline"
                prefs.edit().putLong("at", System.currentTimeMillis()).apply()
                if (latest(text) <= latest(read(app))) return@runCatching "same"
                val tmp = File(app.filesDir, "$FILE.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(file(app))) { file(app).writeText(text); tmp.delete() }
                "new"
            }.getOrDefault("offline")
            main.post { done(result) }
        }.start()
    }
}
