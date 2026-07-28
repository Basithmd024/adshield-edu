@file:SuppressLint("SetJavaScriptEnabled")

package com.adshield.edu.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adshield.edu.AdShieldApp
import com.adshield.edu.ui.theme.*
import com.adshield.edu.webview.AdBlockWebChromeClient
import com.adshield.edu.webview.AdBlockWebViewClient
import com.adshield.edu.webview.JsInjector

/**
 * YouTube browser screen with built-in ad blocking.
 *
 * Loads m.youtube.com in a WebView with:
 * - Request interception (blocks ad URLs)
 * - CSS cosmetic filtering (hides ad elements)
 * - JavaScript injection (intercepts ad scripts)
 *
 * The user can toggle blocking ON/OFF to compare the experience.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val repository = AdShieldApp.instance.blockRepository
    val stats by repository.stats.collectAsStateWithLifecycle()
    val isBlockingActive by repository.isWebViewBlockingActive.collectAsStateWithLifecycle()

    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageTitle by remember { mutableStateOf("YouTube") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var showStats by remember { mutableStateOf(false) }

    // Initialize injector
    val jsInjector = remember {
        JsInjector(context).apply { initialize() }
    }

    val webViewClient = remember {
        AdBlockWebViewClient(jsInjector)
    }

    val webChromeClient = remember {
        AdBlockWebChromeClient().apply {
            onProgressChanged = { progress -> loadProgress = progress }
            onTitleChanged = { title -> pageTitle = title }
        }
    }

    // Update blocking state when toggle changes
    LaunchedEffect(isBlockingActive) {
        webViewClient.setBlockingEnabled(isBlockingActive)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = pageTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Text(
                            text = if (isBlockingActive) "🛡️ Ad blocking ON" else "⚠️ Ad blocking OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBlockingActive) BlockedGreen else WarningAmber
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    // Toggle blocking
                    IconButton(onClick = {
                        repository.setWebViewBlockingActive(!isBlockingActive)
                        // Reload page to apply/remove blocking
                        webView?.reload()
                    }) {
                        Icon(
                            if (isBlockingActive) Icons.Filled.Shield else Icons.Filled.RemoveCircle,
                            contentDescription = "Toggle blocking",
                            tint = if (isBlockingActive) BlockedGreen else ErrorRed
                        )
                    }

                    // Show stats overlay
                    IconButton(onClick = { showStats = !showStats }) {
                        BadgedBox(
                            badge = {
                                if (stats.totalBlocked > 0) {
                                    Badge { Text("${stats.totalBlocked}") }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Analytics, "Stats")
                        }
                    }

                    // Refresh
                    IconButton(onClick = { webView?.reload() }) {
                        Icon(Icons.Filled.Refresh, "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // WebView
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        this.webViewClient = webViewClient
                        this.webChromeClient = webChromeClient

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                            // Set mobile user agent
                            userAgentString = userAgentString?.replace("; wv", "")
                        }

                        webView = this
                        loadUrl("https://m.youtube.com")
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Loading progress bar
            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = PrimaryDark
                )
            }

            // Stats overlay
            AnimatedVisibility(
                visible = showStats,
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "🛡️ Blocking Stats",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatItem("Network", stats.webviewBlocked, "📡")
                            StatItem("Scripts", stats.jsBlocked, "💉")
                            StatItem("CSS", stats.cssBlocked, "🎨")
                            StatItem("DNS", stats.dnsBlocked, "🌐")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Total: ${stats.totalBlocked} blocked",
                            style = MaterialTheme.typography.bodySmall,
                            color = BlockedGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatItem(label: String, count: Int, emoji: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji)
        Text(
            text = "$count",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
