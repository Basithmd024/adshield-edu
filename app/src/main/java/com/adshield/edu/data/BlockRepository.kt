package com.adshield.edu.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory repository for blocked requests.
 * Provides a reactive stream of block stats for the UI dashboard.
 *
 * Educational note: In a production app, this would be backed by
 * a database (Room) for persistence. We keep it in-memory for simplicity.
 */
class BlockRepository {

    private val _entries = mutableListOf<BlockLogEntry>()

    private val _stats = MutableStateFlow(BlockStats())
    val stats: StateFlow<BlockStats> = _stats.asStateFlow()

    private val _isVpnActive = MutableStateFlow(false)
    val isVpnActive: StateFlow<Boolean> = _isVpnActive.asStateFlow()

    private val _isWebViewBlockingActive = MutableStateFlow(true)
    val isWebViewBlockingActive: StateFlow<Boolean> = _isWebViewBlockingActive.asStateFlow()

    /**
     * Log a blocked request/element.
     * Thread-safe via synchronized block.
     */
    @Synchronized
    fun logBlocked(entry: BlockLogEntry) {
        _entries.add(entry)

        // Keep only last 500 entries in memory
        if (_entries.size > 500) {
            _entries.removeAt(0)
        }

        // Update stats
        _stats.update {
            BlockStats(
                totalBlocked = _entries.size,
                dnsBlocked = _entries.count { e -> e.source == BlockSource.VPN_DNS },
                webviewBlocked = _entries.count { e -> e.source == BlockSource.WEBVIEW_REQUEST },
                jsBlocked = _entries.count { e -> e.source == BlockSource.WEBVIEW_JS },
                cssBlocked = _entries.count { e -> e.source == BlockSource.WEBVIEW_CSS },
                recentEntries = _entries.takeLast(20).reversed()
            )
        }
    }

    /**
     * Convenience method to log a DNS block.
     */
    fun logDnsBlocked(domain: String) {
        logBlocked(
            BlockLogEntry(
                domain = domain,
                type = BlockType.DNS,
                source = BlockSource.VPN_DNS
            )
        )
    }

    /**
     * Convenience method to log a WebView network block.
     */
    fun logWebViewBlocked(url: String) {
        logBlocked(
            BlockLogEntry(
                domain = extractDomain(url),
                type = BlockType.NETWORK,
                source = BlockSource.WEBVIEW_REQUEST
            )
        )
    }

    /**
     * Convenience method to log a JS injection block.
     */
    fun logJsBlocked(detail: String, type: BlockType = BlockType.SCRIPT) {
        logBlocked(
            BlockLogEntry(
                domain = detail,
                type = type,
                source = BlockSource.WEBVIEW_JS
            )
        )
    }

    fun setVpnActive(active: Boolean) {
        _isVpnActive.update { active }
    }

    fun setWebViewBlockingActive(active: Boolean) {
        _isWebViewBlockingActive.update { active }
    }

    fun clearLog() {
        _entries.clear()
        _stats.update { BlockStats() }
    }

    private fun extractDomain(url: String): String {
        return try {
            val withoutScheme = url.removePrefix("https://").removePrefix("http://")
            withoutScheme.substringBefore("/").substringBefore("?")
        } catch (e: Exception) {
            url.take(60)
        }
    }
}
