package com.adshield.edu.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adshield.edu.AdShieldApp
import com.adshield.edu.ui.components.BlockCounter
import com.adshield.edu.ui.components.BlockedDomainList
import com.adshield.edu.ui.components.ToggleCard
import com.adshield.edu.ui.theme.*
import com.adshield.edu.vpn.AdBlockVpnService

/**
 * Main dashboard screen showing:
 * - Animated block counter with per-layer breakdown
 * - Toggle controls for DNS VPN and WebView blocking
 * - Live log of recently blocked items
 * - Navigation buttons to YouTube browser and Learn screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToYouTube: () -> Unit,
    onNavigateToLearn: () -> Unit
) {
    val context = LocalContext.current
    val repository = AdShieldApp.instance.blockRepository

    val stats by repository.stats.collectAsStateWithLifecycle()
    val isVpnActive by repository.isVpnActive.collectAsStateWithLifecycle()
    val isWebViewBlocking by repository.isWebViewBlockingActive.collectAsStateWithLifecycle()

    // VPN permission launcher
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Permission granted, start VPN
            val intent = Intent(context, AdBlockVpnService::class.java).apply {
                action = AdBlockVpnService.ACTION_START
            }
            context.startService(intent)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = null,
                            tint = PrimaryDark,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AdShield EDU",
                            fontWeight = FontWeight.Bold
                        )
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
            // Block Counter
            BlockCounter(
                totalBlocked = stats.totalBlocked,
                dnsBlocked = stats.dnsBlocked,
                webviewBlocked = stats.webviewBlocked,
                jsBlocked = stats.jsBlocked
            )

            // Quick Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onNavigateToYouTube,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryDark
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Outlined.PlayCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("YouTube Browser")
                }

                OutlinedButton(
                    onClick = onNavigateToLearn,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Learn")
                }
            }

            // Blocking Layer Toggles
            Text(
                text = "Blocking Layers",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            ToggleCard(
                title = "DNS VPN Filter",
                description = "System-wide DNS sinkhole blocking",
                emoji = "🌐",
                isActive = isVpnActive,
                onToggle = { enabled ->
                    if (enabled) {
                        // Check VPN permission
                        val vpnIntent = VpnService.prepare(context)
                        if (vpnIntent != null) {
                            vpnPermissionLauncher.launch(vpnIntent)
                        } else {
                            // Permission already granted
                            val intent = Intent(context, AdBlockVpnService::class.java).apply {
                                action = AdBlockVpnService.ACTION_START
                            }
                            context.startService(intent)
                        }
                    } else {
                        val intent = Intent(context, AdBlockVpnService::class.java).apply {
                            action = AdBlockVpnService.ACTION_STOP
                        }
                        context.startService(intent)
                    }
                }
            )

            ToggleCard(
                title = "WebView Ad Blocker",
                description = "JS injection + CSS filtering + request blocking",
                emoji = "🧱",
                isActive = isWebViewBlocking,
                onToggle = { enabled ->
                    repository.setWebViewBlockingActive(enabled)
                }
            )

            // Live Block Log
            BlockedDomainList(entries = stats.recentEntries)

            // Clear log button
            if (stats.totalBlocked > 0) {
                TextButton(
                    onClick = { repository.clearLog() },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Clear Log")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
