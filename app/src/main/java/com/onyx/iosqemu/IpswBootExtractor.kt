package com.onyx.iosqemu

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * Extracts only boot-related IPSW assets into the app-private firmware directory.
 * It deliberately does not unpack the complete restore image or modify the source IPSW.
 */
object IpswBootExtractor {
    private const val MAX_ENTRIES = 20_000
    private const val MAX_TOTAL_BYTES = 8L * 1024L * 1024L * 1024L
    private const val MAX_FILE_BYTES = 4L * 1024L * 1024L * 1024L
    private const val BUFFER_SIZE = 64 * 1024

    data class Result(val directory: File, val files: List<File>, val bytes: Long)

    fun extract(context: Context, source: Uri): Result {
        val root = File(context.filesDir, "firmware/boot-assets").apply { mkdirs() }
        val target = File(root, "import-${System.currentTimeMillis()}").apply { mkdirs() }
        val extracted = ArrayList<File>()
        var totalBytes = 0L
        var entries = 0
        val buffer = ByteArray(BUFFER_SIZE)

        try {
            context.contentResolver.openInputStream(source)?.use { input ->
                ZipInputStream(input).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entries++
                        require(entries <= MAX_ENTRIES) { "IPSW has too many ZIP entries." }
                        val normalized = entry.name.replace('\\\\', '/')
                        val lower = normalized.lowercase()
                        val leaf = lower.substringAfterLast('/')
                        val wanted = leaf == "buildmanifest.plist" ||
                            leaf == "restore.plist" ||
                            leaf.startsWith("iboot") ||
                            leaf.startsWith("kernelcache") ||
                            leaf.startsWith("devicetree") ||
                            leaf.startsWith("llb") ||
                            (lower.contains("all_flash") && (leaf.endsWith(".img3") || leaf.endsWith(".plist")))
                        if (!entry.isDirectory && wanted) {
                            val safeParts = normalized.split('/').filter {
                                it.isNotBlank() && it != "." && it != ".."
                            }
                            require(safeParts.isNotEmpty()) { "Invalid archive path." }
                            val destination = File(target, safeParts.joinToString("/"))
                            require(destination.canonicalPath.startsWith(target.canonicalPath + File.separator)) {
                                "Unsafe archive path rejected."
                            }
                            destination.parentFile?.mkdirs()
                            var fileBytes = 0L
                            FileOutputStream(destination).use { output ->
                                while (true) {
                                    val read = zip.read(buffer)
                                    if (read < 0) break
                                    fileBytes += read
                                    totalBytes += read
                                    require(fileBytes <= MAX_FILE_BYTES) { "Boot asset exceeds the per-file extraction limit." }
                                    require(totalBytes <= MAX_TOTAL_BYTES) { "Boot assets exceed the extraction limit." }
                                    output.write(buffer, 0, read)
                                }
                            }
                            extracted.add(destination)
                        } else {
                            while (zip.read(buffer) >= 0) { /* Skip non-boot payloads. */ }
                        }
                        zip.closeEntry()
                    }
                }
            } ?: throw IllegalStateException("Unable to open IPSW.")
            if (extracted.isEmpty()) throw IllegalStateException("No recognized boot assets were found in this IPSW.")
            return Result(target, extracted, totalBytes)
        } catch (error: Exception) {
            target.deleteRecursively()
            throw error
        }
    }
}
