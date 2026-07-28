package com.adshield.edu.vpn

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Manages the domain blocklist loaded from assets/blocklist.txt.
 *
 * Educational note: This uses a HashSet for O(1) domain lookup,
 * similar to how production ad blockers store their filter lists
 * for fast matching performance.
 */
class DomainBlocklist(private val context: Context) {

    private val blockedDomains = HashSet<String>(200)
    private var isLoaded = false

    /**
     * Load the blocklist from assets.
     * Ignores comment lines (starting with #) and blank lines.
     */
    fun load() {
        if (isLoaded) return

        try {
            val inputStream = context.assets.open("blocklist.txt")
            val reader = BufferedReader(InputStreamReader(inputStream))

            reader.useLines { lines ->
                lines.forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                        blockedDomains.add(trimmed.lowercase())
                    }
                }
            }
            isLoaded = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Check if a domain should be blocked.
     * Also checks parent domains (e.g., "sub.ads.example.com"
     * matches if "ads.example.com" is in the blocklist).
     */
    fun isBlocked(domain: String): Boolean {
        if (!isLoaded) return false

        val lowerDomain = domain.lowercase().removeSuffix(".")

        // Direct match
        if (blockedDomains.contains(lowerDomain)) return true

        // Check parent domains
        var remaining = lowerDomain
        while (remaining.contains('.')) {
            remaining = remaining.substringAfter('.')
            if (blockedDomains.contains(remaining)) return true
        }

        return false
    }

    /**
     * Get the total number of domains in the blocklist.
     */
    fun size(): Int = blockedDomains.size

    /**
     * Get all blocked domains (for educational display).
     */
    fun getAllDomains(): List<String> = blockedDomains.toList().sorted()
}
