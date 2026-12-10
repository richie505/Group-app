package com.appsc.prep.platform

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.appsc.prep.data.Storage
import com.appsc.prep.ui.components.Platform
import com.appsc.prep.ui.components.WebHolder
import com.appsc.prep.ui.components.WebText

class PrefsStorage(context: Context) : Storage {
    private val prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)

    override fun getStringSet(key: String): Set<String> = prefs.getStringSet(key, emptySet())!!.toSet()
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun getFloat(key: String, default: Float) = prefs.getFloat(key, default)
    override fun putStringSet(key: String, value: Set<String>) = prefs.edit().putStringSet(key, value).apply()
    override fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()
    override fun putFloat(key: String, value: Float) = prefs.edit().putFloat(key, value).apply()
}

class AndroidPlatform(private val context: Context) : Platform {
    override val desktop = false

    override val speech: ReadAloud get() = ReadAloud.init(context)

    override val sounds: (com.appsc.prep.data.Sfx) -> Unit get() = SoundPlayer::play

    override val caUpdate: ((Boolean, (String) -> Unit) -> Unit) get() = { force, done -> CaUpdater.check(context, force, done) }

    private val visualFiles by lazy { VisualFiles(context) }
    override val visual: com.appsc.prep.ui.components.VisualStore get() = visualFiles

    override fun lockOrientation(mode: com.appsc.prep.ui.components.Orientation) {
        setOrientation?.invoke(
            when (mode) {
                com.appsc.prep.ui.components.Orientation.Portrait -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                com.appsc.prep.ui.components.Orientation.Landscape -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                com.appsc.prep.ui.components.Orientation.Auto -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            },
        )
    }

    override fun share(title: String, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun openInBrowser(url: String) {
        val uri = android.net.Uri.parse(url)
        runCatching {
            androidx.browser.customtabs.CustomTabsIntent.Builder().setShowTitle(true).build()
                .apply { intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                .launchUrl(context, uri)
        }.onFailure {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    override fun askGemini(prompt: String): String? {
        // the Gemini app takes shared text as a new question
        val app = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, prompt)
            .setPackage(GEMINI_APP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(app) }.isSuccess) return null
        // no Gemini app: the website, with the question ready to paste
        val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clip.setPrimaryClip(android.content.ClipData.newPlainText("Question for Gemini", prompt))
        openInBrowser("https://gemini.google.com/app")
        return "Question copied - paste it into Gemini (long-press the message box, then Paste)."
    }

    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) =
        androidx.activity.compose.BackHandler(enabled, onBack)

    @Composable
    override fun Shortcuts(onKey: (String) -> Boolean) = Unit

    @Composable
    override fun rememberSaveFile(done: (Boolean) -> Unit): ((String, String) -> Unit)? {
        val pending = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
        val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            done(uri != null && runCatching {
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(pending.value.toByteArray()) }
            }.isSuccess)
        }
        return { name, text -> pending.value = text; launcher.launch(name) }
    }

    @Composable
    override fun rememberOpenFile(got: (String?) -> Unit): (() -> Unit)? {
        val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        ) { uri ->
            got(uri?.let { u -> runCatching { context.contentResolver.openInputStream(u)!!.use { it.readBytes().decodeToString() } }.getOrNull() })
        }
        // shared files often come back as text/plain or octet-stream rather than JSON
        return { launcher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }
    }

    /**
     * Google inside the app: an Android WebView that keeps every link in the app. The page's copy menu does not
     * show inside the app's pop-up, so the last text selected is kept here and handed to [selected].
     */
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    @Composable
    override fun rememberWebHolder(): WebHolder? {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val holder = androidx.compose.runtime.remember { AndroidWebHolder(ctx) }
        androidx.compose.runtime.DisposableEffect(holder) { onDispose { holder.web.destroy() } }
        return holder
    }

    @android.annotation.SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    @Composable
    override fun WebPage(
        url: String,
        modifier: Modifier,
        back: MutableState<(() -> Boolean)?>,
        selected: MutableState<(((WebText) -> Unit) -> Unit)?>?,
    ) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                android.webkit.WebView(ctx).apply {
                    browserLike(this)
                    settings.javaScriptEnabled = true // Google's pages need it
                    settings.domStorageEnabled = true
                    var last = ""
                    if (selected != null) {
                        addJavascriptInterface(object {
                            @android.webkit.JavascriptInterface
                            fun selected(text: String) { if (text.isNotBlank()) last = text }
                        }, "PrepApp")
                    }
                    webViewClient = object : InAppClient() { // links open here, not in Chrome
                        override fun onPageFinished(view: android.webkit.WebView, url: String?) {
                            if (selected != null) view.evaluateJavascript(WATCH_SELECTION, null)
                        }
                    }
                    loadUrl(url)
                    back.value = { if (canGoBack()) { goBack(); true } else false }
                    selected?.value = { done ->
                        evaluateJavascript(PAGE_TEXT) { r ->
                            val text = runCatching {
                                val o = org.json.JSONObject(org.json.JSONArray("[$r]").getString(0))
                                val ps = o.getJSONArray("p")
                                WebText(o.getString("s").trim(), List(ps.length()) { ps.getString(it) })
                            }.getOrDefault(WebText("", emptyList()))
                            done(if (text.selection.isBlank()) text.copy(selection = last.trim()) else text)
                        }
                    }
                }
            },
            modifier = modifier,
            onRelease = { it.destroy() },
        )
    }

    @android.annotation.SuppressLint("SetJavaScriptEnabled", "JavascriptInterface", "SourceLockedOrientationActivity")
    @Composable
    override fun Slides(url: String, onPart: (Int) -> Unit, onNext: () -> Unit, onPrev: () -> Unit, onClose: () -> Unit) {
        val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
        androidx.compose.runtime.DisposableEffect(Unit) {
            val w = activity?.window
            val c = w?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            c?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            w?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // no dimming mid-lecture
            onDispose {
                activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                c?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                w?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        val part = androidx.compose.runtime.rememberUpdatedState(onPart)
        val next = androidx.compose.runtime.rememberUpdatedState(onNext)
        val prev = androidx.compose.runtime.rememberUpdatedState(onPrev)
        val close = androidx.compose.runtime.rememberUpdatedState(onClose)
        val main = androidx.compose.runtime.remember { android.os.Handler(android.os.Looper.getMainLooper()) }
        val bridge = androidx.compose.runtime.remember {
            object {
                @android.webkit.JavascriptInterface fun next() { main.post { next.value() } }
                @android.webkit.JavascriptInterface fun prev() { main.post { prev.value() } }
                @android.webkit.JavascriptInterface fun close() { main.post { close.value() } }
                @android.webkit.JavascriptInterface fun part(k: Int) { main.post { part.value(k) } }
            }
        }
        val pending = androidx.compose.runtime.remember { arrayOfNulls<String>(1) }
        val fontScale = context.resources.configuration.fontScale
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                android.webkit.WebView(ctx).apply {
                    webViewClient = object : android.webkit.WebViewClient() {
                        override fun onPageFinished(view: android.webkit.WebView, url: String?) { view.scrollTo(0, 0) } // no restored scroll
                    }
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = android.view.View.OVER_SCROLL_NEVER
                    settings.javaScriptEnabled = true // the slides lay themselves out for the screen, measuring what fits
                    settings.textZoom = (fontScale * 100).toInt() // the phone's font size
                    setBackgroundColor(android.graphics.Color.rgb(15, 21, 48))
                    addJavascriptInterface(bridge, "Android")
                    // load a lecture only once this view is laid out in landscape (the phone may still be turning)
                    addOnLayoutChangeListener { v, l, t, r, b, _, _, _, _ ->
                        val want = pending[0]
                        if (want != null && r - l > b - t && b - t > 0) { pending[0] = null; (v as android.webkit.WebView).loadUrl(want) }
                    }
                }
            },
            update = { w ->
                val u = "file:///android_asset/$url"
                if (w.tag != u) {
                    w.tag = u
                    w.contentDescription = "Lecture slides"
                    if (w.width > w.height && w.height > 0) w.loadUrl(u) else pending[0] = u
                }
            },
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            onRelease = { it.destroy() },
        )
    }

    companion object {
        /** Set by the activity: holds the screen's orientation (the visual notes viewer's Screen setting). */
        var setOrientation: ((Int) -> Unit)? = null
        private const val GEMINI_APP = "com.google.android.apps.bard"

        const val WATCH_SELECTION = "if(!window.__prepSel){window.__prepSel=1;document.addEventListener('selectionchange'," +
            "function(){var s=String(window.getSelection());if(s.trim())PrepApp.selected(s);});}"

        /** The selection and the page's paragraphs (one per line of the visible text, short menu items left out). */
        const val PAGE_TEXT = "(function(){var seen={},p=[];String(document.body.innerText||'').split(/\\n+/).forEach(function(l){" +
            "l=l.replace(/\\s+/g,' ').trim();if(l.length>=20&&!seen[l]){seen[l]=1;p.push(l);}});" +
            "return JSON.stringify({s:String(window.getSelection()),p:p.slice(0,150)});})()"
    }
}


/** One WebView for the MCQ search, kept between opens; [load] can run before it is on screen. */
@android.annotation.SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
private class AndroidWebHolder(ctx: Context) : WebHolder {
    private var last = "" // the latest selection: the copy menu clears it before a button is tapped
    val web = android.webkit.WebView(ctx).apply {
        settings.javaScriptEnabled = true // Google's pages need it
        settings.domStorageEnabled = true
        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        settings.setSupportZoom(false)
        isVerticalScrollBarEnabled = true
        browserLike(this)
        addJavascriptInterface(object {
            @android.webkit.JavascriptInterface
            fun selected(text: String) { if (text.isNotBlank()) last = text }
        }, "PrepApp")
        webViewClient = object : InAppClient() { // links open here, not in Chrome
            override fun onPageFinished(view: android.webkit.WebView, url: String?) {
                view.evaluateJavascript(AndroidPlatform.WATCH_SELECTION, null)
                // Google's own refusal pages: "403. That's an error", "unusual traffic" (/sorry/)
                if (url?.contains("/sorry/") == true) refused = 429
                else view.evaluateJavascript(
                    "(function(){var t=(document.title||'')+' '+String((document.body&&document.body.innerText)||'').slice(0,400);" +
                        "return /\\b403\\b.*error|That.s an error|unusual traffic|not have permission/i.test(t);})()",
                ) { if (it == "true") refused = refused ?: 403 }
            }

            // Google refusing the page (403 / 429): the sheet offers to try again or open it in Chrome
            override fun onReceivedHttpError(
                view: android.webkit.WebView,
                request: android.webkit.WebResourceRequest,
                response: android.webkit.WebResourceResponse,
            ) {
                if (request.isForMainFrame && response.statusCode >= 400) refused = response.statusCode
            }

            // a link followed on the page: a new page, no refusal yet (a refusal can arrive before onPageStarted)
            override fun shouldOverrideUrlLoading(view: android.webkit.WebView, request: android.webkit.WebResourceRequest): Boolean {
                val handled = super.shouldOverrideUrlLoading(view, request)
                if (!handled && request.isForMainFrame) refused = null
                return handled
            }
        }
        // the page scrolls by itself: the sheet around it must not take the drag
        setOnTouchListener { v, e ->
            if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
            false
        }
    }
    private var current = ""
    private var refused by androidx.compose.runtime.mutableStateOf<Int?>(null)
    override val refusedCode: Int? get() = refused

    override fun retry() {
        refused = null
        web.loadUrl(current)
    }

    override fun pageText(done: (WebText) -> Unit) {
        web.evaluateJavascript(AndroidPlatform.PAGE_TEXT) { r ->
            val text = runCatching {
                val o = org.json.JSONObject(org.json.JSONArray("[$r]").getString(0))
                val ps = o.getJSONArray("p")
                WebText(o.getString("s").trim(), List(ps.length()) { ps.getString(it) })
            }.getOrDefault(WebText("", emptyList()))
            done(if (text.selection.isBlank()) text.copy(selection = last.trim()) else text)
        }
    }

    override fun goBack(): Boolean = web.canGoBack().also { if (it) web.goBack() }

    override fun load(url: String) {
        if (url == current) return
        current = url
        refused = null
        web.loadUrl(url)
    }

    @Composable
    override fun Show(modifier: Modifier) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { (web.parent as? android.view.ViewGroup)?.removeView(web); web },
            modifier = modifier,
            onRelease = { (it.parent as? android.view.ViewGroup)?.removeView(it) }, // kept for the next open
        )
    }
}


/**
 * Links in the in-app browser: web pages open here; an app's own link (truecallersdk://, whatsapp://, a sign-in
 * hand-off) is dropped so the page stays as it was, and an intent:// link goes to its web fallback if it has one.
 */
private open class InAppClient : android.webkit.WebViewClient() {
    override fun shouldOverrideUrlLoading(view: android.webkit.WebView, request: android.webkit.WebResourceRequest): Boolean {
        val url = request.url
        val scheme = url.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") return false
        if (scheme == "intent") {
            val fallback = Regex("S\\.browser_fallback_url=([^;]+)").find(url.toString())?.groupValues?.get(1)
            if (fallback != null) view.loadUrl(android.net.Uri.decode(fallback))
        }
        return true
    }
}


/**
 * The in-app browser as Google sees a phone's Chrome: the WebView's own marks ("; wv", "Version/4.0") taken out of
 * its user agent (Google refuses some pages, AI Mode among them, to app WebViews), cookies kept like a browser's.
 */
internal fun browserLike(web: android.webkit.WebView) {
    web.settings.userAgentString = web.settings.userAgentString
        .replace("; wv)", ")").replace(Regex("""\s*Version/[\d.]+"""), "")
    android.webkit.CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(web, true)
    }
}
