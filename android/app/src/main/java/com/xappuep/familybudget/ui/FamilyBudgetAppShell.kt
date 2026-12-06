package com.xappuep.familybudget.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xappuep.familybudget.R
import com.xappuep.familybudget.StorageUiStatus
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.preferences.ThemeMode
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.navigation.AppDestination
import com.xappuep.familybudget.ui.screens.AccountsScreen
import com.xappuep.familybudget.ui.screens.GoalsScreen
import com.xappuep.familybudget.ui.screens.HomeScreen
import com.xappuep.familybudget.ui.screens.ImportWizardScreen
import com.xappuep.familybudget.ui.screens.LicenseScreen
import com.xappuep.familybudget.ui.screens.LicensesScreen
import com.xappuep.familybudget.ui.screens.MoreScreen
import com.xappuep.familybudget.ui.screens.OperationsScreen
import com.xappuep.familybudget.ui.screens.QuickAddSheet
import com.xappuep.familybudget.ui.screens.TransfersScreen
import com.xappuep.familybudget.ui.screens.VoiceHabitsScreen
import com.xappuep.familybudget.ui.theme.FinanceColors
import com.xappuep.familybudget.ui.theme.TealOnPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyBudgetAppShell(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    voiceSoundMode: com.xappuep.familybudget.data.preferences.VoiceInputSoundMode =
        com.xappuep.familybudget.data.preferences.VoiceInputSoundMode.MUTE,
    onVoiceSoundModeChange: (com.xappuep.familybudget.data.preferences.VoiceInputSoundMode) -> Unit =
        {},
    storageStatus: StorageUiStatus,
    onRetryStorage: () -> Unit,
    financeViewModel: FinanceViewModel = viewModel(),
) {
    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val financeState by financeViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(financeState.toastRu) {
        val msg = financeState.toastRu ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        financeViewModel.clearToast()
    }

    BackHandler(enabled = showImport) {
        showImport = false
    }
    BackHandler(enabled = !showImport && showLicenses) {
        showLicenses = false
    }
    BackHandler(enabled = !showImport && !showLicenses && showAddSheet) {
        showAddSheet = false
        editingTx = null
    }
    BackHandler(
        enabled =
            !showImport &&
                !showLicenses &&
                !showAddSheet &&
                destination != AppDestination.HOME,
    ) {
        destination =
            when (destination) {
                AppDestination.ACCOUNTS,
                AppDestination.TRANSFERS,
                AppDestination.VOICE_HABITS,
                AppDestination.LICENSE,
                -> AppDestination.MORE
                else -> AppDestination.HOME
            }
    }

    if (showImport) {
        ImportWizardScreen(onBack = { showImport = false })
        return
    }

    if (showLicenses) {
        LicensesScreen(onBack = { showLicenses = false })
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
            )
        },
        bottomBar = {
            MainBottomBar(
                destination = destination,
                onSelect = { destination = it },
                onAddClick = {
                    editingTx = null
                    showAddSheet = true
                },
            )
        },
    ) { padding ->
        val contentModifier = Modifier.padding(padding)
        when (destination) {
            AppDestination.HOME ->
                HomeScreen(
                    state = financeState,
                    onPeriodChange = financeViewModel::setPeriod,
                    onCustomFrom = financeViewModel::setCustomFrom,
                    onCustomTo = financeViewModel::setCustomTo,
                    onOpenAccounts = { destination = AppDestination.ACCOUNTS },
                    onCreateAccount = { destination = AppDestination.ACCOUNTS },
                    modifier = contentModifier,
                )
            AppDestination.OPERATIONS ->
                OperationsScreen(
                    state = financeState,
                    viewModel = financeViewModel,
                    onEdit = {
                        editingTx = it
                        showAddSheet = true
                    },
                    onOpenTransfers = { destination = AppDestination.TRANSFERS },
                    modifier = contentModifier,
                )
            AppDestination.GOALS ->
                GoalsScreen(
                    state = financeState,
                    viewModel = financeViewModel,
                    modifier = contentModifier,
                )
            AppDestination.MORE ->
                MoreScreen(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    voiceSoundMode = voiceSoundMode,
                    onVoiceSoundModeChange = onVoiceSoundModeChange,
                    onOpenLicenses = { showLicenses = true },
                    onOpenLicense = { destination = AppDestination.LICENSE },
                    onOpenImport = { showImport = true },
                    onOpenAccounts = { destination = AppDestination.ACCOUNTS },
                    onOpenTransfers = { destination = AppDestination.TRANSFERS },
                    onOpenVoiceHabits = { destination = AppDestination.VOICE_HABITS },
                    storageStatus = storageStatus,
                    onRetryStorage = onRetryStorage,
                    financeState = financeState,
                    financeViewModel = financeViewModel,
                    modifier = contentModifier,
                )
            AppDestination.ACCOUNTS ->
                AccountsScreen(
                    state = financeState,
                    viewModel = financeViewModel,
                    onBack = { destination = AppDestination.MORE },
                    modifier = contentModifier,
                )
            AppDestination.TRANSFERS ->
                TransfersScreen(
                    state = financeState,
                    viewModel = financeViewModel,
                    onBack = { destination = AppDestination.MORE },
                    modifier = contentModifier,
                )
            AppDestination.VOICE_HABITS ->
                VoiceHabitsScreen(
                    state = financeState,
                    viewModel = financeViewModel,
                    onBack = { destination = AppDestination.MORE },
                    modifier = contentModifier,
                )
            AppDestination.LICENSE ->
                LicenseScreen(
                    onBack = { destination = AppDestination.MORE },
                    modifier = contentModifier,
                )
        }
    }

    if (showAddSheet) {
        QuickAddSheet(
            state = financeState,
            viewModel = financeViewModel,
            editing = editingTx,
            onDismiss = {
                showAddSheet = false
                editingTx = null
            },
            onCreateAccount = {
                showAddSheet = false
                editingTx = null
                destination = AppDestination.ACCOUNTS
            },
        )
    }
}

@Composable
private fun MainBottomBar(
    destination: AppDestination,
    onSelect: (AppDestination) -> Unit,
    onAddClick: () -> Unit,
) {
    val addCd = stringResource(R.string.nav_add)
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 4.dp,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    // Extra top padding so the raised center «+» circle is not clipped.
                    .padding(top = 18.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavSlot(
                    selected = destination == AppDestination.HOME,
                    onClick = { onSelect(AppDestination.HOME) },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = stringResource(R.string.nav_home),
                    modifier = Modifier.weight(1f),
                )
                BottomNavSlot(
                    selected = destination == AppDestination.OPERATIONS,
                    onClick = { onSelect(AppDestination.OPERATIONS) },
                    icon = {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
                    },
                    label = stringResource(R.string.nav_operations),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.weight(1f))
                BottomNavSlot(
                    selected = destination == AppDestination.GOALS,
                    onClick = { onSelect(AppDestination.GOALS) },
                    icon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                    label = stringResource(R.string.nav_goals),
                    modifier = Modifier.weight(1f),
                )
                BottomNavSlot(
                    selected =
                        destination == AppDestination.MORE ||
                            destination == AppDestination.ACCOUNTS ||
                            destination == AppDestination.TRANSFERS,
                    onClick = { onSelect(AppDestination.MORE) },
                    icon = { Icon(Icons.Filled.MoreHoriz, contentDescription = null) },
                    label = stringResource(R.string.nav_more),
                    modifier = Modifier.weight(1f),
                )
            }
            // Raised circular + in the center of the bar (not Scaffold FAB overlay).
            Surface(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-14).dp)
                        .size(56.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = addCd
                        }
                        .clickable(onClick = onAddClick),
                shape = CircleShape,
                color = FinanceColors.Teal,
                shadowElevation = 6.dp,
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = TealOnPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavSlot(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val tint =
        if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    Column(
        modifier =
            modifier
                .height(64.dp)
                .clickable(onClick = onClick)
                .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides tint,
            ) { icon() }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}
