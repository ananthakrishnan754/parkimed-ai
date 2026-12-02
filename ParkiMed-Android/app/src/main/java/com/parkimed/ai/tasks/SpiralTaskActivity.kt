package com.parkimed.ai.tasks

import android.os.Bundle
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.max
import com.parkimed.ai.R
import com.parkimed.ai.ui.UiKit
import com.parkimed.ai.features.FeatureExtractor
import com.parkimed.ai.model.ParkiMedModel
import com.parkimed.ai.ui.SpiralDrawView

/**
 * Spiral test: trace the template spiral once. Path coordinates →
 * spiral features → model.
 */
class SpiralTaskActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_spiral)
        UiKit.applyInsets(findViewById(android.R.id.content))

        val drawView = findViewById<SpiralDrawView>(R.id.spiralView)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnSpiralClear).setOnClickListener {
            drawView.clear()
        }

        findViewById<MaterialButton>(R.id.btnSpiralDone).setOnClickListener {
            val (xs0, ys0) = drawView.flatCoordinates()
            if (xs0.size < 20) {
                Toast.makeText(this, "Draw the spiral completely first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Match the training sampling density: the Parkinson's-Drawings
            // tablet data has ~2600 points per drawing (~0.23% of span between
            // samples). Phone touch gives 10x fewer, pushing every trace into
            // the PD range on smoothness features. Resample to that density.
            val (rxs, rys) = resampleToTrainingDensity(xs0, ys0)
            val xs = rxs
            val ys = rys
            android.util.Log.i("SpiralDebug", "n=${xs.size} span=${max(xs.max() - xs.min(), ys.max() - ys.min())}")
            val model = ParkiMedModel(this)
            try {
                val spiral = FeatureExtractor.spiral(xs, ys)
                android.util.Log.i("SpiralDebug", "feat " + spiral.joinToString(",") { "%.5g".format(it) })
                val pred = model.predict(FloatArray(39), FloatArray(36), FloatArray(20), spiral)
                android.util.Log.i("SpiralDebug", "=> ${pred.onOff} pOn=${pred.pOn} sev=${pred.severity}")
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    com.parkimed.ai.data.LocalStore(this@SpiralTaskActivity)
                        .record(pred, "spiral", floatArrayOf(0.5f, 0.5f, 0.5f, pred.pOn))
                    runOnUiThread {
                        Toast.makeText(
                            this@SpiralTaskActivity,
                            "Spiral result: ${pred.onOff} (sev ${"%.1f".format(pred.severity)})",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Inference failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                model.close()
                finish()
            }
        }
    }

    /**
     * Arc-length resampling so the on-device trace matches the training data's
     * sampling density (tablet stylus ~2600 points/drawing ≈ 0.23% of span).
     */
    private fun resampleToTrainingDensity(
        xs: FloatArray, ys: FloatArray,
    ): Pair<FloatArray, FloatArray> {
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val span = max(maxX - minX, maxY - minY).coerceAtLeast(1f)
        val spacing = (span * 0.0023f).coerceAtLeast(1.5f)   // px between samples

        val outX = mutableListOf<Float>(); val outY = mutableListOf<Float>()
        outX.add(xs[0]); outY.add(ys[0])
        var acc = 0f
        for (i in 1 until xs.size) {
            val dx = xs[i] - xs[i - 1]; val dy = ys[i] - ys[i - 1]
            val seg = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
            var t = 0f
            while (acc + (seg - t) >= spacing) {
                t += spacing - acc
                val f = if (seg > 0f) t / seg else 0f
                outX.add(xs[i - 1] + dx * f)
                outY.add(ys[i - 1] + dy * f)
                acc = 0f
            }
            acc += seg - t
        }
        return outX.toFloatArray() to outY.toFloatArray()
    }
}