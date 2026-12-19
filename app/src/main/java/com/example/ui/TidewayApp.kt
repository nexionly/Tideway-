package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.WidgetLaunchTarget
import com.example.ui.components.LocationPickerBottomSheet
import com.example.ui.components.PreferencesBottomSheet
import com.example.ui.components.ShareConditionsBottomSheet
import com.example.ui.screens.TidesScreen
import com.example.ui.screens.UvScreen
import com.example.ui.screens.WaterQualityScreen
import com.example.ui.screens.WeatherScreen
import com.example.ui.theme.TidewayThemeTokens
import com.example.ui.viewmodel.TidewayUiState
import com.example.ui.viewmodel.TidewayViewModel
import com.example.util.NavSection

const val ROUTE_TIDES = "tides"
const val ROUTE_WEATHER = "weather"
const val ROUTE_UV = "uv"
const val ROUTE_WATER = "water"

private data class MarineTab(
    val section: NavSection,
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val marineTabBySection: Map<NavSection, MarineTab> = listOf(
    MarineTab(
        section = NavSection.TIDES,
        route = ROUTE_TIDES,
        labelRes = R.string.nav_tides,
        selectedIcon = Icons.Rounded.Waves,
        unselectedIcon = Icons.Outlined.Waves,
        testTag = "nav_tab_tides",
    ),
    MarineTab(
        section = NavSection.WEATHER,
        route = ROUTE_WEATHER,
        labelRes = R.string.nav_weather,
        selectedIcon = Icons.Rounded.Cloud,
        unselectedIcon = Icons.Outlined.Cloud,
        testTag = "nav_tab_weather",
    ),
    MarineTab(
        section = NavSection.UV,
        route = ROUTE_UV,
        labelRes = R.string.nav_uv,
        selectedIcon = Icons.Rounded.WbSunny,
        unselectedIcon = Icons.Outlined.WbSunny,
        testTag = "nav_tab_uv",
    ),
    MarineTab(
        section = NavSection.WATER,
        route = ROUTE_WATER,
        labelRes = R.string.nav_beaches,
        selectedIcon = Icons.Rounded.BeachAccess,
        unselectedIcon = Icons.Outlined.BeachAccess,
        testTag = "nav_tab_water",
    ),
).associateBy { it.section }

@Composable
fun TidewayApp(
    viewModel: TidewayViewModel,
    widgetLaunchTarget: WidgetLaunchTarget? = null,
    onConsumeWidgetLaunch: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_WEATHER
    var showPreferencesSheet by remember { mutableStateOf(false) }
    var showLocationSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    // Respect the user's custom tab order while keeping Water Quality exclusive to Metro Vancouver
    val visibleTabs = remember(uiState.preferences.navOrder, uiState.isWaterQualityAvailable) {
        uiState.preferences.navOrder
            .filter { uiState.isWaterQualityAvailable || it != NavSection.WATER }
            .mapNotNull { marineTabBySection[it] }
    }

    // Automatically leave Water tab if user switches to a non-Vancouver location
    LaunchedEffect(uiState.isWaterQualityAvailable, currentRoute) {
        if (!uiState.isWaterQualityAvailable && currentRoute == ROUTE_WATER) {
            val fallbackRoute = visibleTabs.firstOrNull()?.route ?: ROUTE_WEATHER
            navController.navigate(fallbackRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(widgetLaunchTarget?.nonce) {
        val target = widgetLaunchTarget ?: return@LaunchedEffect
        if (target.location != null) {
            viewModel.selectLocation(target.location)
        }
        val canOpenWater = target.location?.isVancouverArea ?: uiState.isWaterQualityAvailable
        val resolvedRoute = when (target.route) {
            ROUTE_WEATHER -> ROUTE_WEATHER
            ROUTE_UV -> ROUTE_UV
            ROUTE_WATER -> if (canOpenWater) ROUTE_WATER else ROUTE_TIDES
            else -> ROUTE_TIDES
        }
        navigateToTab(resolvedRoute)
        onConsumeWidgetLaunch()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                CompactMarineTopBar(
                    uiState = uiState,
                    onOpenLocationPicker = { showLocationSheet = true },
                    onToggleFavoriteLocation = { viewModel.toggleFavoriteLocation() },
                    onOpenShare = { showShareSheet = true },
                    onRefresh = { viewModel.refreshAll() },
                    onOpenPreferences = { showPreferencesSheet = true },
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_WEATHER,
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                    ) {
                        composable(ROUTE_TIDES) {
                            TidesScreen(
                                uiState = uiState,
                                onOpenLocationPicker = { showLocationSheet = true },
                                onRefresh = {
                                    viewModel.refreshTides()
                                    viewModel.refreshUv()
                                },
                            )
                        }
                        composable(ROUTE_WEATHER) {
                            WeatherScreen(
                                uiState = uiState,
                                onRefresh = { viewModel.refreshUv() },
                            )
                        }
                        composable(ROUTE_UV) {
                            UvScreen(
                                uiState = uiState,
                                onSelectSkinType = viewModel::setSkinType,
                                onRefresh = { viewModel.refreshUv() },
                            )
                        }
                        composable(ROUTE_WATER) {
                            WaterQualityScreen(
                                uiState = uiState,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectBeach = viewModel::selectBeach,
                                onToggleFavorite = viewModel::toggleFavoriteBeach,
                                onRefresh = { viewModel.refreshWaterQuality() },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLocationSheet) {
        LocationPickerBottomSheet(
            activeLocation = uiState.activeLocation,
            favoriteLocations = uiState.favoriteLocations,
            searchQuery = uiState.locationSearchQuery,
            searchResults = uiState.locationSearchResults,
            isSearching = uiState.isSearchingLocations,
            searchError = uiState.locationSearchError,
            onSearchQueryChange = viewModel::updateLocationSearchQuery,
            onSelectLocation = viewModel::selectLocation,
            onToggleFavorite = viewModel::toggleFavoriteLocation,
            onUseDeviceCoordinates = viewModel::selectCoordinatesFromDevice,
            onDismiss = {
                viewModel.clearLocationSearch()
                showLocationSheet = false
            },
        )
    }

    if (showPreferencesSheet) {
        PreferencesBottomSheet(
            unitSystem = uiState.preferences.unitSystem,
            themePreference = uiState.preferences.themePreference,
            visibleNavSections = visibleTabs.map { it.section },
            isDefaultNavOrder = uiState.preferences.navOrder == NavSection.DEFAULT_ORDER,
            onSelectUnitSystem = viewModel::setUnitSystem,
            onSelectTheme = viewModel::setThemePreference,
            onMoveNavSection = viewModel::moveNavSection,
            onReorderNavSections = viewModel::reorderVisibleNavSections,
            onResetNavOrder = viewModel::resetNavOrder,
            onDismiss = { showPreferencesSheet = false },
        )
    }
    if (showShareSheet) {
        ShareConditionsBottomSheet(
            uiState = uiState,
            onDismiss = { showShareSheet = false },
        )
    }
}

@Composable
private fun CompactMarineTopBar(
    uiState: TidewayUiState,
    onOpenLocationPicker: () -> Unit,
    onToggleFavoriteLocation: () -> Unit,
    onOpenShare: () -> Unit,
    onRefresh: () -> Unit,
    onOpenPreferences: () -> Unit,
) {
    val tokens = TidewayThemeTokens.colors
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Tappable Location Selector Pill
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .testTag("top_location_button")
                    .clickable(role = Role.Button, onClick = onOpenLocationPicker),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = stringResource(R.string.action_change_location),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = uiState.activeLocation.shortLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleFavoriteLocation,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_favorite_location_button"),
                ) {
                    Icon(
                        imageVector = if (uiState.isActiveLocationFavorite) {
                            Icons.Rounded.Star
                        } else {
                            Icons.Rounded.StarOutline
                        },
                        contentDescription = stringResource(R.string.cd_toggle_favorite_location),
                        tint = if (uiState.isActiveLocationFavorite) {
                            tokens.uvModerate
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(
                    onClick = onOpenShare,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.action_share),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_refresh_button"),
                ) {
                    if (uiState.isAnyRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onOpenPreferences,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_preferences_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.action_preferences),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
