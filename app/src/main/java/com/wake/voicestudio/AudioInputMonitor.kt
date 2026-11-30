package com.wake.voicestudio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import kotlin.math.sqrt

/**
 * Captures microphone input and reports a normalized signal level.
 * It does not play audio back or route audio into other applications.
 */
class AudioInputMonitor {
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var worker: Thread? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun start(
        onLevel: (Float) -> Unit,
        onError: (String) -> Unit
    ) {
        stop()

        val sampleRate = 44100
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            mainHandler.post { onError("Thiết bị không hỗ trợ cấu hình microphone này.") }
            return
        }

        val audioRecord = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, 4096)
            )
        } catch (_: SecurityException) {
            mainHandler.post { onError("Chưa được cấp quyền microphone.") }
            return
        } catch (_: Exception) {
            mainHandler.post { onError("Không thể khởi tạo microphone trên thiết bị này.") }
            return
        }

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            mainHandler.post { onError("Microphone không thể khởi tạo.") }
            return
        }

        recorder = audioRecord
        try {
            audioRecord.startRecording()
        } catch (_: Exception) {
            recorder = null
            audioRecord.release()
            mainHandler.post { onError("Không thể bắt đầu thu âm.") }
            return
        }

        worker = Thread({
            val samples = ShortArray(1024)
            while (!Thread.currentThread().isInterrupted && recorder === audioRecord) {
                val count = audioRecord.read(samples, 0, samples.size)
                if (count > 0) {
                    var sum = 0.0
                    for (i in 0 until count) {
                        val value = samples[i].toDouble() / 32768.0
                        sum += value * value
                    }
                    val rms = sqrt(sum / count).toFloat().coerceIn(0f, 1f)
                    mainHandler.post {
                        if (recorder === audioRecord) onLevel(rms)
                    }
                } else if (count < 0) {
                    mainHandler.post { onError("Đã xảy ra lỗi khi đọc tín hiệu microphone ($count).") }
                    break
                }
            }
        }, "WakeAudioInput").apply {
            priority = Thread.NORM_PRIORITY
            start()
        }
    }

    fun stop() {
        val oldRecorder = recorder
        val oldWorker = worker
        recorder = null
        worker = null

        try {
            oldRecorder?.stop()
        } catch (_: Exception) {
            // Recorder may not have started.
        }
        try {
            oldWorker?.interrupt()
            oldWorker?.join(300)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        try {
            oldRecorder?.release()
        } catch (_: Exception) {
            // Release best-effort during lifecycle cleanup.
        }
    }
}
