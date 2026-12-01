package com.parkimed.ai.camera

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * On-device pill detector: YOLO11s weights (Kaggle pills dataset, 1 class
 * "pill"), converted to TFLite fp16 at 416 px. No training was done in this
 * project — the exported graph includes its own preprocessing, so raw
 * 0–255 float pixels go straight in.
 *
 * Output layout: [1, 5, N] = [cx, cy, w, h (px @416), clsScore] x N anchors.
 */
class PillDetector(context: Context) : AutoCloseable {

    data class Detection(val conf: Float, val cx: Float, val cy: Float, val w: Float, val h: Float)

    private val inputSize = 416
    private val interpreter: Interpreter

    init {
        val bytes = context.assets.open("pill_detector_yolo11s.tflite").use { it.readBytes() }
        val modelBuf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        modelBuf.put(bytes)
        modelBuf.rewind()
        val opts = Interpreter.Options().apply { numThreads = 4 }
        interpreter = Interpreter(modelBuf, opts)
    }

    /** Returns pill detections above [confThresh]; boxes in bitmap pixel scale. */
    fun detect(bitmap: Bitmap, confThresh: Float = 0.25f, iouThresh: Float = 0.45f): List<Detection> {
        val inBuf = ByteBuffer.allocateDirect(inputSize * inputSize * 3 * 4)
            .order(ByteOrder.nativeOrder())
        val scaled = Bitmap.createScaledBitmap(bitmap, inputSize, inputSize, true)
        val px = IntArray(inputSize * inputSize)
        scaled.getPixels(px, 0, inputSize, 0, 0, inputSize, inputSize)
        for (p in px) {
            inBuf.putFloat(((p shr 16) and 0xFF).toFloat())          // R
            inBuf.putFloat(((p shr 8) and 0xFF).toFloat())           // G
            inBuf.putFloat((p and 0xFF).toFloat())                   // B
        }
        inBuf.rewind()

        val out = Array(1) { Array(5) { FloatArray(3549) } }
        interpreter.run(inBuf, out)

        val candidates = mutableListOf<Detection>()
        for (i in 0 until 3549) {
            val conf = out[0][4][i]
            if (conf < confThresh) continue
            candidates.add(
                Detection(
                    conf = conf,
                    cx = out[0][0][i], cy = out[0][1][i],
                    w = out[0][2][i], h = out[0][3][i],
                ),
            )
        }

        // decode cxcywh -> xyxy in bitmap scale (scaled is a stretch-resize)
        val sx = bitmap.width.toFloat() / inputSize
        val sy = bitmap.height.toFloat() / inputSize
        val boxes = candidates.map {
            val x1 = (it.cx - it.w / 2) * sx; val y1 = (it.cy - it.h / 2) * sy
            val x2 = (it.cx + it.w / 2) * sx; val y2 = (it.cy + it.h / 2) * sy
            it.copy(cx = x1, cy = y1, w = x2, h = y2)   // reuse fields as xyxy
        }

        // simple single-class NMS
        val sorted = boxes.sortedByDescending { it.conf }
        val keep = mutableListOf<Detection>()
        for (b in sorted) {
            if (keep.none { iou(it, b) > iouThresh }) keep.add(b)
        }
        return keep
    }

    private fun iou(a: Detection, b: Detection): Float {
        val x1 = max(a.cx, b.cx); val y1 = max(a.cy, b.cy)
        val x2 = min(a.w, b.w); val y2 = min(a.h, b.h)
        val inter = max(0f, x2 - x1) * max(0f, y2 - y1)
        if (inter <= 0f) return 0f
        val areaA = (a.w - a.cx) * (a.h - a.cy)
        val areaB = (b.w - b.cx) * (b.h - b.cy)
        return inter / (areaA + areaB - inter)
    }

    override fun close() {
        try {
            interpreter.close()
        } catch (_: Throwable) {
        }
    }
}
