package com.onyx.iosqemu

import android.content.Context
import android.net.Uri
import com.dd.plist.NSArray
import com.dd.plist.NSDictionary
import com.dd.plist.NSObject
import com.dd.plist.PropertyListParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * Performs a bounded, read-only inspection of an IPSW ZIP stream.
 * It does not extract files or claim that the firmware is bootable.
 */
object IpswInspector {
    private const val MAX_ENTRIES = 10_000
    private const val MAX_UNCOMPRESSED_BYTES = 512L * 1024L * 1024L
    private const val MAX_PLIST_BYTES = 8 * 1024 * 1024
    private const val BUFFER_SIZE = 64 * 1024

    data class Report(
        val entryCount: Int,
        val importantEntries: List<String>,
        val hasBuildManifest: Boolean,
        val hasRestorePlist: Boolean,
        val metadataSource: String?,
        val productVersion: String?,
        val productBuildVersion: String?,
        val supportedProductTypes: List<String>,
        val deviceClasses: List<String>,
        val boardConfigs: List<String>,
        val scanComplete: Boolean,
        val message: String
    )

    fun inspect(context: Context, uri: Uri): Report {
        var count = 0
        var expandedBytes = 0L
        var complete = true
        var hasBuildManifest = false
        var hasRestorePlist = false
        var productVersion: String? = null
        var productBuildVersion: String? = null
        var metadataSource: String? = null
        val productTypes = linkedSetOf<String>()
        val deviceClasses = linkedSetOf<String>()
        val boardConfigs = linkedSetOf<String>()
        val important = linkedSetOf<String>()
        val buffer = ByteArray(BUFFER_SIZE)

        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    val name = entry.name
                    val normalized = name.replace('\\', '/')
                    val lower = normalized.lowercase()
                    val isBuildManifest = lower.endsWith("buildmanifest.plist")
                    val isRestorePlist = lower.endsWith("restore.plist")

                    if (isBuildManifest) {
                        hasBuildManifest = true
                        important.add(name)
                    }
                    if (isRestorePlist) {
                        hasRestorePlist = true
                        important.add(name)
                    }
                    if (lower.contains("kernelcache") || lower.contains("iboot") || lower.endsWith(".dmg")) {
                        if (important.size < 30) important.add(name)
                    }

                    if (count > MAX_ENTRIES) {
                        complete = false
                        break
                    }

                    if (isBuildManifest || isRestorePlist) {
                        val bytes = ByteArrayOutputStream()
                        var plistTooLarge = false
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            expandedBytes += read
                            if (expandedBytes > MAX_UNCOMPRESSED_BYTES) {
                                complete = false
                                break
                            }
                            if (bytes.size() + read <= MAX_PLIST_BYTES) {
                                bytes.write(buffer, 0, read)
                            } else {
                                plistTooLarge = true
                            }
                        }
                        if (!complete) break
                        if (!plistTooLarge) {
                            try {
                                val root = PropertyListParser.parse(ByteArrayInputStream(bytes.toByteArray()))
                                if (root is NSDictionary) {
                                    if (metadataSource == null) {
                                        metadataSource = if (isBuildManifest) "BuildManifest.plist" else "Restore.plist"
                                    }
                                    productVersion = productVersion ?: root.stringValue("ProductVersion")
                                    productBuildVersion = productBuildVersion ?: root.stringValue("ProductBuildVersion")
                                    root.arrayValue("SupportedProductTypes").forEach { productTypes.add(it) }
                                    root.arrayValue("BuildIdentities").forEach { identity ->
                                        val info = (identity as? NSDictionary)?.dictionaryValue("Info")
                                        info?.stringValue("DeviceClass")?.let { deviceClasses.add(it) }
                                        info?.stringValue("ProductType")?.let { productTypes.add(it) }
                                        info?.stringValue("BoardConfig")?.let { boardConfigs.add(it) }
                                    }
                                }
                            } catch (_: Exception) {
                                // Keep scanning; malformed or unsupported plist is reported as metadata unavailable.
                            }
                        }
                    } else {
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            expandedBytes += read
                            if (expandedBytes > MAX_UNCOMPRESSED_BYTES) {
                                complete = false
                                break
                            }
                        }
                    }
                    zip.closeEntry()
                    if (!complete) break
                }
            }
        } ?: throw IllegalStateException("Unable to open the selected IPSW.")

        val message = when {
            !complete -> "Inspection stopped at the safety limit. Results may be incomplete."
            hasBuildManifest && metadataSource == "BuildManifest.plist" && productVersion != null ->
                "BuildManifest.plist parsed successfully."
            !hasBuildManifest && hasRestorePlist && metadataSource == "Restore.plist" && productVersion != null ->
                "Legacy IPSW detected: Restore.plist parsed successfully. BuildManifest.plist is not required for this firmware format."
            hasBuildManifest -> "BuildManifest.plist found, but version metadata could not be parsed."
            hasRestorePlist -> "Restore.plist found, but legacy version metadata could not be parsed."
            else -> "ZIP scan completed, but no supported restore manifest was found."
        }

        return Report(
            entryCount = count,
            importantEntries = important.toList(),
            hasBuildManifest = hasBuildManifest,
            hasRestorePlist = hasRestorePlist,
            metadataSource = metadataSource,
            productVersion = productVersion,
            productBuildVersion = productBuildVersion,
            supportedProductTypes = productTypes.toList().take(30),
            deviceClasses = deviceClasses.toList().take(30),
            boardConfigs = boardConfigs.toList().take(30),
            scanComplete = complete,
            message = message
        )
    }

    private fun NSDictionary.stringValue(key: String): String? =
        (objectForKey(key) as? NSObject)?.toString()?.takeIf { it.isNotBlank() }

    private fun NSDictionary.dictionaryValue(key: String): NSDictionary? =
        objectForKey(key) as? NSDictionary

    private fun NSDictionary.arrayValue(key: String): List<String> {
        val array = objectForKey(key) as? NSArray ?: return emptyList()
        return array.getArray().mapNotNull { (it as? NSObject)?.toString()?.takeIf(String::isNotBlank) }
    }
}
