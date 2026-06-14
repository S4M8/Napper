package com.napper.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.napper.mvi.NapperViewModel
import com.napper.ui.screens.ConnectionScreen
import com.napper.ui.screens.ControlScreen
import com.napper.ui.screens.HomeScreen
import com.napper.ui.screens.SettingsScreen

@Composable
fun NapperNavHost(
    viewModel: NapperViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onNavigateToConnection = { navController.navigate("connection") }
            )
        }
        composable("connection") {
            ConnectionScreen(
                viewModel = viewModel,
                onNavigateToControl = { navController.navigate("control") }
            )
        }
        composable("control") {
            ControlScreen(
                viewModel = viewModel,
                onDisconnected = {
                    navController.popBackStack("connection", false)
                },
                onNavigateToSettings = {
                    navController.navigate("settings")
                },
            )
        }
        composable("settings") {
            SettingsScreen(
                viewModel = viewModel,
                onBack = {
                    navController.popBackStack()
                },
            )
        }
    }
}
