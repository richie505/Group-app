package com.appsc.prep.platform

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The list of notes-page videos made so far (tools/video/manifest.py -> data/videos.json), downloaded so videos made
 * after this app was built show their Watch button too (from the next start). A plain download; nothing is sent.
 */
object VideoUpdater {
    const val URL_LIST = "https://raw.githubusercontent.com/richie505/Group-app/claude/prep-app-android-321u0c/data/videos.json"
    private const val FILE = "videos.json"
    private const val EVERY_MS = 30 * 60 * 1000L

    fun read(context: Context): String? = runCatching { File(context.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    /** At most every 30 minutes; a list is kept only if it looks like one and is not shorter than the one on the phone. */
    fun check(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("videos", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("at", 0) < EVERY_MS) return
        Thread {
            runCatching {
                val c = URL(URL_LIST).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000; c.readTimeout = 20_000
                c.setRequestProperty("Cache-Control", "no-cache")
                val text = try { if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null } finally { c.disconnect() }
                if (text != null && text.trimStart().startsWith("{") && text.length < 4_000_000) {
                    prefs.edit().putLong("at", System.currentTimeMillis()).apply()
                    if (text.length >= (read(app)?.length ?: 0)) File(app.filesDir, FILE).writeText(text)
                }
            }
        }.start()
    }
}
