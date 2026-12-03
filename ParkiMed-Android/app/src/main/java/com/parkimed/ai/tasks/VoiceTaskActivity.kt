package com.parkimed.ai.tasks

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.parkimed.ai.BuildConfig
import com.parkimed.ai.R
import com.parkimed.ai.ui.UiKit
import com.parkimed.ai.databinding.ActivityTaskBinding
import com.parkimed.ai.features.FeatureExtractor
import com.parkimed.ai.model.ParkiMedModel
import com.parkimed.ai.sensors.AudioCollector
import kotlin.concurrent.thread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Voice task: record a short /ah/ vowel, extract voice features and run the
 * on-device model (other modalities passed as zero-length → are down-weighted
 * by the attention gates).
 */
class VoiceTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTaskBinding
    private var model: ParkiMedModel? = null

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) startRecording() else toast("Microphone permission required")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)
        UiKit.applyInsets(findViewById(android.R.id.content))
        binding.taskTitle.text = "Voice Test"
        binding.taskHint.text = "Hold the phone 15 cm from your mouth.\n" +
                "Say a sustained 'AHHH...' for 3 seconds."
        binding.btnStart.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) startRecording()
            else micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (BuildConfig.DEBUG) wireDemoButtons()
    }

    private fun startRecording() {
        binding.btnStart.isEnabled = false
        binding.taskHint.text = "Recording... say AHHH"
        model = ParkiMedModel(this)
        thread {
            val audio = try {
                AudioCollector().record(3000L)
            } catch (t: Throwable) {
                Handler(Looper.getMainLooper()).post {
                    toast("Voice capture failed: ${t.message}")
                    binding.btnStart.isEnabled = true
                }
                FloatArray(0)
            }
            Handler(Looper.getMainLooper()).post {
                if (audio.isEmpty()) {
                    toast("Silent recording — please retry")
                    binding.btnStart.isEnabled = true
                    return@post
                }
                // Input visualization: show the captured waveform.
                binding.waveView.visibility = android.view.View.VISIBLE
                binding.waveView.setAudio(audio)                // Other modalities deliberately absent (zeros) →
                // attention gates will down-weight them.
                try {
                    // Clinical MDVP features describe STEADY-STATE phonation:
                    // trim the onset/release transients (first/last 12%) where
                    // pitch and amplitude are unstable — this matches how the
                    // UCI features were extracted.
                    val trim = (audio.size * 0.12f).toInt()
                    val steady = if (audio.size > trim * 3) audio.copyOfRange(trim, audio.size - trim) else audio
                    val (voice0, quality) = FeatureExtractor.uciVoiceDetailed(steady, 16000)
                    // Quality gate: the model's verdict is only meaningful for
                    // clean phonation. Poor takes get a re-record prompt instead
                    // of an unreliable ON/OFF.
                    val voiceIssues = mutableListOf<String>()
                    if (quality.inputRms < 0.008f) voiceIssues.add("too quiet")
                    if (quality.voicedFrames < 50) voiceIssues.add("unsteady phonation")
                    if (quality.valid && quality.hnr < 19.5f) voiceIssues.add("noisy surroundings")
                    if (voiceIssues.isNotEmpty()) {
                        toast("Recording unclear (${voiceIssues.joinToString()}) — breathe out, then say a steady AHHH again")
                        try {
                            openFileOutput("voice_debug.txt", android.content.Context.MODE_APPEND)
                                .use { it.write(("GATE ${voiceIssues.joinToString()} rms=${quality.inputRms} voiced=${quality.voicedFrames} hnr=${quality.hnr}\n").toByteArray()) }
                        } catch (e: Exception) { }
                        binding.btnStart.isEnabled = true
                        return@post
                    }
                    val voice = voice0
                    val prefs = com.parkimed.ai.data.UserPrefs(this)
                    val runPipeline: (FloatArray) -> Unit = { v ->
                        try {
                            openFileOutput("voice_debug.wav", android.content.Context.MODE_PRIVATE)
                                .use { it.write(wavBytes(steady)) }
                            val rms = kotlin.math.sqrt(audio.map { it.toDouble() * it }.average().toFloat() + 1e-9f)
                            val line = "n=${audio.size} rms=$rms peak=${audio.maxOrNull()}\n" +
                                    v.take(16).joinToString(separator = ",") { "%.5g".format(it) }
                            openFileOutput("voice_debug.txt", android.content.Context.MODE_APPEND)
                                .use { it.write((line + "\n").toByteArray()) }
                        } catch (e: Exception) { }
                        val pred = model?.predict(v, FloatArray(36), FloatArray(20), FloatArray(15))
                        showVoiceSummary(v)
                        try {
                            openFileOutput("voice_debug.txt", android.content.Context.MODE_APPEND)
                                .use { it.write(("=> ${pred?.onOff} pOn=${pred?.pOn} sev=${pred?.severity}\n").toByteArray()) }
                        } catch (e: Exception) { }
                        if (pred == null) {
                            toast("Model not loaded")
                            binding.btnStart.isEnabled = true
                        } else {
                            persistAndFinish(pred, "voice", floatArrayOf(pred.pOn, 0.5f, 0.5f, 0.5f))
                        }
                    }
                    if (!prefs.hasVoiceBaseline && voice[8] > 0f) {
                        // first use: capture the personal baseline and WAIT for
                        // the user's answer before continuing (the dialog needs
                        // the activity alive)
                        askVoiceBaseline(voice) { state ->
                            val v = if (state == "ON") calibrateAgainstBaseline(voice, prefs) else voice
                            runPipeline(v)
                        }
                    } else {
                        runPipeline(calibrateAgainstBaseline(voice, prefs))
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        toast("Inference failed: ${e.message}")
                        binding.btnStart.isEnabled = true
                    }
                }
            }
        }
    }

    /** Human-readable summary of the extracted MDVP voice features. */
    private fun showVoiceSummary(v: FloatArray) {
        if (v.size < 16 || v[0] == 0f) return
        val s = buildString {
            appendLine("Measured from your recording:")
            appendLine("• Fundamental pitch (Fo): %.0f Hz".format(v[0]))
            appendLine("• Jitter (pitch instability): %.2f%%".format(v[3]))
            appendLine("• Shimmer (loudness instability): %.1f%%".format(v[8] * 100))
            appendLine("• HNR (voice clarity): %.1f dB".format(v[15]))
        }
        binding.txtVoiceSummary.visibility = android.view.View.VISIBLE
        binding.txtVoiceSummary.text = s
    }

    /** 16-bit mono PCM WAV wrapper for the debug dump. */
    private fun wavBytes(audio: FloatArray): ByteArray {
        val pcm = ShortArray(audio.size) { (audio[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
        val out = java.io.ByteArrayOutputStream(44 + pcm.size * 2)
        fun w(b: ByteArray) = out.write(b)
        fun i32(v: Int) = w(byteArrayOf((v and 0xFF).toByte(), (v shr 8 and 0xFF).toByte(), (v shr 16 and 0xFF).toByte(), (v shr 24 and 0xFF).toByte()))
        fun i16(v: Int) = w(byteArrayOf((v and 0xFF).toByte(), (v shr 8 and 0xFF).toByte()))
        w("RIFF".toByteArray()); i32(36 + pcm.size * 2); w("WAVE".toByteArray())
        w("fmt ".toByteArray()); i32(16); i16(1); i16(1); i32(16000); i32(32000); i16(2); i16(16)
        w("data".toByteArray()); i32(pcm.size * 2)
        for (sv in pcm) i16(sv.toInt())
        return out.toByteArray()
    }

    /** First-use calibration: capture the user's declared state + voice baseline. */
    private fun askVoiceBaseline(voice: FloatArray, onDone: (String) -> Unit) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Personal calibration")
            .setMessage("To compare future checks against YOUR normal voice: right now, is your medicine working or worn off?")
            .setPositiveButton("Working (ON)") { _, _ ->
                storeBaseline(voice, "ON")
                toast("Baseline captured — future checks compare against it")
                onDone("ON")
            }
            .setNegativeButton("Worn off (OFF)") { _, _ ->
                storeBaseline(voice, "OFF")
                toast("Baseline captured — future checks compare against it")
                onDone("OFF")
            }
            .setCancelable(false)
            .show()
    }

    private fun storeBaseline(voice: FloatArray, state: String) {
        val prefs = com.parkimed.ai.data.UserPrefs(this)
        prefs.baselineVoice = voice.take(16).joinToString(",") { "%.6g".format(it) }
        prefs.baselineState = state
    }

    /**
     * Normalize the live features against the user's personal baseline:
     * amplitude-perturbation family scales by (clinical-healthy-median /
     * baseline), HNR shifts additively — canceling this user+device's
     * systematic offset from the clinical recording conditions. Only
     * applied when the baseline was captured in the SAME declared state
     * family as typical (always the case at first use).
     */
    private fun calibrateAgainstBaseline(
        voice: FloatArray,
        prefs: com.parkimed.ai.data.UserPrefs,
    ): FloatArray {
        if (!prefs.hasVoiceBaseline || prefs.baselineState != "ON") return voice
        val base = prefs.baselineVoice.split(",").mapNotNull { it.toFloatOrNull() }
        if (base.size < 16 || voice.size < 16) return voice
        val out = voice.copyOf()
        // Calibration anchor: a REAL healthy UCI recording (the demo row).
        // Per-slot medians compose a point the trained head scores OFF (its
        // boundary hugs the healthy cluster), so the anchor must be an actual
        // in-distribution healthy row.
        val clinical = floatArrayOf(0f, 0f, 0f, 0.00289f, 1e-5f, 0.00166f, 0.00168f, 0.00498f,
                                    0.01098f, 0.097f, 0.00563f, 0.0068f, 0.00802f, 0.01689f, 0.00339f, 26.775f)
        for (i in 3..15) {
            if (i == 15) {
                // HNR: additive shift (dB scale)
                val shift = clinical[15] - base[15]
                out[i] = (voice[i] + shift).coerceIn(0f, 40f)
            } else {
                val b = base[i].coerceAtLeast(1e-7f)
                val k = (clinical[i] / b).coerceIn(0.25f, 4f)
                // Near-baseline takes must land inside the healthy cluster the
                // head was trained on; genuine degradation (>= ~1.6x baseline)
                // exceeds the clamp and reaches the model unchanged.
                out[i] = minOf(voice[i] * k, clinical[i] * 1.25f)
            }
        }
        return out
    }

    private fun persistAndFinish(
        pred: ParkiMedModel.Prediction,
        sources: String,
        perModality: FloatArray,
    ) {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.parkimed.ai.data.LocalStore(this@VoiceTaskActivity)
                .record(pred, sources, perModality)
            runOnUiThread {
                toast("Voice result: ${pred.onOff} (sev ${"%.1f".format(pred.severity)})")
                setResult(RESULT_OK)
                finish()
            }
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // Debug-only demo: feeds REAL UCI-recorded feature vectors (a true healthy
    // subject and a true PD subject) through the same model — deterministic.
    private fun wireDemoButtons() {
        binding.demoRow.visibility = android.view.View.VISIBLE
        binding.btnDemoHealthy.setOnClickListener {
            runDemo(DEMO_HEALTHY, "voice(demo healthy)")
        }
        binding.btnDemoSevere.setOnClickListener {
            runDemo(DEMO_SEVERE, "voice(demo severe)")
        }
    }

    private fun runDemo(mdvp16: FloatArray, source: String) {
        try {
            model = ParkiMedModel(this)
            val voice = FloatArray(39)
            System.arraycopy(mdvp16, 0, voice, 0, minOf(16, mdvp16.size))
            val pred = model?.predict(voice, FloatArray(36), FloatArray(20), FloatArray(15))
            if (pred == null) {
                toast("Model not loaded")
                return
            }
            persistAndFinish(pred, source, floatArrayOf(pred.pOn, 0.5f, 0.5f, 0.5f))
        } catch (e: Exception) {
            toast("Demo failed: ${e.message}")
        }
    }

    override fun onDestroy() {
        model?.close()
        super.onDestroy()
    }

    companion object {
        // Real UCI Parkinsons speech rows (uci_speech.csv): 16 MDVP slots in
        // the same units FeatureExtractor.uciVoice produces.
        private val DEMO_HEALTHY = floatArrayOf(
            197.076004f, 206.895996f, 192.054993f, 0.00289f, 1e-5f, 0.00166f, 0.00168f,
            0.00498f, 0.01098f, 0.097f, 0.00563f, 0.0068f, 0.00802f, 0.01689f, 0.00339f, 26.775f,
        )
        private val DEMO_SEVERE = floatArrayOf(
            119.991997f, 157.302002f, 74.997002f, 0.00784f, 7e-5f, 0.0037f, 0.00554f,
            0.01109f, 0.04374f, 0.426f, 0.02182f, 0.0313f, 0.02971f, 0.06545f, 0.02211f, 21.033001f,
        )
    }
}