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
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, REQUEST_IPSW)
            }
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

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IPSW || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val flags = data.flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // A provider may grant temporary access only.
        }
        inspectIpsw(uri)
    }

    private fun inspectIpsw(uri: Uri) {
        status.text = "Inspecting selected file..."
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
                            "ZIP container detected. Basic check passed.\n" +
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

    companion object {
        private const val REQUEST_IPSW = 1001
    }
}
