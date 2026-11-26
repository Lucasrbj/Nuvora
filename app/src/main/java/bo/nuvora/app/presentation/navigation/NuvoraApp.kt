package bo.nuvora.app.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.nuvora.app.core.designsystem.NuvoraBalanceLogo
import bo.nuvora.app.core.designsystem.NuvoraEmptyState
import bo.nuvora.app.core.designsystem.NuvoraTheme
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.presentation.MainViewModel
import bo.nuvora.app.presentation.dashboard.DashboardScreen
import bo.nuvora.app.presentation.payroll.PayrollDetailScreen
import bo.nuvora.app.presentation.payroll.PayrollEntryEditorScreen
import bo.nuvora.app.presentation.payroll.PayrollScreen
import bo.nuvora.app.presentation.reports.ReportsScreen
import bo.nuvora.app.presentation.settings.SettingsScreen
import bo.nuvora.app.presentation.welcome.LockScreen
import bo.nuvora.app.presentation.welcome.WelcomeScreen
import bo.nuvora.app.presentation.workers.WorkersScreen
import com.example.R

enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    INICIO("inicio", "Inicio", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    PERSONAL("personal", "Personal", Icons.Filled.Group, Icons.Outlined.Group),
    PLANILLAS("planillas", "Planillas", Icons.Filled.Assignment, Icons.Outlined.Assignment),
    REPORTES("reportes", "Reportes", Icons.Filled.Assessment, Icons.Outlined.Assessment)
}

private sealed interface SecondaryDestination {
    data object Settings : SecondaryDestination
    data class PayrollEditor(val workerId: Long? = null) : SecondaryDestination
    data class PayrollDetail(val entryId: Long) : SecondaryDestination
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuvoraApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    NuvoraTheme(themeMode = uiState.preferences.themeMode) {
        val colors = NuvoraThemeTokens.colors

        if (!uiState.isReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colors.primaryAction)
            }
            return@NuvoraTheme
        }

        val startupError = uiState.startupError
        if (startupError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                NuvoraEmptyState(
                    icon = Icons.Outlined.ErrorOutline,
                    title = "No se pudo iniciar Nuvora",
                    message = startupError,
                    actionText = "Reintentar",
                    onAction = viewModel::retryInitialization
                )
            }
            return@NuvoraTheme
        }

        if (uiState.isLocked) {
            LockScreen(
                biometricEnabled = uiState.preferences.biometricEnabled,
                errorMessage = uiState.lockError,
                onUnlockWithPin = viewModel::unlockWithPin,
                onUnlockWithBiometric = viewModel::unlockWithBiometric
            )
            return@NuvoraTheme
        }

        if (!uiState.preferences.hasCompletedWelcome) {
            WelcomeScreen(
                onStartClick = viewModel::completeWelcome
            )
            return@NuvoraTheme
        }

        var currentTab by rememberSaveable { mutableStateOf(MainTab.INICIO) }
        var secondaryDestination by remember { mutableStateOf<SecondaryDestination?>(null) }

        BackHandler(enabled = secondaryDestination == null && currentTab != MainTab.INICIO) {
            currentTab = MainTab.INICIO
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            viewModel.recordUserInteraction()
                        }
                    }
                }
        ) {
            when (val sub = secondaryDestination) {
                is SecondaryDestination.Settings -> {
                    SettingsScreen(
                        uiState = uiState,
                        onSetThemeMode = viewModel::setThemeMode,
                        onUpdateCompanyAndYear = viewModel::updateCompanyAndYear,
                        onCloseManagementYear = viewModel::closeManagementYear,
                        onUpdateRuleParameter = viewModel::updateRuleParameter,
                        onConfigurePin = viewModel::configurePin,
                        onDisablePin = viewModel::disablePin,
                        onSetBiometric = viewModel::setBiometricEnabled,
                        onSetInactivityTimeout = viewModel::setInactivityTimeout,
                        onExportEncryptedBackup = viewModel::exportEncryptedBackup,
                        onRestoreEncryptedBackup = viewModel::restoreEncryptedBackup,
                        onBack = { secondaryDestination = null }
                    )
                }
                is SecondaryDestination.PayrollEditor -> {
                    PayrollEntryEditorScreen(
                        uiState = uiState,
                        initialWorkerId = sub.workerId,
                        onLoadExistingEntry = viewModel::getEntryForPeriodAndWorker,
                        onPreviewCalculation = viewModel::previewCalculation,
                        onSaveEntry = viewModel::savePayrollEntry,
                        onGoToWorkers = {
                            secondaryDestination = null
                            currentTab = MainTab.PERSONAL
                        },
                        onBack = { secondaryDestination = null }
                    )
                }
                is SecondaryDestination.PayrollDetail -> {
                    PayrollDetailScreen(
                        entryId = sub.entryId,
                        uiState = uiState,
                        onLoadEntry = viewModel::getEntryById,
                        onLoadWorker = viewModel::getWorkerById,
                        observeLines = viewModel::observeLinesForEntry,
                        onEditEntry = { workerId ->
                            secondaryDestination = SecondaryDestination.PayrollEditor(workerId = workerId)
                        },
                        onDeleteEntry = { id ->
                            viewModel.deletePayrollEntry(id) {
                                secondaryDestination = null
                            }
                        },
                        onBack = { secondaryDestination = null }
                    )
                }
                null -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            containerColor = colors.background,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            NuvoraBalanceLogo(size = 30.dp, withNavyBadge = true)
                                            Column {
                                                Text(
                                                    text = stringResource(R.string.brand_name_upper),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textPrimary
                                                )
                                                Text(
                                                    text = currentTab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                        }
                                    },
                                    actions = {
                                        if (uiState.preferences.pinEnabled) {
                                            IconButton(
                                                onClick = viewModel::lockNow,
                                                modifier = Modifier.testTag("top_lock_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = stringResource(R.string.cd_lock)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { secondaryDestination = SecondaryDestination.Settings },
                                            modifier = Modifier.testTag("top_settings_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Settings,
                                                contentDescription = stringResource(R.string.cd_settings)
                                            )
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.card)
                                )
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(containerColor = colors.card) {
                                        MainTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label) },
                                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                                    NavigationRail(
                                        containerColor = colors.card,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        MainTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label) },
                                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 860.dp)
                                            .fillMaxSize()
                                    ) {
                                        when (currentTab) {
                                            MainTab.INICIO -> DashboardScreen(
                                                uiState = uiState,
                                                onSelectMonth = { m -> viewModel.selectPeriod(uiState.preferences.selectedYear, m) },
                                                onNavigateToWorkers = { currentTab = MainTab.PERSONAL },
                                                onNavigateToNewPayroll = {
                                                    secondaryDestination = SecondaryDestination.PayrollEditor()
                                                },
                                                onNavigateToPayrollList = { currentTab = MainTab.PLANILLAS },
                                                onNavigateToReports = { currentTab = MainTab.REPORTES }
                                            )
                                            MainTab.PERSONAL -> WorkersScreen(
                                                uiState = uiState,
                                                onSaveWorker = viewModel::saveWorker,
                                                onRetireWorker = viewModel::retireWorker,
                                                onReactivateWorker = viewModel::reactivateWorker
                                            )
                                            MainTab.PLANILLAS -> PayrollScreen(
                                                uiState = uiState,
                                                onSelectMonth = { m -> viewModel.selectPeriod(uiState.preferences.selectedYear, m) },
                                                onOpenNewEntry = {
                                                    secondaryDestination = SecondaryDestination.PayrollEditor()
                                                },
                                                onCalculateGeneral = viewModel::calculateGeneralPayroll,
                                                onOpenEntryDetail = { entryId ->
                                                    secondaryDestination = SecondaryDestination.PayrollDetail(entryId)
                                                },
                                                onClosePeriod = viewModel::closePeriod,
                                                onReopenPeriod = viewModel::reopenPeriod
                                            )
                                            MainTab.REPORTES -> ReportsScreen(
                                                uiState = uiState,
                                                onSelectMonthAndOpenPayroll = { m ->
                                                    viewModel.selectPeriod(uiState.preferences.selectedYear, m)
                                                    currentTab = MainTab.PLANILLAS
                                                },
                                                onExportPdf = viewModel::exportPeriodPdf,
                                                onExportXlsx = viewModel::exportPeriodXlsx,
                                                onBuildPayload = viewModel::buildReportPayload,
                                                onFeedback = viewModel::showFeedback
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
