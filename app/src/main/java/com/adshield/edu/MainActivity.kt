package com.adshield.edu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.adshield.edu.ui.navigation.AppNavGraph
import com.adshield.edu.ui.theme.AdShieldTheme

/**
 * Main entry point for AdShield EDU.
 *
 * This educational app demonstrates how mobile ad blocking works
 * using three techniques:
 * 1. DNS-based VPN filtering (system-wide)
 * 2. WebView request interception (in-browser)
 * 3. JavaScript/CSS injection (content-level)
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AdShieldTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    AppNavGraph(navController = navController)
                }
            }
        }
    }
}
