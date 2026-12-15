package com.casebook.ui.nav

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.casebook.domain.BannerKind
import com.casebook.domain.Routes
import com.casebook.ui.screens.BannerDetailScreen
import com.casebook.ui.screens.BannersScreen
import com.casebook.ui.screens.CodesScreen
import com.casebook.ui.screens.DailiesScreen
import com.casebook.ui.screens.EventsScreen
import com.casebook.ui.screens.HomeScreen
import com.casebook.ui.screens.MoreScreen
import com.casebook.ui.screens.PullsScreen
import com.casebook.ui.screens.PullsTab
import com.casebook.ui.screens.SettingsScreen
import com.casebook.ui.theme.Palace
import kotlinx.coroutines.flow.first

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Casebook", Icons.Outlined.Home),
    Tab(Routes.BANNERS, "Banners", Icons.Outlined.AutoAwesome),
    Tab(Routes.PULLS, "Pulls", Icons.Outlined.Insights),
    Tab(Routes.EVENTS, "Events", Icons.Outlined.Event),
    Tab(Routes.MORE, "More", Icons.Outlined.MoreHoriz),
)

@Composable
fun CasebookRoot(deepLink: String?, onDeepLinkHandled: () -> Unit) {
    val nav = rememberNavController()
    NotificationPermissionOnce()

    LaunchedEffect(deepLink) {
        if (deepLink != null) {
            snapshotFlow { nav.currentBackStackEntry }.first { it != null }
            runCatching { nav.navigate(deepLink) { launchSingleTop = true } }
            onDeepLinkHandled()
        }
    }

    Scaffold(containerColor = Palace.Ink, bottomBar = { BottomBar(nav) }) { padding ->
        NavHost(
            nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding),
            enterTransition = { fadeIn() }, exitTransition = { fadeOut() },
        ) {
            val go: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
            val back: () -> Unit = { nav.popBackStack() }
            composable(Routes.HOME) { HomeScreen(go) }
            composable(Routes.BANNERS) { BannersScreen(go) }
            composable(Routes.BANNER) { e -> BannerDetailScreen(e.arguments?.getString("id").orEmpty(), go, back) }
            composable(Routes.PULLS) { PullsScreen(PullsTab.PITY, null) }
            composable(Routes.CALC) { PullsScreen(PullsTab.ODDS, null) }
            composable("pulls/record/{kind}") { e ->
                PullsScreen(PullsTab.PITY, runCatching { BannerKind.valueOf(e.arguments?.getString("kind").orEmpty()) }.getOrNull())
            }
            composable("pulls/odds/{kind}") { e ->
                PullsScreen(PullsTab.ODDS, null, runCatching { BannerKind.valueOf(e.arguments?.getString("kind").orEmpty()) }.getOrNull())
            }
            composable(Routes.EVENTS) { EventsScreen() }
            composable(Routes.MORE) { MoreScreen(go) }
            composable(Routes.DAILIES) { DailiesScreen(back) }
            composable(Routes.CODES) { CodesScreen(back) }
            composable(Routes.SETTINGS) { SettingsScreen(back) }
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Palace.Gold, Color.Transparent))))
        NavigationBar(containerColor = Palace.Ink, tonalElevation = 0.dp) {
            tabs.forEach { tab ->
                val selected = when (tab.route) {
                    Routes.HOME -> route == Routes.HOME
                    Routes.BANNERS -> route.startsWith("banner")
                    Routes.PULLS -> route.startsWith("pulls")
                    Routes.EVENTS -> route == Routes.EVENTS
                    else -> route.startsWith("more")
                }
                NavigationBarItem(
                    selected = selected,
                    onClick = {
                        nav.navigate(tab.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = {
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Box(Modifier.width(18.dp).height(2.dp).background(if (selected) Palace.Gold else Color.Transparent))
                            Box(Modifier.height(4.dp))
                            Icon(tab.icon, contentDescription = null)
                        }
                    },
                    label = { Text(tab.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Palace.GoldHi, selectedTextColor = Palace.Gold,
                        unselectedIconColor = Palace.Mist, unselectedTextColor = Palace.Fog,
                        indicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

@Composable
private fun NotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("casebook_once", 0)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("asked_notifications", false)) {
            prefs.edit().putBoolean("asked_notifications", true).apply()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
