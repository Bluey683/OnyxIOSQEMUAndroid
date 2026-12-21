package com.onyx.iosqemu

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var gpuStatus: TextView
    private lateinit var gpuView: GpuDiagnosticsView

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

        gpuStatus = TextView(this).apply { text = "GPU: initializing OpenGL ES..."; textSize = 14f; setPadding(12, 12, 12, 12) }
        gpuView = GpuDiagnosticsView(this) {
            gpuStatus.text = it + "\n" + VulkanDiagnostics.report(this)
        }
        gpuStatus.text = VulkanDiagnostics.report(this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            addView(importButton)
            addView(gpuStatus)
            addView(gpuView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 160))
            addView(status)
        }
        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        if (::gpuView.isInitialized) gpuView.onResume()
    }

    override fun onPause() {
        if (::gpuView.isInitialized) gpuView.onPause()
        super.onPause()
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
                val report = IpswInspector.inspect(this, uri)
                buildString {
                    appendLine(report.message)
                    appendLine("Entries scanned: ${report.entryCount}")
                    appendLine("BuildManifest.plist: ${if (report.hasBuildManifest) "found" else "not found"}")
                    appendLine("Restore.plist: ${if (report.hasRestorePlist) "found" else "not found"}")
                    appendLine("iOS version: ${report.productVersion ?: "unknown"}")
                    appendLine("Build: ${report.productBuildVersion ?: "unknown"}")
                    if (report.supportedProductTypes.isNotEmpty()) {
                        appendLine("Product types: ${report.supportedProductTypes.joinToString()}")
                    }
                    if (report.deviceClasses.isNotEmpty()) {
                        appendLine("Device classes: ${report.deviceClasses.joinToString()}")
                    }
                    if (report.boardConfigs.isNotEmpty()) {
                        appendLine("Board configs: ${report.boardConfigs.joinToString()}")
                    }
                    if (report.importantEntries.isNotEmpty()) {
                        appendLine()
                        appendLine("Important files:")
                        report.importantEntries.forEach { appendLine("• $it") }
                    }
                    appendLine()
                    append("Read-only scan only. Apple signatures, encryption and boot compatibility are not verified.")
                }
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
