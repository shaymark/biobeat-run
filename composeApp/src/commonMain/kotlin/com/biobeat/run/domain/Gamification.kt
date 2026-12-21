package com.biobeat.run.domain

data class Badge(
    val id: String,
    val titleHe: String,
    val descriptionHe: String,
    val emoji: String,
    val titleEn: String = "",
    val descriptionEn: String = "",
) {
    fun title(hebrew: Boolean): String = if (hebrew) titleHe else titleEn.ifBlank { titleHe }
    fun description(hebrew: Boolean): String = if (hebrew) descriptionHe else descriptionEn.ifBlank { descriptionHe }
}

object Badges {
    val all: List<Badge> = listOf(
        Badge("first_workout", "אימון ראשון", "השלמתם את האימון הראשון באפליקציה", "🎉", "First workout", "You completed your first workout in the app"),
        Badge("first_week", "שבוע ראשון הושלם", "סיימתם את שלושת אימוני השבוע הראשון", "📅", "First week complete", "You finished all three workouts of week 1"),
        Badge("perfect_week", "שבוע מושלם 3/3", "השלמתם את כל שלושת האימונים של שבוע בתוכנית", "⭐", "Perfect week 3/3", "You completed all three workouts of a plan week"),
        Badge("streak_3", "רצף 3 אימונים", "שלושה אימונים ברצף בלי לדלג", "🔥", "3-workout streak", "Three workouts in a row without skipping"),
        Badge("outdoor", "רץ בחוץ", "השלמתם אימון במצב GPS בחוץ", "🌳", "Outdoor runner", "You completed an outdoor GPS workout"),
        Badge("km_10", "10 ק\"מ מצטברים", "צברתם 10 קילומטרים בכל האימונים", "🏅", "10 km total", "You accumulated 10 kilometers across all workouts"),
        Badge("km_25", "25 ק\"מ מצטברים", "צברתם 25 קילומטרים בכל האימונים", "🏆", "25 km total", "You accumulated 25 kilometers across all workouts"),
        Badge("assessment", "הערכת מצב 15 דק'", "השלמתם את ריצת הערכת המצב של שבוע 5", "⏱️", "15 min assessment", "You completed the week 5 assessment run"),
        Badge("creator", "יוצר אימונים", "יצרתם אימון מותאם אישית", "🛠️", "Workout creator", "You created a custom workout"),
        Badge("kudos", "מפרגן לצוות", "שלחתם עידוד לחבר צוות", "👏", "Team cheerleader", "You sent encouragement to a teammate"),
    )

    fun byId(id: String): Badge? = all.find { it.id == id }
}

data class ProgressSnapshot(
    val completedPlanIds: Set<String>,
    val totalDistanceMeters: Double,
    val workoutCount: Int,
    val streak: Int,
    val unlockedBadgeIds: Set<String>,
    val customWorkoutCount: Int,
    val kudosGiven: Int,
    val outdoorCount: Int,
    val assessmentDone: Boolean,
)

object Gamification {
    fun streak(workouts: List<CompletedWorkout>): Int {
        if (workouts.isEmpty()) return 0
        val days = workouts.map { it.startedAtMs / 86_400_000L }.distinct().sortedDescending()
        if (days.isEmpty()) return 0
        var streak = 1
        for (i in 1 until days.size) {
            if (days[i - 1] - days[i] <= 2) streak++ else break
        }
        return streak
    }

    fun completedPlanIds(workouts: List<CompletedWorkout>): Set<String> =
        workouts.map { it.definitionId }.filter { it in TrainingPlan.requiredPlanIds }.toSet()

    fun weekCompleted(week: Int, completedIds: Set<String>): Boolean {
        val ids = TrainingPlan.weekWorkouts(week).filter { !it.isFlexible }.map { it.id }
        return ids.isNotEmpty() && ids.all { it in completedIds }
    }

    fun unlock(
        workouts: List<CompletedWorkout>,
        customWorkoutCount: Int,
        kudosGiven: Int,
        already: Set<String> = emptySet(),
    ): Set<String> {
        val unlocked = already.toMutableSet()
        val planIds = completedPlanIds(workouts)
        val totalMeters = workouts.sumOf { it.totalDistanceMeters }
        val streak = streak(workouts)
        if (workouts.isNotEmpty()) unlocked += "first_workout"
        if (weekCompleted(1, planIds)) unlocked += "first_week"
        if ((1..5).any { weekCompleted(it, planIds) }) unlocked += "perfect_week"
        if (streak >= 3) unlocked += "streak_3"
        if (workouts.any { it.outdoor }) unlocked += "outdoor"
        if (totalMeters >= 10_000) unlocked += "km_10"
        if (totalMeters >= 25_000) unlocked += "km_25"
        if (workouts.any { it.definitionId == "w5d1" }) unlocked += "assessment"
        if (customWorkoutCount > 0) unlocked += "creator"
        if (kudosGiven > 0) unlocked += "kudos"
        return unlocked
    }

    fun snapshot(
        workouts: List<CompletedWorkout>,
        customWorkoutCount: Int,
        kudosGiven: Int,
        unlocked: Set<String>,
    ): ProgressSnapshot = ProgressSnapshot(
        completedPlanIds = completedPlanIds(workouts),
        totalDistanceMeters = workouts.sumOf { it.totalDistanceMeters },
        workoutCount = workouts.size,
        streak = streak(workouts),
        unlockedBadgeIds = unlocked,
        customWorkoutCount = customWorkoutCount,
        kudosGiven = kudosGiven,
        outdoorCount = workouts.count { it.outdoor },
        assessmentDone = workouts.any { it.definitionId == "w5d1" },
    )
}

object PlanAdherence {
    fun planWorkoutsCompleted(workouts: List<CompletedWorkout>): Int =
        Gamification.completedPlanIds(workouts).size

    fun planAdherencePct(workouts: List<CompletedWorkout>): Int {
        val done = planWorkoutsCompleted(workouts)
        return ((done * 100.0) / TrainingPlan.REQUIRED_PLAN_WORKOUTS).toInt().coerceIn(0, 100)
    }

    fun adherenceScore(workouts: List<CompletedWorkout>): Int {
        val pct = planAdherencePct(workouts)
        val streakBonus = Gamification.streak(workouts).coerceAtMost(10) * 2
        return (pct + streakBonus).coerceAtMost(120)
    }
}
