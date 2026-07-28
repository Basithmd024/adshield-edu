package com.adshield.edu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adshield.edu.ui.theme.*

/**
 * Animated counter that displays the total number of blocked ads/trackers.
 * Features a gradient background and smooth count animation.
 */
@Composable
fun BlockCounter(
    totalBlocked: Int,
    dnsBlocked: Int,
    webviewBlocked: Int,
    jsBlocked: Int,
    modifier: Modifier = Modifier
) {
    val animatedTotal by animateIntAsState(
        targetValue = totalBlocked,
        animationSpec = tween(durationMillis = 500),
        label = "counter"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(ShieldGradientStart, ShieldGradientEnd)
                )
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "🛡️",
            fontSize = 40.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$animatedTotal",
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark
        )
        Text(
            text = "Ads & Trackers Blocked",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimaryDark.copy(alpha = 0.9f)
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Breakdown row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatChip(label = "DNS", count = dnsBlocked, emoji = "🌐")
            StatChip(label = "Network", count = webviewBlocked, emoji = "📡")
            StatChip(label = "Script", count = jsBlocked, emoji = "💉")
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    count: Int,
    emoji: String
) {
    val animatedCount by animateIntAsState(
        targetValue = count,
        animationSpec = tween(durationMillis = 500),
        label = "stat_$label"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark.copy(alpha = 0.3f))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(text = emoji, fontSize = 18.sp)
        Text(
            text = "$animatedCount",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimaryDark.copy(alpha = 0.7f)
        )
    }
}
