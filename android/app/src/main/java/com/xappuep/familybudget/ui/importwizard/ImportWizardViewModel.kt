package com.xappuep.familybudget.ui.importwizard

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xappuep.familybudget.FamilyBudgetApp
import com.xappuep.familybudget.data.importdata.ImportPolicyException
import com.xappuep.familybudget.data.importdata.ImportPreview
import com.xappuep.familybudget.data.importdata.ImportTransferReport
import com.xappuep.familybudget.data.importdata.ImportWizardStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportWizardUiState(
    val step: ImportWizardStep = ImportWizardStep.PICK_FILE,
    val preview: ImportPreview? = null,
    val report: ImportTransferReport? = null,
    val errorRu: String? = null,
    val busy: Boolean = false,
    val testDbHasData: Boolean = false,
)

class ImportWizardViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val app = application as FamilyBudgetApp
    private val service = app.importWizardService

    private val _state = MutableStateFlow(ImportWizardUiState())
    val state: StateFlow<ImportWizardUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { refreshTestDbFlag() }
    }

    private suspend fun refreshTestDbFlag() {
        val has = service.hasExistingTestData()
        _state.update { it.copy(testDbHasData = has) }
    }

    fun onFilePicked(
        uri: Uri?,
        displayName: String?,
    ) {
        if (uri == null) {
            _state.update {
                it.copy(
                    step = ImportWizardStep.ERROR,
                    errorRu = "Файл не выбран.",
                    preview = null,
                    report = null,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    step = ImportWizardStep.VALIDATING,
                    busy = true,
                    errorRu = null,
                    report = null,
                    preview = null,
                )
            }
            val result =
                service.loadAndValidate(
                    getApplication<Application>().contentResolver,
                    uri,
                    displayName,
                )
            result.fold(
                onSuccess = { preview ->
                    _state.update {
                        it.copy(
                            step = ImportWizardStep.PREVIEW,
                            preview = preview,
                            busy = false,
                            errorRu = null,
                            testDbHasData = preview.targetHasExistingData,
                        )
                    }
                },
                onFailure = { e ->
                    val msg =
                        (e as? ImportPolicyException)?.messageRu
                            ?: e.message
                            ?: "Ошибка проверки файла."
                    _state.update {
                        it.copy(
                            step = ImportWizardStep.ERROR,
                            busy = false,
                            errorRu = msg,
                            preview = null,
                        )
                    }
                },
            )
        }
    }

    /** Keep synth DB; only drop current file session / UI. */
    fun onPickAnother() {
        viewModelScope.launch {
            service.clearFileSession()
            refreshTestDbFlag()
            _state.update {
                ImportWizardUiState(
                    step = ImportWizardStep.PICK_FILE,
                    testDbHasData = it.testDbHasData,
                )
            }
        }
    }

    fun onResetTestStorage() {
        viewModelScope.launch {
            service.resetTestStorage()
            _state.value = ImportWizardUiState(step = ImportWizardStep.PICK_FILE, testDbHasData = false)
        }
    }

    /** Leave wizard without wiping test DB. */
    fun onLeaveWizard(onDone: () -> Unit) {
        viewModelScope.launch {
            service.clearFileSession()
            _state.update {
                ImportWizardUiState(
                    step = ImportWizardStep.PICK_FILE,
                    testDbHasData = service.hasExistingTestData(),
                )
            }
            onDone()
        }
    }

    /** Cancel import confirmation / clear-habits — keep DB intact. */
    fun onCancelImportFlow() {
        viewModelScope.launch {
            service.clearFileSession()
            refreshTestDbFlag()
            _state.update {
                ImportWizardUiState(
                    step = ImportWizardStep.PICK_FILE,
                    testDbHasData = it.testDbHasData,
                )
            }
        }
    }

    fun onBackFromClearHabits() {
        _state.update { it.copy(step = ImportWizardStep.PREVIEW) }
    }

    fun onProceedFromPreview() {
        viewModelScope.launch {
            if (service.needsClearHabitsConfirmation()) {
                _state.update { it.copy(step = ImportWizardStep.CONFIRM_CLEAR_HABITS) }
            } else {
                _state.update { it.copy(step = ImportWizardStep.CONFIRM_IMPORT) }
            }
        }
    }

    fun onConfirmClearHabits() {
        val fp = _state.value.preview?.contentFingerprint ?: return
        if (!service.markClearHabitsConfirmed(fp)) {
            _state.update {
                it.copy(
                    step = ImportWizardStep.ERROR,
                    errorRu = "Подтверждение очистки словаря устарело. Выберите файл снова.",
                )
            }
            return
        }
        _state.update { it.copy(step = ImportWizardStep.CONFIRM_IMPORT) }
    }

    fun onConfirmImport() {
        val preview = _state.value.preview ?: return
        if (_state.value.busy || service.isImportInProgress()) return
        viewModelScope.launch {
            if (!service.markImportConfirmed(preview.contentFingerprint)) {
                _state.update {
                    it.copy(
                        step = ImportWizardStep.ERROR,
                        errorRu = "Подтверждение устарело. Выберите файл снова.",
                    )
                }
                return@launch
            }
            _state.update { it.copy(step = ImportWizardStep.IMPORTING, busy = true) }
            val report = service.executeConfirmedImport()
            refreshTestDbFlag()
            _state.update {
                it.copy(
                    step = ImportWizardStep.REPORT,
                    report = report,
                    busy = false,
                    errorRu = if (report.overallSuccess) null else report.messageRu,
                )
            }
        }
    }

    // Do NOT dispose app-scoped synth on ViewModel clear.
}
