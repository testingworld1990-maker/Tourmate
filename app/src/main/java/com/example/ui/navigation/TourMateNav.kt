package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.platform.VoiceAssistantManager
import com.example.ui.screens.AlertsCenterScreen
import com.example.ui.screens.BudgetCompareScreen
import com.example.ui.screens.CameraTranslatorScreen
import com.example.ui.screens.FoodExplorerScreen
import com.example.ui.screens.FreeTimeScreen
import com.example.ui.screens.GroupTripScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ItineraryScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlaceDetailScreen
import com.example.ui.screens.SafetySosScreen
import com.example.ui.screens.SavedTripsAndJournalScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TripPlannerFormScreen
import com.example.ui.screens.VoiceChatScreen
import com.example.ui.viewmodel.GroupAndCommunityViewModel
import com.example.ui.viewmodel.TourMateMainViewModel
import com.example.core.safeCurrentUser
import com.example.core.safeFirebaseAuth
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.Serializable

@Serializable object LanguageSelectRoute
@Serializable object OnboardingRoute
@Serializable object HomeRoute
@Serializable data class VoiceChatRoute(val initialPrompt: String? = null)
@Serializable object PlannerFormRoute
@Serializable object ItineraryRoute
@Serializable object FreeTimeRoute
@Serializable object BudgetCompareRoute
@Serializable data class PlaceDetailRoute(val cityId: String, val stopId: String)
@Serializable object FoodExplorerRoute
@Serializable object CameraTranslatorRoute
@Serializable object SafetySosRoute
@Serializable object AlertsCenterRoute
@Serializable object GroupTripRoute
@Serializable object SavedJournalRoute
@Serializable object SettingsRoute

private data class TopLevelTab(
    val label: String,
    val icon: ImageVector,
    val route: Any,
    val testTag: String
)

private fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val auth = safeFirebaseAuth()
    if (auth == null) {
        trySend(null)
        close()
        return@callbackFlow
    }
    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
}

@Composable
fun TourMateAppRoot(
    widthSizeClass: WindowWidthSizeClass,
    mainViewModel: TourMateMainViewModel,
    voiceManager: VoiceAssistantManager
) {
    val authFlow = remember { authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = safeCurrentUser())
    val communityVm: GroupAndCommunityViewModel = hiltViewModel()
    val prefs by mainViewModel.localPrefs.collectAsStateWithLifecycle()

    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid.orEmpty()
        mainViewModel.bindAuthenticatedUser(uid)
        communityVm.bindUser(uid)
    }

    TourMateShell(
        widthSizeClass = widthSizeClass,
        mainViewModel = mainViewModel,
        communityVm = communityVm,
        voiceManager = voiceManager,
        isSignedIn = currentUser != null,
        defaultDisplayName = currentUser?.displayName ?: prefs.displayName
    )
}

@Composable
private fun TourMateShell(
    widthSizeClass: WindowWidthSizeClass,
    mainViewModel: TourMateMainViewModel,
    communityVm: GroupAndCommunityViewModel,
    voiceManager: VoiceAssistantManager,
    isSignedIn: Boolean,
    defaultDisplayName: String
) {
    val persistedPrefs by mainViewModel.persistedPrefs.collectAsStateWithLifecycle()
    val banner by mainViewModel.feedbackBanner.collectAsStateWithLifecycle()
    val groupBanner by communityVm.statusBanner.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        if (!banner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(banner!!)
            mainViewModel.clearBanner()
        }
    }
    LaunchedEffect(groupBanner) {
        if (!groupBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(groupBanner!!)
            communityVm.clearBanner()
        }
    }

    val prefs = persistedPrefs
    if (prefs == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }

    val startDestination: Any = when {
        !prefs.languageChosen -> LanguageSelectRoute
        !prefs.onboardingSeen -> OnboardingRoute
        else -> HomeRoute
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    val topLevelTabs = remember {
        listOf(
            TopLevelTab("Home", Icons.Rounded.Home, HomeRoute, "nav_tab_home"),
            TopLevelTab("Plan", Icons.Rounded.Map, ItineraryRoute, "nav_tab_plan"),
            TopLevelTab("Safety", Icons.Rounded.Shield, SafetySosRoute, "nav_tab_safety"),
            TopLevelTab("Settings", Icons.Rounded.Settings, SettingsRoute, "nav_tab_settings")
        )
    }

    val showChrome = currentDest?.let { dest ->
        !dest.hasRoute<LanguageSelectRoute>() && !dest.hasRoute<OnboardingRoute>()
    } ?: false

    val useRail = showChrome && widthSizeClass != WindowWidthSizeClass.Compact

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showChrome && !useRail) {
                NavigationBar {
                    topLevelTabs.forEach { tab ->
                        val selected = when (tab.route) {
                            HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                            ItineraryRoute -> currentDest?.hasRoute<ItineraryRoute>() == true
                            SafetySosRoute -> currentDest?.hasRoute<SafetySosRoute>() == true
                            SettingsRoute -> currentDest?.hasRoute<SettingsRoute>() == true
                            else -> false
                        }
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    launchSingleTop = true
                                    popUpTo(HomeRoute) { saveState = true }
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag)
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
            if (useRail) {
                NavigationRail {
                    topLevelTabs.forEach { tab ->
                        val selected = when (tab.route) {
                            HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                            ItineraryRoute -> currentDest?.hasRoute<ItineraryRoute>() == true
                            SafetySosRoute -> currentDest?.hasRoute<SafetySosRoute>() == true
                            SettingsRoute -> currentDest?.hasRoute<SettingsRoute>() == true
                            else -> false
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    launchSingleTop = true
                                    popUpTo(HomeRoute) { saveState = true }
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 860.dp)
                ) {
                    composable<LanguageSelectRoute> {
                        LanguageSelectionScreen(
                            selectedLanguage = prefs.language,
                            onSelectLanguage = { mainViewModel.selectLanguage(it) },
                            onContinue = {
                                navController.navigate(if (prefs.onboardingSeen) HomeRoute else OnboardingRoute) {
                                    popUpTo<LanguageSelectRoute> { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<OnboardingRoute> {
                        OnboardingScreen(
                            initialName = defaultDisplayName,
                            onComplete = { name, hometown, role, tier, interests, eName, ePhone, consent, wc, large ->
                                mainViewModel.completeOnboarding(
                                    displayName = name,
                                    hometown = hometown,
                                    educationOrRole = role,
                                    budgetTier = tier,
                                    interests = interests,
                                    emergencyName = eName,
                                    emergencyPhone = ePhone,
                                    consent = consent,
                                    wheelchairOnly = wc,
                                    largeText = large
                                )
                                navController.navigate(HomeRoute) {
                                    popUpTo<OnboardingRoute> { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<HomeRoute> {
                        HomeScreen(
                            viewModel = mainViewModel,
                            onOpenVoiceChat = { prompt -> navController.navigate(VoiceChatRoute(prompt)) },
                            onOpenFreeTime = { navController.navigate(FreeTimeRoute) },
                            onOpenPlannerForm = { navController.navigate(PlannerFormRoute) },
                            onOpenItinerary = { navController.navigate(ItineraryRoute) },
                            onOpenBudgetCompare = { navController.navigate(BudgetCompareRoute) },
                            onOpenFoodExplorer = { navController.navigate(FoodExplorerRoute) },
                            onOpenCameraTranslator = { navController.navigate(CameraTranslatorRoute) },
                            onOpenSafetySos = { navController.navigate(SafetySosRoute) },
                            onOpenAlerts = { navController.navigate(AlertsCenterRoute) },
                            onOpenGroupTrip = { navController.navigate(GroupTripRoute) },
                            onOpenSavedJournal = { navController.navigate(SavedJournalRoute) }
                        )
                    }

                    composable<VoiceChatRoute> { backEntry ->
                        val args = backEntry.toRoute<VoiceChatRoute>()
                        VoiceChatScreen(
                            viewModel = mainViewModel,
                            initialPrompt = args.initialPrompt,
                            onBack = { navController.popBackStack() },
                            onViewItinerary = { navController.navigate(ItineraryRoute) }
                        )
                    }

                    composable<PlannerFormRoute> {
                        TripPlannerFormScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onItineraryGenerated = {
                                navController.navigate(ItineraryRoute) {
                                    popUpTo<PlannerFormRoute> { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<ItineraryRoute> {
                        ItineraryScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenPlaceDetail = { cId, sId -> navController.navigate(PlaceDetailRoute(cId, sId)) },
                            onOpenBudgetCompare = { navController.navigate(BudgetCompareRoute) }
                        )
                    }

                    composable<FreeTimeRoute> {
                        FreeTimeScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenItinerary = { navController.navigate(ItineraryRoute) }
                        )
                    }

                    composable<BudgetCompareRoute> {
                        BudgetCompareScreen(
                            viewModel = mainViewModel,
                            communityVm = communityVm,
                            isSignedIn = isSignedIn,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<PlaceDetailRoute> { backEntry ->
                        val args = backEntry.toRoute<PlaceDetailRoute>()
                        PlaceDetailScreen(
                            cityId = args.cityId,
                            stopId = args.stopId,
                            viewModel = mainViewModel,
                            communityVm = communityVm,
                            isSignedIn = isSignedIn,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<FoodExplorerRoute> {
                        FoodExplorerScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<CameraTranslatorRoute> {
                        CameraTranslatorScreen(
                            viewModel = mainViewModel,
                            voiceManager = voiceManager,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SafetySosRoute> {
                        SafetySosScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AlertsCenterRoute> {
                        AlertsCenterScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onApplyAlternateToItinerary = { navController.navigate(ItineraryRoute) }
                        )
                    }

                    composable<GroupTripRoute> {
                        GroupTripScreen(
                            mainViewModel = mainViewModel,
                            communityVm = communityVm,
                            isSignedIn = isSignedIn,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SavedJournalRoute> {
                        SavedTripsAndJournalScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            viewModel = mainViewModel,
                            isSignedIn = isSignedIn,
                            onBack = { navController.popBackStack() },
                            onDataDeleted = {
                                navController.navigate(LanguageSelectRoute) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
