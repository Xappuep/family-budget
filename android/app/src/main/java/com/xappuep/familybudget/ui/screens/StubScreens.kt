package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.R

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.scaffold_notice),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlaceholderCard(title = stringResource(R.string.home_balances))
        PlaceholderCard(title = stringResource(R.string.home_income))
        PlaceholderCard(title = stringResource(R.string.home_expense))
        PlaceholderCard(title = stringResource(R.string.home_accounts))
        PlaceholderCard(title = stringResource(R.string.home_recent))
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun OperationsScreen(modifier: Modifier = Modifier) {
    StubMessage(text = stringResource(R.string.stub_operations), modifier = modifier)
}

@Composable
fun GoalsScreen(modifier: Modifier = Modifier) {
    StubMessage(text = stringResource(R.string.stub_goals), modifier = modifier)
}

@Composable
private fun PlaceholderCard(title: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.placeholder_dash),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.scaffold_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StubMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = stringResource(R.string.scaffold_notice),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
