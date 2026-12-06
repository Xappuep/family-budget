package com.xappuep.familybudget.ui.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormDiscardGateTest {
    @Test
    fun cleanDraft_closeDismissesImmediately() {
        assertEquals(
            FormCloseDecision.Dismiss,
            FormDiscardGate.onCloseRequested(isDraftDirty = false),
        )
    }

    @Test
    fun dirtyDraft_closeShowsConfirm_doesNotDismiss() {
        assertEquals(
            FormCloseDecision.ShowDiscardConfirm,
            FormDiscardGate.onCloseRequested(isDraftDirty = true),
        )
    }

    @Test
    fun dirtyDraft_sheetHideRejectedUntilExitConfirmed() {
        assertFalse(FormDiscardGate.allowSheetHide(isDraftDirty = true, exitConfirmed = false))
        assertTrue(FormDiscardGate.allowSheetHide(isDraftDirty = true, exitConfirmed = true))
    }

    @Test
    fun cleanDraft_sheetHideAlwaysAllowed() {
        assertTrue(FormDiscardGate.allowSheetHide(isDraftDirty = false, exitConfirmed = false))
        assertTrue(FormDiscardGate.allowSheetHide(isDraftDirty = false, exitConfirmed = true))
    }

    @Test
    fun continueEditing_keepsDraft_doesNotDismiss() {
        assertEquals(FormCloseDecision.Stay, FormDiscardGate.onContinueEditing())
    }

    @Test
    fun confirmExitWithoutSave_dismissesAndDropsDraft() {
        assertEquals(FormCloseDecision.Dismiss, FormDiscardGate.onConfirmExitWithoutSave())
    }

    @Test
    fun swipeBackCancel_sameGate_dirtyPreservedUntilConfirm() {
        // Cancel button, system Back, and swipe-hide all go through onCloseRequested.
        val afterCancel = FormDiscardGate.onCloseRequested(isDraftDirty = true)
        assertEquals(FormCloseDecision.ShowDiscardConfirm, afterCancel)
        // «Продолжить редактирование» — sheet stays Expanded; draft fields remain in Compose state.
        assertEquals(FormCloseDecision.Stay, FormDiscardGate.onContinueEditing())
        assertFalse(FormDiscardGate.allowSheetHide(isDraftDirty = true, exitConfirmed = false))
        // Only confirmed exit allows Hidden and parent dismiss (no DB write on this path).
        assertEquals(FormCloseDecision.Dismiss, FormDiscardGate.onConfirmExitWithoutSave())
        assertTrue(FormDiscardGate.allowSheetHide(isDraftDirty = true, exitConfirmed = true))
    }
}
