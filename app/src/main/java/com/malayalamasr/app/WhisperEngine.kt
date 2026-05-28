package com.malayalamasr.app

import android.util.Log

class WhisperEngine {

    companion object {
        private const val TAG = "WhisperEngine"
        init {
            System.loadLibrary("whisper_jni")
        }
    }

    private external fun loadModelNative(modelPath: String): Boolean
    private external fun transcribeNative(audioData: FloatArray): String
    private external fun isModelLoadedNative(): Boolean
    private external fun freeModelNative()

    fun loadModel(modelPath: String): Boolean {
        Log.i(TAG, "Loading model from: $modelPath")
        return try {
            loadModelNative(modelPath)
        } catch (e: Exception) {
            Log.e(TAG, "loadModel failed: ${e.message}")
            false
        }
    }

    fun transcribe(audio: FloatArray): String {
        if (!isModelLoaded()) return "[Model not loaded]"
        return try {
            transcribeNative(audio)
        } catch (e: Exception) {
            Log.e(TAG, "transcribe failed: ${e.message}")
            "[Error: ${e.message}]"
        }
    }

    fun isModelLoaded(): Boolean = try {
        isModelLoadedNative()
    } catch (e: Exception) { false }

    fun release() = try {
        freeModelNative()
    } catch (e: Exception) {
        Log.e(TAG, "release failed: ${e.message}")
    }
}