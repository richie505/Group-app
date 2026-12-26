package com.appsc.prep.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File

/**
 * A notes page's video (videos.json: "book:row:sub" -> "asset:video/<id>.mp4" or an https link), full screen with
 * play / pause / seek controls. A video inside the app is copied to the cache once (VideoView plays files and links).
 */
@Composable
fun VideoDialog(src: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                modifier = Modifier.fillMaxSize().padding(vertical = 24.dp),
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
                        setOnPreparedListener { start(); controls.show(3000) }
                        setOnCompletionListener { controls.show(0) }
                    }
                },
                onRelease = { it.stopPlayback() },
            )
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(Icons.Filled.Close, "Close video", tint = Color.White)
            }
        }
    }
}
