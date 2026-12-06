package com.hardysaint.webclaw.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hardysaint.webclaw.domain.model.MediaOrientation
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.SortOption
import com.hardysaint.webclaw.ui.components.TopLevelDestination
import com.hardysaint.webclaw.ui.components.WebClawBottomBar
import com.hardysaint.webclaw.ui.components.WebClawNavigationRail
import com.hardysaint.webclaw.ui.screens.collections.CollectionDetailScreen
import com.hardysaint.webclaw.ui.screens.collections.CollectionsScreen
import com.hardysaint.webclaw.ui.screens.details.MediaDetailsScreen
import com.hardysaint.webclaw.ui.screens.discover.DiscoverScreen
import com.hardysaint.webclaw.ui.screens.downloads.DownloadsScreen
import com.hardysaint.webclaw.ui.screens.explore.ExploreScreen
import com.hardysaint.webclaw.ui.screens.library.HistoryScreen
import com.hardysaint.webclaw.ui.screens.library.LibraryScreen
import com.hardysaint.webclaw.ui.screens.search.SearchScreen
import com.hardysaint.webclaw.ui.screens.search.VisualSearchScreen
import com.hardysaint.webclaw.ui.screens.settings.ProvidersScreen
import com.hardysaint.webclaw.ui.screens.settings.SettingsScreen
import com.hardysaint.webclaw.ui.screens.viewer.MediaViewerScreen
import com.hardysaint.webclaw.core.util.RouteIdCodec
import com.hardysaint.webclaw.ui.theme.LocalReduceMotion

object WebClawRoutes {
    const val DISCOVER = "discover"
    const val SEARCH = "search"
    const val EXPLORE = "explore"
    const val COLLECTIONS = "collections"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"

    const val VIEWER = "viewer/{mediaId}"
    const val DETAILS = "details/{mediaId}"
    const val COLLECTION_DETAIL = "collection/{collectionId}"
    const val DOWNLOADS = "downloads"
    const val PROVIDERS = "providers"
    const val VISUAL_SEARCH = "visual_search"
    const val HISTORY = "history"

    fun viewer(mediaId: String): String = "viewer/${RouteIdCodec.encode(mediaId)}"
    fun details(mediaId: String): String = "details/${RouteIdCodec.encode(mediaId)}"
    fun collectionDetail(collectionId: Long): String = "collection/$collectionId"
}

private data class PendingSearchRequest(
    val query: String,
    val mediaType: MediaType? = null,
    val orientation: MediaOrientation = MediaOrientation.ANY,
    val providers: Set<ProviderId> = emptySet(),
    val sortOption: SortOption = SortOption.RELEVANCE
)

@Composable
fun WebClawAppScaffold() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val topLevelRoutes = remember { TopLevelDestination.entries.map { it.route }.toSet() }
    val showTopLevelNav = currentRoute in topLevelRoutes
    val containerWidthDp = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.width.toDp()
    }
    val useNavigationRail = containerWidthDp >= 600.dp

    var pendingSearch by remember { mutableStateOf<PendingSearchRequest?>(null) }
    var pendingLibraryTab by remember { mutableIntStateOf(0) }
    var discoverReselectToken by remember { mutableIntStateOf(0) }
    val reduceMotion = LocalReduceMotion.current

    fun navigateTopLevel(dest: TopLevelDestination) {
        if (currentRoute == dest.route) {
            if (dest == TopLevelDestination.DISCOVER) {
                discoverReselectToken += 1
            }
            return
        }
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchSearch(request: PendingSearchRequest) {
        pendingSearch = request
        navigateTopLevel(TopLevelDestination.SEARCH)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showTopLevelNav && !useNavigationRail) {
                WebClawBottomBar(
                    currentRoute = currentRoute,
                    onSelect = ::navigateTopLevel
                )
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showTopLevelNav && useNavigationRail) {
                WebClawNavigationRail(
                    currentRoute = currentRoute,
                    onSelect = ::navigateTopLevel
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = WebClawRoutes.DISCOVER,
                    enterTransition = {
                        if (reduceMotion) EnterTransition.None else fadeIn(animationSpec = tween(180))
                    },
                    exitTransition = {
                        if (reduceMotion) ExitTransition.None else fadeOut(animationSpec = tween(150))
                    },
                    popEnterTransition = {
                        if (reduceMotion) EnterTransition.None else fadeIn(animationSpec = tween(160))
                    },
                    popExitTransition = {
                        if (reduceMotion) ExitTransition.None else fadeOut(animationSpec = tween(140))
                    }
                ) {
                    composable(WebClawRoutes.DISCOVER) {
                        DiscoverScreen(
                            reselectToken = discoverReselectToken,
                            onOpenViewer = { navController.navigate(WebClawRoutes.viewer(it.id)) },
                            onOpenDetails = { navController.navigate(WebClawRoutes.details(it.id)) },
                            onOpenSearch = { navigateTopLevel(TopLevelDestination.SEARCH) },
                            onOpenDownloads = { navController.navigate(WebClawRoutes.DOWNLOADS) },
                            onOpenProviders = { navController.navigate(WebClawRoutes.PROVIDERS) }
                        )
                    }

                    composable(WebClawRoutes.SEARCH) {
                        val pending = pendingSearch
                        SearchScreen(
                            initialQuery = pending?.query,
                            initialMediaType = pending?.mediaType,
                            initialOrientation = pending?.orientation ?: MediaOrientation.ANY,
                            initialProviders = pending?.providers ?: emptySet(),
                            initialSort = pending?.sortOption ?: SortOption.RELEVANCE,
                            onConsumeInitialQuery = { pendingSearch = null },
                            onOpenViewer = { navController.navigate(WebClawRoutes.viewer(it.id)) },
                            onOpenDetails = { navController.navigate(WebClawRoutes.details(it.id)) },
                            onOpenVisualSearch = { navController.navigate(WebClawRoutes.VISUAL_SEARCH) },
                            onOpenProviders = { navController.navigate(WebClawRoutes.PROVIDERS) }
                        )
                    }

                    composable(WebClawRoutes.EXPLORE) {
                        ExploreScreen(
                            onOpenCategory = { category, query ->
                                launchSearch(
                                    PendingSearchRequest(
                                        query = query,
                                        mediaType = category.mediaType,
                                        providers = category.preferredProviders,
                                        sortOption = category.sortOption
                                    )
                                )
                            },
                            onOpenViewer = { navController.navigate(WebClawRoutes.viewer(it.id)) },
                            onOpenProviders = { navController.navigate(WebClawRoutes.PROVIDERS) }
                        )
                    }

                    composable(WebClawRoutes.COLLECTIONS) {
                        CollectionsScreen(
                            onOpenCollection = { id -> navController.navigate(WebClawRoutes.collectionDetail(id)) },
                            onOpenFavoritesTab = {
                                pendingLibraryTab = 2
                                navigateTopLevel(TopLevelDestination.LIBRARY)
                            }
                        )
                    }

                    composable(WebClawRoutes.LIBRARY) {
                        LibraryScreen(
                            initialTab = pendingLibraryTab,
                            onConsumeInitialTab = { pendingLibraryTab = 0 },
                            onOpenViewer = { navController.navigate(WebClawRoutes.viewer(it.id)) },
                            onOpenDetails = { navController.navigate(WebClawRoutes.details(it.id)) },
                            onOpenDownloadsManager = { navController.navigate(WebClawRoutes.DOWNLOADS) },
                            onOpenCollection = { id -> navController.navigate(WebClawRoutes.collectionDetail(id)) },
                            onOpenHistory = { navController.navigate(WebClawRoutes.HISTORY) }
                        )
                    }

                    composable(WebClawRoutes.SETTINGS) {
                        SettingsScreen(
                            onOpenProviders = { navController.navigate(WebClawRoutes.PROVIDERS) },
                            onOpenDownloads = { navController.navigate(WebClawRoutes.DOWNLOADS) },
                            onOpenHistory = { navController.navigate(WebClawRoutes.HISTORY) }
                        )
                    }

                    composable(
                        route = WebClawRoutes.VIEWER,
                        arguments = listOf(navArgument("mediaId") { type = NavType.StringType })
                    ) {
                        MediaViewerScreen(
                            onBack = { navController.popBackStack() },
                            onOpenDetails = { navController.navigate(WebClawRoutes.details(it.id)) }
                        )
                    }

                    composable(
                        route = WebClawRoutes.DETAILS,
                        arguments = listOf(navArgument("mediaId") { type = NavType.StringType })
                    ) {
                        MediaDetailsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenViewer = { navController.navigate(WebClawRoutes.viewer(it.id)) },
                            onSearchTag = { tag ->
                                launchSearch(PendingSearchRequest(query = tag))
                            },
                            onOpenDownloads = { navController.navigate(WebClawRoutes.DOWNLOADS) }
                        )
                    }

                    composable(
                        route = WebClawRoutes.COLLECTION_DETAIL,
                        arguments = listOf(navArgument("collectionId") { type = NavType.LongType })
                    ) {
                        CollectionDetailScreen(
                            onBack = { navController.popBackStack() },
                            onOpenViewer = { navController.navigate(WebClawRoutes.viewer(it.id)) },
                            onOpenDetails = { navController.navigate(WebClawRoutes.details(it.id)) }
                        )
                    }

                    composable(WebClawRoutes.DOWNLOADS) {
                        DownloadsScreen(onBack = { navController.popBackStack() })
                    }

                    composable(WebClawRoutes.PROVIDERS) {
                        ProvidersScreen(onBack = { navController.popBackStack() })
                    }

                    composable(WebClawRoutes.VISUAL_SEARCH) {
                        VisualSearchScreen(
                            onBack = { navController.popBackStack() },
                            onSearchWithParameters = { query, orientation ->
                                navController.popBackStack()
                                launchSearch(
                                    PendingSearchRequest(
                                        query = query,
                                        orientation = orientation
                                    )
                                )
                            }
                        )
                    }

                    composable(WebClawRoutes.HISTORY) {
                        HistoryScreen(
                            onBack = { navController.popBackStack() },
                            onOpenViewer = { navController.navigate(WebClawRoutes.viewer(it.id)) },
                            onRunSearch = { query ->
                                navController.popBackStack()
                                launchSearch(PendingSearchRequest(query = query))
                            }
                        )
                    }
                }
            }
        }
    }
}
