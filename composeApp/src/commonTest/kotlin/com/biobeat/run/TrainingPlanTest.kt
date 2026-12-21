package com.biobeat.run

import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.TrainingPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrainingPlanTest {
    @Test
    fun fiveWeeksAndFifteenWorkoutsExist() {
        assertEquals(5, TrainingPlan.weeks.size)
        assertEquals(15, TrainingPlan.workouts.size)
        assertEquals(13, TrainingPlan.REQUIRED_PLAN_WORKOUTS)
        assertEquals(13, TrainingPlan.requiredPlanIds.size)
    }

    @Test
    fun week1MatchesPoster() {
        val d1 = TrainingPlan.workout("w1d1")!!
        assertEquals(2, d1.runMin)
        assertEquals(1, d1.walkMin)
        assertEquals(10, d1.repeats)
        assertEquals(30, d1.totalMin)
        assertEquals(20, d1.runTotalMin)
        assertTrue(d1.isGroup)
        val d2 = TrainingPlan.workout("w1d2")!!
        assertEquals(3, d2.runMin)
        assertEquals(1, d2.walkMin)
        assertEquals(10, d2.repeats)
        assertEquals(40, d2.totalMin)
        val d3 = TrainingPlan.workout("w1d3")!!
        assertEquals(d2.runMin, d3.runMin)
        assertEquals(d2.repeats, d3.repeats)
    }

    @Test
    fun week2to4MatchPoster() {
        TrainingPlan.workout("w2d1")!!.also {
            assertEquals(4, it.runMin); assertEquals(2, it.walkMin); assertEquals(7, it.repeats); assertEquals(42, it.totalMin); assertEquals(28, it.runTotalMin)
        }
        TrainingPlan.workout("w2d2")!!.also {
            assertEquals(5, it.runMin); assertEquals(2, it.walkMin); assertEquals(5, it.repeats); assertEquals(35, it.totalMin); assertEquals(25, it.runTotalMin)
        }
        TrainingPlan.workout("w2d3")!!.also {
            assertEquals(6, it.runMin); assertEquals(2, it.walkMin); assertEquals(5, it.repeats); assertEquals(40, it.totalMin); assertEquals(30, it.runTotalMin)
        }
        TrainingPlan.workout("w3d1")!!.also {
            assertEquals(8, it.runMin); assertEquals(3, it.walkMin); assertEquals(3, it.repeats); assertEquals(33, it.totalMin); assertEquals(24, it.runTotalMin)
        }
        TrainingPlan.workout("w3d2")!!.also {
            assertEquals(9, it.runMin); assertEquals(4, it.walkMin); assertEquals(3, it.repeats); assertEquals(39, it.totalMin); assertEquals(27, it.runTotalMin)
        }
        TrainingPlan.workout("w3d3")!!.also {
            assertEquals(10, it.runMin); assertEquals(3, it.walkMin); assertEquals(3, it.repeats); assertEquals(39, it.totalMin); assertEquals(30, it.runTotalMin)
        }
        listOf("w4d1", "w4d2", "w4d3").forEach { id ->
            val w = TrainingPlan.workout(id)!!
            assertEquals(12, w.runMin)
            assertEquals(3, w.walkMin)
            assertEquals(3, w.repeats)
            assertEquals(45, w.totalMin)
            assertEquals(36, w.runTotalMin)
        }
    }

    @Test
    fun week5AssessmentAndFlexibleDays() {
        val assessment = TrainingPlan.workout("w5d1")!!
        assertTrue(assessment.isAssessment)
        assertEquals(15, assessment.continuousRunMin)
        assertTrue(TrainingPlan.workout("w5d2")!!.isFlexible)
        assertTrue(TrainingPlan.workout("w5d3")!!.isFlexible)
    }

    @Test
    fun intervalExpansionIncludesWarmupRepeatsAndCooldown() {
        val intervals = TrainingPlan.workout("w1d1")!!.buildIntervals(true)
        assertEquals(IntervalPhase.WARMUP, intervals.first().phase)
        assertEquals(300, intervals.first().durationSec)
        assertEquals(IntervalPhase.COOLDOWN, intervals.last().phase)
        val runs = intervals.count { it.phase == IntervalPhase.RUN }
        val walks = intervals.count { it.phase == IntervalPhase.WALK }
        assertEquals(10, runs)
        assertEquals(10, walks)
        val core = TrainingPlan.workout("w1d1")!!.buildIntervals(false)
        assertEquals(20, core.size)
        assertEquals(30 * 60, core.sumOf { it.durationSec })
    }

    @Test
    fun tipsMatchPoster() {
        assertEquals(6, TrainingPlan.tipsHe.size)
        assertTrue(TrainingPlan.tipsHe.any { it.contains("שיפוע 1") })
        assertTrue(TrainingPlan.tipsHe.any { it.contains("קצב דיבור") })
        assertTrue(TrainingPlan.tipsHe.any { it.contains("7 קמ\"ש") })
        assertTrue(TrainingPlan.tipsHe.any { it.contains("5 דקות הליכה לחימום") })
        assertTrue(TrainingPlan.tipsHe.any { it.contains("יום מנוחה") })
        assertTrue(TrainingPlan.tipsHe.any { it.contains("לחזור על האימון") })
    }
}
