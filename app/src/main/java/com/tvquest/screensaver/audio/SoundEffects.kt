package com.tvquest.screensaver.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.tvquest.screensaver.engine.DpadDirection
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.sin

class SoundEffects(private val isEnabledProvider: () -> Boolean) {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val playGeneration = AtomicLong(0L)
    private val activeTrack = AtomicReference<AudioTrack?>(null)

    private val directionBuffers: Map<DpadDirection, ShortArray> by lazy {
        mapOf(
            DpadDirection.UP to synthesize(listOf(Note(659.25, 190, 0.34))),     // E5 (high)
            DpadDirection.RIGHT to synthesize(listOf(Note(523.25, 190, 0.34))),  // C5 (mid-high)
            DpadDirection.DOWN to synthesize(listOf(Note(392.00, 190, 0.36))),   // G4 (mid-low)
            DpadDirection.LEFT to synthesize(listOf(Note(293.66, 190, 0.38)))    // D4 (low)
        )
    }

    private val wrongBuffer: ShortArray by lazy {
        synthesize(
            listOf(
                Note(233.08, 120, 0.30), // Bb3
                Note(196.00, 210, 0.30)  // G3
            )
        )
    }

    private val roundClearedBuffer: ShortArray by lazy {
        synthesize(
            listOf(
                Note(523.25, 100, 0.30), // C5
                Note(659.25, 100, 0.30), // E5
                Note(783.99, 170, 0.34)  // G5
            )
        )
    }

    private val victoryBuffer: ShortArray by lazy {
        synthesize(
            listOf(
                Note(523.25, 100, 0.32),  // C5
                Note(659.25, 100, 0.32),  // E5
                Note(783.99, 100, 0.32),  // G5
                Note(1046.50, 300, 0.38)  // C6
            )
        )
    }

    fun playDirectionTone(direction: DpadDirection) {
        val buf = directionBuffers[direction] ?: return
        playBuffer(buf, durationMs = 190L)
    }

    fun playWrong() {
        playBuffer(wrongBuffer, durationMs = 330L)
    }

    fun playRoundCleared() {
        playBuffer(roundClearedBuffer, durationMs = 370L)
    }

    fun playVictory() {
        playBuffer(victoryBuffer, durationMs = 600L)
    }

    fun release() {
        playGeneration.incrementAndGet()
        stopActiveTrack()
        executor.shutdownNow()
    }

    private fun stopActiveTrack() {
        val prev = activeTrack.getAndSet(null) ?: return
        try {
            if (prev.playState == AudioTrack.PLAYSTATE_PLAYING) {
                prev.stop()
            }
        } catch (_: Exception) {
            // Ignore stop errors on already-stopped track
        }
        try {
            prev.release()
        } catch (_: Exception) {
            // Ignore release errors
        }
    }

    private fun playBuffer(buffer: ShortArray, durationMs: Long) {
        if (!isEnabledProvider() || buffer.isEmpty()) return
        val gen = playGeneration.incrementAndGet()
        stopActiveTrack()
        try {
            executor.execute {
                if (playGeneration.get() != gen) return@execute
                try {
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(buffer.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()

                    if (playGeneration.get() != gen) {
                        track.release()
                        return@execute
                    }

                    activeTrack.set(track)
                    track.write(buffer, 0, buffer.size)
                    track.play()

                    // Poll briefly so a newer tone can preempt immediately without queuing lag
                    val endAt = System.currentTimeMillis() + durationMs + 35L
                    while (System.currentTimeMillis() < endAt && playGeneration.get() == gen) {
                        Thread.sleep(15L)
                    }

                    if (activeTrack.compareAndSet(track, null)) {
                        try {
                            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                                track.stop()
                            }
                        } catch (_: Exception) {
                            // Ignore
                        }
                        try {
                            track.release()
                        } catch (_: Exception) {
                            // Ignore
                        }
                    }
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                } catch (_: Exception) {
                    // Never crash screensaver on audio hardware quirks
                }
            }
        } catch (_: Exception) {
            // Executor already shut down
        }
    }

    private fun synthesize(notes: List<Note>): ShortArray {
        val totalSamples = notes.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 }
        if (totalSamples <= 0) return ShortArray(0)
        val buffer = ShortArray(totalSamples)
        var offset = 0
        for (note in notes) {
            val count = (SAMPLE_RATE * note.durationMs) / 1000
            val fadeSamples = (SAMPLE_RATE * 12) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val raw = 0.85 * sin(2.0 * PI * note.freqHz * t) +
                    0.15 * sin(4.0 * PI * note.freqHz * t)
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                    else -> 1.0
                }.coerceIn(0.0, 1.0)
                buffer[offset + i] = (raw * env * note.volume * Short.MAX_VALUE).toInt().toShort()
            }
            offset += count
        }
        return buffer
    }

    private data class Note(val freqHz: Double, val durationMs: Int, val volume: Double)

    companion object {
        private const val SAMPLE_RATE = 48000
    }
}
