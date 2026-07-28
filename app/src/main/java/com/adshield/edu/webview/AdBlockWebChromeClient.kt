package com.adshield.edu.webview

import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.adshield.edu.AdShieldApp
import com.adshield.edu.data.BlockType
import org.json.JSONObject

/**
 * Custom WebChromeClient that listens to console messages
 * from our injected JavaScript to capture blocked ad reports.
 *
 * EDUCATIONAL NOTE:
 * Our injected JS communicates back to the Android app via console.log()
 * messages with special prefixes:
 *   - [AdShield-BLOCKED] → reports a single blocked item
 *   - [AdShield-STATS] → reports aggregated statistics
 *
 * This is a simple bridge pattern between WebView JS and native Android.
 */
class AdBlockWebChromeClient : WebChromeClient() {

    companion object {
        private const val TAG = "AdBlockChrome"
        private const val BLOCKED_PREFIX = "[AdShield-BLOCKED]"
        private const val STATS_PREFIX = "[AdShield-STATS]"
    }

    var onProgressChanged: ((Int) -> Unit)? = null
    var onTitleChanged: ((String) -> Unit)? = null

    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
        val message = consoleMessage?.message() ?: return false

        when {
            message.startsWith(BLOCKED_PREFIX) -> {
                handleBlockedMessage(message.removePrefix(BLOCKED_PREFIX))
            }
            message.startsWith(STATS_PREFIX) -> {
                // Stats messages are logged but not actively processed
                Log.d(TAG, "Stats: ${message.removePrefix(STATS_PREFIX)}")
            }
            message.startsWith("[AdShield]") -> {
                Log.d(TAG, message)
            }
        }

        return super.onConsoleMessage(consoleMessage)
    }

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChanged?.invoke(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        title?.let { onTitleChanged?.invoke(it) }
    }

    private fun handleBlockedMessage(json: String) {
        try {
            val obj = JSONObject(json)
            val type = obj.optString("type", "unknown")
            val detail = obj.optString("detail", "")

            val blockType = when (type) {
                "fetch" -> BlockType.NETWORK
                "xhr" -> BlockType.NETWORK
                "dom" -> BlockType.DOM_ELEMENT
                "skip" -> BlockType.SKIPPED
                "fastforward" -> BlockType.SKIPPED
                else -> BlockType.SCRIPT
            }

            AdShieldApp.instance.blockRepository.logJsBlocked(detail, blockType)
            Log.d(TAG, "JS blocked [$type]: $detail")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing blocked message", e)
        }
    }
}
