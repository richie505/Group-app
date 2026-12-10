package com.appsc.prep.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.appsc.prep.data.Sfx
import com.appsc.prep.data.SfxSynth
import java.util.concurrent.Executors

/**
 * Plays the app's sound effects ([SfxSynth]): each made once and kept as a static track, played on a worker thread
 * so a tap never waits for it. Game sounds (not media): they follow the phone's media volume and do not stop music.
 */
object SoundPlayer {
    private val worker = Executors.newSingleThreadExecutor()
    private val tracks = HashMap<Sfx, AudioTrack>()

    private fun track(s: Sfx): AudioTrack = tracks.getOrPut(s) {
        val pcm = SfxSynth.pcm(s)
        AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SfxSynth.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
            .also { it.write(pcm, 0, pcm.size) }
    }

    fun play(s: Sfx) {
        worker.execute {
            runCatching {
                val t = track(s)
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
                t.reloadStaticData()
                t.play()
            }
        }
    }
}
