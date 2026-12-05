package com.hardysaint.webclaw.ui.app

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.ThemeMode
import com.hardysaint.webclaw.ui.screens.collections.CollectionsScreen
import com.hardysaint.webclaw.ui.screens.discover.DiscoverScreen
import com.hardysaint.webclaw.ui.screens.explore.ExploreScreen
import com.hardysaint.webclaw.ui.screens.library.LibraryScreen
import com.hardysaint.webclaw.ui.screens.search.SearchScreen
import com.hardysaint.webclaw.ui.screens.settings.SettingsScreen
import com.hardysaint.webclaw.ui.screens.settings.SettingsViewModel
import com.hardysaint.webclaw.ui.screens.viewer.MediaViewerScreen
import com.hardysaint.webclaw.ui.theme.WebClawTheme

private data class MainDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val mainDestinations = listOf(
    MainDestination("discover", "Discover", Icons.Outlined.Explore),
    MainDestination("search", "Search", Icons.Outlined.Search),
    MainDestination("explore", "Explore", Icons.Outlined.TravelExplore),
    MainDestination("collections", "Collections", Icons.Outlined.CollectionsBookmark),
    MainDestination("library", "Library", Icons.Outlined.VideoLibrary),
    MainDestination("settings", "Settings", Icons.Outlined.Settings),
)

@Composable
fun WebClawApp() {
    val navController = rememberNavController()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val mediaActionsViewModel: MediaActionsViewModel = hiltViewModel()
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    val savedIds by mediaActionsViewModel.savedIds.collectAsStateWithLifecycle()
    val favoriteIds by mediaActionsViewModel.favoriteIds.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()
    val showBottomBar = !currentRoute.startsWith("viewer")

    WebClawTheme(mode = settings.themeMode) {
        val useDarkSystemBars = when (settings.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null && !view.isInEditMode) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDarkSystemBars
                    isAppearanceLightNavigationBars = !useDarkSystemBars
                }
            }
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        mainDestinations.forEach { destination ->
                            val selected = when (destination.route) {
                                "search" -> currentRoute.startsWith("search")
                                else -> currentRoute == destination.route
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(destination.icon, contentDescription = destination.label) },
                                label = { Text(destination.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                alwaysShowLabel = false,
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = "discover",
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            ) {
                composable("discover") {
                    DiscoverScreen(
                        savedIds = savedIds,
                        gridColumns = settings.gridColumns,
                        onOpenMedia = { openMedia(navController, mediaActionsViewModel, it) },
                        onToggleSaved = mediaActionsViewModel::toggleSaved,
                        onOpenSearch = { navController.navigate("search") },
                    )
                }
                composable(
                    route = "search?query={query}",
                    arguments = listOf(
                        navArgument("query") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) {
                    SearchScreen(
                        savedIds = savedIds,
                        gridColumns = settings.gridColumns,
                        onOpenMedia = { openMedia(navController, mediaActionsViewModel, it) },
                        onToggleSaved = mediaActionsViewModel::toggleSaved,
                    )
                }
                composable("explore") {
                    ExploreScreen(
                        onSearchTopic = { query -> navController.navigate(searchRoute(query)) },
                    )
                }
                composable("collections") {
                    CollectionsScreen(
                        savedIds = savedIds,
                        gridColumns = settings.gridColumns,
                        onOpenMedia = { openMedia(navController, mediaActionsViewModel, it) },
                        onToggleSaved = mediaActionsViewModel::toggleSaved,
                    )
                }
                composable("library") {
                    LibraryScreen(
                        savedIds = savedIds,
                        gridColumns = settings.gridColumns,
                        onOpenMedia = { openMedia(navController, mediaActionsViewModel, it) },
                        onToggleSaved = mediaActionsViewModel::toggleSaved,
                    )
                }
                composable("settings") {
                    SettingsScreen(viewModel = settingsViewModel)
                }
                composable(
                    route = "viewer/{mediaId}",
                    arguments = listOf(navArgument("mediaId") { type = NavType.StringType }),
                ) { entry ->
                    val mediaId = entry.arguments?.getString("mediaId").orEmpty()
                    MediaViewerScreen(
                        isSaved = mediaId in savedIds,
                        isFavorite = mediaId in favoriteIds,
                        onBack = { navController.popBackStack() },
                        onToggleSaved = mediaActionsViewModel::toggleSaved,
                        onSetFavorite = mediaActionsViewModel::setFavorite,
                        onOpenCollections = {
                            navController.popBackStack()
                            navController.navigate("collections")
                        },
                    )
                }
            }
        }
    }
}

private fun openMedia(
    navController: androidx.navigation.NavHostController,
    actions: MediaActionsViewModel,
    item: MediaItem,
) {
    actions.open(item)
    navController.navigate("viewer/${Uri.encode(item.id)}")
}

private fun searchRoute(query: String): String = "search?query=${Uri.encode(query)}"
