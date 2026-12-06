package com.xappuep.familybudget.ui.finance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.ui.theme.FinanceColors
import com.xappuep.familybudget.ui.theme.TealOnPrimary
import com.xappuep.familybudget.ui.theme.TealPrimary
import kotlinx.coroutines.launch

/**
 * Modal editor: scrollable fields + sticky Cancel/Save bar above IME and nav bar.
 *
 * Scroll stability: bottom overscroll is consumed so ModalBottomSheet nested-scroll
 * dismiss does not fight verticalScroll (jitter at end of form).
 *
 * Discard: SheetValue.Hidden is rejected while dirty until the user confirms exit,
 * so «Продолжить редактирование» restores the same composed draft.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormEditorSheet(
    title: String,
    onDismissRequest: () -> Unit,
    onSave: () -> Unit,
    saveEnabled: Boolean = true,
    saveLabel: String = "Сохранить",
    cancelLabel: String = "Отмена",
    isDraftDirty: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var confirmDiscard by remember { mutableStateOf(false) }
    var exitConfirmed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sheetState =
        rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { newValue ->
                if (newValue == SheetValue.Hidden) {
                    FormDiscardGate.allowSheetHide(isDraftDirty, exitConfirmed).also { allowed ->
                        if (!allowed) {
                            confirmDiscard = true
                        }
                    }
                } else {
                    true
                }
            },
        )
    val scrollState = rememberScrollState()
    // Consume leftover upward overscroll so the sheet does not bounce when the
    // form is already scrolled to the last field (nestedScroll → sheet conflict).
    val bottomOverscrollGuard =
        remember {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset =
                    if (available.y < 0f) Offset(x = 0f, y = available.y) else Offset.Zero
            }
        }

    fun requestClose() {
        when (FormDiscardGate.onCloseRequested(isDraftDirty)) {
            FormCloseDecision.ShowDiscardConfirm -> confirmDiscard = true
            FormCloseDecision.Dismiss -> {
                exitConfirmed = true
                scope.launch {
                    sheetState.hide()
                    onDismissRequest()
                }
            }
            FormCloseDecision.Stay -> Unit
        }
    }

    fun confirmExitWithoutSave() {
        confirmDiscard = false
        exitConfirmed = true
        scope.launch {
            sheetState.hide()
            onDismissRequest()
        }
    }

    BackHandler {
        requestClose()
    }

    ModalBottomSheet(
        onDismissRequest = {
            // Gesture/system path: confirmValueChange already blocked Hidden when dirty
            // and opened the dialog. Only propagate when hide was allowed.
            if (FormDiscardGate.allowSheetHide(isDraftDirty, exitConfirmed)) {
                onDismissRequest()
            } else {
                confirmDiscard = true
            }
        },
        sheetState = sheetState,
        // Sheet already applies nav insets; avoid double padding that resizes with IME.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = FinanceColors.cardBg(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .imePadding()
                    .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth()
                        .nestedScroll(bottomOverscrollGuard)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
            FormStickyActions(
                cancelLabel = cancelLabel,
                saveLabel = saveLabel,
                saveEnabled = saveEnabled,
                onCancel = { requestClose() },
                onSave = onSave,
            )
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = {
                // Dismiss dialog only — keep draft and sheet.
                confirmDiscard = false
            },
            containerColor = FinanceColors.cardBg(),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Отменить изменения?") },
            text = { Text("Несохранённые данные будут потеряны.") },
            confirmButton = {
                TextButton(
                    onClick = { confirmExitWithoutSave() },
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) { Text("Выйти без сохранения") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        // Close warning only; FormDiscardGate keeps draft.
                        confirmDiscard = false
                        FormDiscardGate.onContinueEditing()
                    },
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = TealPrimary,
                        ),
                ) { Text("Продолжить редактирование") }
            },
        )
    }
}

@Composable
fun FormStickyActions(
    onCancel: () -> Unit,
    onSave: () -> Unit,
    saveEnabled: Boolean = true,
    cancelLabel: String = "Отмена",
    saveLabel: String = "Сохранить",
) {
    Surface(tonalElevation = 2.dp, shadowElevation = 4.dp, color = FinanceColors.cardBg()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                ) {
                    Text(cancelLabel)
                }
                Button(
                    onClick = onSave,
                    enabled = saveEnabled,
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = TealPrimary,
                            contentColor = TealOnPrimary,
                        ),
                ) {
                    Text(saveLabel)
                }
            }
        }
    }
}
