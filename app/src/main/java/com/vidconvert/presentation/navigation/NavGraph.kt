package com.vidconvert.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vidconvert.presentation.screen.convert.ConvertScreen
import com.vidconvert.presentation.screen.home.HomeScreen
import com.vidconvert.presentation.screen.result.ResultScreen
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed class Screen(val route: String) {
    object Home    : Screen("home")
    object Convert : Screen("convert/{videoUri}") {
        fun createRoute(encodedUri: String) = "convert/$encodedUri"
    }
    object Result  : Screen("result/{outputPath}/{outputSize}") {
        fun createRoute(encodedPath: String, sizeBytes: Long) =
            "result/$encodedPath/$sizeBytes"
    }
}

@Composable
fun NavGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {

        composable(Screen.Home.route) {
            HomeScreen(
                onVideoSelected = { uri ->
                    val encoded = URLEncoder.encode(
                        uri.toString(), StandardCharsets.UTF_8.toString()
                    )
                    navController.navigate(Screen.Convert.createRoute(encoded))
                }
            )
        }

        composable(
            route = Screen.Convert.route,
            arguments = listOf(navArgument("videoUri") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedUri = backStackEntry.arguments?.getString("videoUri") ?: ""
            val uriString  = URLDecoder.decode(encodedUri, StandardCharsets.UTF_8.toString())
            ConvertScreen(
                uriString     = uriString,
                onConvertDone = { outputPath, sizeBytes ->
                    val encodedPath = URLEncoder.encode(
                        outputPath, StandardCharsets.UTF_8.toString()
                    )
                    navController.navigate(
                        Screen.Result.createRoute(encodedPath, sizeBytes)
                    ) {
                        // Pop convert screen so back goes to home
                        popUpTo(Screen.Home.route)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Result.route,
            arguments = listOf(
                navArgument("outputPath") { type = NavType.StringType },
                navArgument("outputSize") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val encodedPath = backStackEntry.arguments?.getString("outputPath") ?: ""
            val outputPath  = URLDecoder.decode(encodedPath, StandardCharsets.UTF_8.toString())
            val outputSize  = backStackEntry.arguments?.getLong("outputSize") ?: 0L
            ResultScreen(
                outputPath    = outputPath,
                outputSize    = outputSize,
                onConvertAnother = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Home.route) { inclusive = true }
                    }
                }
            )
        }
    }
}
