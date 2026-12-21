package com.biobeat.run.domain

object TrainingPlan {
    const val REQUIRED_PLAN_WORKOUTS = 13
    const val MARATHON_DATE = "2027-02-26"
    const val PROGRAM_TITLE = "תוכנית אימונים לקראת מרתון תל אביב 2027"
    const val PROGRAM_SUBTITLE = "מקצה 5 ק\"מ  •  26 בפברואר 2027  •  תל אביב-יפו"
    const val SLOGAN = "Walk the Talk | הבריאות מתחילה בנו"

    val welcomeHe: String = """
        שלום לכולם,
        התוכנית שלפניכם בנויה משלושה אימונים בשבוע, בהתקדמות הדרגתית ועצמה, שמטרתה להביא אתכם לקו הסיום בביטחון ובגאווה. זוהי תוכנית לחודש הראשון, והמשכה יהיה בהתאם להתקדמות.
        אימון מספר 1 בכל שבוע ייערך יחד, כקבוצה, למי שמעוניין להצטרף. ההשתתפות באימון המשותף אינה חובה, אך מומלצת בחום. את שני האימונים האחרים (מספר 2 ומספר 3) כל אחד מבצע באופן עצמאי, בזמן ובמקום שנוחים לו.
        האימון המשותף ייערך בפארק בלינסון פתח תקווה.
        לנוחות הזמנים של האימון המשותף, היום בשבוע והשעות יפורסמו בהקדם.
    """.trimIndent()

    val tipsHe: List<String> = listOf(
        "למתאמנים על מסילה: כדאי לשים שיפוע 1 (מדמה ריצה בחוץ).",
        "ריצה קלה מתייחסת לקצב דיבור, המהירות פחות חשובה כרגע.",
        "לרצים על מסילה: בחודש הראשון מומלץ לשים 7 קמ\"ש ומעלה בהדרגה ל-8 רק אם הריצה מרגישה קלה. אפשר גם לרוץ לאט יותר.",
        "לפני כל אימון: 5 דקות הליכה לחימום. בסיום: 5 דקות הליכה לשחרור.",
        "מומלץ יום מנוחה לפחות בין אימון לאימון.",
        "אם אימון מסוים קשה מדי ניתן לחזור על האימון של יום קודם לפני שמתקדמים לאימון הבא.",
    )

    val weeks: List<TrainingWeek> = listOf(
        TrainingWeek(1, "20-26.12", "2026-12-20", "2026-12-26", null),
        TrainingWeek(2, "27.12-2.1", "2026-12-27", "2027-01-02", null),
        TrainingWeek(3, "3-9.1", "2027-01-03", "2027-01-09", "אימון אחד לפחות - בחוץ"),
        TrainingWeek(4, "10-16.1", "2027-01-10", "2027-01-16", "להשתדל לרוץ בחוץ"),
        TrainingWeek(5, "17-23.1", "2027-01-17", "2027-01-23", "הערכת מצב"),
    )

    val workouts: List<WorkoutDefinition> = listOf(
        interval("w1d1", 1, 1, run = 2, walk = 1, repeats = 10, total = 30, runTotal = 20, group = true, notes = "אימון משותף – פארק בלינסון פ\"ת"),
        interval("w1d2", 1, 2, run = 3, walk = 1, repeats = 10, total = 40, runTotal = 30),
        interval("w1d3", 1, 3, run = 3, walk = 1, repeats = 10, total = 40, runTotal = 30, notes = "אותו אימון כמו הקודם"),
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
            subtitleHe = "הערכת מצב",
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
        ),
        WorkoutDefinition(
            id = "w5d2",
            titleHe = "יום 2 — בהתאם להערכה",
            subtitleHe = "בחרו את האימון שמתאים לכם אחרי הערכת המצב",
            week = 5,
            day = 2,
            isFlexible = true,
            warmupMin = 5,
            cooldownMin = 5,
            notesHe = "בהתאם להערכה",
        ),
        WorkoutDefinition(
            id = "w5d3",
            titleHe = "יום 3 — בהתאם להערכה",
            subtitleHe = "בחרו את האימון שמתאים לכם אחרי הערכת המצב",
            week = 5,
            day = 3,
            isFlexible = true,
            warmupMin = 5,
            cooldownMin = 5,
            notesHe = "בהתאם להערכה",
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
        subtitleHe = "משך פתוח עם מעקב GPS",
        kind = WorkoutKind.FREE_RUN,
        includeWarmupCooldown = false,
    )

    fun assessmentFollowUpPresets(): List<WorkoutDefinition> = listOf(
        interval("w5-preset-repeat", 5, 2, run = 12, walk = 3, repeats = 3, total = 45, runTotal = 36).copy(
            id = "w5-preset-repeat",
            titleHe = "חזרה על שבוע 4",
            subtitleHe = "12 דק' ריצה + 3 דק' הליכה × 3",
        ),
        WorkoutDefinition(
            id = "w5-preset-20",
            titleHe = "ריצה רצופה 20 דק'",
            subtitleHe = "המשך אחרי הערכת מצב טובה",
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
            subtitleHe = "אם 15 הדקות הרגישו קלות",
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
            subtitleHe = "8 דק' ריצה + 3 דק' הליכה × 3",
        ),
    )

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
        notes: String = "",
    ): WorkoutDefinition {
        val groupPrefix = if (group) "יום $day — אימון משותף" else "יום $day"
        return WorkoutDefinition(
            id = id,
            titleHe = groupPrefix,
            subtitleHe = "$run דק' ריצה קלה + $walk דק' הליכה × $repeats",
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
            notesHe = notes.ifBlank { "בסה\"כ $total דק', $runTotal ריצה" },
        )
    }
}

data class TrainingWeek(
    val number: Int,
    val datesHe: String,
    val startIso: String,
    val endIso: String,
    val noteHe: String?,
)
