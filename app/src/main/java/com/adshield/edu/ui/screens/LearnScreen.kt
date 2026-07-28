package com.adshield.edu.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adshield.edu.ui.theme.*

/**
 * Educational screen explaining how each ad-blocking technique works.
 * Designed to teach users the fundamentals of ad blocking.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnScreen(
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("📚 How Ad Blocking Works") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Layer 1: DNS Filtering
            LearnCard(
                emoji = "🌐",
                title = "Layer 1: DNS Filtering",
                subtitle = "System-Wide Network Blocking",
                color = PrimaryDark,
                content = """
                    When you visit a website, your device first asks a DNS server "What's the IP address for ads.youtube.com?"
                    
                    Our VPN intercepts this question. If the domain is in our blocklist, we answer with "0.0.0.0" — a dead-end address. The ad content never loads because the device can't find the server.
                    
                    This is called "DNS Sinkholing" and it works system-wide, blocking ads in all apps.
                """.trimIndent(),
                codeExample = """
                    // DNS query arrives: "ads.youtube.com"
                    if (blocklist.contains("ads.youtube.com")) {
                        return "0.0.0.0"  // Sinkhole! 🕳️
                    } else {
                        return realDns.resolve(domain)  // Allow ✅
                    }
                """.trimIndent(),
                limitation = "YouTube serves ads from the same domain (googlevideo.com) as regular videos. DNS blocking alone can't distinguish ad videos from content videos."
            )

            // Layer 2: Request Interception
            LearnCard(
                emoji = "📡",
                title = "Layer 2: Request Interception",
                subtitle = "WebView Network Blocking",
                color = SecondaryDark,
                content = """
                    Inside our WebView browser, we intercept every HTTP request before it's sent. We check the URL against known ad-serving patterns.
                    
                    For example, if YouTube tries to load:
                    • youtube.com/pagead/interaction/
                    • googleads.g.doubleclick.net/...
                    
                    We return an empty response instead of fetching the ad.
                """.trimIndent(),
                codeExample = """
                    // In shouldInterceptRequest:
                    if (url.contains("pagead") || 
                        url.contains("doubleclick")) {
                        return emptyResponse()  // Block! 🛡️
                    }
                    return null  // Allow normal loading ✅
                """.trimIndent(),
                limitation = "YouTube frequently changes URL patterns and obfuscates ad request URLs, requiring constant updates to the pattern list."
            )

            // Layer 3: CSS Cosmetic Filtering
            LearnCard(
                emoji = "🎨",
                title = "Layer 3: CSS Cosmetic Filtering",
                subtitle = "Visual Element Hiding",
                color = BlockedGreen,
                content = """
                    Even when ad data loads, we can hide it visually. We inject a CSS stylesheet that targets YouTube's ad container elements by their class names and IDs.
                    
                    This is like putting an invisible blanket over the ad — the data is there, but you don't see it. Brave browser calls this "cosmetic filtering."
                """.trimIndent(),
                codeExample = """
                    /* Injected CSS hides ad containers */
                    .ytp-ad-module,
                    .ytp-ad-overlay-container,
                    ytd-ad-slot-renderer {
                        display: none !important;
                        height: 0 !important;
                    }
                """.trimIndent(),
                limitation = "YouTube can change class names at any time. Also, the ad data still downloads (uses bandwidth) — it's just hidden visually."
            )

            // Layer 4: JavaScript Injection
            LearnCard(
                emoji = "💉",
                title = "Layer 4: JavaScript Injection",
                subtitle = "Script-Level Interception",
                color = WarningAmber,
                content = """
                    The most powerful technique. We inject JavaScript that:
                    
                    1. Overrides fetch() and XMLHttpRequest to block ad network calls
                    2. Uses MutationObserver to watch the DOM and remove ad elements as soon as they appear
                    3. Auto-clicks "Skip Ad" buttons
                    4. Fast-forwards through unskippable ads
                    
                    This is similar to Brave's "scriptlet injection" technique.
                """.trimIndent(),
                codeExample = """
                    // Override fetch to intercept ad requests
                    const originalFetch = window.fetch;
                    window.fetch = function(...args) {
                        if (isAdUrl(args[0])) {
                            return Promise.resolve(
                                new Response('')  // Block! 💉
                            );
                        }
                        return originalFetch.apply(this, args);
                    };
                """.trimIndent(),
                limitation = "YouTube can detect script tampering. This triggers an ongoing 'arms race' where both sides constantly update their code."
            )

            // Arms Race Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = ErrorRed.copy(alpha = 0.1f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "⚔️ The Arms Race",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = """
                            Ad blocking is an ongoing technical battle:
                            
                            1. Ad blockers create new filters
                            2. YouTube updates detection code
                            3. Users see warnings or broken playback
                            4. Blockers update their rules
                            5. Repeat forever ♻️
                            
                            This is why no ad blocker is 100% effective all the time. It's a constant game of cat and mouse between platforms and privacy tools.
                            
                            Brave browser handles this by pushing "component updates" — new filter rules that deploy without needing a full browser update.
                        """.trimIndent(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun LearnCard(
    emoji: String,
    title: String,
    subtitle: String,
    color: Color,
    content: String,
    codeExample: String,
    limitation: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row {
                Text(text = emoji, style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Code example
            Text(
                text = codeExample,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceDark)
                    .padding(12.dp),
                color = BlockedGreen
            )

            // Limitation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(WarningAmber.copy(alpha = 0.1f))
                    .padding(12.dp)
            ) {
                Text("⚠️ ")
                Text(
                    text = limitation,
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber
                )
            }
        }
    }
}
