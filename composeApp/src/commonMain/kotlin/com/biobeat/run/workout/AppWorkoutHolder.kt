package com.biobeat.run.workout

import com.biobeat.run.radio.PlatformRadioEngine
import com.biobeat.run.radio.RadioController
import com.biobeat.run.radio.RadioDuckingBridge
import com.biobeat.run.radio.RadioPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.concurrent.Volatile

/**
 * Application-level workout & radio session. The coroutine scope is owned here, not by
 * Compose / MainActivity, so screen-off or UI disposal cannot cancel an active run or radio stream.
 */
object AppWorkoutHolder {
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var instance: WorkoutRuntime? = null

    @Volatile
    private var testOverride: WorkoutRuntime? = null

    @Volatile
    private var radioInstance: RadioController? = null

    @Volatile
    private var radioTestOverride: RadioController? = null

    val runtime: WorkoutRuntime
        get() = testOverride ?: instance ?: WorkoutRuntime(
            scope = scope,
            checkpointStore = FileActiveWorkoutCheckpointStore(),
        ).also { instance = it }

    val radio: RadioController
        get() = radioTestOverride ?: radioInstance ?: createRadioController().also {
            radioInstance = it
            RadioDuckingBridge.attach(
                onDuckChanged = { ducked -> it.setDucked(ducked) },
                isRadioActive = { it.isActive() },
            )
        }

    private fun createRadioController(): RadioController {
        val prefs = RadioPreferences()
        return RadioController(
            engine = PlatformRadioEngine(),
            saveLastStationId = { prefs.saveLastStationId(it) },
            initialLastStationId = prefs.loadLastStationId(),
        )
    }

    fun replaceForTest(runtime: WorkoutRuntime) {
        testOverride = runtime
    }

    fun replaceRadioForTest(controller: RadioController) {
        radioTestOverride = controller
        RadioDuckingBridge.attach(
            onDuckChanged = { ducked -> controller.setDucked(ducked) },
            isRadioActive = { controller.isActive() },
        )
    }

    fun resetForTest() {
        testOverride?.discard()
        testOverride = null
        instance?.discard()
        instance = null
        radioTestOverride?.release()
        radioTestOverride = null
        radioInstance?.release()
        radioInstance = null
        RadioDuckingBridge.detach()
    }
}
