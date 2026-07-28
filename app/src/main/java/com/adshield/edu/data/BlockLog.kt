package com.adshield.edu.data

/**
 * Represents a single blocked request or element.
 * Used in the educational dashboard to show what was blocked and how.
 */
data class BlockLogEntry(
    val id: Long = System.currentTimeMillis(),
    val domain: String,
    val type: BlockType,
    val source: BlockSource,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * The type of content that was blocked.
 */
enum class BlockType(val label: String, val emoji: String) {
    DNS("DNS Request", "🌐"),
    NETWORK("Network Request", "📡"),
    DOM_ELEMENT("DOM Element", "🧱"),
    SCRIPT("Script Injection", "💉"),
    CSS("CSS Hidden", "🎨"),
    SKIPPED("Ad Skipped", "⏭️")
}

/**
 * Which blocking layer caught it.
 */
enum class BlockSource(val label: String) {
    VPN_DNS("DNS VPN Filter"),
    WEBVIEW_REQUEST("WebView Request Intercept"),
    WEBVIEW_JS("JavaScript Injection"),
    WEBVIEW_CSS("CSS Cosmetic Filter")
}

/**
 * Aggregated stats for the dashboard.
 */
data class BlockStats(
    val totalBlocked: Int = 0,
    val dnsBlocked: Int = 0,
    val webviewBlocked: Int = 0,
    val jsBlocked: Int = 0,
    val cssBlocked: Int = 0,
    val recentEntries: List<BlockLogEntry> = emptyList()
)
