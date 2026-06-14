package com.napper.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.napper.ui.screens.ConnectionScreen
import com.napper.ui.screens.HomeScreen

@Composable
fun NapperNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(
                onNavigateToConnection = { navController.navigate("connection") }
            )
        }
        composable("connection") {
            ConnectionScreen()
        }
    }
}
