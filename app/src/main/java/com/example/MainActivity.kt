package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import com.example.data.model.AppScreen
import com.example.data.model.MainTab
import com.example.di.AppContainer
import com.example.ui.components.RingSignInDialog
import com.example.ui.components.SetupGuideDialog
import com.example.ui.components.SirenConfirmDialog
import com.example.ui.components.StreamEditorDialog
import com.example.ui.screens.CamerasScreen
import com.example.ui.screens.ClipPlayerScreen
import com.example.ui.screens.EventsScreen
import com.example.ui.screens.FullScreenPlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.MainUiState
import com.example.ui.state.RingViewModel
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RingViewTheme
import com.example.ui.theme.SecurityBlue
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SecurityBlueContainer
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer

    private val viewModel: RingViewModel by viewModels {
        RingViewModel.Factory(
            ringRepository = container.ringRepository,
            preferencesRepository = container.preferencesRepository,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        container = AppContainer(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )

        setContent {
            RingViewTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(uiState.settings.keepScreenOn, uiState.currentScreen) {
                    val shouldKeepAwake = uiState.settings.keepScreenOn &&
                        (uiState.currentScreen is AppScreen.LivePlayer ||
                            uiState.currentScreen is AppScreen.ClipPlayer ||
                            uiState.cameras.isNotEmpty())
                    if (shouldKeepAwake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                RingViewApp(
                    uiState = uiState,
                    imageLoader = container.imageLoader,
                    viewModel = viewModel,
                )
            }
        }
    }
}

private data class NavItemSpec(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navItems = listOf(
    NavItemSpec(
        tab = MainTab.CAMERAS,
        labelRes = R.string.nav_cameras,
        selectedIcon = Icons.Filled.Videocam,
        unselectedIcon = Icons.Outlined.Videocam,
        testTag = "nav_cameras",
    ),
    NavItemSpec(
        tab = MainTab.EVENTS,
        labelRes = R.string.nav_events,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_events",
    ),
    NavItemSpec(
        tab = MainTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

@Composable
private fun RingViewApp(
    uiState: MainUiState,
    imageLoader: ImageLoader,
    viewModel: RingViewModel,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            ObsidianBg,
            ObsidianBg.copy(alpha = 0.98f),
            SlateSurface.copy(alpha = 0.55f),
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush),
    ) {
        when (val screen = uiState.currentScreen) {
            is AppScreen.LivePlayer -> {
                val camera = uiState.cameras.firstOrNull { it.id == screen.cameraId }
                if (camera == null) {
                    LaunchedEffect(Unit) { viewModel.navigateBack() }
                } else {
                    FullScreenPlayerScreen(
                        camera = camera,
                        totalCameras = uiState.cameras.size,
                        imageLoader = imageLoader,
                        snapshotEpoch = uiState.snapshotEpoch,
                        startMuted = uiState.settings.startMuted,
                        forceRtspTcp = uiState.settings.forceRtspTcp,
                        isBusy = uiState.deviceActionBusyIds.contains(camera.id),
                        onBack = viewModel::navigateBack,
                        onPrevCamera = { viewModel.navigateToAdjacentCamera(camera.id, -1) },
                        onNextCamera = { viewModel.navigateToAdjacentCamera(camera.id, +1) },
                        onRefreshSnapshot = viewModel::refreshSnapshotsNow,
                        onToggleLight = { viewModel.toggleFloodlight(camera) },
                        onToggleSiren = { viewModel.requestSirenToggle(camera) },
                        onLinkStream = { viewModel.openLinkStreamForRingCamera(camera) },
                        onPlayLatestClip = { viewModel.playLatestClipForCamera(camera) },
                    )
                }
            }

            is AppScreen.ClipPlayer -> {
                ClipPlayerScreen(
                    event = screen.event,
                    videoUrl = screen.videoUrl,
                    onBack = viewModel::navigateBack,
                )
            }

            AppScreen.Home -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = ObsidianBg.copy(alpha = 0f),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = SlateSurface,
                                    windowInsets = WindowInsets.navigationBars,
                                ) {
                                    navItems.forEach { item ->
                                        val selected = uiState.currentTab == item.tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = stringResource(item.labelRes),
                                                )
                                            },
                                            label = { Text(stringResource(item.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = SecurityBlueBright,
                                                selectedTextColor = SecurityBlueBright,
                                                indicatorColor = SecurityBlueContainer,
                                                unselectedIconColor = TextSecondary,
                                                unselectedTextColor = TextSecondary,
                                            ),
                                            modifier = Modifier.testTag(item.testTag),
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
                            if (useRail) {
                                TvNavigationRail(
                                    selectedTab = uiState.currentTab,
                                    onSelectTab = viewModel::selectTab,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) {
                                when (uiState.currentTab) {
                                    MainTab.CAMERAS -> CamerasScreen(
                                        uiState = uiState,
                                        imageLoader = imageLoader,
                                        onOpenCamera = viewModel::openCameraPlayer,
                                        onSignInClick = viewModel::openSignInDialog,
                                        onAddStreamClick = viewModel::openAddStreamDialog,
                                        onOpenSetupGuide = { viewModel.setSetupGuideVisible(true) },
                                        onRefreshClick = { viewModel.refreshAll(triggerSnapshotCapture = true) },
                                        onCycleLayout = viewModel::cycleLayoutMode,
                                    )

                                    MainTab.EVENTS -> EventsScreen(
                                        uiState = uiState,
                                        onFilterSelected = viewModel::setEventFilter,
                                        onRefreshEvents = viewModel::loadEvents,
                                        onPlayEvent = viewModel::playEventClip,
                                        onSignInClick = viewModel::openSignInDialog,
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        uiState = uiState,
                                        onSignInClick = viewModel::openSignInDialog,
                                        onDisconnectRing = viewModel::disconnectRingAccount,
                                        onRefreshDevices = { viewModel.refreshAll(triggerSnapshotCapture = true) },
                                        onAddStreamClick = viewModel::openAddStreamDialog,
                                        onEditStreamClick = viewModel::openEditStreamDialog,
                                        onDeleteStreamClick = viewModel::deleteCustomStream,
                                        onKeepScreenOnChange = viewModel::setKeepScreenOn,
                                        onStartMutedChange = viewModel::setStartMuted,
                                        onForceRtspTcpChange = viewModel::setForceRtspTcp,
                                        onSnapshotIntervalChange = viewModel::setSnapshotInterval,
                                        onLayoutModeChange = viewModel::setLayoutMode,
                                        onOpenSetupGuide = { viewModel.setSetupGuideVisible(true) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Modal overlays stay available from both Home and Player routes (e.g., Link Live or Siren confirm)
        if (uiState.currentScreen !is AppScreen.Home) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 16.dp),
            )
        }

        RingSignInDialog(
            state = uiState.authDialog,
            onDismiss = viewModel::dismissSignInDialog,
            onModeChange = viewModel::setAuthMode,
            onSubmitPassword = viewModel::submitRingPasswordLogin,
            onSubmitTwoFactor = viewModel::submitRingTwoFactorCode,
            onResendTwoFactor = viewModel::resendRingTwoFactorCode,
            onBackToCredentials = viewModel::backToCredentialsFromTwoFactor,
            onSwitchToRefreshToken = viewModel::switchToRefreshTokenTab,
            onSubmitRefreshToken = viewModel::submitRingRefreshToken,
        )

        StreamEditorDialog(
            state = uiState.streamEditor,
            ringDevices = uiState.ringDevices,
            onDismiss = viewModel::dismissStreamEditor,
            onSave = viewModel::saveCustomStream,
        )

        if (uiState.showSetupGuide) {
            SetupGuideDialog(onDismiss = { viewModel.setSetupGuideVisible(false) })
        }

        uiState.pendingSirenCamera?.let { sirenCam ->
            SirenConfirmDialog(
                cameraName = sirenCam.name,
                onConfirm = viewModel::confirmSirenActivation,
                onDismiss = viewModel::dismissSirenDialog,
            )
        }
    }
}

@Composable
private fun TvNavigationRail(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
) {
    NavigationRail(
        containerColor = SlateSurface.copy(alpha = 0.88f),
        header = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SecurityBlue.copy(alpha = 0.2f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = stringResource(R.string.app_name),
                            tint = SecurityBlueBright,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "RING",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                )
            }
        },
    ) {
        Spacer(Modifier.height(8.dp))
        navItems.forEach { item ->
            val selected = selectedTab == item.tab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = stringResource(item.labelRes),
                    )
                },
                label = { Text(stringResource(item.labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = SecurityBlueBright,
                    selectedTextColor = SecurityBlueBright,
                    indicatorColor = SecurityBlueContainer,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
                modifier = Modifier
                    .padding(vertical = 4.dp)
                    .testTag(item.testTag),
            )
        }
    }
}
