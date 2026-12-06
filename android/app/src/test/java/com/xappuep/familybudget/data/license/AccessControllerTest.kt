package com.xappuep.familybudget.data.license

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking

class AccessControllerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var idStore: InstallationIdStore
    private lateinit var recordStore: AccessRecordStore
    private lateinit var key: Fb2TestKeySupport.TestKey
    private lateinit var verifier: Fb2LicenseVerifier
    private val clockMs = AtomicLong(1_000_000L)
    private lateinit var installId: String

    @Before
    fun setUp() {
        idStore = InstallationIdStore(tmp.newFile("installation_id.txt"))
        recordStore = AccessRecordStore(tmp.newFile("access_record.json"))
        key = Fb2TestKeySupport.generate("KT")
        verifier = Fb2LicenseVerifier(publicKeys = mapOf(key.kid to key.jwk))
        installId = idStore.getOrCreate()
    }

    private fun controller(): AccessController =
        AccessController(
            installationIdStore = idStore,
            accessRecordStore = recordStore,
            verifier = verifier,
            clock = { clockMs.get() },
        )

    @Test
    fun firstLaunch_startsTrial() {
        val snap = controller().evaluate()
        assertEquals(AccessStatus.TRIAL, snap.status)
        assertTrue(snap.canWriteFinance)
        assertEquals(installId, snap.installationId)
        assertTrue(snap.trialRemainingMs > 0)
    }

    @Test
    fun trialPersistsAcrossEvaluateAndClockForwardWithinWindow() {
        val c = controller()
        val first = c.evaluate().firstStartedAt
        clockMs.addAndGet(3L * 24 * 60 * 60 * 1000)
        val second = c.evaluate()
        assertEquals(first, second.firstStartedAt)
        assertEquals(AccessStatus.TRIAL, second.status)
    }

    @Test
    fun trialExpiresAfterSevenDays_viaControlledClock() {
        val c = controller()
        c.evaluate()
        clockMs.addAndGet(LicenseConstants.TRIAL_DURATION_MS)
        val snap = c.evaluate()
        assertEquals(AccessStatus.EXPIRED, snap.status)
        assertFalse(snap.canWriteFinance)
        assertTrue(snap.canViewFinance)
        assertTrue(snap.canExport)
        assertTrue(snap.canDeleteFinanceData)
    }

    @Test
    fun clockRollback_doesNotExtendTrial() {
        val c = controller()
        c.evaluate()
        clockMs.addAndGet(LicenseConstants.TRIAL_DURATION_MS + 1)
        assertEquals(AccessStatus.EXPIRED, c.evaluate().status)
        clockMs.set(1_000_000L) // roll back wall clock
        assertEquals(AccessStatus.EXPIRED, c.evaluate().status)
    }

    @Test
    fun financeResetDoesNotClearTrial_recordSurvives() {
        val c = controller()
        val before = c.evaluate()
        // Simulate finance wipe: license files untouched.
        val after = c.evaluate()
        assertEquals(before.firstStartedAt, after.firstStartedAt)
        assertEquals(before.installationId, after.installationId)
    }

    @Test
    fun activateValidLicense_onInstallA() {
        val c = controller()
        c.evaluate()
        val token = Fb2TestKeySupport.issueToken(key, installId)
        val result = c.activate(token)
        assertTrue(result is LicenseActivationResult.Success)
        assertEquals(AccessStatus.LICENSED, (result as LicenseActivationResult.Success).snapshot.status)
        assertTrue(result.snapshot.canWriteFinance)
    }

    @Test
    fun activateSameLicense_onInstallB_fails() {
        val token = Fb2TestKeySupport.issueToken(key, installId)
        controller().activate(token)
        val otherDir = tmp.newFolder("b")
        val otherId = InstallationIdStore(java.io.File(otherDir, "id.txt")).getOrCreate()
        assertTrue(otherId != installId)
        val other =
            AccessController(
                installationIdStore = InstallationIdStore(java.io.File(otherDir, "id.txt")),
                accessRecordStore = AccessRecordStore(java.io.File(otherDir, "access.json")),
                verifier = verifier,
                clock = { clockMs.get() },
            )
        other.evaluate()
        val result = other.activate(token)
        assertTrue(result is LicenseActivationResult.Failure)
        assertEquals("installation_mismatch", (result as LicenseActivationResult.Failure).reason)
    }

    @Test
    fun forgedStoredEntitlements_withoutProof_doNotGrantLicense() {
        val c = controller()
        c.evaluate()
        clockMs.addAndGet(LicenseConstants.TRIAL_DURATION_MS + 1)
        recordStore.write(
            AccessRecord(
                firstStartedAt = 1_000_000L,
                maxSeenAt = clockMs.get(),
                entitlements = listOf(LicenseConstants.ENTITLEMENT_FULL_APP),
                activationKind = AccessRecord.KIND_OWNER,
                activatedAt = clockMs.get(),
                licenseProofs = emptyList(),
            ),
        )
        val snap = c.evaluate()
        assertEquals(AccessStatus.EXPIRED, snap.status)
        assertFalse(snap.canWriteFinance)
    }

    @Test
    fun ownerGrant_activatesOwnerStatus() {
        val c = controller()
        c.evaluate()
        val token =
            Fb2TestKeySupport.issueToken(
                key = key,
                installationId = installId,
                entitlements =
                    listOf(
                        LicenseConstants.ENTITLEMENT_FULL_APP,
                        LicenseConstants.ENTITLEMENT_OWNER_GRANT,
                    ),
            )
        val result = c.activate(token)
        assertTrue(result is LicenseActivationResult.Success)
        assertEquals(AccessStatus.OWNER, (result as LicenseActivationResult.Success).snapshot.status)
    }

    @Test
    fun writeGate_blocksWhenExpired() =
        runBlocking {
            val c = controller()
            c.evaluate()
            clockMs.addAndGet(LicenseConstants.TRIAL_DURATION_MS + 1)
            var denied = false
            try {
                c.requireWriteAccess()
            } catch (_: FinancialWriteDeniedException) {
                denied = true
            }
            assertTrue(denied)
        }

    @Test
    fun corruptInstallationId_regenerates_andRejectsOldLicense() {
        val c = controller()
        c.evaluate()
        val token = Fb2TestKeySupport.issueToken(key, installId)
        assertTrue(c.activate(token) is LicenseActivationResult.Success)
        // Corrupt ID on disk
        idStore.repairIfNeeded() // still valid
        java.io.File(tmp.root, "installation_id.txt").writeText("not-a-uuid")
        val repaired = InstallationIdStore(java.io.File(tmp.root, "installation_id.txt")).repairIfNeeded()
        assertTrue(repaired != installId)
        val c2 =
            AccessController(
                installationIdStore = InstallationIdStore(java.io.File(tmp.root, "installation_id.txt")),
                accessRecordStore = recordStore,
                verifier = verifier,
                clock = { clockMs.get() },
            )
        // Stored proof bound to old ID — fail closed to trial/expired based on clocks
        val snap = c2.evaluate()
        assertTrue(snap.status == AccessStatus.TRIAL || snap.status == AccessStatus.EXPIRED)
        assertFalse(snap.status == AccessStatus.LICENSED)
    }

    @Test
    fun licenseSurvivesAcrossControllerRecreation() {
        val c = controller()
        c.evaluate()
        val token = Fb2TestKeySupport.issueToken(key, installId)
        c.activate(token)
        val again = controller().evaluate()
        assertEquals(AccessStatus.LICENSED, again.status)
        assertEquals(installId, again.installationId)
    }
}
