package com.adshield.edu.webview

import android.graphics.Bitmap
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.adshield.edu.AdShieldApp
import java.io.ByteArrayInputStream

/**
 * Custom WebViewClient that implements ad blocking for YouTube.
 *
 * EDUCATIONAL NOTE - Three blocking techniques demonstrated:
 *
 * 1. REQUEST INTERCEPTION (shouldInterceptRequest):
 *    - Inspects every network request the WebView makes
 *    - Blocks requests matching known ad-serving URL patterns
 *    - Returns an empty response so the page doesn't break
 *
 * 2. CSS INJECTION (onPageFinished):
 *    - After the page loads, inject CSS that hides ad elements
 *    - This is "Cosmetic Filtering" — the ad data may load,
 *      but the user doesn't see it
 *
 * 3. JAVASCRIPT INJECTION (onPageFinished):
 *    - Inject JS that overrides fetch/XHR to block ad requests
 *    - Adds a MutationObserver to remove ad elements dynamically
 *    - Auto-skips skippable ads
 */
class AdBlockWebViewClient(
    private val jsInjector: JsInjector,
    private val onBlockedUrl: (String) -> Unit = {}
) : WebViewClient() {

    companion object {
        private const val TAG = "AdBlockWebView"

        // URL patterns that indicate ad content
        private val AD_URL_PATTERNS = listOf(
            "pagead",
            "googleads",
            "googlesyndication",
            "doubleclick.net",
            "googleadservices",
            "youtube.com/api/stats/ads",
            "youtube.com/pagead/",
            "youtube.com/ptracking",
            "youtube.com/get_midroll",
            "/ad_break",
            "play.google.com/log",
            "s0.2mdn.net",
            "s1.2mdn.net",
            "ads.youtube.com",
            "adservice.google",
        )

        // Domains that are purely ad-serving
        private val AD_DOMAINS = setOf(
            "pagead2.googlesyndication.com",
            "googleads.g.doubleclick.net",
            "ad.doubleclick.net",
            "googleadservices.com",
            "www.googleadservices.com",
            "adservice.google.com",
            "ads.youtube.com",
            "s0.2mdn.net",
            "s1.2mdn.net",
        )
    }

    private var isBlockingEnabled = true

    fun setBlockingEnabled(enabled: Boolean) {
        isBlockingEnabled = enabled
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        if (!isBlockingEnabled) return null

        val url = request?.url?.toString() ?: return null
        val host = request.url?.host ?: ""

        // Check against ad domains
        if (AD_DOMAINS.contains(host)) {
            Log.d(TAG, "🛡️ BLOCKED (domain): $host")
            AdShieldApp.instance.blockRepository.logWebViewBlocked(url)
            onBlockedUrl(host)
            return createEmptyResponse()
        }

        // Check against ad URL patterns
        for (pattern in AD_URL_PATTERNS) {
            if (url.contains(pattern, ignoreCase = true)) {
                Log.d(TAG, "🛡️ BLOCKED (pattern): ${url.take(80)}")
                AdShieldApp.instance.blockRepository.logWebViewBlocked(url)
                onBlockedUrl(url.take(80))
                return createEmptyResponse()
            }
        }

        return null // Allow the request
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        Log.d(TAG, "Page loading: $url")
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)

        if (!isBlockingEnabled) return

        // Inject CSS cosmetic filter
        view?.evaluateJavascript(jsInjector.getCssInjectionCode(), null)

        // Inject JavaScript ad blocker
        view?.evaluateJavascript(jsInjector.getJsInjectionCode(), null)

        Log.d(TAG, "✅ Ad blocking scripts injected into: $url")
    }

    /**
     * Create an empty response to return for blocked requests.
     * The WebView will receive a valid but empty response,
     * preventing errors while blocking the ad content.
     */
    private fun createEmptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            ByteArrayInputStream(ByteArray(0))
        )
    }
}
