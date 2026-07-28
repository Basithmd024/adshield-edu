package com.adshield.edu.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.adshield.edu.ui.screens.*

/**
 * Navigation routes for the app.
 */
object Routes {
    const val HOME = "home"
    const val YOUTUBE = "youtube"
    const val DNS_FILTER = "dns_filter"
    const val LEARN = "learn"
}

/**
 * Main navigation graph connecting all screens.
 */
@Composable
fun AppNavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onNavigateToYouTube = { navController.navigate(Routes.YOUTUBE) },
                onNavigateToLearn = { navController.navigate(Routes.LEARN) }
            )
        }

        composable(Routes.YOUTUBE) {
            YouTubeScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.DNS_FILTER) {
            DnsFilterScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.LEARN) {
            LearnScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
