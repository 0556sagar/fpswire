package com.sagar.fpswire.data.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GraphicsApiParserTest {
    @Test
    fun selectsOnlyTheRequestedPackageSection() {
        val dump = """
            appPackageName = com.other.game
            createdVulkanSwapchain = 1
            appPackageName = com.example.game
            createdGlesContext = 1
        """.trimIndent()
        assertEquals("GL", GraphicsApiParser.fromGpuDump(dump, "com.example.game"))
    }

    @Test
    fun doesNotTreatTenAsAnEnabledFlag() {
        val dump = """
            appPackageName = com.example.game
            createdVulkanSwapchain = 10
            createdGlesContext = 0
            gles1InUse = 0
        """.trimIndent()
        assertNull(GraphicsApiParser.fromGpuDump(dump, "com.example.game"))
    }

    @Test
    fun prefersVulkanWhenBothContextsAreReported() {
        val dump = """
            appPackageName = com.example.game
            createdVulkanSwapchain = 1
            createdGlesContext = 1
        """.trimIndent()
        assertEquals("VK", GraphicsApiParser.fromGpuDump(dump, "com.example.game"))
    }

    @Test
    fun parsesGraphicsInfoPipeline() {
        assertEquals("VK", GraphicsApiParser.fromGfxInfo("Pipeline=Skia (Vulkan)"))
        assertEquals("GL", GraphicsApiParser.fromGfxInfo("Pipeline=Skia (OpenGL)"))
        assertNull(GraphicsApiParser.fromGfxInfo("Pipeline=Unknown"))
    }
}