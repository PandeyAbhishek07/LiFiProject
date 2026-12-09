package com.lifi.project

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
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

    // ============================================================
    //  ADD / EDIT YOUR KEYWORDS HERE  👇
    //  Yahi list "Data you can send" ke neeche chips ban ke dikhti hai.
    //  Naya keyword add karna ho to bas is list mein ek line jod do.
    // ============================================================
    private val quickKeywords = listOf(
        "hi",
        "hello",
        "how are you?",
        "I am fine",
        "ok",
        "good morning",
        "good afternoon",
        "good evening",
        "thank you",
        "sorry"
        // , "your new keyword here"
    )
    // ============================================================

    // Transmission timing. Receiver ke saath match karne ke liye tune karo.
    // BIT_DURATION_MS = har bit (ON/OFF) kitni der roshni karega.
    private val BIT_DURATION_MS = 150L        // per-bit blink duration
    private val START_PULSE_MS  = 300L        // sync pulse before data
    private val BYTE_GAP_MS     = 80L         // gap between characters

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

        input        = findViewById(R.id.inputData)
        status       = findViewById(R.id.statusText)
        sendButton   = findViewById(R.id.sendButton)
        intervalInput= findViewById(R.id.intervalInput)
        intervalInput.setText(BIT_DURATION_MS.toString())

        buildKeywordChips(findViewById(R.id.keywordChips))

        // CAMERA permission maang lo (torch ke liye zaroori nahi hota API23+ par,
        // par original app ki tarah safe side ke liye).
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 1)
        }

        sendButton.setOnClickListener { onSendClicked() }
    }

    private fun findFlashCameraId(): String? {
        return try {
            cameraManager.cameraIdList.firstOrNull { id ->
                val c = cameraManager.getCameraCharacteristics(id)
                c.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) { null }
    }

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
        // Agar already bhej raha hai to stop kar do (toggle).
        if (sendJob?.isActive == true) {
            sendJob?.cancel()
            torch(false)
            status.text = "Stopped"
            sendButton.text = "Send"
            return
        }

        val data = input.text.toString().trim()
        if (data.isEmpty()) {
            status.text = "No data to send!"
            Toast.makeText(this, "No data to send!", Toast.LENGTH_SHORT).show()
            return
        }
        if (cameraId == null) {
            status.text = "No flashlight on this device!"
            return
        }

        val bitMs = intervalInput.text.toString().toLongOrNull()?.coerceIn(20, 2000) ?: BIT_DURATION_MS

        status.text = "Sending Data...."
        sendButton.text = "Stop"
        sendJob = scope.launch {
            try {
                transmit(data, bitMs)
                status.text = "Data sent!"
            } catch (e: Exception) {
                status.text = "Error: ${e.message}"
            } finally {
                torch(false)
                sendButton.text = "Send"
            }
        }
    }

    /**
     * LiFi transmission (visible light).
     * Har character ko 8-bit ASCII binary mein convert karte hain, phir
     * flashlight blink karte hain:  bit 1 = ON, bit 0 = OFF, har bit BIT_DURATION_MS tak.
     * Shuru mein ek START sync pulse bhejte hain.
     */
    private suspend fun transmit(text: String, bitMs: Long) = withContext(Dispatchers.Default) {
        // Start / sync pulse
        torch(true);  delay(START_PULSE_MS)
        torch(false); delay(bitMs)

        for (ch in text) {
            val bits = Integer.toBinaryString(ch.code and 0xFF).padStart(8, '0')
            for (b in bits) {
                torch(b == '1')
                delay(bitMs)
            }
            torch(false)
            delay(BYTE_GAP_MS)   // byte separator
        }
        torch(false)
    }

    private fun torch(on: Boolean) {
        try {
            cameraId?.let { cameraManager.setTorchMode(it, on) }
        } catch (e: Exception) { /* ignore transient torch errors */ }
    }

    override fun onPause() {
        super.onPause()
        sendJob?.cancel()
        torch(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        sendJob?.cancel()
        torch(false)
    }
}
