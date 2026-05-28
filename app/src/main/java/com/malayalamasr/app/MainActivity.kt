package com.malayalamasr.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.io.File

class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG          = "MainActivity"
        private const val PERM_REQUEST = 100
        private const val MODEL_FILE   = "ggml-model.bin"
    }

    private lateinit var whisperEngine : WhisperEngine
    private lateinit var audioRecorder : AudioRecorder

    private lateinit var btnRecord    : Button
    private lateinit var tvStatus     : TextView
    private lateinit var tvTranscript : TextView

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var modelLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        whisperEngine = WhisperEngine()
        audioRecorder = AudioRecorder()

        btnRecord    = findViewById(R.id.btnRecord)
        tvStatus     = findViewById(R.id.tvStatus)
        tvTranscript = findViewById(R.id.tvTranscript)

        btnRecord.isEnabled = false
        btnRecord.setOnClickListener { toggleRecording() }

        requestPermissions()

        // Auto-load model on startup
        autoLoadModel()
    }

    private fun getModelPath(): String {
        val dest = File(filesDir, MODEL_FILE)
        if (!dest.exists()) {
            tvStatus.text = "⏳ Extracting model… first launch only"
            assets.open(MODEL_FILE).use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        return dest.absolutePath
    }

    private fun autoLoadModel() {
        tvStatus.text = "⏳ Loading model…"

        scope.launch {
            val path = withContext(Dispatchers.IO) { getModelPath() }
            val ok   = withContext(Dispatchers.IO) { whisperEngine.loadModel(path) }

            if (ok) {
                modelLoaded = true
                btnRecord.isEnabled = true
                tvStatus.text = "✅ Ready — tap Record to speak"
            } else {
                tvStatus.text = "❌ Failed to load model"
            }
        }
    }

    private fun toggleRecording() {
        if (!modelLoaded) return
        if (audioRecorder.isRecording()) stopAndTranscribe()
        else startRecording()
    }

    private fun startRecording() {
        if (!hasMicPerm()) { requestPermissions(); return }
        audioRecorder.startRecording()
        btnRecord.text    = "⏹  Stop"
        tvTranscript.text = ""
        tvStatus.text     = "🎙 Recording… speak Malayalam now"
    }

    private fun stopAndTranscribe() {
        btnRecord.text      = "🎙  Record"
        btnRecord.isEnabled = false
        tvStatus.text       = "⏳ Processing…"

        scope.launch {
            val audio  = withContext(Dispatchers.IO) { audioRecorder.stopRecording() }
            val secs   = audio.size / AudioRecorder.SAMPLE_RATE.toFloat()
            tvStatus.text = "⏳ Transcribing ${String.format("%.1f", secs)}s…"

            val result = withContext(Dispatchers.IO) { whisperEngine.transcribe(audio) }

            tvTranscript.text   = result
            tvStatus.text       = "✅ Done!"
            btnRecord.isEnabled = true
        }
    }

    private fun hasMicPerm() =
        ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    private fun requestPermissions() {
        ActivityCompat.requestPermissions(
            this, arrayOf(Manifest.permission.RECORD_AUDIO), PERM_REQUEST
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_REQUEST) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                tvStatus.text = "⏳ Loading model…"
            } else {
                tvStatus.text = "❌ Microphone permission denied"
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        whisperEngine.release()
    }
}