package com.adshield.edu.webview

import android.content.Context

/**
 * Handles loading and injecting JavaScript and CSS into the WebView.
 *
 * EDUCATIONAL NOTE:
 * This mimics how browser-based ad blockers like Brave Shields work:
 * 1. CSS injection = "Cosmetic Filtering" (hides ad elements visually)
 * 2. JS injection = "Scriptlet Injection" (intercepts ad-loading scripts)
 */
class JsInjector(private val context: Context) {

    private var jsCode: String? = null
    private var cssCode: String? = null

    /**
     * Load the adblock JS and CSS from assets.
     */
    fun initialize() {
        jsCode = loadAsset("youtube_adblock.js")
        cssCode = loadAsset("youtube_adblock.css")
    }

    /**
     * Get the JavaScript code to inject into the page.
     * Wraps it in an eval-safe format for WebView.
     */
    fun getJsInjectionCode(): String {
        return jsCode ?: ""
    }

    /**
     * Get JavaScript that injects the CSS stylesheet into the page.
     * This is how cosmetic filtering works — we add a <style> element
     * with our blocking CSS rules.
     */
    fun getCssInjectionCode(): String {
        val css = cssCode?.replace("\\", "\\\\")
            ?.replace("'", "\\'")
            ?.replace("\n", "\\n")
            ?.replace("\r", "")
            ?: return ""

        return """
            (function() {
                var existingStyle = document.getElementById('adshield-css');
                if (existingStyle) return;
                
                var style = document.createElement('style');
                style.id = 'adshield-css';
                style.type = 'text/css';
                style.textContent = '$css';
                
                var head = document.head || document.getElementsByTagName('head')[0];
                if (head) {
                    head.appendChild(style);
                    console.log('[AdShield] CSS cosmetic filter injected');
                }
            })();
        """.trimIndent()
    }

    /**
     * Get the full injection code (JS + CSS combined).
     */
    fun getFullInjectionCode(): String {
        return buildString {
            append(getCssInjectionCode())
            append("\n\n")
            append(getJsInjectionCode())
        }
    }

    private fun loadAsset(filename: String): String? {
        return try {
            context.assets.open(filename)
                .bufferedReader()
                .use { it.readText() }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
