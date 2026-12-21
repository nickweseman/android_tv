package com.tvquest.screensaver.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.tvquest.screensaver.engine.DpadDirection
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

class SoundEffects(private val isEnabledProvider: () -> Boolean) {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    fun playDirectionTone(direction: DpadDirection) {
        val freq = when (direction) {
            DpadDirection.UP -> 523.25     // C5
            DpadDirection.RIGHT -> 659.25  // E5
            DpadDirection.DOWN -> 783.99   // G5
            DpadDirection.LEFT -> 1046.50  // C6
        }
        playNotes(listOf(Note(freq, 190, 0.32)))
    }

    fun playWrong() {
        playNotes(
            listOf(
                Note(233.08, 120, 0.28), // Bb3
                Note(196.00, 210, 0.28)  // G3
            )
        )
    }

    fun playRoundCleared() {
        playNotes(
            listOf(
                Note(523.25, 110, 0.30), // C5
                Note(659.25, 110, 0.30), // E5
                Note(783.99, 180, 0.34)  // G5
            )
        )
    }

    fun playVictory() {
        playNotes(
            listOf(
                Note(523.25, 110, 0.32),  // C5
                Note(659.25, 110, 0.32),  // E5
                Note(783.99, 110, 0.32),  // G5
                Note(1046.50, 320, 0.38)  // C6
            )
        )
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun playNotes(notes: List<Note>) {
        if (!isEnabledProvider()) return
        try {
            executor.execute {
                try {
                    val sampleRate = 22050
                    val totalSamples = notes.sumOf { (sampleRate * it.durationMs) / 1000 }
                    if (totalSamples <= 0) return@execute
                    val buffer = ShortArray(totalSamples)
                    var offset = 0
                    for (note in notes) {
                        val count = (sampleRate * note.durationMs) / 1000
                        val fadeSamples = (sampleRate * 12) / 1000
                        for (i in 0 until count) {
                            val t = i.toDouble() / sampleRate
                            // Warm tone: fundamental + subtle octave harmonic
                            val raw = 0.82 * sin(2.0 * PI * note.freqHz * t) +
                                0.18 * sin(4.0 * PI * note.freqHz * t)
                            val env = when {
                                i < fadeSamples -> i.toDouble() / fadeSamples
                                i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                                else -> 1.0
                            }.coerceIn(0.0, 1.0)
                            buffer[offset + i] = (raw * env * note.volume * Short.MAX_VALUE).toInt().toShort()
                        }
                        offset += count
                    }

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
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(buffer.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()

                    track.write(buffer, 0, buffer.size)
                    track.play()
                    val sleepMs = notes.sumOf { it.durationMs } + 40L
                    Thread.sleep(sleepMs)
                    track.stop()
                    track.release()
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

    private data class Note(val freqHz: Double, val durationMs: Int, val volume: Double)
}
