package com.maisagip.app

import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.maisagip.app.ui.components.BrandLogo
import com.maisagip.app.ui.components.BrandNavBar
import com.maisagip.app.ui.components.glassBackdropSource
import com.maisagip.app.ui.components.rememberGlassBackdrop
import com.maisagip.app.ui.theme.MaisMotion
import com.maisagip.app.ui.theme.maisTween
import com.maisagip.app.ui.components.BrandTopBar
import com.maisagip.app.ui.components.BrandWordmark
import com.maisagip.app.ui.theme.BrandColors
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.maisagip.app.ui.components.KernelLoader
import com.maisagip.app.ui.components.RoundIconButton
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.theme.MaisTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.maisagip.app.inference.EarFinding
import com.maisagip.app.inference.ScanChoice
import com.maisagip.app.ui.BatchResultScreen
import com.maisagip.app.ui.CameraCaptureScreen
import com.maisagip.app.ui.EarResultScreen
import com.maisagip.app.ui.HarvestHistoryScreen
import com.maisagip.app.ui.CreateAccountScreen
import com.maisagip.app.ui.HarvestHomeScreen
import com.maisagip.app.ui.InspectionScreen
import com.maisagip.app.ui.LoginScreen
import com.maisagip.app.perf.PerformancePanel
import com.maisagip.app.ui.SettingsScreen
import com.maisagip.app.ui.WelcomeScreen
import com.maisagip.app.ui.components.AuthRoutes
import com.maisagip.app.ui.components.AuthSystemBarIcons
import com.maisagip.app.ui.theme.MaisagipTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaisagipTheme {
                MaisagipAppContent()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaisagipAppContent(viewModel: MainViewModel = viewModel()) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as MaisagipApplication
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route.orEmpty()
    val harvest by viewModel.activeHarvest.collectAsStateWithLifecycle()
    val ears by viewModel.activeResults.collectAsStateWithLifecycle()
    val history by viewModel.archivedHarvests.collectAsStateWithLifecycle()
    val inspectionState by viewModel.inspectionState.collectAsStateWithLifecycle()
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val confidence by viewModel.confidenceThreshold.collectAsStateWithLifecycle()
    val isGuest by viewModel.hasContinuedAsGuest.collectAsStateWithLifecycle()
    val inspectionInProgress = inspectionState is InspectionUiState.Running
    var confirmRollover by remember { mutableStateOf(false) }
    var freshBatch by rememberSaveable { mutableStateOf<String?>(null) }
    val goHome: () -> Unit = {
        viewModel.clearInspectionState()
        navController.navigate("harvest") {
            popUpTo("harvest") { inclusive = false }
            launchSingleTop = true
        }
    }
    val scanAgain: () -> Unit = {
        viewModel.clearInspectionState()
        navController.navigate("camera") {
            popUpTo("harvest") { inclusive = false }
            launchSingleTop = true
        }
    }

    LaunchedEffect(inspectionState) {
        val saved = inspectionState as? InspectionUiState.Saved
        val first = saved?.results?.firstOrNull()
        if (first != null) {
            val singleView = saved.results.size == 1 &&
                runCatching { EarFinding.fromJson(first.detailJson).batchBox == null }.getOrDefault(false)
            if (singleView) {
                navController.navigate("ear/${first.id}") {
                    popUpTo("camera") { inclusive = true }
                    launchSingleTop = true
                }
                viewModel.clearInspectionState()
            } else {
                freshBatch = first.imageDirectory
            }
        }
    }

    BackHandler(enabled = inspectionInProgress) {}
    BackHandler(enabled = route == "inspection" && inspectionState is InspectionUiState.Saved) { goHome() }

    LaunchedEffect(route) {
        if (route.isNotEmpty() && route != "batch/{id}" && route != "ear/{id}" && route != "inspection") freshBatch = null
        if (route in setOf("harvest", "history", "settings", "camera")) {
            if (inspectionState !is InspectionUiState.Running && inspectionState !is InspectionUiState.Idle) viewModel.clearInspectionState()
        }
        if (route in setOf("harvest", "history", "settings")) viewModel.releaseModels()
    }

    val tabs = listOf("harvest", "history")
    val isTab = route in tabs
    val showNavBar = route !in AuthRoutes && isTab
    val glassBackdrop = rememberGlassBackdrop()
    var lastTabRoute by remember { mutableStateOf("harvest") }
    SideEffect { if (isTab) lastTabRoute = route }
    val navRoute = if (isTab) route else lastTabRoute
    val title = when (route) {
        "harvest" -> "Maisagip"
        "history" -> "History"
        "settings" -> "Settings"
        "camera" -> "Camera"
        "inspection" -> when (inspectionState) {
            is InspectionUiState.NeedsReview -> "Review photos"
            InspectionUiState.Idle -> "Inspection"
            else -> "Batch results"
        }
        "ear/{id}" -> "Ear result"
        "batch/{id}" -> "Batch results"
        else -> "Maisagip"
    }
    val showAppChrome = route !in AuthRoutes
    AuthSystemBarIcons(route)
    val enterAsGuest: () -> Unit = {
        viewModel.continueAsGuest()
        navController.navigate("harvest") {
            popUpTo("welcome") { inclusive = true }
            launchSingleTop = true
        }
    }
    val showTopBar = showAppChrome && route != "camera" && route.isNotEmpty()
    val greeting = remember {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Scaffold(
        containerColor = MaisTheme.colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (showTopBar) {
                when (route) {
                    "harvest" -> BrandTopBar(
                        title = "Your harvest",
                        eyebrow = if (isGuest) "$greeting, guest" else greeting,
                        leading = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BrandLogo(height = 40.dp, onDark = MaisTheme.colors.isDark)
                                BrandWordmark(
                                    color = if (MaisTheme.colors.isDark) BrandColors.WordmarkOnDark else BrandColors.WordmarkOnPaper,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        },
                        actions = {
                            RoundIconButton(MaisIcons.Settings, "Settings", { navController.navigate("settings") { launchSingleTop = true } })
                        },
                    )
                    "history" -> BrandTopBar(title = "History", eyebrow = "Past harvests")
                    else -> BrandTopBar(
                        title = title,
                        onBack = if (!inspectionInProgress) ({
                            if (route == "inspection" && inspectionState is InspectionUiState.Saved) goHome() else navController.popBackStack()
                        }) else null,
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = showNavBar,
                enter = slideInVertically(maisTween(MaisMotion.EMPHASIZED, easing = MaisMotion.Decelerate)) { it } + fadeIn(maisTween()),
                exit = slideOutVertically(maisTween()) { it } + fadeOut(maisTween(MaisMotion.QUICK)),
            ) {
                BrandNavBar(
                backdrop = glassBackdrop,
                selectedRoute = navRoute,
                onSelect = { tabRoute ->
                    navController.navigate(tabRoute) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onInspect = {
                    viewModel.clearInspectionState()
                    navController.navigate("camera") { launchSingleTop = true }
                },
                )
            }
        },
    ) { padding ->
        val navClearance = if (showNavBar) padding.calculateBottomPadding() else 0.dp
        NavHost(
            navController = navController,
            startDestination = "welcome",
            modifier = (if (showAppChrome) Modifier.padding(top = padding.calculateTopPadding()) else Modifier)
                .glassBackdropSource(glassBackdrop, showNavBar),
        ) {
            composable("welcome") {
                WelcomeScreen(
                    onLogin = { navController.navigate("login") { launchSingleTop = true } },
                    onCreateAccount = { navController.navigate("signup") { launchSingleTop = true } },
                    onContinueAsGuest = enterAsGuest,
                )
            }
            composable("login") {
                LoginScreen(
                    onCreateAccount = { navController.navigate("signup") { launchSingleTop = true } },
                    onContinueAsGuest = enterAsGuest,
                )
            }
            composable("signup") {
                CreateAccountScreen(onContinueAsGuest = enterAsGuest)
            }
            composable("harvest") {
                HarvestHomeScreen(
                    harvest = harvest,
                    results = ears,
                    onStartHarvest = viewModel::startHarvest,
                    onInspect = {
                        viewModel.clearInspectionState()
                        navController.navigate("camera") { launchSingleTop = true }
                    },
                    onStartNextHarvest = {
                        if (harvest == null) viewModel.startHarvest() else confirmRollover = true
                    },
                    onOpenResult = { result -> navController.navigate("batch/${result.id}") },
                    bottomClearance = navClearance,
                )
            }
            composable("history") { HarvestHistoryScreen(history, bottomClearance = navClearance) }
            composable("settings") {
                SettingsScreen(confidence, viewModel::setConfidenceThreshold) { PerformancePanel(viewModel) }
            }
            composable("camera") {
                var choice by rememberSaveable { mutableStateOf(ScanChoice.Default) }
                LaunchedEffect(choice) { viewModel.setInspectionMode(choice.mode) }
                LaunchedEffect(Unit) { viewModel.prepareScan() }
                LaunchedEffect(inspectionState) {
                    if (inspectionState is InspectionUiState.Running) {
                        navController.navigate("inspection") { launchSingleTop = true }
                    }
                }
                CameraCaptureScreen(
                    stagedStore = app.stagedMediaStore,
                    choice = choice,
                    onChoiceChange = { choice = it },
                    onCaptured = viewModel::inspectCaptured,
                    onPhotosPicked = viewModel::importAndInspect,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("inspection") {
                val saved = inspectionState as? InspectionUiState.Saved
                InspectionScreen(
                    state = inspectionState,
                    onChangePhotos = {
                        viewModel.clearInspectionState()
                        if (!navController.popBackStack("camera", inclusive = false)) navController.navigate("camera")
                    },
                    onRetry = viewModel::inspect,
                    onReturnHome = goHome,
                    onScanAgain = scanAgain,
                    onOpenFullResult = { navController.navigate("ear/${it.id}") },
                    harvestEarCount = harvest?.earCount,
                    fresh = saved != null && freshBatch == saved.results.firstOrNull()?.imageDirectory,
                    onDismissFresh = { freshBatch = null },
                )
            }
            composable("batch/{id}") { entry ->
                val id = entry.arguments?.getString("id")
                val selected = ears.firstOrNull { it.id == id }
                if (selected == null) {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        KernelLoader()
                        Text("Loading inspection…", style = MaterialTheme.typography.bodyLarge, color = MaisTheme.colors.inkMuted)
                    }
                } else {
                    BatchResultScreen(
                        ears.filter { it.imageDirectory == selected.imageDirectory },
                        onOpenFullResult = { navController.navigate("ear/${it.id}") },
                        onScanAgain = scanAgain,
                        onReturnHome = goHome,
                        harvestEarCount = harvest?.earCount,
                        fresh = freshBatch == selected.imageDirectory,
                        onDismissFresh = { freshBatch = null },
                    )
                }
            }
            composable("ear/{id}") { entry ->
                val id = entry.arguments?.getString("id")
                val result = ears.firstOrNull { it.id == id }
                if (result == null) {
                    Text("This result is no longer available.", style = MaterialTheme.typography.bodyLarge, color = MaisTheme.colors.ink, modifier = Modifier.padding(20.dp))
                } else {
                    EarResultScreen(result, onInspectMore = {
                        navController.navigate("camera") { launchSingleTop = true }
                    })
                }
            }
        }
    }

    if (confirmRollover && harvest != null) {
        AlertDialog(
            onDismissRequest = { confirmRollover = false },
            title = { Text("Start a new harvest?") },
            text = { Text("Photos and individual results from this harvest will be removed. Its summary will stay on this device.") },
            confirmButton = {
                TextButton(onClick = { confirmRollover = false; viewModel.rolloverAndStartNext() }) {
                    Text("Start new harvest", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmRollover = false }) { Text("Cancel") } },
        )
    }
    operationError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissOperationError,
            title = { Text("Could not complete operation") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissOperationError) { Text("OK") } },
        )
    }
}
