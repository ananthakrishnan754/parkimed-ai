package com.parkimed.ai.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.parkimed.ai.R
import com.parkimed.ai.data.LocalStore
import com.parkimed.ai.ui.UiKit
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.YuvImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Pill-intake verification (no training required):
 * CameraX streams frames to Google's official MediaPipe Hand Landmarker
 * (pre-built .task model, assets/hand_landmarker.task). A confirmed hand
 * in the frame unlocks "Confirm Taken", which logs a timestamped pill
 * intake to Room — the Medication screen turns that into a real
 * adherence percentage.
 */
class PillCaptureActivity : AppCompatActivity() {

    private lateinit var localStore: LocalStore
    private var landmarker: HandLandmarker? = null
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var handSeen = false

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else {
                Toast.makeText(this, "Camera permission required for hand check", Toast.LENGTH_LONG).show()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pill_capture)
        UiKit.applyInsets(findViewById(android.R.id.content))

        localStore = LocalStore(this)
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<MaterialButton>(R.id.btnConfirmPill).setOnClickListener {
            CoroutineScope(Dispatchers.IO).launch {
                localStore.logPill(handVerified = handSeen)
            }
            Toast.makeText(this, "Pill intake logged ✓", Toast.LENGTH_SHORT).show()
            finish()
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) startCamera() else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(findViewById<PreviewView>(R.id.previewView).surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor, ::analyzeFrame)
                provider.unbindAll()
                provider.bindToLifecycle(
                    this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis,
                )
            } catch (t: Throwable) {
                Toast.makeText(this, "Camera failed: ${t.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** MediaPipe hand detection per frame (IMAGE mode, cheap on 1 frame in flight). */
    private fun analyzeFrame(image: ImageProxy) {
        if (landmarker == null) {
            synchronized(this) {
                if (landmarker == null) {
                    landmarker = HandLandmarker.createFromOptions(
                        this,
                        HandLandmarker.HandLandmarkerOptions.builder()
                            .setBaseOptions(
                                BaseOptions.builder()
                                    .setModelAssetPath("hand_landmarker.task")
                                    .build(),
                            )
                            .setRunningMode(RunningMode.IMAGE)
                            .setNumHands(1)
                            .setMinHandDetectionConfidence(0.5f)
                            .build(),
                    )
                }
            }
        }
        val bitmap = image.toBitmap() ?: run { image.close(); return }
        val mpImage: MPImage = BitmapImageBuilder(bitmap).build()
        val result = try {
            landmarker?.detect(mpImage)
        } catch (t: Throwable) {
            null
        }
        val detected = try {
            result != null && result.landmarks().isNotEmpty()
        } catch (t: Throwable) {
            false
        }
        if (detected) handSeen = true
        image.close()
        runOnUiThread { updateUi(detected) }
    }

    private fun updateUi(detected: Boolean) {
        val status = findViewById<TextView>(R.id.txtHandStatus)
        val btn = findViewById<MaterialButton>(R.id.btnConfirmPill)
        if (detected || handSeen) {
            status.text = "Hand detected ✓ — take your pill, then confirm"
            btn.isEnabled = true
            btn.alpha = 1f
        } else {
            status.text = "Show your hand with the pill"
        }
    }

    /** YUV_420_888 ImageProxy → upright Bitmap. */
    private fun ImageProxy.toBitmap(): Bitmap? = try {
        val yBuffer = planes[0].buffer
        val uBuffer = planes[1].buffer
        val vBuffer = planes[2].buffer
        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()
        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)
        val yuv = YuvImage(nv21, ImageFormat.NV21, width, height, null)
        val out = ByteArrayOutputStream()
        yuv.compressToJpeg(android.graphics.Rect(0, 0, width, height), 80, out)
        val bytes = out.toByteArray()
        var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val rotation = imageInfo.rotationDegrees.toFloat()
        if (rotation != 0f) {
            val m = Matrix().apply { postRotate(rotation) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        bmp
    } catch (t: Throwable) {
        null
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            landmarker?.close()
        } catch (_: Throwable) {
        }
        analysisExecutor.shutdown()
    }
}
