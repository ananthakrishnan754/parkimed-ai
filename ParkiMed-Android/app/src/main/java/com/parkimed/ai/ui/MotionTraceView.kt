package com.parkimed.ai.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Draws the ACTUAL acceleration recorded during the live movement test —
 * a magnitude trace plus a rolling activity band, so the user sees the
 * real input the analysis used (still = flat line, walking = waves).
 */
class MotionTraceView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var trace: FloatArray = FloatArray(0)

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF4F46E5.toInt(); strokeWidth = 4f; style = Paint.Style.STROKE
    }
    private val mid = Paint().apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 2f }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF94A3B8.toInt(); textSize = 30f
    }
    private val still = Paint().apply { color = 0xFF94A3B8.toInt(); textSize = 40f }

    fun setTrace(samples: List<FloatArray>) {
        // magnitude series resampled to ~120 columns
        if (samples.size < 4) { trace = FloatArray(0); invalidate(); return }
        val cols = 140
        val out = FloatArray(cols)
        for (c in 0 until cols) {
            val a = c * samples.size / cols
            val b = minOf(samples.size, (c + 1) * samples.size / cols)
            var m = 0f; var cnt = 0
            var i = a
            while (i < b) {
                val ax = samples[i][1]; val ay = samples[i][2]; val az = samples[i][3]
                m += sqrt(ax * ax + ay * ay + az * az); cnt++
                i++
            }
            out[c] = if (cnt > 0) m / cnt else 0f
        }
        trace = out
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val midY = height / 2f
        canvas.drawLine(0f, midY, width.toFloat(), midY, mid)
        if (trace.isEmpty()) {
            canvas.drawText("No motion recorded", 24f, midY + 12f, still)
            return
        }
        var maxDev = 1e-4f
        for (v in trace) maxDev = maxOf(maxDev, abs(v - midY))
        val colW = width.toFloat() / trace.size
        var prevX = 0f; var prevY = midY
        for ((c, v) in trace.withIndex()) {
            val x = c * colW
            val y = midY - (v - 0f) * (height / 2f - 12f) / maxOf(1.2f, 2.2f)
            canvas.drawLine(prevX, prevY, x, y, line)
            prevX = x; prevY = y
        }
        canvas.drawText("phone movement over 10 s", 24f, 44f, label)
    }
}
