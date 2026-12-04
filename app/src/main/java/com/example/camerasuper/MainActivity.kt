package com.example.camerasuper

import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.herohan.uvcapp.CameraHelper
import com.herohan.uvcapp.ICameraHelper
import com.serenegiant.usb.UVCCamera
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity(), ICameraHelper.OnCaptureListener {

    private lateinit var cameraHelper: CameraHelper
    private val handler = Handler(Looper.getMainLooper())
    private var isCapturing = false
    private var frameIndex = 0
    private var totalFrames = 0
    private var intervalMs = 1000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val etFps = EditText(this).apply {
            hint = "Cadre pe secunda (1 sau 2)"
            setText("1")
        }
        val etDuration = EditText(this).apply {
            hint = "Durata totala (secunde)"
            setText("1000")
        }
        val btnStart = Button(this).apply { text = "START TIMELAPSE" }
        val btnStop = Button(this).apply { text = "STOP" }

        layout.addView(TextView(this).apply { text = "Camera Super - Prime Focus" })
        layout.addView(etFps)
        layout.addView(etDuration)
        layout.addView(btnStart)
        layout.addView(btnStop)

        setContentView(layout)

        cameraHelper = CameraHelper(this)

        btnStart.setOnClickListener {
            val fps = etFps.text.toString().toIntOrNull() ?: 1
            val duration = etDuration.text.toString().toIntOrNull() ?: 1000
            intervalMs = 1000L / fps
            totalFrames = duration * fps
            frameIndex = 0
            isCapturing = true
            startCapture()
        }

        btnStop.setOnClickListener {
            isCapturing = false
            handler.removeCallbacksAndMessages(null)
        }
    }

    private fun startCapture() {
        cameraHelper.setPreviewFormat(UVCCamera.PIXEL_FORMAT_YUYV)
        cameraHelper.captureImage(this)
    }

    override fun onCapture(data: ByteArray?, width: Int, height: Int) {
        if (!isCapturing || data == null) return

        CoroutineScope(Dispatchers.Default).launch {
            processAndSaveYUY2ToPNG(data, width, height, frameIndex)
        }

        frameIndex++
        if (frameIndex >= totalFrames) {
            isCapturing = false
        } else {
            handler.postDelayed({ startCapture() }, intervalMs)
        }
    }

    private fun processAndSaveYUY2ToPNG(yuy2Data: ByteArray, width: Int, height: Int, index: Int) {
        val yData = ByteArray(width * height)
        var yIndex = 0
        for (i in yuy2Data.indices step 2) {
            if (yIndex < yData.size) {
                yData[yIndex] = yuy2Data[i]
                yIndex++
            }
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        for (i in yData.indices) {
            val yValue = yData[i].toInt() and 0xFF
            pixels[i] = (0xFF shl 24) or (yValue shl 16) or (yValue shl 8) or yValue
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)

        val dir = File(getExternalFilesDir(null), "Poze_Luneta")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, String.format("cadru_%04d.png", index))

        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            bitmap.recycle()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraHelper.closeCamera()
    }
}
