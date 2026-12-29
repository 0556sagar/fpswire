package com.sagar.fpswire.data.telemetry

/**
 * Extracts the resumed app package from ActivityManager/WindowManager component records.
 * Android releases and vendor ROMs format these records slightly differently.
 */
object ForegroundAppParser {
    private val componentPattern = Regex(
        """(?:^|[\s=])([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)/([A-Za-z0-9_.$]+)"""
    )

    fun fromComponentLine(line: String): String? =
        componentPattern.findAll(line).lastOrNull()?.groupValues?.get(1)

    /** Accessibility observes window focus directly; prefer it over a possibly stale vendor dumpsys result. */
    fun resolveForeground(rootPackage: String?, accessibilityPackage: String?): String? =
        accessibilityPackage?.takeIf { it.isNotBlank() } ?: rootPackage?.takeIf { it.isNotBlank() }
}