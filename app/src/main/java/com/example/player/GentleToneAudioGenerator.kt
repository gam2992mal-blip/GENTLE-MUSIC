package com.example.player

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates warm, royalty-free ambient harmonic WAV clips in cacheDir for tracks whose
 * audioUrl starts with "local://synth/". Real HTTPS licensed URLs stream directly via Media3.
 */
object GentleToneAudioGenerator {
    private const val SAMPLE_RATE = 22050

    suspend fun resolveAudioUri(context: Context, audioUrl: String, durationSec: Long): Uri =
        withContext(Dispatchers.IO) {
            if (!audioUrl.startsWith("local://synth/")) {
                return@withContext Uri.parse(audioUrl)
            }
            val key = audioUrl.removePrefix("local://synth/").replace(Regex("[^a-zA-Z0-9_]"), "_")
            val dir = File(context.applicationContext.cacheDir, "gentle_synth").apply { mkdirs() }
            val outFile = File(dir, "$key.wav")
            if (outFile.exists() && outFile.length() > 1024L) {
                return@withContext Uri.fromFile(outFile)
            }
            val clampedSec = durationSec.coerceIn(18L, 48L).toInt()
            val totalSamples = SAMPLE_RATE * clampedSec
            val dataBytes = ByteArray(totalSamples * 2)
            val buffer = ByteBuffer.wrap(dataBytes).order(ByteOrder.LITTLE_ENDIAN)

            val chords = chordProgressionFor(key)
            val chordLen = (totalSamples / chords.size).coerceAtLeast(1)

            for (i in 0 until totalSamples) {
                val chordIdx = (i / chordLen).coerceAtMost(chords.lastIndex)
                val posInChord = (i % chordLen).toDouble() / chordLen.toDouble()
                val t = i.toDouble() / SAMPLE_RATE.toDouble()
                val freqs = chords[chordIdx]

                // Smooth envelope per chord + soft global fade in/out
                val chordEnv = sin(posInChord * PI).coerceIn(0.15, 1.0)
                val globalFade = when {
                    i < SAMPLE_RATE -> i.toDouble() / SAMPLE_RATE
                    i > totalSamples - SAMPLE_RATE -> (totalSamples - i).toDouble() / SAMPLE_RATE
                    else -> 1.0
                }
                val pulse = 0.85 + 0.15 * sin(2.0 * PI * 0.5 * t)
                var sample = 0.0
                freqs.forEachIndexed { idx, f ->
                    val weight = if (idx == 0) 0.42 else 0.24
                    sample += weight * sin(2.0 * PI * f * t)
                }
                // Gentle bell shimmer overtone
                val melodyFreq = freqs[chordIdx % freqs.size] * 2.0
                sample += 0.12 * sin(2.0 * PI * melodyFreq * t) * sin(posInChord * PI)

                val finalVal = (sample * chordEnv * globalFade * pulse * 0.55 * Short.MAX_VALUE)
                    .toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                buffer.putShort(finalVal)
            }

            FileOutputStream(outFile).use { fos ->
                writeWavHeader(fos, dataBytes.size, SAMPLE_RATE)
                fos.write(dataBytes)
            }
            Uri.fromFile(outFile)
        }

    private fun chordProgressionFor(key: String): List<DoubleArray> = when {
        key.contains("nile") -> listOf(
            doubleArrayOf(146.83, 220.00, 293.66, 349.23), // Dm
            doubleArrayOf(130.81, 196.00, 261.63, 329.63), // C
            doubleArrayOf(116.54, 174.61, 233.08, 293.66), // Bb
            doubleArrayOf(110.00, 164.81, 220.00, 277.18), // A
        )
        key.contains("cairo") -> listOf(
            doubleArrayOf(164.81, 246.94, 329.63, 392.00), // Em
            doubleArrayOf(130.81, 196.00, 261.63, 329.63), // C
            doubleArrayOf(196.00, 246.94, 293.66, 392.00), // G
            doubleArrayOf(146.83, 220.00, 293.66, 369.99), // D
        )
        key.contains("podcast") || key.contains("book") -> listOf(
            doubleArrayOf(130.81, 196.00, 246.94, 329.63), // Cmaj7
            doubleArrayOf(110.00, 164.81, 220.00, 261.63), // Am
            doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
            doubleArrayOf(196.00, 246.94, 293.66, 392.00), // G
        )
        key.contains("ocean") -> listOf(
            doubleArrayOf(174.61, 220.00, 261.63, 329.63),
            doubleArrayOf(146.83, 174.61, 220.00, 293.66),
            doubleArrayOf(130.81, 196.00, 261.63, 329.63),
            doubleArrayOf(116.54, 174.61, 233.08, 293.66),
        )
        else -> listOf(
            doubleArrayOf(220.00, 261.63, 329.63, 392.00), // Am7
            doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
            doubleArrayOf(130.81, 196.00, 261.63, 329.63), // Cmaj7
            doubleArrayOf(146.83, 220.00, 261.63, 329.63), // Dm7
        )
    }

    private fun writeWavHeader(out: FileOutputStream, dataSize: Int, sampleRate: Int) {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        val byteRate = sampleRate * 2
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16) // PCM chunk size
        header.putShort(1) // PCM format
        header.putShort(1) // mono
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(2) // block align
        header.putShort(16) // bits per sample
        header.put("data".toByteArray())
        header.putInt(dataSize)
        out.write(header.array())
    }
}
