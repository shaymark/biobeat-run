package com.biobeat.run

import com.biobeat.run.platform.AnnouncementDucking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnnouncementDuckingTest {
    private var acquires = 0
    private var releases = 0
    private val ducking = AnnouncementDucking(
        acquire = { acquires++ },
        release = { releases++ },
    )

    @Test
    fun acquiresDuckingWhenFirstAnnouncementStarts() {
        assertFalse(ducking.isDucking)
        ducking.begin()
        assertEquals(1, acquires)
        assertEquals(0, releases)
        assertTrue(ducking.isDucking)
    }

    @Test
    fun keepsDuckingAcrossQueuedAndOverlappingAnnouncements() {
        // Phase announcement: speech followed immediately by a beep.
        val speech = ducking.begin()
        val beep = ducking.begin()
        // Another queued utterance (e.g. "Halfway there!") before the first finished.
        val queued = ducking.begin()
        assertEquals(1, acquires)
        assertEquals(3, ducking.activeCount)

        ducking.end(beep)
        assertEquals(0, releases)
        ducking.end(speech)
        assertEquals(0, releases)
        assertTrue(ducking.isDucking)

        ducking.end(queued)
        assertEquals(1, releases)
        assertFalse(ducking.isDucking)
        assertEquals(0, ducking.activeCount)
    }

    @Test
    fun releasesOnlyAfterFinalUtteranceEndsOnDoneErrorOrStop() {
        val a = ducking.begin()
        val b = ducking.begin()
        val c = ducking.begin()
        ducking.end(a) // onDone
        ducking.end(b) // onError
        assertEquals(0, releases)
        ducking.end(c) // onStop
        assertEquals(1, releases)
    }

    @Test
    fun duplicateCompletionCallbacksNeverReleaseTwiceOrEarly() {
        val a = ducking.begin()
        val b = ducking.begin()
        ducking.end(a)
        ducking.end(a) // e.g. onDone then onStop for the same utterance
        ducking.end(a)
        assertEquals(0, releases)
        assertEquals(1, ducking.activeCount)
        ducking.end(b)
        assertEquals(1, releases)
        ducking.end(b)
        assertEquals(1, releases)
    }

    @Test
    fun endAllReleasesDuckingOnStopOrShutdownAndIsIdempotent() {
        val a = ducking.begin()
        ducking.begin()
        ducking.endAll()
        assertEquals(1, releases)
        assertFalse(ducking.isDucking)
        ducking.endAll()
        ducking.end(a)
        assertEquals(1, releases)
    }

    @Test
    fun endAllWithoutActiveCuesDoesNothing() {
        ducking.endAll()
        assertEquals(0, acquires)
        assertEquals(0, releases)
    }

    @Test
    fun duckingIsReacquiredForTheNextAnnouncement() {
        val a = ducking.begin()
        ducking.end(a)
        val b = ducking.begin()
        assertEquals(2, acquires)
        assertEquals(1, releases)
        ducking.end(b)
        assertEquals(2, releases)
    }

    @Test
    fun tokensAreUniqueSoLateCallbacksCannotEndANewerCue() {
        val first = ducking.begin()
        ducking.endAll()
        val second = ducking.begin()
        assertTrue(first != second)
        ducking.end(first) // stale timeout from the previous workout
        assertTrue(ducking.isDucking)
        ducking.end(second)
        assertEquals(2, releases)
    }

    @Test
    fun platformFailuresInAcquireOrReleaseDoNotBreakTracking() {
        var released = 0
        val flaky = AnnouncementDucking(
            acquire = { throw IllegalStateException("focus denied") },
            release = { released++; throw IllegalStateException("abandon failed") },
        )
        val t = flaky.begin()
        assertTrue(flaky.isDucking)
        flaky.end(t)
        assertEquals(1, released)
        assertFalse(flaky.isDucking)
    }

    @Test
    fun speechFallbackTimeoutIsBoundedAndGrowsWithTextLength() {
        assertEquals(6_000L, AnnouncementDucking.speechTimeoutMs(""))
        val short = AnnouncementDucking.speechTimeoutMs("Run! 2 minutes easy pace.")
        val long = AnnouncementDucking.speechTimeoutMs("Run! 2 minutes easy pace. ".repeat(4))
        assertTrue(short >= 6_000L)
        assertTrue(long > short)
        assertEquals(45_000L, AnnouncementDucking.speechTimeoutMs("x".repeat(5_000)))
        assertTrue(AnnouncementDucking.BEEP_HOLD_MS in 181L..2_000L)
    }
}
