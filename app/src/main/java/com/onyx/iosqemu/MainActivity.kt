package com.onyx.iosqemu

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.EditText
import android.widget.LinearLayout
import android.text.InputType
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class IpswDevice(val name: String, val identifier: String) {
    override fun toString() = "$name ($identifier)"
}
private data class IpswFirmware(
    val version: String,
    val build: String,
    val url: String,
    val size: Long,
    val signed: Boolean
) {
    override fun toString() =
        "iOS $version ($build) · ${if (size > 0) size / (1024 * 1024) else "?"} MB · ${if (signed) "Signed" else "Unsigned"}"
}

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var gpuStatus: TextView
    private lateinit var cpuStatus: TextView
    private lateinit var gpuView: GpuDiagnosticsView
    private lateinit var deviceSpinner: Spinner
    private lateinit var firmwareSpinner: Spinner
    private lateinit var deviceImage: ImageView
    private lateinit var downloaderStatus: TextView
    private lateinit var downloadButton: Button
    private lateinit var installPageButton: Button
    private lateinit var diskStatus: TextView
    private var pendingDiskBytes: Long = 0L
    private var devices: List<IpswDevice> = emptyList()
    private var firmwares: List<IpswFirmware> = emptyList()
    private var loadingDevices = false
    private var loadingFirmwares = false
    private var selectedIpswUri: Uri? = null
    private var trackedDownloadId: Long = -1L
    private val downloadCompleteReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != trackedDownloadId) return
            val downloadedUri = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager)
                .getUriForDownloadedFile(id)
            if (downloadedUri == null) {
                addLog("ERROR", "IPSW download failed or file URI is unavailable (download id $id)")
                return
            }
            selectedIpswUri = downloadedUri
            addLog("INFO", "IPSW download completed; starting automatic boot-asset extraction")
            if (::prepareBootButton.isInitialized) runOnUiThread { prepareBootButton.isEnabled = true }
            extractBootFiles(downloadedUri)
        }
    }
    private lateinit var prepareBootButton: Button
    private val eventLogs = java.util.Collections.synchronizedList(mutableListOf<String>())
    private lateinit var logsView: TextView

    private fun addLog(level: String, message: String) {
        val line = "${java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date())} [$level] $message"
        synchronized(eventLogs) {
            eventLogs.add(line)
            while (eventLogs.size > 500) eventLogs.removeAt(0)
        }
        if (::logsView.isInitialized) runOnUiThread { logsView.text = eventLogs.joinToString("\\n") }
        android.util.Log.println(
            when (level) { "ERROR" -> android.util.Log.ERROR; "WARN" -> android.util.Log.WARN; else -> android.util.Log.INFO },
            "OnyxIOSQEMU", message
        )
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
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, REQUEST_IPSW)
            }
        }
        prepareBootButton = Button(this).apply {
            text = "Extract boot files from IPSW"
            isEnabled = false
            setOnClickListener { prepareSelectedBootFiles() }
        }
        val createDiskButton = Button(this).apply {
            text = "Create RAW virtual disk (.img)"
            setOnClickListener { showCreateRawDiskDialog() }
        }
        diskStatus = TextView(this).apply {
            text = "Virtual disk: no image created yet."
            textSize = 14f
            setPadding(8, 8, 8, 12)
        }

        cpuStatus = TextView(this).apply {
            text = CpuDiagnostics.report()
            textSize = 14f
            setPadding(12, 12, 12, 12)
        }

        gpuStatus = TextView(this).apply {
            text = "GPU: initializing OpenGL ES..."
            textSize = 14f
            setPadding(12, 12, 12, 12)
        }
        gpuView = GpuDiagnosticsView(this) {
            gpuStatus.text = it + "\n" + VulkanDiagnostics.report(this)
        }
        gpuStatus.text = VulkanDiagnostics.report(this)

        val downloaderTitle = TextView(this).apply {
            text = "Online IPSW Downloader"
            textSize = 22f
            setPadding(8, 20, 8, 8)
        }
        val downloaderDescription = TextView(this).apply {
            text = "Browse all firmware versions listed for each compatible iPhone, from the earliest iOS releases through iOS 27 when available. Select a build to download its direct Apple IPSW."
            textSize = 14f
            setPadding(8, 4, 8, 12)
        }
        deviceImage = ImageView(this).apply {
            contentDescription = "Picture of selected Apple device"
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 220
            )
        }
        deviceSpinner = Spinner(this)
        firmwareSpinner = Spinner(this)
        downloaderStatus = TextView(this).apply {
            text = "Loading device catalog..."
            setPadding(8, 12, 8, 12)
        }
        downloadButton = Button(this).apply {
            text = "Download IPSW from Apple"
            isEnabled = false
            setOnClickListener { downloadSelectedFirmware() }
        }
        installPageButton = Button(this).apply {
            text = "Open IPSW.me install page"
            isEnabled = false
            setOnClickListener { openInstallPage() }
        }

        deviceSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!loadingDevices && position in devices.indices) {
                    deviceImage.setImageDrawable(null)
                    loadDeviceImage(devices[position])
                    loadFirmwares(devices[position])
                }
            }
        }
        firmwareSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!loadingFirmwares && position in firmwares.indices) updateFirmwareActions()
            }
        }

        val logsTitle = TextView(this).apply {
            text = "Boot / System Logs"
            textSize = 22f
            setPadding(8, 20, 8, 8)
        }
        logsView = TextView(this).apply {
            text = "No events yet. Boot engine is not connected."
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(8, 8, 8, 8)
        }
        val logsActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(Button(this@MainActivity).apply {
                text = "Copy logs"
                setOnClickListener {
                    val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("OnyxIOSQEMU logs", logsView.text))
                    Toast.makeText(this@MainActivity, "Logs copied", Toast.LENGTH_SHORT).show()
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(Button(this@MainActivity).apply {
                text = "Clear"
                setOnClickListener {
                    synchronized(eventLogs) { eventLogs.clear() }
                    logsView.text = "Logs cleared."
                    addLog("INFO", "Log buffer cleared")
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 24, 24, 24)
            addView(importButton)
            addView(prepareBootButton)
            addView(createDiskButton)
            addView(diskStatus)
            addView(cpuStatus)
            addView(gpuStatus)
            addView(gpuView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 160
            ))
            addView(downloaderTitle)
            addView(downloaderDescription)
            addView(deviceImage)
            addView(deviceSpinner)
            addView(firmwareSpinner)
            addView(downloaderStatus)
            addView(downloadButton)
            addView(installPageButton)
            addView(status)
        }
        setContentView(ScrollView(this).apply { addView(layout) })
        val downloadFilter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadCompleteReceiver, downloadFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(downloadCompleteReceiver, downloadFilter)
        }
        loadDevices()
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadCompleteReceiver) } catch (_: IllegalArgumentException) { }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (::gpuView.isInitialized) gpuView.onResume()
    }

    override fun onPause() {
        if (::gpuView.isInitialized) gpuView.onPause()
        super.onPause()
    }

    private fun loadDevices() {
        if (loadingDevices) return
        loadingDevices = true
        downloaderStatus.text = "Connecting to IPSW.me device catalog..."
        Thread {
            try {
                val json = JSONArray(httpGet("https://api.ipsw.me/v4/devices"))
                val found = ArrayList<IpswDevice>()
                for (i in 0 until json.length()) {
                    val item = json.getJSONObject(i)
                    val identifier = item.optString("identifier")
                    val name = item.optString("name")
                    if (identifier.isNotBlank() && name.isNotBlank()) {
                        found.add(IpswDevice(name, identifier))
                    }
                }
                found.sortBy { it.name.lowercase() }
                runOnUiThread {
                    devices = found
                    loadingDevices = false
                    deviceSpinner.adapter = ArrayAdapter(
                        this, android.R.layout.simple_spinner_dropdown_item, devices
                    )
                    downloaderStatus.text = "Loaded ${devices.size} Apple devices."
                    val oldIPhone = devices.indexOfFirst { it.identifier == "iPhone1,1" }
                    if (oldIPhone >= 0) deviceSpinner.setSelection(oldIPhone)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    loadingDevices = false
                    downloaderStatus.text =
                        "Could not load device catalog: ${e.message ?: "network error"}"
                }
            }
        }.start()
    }

    private fun loadFirmwares(device: IpswDevice) {
        loadingFirmwares = true
        downloadButton.isEnabled = false
        installPageButton.isEnabled = false
        downloaderStatus.text = "Loading firmware list for ${device.name}..."
        Thread {
            try {
                val endpoint = "https://api.ipsw.me/v4/device/${Uri.encode(device.identifier)}?type=ipsw"
                val root = JSONObject(httpGet(endpoint))
                val array = root.optJSONArray("firmwares") ?: JSONArray()
                val found = ArrayList<IpswFirmware>()
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val directUrl = item.optString("url")
                    if (directUrl.startsWith("https://") &&
                        (directUrl.startsWith("https://secure-appldnld.apple.com/") ||
                         directUrl.startsWith("https://updates.cdn-apple.com/"))) {
                        found.add(IpswFirmware(
                            item.optString("version", "unknown"),
                            item.optString("buildid", "unknown"),
                            directUrl,
                            item.optLong("filesize", 0L),
                            item.optBoolean("signed", false)
                        ))
                    }
                }

                // Keep the exact historical iPhone 2G IPSW URL supplied for this project.
                if (device.identifier == "iPhone1,1" &&
                    found.none { it.build == "1A543a" }) {
                    found.add(IpswFirmware(
                        "1.0", "1A543a",
                        "https://secure-appldnld.apple.com/iPhone/061-3538.20070629.B7vXa/iPhone1,1_1.0_1A543a_Restore.ipsw",
                        0L, false
                    ))
                }
                found.sortWith(Comparator { a, b ->
                    val versionOrder = compareVersions(b.version, a.version)
                    if (versionOrder != 0) versionOrder else b.build.compareTo(a.build)
                })

                runOnUiThread {
                    firmwares = found
                    loadingFirmwares = false
                    firmwareSpinner.adapter = ArrayAdapter(
                        this, android.R.layout.simple_spinner_dropdown_item, firmwares
                    )
                    downloaderStatus.text = if (found.isEmpty()) {
                        "No IPSW download links were found for this device."
                    } else {
                        "Found ${found.size} firmware builds for this model, including old and unsigned releases when listed. Direct links point to Apple's CDN."
                    }
                    if (found.isNotEmpty()) updateFirmwareActions()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    loadingFirmwares = false
                    downloaderStatus.text =
                        "Could not load firmware list: ${e.message ?: "network error"}"
                    if (device.identifier == "iPhone1,1") {
                        firmwares = listOf(IpswFirmware(
                            "1.0", "1A543a",
                            "https://secure-appldnld.apple.com/iPhone/061-3538.20070629.B7vXa/iPhone1,1_1.0_1A543a_Restore.ipsw",
                            0L, false
                        ))
                        firmwareSpinner.adapter = ArrayAdapter(
                            this, android.R.layout.simple_spinner_dropdown_item, firmwares
                        )
                        updateFirmwareActions()
                    }
                }
            }
        }.start()
    }

    // Compare dotted numeric versions correctly (10.0 is newer than 9.3).
    private fun compareVersions(left: String, right: String): Int {
        val leftParts = Regex("\\d+").findAll(left).mapNotNull { it.value.toIntOrNull() }.toList()
        val rightParts = Regex("\\d+").findAll(right).mapNotNull { it.value.toIntOrNull() }.toList()
        val count = maxOf(leftParts.size, rightParts.size)
        for (index in 0 until count) {
            val a = leftParts.getOrElse(index) { 0 }
            val b = rightParts.getOrElse(index) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return left.compareTo(right, ignoreCase = true)
    }

    private fun loadDeviceImage(device: IpswDevice) {
        Thread {
            try {
                val page = httpGet("https://ipsw.me/${device.identifier}/")
                val imageMatch = Regex(
                    """<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""",
                    RegexOption.IGNORE_CASE
                ).find(page)
                val imageUrl = imageMatch?.groupValues?.getOrNull(1)
                    ?: Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""",
                        RegexOption.IGNORE_CASE).find(page)?.groupValues?.getOrNull(1)
                    ?: return@Thread
                val connection = URL(imageUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 20000
                val bitmap = connection.inputStream.use { BitmapFactory.decodeStream(it) }
                connection.disconnect()
                runOnUiThread { if (bitmap != null) deviceImage.setImageBitmap(bitmap) }
            } catch (_: Exception) {
                // The device and firmware selectors remain available if no image is published.
            }
        }.start()
    }

    private fun updateFirmwareActions() {
        val firmware = firmwares.getOrNull(firmwareSpinner.selectedItemPosition) ?: return
        downloadButton.isEnabled = true
        installPageButton.isEnabled = true
        downloaderStatus.text =
            "Selected iOS ${firmware.version} (${firmware.build}). Direct Apple URL ready."
    }

    private fun downloadSelectedFirmware() {
        val firmware = firmwares.getOrNull(firmwareSpinner.selectedItemPosition) ?: return
        try {
            val request = DownloadManager.Request(Uri.parse(firmware.url)).apply {
                setTitle("iOS ${firmware.version} IPSW")
                setDescription("Downloading Apple firmware for ${devices.getOrNull(deviceSpinner.selectedItemPosition)?.name ?: "Apple device"}")
                setMimeType("application/octet-stream")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(false)
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "OnyxIOSQEMU_${firmware.build}_Restore.ipsw"
                )
            }
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            trackedDownloadId = manager.enqueue(request)
            downloaderStatus.text = "Download queued from Apple's direct CDN URL."
            Toast.makeText(this, "IPSW download started", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            downloaderStatus.text = "Could not start download: ${e.message ?: "unknown error"}"
        }
    }

    private fun openInstallPage() {
        val device = devices.getOrNull(deviceSpinner.selectedItemPosition) ?: return
        val firmware = firmwares.getOrNull(firmwareSpinner.selectedItemPosition) ?: return
        val page = "https://ipsw.me/install/${Uri.encode(device.identifier)}/${Uri.encode(firmware.build)}/"
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)))
    }

    private fun httpGet(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 25000
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", "OnyxIOSQEMUAndroid/0.1")
        return try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun showCreateRawDiskDialog() {
        val sizeInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("8")
            hint = "Size in GiB (1–128)"
        }
        AlertDialog.Builder(this)
            .setTitle("Create RAW virtual disk")
            .setMessage("Creates an empty .img file. It is not partitioned or bootable iOS storage.")
            .setView(sizeInput)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                val gib = sizeInput.text.toString().toDoubleOrNull()
                if (gib == null || gib < 1.0 || gib > 128.0) {
                    diskStatus.text = "Enter a size between 1 and 128 GiB."
                    return@setPositiveButton
                }
                pendingDiskBytes = (gib * 1024.0 * 1024.0 * 1024.0).toLong()
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/octet-stream"
                    putExtra(Intent.EXTRA_TITLE, "iphone-storage.img")
                }
                startActivityForResult(intent, REQUEST_CREATE_DISK)
            }
            .show()
    }

    private fun createRawDisk(uri: Uri, sizeBytes: Long) {
        diskStatus.text = "Creating RAW image..."
        Thread {
            val result = try {
                contentResolver.openFileDescriptor(uri, "rw")?.use { descriptor ->
                    android.system.Os.ftruncate(descriptor.fileDescriptor, sizeBytes)
                } ?: throw IllegalStateException("Storage provider did not open the image.")
                "RAW image created: " + (sizeBytes / (1024L * 1024L * 1024L)) + " GiB. Empty and unpartitioned."
            } catch (e: Exception) {
                "Could not create RAW image: " + (e.message ?: "storage provider error")
            }
            runOnUiThread { diskStatus.text = result }
        }.start()
    }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        if (requestCode == REQUEST_CREATE_DISK) {
            createRawDisk(uri, pendingDiskBytes)
            return
        }
        if (requestCode != REQUEST_IPSW) return
        val flags = data.flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        try {
            contentResolver.takePersistableUriPermission(
                uri, flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers grant temporary access only.
        }
        inspectIpsw(uri)
    }

    private fun prepareSelectedBootFiles() {
        val source = selectedIpswUri ?: return
        extractBootFiles(source)
    }

    private fun extractBootFiles(source: Uri) {
        if (::prepareBootButton.isInitialized) runOnUiThread { prepareBootButton.isEnabled = false }
        runOnUiThread { status.text = "Extracting boot-related IPSW files into app storage..." }
        addLog("INFO", "Starting extraction of selected IPSW boot assets")
        Thread {
            try {
                val result = IpswBootExtractor.extract(this, source)
                val summary = "Prepared ${result.files.size} boot-related files (${result.bytes / (1024L * 1024L)} MiB).\\nPrivate folder: ${result.directory.absolutePath}\\nThis is preparation only; QEMU boot is not connected yet."
                addLog("INFO", "Extracted ${result.files.size} boot assets, ${result.bytes} bytes to ${result.directory.name}")
                runOnUiThread {
                    status.text = summary
                    if (::prepareBootButton.isInitialized) prepareBootButton.isEnabled = true
                }
            } catch (e: Exception) {
                addLog("ERROR", "IPSW boot asset extraction failed: ${e.message}")
                runOnUiThread {
                    status.text = "Could not prepare boot files: ${e.message ?: "unknown extraction error"}"
                    if (::prepareBootButton.isInitialized) prepareBootButton.isEnabled = true
                }
            }
        }.start()
    }

    private fun inspectIpsw(uri: Uri) {
        selectedIpswUri = uri
        if (::prepareBootButton.isInitialized) prepareBootButton.isEnabled = true
        addLog("INFO", "IPSW selected for inspection and boot-file preparation")
        status.text = "Inspecting selected file..."
        Thread {
            val result = try {
                val report = IpswInspector.inspect(this, uri)
                buildString {
                    appendLine(report.message)
                    appendLine("Entries scanned: ${report.entryCount}")
                    val legacyRestoreOnly = !report.hasBuildManifest && report.hasRestorePlist && report.metadataSource == "Restore.plist"
                    appendLine("BuildManifest.plist: ${if (report.hasBuildManifest) "found" else if (legacyRestoreOnly) "not used by this legacy IPSW" else "not found"}")
                    appendLine("Restore.plist: ${if (report.hasRestorePlist) "found" else "not found"}")
                    report.metadataSource?.let { appendLine("Metadata source: $it") }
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
        private const val REQUEST_CREATE_DISK = 1002
    }
}
