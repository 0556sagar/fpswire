package com.sagar.fpswire.data.telemetry

/** Returns "VK", "GL" or null. Never guesses. */
object GraphicsApiParser {
    private fun hasEnabledFlag(section: String, key: String): Boolean {
        return section.lineSequence().any { line ->
            val separator = line.indexOf('=')
            if (separator < 0 || line.substring(0, separator).trim() != key) {
                false
            } else {
                line.substring(separator + 1)
                    .trim()
                    .split(Regex("\\s+"))
                    .firstOrNull()
                    ?.toIntOrNull() == 1
            }
        }
    }

    fun fromGpuDump(dump: String, packageName: String): String? {
        val sections = dump.split("appPackageName = ").drop(1)
            .filter { section -> section.substringBefore('\n').trim() == packageName }
        return when {
            sections.any { hasEnabledFlag(it, "createdVulkanSwapchain") } -> "VK"
            sections.any {
                hasEnabledFlag(it, "createdGlesContext") || hasEnabledFlag(it, "gles1InUse")
            } -> "GL"
            else -> null
        }
    }

    fun fromGfxInfo(out: String): String? = when {
        "Skia (Vulkan)" in out -> "VK"
        "Skia (OpenGL)" in out -> "GL"
        else -> null
    }
}
