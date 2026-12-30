package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.firebase.CloudSyncViewModel
import com.example.ui.ai.AiCoachScreen
import com.example.ui.ai.AiCoachViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GameLauncherScreen
import com.example.ui.screens.ScopeTestScreen
import com.example.ui.screens.SensitivityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VoltCyan
import com.google.firebase.auth.FirebaseUser

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Speed, Icons.Outlined.Speed, "nav_dashboard_tab"),
    SENSITIVITY(R.string.nav_sensitivity, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_sensitivity_tab"),
    LAB(R.string.nav_lab, Icons.Rounded.CenterFocusStrong, Icons.Outlined.CenterFocusStrong, "nav_lab_tab"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings_tab"),
}

@Composable
fun TaktikHzApp(
    viewModel: TaktikHzViewModel,
    cloudViewModel: CloudSyncViewModel,
    currentUser: FirebaseUser,
    onSignOut: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudProfilesState by cloudViewModel.profilesState.collectAsStateWithLifecycle()
    val isCloudSyncing by cloudViewModel.isSyncing.collectAsStateWithLifecycle()
    val cloudMessage by cloudViewModel.syncStatusMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val aiCoachViewModel: AiCoachViewModel = viewModel()
    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showGameLauncher by remember { mutableStateOf(false) }
    var showAiCoach by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != AppTab.DASHBOARD && !showGameLauncher && !showAiCoach) {
        currentTab = AppTab.DASHBOARD
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearMessage()
        }
    }

    LaunchedEffect(cloudMessage) {
        val msg = cloudMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            cloudViewModel.clearSyncMessage()
        }
    }

    val suggestedSafeHz = remember(state.stabilizer.targetHz, state.telemetry) {
        viewModel.optimizer.suggestOptimalHzForTemp(state.stabilizer.targetHz, state.telemetry)
    }

    val onCopyTable = {
        val text = viewModel.getFormattedShareText()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("TaktikHz Hassasiyet", text))
        viewModel.postMessage(context.getString(R.string.copied_to_clipboard))
    }

    val onShareTable = {
        val text = viewModel.getFormattedShareText()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "TaktikHz PUBG Hassasiyet Ayarları")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(shareIntent, "Hassasiyet Ayarlarını Paylaş")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(chooser)
        } catch (_: Throwable) {
            viewModel.postMessage("Paylaşım penceresi açılamadı")
        }
    }

    if (showGameLauncher) {
        GameLauncherScreen(
            state = state,
            onBack = { showGameLauncher = false },
            onPrepareEngine = viewModel::prepareGameEngine,
            onCopySensitivity = onCopyTable,
            onOpenDisplaySettings = viewModel::openDisplaySettings,
            onLaunchPubgDirect = viewModel::launchPubgReturningResult,
        )
        return
    }

    if (showAiCoach) {
        AiCoachScreen(
            state = state,
            aiViewModel = aiCoachViewModel,
            onBack = { showAiCoach = false },
            onApplyRecommendation = { rec ->
                viewModel.applyAiRecommendation(
                    recommendedHz = rec.recommendedHz,
                    globalReductionPct = rec.globalReductionPct,
                    tppReductionPct = rec.tppReductionPct,
                    fppReductionPct = rec.fppReductionPct,
                    scopeReductionPct = rec.scopeReductionPct,
                    recoilBalancePct = rec.recoilBalancePct,
                    gyroTarget = rec.gyroTarget,
                )
                showAiCoach = false
            },
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showAiCoach = true },
                    containerColor = VoltCyan,
                    contentColor = ObsidianBg,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Taktik Koç",
                        )
                    },
                    text = { Text("Taktik Koç") },
                    modifier = Modifier.testTag("open_ai_coach_fab"),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianBg,
                                    selectedTextColor = VoltCyan,
                                    indicatorColor = VoltCyan,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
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
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianBg,
                                    selectedTextColor = VoltCyan,
                                    indicatorColor = VoltCyan,
                                ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)

                    when (currentTab) {
                        AppTab.DASHBOARD -> DashboardScreen(
                            state = state,
                            onSelectHz = viewModel::selectTargetHz,
                            onToggleLockRefresh = viewModel::setLockRefreshRate,
                            onToggleSustained = viewModel::setSustainedPerformance,
                            onTogglePerformanceHint = viewModel::setPerformanceHint,
                            onToggleKeepScreenOn = viewModel::setKeepScreenOn,
                            onToggleThermalGuard = viewModel::setThermalGuard,
                            onToggleStressTest = viewModel::toggleStressTest,
                            onChangeStressLevel = viewModel::setStressLoadLevel,
                            onResetStats = viewModel::resetFpsStats,
                            onOpenDisplaySettings = viewModel::openDisplaySettings,
                            onLaunchPubg = { showGameLauncher = true },
                            suggestedSafeHz = suggestedSafeHz,
                            modifier = contentModifier,
                        )

                        AppTab.SENSITIVITY -> SensitivityScreen(
                            state = state,
                            onApplyPreset = viewModel::applyProPreset,
                            onUpdateSliders = viewModel::updateReductionSliders,
                            onSelectCategory = viewModel::selectSensitivityCategory,
                            onToggleGyro = viewModel::setGyroEnabled,
                            onToggleGyroBoost500 = viewModel::setGyroBoost500,
                            onChangeGyroTarget = viewModel::setGyroBoostTarget,
                            onApplyGyro500All = viewModel::applyGyro500ToAll,
                            onAdjustBase = viewModel::adjustBaseSlotValue,
                            onResetDefaults = viewModel::resetSensitivityDefaults,
                            onSaveProfile = { name ->
                                val saved = viewModel.createAndSaveCustomProfile(name)
                                if (saved != null) {
                                    cloudViewModel.syncNewProfile(
                                        profile = saved,
                                        gyroBoost500 = state.sensitivity.gyroBoost500Enabled,
                                        gyroBoostTarget = state.sensitivity.gyroBoostTarget,
                                        targetHz = state.stabilizer.targetHz,
                                    )
                                }
                            },
                            onLoadProfile = viewModel::loadSavedProfile,
                            onDeleteProfile = viewModel::deleteSavedProfile,
                            onCopyTable = onCopyTable,
                            onShareTable = onShareTable,
                            onOpenGameLauncher = { showGameLauncher = true },
                            cloudProfilesState = cloudProfilesState,
                            isCloudSyncing = isCloudSyncing,
                            onSyncAllToCloud = {
                                cloudViewModel.syncAllLocalProfiles(
                                    profiles = state.savedProfiles,
                                    gyroBoost500 = state.sensitivity.gyroBoost500Enabled,
                                    gyroBoostTarget = state.sensitivity.gyroBoostTarget,
                                    targetHz = state.stabilizer.targetHz,
                                )
                            },
                            onLoadCloudProfile = { cp ->
                                viewModel.loadCloudProfile(
                                    id = cp.id,
                                    name = cp.name,
                                    globalReductionPct = cp.globalReductionPct,
                                    tppReductionPct = cp.tppReductionPct,
                                    fppReductionPct = cp.fppReductionPct,
                                    scopeReductionPct = cp.scopeReductionPct,
                                    recoilBalancePct = cp.recoilBalancePct,
                                    gyroBoost500 = cp.gyroBoost500,
                                    gyroBoostTarget = cp.gyroBoostTarget,
                                    targetHz = cp.targetHz,
                                )
                            },
                            onDeleteCloudProfile = cloudViewModel::deleteCloudProfile,
                            modifier = contentModifier,
                        )

                        AppTab.LAB -> ScopeTestScreen(
                            state = state,
                            onSelectSlot = viewModel::selectTestSlot,
                            onToggleBalanced = viewModel::setCompareBalancedInLab,
                            modifier = contentModifier,
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onToggleChecklist = viewModel::toggleChecklistItem,
                            onOpenDisplaySettings = viewModel::openDisplaySettings,
                            onOpenDeveloperSettings = viewModel::openDeveloperSettings,
                            onOpenBatterySettings = viewModel::openBatteryOptimizationSettings,
                            onLaunchPubg = { showGameLauncher = true },
                            onSelectHz = viewModel::selectTargetHz,
                            onRefreshShizuku = viewModel::refreshShizuku,
                            onRequestShizukuPermission = viewModel::requestShizukuPermission,
                            onOpenShizukuApp = viewModel::openShizukuApp,
                            onLockSystemHzShizuku = { viewModel.lockSystemHzWithShizuku() },
                            onResetSystemHzShizuku = viewModel::resetSystemHzWithShizuku,
                            onSetAnimScaleShizuku = viewModel::applyAnimScaleWithShizuku,
                            userDisplayName = currentUser.displayName,
                            userEmail = currentUser.email,
                            isCloudSyncing = isCloudSyncing,
                            onSyncPrefsToCloud = { cloudViewModel.syncStabilizerPrefs(state.stabilizer) },
                            onSignOut = onSignOut,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}
