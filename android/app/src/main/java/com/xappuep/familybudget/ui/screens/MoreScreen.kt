package com.xappuep.familybudget.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.BuildConfig
import com.xappuep.familybudget.R
import com.xappuep.familybudget.StorageUiStatus
import com.xappuep.familybudget.data.preferences.ThemeMode

@Composable
fun MoreScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenImport: () -> Unit,
    storageStatus: StorageUiStatus,
    onRetryStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.more_settings),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.more_theme),
            style = MaterialTheme.typography.titleMedium,
        )
        Column(modifier = Modifier.selectableGroup()) {
            ThemeOption(
                label = stringResource(R.string.theme_system),
                selected = themeMode == ThemeMode.SYSTEM,
                onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
            )
            ThemeOption(
                label = stringResource(R.string.theme_light),
                selected = themeMode == ThemeMode.LIGHT,
                onClick = { onThemeModeChange(ThemeMode.LIGHT) },
            )
            ThemeOption(
                label = stringResource(R.string.theme_dark),
                selected = themeMode == ThemeMode.DARK,
                onClick = { onThemeModeChange(ThemeMode.DARK) },
            )
        }
        HorizontalDivider()
        Text(
            text = stringResource(R.string.storage_section),
            style = MaterialTheme.typography.titleMedium,
        )
        when (storageStatus) {
            StorageUiStatus.Initializing ->
                Text(
                    text = stringResource(R.string.storage_initializing),
                    style = MaterialTheme.typography.bodyMedium,
                )
            is StorageUiStatus.Ready ->
                Text(
                    text =
                        stringResource(
                            R.string.storage_ready,
                            storageStatus.cipherVersion.ifBlank { "—" },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            is StorageUiStatus.Unavailable -> {
                Text(
                    text = storageStatus.messageRu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onRetryStorage) {
                    Text(stringResource(R.string.storage_retry))
                }
            }
        }
        if (BuildConfig.DEBUG) {
            val context = LocalContext.current
            Text(
                text = "Проверка защищённого хранилища",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text =
                    "Debug-раздел самопроверки SQLCipher/Keystore. В Release этот раздел отсутствует.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    val intent =
                        Intent().setClassName(
                            context.packageName,
                            "com.xappuep.familybudget.debug.SecureStorageDiagnosticsActivity",
                        )
                    context.startActivity(intent)
                },
            ) {
                Text("Открыть проверку защищённого хранилища")
            }
        }
        HorizontalDivider()
        Text(
            text = stringResource(R.string.more_import),
            style = MaterialTheme.typography.titleMedium,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenImport)
                    .padding(vertical = 12.dp),
        )
        Text(
            text = stringResource(R.string.import_wizard_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider()
        Text(
            text = stringResource(R.string.more_licenses),
            style = MaterialTheme.typography.titleMedium,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLicenses)
                    .padding(vertical = 12.dp),
        )
        HorizontalDivider()
        Text(
            text = stringResource(R.string.more_about),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text =
                stringResource(
                    R.string.about_version,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.scaffold_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ThemeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.RadioButton,
                )
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
