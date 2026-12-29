package com.modelcheck.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.modelcheck.app.ui.components.AddCustomModelDialog
import com.modelcheck.app.ui.components.BenchmarkFilterSheet
import com.modelcheck.app.ui.components.UpdateAvailableBanner
import com.modelcheck.app.ui.components.UpdateReleaseDialog
import com.modelcheck.app.ui.screens.CompareScreen
import com.modelcheck.app.ui.screens.LeaderboardScreen
import com.modelcheck.app.ui.screens.ModelDetailSheet
import com.modelcheck.app.ui.screens.OpenWeightsScreen
import com.modelcheck.app.ui.screens.SettingsScreen
import com.modelcheck.app.ui.theme.ModelCheckTheme
import com.modelcheck.app.viewmodel.ModelCheckViewModel

private enum class MainTab(val label: String, val icon: ImageVector) {
    LEADERBOARD("Classifica", Icons.Rounded.Leaderboard),
    OPEN_WEIGHTS("Open", Icons.Rounded.Memory),
    COMPARE("Confronto", Icons.AutoMirrored.Rounded.CompareArrows),
    SETTINGS("Sorgenti & AI", Icons.Rounded.Tune)
}

@Composable
fun ModelCheckApp(
    viewModel: ModelCheckViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(MainTab.LEADERBOARD) }
    var compareMode by rememberSaveable { mutableIntStateOf(0) } // 0 = 1v1, 1 = Multi (2-5)
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showAddModelDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    ModelCheckTheme(
        themeMode = state.settings.themeMode,
        dynamicColor = state.settings.dynamicColor
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                UpdateAvailableBanner(
                    updateState = state.updateState,
                    onOpenDialog = { showUpdateDialog = true },
                    onDismiss = viewModel::dismissUpdateBanner
                )

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                    },
                    modifier = Modifier.weight(1f),
                    label = "main_tab_transition"
                ) { tab ->
                    when (tab) {
                        MainTab.LEADERBOARD -> LeaderboardScreen(
                            state = state,
                            onSelectDomain = viewModel::selectDomain,
                            onSelectViewMode = viewModel::selectRankingViewMode,
                            onToggleFlashOnly = viewModel::toggleFlashOnly,
                            onToggleOpenWeights = viewModel::toggleOpenWeightsOnly,
                            onToggleCreator = viewModel::toggleCreatorFilter,
                            onToggleExpandReasoning = viewModel::toggleExpandReasoningLevels,
                            onOpenBenchmarkSheet = { viewModel.openBenchmarkSheet(true) },
                            onSearchChange = viewModel::updateSearchQuery,
                            onSortChange = viewModel::updateSortOption,
                            onToggleCharts = viewModel::toggleCharts,
                            onSyncLive = { viewModel.syncLiveData() },
                            onRefreshAiNarrative = viewModel::refreshLeaderboardAiCommentary,
                            onModelClick = { viewModel.openModelDetail(it) },
                            onCompareModel = { modelId ->
                                viewModel.launchDuelWithModel(modelId)
                                compareMode = 0
                                activeTab = MainTab.COMPARE
                            },
                            onClearFilters = viewModel::clearSecondaryFilters
                        )

                        MainTab.OPEN_WEIGHTS -> OpenWeightsScreen(
                            state = state,
                            onSelectDomain = viewModel::selectDomain,
                            onSelectViewMode = viewModel::selectRankingViewMode,
                            onSelectBucket = viewModel::selectOpenWeightBucket,
                            onModelClick = { viewModel.openModelDetail(it) },
                            onCompareGroup = { ids ->
                                viewModel.setMultiCompareModels(ids)
                                compareMode = 1
                                activeTab = MainTab.COMPARE
                            },
                            onOpenAddModel = { showAddModelDialog = true },
                            onDeleteCustomModel = viewModel::deleteCustomModel
                        )

                        MainTab.COMPARE -> CompareScreen(
                            state = state,
                            compareMode = compareMode,
                            onChangeCompareMode = { compareMode = it },
                            onSelectDomain = viewModel::selectDomain,
                            onSelectModelA = viewModel::selectModelA,
                            onSelectModelB = viewModel::selectModelB,
                            onSwap = viewModel::swapComparisonModels,
                            onSetMatchup = viewModel::setMatchup,
                            onAddMultiModel = viewModel::addMultiCompareModel,
                            onRemoveMultiModel = viewModel::removeMultiCompareModel,
                            onSetMultiModels = viewModel::setMultiCompareModels,
                            onOpenBenchmarkSheet = { viewModel.openBenchmarkSheet(true) },
                            onRefreshDuelNarrative = viewModel::refreshDuelAiCommentary,
                            onInspectModel = { viewModel.openModelDetail(it) }
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onSyncLive = { viewModel.syncLiveData() },
                            onUpdateDataKeys = viewModel::updateDataKeys,
                            onSelectAiProvider = viewModel::updateAiProvider,
                            onSaveAiCredentials = viewModel::updateAiCredentials,
                            onTestAiConnection = viewModel::testAiConnection,
                            onUpdateNotificationSettings = viewModel::updateNotificationSettings,
                            onToggleWatchedProvider = viewModel::toggleWatchedProvider,
                            onSelectAllProviders = viewModel::selectAllWatchedProviders,
                            onClearAllProviders = viewModel::clearWatchedProviders,
                            onSendTestNotification = viewModel::sendTestNotification,
                            onClearAlertHistory = viewModel::clearAlertHistory,
                            onUpdateAutoUpdatePrefs = viewModel::updateAutoUpdatePrefs,
                            onCheckAppUpdates = { viewModel.checkForAppUpdates(manual = true) },
                            onOpenUpdateDialog = { showUpdateDialog = true },
                            onUpdateTheme = viewModel::updateThemeMode,
                            onUpdateDynamicColor = viewModel::updateDynamicColor
                        )
                    }
                }
            }
        }

        if (showUpdateDialog && state.updateState.availableRelease != null) {
            UpdateReleaseDialog(
                updateState = state.updateState,
                onDownloadAndInstall = viewModel::downloadAndInstallUpdate,
                onInstallReady = viewModel::installReadyApk,
                onDismiss = { showUpdateDialog = false }
            )
        }

        if (state.showBenchmarkSheet) {
            BenchmarkFilterSheet(
                benchmarks = state.benchmarks,
                creators = state.availableCreators,
                config = state.scoringConfig,
                activeOverlaps = state.activeOverlaps,
                onDismiss = { viewModel.openBenchmarkSheet(false) },
                onSelectDomain = viewModel::selectDomain,
                onToggleBenchmark = viewModel::toggleBenchmark,
                onSelectIndependentBenchmarks = viewModel::selectIndependentBenchmarks,
                onToggleAntiDoubleCounting = viewModel::toggleAntiDoubleCounting,
                onToggleOpenWeights = viewModel::toggleOpenWeightsOnly,
                onToggleCreator = viewModel::toggleCreatorFilter,
                onUpdateMaxPrice = viewModel::updateMaxPriceFilter,
                onUpdateMinSpeed = viewModel::updateMinSpeedFilter,
                onResetFilters = viewModel::clearSecondaryFilters
            )
        }

        val detail = state.detailRankedModel
        if (detail != null) {
            ModelDetailSheet(
                ranked = detail,
                benchmarks = state.benchmarks,
                activeBenchmarkIds = state.scoringConfig.selectedBenchmarkIds,
                onDismiss = { viewModel.openModelDetail(null) },
                onLaunchDuel = { modelId ->
                    viewModel.openModelDetail(null)
                    viewModel.launchDuelWithModel(modelId)
                    activeTab = MainTab.COMPARE
                },
                onToggleOpenWeights = viewModel::setModelOpenWeights
            )
        }
        if (showAddModelDialog) {
            AddCustomModelDialog(
                onDismiss = { showAddModelDialog = false },
                onLookup = viewModel::lookupRemoteModel,
                onSave = viewModel::addCustomModel
            )
        }
    }
}
