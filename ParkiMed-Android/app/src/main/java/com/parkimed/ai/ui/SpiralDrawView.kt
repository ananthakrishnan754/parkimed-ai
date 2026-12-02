package com.parkimed.ai.ui

import android.content.Context
import android.graphics.Canvas

import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Canvas for the spiral / handwriting test. Captures stroke points, which the
 * view-owner passes to FeatureExtractor.spiral(). A faint template spiral is
 * rendered as guidance.
 */
class SpiralDrawView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : View(context, attrs) {

    val points = mutableListOf<FloatArray>()   // [x, y]
    private val strokeWidth = 8f
    private val pen = Paint().apply {
        color = 0xFF4F46E5.toInt()        // primary indigo, visible on white
        strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
        style = Paint.Style.STROKE
        isAntiAlias = true
    }
    private val guide = Paint().apply {
        color = 0xFF94A3B8.toInt()          // visible slate guide on white card
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Template spiral matching the Parkinson's-Drawings training
        // geometry: an elliptical Archimedean spiral (slightly wider than
        // tall, yspan/xspan ≈ 0.9), 3.72 turns, whose final segment points
        // along +x (tan θ = −θ) — a faithful trace lands inside the healthy
        // feature distribution.
        val cx = width / 2f; val cy = height / 2f
        val radius = minOf(width, height) * 0.30f
        val guidePath = android.graphics.Path()
        val turns = 3.723f
        val pointsGuide = 300
        for (i in 0..pointsGuide) {
            val t = turns * 2f * Math.PI * i / pointsGuide
            val r = radius * (i.toFloat() / pointsGuide)
            val x = cx + r * kotlin.math.cos(t).toFloat()
            val y = cy + 0.84f * r * kotlin.math.sin(t).toFloat()
            if (i == 0) guidePath.moveTo(x, y) else guidePath.lineTo(x, y)
        }
        canvas.drawPath(guidePath, guide)

        // user's trace: each stroke drawn; NaN markers are stroke breaks
        if (points.size > 1) {
            val path = android.graphics.Path()
            var needMove = true
            for (p in points) {
                if (p.size < 2 || p[0].isNaN() || p[1].isNaN()) {
                    needMove = true
                    continue
                }
                if (needMove) { path.moveTo(p[0], p[1]); needMove = false }
                else path.lineTo(p[0], p[1])
            }
            canvas.drawPath(path, pen)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // start a new stroke: mark break, keep earlier strokes so the
                // user can continue the spiral after lifting a finger
                points.add(floatArrayOf(Float.NaN, Float.NaN))
                points.add(floatArrayOf(event.x, event.y))
            }
            MotionEvent.ACTION_MOVE -> points.add(floatArrayOf(event.x, event.y))
            MotionEvent.ACTION_UP -> points.add(floatArrayOf(event.x, event.y))
        }
        invalidate()
        return true
    }

    fun clear() {
        points.clear()
        invalidate()
    }

    /** Flat x/y arrays with stroke breaks (NaN) removed — for feature extraction. */
    fun flatCoordinates(): Pair<FloatArray, FloatArray> {
        val xs = points.filter { it.size == 2 && !it[0].isNaN() }
        return FloatArray(xs.size) { xs[it][0] } to FloatArray(xs.size) { xs[it][1] }
    }
}