package com.biobeat.run.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.biobeat.run.domain.IntervalPhase
import com.biobeat.run.domain.ResolvedLanguage
import com.biobeat.run.domain.isHebrew

val LocalResolvedLanguage = staticCompositionLocalOf { ResolvedLanguage.ENGLISH }
val LocalAppStrings = staticCompositionLocalOf { englishAppStrings() }

@Composable
fun appStrings(): AppStrings = LocalAppStrings.current

@Composable
fun resolvedLanguage(): ResolvedLanguage = LocalResolvedLanguage.current

data class AppStrings(
    val isHebrew: Boolean,
    val tabHome: String,
    val tabPlan: String,
    val tabHistory: String,
    val tabTeam: String,
    val back: String,
    val backChevron: String,
    val profile: String,
    val appearance: String,
    val language: String,
    val startWorkout: String,
    val start: String,
    val streak: String,
    val workouts: String,
    val plan: String,
    val freeRun: String,
    val createWorkout: String,
    val trainingTips: String,
    val fullFiveWeekPlan: String,
    val trainingPlan: String,
    val threeWorkoutsPerWeek: String,
    val myWorkouts: String,
    val extraTeamWorkouts: String,
    val intervals: String,
    val warmupCooldownFiveMin: String,
    val outdoorGps: String,
    val treadmillIndoor: String,
    val liveWorkout: String,
    val runTime: String,
    val lastInterval: String,
    val treadmillDistanceMeters: String,
    val finishAndSave: String,
    val resume: String,
    val pause: String,
    val skip: String,
    val finishWorkout: String,
    val toSummary: String,
    val leaveWorkoutTitle: String,
    val leaveWorkoutBody: String,
    val leave: String,
    val continueWorkout: String,
    val profileUpdated: String,
    val workoutSummary: String,
    val newBadgesTitle: String,
    val distance: String,
    val duration: String,
    val avgSpeed: String,
    val avgPace: String,
    val avgRunSpeed: String,
    val avgWalkSpeed: String,
    val runVsWalk: String,
    val shareWorkout: String,
    val sharePreparing: String,
    val backHome: String,
    val historyTitle: String,
    val emptyHistory: String,
    val teamTitle: String,
    val ranking: String,
    val members: String,
    val feed: String,
    val editProfile: String,
    val openLeaderboard: String,
    val refreshFromServer: String,
    val offlineSyncLater: String,
    val sortByPlan: String,
    val sortByDistance: String,
    val sortByStreak: String,
    val defaultDepartment: String,
    val newWorkout: String,
    val continueAfterPlan: String,
    val workoutName: String,
    val warmup: String,
    val run: String,
    val walk: String,
    val repeats: String,
    val cooldown: String,
    val shareAsTeamWorkout: String,
    val saveAndStart: String,
    val defaultCustomTitle: String,
    val tipsSubtitle: String,
    val basedOnAssessment: String,
    val choose: String,
    val loginTitle: String,
    val verifyTitle: String,
    val corporateEmailTitle: String,
    val corporateOnly: String,
    val restoreHint: String,
    val email: String,
    val sendCode: String,
    val enterSentCode: String,
    val codeSentTo: String,
    val changeEmail: String,
    val sixDigitCode: String,
    val verifyAndContinue: String,
    val resendCode: String,
    val setupProfile: String,
    val updateYourDetails: String,
    val welcomeFiveK: String,
    val verifiedEmail: String,
    val yourName: String,
    val departmentOptional: String,
    val chooseAvatar: String,
    val selectedAvatar: String,
    val moreEmojis: String,
    val collapseEmojis: String,
    val chooseColor: String,
    val saveChanges: String,
    val letsStart: String,
    val enterName: String,
    val marathonTitle: String,
    val raceSubtitle: String,
    val weeklyChallenge: String,
    val joinLeaderboard: String,
    val shareBrandLine: String,
    val healthStartsWithUs: String,
    val joinLeaderboardAndDownload: String,
    val distanceKm: String,
    val currentSpeedKmh: String,
    val avgSpeedKmh: String,
    val avgPaceMinKm: String,
    val avgRunKmh: String,
    val avgWalkKmh: String,
    val kmUnit: String,
    val kmhUnit: String,
    val minPerKmUnit: String,
    val noServerConnection: String,
    val loginAgain: String,
    val reauthBannerMessage: String,
    val reauthBannerAction: String,
    val reauthManualHint: String,
    val leaderboardLoadFailed: String,
    val missingToken: String,
    val missingServerToken: String,
    val invalidServerResponse: String,
    val updateAvailableTitle: String,
    val updateOpenWebsite: String,
    val updateLater: String,
    val tooManyAttempts: String,
    val serverUnavailable: String,
    val emailRequired: String,
    val emailCorporateOnly: String,
    val otpRequired: String,
    val workoutComplete: String,
    val pausedStatus: String,
    val halfwayEncouragement: String,
    val lastIntervalEncouragement: String,
    val greatPaceEncouragement: String,
    val activeWorkout: String,
    val shareDistance: String,
    val shareTime: String,
    val sharePace: String,
    val shareSpeed: String,
    val shareStart: String,
    val shareEnd: String,
    val customWorkoutSubtitle: String,
    val genericWorkout: String,
    val stretchNow: String,
    val stretchNowSubtitle: String,
    val stretchDone: String,
    val stretchOpenInBrowser: String,
    val stretchLoading: String,
    val stretchOffline: String,
    val stretchRetry: String,
) {
    fun hello(name: String): String = if (isHebrew) "שלום $name" else "Hello $name"

    fun daysToFinish(days: Int): String =
        if (isHebrew) "$days ימים לקו הסיום" else "$days days to the finish line"

    fun weekNumber(number: Int): String = if (isHebrew) "שבוע $number" else "Week $number"

    fun savedWorkouts(count: Int): String =
        if (isHebrew) "$count אימונים שמורים" else "$count saved workouts"

    fun customWorkoutLine(runMin: Int, walkMin: Int, repeats: Int): String =
        if (isHebrew) {
            "$runMin דק' ריצה + $walkMin דק' הליכה × $repeats"
        } else {
            "$runMin min run + $walkMin min walk × $repeats"
        }

    fun teamWorkoutLine(runMin: Int, walkMin: Int, repeats: Int): String =
        if (isHebrew) "$runMin+$walkMin × $repeats" else "$runMin+$walkMin × $repeats"

    fun nextInterval(minutes: Int, phase: IntervalPhase): String {
        val label = phaseLabel(phase)
        return if (isHebrew) "הבא: $minutes דק' $label" else "Next: $minutes min $label"
    }

    fun resendCodeIn(seconds: Int): String =
        if (isHebrew) "שלח קוד חדש ($seconds)" else "Send a new code ($seconds)"

    fun weeklyMeterLine(km: String, goal: String, workouts: Int): String =
        if (isHebrew) {
            "$km / $goal ק\"מ · $workouts אימונים השבוע"
        } else {
            "$km / $goal km · $workouts workouts this week"
        }

    fun podiumDetail(adherencePct: Int, totalKm: Double): String =
        if (isHebrew) "$adherencePct% · $totalKm ק\"מ" else "$adherencePct% · $totalKm km"

    fun leaderboardRow(rank: Int, name: String, adherencePct: Int, streak: Int): String =
        if (isHebrew) {
            "$rank. $name · $adherencePct% תוכנית · רצף $streak"
        } else {
            "$rank. $name · $adherencePct% plan · streak $streak"
        }

    fun memberLine(department: String, workouts: Int, adherencePct: Int, totalKm: Double): String {
        val dept = department.ifBlank { defaultDepartment }
        return if (isHebrew) {
            "$dept · $workouts אימונים · $adherencePct% · $totalKm ק\"מ"
        } else {
            "$dept · $workouts workouts · $adherencePct% · $totalKm km"
        }
    }

    fun lastWorkout(title: String): String = if (isHebrew) "אחרון: $title" else "Last: $title"

    fun feedStats(distanceKm: Double, avgRunKmh: Double, avgWalkKmh: Double): String =
        if (isHebrew) {
            "$distanceKm ק\"מ · ריצה $avgRunKmh קמ\"ש · הליכה $avgWalkKmh קמ\"ש"
        } else {
            "$distanceKm km · run $avgRunKmh km/h · walk $avgWalkKmh km/h"
        }

    fun kudos(count: Int): String = if (isHebrew) "עידוד · $count" else "Cheer · $count"

    fun shareDistanceDuration(distance: String, duration: String): String =
        if (isHebrew) "מרחק $distance  ·  זמן $duration" else "Distance $distance  ·  Time $duration"

    fun shareAverageLine(speed: String, pace: String): String =
        if (isHebrew) "ממוצע $speed · קצב $pace" else "Average $speed · pace $pace"

    fun shareRunLine(speed: String, pace: String): String =
        if (isHebrew) "ריצה $speed · $pace" else "Run $speed · $pace"

    fun shareWalkLine(speed: String, pace: String): String =
        if (isHebrew) "הליכה $speed · $pace" else "Walk $speed · $pace"

    fun paceWithUnit(pace: String): String =
        if (pace == "--:--") pace else "$pace $minPerKmUnit"

    fun shareTextDistance(distance: String): String =
        if (isHebrew) "מרחק: $distance" else "Distance: $distance"

    fun shareTextDuration(duration: String): String =
        if (isHebrew) "זמן: $duration" else "Time: $duration"

    fun shareTextAvgSpeed(speed: String): String =
        if (isHebrew) "מהירות ממוצעת: $speed" else "Average speed: $speed"

    fun shareTextAvgPace(pace: String): String =
        if (isHebrew) "קצב ממוצע: $pace" else "Average pace: $pace"

    fun shareTextRun(speed: String, pace: String): String =
        if (isHebrew) "ריצה: $speed · $pace" else "Run: $speed · $pace"

    fun shareTextWalk(speed: String, pace: String): String =
        if (isHebrew) "הליכה: $speed · $pace" else "Walk: $speed · $pace"

    fun serverError(status: Int): String =
        if (isHebrew) "שגיאת שרת ($status)" else "Server error ($status)"

    fun phaseLabel(phase: IntervalPhase): String = when (phase) {
        IntervalPhase.WARMUP -> if (isHebrew) "חימום" else "Warm-up"
        IntervalPhase.RUN -> if (isHebrew) "ריצה קלה" else "Easy run"
        IntervalPhase.WALK -> if (isHebrew) "הליכה" else "Walk"
        IntervalPhase.COOLDOWN -> if (isHebrew) "שחרור" else "Cool-down"
        IntervalPhase.FREE_RUN -> if (isHebrew) "ריצה חופשית" else "Free run"
    }

    fun setLabel(set: Int, total: Int): String =
        if (isHebrew) "סט $set מתוך $total" else "Set $set of $total"

    fun sliderLabel(label: String, value: Int): String = "$label: $value"

    fun updateAvailableBody(tag: String): String =
        if (isHebrew) "גרסה $tag של Biobeat Run זמינה עכשיו באתר." else "Biobeat Run $tag is now available on the website."
}

fun appStringsFor(language: ResolvedLanguage): AppStrings =
    if (language.isHebrew()) hebrewAppStrings() else englishAppStrings()

fun hebrewAppStrings(): AppStrings = AppStrings(
    isHebrew = true,
    tabHome = "בית",
    tabPlan = "תוכנית",
    tabHistory = "היסטוריה",
    tabTeam = "צוות",
    back = "חזור",
    backChevron = "‹",
    profile = "פרופיל",
    appearance = "מראה האפליקציה",
    language = "שפה",
    startWorkout = "התחל אימון",
    start = "התחלה",
    streak = "רצף",
    workouts = "אימונים",
    plan = "תוכנית",
    freeRun = "ריצה חופשית",
    createWorkout = "יצירת אימון חדש",
    trainingTips = "טיפים לאימון",
    fullFiveWeekPlan = "לכל תוכנית 5 השבועות",
    trainingPlan = "תוכנית אימונים",
    threeWorkoutsPerWeek = "שלושה אימונים בשבוע · חימום ושחרור 5 דק'",
    myWorkouts = "האימונים שלי",
    extraTeamWorkouts = "אימוני צוות נוספים",
    intervals = "אינטרוולים",
    warmupCooldownFiveMin = "חימום ושחרור 5 דק'",
    outdoorGps = "מצב חוץ · GPS",
    treadmillIndoor = "מסילה / פנים",
    liveWorkout = "אימון חי",
    runTime = "זמן ריצה",
    lastInterval = "האינטרוול האחרון",
    treadmillDistanceMeters = "מרחק במטרים (מסילה)",
    finishAndSave = "סיום ושמירה",
    resume = "המשך",
    pause = "השהיה",
    skip = "דלג",
    finishWorkout = "סיום אימון",
    toSummary = "לסיכום",
    leaveWorkoutTitle = "לצאת מהאימון?",
    leaveWorkoutBody = "האימון ייעצר ולא יישמר.",
    leave = "יציאה",
    continueWorkout = "המשך אימון",
    profileUpdated = "הפרופיל עודכן בהצלחה",
    workoutSummary = "סיכום אימון",
    newBadgesTitle = "כל הכבוד! הישגים חדשים",
    distance = "מרחק",
    duration = "זמן",
    avgSpeed = "מהירות ממוצעת",
    avgPace = "קצב ממוצע",
    avgRunSpeed = "מהירות ריצה ממוצעת",
    avgWalkSpeed = "מהירות הליכה ממוצעת",
    runVsWalk = "ריצה מול הליכה",
    shareWorkout = "שיתוף האימון",
    sharePreparing = "מכין תמונה עם מפה…",
    backHome = "חזרה לבית",
    historyTitle = "היסטוריית אימונים",
    emptyHistory = "עדיין אין אימונים. האימון הראשון מחכה לכם!",
    teamTitle = "הצוות של ביוביט",
    ranking = "דירוג",
    members = "חברים",
    feed = "פיד",
    editProfile = "עריכת פרופיל",
    openLeaderboard = "פתח אתר ולוח מובילים",
    refreshFromServer = "רענון מהשרת",
    offlineSyncLater = "אין חיבור כרגע. הנתונים יסונכרנו כשהשרת יהיה זמין.",
    sortByPlan = "לפי התוכנית",
    sortByDistance = "מרחק כולל",
    sortByStreak = "רצף",
    defaultDepartment = "ביוביט",
    newWorkout = "אימון חדש",
    continueAfterPlan = "כדי להמשיך גם אחרי סוף התוכנית",
    workoutName = "שם האימון",
    warmup = "חימום",
    run = "ריצה",
    walk = "הליכה",
    repeats = "חזרות",
    cooldown = "שחרור",
    shareAsTeamWorkout = "שתף כאימון צוות",
    saveAndStart = "שמירה והתחלה",
    defaultCustomTitle = "אימון שלי",
    tipsSubtitle = "מתוך תוכנית Walk the Talk",
    basedOnAssessment = "בהתאם להערכת המצב",
    choose = "בחירה",
    loginTitle = "כניסה לביוביט ראן",
    verifyTitle = "אימות קוד",
    corporateEmailTitle = "אימות אימייל ארגוני",
    corporateOnly = "הכניסה מותרת לעובדי ביוביט בלבד (@bio-beat.com)",
    restoreHint = "אם כבר השתמשתם באפליקציה, הפרופיל והאימונים ישוחזרו אחרי האימות.",
    email = "אימייל",
    sendCode = "שלח קוד אימות",
    enterSentCode = "הזינו את הקוד שנשלח",
    codeSentTo = "הקוד נשלח אל",
    changeEmail = "שינוי אימייל",
    sixDigitCode = "קוד בן 6 ספרות",
    verifyAndContinue = "אמת והמשך",
    resendCode = "שלח קוד חדש",
    setupProfile = "הגדרת פרופיל",
    updateYourDetails = "עדכנו את הפרטים שלכם",
    welcomeFiveK = "ברוכים הבאים לתוכנית 5 ק\"מ",
    verifiedEmail = "אימייל מאומת",
    yourName = "השם שלכם",
    departmentOptional = "מחלקה / צוות בביוביט (אופציונלי)",
    chooseAvatar = "בחרו אווטאר",
    selectedAvatar = "האווטאר שנבחר",
    moreEmojis = "עוד אימוג'ים",
    collapseEmojis = "כווץ",
    chooseColor = "בחרו צבע",
    saveChanges = "שמור שינויים",
    letsStart = "יאללה, מתחילים",
    enterName = "נא להזין שם",
    marathonTitle = "מרתון תל אביב 2027",
    raceSubtitle = "5 ק\"מ · Walk the Talk",
    weeklyChallenge = "אתגר שבועי של צוות ביוביט",
    joinLeaderboard = "הצטרפו ללוח המובילים ולהורדת האפליקציה:",
    shareBrandLine = "BIOBEAT RUN  ·  WALK THE TALK",
    healthStartsWithUs = "הבריאות מתחילה בנו",
    joinLeaderboardAndDownload = "הצטרפו ללוח המובילים ולהורדת האפליקציה",
    distanceKm = "מרחק (ק\"מ)",
    currentSpeedKmh = "מהירות נוכחית (קמ\"ש)",
    avgSpeedKmh = "מהירות ממוצעת (קמ\"ש)",
    avgPaceMinKm = "קצב ממוצע (דק'/ק\"מ)",
    avgRunKmh = "ממוצע ריצה (קמ\"ש)",
    avgWalkKmh = "ממוצע הליכה (קמ\"ש)",
    kmUnit = "ק\"מ",
    kmhUnit = "קמ\"ש",
    minPerKmUnit = "דק'/ק\"מ",
    noServerConnection = "אין חיבור לשרת. בדקו את הרשת ונסו שוב.",
    loginAgain = "יש להתחבר מחדש",
    reauthBannerMessage = "נדרש אימות אימייל מחדש כדי לסנכרן אימונים ולהתחבר ללידרבורד. האימונים במכשיר נשמרים.",
    reauthBannerAction = "אמת אימייל מחדש",
    reauthManualHint = "לא רואים את האימונים שלך בלידרבורד? אמתו שוב את אימייל ה־BioBeat כדי להתחבר מחדש לשרת. האימונים במכשיר נשמרים ויעלו אוטומטית.",
    leaderboardLoadFailed = "לא הצלחנו לטעון את הלידרבורד מהשרת. בדקו את החיבור ונסו לרענן.",
    missingToken = "חסר אסימון התחברות",
    missingServerToken = "השרת לא החזיר אסימון התחברות",
    invalidServerResponse = "תשובת השרת לא תקינה",
    updateAvailableTitle = "גרסה חדשה זמינה!",
    updateOpenWebsite = "לעבור לאתר",
    updateLater = "אחר כך",
    tooManyAttempts = "יותר מדי ניסיונות. נסו שוב בעוד כמה דקות.",
    serverUnavailable = "השרת אינו זמין כרגע. נסו שוב מאוחר יותר.",
    emailRequired = "נא להזין כתובת אימייל",
    emailCorporateOnly = "הכניסה מותרת רק עם כתובת תקינה שמסתיימת ב-@bio-beat.com",
    otpRequired = "נא להזין קוד אימות בן 6 ספרות",
    workoutComplete = "אימון הושלם!",
    pausedStatus = "מושהה",
    halfwayEncouragement = "חצי מהמקטע מאחוריכם, תמשיכו!",
    lastIntervalEncouragement = "האינטרוול האחרון!",
    greatPaceEncouragement = "קצב ריצה מצוין!",
    activeWorkout = "אימון פעיל",
    shareDistance = "מרחק",
    shareTime = "זמן",
    sharePace = "קצב",
    shareSpeed = "מהירות",
    shareStart = "התחלה",
    shareEnd = "סיום",
    customWorkoutSubtitle = "אימון מותאם אישית",
    genericWorkout = "אימון",
    stretchNow = "עכשיו מתיחות",
    stretchNowSubtitle = "4 מתיחות קצרות לשחרור אחרי הריצה",
    stretchDone = "סיום",
    stretchOpenInBrowser = "פתח בדפדפן",
    stretchLoading = "טוען מתיחות…",
    stretchOffline = "אין חיבור. בדקו את הרשת ונסו שוב.",
    stretchRetry = "נסה שוב",
)

fun englishAppStrings(): AppStrings = AppStrings(
    isHebrew = false,
    tabHome = "Home",
    tabPlan = "Plan",
    tabHistory = "History",
    tabTeam = "Team",
    back = "Back",
    backChevron = "‹",
    profile = "Profile",
    appearance = "Appearance",
    language = "Language",
    startWorkout = "Start workout",
    start = "Start",
    streak = "Streak",
    workouts = "Workouts",
    plan = "Plan",
    freeRun = "Free run",
    createWorkout = "Create a new workout",
    trainingTips = "Training Tips",
    fullFiveWeekPlan = "See the full 5-week plan",
    trainingPlan = "Training plan",
    threeWorkoutsPerWeek = "Three workouts a week · 5 min warm-up and cool-down",
    myWorkouts = "My workouts",
    extraTeamWorkouts = "Extra team workouts",
    intervals = "Intervals",
    warmupCooldownFiveMin = "5 min warm-up and cool-down",
    outdoorGps = "Outdoor · GPS",
    treadmillIndoor = "Treadmill / indoor",
    liveWorkout = "Live workout",
    runTime = "Run time",
    lastInterval = "Last interval",
    treadmillDistanceMeters = "Distance in meters (treadmill)",
    finishAndSave = "Finish and save",
    resume = "Resume",
    pause = "Pause",
    skip = "Skip",
    finishWorkout = "Finish workout",
    toSummary = "View summary",
    leaveWorkoutTitle = "Leave the workout?",
    leaveWorkoutBody = "The workout will stop and will not be saved.",
    leave = "Leave",
    continueWorkout = "Keep training",
    profileUpdated = "Profile updated successfully",
    workoutSummary = "Workout summary",
    newBadgesTitle = "Well done! New achievements",
    distance = "Distance",
    duration = "Time",
    avgSpeed = "Average speed",
    avgPace = "Average pace",
    avgRunSpeed = "Average run speed",
    avgWalkSpeed = "Average walk speed",
    runVsWalk = "Run vs walk",
    shareWorkout = "Share workout",
    sharePreparing = "Preparing map image…",
    backHome = "Back to home",
    historyTitle = "Workout history",
    emptyHistory = "No workouts yet. Your first workout is waiting!",
    teamTitle = "The Biobeat team",
    ranking = "Ranking",
    members = "Members",
    feed = "Feed",
    editProfile = "Edit profile",
    openLeaderboard = "Open site and leaderboard",
    refreshFromServer = "Refresh from server",
    offlineSyncLater = "No connection right now. Data will sync when the server is available.",
    sortByPlan = "By plan",
    sortByDistance = "Total distance",
    sortByStreak = "Streak",
    defaultDepartment = "Biobeat",
    newWorkout = "New workout",
    continueAfterPlan = "Keep training after the plan ends",
    workoutName = "Workout name",
    warmup = "Warm-up",
    run = "Run",
    walk = "Walk",
    repeats = "Repeats",
    cooldown = "Cool-down",
    shareAsTeamWorkout = "Share as a team workout",
    saveAndStart = "Save and start",
    defaultCustomTitle = "My workout",
    tipsSubtitle = "From the Walk the Talk plan",
    basedOnAssessment = "Based on the assessment",
    choose = "Choose",
    loginTitle = "Sign in to Biobeat Run",
    verifyTitle = "Verify code",
    corporateEmailTitle = "Corporate email verification",
    corporateOnly = "Access is limited to Biobeat employees (@bio-beat.com)",
    restoreHint = "If you already used the app, your profile and workouts will be restored after verification.",
    email = "Email",
    sendCode = "Send verification code",
    enterSentCode = "Enter the code that was sent",
    codeSentTo = "The code was sent to",
    changeEmail = "Change email",
    sixDigitCode = "6-digit code",
    verifyAndContinue = "Verify and continue",
    resendCode = "Send a new code",
    setupProfile = "Set up profile",
    updateYourDetails = "Update your details",
    welcomeFiveK = "Welcome to the 5K plan",
    verifiedEmail = "Verified email",
    yourName = "Your name",
    departmentOptional = "Department / Biobeat team (optional)",
    chooseAvatar = "Choose an avatar",
    selectedAvatar = "Selected avatar",
    moreEmojis = "More emojis",
    collapseEmojis = "Collapse",
    chooseColor = "Choose a color",
    saveChanges = "Save changes",
    letsStart = "Let's get started",
    enterName = "Please enter a name",
    marathonTitle = "Tel Aviv Marathon 2027",
    raceSubtitle = "5K · Walk the Talk",
    weeklyChallenge = "Biobeat team weekly challenge",
    joinLeaderboard = "Join the leaderboard and download the app:",
    shareBrandLine = "BIOBEAT RUN  ·  WALK THE TALK",
    healthStartsWithUs = "Health starts with us",
    joinLeaderboardAndDownload = "Join the leaderboard and download the app",
    distanceKm = "Distance (km)",
    currentSpeedKmh = "Current speed (km/h)",
    avgSpeedKmh = "Average speed (km/h)",
    avgPaceMinKm = "Average pace (min/km)",
    avgRunKmh = "Average run (km/h)",
    avgWalkKmh = "Average walk (km/h)",
    kmUnit = "km",
    kmhUnit = "km/h",
    minPerKmUnit = "min/km",
    noServerConnection = "No server connection. Check your network and try again.",
    loginAgain = "Please sign in again",
    reauthBannerMessage = "Please re-verify your BioBeat email to sync workouts and reconnect to the leaderboard. Local workouts are kept.",
    reauthBannerAction = "Re-verify email",
    reauthManualHint = "Don't see your workouts on the leaderboard? Re-verify your BioBeat email to reconnect to the server. Workouts on this device are kept and will upload automatically.",
    leaderboardLoadFailed = "Could not load the leaderboard from the server. Check your connection and refresh.",
    missingToken = "Missing sign-in token",
    missingServerToken = "The server did not return a sign-in token",
    invalidServerResponse = "The server response was invalid",
    updateAvailableTitle = "New version available!",
    updateOpenWebsite = "Open website",
    updateLater = "Later",
    tooManyAttempts = "Too many attempts. Try again in a few minutes.",
    serverUnavailable = "The server is unavailable right now. Try again later.",
    emailRequired = "Please enter an email address",
    emailCorporateOnly = "Access is allowed only with a valid address ending in @bio-beat.com",
    otpRequired = "Please enter the 6-digit verification code",
    workoutComplete = "Workout complete!",
    pausedStatus = "Paused",
    halfwayEncouragement = "You're halfway there, keep going!",
    lastIntervalEncouragement = "Last interval!",
    greatPaceEncouragement = "Great running pace!",
    activeWorkout = "Active workout",
    shareDistance = "Distance",
    shareTime = "Time",
    sharePace = "Pace",
    shareSpeed = "Speed",
    shareStart = "Start",
    shareEnd = "Finish",
    customWorkoutSubtitle = "Custom workout",
    genericWorkout = "Workout",
    stretchNow = "Stretch Now",
    stretchNowSubtitle = "4 quick post-run stretches",
    stretchDone = "Done",
    stretchOpenInBrowser = "Open in browser",
    stretchLoading = "Loading stretches…",
    stretchOffline = "No connection. Check your network and try again.",
    stretchRetry = "Try again",
)
