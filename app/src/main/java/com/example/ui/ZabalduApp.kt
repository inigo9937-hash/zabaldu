package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.CampaignDetailScreen
import com.example.ui.screens.CreateCampaignScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MyImpactScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.viewmodel.UiFeedback
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.ZabalduViewModel
import kotlinx.coroutines.launch

const val ROUTE_EXPLORE = "explore"
const val ROUTE_CREATE = "create"
const val ROUTE_IMPACT = "impact"
const val ROUTE_DETAIL = "campaign/{campaignId}"
const val ROUTE_EDIT = "campaign/{campaignId}/edit"
const val ROUTE_QR_SCANNER = "qr_scanner"

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = ROUTE_EXPLORE,
        labelRes = R.string.nav_explore,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_explore"
    ),
    TopLevelDestination(
        route = ROUTE_CREATE,
        labelRes = R.string.nav_create,
        selectedIcon = Icons.Filled.AddCircle,
        unselectedIcon = Icons.Outlined.AddCircleOutline,
        testTag = "nav_create"
    ),
    TopLevelDestination(
        route = ROUTE_IMPACT,
        labelRes = R.string.nav_impact,
        selectedIcon = Icons.Filled.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
        testTag = "nav_impact"
    )
)

@Composable
fun ZabalduApp(
    viewModel: ZabalduViewModel,
    initialCampaignId: String? = null,
    onConsumeInitialCampaignId: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in setOf(ROUTE_EXPLORE, ROUTE_CREATE, ROUTE_IMPACT)

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { event ->
            when (event) {
                is UiFeedback.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    LaunchedEffect(initialCampaignId) {
        if (!initialCampaignId.isNullOrBlank()) {
            viewModel.selectCampaign(initialCampaignId)
            navController.navigate("campaign/$initialCampaignId") {
                launchSingleTop = true
            }
            onConsumeInitialCampaignId()
        }
    }

    val filteredCampaignsState by viewModel.filteredPublicCampaigns.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val myCampaignsState by viewModel.myCampaigns.collectAsStateWithLifecycle()
    val myContributionsState by viewModel.myContributions.collectAsStateWithLifecycle()
    val selectedCampaignState by viewModel.selectedCampaign.collectAsStateWithLifecycle()
    val selectedDonationsState by viewModel.selectedCampaignDonations.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = if (showTopLevelNav) {
                WindowInsets.safeDrawing
            } else {
                WindowInsets(0, 0, 0, 0)
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_EXPLORE
                    ) {
                        composable(ROUTE_EXPLORE) {
                            ExploreScreen(
                                campaignsState = filteredCampaignsState,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                onSearchQueryChange = viewModel::onSearchQueryChanged,
                                onCategorySelected = viewModel::onCategorySelected,
                                onCampaignClick = { id ->
                                    viewModel.selectCampaign(id)
                                    navController.navigate("campaign/$id")
                                },
                                onCreateCampaignClick = { navigateTopLevel(ROUTE_CREATE) },
                                onScanQrClick = { navController.navigate(ROUTE_QR_SCANNER) }
                            )
                        }

                        composable(ROUTE_QR_SCANNER) {
                            QrScannerScreen(
                                onBack = { navController.popBackStack() },
                                onCampaignDecoded = { campaignId ->
                                    viewModel.selectCampaign(campaignId)
                                    navController.navigate("campaign/$campaignId") {
                                        popUpTo(ROUTE_EXPLORE)
                                    }
                                }
                            )
                        }

                        composable(ROUTE_CREATE) {
                            CreateCampaignScreen(
                                existingCampaign = null,
                                isSubmitting = isSubmitting,
                                onBack = { navigateTopLevel(ROUTE_EXPLORE) },
                                onSubmitCreate = { title, summary, story, cat, loc, preset, goal ->
                                    viewModel.createCampaign(
                                        title = title,
                                        summary = summary,
                                        story = story,
                                        category = cat,
                                        location = loc,
                                        coverPreset = preset,
                                        goalEurosText = goal
                                    ) { newId ->
                                        viewModel.selectCampaign(newId)
                                        navController.navigate("campaign/$newId") {
                                            popUpTo(ROUTE_EXPLORE)
                                        }
                                    }
                                },
                                onSubmitEdit = { _, _, _, _, _, _, _, _ -> }
                            )
                        }

                        composable(ROUTE_IMPACT) {
                            MyImpactScreen(
                                userProfileState = userProfileState,
                                myCampaignsState = myCampaignsState,
                                myContributionsState = myContributionsState,
                                fallbackUserName = viewModel.currentUserName,
                                isSubmitting = isSubmitting,
                                onUpdateProfile = viewModel::updateProfile,
                                onCampaignClick = { id ->
                                    viewModel.selectCampaign(id)
                                    navController.navigate("campaign/$id")
                                }
                            )
                        }

                        composable(
                            route = ROUTE_DETAIL,
                            arguments = listOf(navArgument("campaignId") { type = NavType.StringType })
                        ) { entry ->
                            val campaignId = entry.arguments?.getString("campaignId").orEmpty()
                            LaunchedEffect(campaignId) {
                                viewModel.selectCampaign(campaignId)
                            }
                            CampaignDetailScreen(
                                campaignState = selectedCampaignState,
                                donationsState = selectedDonationsState,
                                currentUserId = viewModel.currentUserId,
                                isSubmitting = isSubmitting,
                                onBack = { navController.popBackStack() },
                                onEditCampaign = { id -> navController.navigate("campaign/$id/edit") },
                                onToggleVisibility = viewModel::toggleVisibility,
                                onCloseCampaign = viewModel::closeCampaign,
                                onDeleteCampaign = { campaign ->
                                    viewModel.deleteCampaign(campaign) {
                                        navController.popBackStack()
                                    }
                                },
                                onDonate = viewModel::donate,
                                onShowFeedback = { text ->
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(text)
                                    }
                                }
                            )
                        }

                        composable(
                            route = ROUTE_EDIT,
                            arguments = listOf(navArgument("campaignId") { type = NavType.StringType })
                        ) { entry ->
                            val campaignId = entry.arguments?.getString("campaignId").orEmpty()
                            LaunchedEffect(campaignId) {
                                viewModel.selectCampaign(campaignId)
                            }
                            val existing = (selectedCampaignState as? UiState.Success)?.data
                            CreateCampaignScreen(
                                existingCampaign = existing,
                                isSubmitting = isSubmitting,
                                onBack = { navController.popBackStack() },
                                onSubmitCreate = { _, _, _, _, _, _, _ -> },
                                onSubmitEdit = { id, title, summary, story, cat, loc, preset, goal ->
                                    viewModel.updateCampaign(
                                        campaignId = id,
                                        title = title,
                                        summary = summary,
                                        story = story,
                                        category = cat,
                                        location = loc,
                                        coverPreset = preset,
                                        goalEurosText = goal
                                    ) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
