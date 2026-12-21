package com.onyx.iosqemu

import android.content.Context
import android.content.pm.PackageManager

/** Reads Android's declared Vulkan hardware feature level/version. */
object VulkanDiagnostics {
    private const val VULKAN_1_1 = (1 shl 22) or (1 shl 12)
    private const val VULKAN_1_2 = (1 shl 22) or (2 shl 12)

    fun report(context: Context): String {
        val pm = context.packageManager
        val feature = pm.systemAvailableFeatures
            ?.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
        val encoded = feature?.version ?: 0
        val major = encoded ushr 22
        val minor = (encoded ushr 12) and 0x3ff
        val patch = encoded and 0xfff
        val version = if (encoded == 0) null else "$major.$minor.$patch"
        val level = when {
            encoded >= VULKAN_1_2 -> "Vulkan 1.2+ supported"
            encoded >= VULKAN_1_1 -> "Vulkan 1.1 supported"
            encoded > 0 -> "Vulkan $version reported; below 1.1"
            else -> "Vulkan hardware version not reported by Android"
        }
        val hardwareLevel = pm.systemAvailableFeatures
            ?.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL }
            ?.version
        val levelText = hardwareLevel?.let { "\nVulkan hardware level: $it" } ?: ""
        return "Vulkan: $level\nDriver API version: ${version ?: "unknown"}$levelText"
    }
}
