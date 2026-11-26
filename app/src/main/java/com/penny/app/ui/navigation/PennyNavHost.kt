package com.penny.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.penny.app.ui.accounts.AccountsScreen
import com.penny.app.ui.analytics.AnalyticsScreen
import com.penny.app.ui.budget.BudgetScreen
import com.penny.app.ui.dashboard.DashboardScreen
import com.penny.app.ui.entry.TransactionEntryScreen
import com.penny.app.ui.review.DetectionReviewScreen
import com.penny.app.ui.settings.SettingsScreen

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun PennyAppRoot() {
    val navController = rememberNavController()
    val tabs = listOf(
        BottomTab("dashboard", "Home", Icons.Default.Home),
        BottomTab("analytics", "Analytics", Icons.Default.Analytics),
        BottomTab("budget", "Budget", Icons.Default.Savings),
        BottomTab("accounts", "Accounts", Icons.Default.AccountBalanceWallet),
        BottomTab("settings", "Settings", Icons.Default.Settings)
    )
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo("dashboard") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(padding)
        ) {
            composable("dashboard") {
                DashboardScreen(
                    onOpenFullEntry = { navController.navigate("entry") },
                    onOpenReviewQueue = { navController.navigate("review") },
                    onOpenBudget = { navController.navigate("budget") }
                )
            }
            composable("entry") { TransactionEntryScreen(onBack = { navController.popBackStack() }) }
            composable("review") { DetectionReviewScreen() }
            composable("analytics") { AnalyticsScreen() }
            composable("budget") { BudgetScreen() }
            composable("accounts") { AccountsScreen() }
            composable("settings") { SettingsScreen() }
        }
    }
}
