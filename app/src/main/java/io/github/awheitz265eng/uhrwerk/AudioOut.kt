package io.github.awheitz265eng.uhrwerk

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import uhrwerk.core.Synth

/** Streams the synthesizer output to the speaker on its own thread. */
class AudioOut(private val synth: Synth) {
    @Volatile private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread({ pump() }, "uhrwerk-audio").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        try {
            thread?.join(600)
        } catch (_: InterruptedException) {
        }
        thread = null
    }

    private fun pump() {
        var track: AudioTrack? = null
        try {
            val rate = synth.rate
            val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(rate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(min, 480 * 2 * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
            val buffer = ShortArray(480)
            track.play()
            while (running) {
                synth.render(buffer, buffer.size)
                if (track.write(buffer, 0, buffer.size) < 0) break
            }
        } catch (_: Exception) {
            // No audio device or it was taken away: the game simply stays silent.
        } finally {
            try {
                track?.stop()
            } catch (_: Exception) {
            }
            track?.release()
        }
    }
}
