package com.onyx.iosqemu

import android.os.Build
import java.io.File

/** Reads host CPU details exposed by Android; this does not enable QEMU acceleration. */
object CpuDiagnostics {
    fun report(): String {
        val cpuInfo = try {
            File("/proc/cpuinfo").takeIf { it.canRead() }
                ?.bufferedReader()?.use { it.readText().take(256 * 1024) }.orEmpty()
        } catch (_: Exception) {
            ""
        }

        fun firstValue(vararg keys: String): String? {
            for (key in keys) {
                val value = Regex("(?im)^\\s*" + Regex.escape(key) + "\\s*:\\s*(.+)$")
                    .find(cpuInfo)?.groupValues?.getOrNull(1)?.trim()
                if (!value.isNullOrBlank()) return value
            }
            return null
        }

        val cpuName = firstValue("model name", "Hardware", "Processor", "cpu model")
            ?: Build.HARDWARE.takeIf { it.isNotBlank() }
            ?: "Not exposed by Android"
        val cores = Runtime.getRuntime().availableProcessors()
        val abi = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "Unknown" }
        val features = firstValue("Features")
        val implementer = firstValue("CPU implementer")
        val part = firstValue("CPU part")
        val details = listOfNotNull(
            implementer?.let { "Implementer: $it" },
            part?.let { "CPU part: $it" },
            features?.let { "ARM features: $it" }
        )

        return buildString {
            appendLine("Real host CPU")
            appendLine("Model: $cpuName")
            appendLine("Logical CPUs available: $cores")
            appendLine("Android ABI: $abi")
            appendLine("Hardware platform: ${Build.HARDWARE}")
            if (details.isNotEmpty()) {
                appendLine(details.joinToString("\\n"))
            } else {
                appendLine("Detailed CPU features are restricted or unavailable.")
            }
            append("QEMU acceleration: not connected yet (no KVM/passthrough enabled).")
        }
    }
}
