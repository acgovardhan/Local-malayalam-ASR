package com.malayalamasr.app

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log

class AudioRecorder {

    companion object {
        private const val TAG      = "AudioRecorder"
        const val SAMPLE_RATE      = 16000
        private const val CHANNEL  = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }

    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private val recordedData = mutableListOf<Short>()

    fun startRecording() {
        if (isRecording) return

        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, CHANNEL, ENCODING
        ).coerceAtLeast(8192)

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE, CHANNEL, ENCODING, bufferSize
        )

        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            return
        }

        recordedData.clear()
        isRecording = true
        audioRecord?.startRecording()
        Log.i(TAG, "Recording started at ${SAMPLE_RATE}Hz")

        Thread {
            val buffer = ShortArray(bufferSize / 2)
            while (isRecording) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                if (read > 0) {
                    synchronized(recordedData) {
                        for (i in 0 until read) recordedData.add(buffer[i])
                    }
                }
            }
        }.start()
    }

    fun stopRecording(): FloatArray {
        isRecording = false
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
        Log.i(TAG, "Stopped. ${recordedData.size} samples captured")

        return synchronized(recordedData) {
            FloatArray(recordedData.size) { i ->
                recordedData[i] / 32768.0f
            }
        }
    }

    fun isRecording() = isRecording
}