package com.lifi.project

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    // Receiver inhi 10 ko decode karta hai. ORDER zaroori hai:
    // hi=2 samples ON, hello=3, ... sorry=11. Naya add karoge to
    // Arduino code me bhi usi order me pattern add karna.
    private val messages = listOf(
        "hi", "hello", "how are you?", "I am fine", "ok",
        "good morning", "good afternoon", "good evening", "thank you", "sorry"
    )

    private val SAMPLE_MS = 200L

    private lateinit var cameraManager: CameraManager
    private var cameraId: String? = null
    private var sendJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var sendButton: Button
    private lateinit var intervalInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        cameraId = findFlashCameraId()

        input = findViewById(R.id.inputData)
        status = findViewById(R.id.statusText)
        sendButton = findViewById(R.id.sendButton)
        intervalInput = findViewById(R.id.intervalInput)
        intervalInput.setText(SAMPLE_MS.toString())

        buildKeywordChips(findViewById(R.id.keywordChips))

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 1)
        }

        sendButton.setOnClickListener { onSendClicked() }
    }

    private fun findFlashCameraId(): String? = try {
        cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (e: Exception) { null }

    private fun buildKeywordChips(group: ChipGroup) {
        group.removeAllViews()
        messages.forEach { word ->
            val chip = Chip(this).apply {
                text = word
                isClickable = true
                isCheckable = false
                setOnClickListener {
                    input.setText(word)
                    input.setSelection(word.length)
                }
            }
            group.addView(chip)
        }
    }

    private fun onSendClicked() {
        if (sendJob?.isActive == true) {
            sendJob?.cancel(); torch(false)
            status.text = "Stopped"; sendButton.text = "Send"; return
        }

        val data = input.text.toString().trim()
        if (data.isEmpty()) {
            status.text = "No data to send!"
            Toast.makeText(this, "No data to send!", Toast.LENGTH_SHORT).show(); return
        }
        if (cameraId == null) { status.text = "No flashlight on this device!"; return }

        val idx = messages.indexOfFirst { it.equals(data, ignoreCase = true) }
        if (idx < 0) {
            status.text = "Ye message receiver support nahi karta.\nNeeche diye 10 me se chuno."
            return
        }

        val sampleMs = intervalInput.text.toString().toLongOrNull()?.coerceIn(50, 2000) ?: SAMPLE_MS

        status.text = "Sending Data...."
        sendButton.text = "Stop"
        sendJob = scope.launch {
            try {
                transmit(idx, sampleMs)
                status.text = "Data sent!"
            } catch (e: Exception) {
                status.text = "Error: ${e.message}"
            } finally {
                torch(false); sendButton.text = "Send"
            }
        }
    }

    private suspend fun transmit(index: Int, sampleMs: Long) = withContext(Dispatchers.Default) {
        val zeros = index + 2
        val onTime = ((zeros - 0.5) * sampleMs).toLong()
        torch(true)
        delay(onTime)
        torch(false)
        delay(1000)
    }

    private fun torch(on: Boolean) {
        try { cameraId?.let { cameraManager.setTorchMode(it, on) } } catch (e: Exception) {}
    }

    override fun onPause() { super.onPause(); sendJob?.cancel(); torch(false) }
    override fun onDestroy() { super.onDestroy(); sendJob?.cancel(); torch(false) }
}
