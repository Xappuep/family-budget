package com.xappuep.familybudget.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.xappuep.familybudget.R
import com.xappuep.familybudget.StorageUiStatus
import com.xappuep.familybudget.data.preferences.ThemeMode
import com.xappuep.familybudget.ui.navigation.AppDestination
import com.xappuep.familybudget.ui.screens.GoalsScreen
import com.xappuep.familybudget.ui.screens.HomeScreen
import com.xappuep.familybudget.ui.screens.ImportWizardScreen
import com.xappuep.familybudget.ui.screens.LicensesScreen
import com.xappuep.familybudget.ui.screens.MoreScreen
import com.xappuep.familybudget.ui.screens.OperationsScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyBudgetAppShell(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    storageStatus: StorageUiStatus,
    onRetryStorage: () -> Unit,
) {
    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showImport) {
        showImport = false
    }
    BackHandler(enabled = !showImport && showLicenses) {
        showLicenses = false
    }
    BackHandler(enabled = !showImport && !showLicenses && showAddDialog) {
        showAddDialog = false
    }
    BackHandler(
        enabled = !showImport && !showLicenses && !showAddDialog && destination != AppDestination.HOME,
    ) {
        destination = AppDestination.HOME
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
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.nav_add),
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = destination == AppDestination.HOME,
                    onClick = { destination = AppDestination.HOME },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_home)) },
                )
                NavigationBarItem(
                    selected = destination == AppDestination.OPERATIONS,
                    onClick = { destination = AppDestination.OPERATIONS },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_operations)) },
                )
                NavigationBarItem(
                    selected = destination == AppDestination.GOALS,
                    onClick = { destination = AppDestination.GOALS },
                    icon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_goals)) },
                )
                NavigationBarItem(
                    selected = destination == AppDestination.MORE,
                    onClick = { destination = AppDestination.MORE },
                    icon = { Icon(Icons.Filled.MoreHoriz, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_more)) },
                )
            }
        },
    ) { padding ->
        val contentModifier = Modifier.padding(padding)
        when (destination) {
            AppDestination.HOME -> HomeScreen(modifier = contentModifier)
            AppDestination.OPERATIONS -> OperationsScreen(modifier = contentModifier)
            AppDestination.GOALS -> GoalsScreen(modifier = contentModifier)
            AppDestination.MORE ->
                MoreScreen(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onOpenLicenses = { showLicenses = true },
                    onOpenImport = { showImport = true },
                    storageStatus = storageStatus,
                    onRetryStorage = onRetryStorage,
                    modifier = contentModifier,
                )
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.add_sheet_title)) },
            text = { Text(stringResource(R.string.add_sheet_body)) },
            confirmButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.add_sheet_close))
                }
            },
        )
    }
}
