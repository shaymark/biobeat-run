package com.biobeat.run

import com.biobeat.run.data.RemoteWorkout
import com.biobeat.run.data.mergeRestoredWorkouts
import com.biobeat.run.data.toCompletedWorkout
import com.biobeat.run.domain.AuthValidation
import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.PlanAdherence
import com.biobeat.run.domain.WorkoutKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AuthAndRestoreTest {
    @Test
    fun corporateEmailValidationAcceptsBiobeatAddresses() {
        assertTrue(AuthValidation.isCorporateEmail("shay@bio-beat.com"))
        assertTrue(AuthValidation.isCorporateEmail("  SHAY.M@BIO-BEAT.COM  "))
        assertEquals("shay.m@bio-beat.com", AuthValidation.normalizeEmail("  SHAY.M@BIO-BEAT.COM  "))
        assertEquals(null, AuthValidation.emailErrorHe("shay@bio-beat.com"))
    }

    @Test
    fun corporateEmailValidationRejectsOtherDomainsAndIncompleteAddresses() {
        assertFalse(AuthValidation.isCorporateEmail("user@gmail.com"))
        assertFalse(AuthValidation.isCorporateEmail("user@mybio-beat.com"))
        assertFalse(AuthValidation.isCorporateEmail("user@bio-beat.co.il"))
        assertFalse(AuthValidation.isCorporateEmail(""))
        assertFalse(AuthValidation.isCorporateEmail("   "))
        assertFalse(AuthValidation.isCorporateEmail("@bio-beat.com"))
        assertFalse(AuthValidation.isCorporateEmail("@gmail.com"))
        assertTrue(AuthValidation.emailErrorHe("user@gmail.com")!!.contains("@bio-beat.com"))
    }

    @Test
    fun otpMustBeExactlySixDigits() {
        assertTrue(AuthValidation.isOtpCode("123456"))
        assertTrue(AuthValidation.isOtpCode("000000"))
        assertFalse(AuthValidation.isOtpCode(""))
        assertFalse(AuthValidation.isOtpCode("12345"))
        assertFalse(AuthValidation.isOtpCode("1234567"))
        assertFalse(AuthValidation.isOtpCode("12 456"))
        assertFalse(AuthValidation.isOtpCode("abcdef"))
        assertEquals("123456", AuthValidation.normalizeOtp("12a34b56c78"))
        assertEquals(null, AuthValidation.otpErrorHe("654321"))
        assertNotNull(AuthValidation.otpErrorHe("123"))
    }

    @Test
    fun returningUserWorkoutRestoreDeduplicatesByIdAndKeepsLocalHistory() {
        val local = listOf(
            sampleWorkout(id = "local-1", definitionId = "w1d1", meters = 1200.0, remoteId = null, startedAtMs = 3_000),
            sampleWorkout(id = "local-only", definitionId = "free-run", meters = 400.0, remoteId = null, startedAtMs = 4_000),
        )
        val restored = listOf(
            RemoteWorkout(
                id = "server-1",
                localId = "local-1",
                planWorkoutId = "w1d1",
                title = "יום 1",
                kind = "PLAN",
                startedAt = "2026-12-21T18:20:20.021Z",
                endedAt = "2026-12-21T18:21:52.578Z",
                totalDurationSec = 92,
                totalDistanceMeters = 1200.0,
                runDistanceMeters = 800.0,
                walkDistanceMeters = 400.0,
                runDurationSec = 45,
                walkDurationSec = 44,
                isIndoor = false,
                week = 1,
                day = 1,
            ).toCompletedWorkout()!!,
            RemoteWorkout(
                id = "server-2",
                localId = "restored-2",
                planWorkoutId = "w1d2",
                titleHe = "יום 2",
                kind = "PLAN",
                startedAtMs = 2_000,
                endedAtMs = 5_000,
                durationSec = 1800,
                totalDistanceMeters = 3000.0,
                runDistanceMeters = 2100.0,
                walkDistanceMeters = 900.0,
                runDurationSec = 1200,
                walkDurationSec = 600,
                outdoor = true,
                week = 1,
                day = 2,
            ).toCompletedWorkout()!!,
        )

        val merged = mergeRestoredWorkouts(local, restored)
        assertEquals(3, merged.size)
        assertEquals(1, merged.count { it.id == "local-1" || it.remoteId == "server-1" })
        assertTrue(merged.any { it.id == "local-only" })
        assertTrue(merged.any { it.id == "restored-2" && it.remoteId == "server-2" })
        assertEquals("server-1", merged.first { it.id == "local-1" }.remoteId)
        assertEquals(4600.0, merged.sumOf { it.totalDistanceMeters })
        assertEquals(2, PlanAdherence.planWorkoutsCompleted(merged))
        assertEquals(15, PlanAdherence.planAdherencePct(merged))
    }

    @Test
    fun reinstallRestoreRebuildsHistoryFromServerWorkouts() {
        val restored = listOf(
            RemoteWorkout(
                id = "server-a",
                localId = "a",
                planWorkoutId = "w1d1",
                title = "יום 1 — אימון משותף",
                kind = "PLAN",
                startedAtMs = 10,
                endedAtMs = 20,
                totalDistanceMeters = 2000.0,
                week = 1,
                day = 1,
            ).toCompletedWorkout()!!,
            RemoteWorkout(
                id = "server-a",
                localId = "a",
                planWorkoutId = "w1d1",
                title = "יום 1 — אימון משותף",
                kind = "PLAN",
                startedAtMs = 10,
                endedAtMs = 20,
                totalDistanceMeters = 2000.0,
            ).toCompletedWorkout()!!,
        )
        val merged = mergeRestoredWorkouts(emptyList(), restored)
        assertEquals(1, merged.size)
        assertEquals("a", merged.single().id)
        assertEquals("w1d1", merged.single().definitionId)
        assertEquals(2000.0, merged.single().totalDistanceMeters)
        assertEquals(7, PlanAdherence.planAdherencePct(merged))
    }

    private fun sampleWorkout(
        id: String,
        definitionId: String,
        meters: Double,
        remoteId: String?,
        startedAtMs: Long,
    ) = CompletedWorkout(
        id = id,
        definitionId = definitionId,
        titleHe = definitionId,
        kind = if (definitionId.startsWith("w")) WorkoutKind.PLAN else WorkoutKind.FREE_RUN,
        startedAtMs = startedAtMs,
        endedAtMs = startedAtMs + 1_000,
        durationSec = 60,
        totalDistanceMeters = meters,
        runDistanceMeters = meters,
        walkDistanceMeters = 0.0,
        runDurationSec = 60,
        walkDurationSec = 0,
        outdoor = true,
        remoteId = remoteId,
        synced = remoteId != null,
    )
}
