package com.biobeat.run.platform

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Reference-counts overlapping voice announcements and audio cues so that background
 * music is ducked from the first cue that starts until the LAST active cue finishes.
 *
 * Platform code supplies [acquire] (request transient-may-duck audio focus on Android /
 * activate the ducking audio session on iOS) and [release] (abandon focus / deactivate the
 * session with notify-others). [acquire] runs exactly once when the active count goes
 * 0 -> 1, and [release] runs exactly once when it returns to 0, so focus is never abandoned
 * while speech is still playing and is never leaked after the last announcement ends.
 *
 * Each cue gets a token from [begin]. [end] is idempotent per token, so a duplicate
 * completion callback (for example onDone followed by onStop) can never release twice.
 */
@OptIn(ExperimentalAtomicApi::class)
class AnnouncementDucking(
    private val acquire: () -> Unit,
    private val release: () -> Unit,
) {
    private val lock = AtomicInt(0)
    private val nextToken = AtomicLong(1L)
    private val activeTokens = HashSet<Long>()
    private var acquired = false

    /** Number of cues currently holding the duck. */
    val activeCount: Int
        get() = withLock { activeTokens.size }

    /** True while ducking is held (between the first [begin] and the last [end]). */
    val isDucking: Boolean
        get() = withLock { acquired }

    /** Marks a cue as started. Returns the token that must be passed to [end]. */
    fun begin(): Long = withLock {
        val token = nextToken.fetchAndAdd(1L)
        activeTokens.add(token)
        if (!acquired) {
            acquired = true
            runCatching { acquire() }
        }
        token
    }

    /** Marks the cue with [token] as finished, failed or stopped. Safe to call more than once. */
    fun end(token: Long) = withLock {
        if (!activeTokens.remove(token)) return@withLock
        if (activeTokens.isEmpty() && acquired) {
            acquired = false
            runCatching { release() }
        }
    }

    /** Ends every active cue at once (stop / shutdown) and releases ducking if held. */
    fun endAll() = withLock {
        activeTokens.clear()
        if (acquired) {
            acquired = false
            runCatching { release() }
        }
    }

    private inline fun <T> withLock(block: () -> T): T {
        while (!lock.compareAndSet(0, 1)) { /* spin: critical sections are tiny */ }
        try {
            return block()
        } finally {
            lock.store(0)
        }
    }

    companion object {
        /** How long an Android/iOS beep cue keeps the duck (tone is ~180 ms). */
        const val BEEP_HOLD_MS: Long = 600L

        /**
         * Safety timeout for a spoken utterance in case the engine never reports completion.
         * Generous: roughly 110 ms per character plus 3 s of startup slack, clamped to 6..45 s.
         */
        fun speechTimeoutMs(text: String): Long =
            (3_000L + text.length * 110L).coerceIn(6_000L, 45_000L)
    }
}
