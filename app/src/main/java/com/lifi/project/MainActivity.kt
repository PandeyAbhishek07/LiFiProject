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

    // Quick presets (optional) - tap to fill. Ab koi bhi text bhej sakte ho.
    private val quickKeywords = listOf(
        "hi", "hello", "how are you?", "ok", "good morning", "thank you"
    )

    // Har bit ki duration (ms). Arduino ke BIT_MS se BILKUL same hona chahiye.
    private val BIT_MS = 200L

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
        intervalInput.setText(BIT_MS.toString())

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
        quickKeywords.forEach { word ->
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

        val data = input.text.toString()
        if (data.isBlank()) {
            status.text = "No data to send!"
            Toast.makeText(this, "No data to send!", Toast.LENGTH_SHORT).show(); return
        }
        if (cameraId == null) { status.text = "No flashlight on this device!"; return }

        val bitMs = intervalInput.text.toString().toLongOrNull()?.coerceIn(60, 1000) ?: BIT_MS

        status.text = "Sending Data...."
        sendButton.text = "Stop"
        sendJob = scope.launch {
            try {
                transmit(data, bitMs)
                status.text = "Data sent!"
            } catch (e: Exception) {
                status.text = "Error: ${e.message}"
            } finally {
                torch(false); sendButton.text = "Send"
            }
        }
    }

    // Free-text: UART over light (8N1, LSB first, light ON = bit 1).
    // Har byte = 1 start bit (ON) + 8 data bits + 1 stop bit (OFF).
    // Message se pehle '\n' -> receiver LCD clear karke fresh likhta hai.
    private suspend fun transmit(text: String, bitMs: Long) = withContext(Dispatchers.Default) {
        torch(false); delay(bitMs * 3)
        for (ch in ("\n" + text)) sendByte(ch.code and 0xFF, bitMs)
        torch(false); delay(bitMs * 3)
    }

    private suspend fun sendByte(value: Int, bitMs: Long) {
        torch(true); delay(bitMs)                       // start bit
        for (i in 0 until 8) {                          // 8 data bits (LSB first)
            torch(((value shr i) and 1) == 1); delay(bitMs)
        }
        torch(false); delay(bitMs)                      // stop bit
    }

    private fun torch(on: Boolean) {
        try { cameraId?.let { cameraManager.setTorchMode(it, on) } } catch (e: Exception) {}
    }

    override fun onPause() { super.onPause(); sendJob?.cancel(); torch(false) }
    override fun onDestroy() { super.onDestroy(); sendJob?.cancel(); torch(false) }
}
