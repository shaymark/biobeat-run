package com.biobeat.run.workout

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.concurrent.Volatile

/**
 * Application-level workout session. The coroutine scope is owned here, not by
 * Compose / MainActivity, so screen-off or UI disposal cannot cancel an active run.
 */
object AppWorkoutHolder {
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var instance: WorkoutRuntime? = null

    @Volatile
    private var testOverride: WorkoutRuntime? = null

    val runtime: WorkoutRuntime
        get() = testOverride ?: instance ?: WorkoutRuntime(scope).also { instance = it }

    fun replaceForTest(runtime: WorkoutRuntime) {
        testOverride = runtime
    }

    fun resetForTest() {
        testOverride?.discard()
        testOverride = null
        instance?.discard()
        instance = null
    }
}
