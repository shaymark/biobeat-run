package com.biobeat.run.domain

object TrainingPlan {
    const val REQUIRED_PLAN_WORKOUTS = 13
    const val MARATHON_DATE = "2027-02-26"
    const val PROGRAM_TITLE = "תוכנית אימונים לקראת מרתון תל אביב 2027"
    const val PROGRAM_TITLE_EN = "Training plan for the Tel Aviv Marathon 2027"
    const val PROGRAM_SUBTITLE = "מקצה 5 ק\"מ  •  26 בפברואר 2027  •  תל אביב-יפו"
    const val PROGRAM_SUBTITLE_EN = "5K race  •  26 February 2027  •  Tel Aviv-Yafo"
    const val SLOGAN = "Walk the Talk | הבריאות מתחילה בנו"
    const val SLOGAN_EN = "Walk the Talk | Health starts with us"
    const val TIPS_TITLE_HE = "טיפים לאימון"
    const val TIPS_TITLE_EN = "Training Tips"

    val welcomeHe: String = """
        שלום לכולם,
        התוכנית שלפניכם בנויה משלושה אימונים בשבוע, בהתקדמות הדרגתית ועצמה, שמטרתה להביא אתכם לקו הסיום בביטחון ובגאווה. זוהי תוכנית לחודש הראשון, והמשכה יהיה בהתאם להתקדמות.
        אימון מספר 1 בכל שבוע ייערך יחד, כקבוצה, למי שמעוניין להצטרף. ההשתתפות באימון המשותף אינה חובה, אך מומלצת בחום. את שני האימונים האחרים (מספר 2 ומספר 3) כל אחד מבצע באופן עצמאי, בזמן ובמקום שנוחים לו.
        האימון המשותף ייערך בפארק בלינסון פתח תקווה.
        לנוחות הזמנים של האימון המשותף, היום בשבוע והשעות יפורסמו בהקדם.
    """.trimIndent()

    val welcomeEn: String = """
        Hello everyone,
        The plan ahead is built from three workouts a week, with gradual progress and intensity, to bring you to the finish line with confidence and pride. This is the plan for the first month, and it will continue according to progress.
        Workout number 1 each week will be held together as a group for anyone who wants to join. Joining the group workout is not required, but it is warmly recommended. Everyone does the other two workouts (numbers 2 and 3) independently, at a time and place that suits them.
        The group workout will take place at Belinson Park in Petah Tikva.
        The weekday and hours of the group workout will be published soon.
    """.trimIndent()

    val tipsHe: List<String> = listOf(
        "למתאמנים על מסילה: כדאי לשים שיפוע 1 (מדמה ריצה בחוץ).",
        "ריצה קלה מתייחסת לקצב דיבור, המהירות פחות חשובה כרגע.",
        "לרצים על מסילה: בחודש הראשון מומלץ לשים 7 קמ\"ש ומעלה בהדרגה ל-8 רק אם הריצה מרגישה קלה. אפשר גם לרוץ לאט יותר.",
        "לפני כל אימון: 5 דקות הליכה לחימום. בסיום: 5 דקות הליכה לשחרור.",
        "מומלץ יום מנוחה לפחות בין אימון לאימון.",
        "אם אימון מסוים קשה מדי ניתן לחזור על האימון של יום קודם לפני שמתקדמים לאימון הבא.",
    )

    val tipsEn: List<String> = listOf(
        "On a treadmill: set incline 1 (it mimics outdoor running).",
        "Easy running means a conversational pace. Speed matters less for now.",
        "Treadmill runners: in the first month, start at 7 km/h and only move toward 8 if the run feels easy. You can also run slower.",
        "Before every workout: 5 minutes of walking to warm up. At the end: 5 minutes of walking to cool down.",
        "Keep at least one rest day between workouts.",
        "If a workout feels too hard, repeat the previous day's workout before moving on.",
    )

    val weeks: List<TrainingWeek> = listOf(
        TrainingWeek(1, "20-26.12", "2026-12-20", "2026-12-26", null, null),
        TrainingWeek(2, "27.12-2.1", "2026-12-27", "2027-01-02", null, null),
        TrainingWeek(3, "3-9.1", "2027-01-03", "2027-01-09", "אימון אחד לפחות - בחוץ", "At least one outdoor workout"),
        TrainingWeek(4, "10-16.1", "2027-01-10", "2027-01-16", "להשתדל לרוץ בחוץ", "Try to run outdoors"),
        TrainingWeek(5, "17-23.1", "2027-01-17", "2027-01-23", "הערכת מצב", "Fitness assessment"),
    )

    val workouts: List<WorkoutDefinition> = listOf(
        interval("w1d1", 1, 1, run = 2, walk = 1, repeats = 10, total = 30, runTotal = 20, group = true, notesHe = "אימון משותף – פארק בלינסון פ\"ת", notesEn = "Group workout – Belinson Park, Petah Tikva"),
        interval("w1d2", 1, 2, run = 3, walk = 1, repeats = 10, total = 40, runTotal = 30),
        interval("w1d3", 1, 3, run = 3, walk = 1, repeats = 10, total = 40, runTotal = 30, notesHe = "אותו אימון כמו הקודם", notesEn = "Same workout as the previous one"),
        interval("w2d1", 2, 1, run = 4, walk = 2, repeats = 7, total = 42, runTotal = 28, group = true),
        interval("w2d2", 2, 2, run = 5, walk = 2, repeats = 5, total = 35, runTotal = 25),
        interval("w2d3", 2, 3, run = 6, walk = 2, repeats = 5, total = 40, runTotal = 30),
        interval("w3d1", 3, 1, run = 8, walk = 3, repeats = 3, total = 33, runTotal = 24, group = true),
        interval("w3d2", 3, 2, run = 9, walk = 4, repeats = 3, total = 39, runTotal = 27),
        interval("w3d3", 3, 3, run = 10, walk = 3, repeats = 3, total = 39, runTotal = 30),
        interval("w4d1", 4, 1, run = 12, walk = 3, repeats = 3, total = 45, runTotal = 36, group = true),
        interval("w4d2", 4, 2, run = 12, walk = 3, repeats = 3, total = 45, runTotal = 36),
        interval("w4d3", 4, 3, run = 12, walk = 3, repeats = 3, total = 45, runTotal = 36),
        WorkoutDefinition(
            id = "w5d1",
            titleHe = "יום 1 — ריצה משותפת של 15 דק'",
            titleEn = "Day 1 — 15 min group run",
            subtitleHe = "הערכת מצב",
            subtitleEn = "Fitness assessment",
            week = 5,
            day = 1,
            continuousRunMin = 15,
            warmupMin = 5,
            cooldownMin = 5,
            totalMin = 15,
            runTotalMin = 15,
            isGroup = true,
            isAssessment = true,
            notesHe = "ריצה משותפת של 15 דק' — הערכת מצב",
            notesEn = "15 min group run — fitness assessment",
        ),
        WorkoutDefinition(
            id = "w5d2",
            titleHe = "יום 2 — בהתאם להערכה",
            titleEn = "Day 2 — Based on assessment",
            subtitleHe = "בחרו את האימון שמתאים לכם אחרי הערכת המצב",
            subtitleEn = "Choose the workout that fits you after the assessment",
            week = 5,
            day = 2,
            isFlexible = true,
            warmupMin = 5,
            cooldownMin = 5,
            notesHe = "בהתאם להערכה",
            notesEn = "Based on assessment",
        ),
        WorkoutDefinition(
            id = "w5d3",
            titleHe = "יום 3 — בהתאם להערכה",
            titleEn = "Day 3 — Based on assessment",
            subtitleHe = "בחרו את האימון שמתאים לכם אחרי הערכת המצב",
            subtitleEn = "Choose the workout that fits you after the assessment",
            week = 5,
            day = 3,
            isFlexible = true,
            warmupMin = 5,
            cooldownMin = 5,
            notesHe = "בהתאם להערכה",
            notesEn = "Based on assessment",
        ),
    )

    val requiredPlanIds: Set<String> = workouts
        .filter { !it.isFlexible }
        .map { it.id }
        .toSet()

    fun workout(id: String): WorkoutDefinition? = workouts.find { it.id == id }

    fun weekWorkouts(week: Int): List<WorkoutDefinition> = workouts.filter { it.week == week }

    fun freeRun(): WorkoutDefinition = WorkoutDefinition(
        id = "free-run",
        titleHe = "ריצה חופשית",
        titleEn = "Free Run",
        subtitleHe = "משך פתוח עם מעקב GPS",
        subtitleEn = "Open duration with GPS tracking",
        kind = WorkoutKind.FREE_RUN,
        includeWarmupCooldown = false,
    )

    fun assessmentFollowUpPresets(): List<WorkoutDefinition> = listOf(
        interval("w5-preset-repeat", 5, 2, run = 12, walk = 3, repeats = 3, total = 45, runTotal = 36).copy(
            id = "w5-preset-repeat",
            titleHe = "חזרה על שבוע 4",
            titleEn = "Repeat week 4",
            subtitleHe = "12 דק' ריצה + 3 דק' הליכה × 3",
            subtitleEn = "12 min run + 3 min walk × 3",
        ),
        WorkoutDefinition(
            id = "w5-preset-20",
            titleHe = "ריצה רצופה 20 דק'",
            titleEn = "Continuous run 20 min",
            subtitleHe = "המשך אחרי הערכת מצב טובה",
            subtitleEn = "Continue after a strong assessment",
            week = 5,
            continuousRunMin = 20,
            warmupMin = 5,
            cooldownMin = 5,
            totalMin = 20,
            runTotalMin = 20,
        ),
        WorkoutDefinition(
            id = "w5-preset-25",
            titleHe = "ריצה רצופה 25 דק'",
            titleEn = "Continuous run 25 min",
            subtitleHe = "אם 15 הדקות הרגישו קלות",
            subtitleEn = "If the 15 minutes felt easy",
            week = 5,
            continuousRunMin = 25,
            warmupMin = 5,
            cooldownMin = 5,
            totalMin = 25,
            runTotalMin = 25,
        ),
        interval("w5-preset-easy", 5, 2, run = 8, walk = 3, repeats = 3, total = 33, runTotal = 24).copy(
            id = "w5-preset-easy",
            titleHe = "אימון קל יותר",
            titleEn = "Easier workout",
            subtitleHe = "8 דק' ריצה + 3 דק' הליכה × 3",
            subtitleEn = "8 min run + 3 min walk × 3",
        ),
    )

    fun programTitle(hebrew: Boolean): String = if (hebrew) PROGRAM_TITLE else PROGRAM_TITLE_EN
    fun programSubtitle(hebrew: Boolean): String = if (hebrew) PROGRAM_SUBTITLE else PROGRAM_SUBTITLE_EN
    fun slogan(hebrew: Boolean): String = if (hebrew) SLOGAN else SLOGAN_EN
    fun welcome(hebrew: Boolean): String = if (hebrew) welcomeHe else welcomeEn
    fun tips(hebrew: Boolean): List<String> = if (hebrew) tipsHe else tipsEn
    fun tipsTitle(hebrew: Boolean): String = if (hebrew) TIPS_TITLE_HE else TIPS_TITLE_EN

    private fun interval(
        id: String,
        week: Int,
        day: Int,
        run: Int,
        walk: Int,
        repeats: Int,
        total: Int,
        runTotal: Int,
        group: Boolean = false,
        notesHe: String = "",
        notesEn: String = "",
    ): WorkoutDefinition {
        val groupPrefixHe = if (group) "יום $day — אימון משותף" else "יום $day"
        val groupPrefixEn = if (group) "Day $day — Group workout" else "Day $day"
        return WorkoutDefinition(
            id = id,
            titleHe = groupPrefixHe,
            titleEn = groupPrefixEn,
            subtitleHe = "$run דק' ריצה קלה + $walk דק' הליכה × $repeats",
            subtitleEn = "$run min easy run + $walk min walk × $repeats",
            week = week,
            day = day,
            runMin = run,
            walkMin = walk,
            repeats = repeats,
            warmupMin = 5,
            cooldownMin = 5,
            totalMin = total,
            runTotalMin = runTotal,
            isGroup = group,
            notesHe = notesHe.ifBlank { "בסה\"כ $total דק', $runTotal ריצה" },
            notesEn = notesEn.ifBlank { "Total $total min, $runTotal min running" },
        )
    }
}

data class TrainingWeek(
    val number: Int,
    val datesHe: String,
    val startIso: String,
    val endIso: String,
    val noteHe: String?,
    val noteEn: String? = null,
) {
    fun note(hebrew: Boolean): String? = if (hebrew) noteHe else noteEn ?: noteHe
}

/** Week number of a plan workout, from its [WorkoutDefinition.week] or its id (w2d1, w5-preset-...). */
fun planWeekNumber(week: Int?, definitionId: String?): Int? {
    if (week != null && week >= 1) return week
    val m = Regex("^w(\\d+)(?:d\\d+|-preset-.*)$", RegexOption.IGNORE_CASE).find(definitionId?.trim().orEmpty())
    return m?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it >= 1 }
}

private val weekPrefixRegex = Regex("^\\s*(?:שבוע|week)\\s*(\\d+)\\s*[·:\\-]\\s*", RegexOption.IGNORE_CASE)

fun weekNumberFromTitlePrefix(title: String): Int? =
    weekPrefixRegex.find(title)?.groupValues?.get(1)?.toIntOrNull()

fun stripWeekPrefix(title: String): String = title.replaceFirst(weekPrefixRegex, "")

/**
 * Prefixes a plan workout title with its week ("שבוע 1 · יום 2" / "Week 1 · Day 2").
 * Titles that already mention a week (e.g. "חזרה על שבוע 4") and workouts without a week are unchanged.
 */
fun withWeekPrefix(title: String, week: Int?, hebrew: Boolean): String {
    val t = title.trim()
    if (week == null || week < 1) return t
    if (t.contains("שבוע") || t.contains("week", ignoreCase = true)) return t
    return if (hebrew) "שבוע $week · $t" else "Week $week · $t"
}

fun WorkoutDefinition.displayTitle(hebrew: Boolean): String {
    val base = if (hebrew) titleHe else titleEn.ifBlank { titleHe }
    val week = if (kind == WorkoutKind.PLAN) planWeekNumber(week, id) else null
    return withWeekPrefix(base, week, hebrew)
}

fun WorkoutDefinition.displaySubtitle(hebrew: Boolean): String =
    if (hebrew) subtitleHe else subtitleEn.ifBlank { subtitleHe }

fun WorkoutDefinition.displayNotes(hebrew: Boolean): String =
    if (hebrew) notesHe else notesEn.ifBlank { notesHe }

fun localizeStoredWorkoutTitle(title: String, definitionId: String?, hebrew: Boolean, week: Int? = null): String {
    val prefixWeek = weekNumberFromTitlePrefix(title)
    val base = stripWeekPrefix(title)
    val localized = localizeBaseTitle(base, definitionId, hebrew)
    val wk = planWeekNumber(week, definitionId)
        ?: prefixWeek
        ?: definitionId?.let { TrainingPlan.workout(it)?.week }
    val isPlan = definitionId == null || planWeekNumber(null, definitionId) != null
    return if (isPlan) withWeekPrefix(localized, wk, hebrew) else localized
}

private fun localizeBaseTitle(title: String, definitionId: String?, hebrew: Boolean): String {
    if (hebrew) return title
    definitionId?.let { id ->
        TrainingPlan.workout(id)?.let { return it.titleEn.ifBlank { it.titleHe } }
        if (id == "free-run") return TrainingPlan.freeRun().titleEn
        TrainingPlan.assessmentFollowUpPresets().find { it.id == id }?.let { return it.titleEn.ifBlank { it.titleHe } }
    }
    TrainingPlan.workouts.find { it.titleHe == title }?.let { return it.titleEn.ifBlank { it.titleHe } }
    TrainingPlan.assessmentFollowUpPresets().find { it.titleHe == title }?.let { return it.titleEn.ifBlank { it.titleHe } }
    if (title == TrainingPlan.freeRun().titleHe) return TrainingPlan.freeRun().titleEn
    return when (title) {
        "אימון", "Workout" -> "Workout"
        "אימון שלי" -> "My workout"
        "ריצה חופשית" -> "Free Run"
        else -> title
    }
}
