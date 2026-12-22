package com.biobeat.run

import com.biobeat.run.domain.TrainingPlan
import com.biobeat.run.domain.displayTitle
import com.biobeat.run.domain.localizeStoredWorkoutTitle
import com.biobeat.run.domain.withWeekPrefix
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WeekTitleTest {
    @Test
    fun planDefinitionsShowWeekNumberInHebrewAndEnglish() {
        val d2 = TrainingPlan.workout("w1d2")!!
        assertEquals("שבוע 1 · יום 2", d2.displayTitle(true))
        assertEquals("Week 1 · Day 2", d2.displayTitle(false))
        val g = TrainingPlan.workout("w3d1")!!
        assertEquals("שבוע 3 · יום 1 — אימון משותף", g.displayTitle(true))
        assertEquals("Week 3 · Day 1 — Group workout", g.displayTitle(false))
    }

    @Test
    fun olderLocalHistoryGetsWeekFromDefinitionIdOrStoredWeek() {
        assertEquals("שבוע 1 · יום 2", localizeStoredWorkoutTitle("יום 2", "w1d2", true))
        assertEquals("Week 1 · Day 2", localizeStoredWorkoutTitle("יום 2", "w1d2", false))
        assertEquals("שבוע 2 · יום 3", localizeStoredWorkoutTitle("יום 3", null, true, week = 2))
    }

    @Test
    fun serverPrefixedTitlesAreNotPrefixedTwiceAndSwitchLanguage() {
        assertEquals("שבוע 1 · יום 2", localizeStoredWorkoutTitle("שבוע 1 · יום 2", null, true))
        assertEquals("Week 1 · Day 2", localizeStoredWorkoutTitle("שבוע 1 · יום 2", null, false))
        assertEquals("שבוע 1 · יום 1 — אימון משותף", localizeStoredWorkoutTitle("שבוע 1 · יום 1 — אימון משותף", "w1d1", true))
        assertEquals("Week 1 · Day 1 — Group workout", localizeStoredWorkoutTitle("שבוע 1 · יום 1 — אימון משותף", "w1d1", false))
        assertEquals("שבוע 1 · יום 2", withWeekPrefix("שבוע 1 · יום 2", 1, true))
    }

    @Test
    fun freeAndCustomWorkoutsStayUnchanged() {
        assertEquals("ריצה חופשית", TrainingPlan.freeRun().displayTitle(true))
        assertEquals("Free Run", TrainingPlan.freeRun().displayTitle(false))
        assertEquals("ריצה חופשית", localizeStoredWorkoutTitle("ריצה חופשית", "free-run", true))
        assertEquals("אימון שלי", localizeStoredWorkoutTitle("אימון שלי", "custom-123", true))
        assertEquals("חזרה על שבוע 4", localizeStoredWorkoutTitle("חזרה על שבוע 4", "w5-preset-repeat", true))
        TrainingPlan.workouts.forEach { w ->
            assertFalse(w.displayTitle(true).contains("שבוע " + w.week + " · שבוע"), w.id)
        }
    }
}
