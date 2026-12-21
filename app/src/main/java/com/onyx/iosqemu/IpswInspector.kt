package com.onyx.iosqemu

import android.content.Context
import android.net.Uri
import java.util.zip.ZipInputStream

/**
 * Performs a bounded, read-only inspection of an IPSW ZIP stream.
 * It does not extract files or claim that the firmware is bootable.
 */
object IpswInspector {
    private const val MAX_ENTRIES = 10_000
    private const val MAX_UNCOMPRESSED_BYTES = 512L * 1024L * 1024L
    private const val BUFFER_SIZE = 64 * 1024

    data class Report(
        val entryCount: Int,
        val importantEntries: List<String>,
        val hasBuildManifest: Boolean,
        val hasRestorePlist: Boolean,
        val scanComplete: Boolean,
        val message: String
    )

    fun inspect(context: Context, uri: Uri): Report {
        var count = 0
        var expandedBytes = 0L
        var complete = true
        var hasBuildManifest = false
        var hasRestorePlist = false
        val important = linkedSetOf<String>()
        val buffer = ByteArray(BUFFER_SIZE)

        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    val name = entry.name
                    val normalized = name.replace('\\\\', '/')
                    val lower = normalized.lowercase()

                    if (lower.endsWith("buildmanifest.plist")) {
                        hasBuildManifest = true
                        important.add(name)
                    }
                    if (lower.endsWith("restore.plist")) {
                        hasRestorePlist = true
                        important.add(name)
                    }
                    if (lower.contains("kernelcache") ||
                        lower.contains("iboot") ||
                        lower.endsWith(".dmg")) {
                        if (important.size < 30) important.add(name)
                    }

                    if (count > MAX_ENTRIES) {
                        complete = false
                        break
                    }

                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        expandedBytes += read
                        if (expandedBytes > MAX_UNCOMPRESSED_BYTES) {
                            complete = false
                            break
                        }
                    }
                    zip.closeEntry()
                    if (!complete) break
                }
            }
        } ?: throw IllegalStateException("Unable to open the selected IPSW.")

        val message = when {
            !complete -> "Inspection stopped at the safety limit. Results may be incomplete."
            hasBuildManifest -> "BuildManifest.plist found. This is a promising restore-package structure."
            else -> "ZIP scan completed, but BuildManifest.plist was not found."
        }

        return Report(
            entryCount = count,
            importantEntries = important.toList(),
            hasBuildManifest = hasBuildManifest,
            hasRestorePlist = hasRestorePlist,
            scanComplete = complete,
            message = message
        )
    }
}
