package com.appsc.prep.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File

/** Playback speeds offered under the video. */
val VIDEO_SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * A notes page's video (videos.json: "book:row:sub" -> an https link, streamed; or "asset:video/<id>.mp4"), full
 * screen with play / pause / seek controls and a speed choice (0.75x to 2x). Shows a spinner while it loads and says so
 * when it cannot play (no internet).
 */
@Composable
fun VideoDialog(src: String, onClose: () -> Unit) {
    var speed by remember { mutableFloatStateOf(1f) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun apply(mp: MediaPlayer?, s: Float) {
        if (mp == null || Build.VERSION.SDK_INT < 23) return
        runCatching { val playing = mp.isPlaying; mp.playbackParams = mp.playbackParams.setSpeed(s); if (!playing) mp.pause() }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                modifier = Modifier.fillMaxSize().padding(top = 48.dp, bottom = 72.dp),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controls = MediaController(ctx)
                        controls.setAnchorView(this)
                        setMediaController(controls)
                        if (src.startsWith("asset:")) {
                            val name = src.removePrefix("asset:")
                            val f = File(ctx.cacheDir, name.replace('/', '_'))
                            if (!f.exists()) ctx.assets.open(name).use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                            setVideoPath(f.absolutePath)
                        } else setVideoURI(Uri.parse(src))
                        setOnPreparedListener { mp -> player = mp; loading = false; start(); apply(mp, speed); controls.show(3000) }
                        setOnInfoListener { _, what, _ ->
                            if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) loading = true
                            if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END || what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) loading = false
                            false
                        }
                        setOnErrorListener { _, _, _ -> loading = false; failed = true; true }
                        setOnCompletionListener { controls.show(0) }
                    }
                },
                onRelease = { it.stopPlayback(); player = null },
            )
            if (loading && !failed) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            if (failed) Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("This video could not play.", style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                Text("Videos stream from the internet: check the connection and try again.", style = TextStyle(color = Color(0xFFB0BEC5), fontSize = 14.sp))
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                Icon(Icons.Filled.Close, "Close video", tint = Color.White)
            }
            // speed: 0.75x, 1x, 1.25x, 1.5x, 2x
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
                VIDEO_SPEEDS.forEach { s ->
                    val on = s == speed
                    val label = (if (s % 1f == 0f) s.toInt().toString() else s.toString()) + "x"
                    Text(label, style = TextStyle(color = if (on) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 5.dp)
                            .background(if (on) Color.White else Color.Transparent, RoundedCornerShape(16.dp))
                            .border(1.dp, Color.White, RoundedCornerShape(16.dp))
                            .clickable { speed = s; apply(player, s) }
                            .semantics { contentDescription = "Speed $label" }
                            .padding(horizontal = 14.dp, vertical = 7.dp))
                }
            }
        }
    }
}
