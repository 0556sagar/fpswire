package com.sagar.fpswire.data.telemetry

/** Returns "VK", "GL" or null. Never guesses. */
object GraphicsApiParser {
    fun fromGpuDump(dump: String, packageName: String): String? {
        val sections = dump.split("appPackageName = ").drop(1)
            .filter { it.lineSequence().first().trim() == packageName }
        return when {
            sections.any { "createdVulkanSwapchain = 1" in it } -> "VK"
            sections.any { "createdGlesContext = 1" in it || "gles1InUse = 1" in it } -> "GL"
            else -> null
        }
    }

    fun fromGfxInfo(out: String): String? = when {
        "Skia (Vulkan)" in out -> "VK"
        "Skia (OpenGL)" in out -> "GL"
        else -> null
    }
}
