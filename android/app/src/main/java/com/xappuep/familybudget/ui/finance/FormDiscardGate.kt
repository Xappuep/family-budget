package com.xappuep.familybudget.ui.finance

/**
 * Pure gate for FormEditorSheet close / discard confirm.
 * Keeps the draft alive until exit is confirmed or save succeeds.
 */
enum class FormCloseDecision {
    /** Sheet stays; no dialog. */
    Stay,

    /** Show discard dialog; sheet must remain composed and Expanded. */
    ShowDiscardConfirm,

    /** Parent may remove the sheet from composition. */
    Dismiss,
}

object FormDiscardGate {
    /**
     * User requested close (Cancel, Back, swipe-to-hide attempt).
     * When dirty, only show confirm — never dismiss yet.
     */
    fun onCloseRequested(isDraftDirty: Boolean): FormCloseDecision =
        if (isDraftDirty) FormCloseDecision.ShowDiscardConfirm else FormCloseDecision.Dismiss

    /**
     * Whether SheetValue.Hidden transition may proceed.
     * Rejecting Hidden while dirty prevents ModalBottomSheet from destroying the draft
     * before the user answers the discard dialog.
     */
    fun allowSheetHide(
        isDraftDirty: Boolean,
        exitConfirmed: Boolean,
    ): Boolean = !isDraftDirty || exitConfirmed

    /** «Продолжить редактирование» — close dialog only; draft untouched. */
    fun onContinueEditing(): FormCloseDecision = FormCloseDecision.Stay

    /** «Выйти без сохранения» — discard draft and dismiss. */
    fun onConfirmExitWithoutSave(): FormCloseDecision = FormCloseDecision.Dismiss
}
