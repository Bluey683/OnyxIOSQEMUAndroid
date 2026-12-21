package com.onyx.iosqemu

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.BufferedInputStream

class MainActivity : Activity() {
    private lateinit var status: TextView

    private val pickIpsw = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) {
            status.text = "No firmware selected."
            return@registerForActivityResult
        }
        inspectIpsw(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply {
            text = "Select an IPSW restore package to inspect."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
        }

        val importButton = Button(this).apply {
            text = "Import IPSW"
            setOnClickListener { pickIpsw.launch(arrayOf("*/*")) }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            addView(importButton)
            addView(status)
        }
        setContentView(layout)
    }

    private fun inspectIpsw(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers grant temporary rather than persistable access.
        }

        status.text = "Inspecting firmware..."
        Thread {
            val result = try {
                contentResolver.openInputStream(uri)?.use { raw ->
                    BufferedInputStream(raw).use { input ->
                        val header = ByteArray(4)
                        val count = input.read(header)
                        val isZip = count >= 4 &&
                            header[0] == 0x50.toByte() &&
                            header[1] == 0x4b.toByte() &&
                            header[2] == 0x03.toByte() &&
                            header[3] == 0x04.toByte()
                        if (isZip) {
                            "ZIP container detected. Basic IPSW check passed.\n" +
                                "This does not verify Apple signatures or boot compatibility."
                        } else {
                            "The selected file does not begin with a standard ZIP signature."
                        }
                    }
                } ?: "Unable to open the selected document."
            } catch (e: Exception) {
                "Could not inspect file: ${e.message ?: "unknown error"}"
            }

            runOnUiThread { status.text = result }
        }.start()
    }
}
