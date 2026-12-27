package com.appsc.prep

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/**
 * A notes page's video, full screen in landscape (Media3 / ExoPlayer, streamed): play / pause, 10-second back and
 * forward, a seek bar with times, a speed choice (0.75x to 2x), the page title and a back button; the controls hide
 * by themselves and come back with a tap. It carries on from where the video was left last time.
 */
class VideoActivity : Activity() {
    companion object {
        val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
        fun open(context: Context, url: String, title: String) =
            context.startActivity(Intent(context, VideoActivity::class.java).putExtra("url", url).putExtra("title", title))
    }

    private var player: ExoPlayer? = null
    private val prefs by lazy { getSharedPreferences("video_positions", MODE_PRIVATE) }
    private val url by lazy { intent.getStringExtra("url").orEmpty() }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val view = PlayerView(this).apply {
            setShowNextButton(false); setShowPreviousButton(false)
            setShowRewindButton(true); setShowFastForwardButton(true)
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            controllerShowTimeoutMs = 3500
            keepScreenOn = true
        }
        root.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // top bar: back, the page title, the speeds
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(16), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xCC000000.toInt(), 0x00000000))
        }
        bar.addView(ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = "Close video"
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        bar.addView(TextView(this).apply {
            text = intent.getStringExtra("title").orEmpty()
            setTextColor(Color.WHITE); textSize = 17f; typeface = Typeface.DEFAULT_BOLD
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(8), 0, dp(12), 0)
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val chips = mutableListOf<TextView>()
        fun paint(sel: Float) = chips.forEachIndexed { i, c ->
            val on = SPEEDS[i] == sel
            c.setTextColor(if (on) Color.BLACK else Color.WHITE)
            c.background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.WHITE); setColor(if (on) Color.WHITE else 0x33000000) }
        }
        SPEEDS.forEach { s ->
            val label = (if (s % 1f == 0f) s.toInt().toString() else s.toString()) + "x"
            val c = TextView(this).apply {
                text = label; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(12), dp(6), dp(12), dp(6)); contentDescription = "Speed $label"
                setOnClickListener { player?.setPlaybackSpeed(s); paint(s); prefs.edit().putFloat("speed", s).apply() }
            }
            chips += c
            bar.addView(c, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(6) })
        }
        root.addView(bar, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))

        val error = TextView(this).apply {
            text = "This video could not play.\nVideos stream from the internet: check the connection and try again."
            setTextColor(Color.WHITE); textSize = 16f; gravity = Gravity.CENTER; visibility = View.GONE
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        root.addView(error, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
        setContentView(root)

        // the top bar shows and hides with the player's own controls
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v -> bar.visibility = v })

        val speed = prefs.getFloat("speed", 1f)
        paint(speed)
        player = ExoPlayer.Builder(this).setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000).build().also { p ->
            view.player = p
            p.setMediaItem(MediaItem.fromUri(url))
            p.setPlaybackSpeed(speed)
            val at = prefs.getLong(url, 0L)
            if (at > 5_000) p.seekTo(at - 2_000)
            p.addListener(object : Player.Listener {
                override fun onPlayerError(e: PlaybackException) { error.visibility = View.VISIBLE }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) prefs.edit().remove(url).apply()
                    if (state == Player.STATE_READY) error.visibility = View.GONE
                }
            })
            p.prepare(); p.playWhenReady = true
        }
    }

    override fun onPause() {
        super.onPause()
        player?.let { p -> if (p.playbackState != Player.STATE_ENDED) prefs.edit().putLong(url, p.currentPosition).apply(); p.pause() }
    }

    override fun onDestroy() {
        player?.release(); player = null
        super.onDestroy()
    }
}
