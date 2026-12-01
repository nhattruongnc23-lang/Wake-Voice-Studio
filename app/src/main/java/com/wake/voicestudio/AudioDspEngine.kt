package com.wake.voicestudio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.Process
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * First real-time DSP path: microphone -> bass/treble shelves -> noise gate -> optional local monitor.
 * Local monitoring is not a virtual microphone and is not routed into Discord.
 */
class AudioDspEngine {
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var track: AudioTrack? = null
    @Volatile private var echoCanceler: AcousticEchoCanceler? = null
    @Volatile private var worker: Thread? = null
    @Volatile private var running = false
    @Volatile private var monitorEnabled = false
    @Volatile var bassDb: Float = 0f
    @Volatile var trebleDb: Float = 0f
    @Volatile var gateThresholdDb: Float = -48f

    fun setMonitorEnabled(enabled: Boolean) {
        monitorEnabled = enabled
    }

    fun start(onLevel: (Float) -> Unit, onError: (String) -> Unit) {
        stop()
        val rate = 44100
        val minIn = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val minOut = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minIn <= 0 || minOut <= 0) {
            onError("Thiết bị không hỗ trợ cấu hình âm thanh này.")
            return
        }

        val input = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minIn, 8192))
        } catch (_: Exception) {
            onError("Không thể khởi tạo microphone.")
            return
        }
        if (input.state != AudioRecord.STATE_INITIALIZED) {
            input.release()
            onError("Microphone không thể khởi tạo.")
            return
        }

        val output = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build())
                .setAudioFormat(AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
                .setBufferSizeInBytes(maxOf(minOut, 8192))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            input.release()
            onError("Không thể khởi tạo audio output.")
            return
        }

        if (output.state != AudioTrack.STATE_INITIALIZED) {
            input.release()
            output.release()
            onError("Audio output không thể khởi tạo.")
            return
        }

        recorder = input
        track = output
        // Platform AEC reduces speaker-to-microphone echo when supported by the device.
        echoCanceler = try {
            if (AcousticEchoCanceler.isAvailable()) {
                AcousticEchoCanceler.create(input.audioSessionId)?.apply { enabled = true }
            } else null
        } catch (_: Exception) {
            null
        }
        try {
            input.startRecording()
            output.play()
        } catch (_: Exception) {
            stop()
            onError("Không thể bắt đầu audio engine.")
            return
        }

        running = true
        worker = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val inputBuffer = ShortArray(512)
            val outputBuffer = ShortArray(512)
            var bassFilter = Biquad()
            var trebleFilter = Biquad()
            var lastBass = Float.NaN
            var lastTreble = Float.NaN
            var gateGain = 1f

            while (running && !Thread.currentThread().isInterrupted) {
                val count = input.read(inputBuffer, 0, inputBuffer.size, AudioRecord.READ_BLOCKING)
                if (count <= 0) {
                    if (count < 0 && running) onError("Lỗi đọc microphone: $count")
                    break
                }

                val b = bassDb.coerceIn(-12f, 12f)
                val t = trebleDb.coerceIn(-12f, 12f)
                if (b != lastBass) {
                    bassFilter = Biquad.lowShelf(rate.toFloat(), 180f, b)
                    lastBass = b
                }
                if (t != lastTreble) {
                    trebleFilter = Biquad.highShelf(rate.toFloat(), 3500f, t)
                    lastTreble = t
                }

                var sum = 0.0
                for (i in 0 until count) {
                    val x = inputBuffer[i] / 32768f
                    sum += x * x
                    var y = bassFilter.process(x)
                    y = trebleFilter.process(y)

                    val frameDb = if (sum <= 1e-12) -120f else (10.0 * kotlin.math.log10(sum / (i + 1))).toFloat()
                    val targetGain = if (frameDb < gateThresholdDb) 0.08f else 1f
                    gateGain += (targetGain - gateGain) * if (targetGain < gateGain) 0.18f else 0.035f
                    y *= gateGain
                    outputBuffer[i] = (y.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                }

                val rms = sqrt(sum / count).toFloat().coerceIn(0f, 1f)
                onLevel(rms)
                if (monitorEnabled) {
                    output.write(outputBuffer, 0, count, AudioTrack.WRITE_BLOCKING)
                }
            }
            running = false
        }, "WakeDspAudio").apply { start() }
    }

    fun stop() {
        running = false
        val oldWorker = worker
        worker = null
        try { recorder?.stop() } catch (_: Exception) {}
        try { oldWorker?.interrupt(); oldWorker?.join(400) } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        try { echoCanceler?.enabled = false; echoCanceler?.release() } catch (_: Exception) {}
        echoCanceler = null
        try { track?.pause(); track?.flush(); track?.stop() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        try { track?.release() } catch (_: Exception) {}
        recorder = null
        track = null
    }
}

private class Biquad(
    private var b0: Double = 1.0,
    private var b1: Double = 0.0,
    private var b2: Double = 0.0,
    private var a1: Double = 0.0,
    private var a2: Double = 0.0
) {
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    fun process(input: Float): Float {
        val x = input.toDouble()
        val y = b0*x + b1*x1 + b2*x2 - a1*y1 - a2*y2
        x2 = x1; x1 = x; y2 = y1; y1 = y
        return y.toFloat()
    }

    companion object {
        fun lowShelf(sampleRate: Float, frequency: Float, gainDb: Float): Biquad =
            shelf(sampleRate, frequency, gainDb, true)

        fun highShelf(sampleRate: Float, frequency: Float, gainDb: Float): Biquad =
            shelf(sampleRate, frequency, gainDb, false)

        private fun shelf(sr: Float, freq: Float, db: Float, low: Boolean): Biquad {
            val a = 10.0.pow(db / 40.0)
            val w = 2.0 * PI * freq / sr
            val c = cos(w)
            val s = sin(w)
            val alpha = s / 2.0 * sqrt(2.0)
            val two = 2.0 * sqrt(a) * alpha
            val coeffs = if (low) {
                doubleArrayOf(
                    a*((a+1)-(a-1)*c+two),
                    2*a*((a-1)-(a+1)*c),
                    a*((a+1)-(a-1)*c-two),
                    (a+1)+(a-1)*c+two,
                    -2*((a-1)+(a+1)*c),
                    (a+1)+(a-1)*c-two
                )
            } else {
                doubleArrayOf(
                    a*((a+1)+(a-1)*c+two),
                    -2*a*((a-1)+(a+1)*c),
                    a*((a+1)+(a-1)*c-two),
                    (a+1)-(a-1)*c+two,
                    2*((a-1)-(a+1)*c),
                    (a+1)-(a-1)*c-two
                )
            }
            val b0 = coeffs[0]
            val b1 = coeffs[1]
            val b2 = coeffs[2]
            val a0 = coeffs[3]
            val a1 = coeffs[4]
            val a2 = coeffs[5]
            return Biquad(b0/a0,b1/a0,b2/a0,a1/a0,a2/a0)
        }
    }
}
