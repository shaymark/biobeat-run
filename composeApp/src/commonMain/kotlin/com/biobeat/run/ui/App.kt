package com.biobeat.run.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.data.AppRepository
import com.biobeat.run.data.FeedItem
import com.biobeat.run.data.LeaderboardMember
import com.biobeat.run.data.LeaderboardResponse
import com.biobeat.run.data.TeamExtraWorkout
import com.biobeat.run.domain.Badges
import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.CustomWorkoutDraft
import com.biobeat.run.domain.Gamification
import com.biobeat.run.domain.PlanAdherence
import com.biobeat.run.domain.SpeedStats
import com.biobeat.run.domain.TrainingPlan
import com.biobeat.run.domain.UserProfile
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.domain.WorkoutKind
import com.biobeat.run.domain.formatDistanceKm
import com.biobeat.run.domain.formatDuration
import com.biobeat.run.domain.formatFreeRunPace
import com.biobeat.run.domain.formatKmh
import com.biobeat.run.domain.formatPace
import com.biobeat.run.domain.overallAverageKmh
import com.biobeat.run.domain.phaseLabelHe
import com.biobeat.run.domain.toDefinition
import com.biobeat.run.domain.toRouteShareImageSpec
import com.biobeat.run.platform.PlatformBackHandler
import com.biobeat.run.platform.currentTimeMillis
import com.biobeat.run.platform.openUrl
import com.biobeat.run.platform.randomId
import com.biobeat.run.platform.renderRouteSharePng
import com.biobeat.run.platform.shareWorkout
import com.biobeat.run.workout.WorkoutRuntime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Tab { HOME, PLAN, HISTORY, SOCIAL }

private sealed class Overlay {
    data object None : Overlay()
    data class Start(val workout: WorkoutDefinition) : Overlay()
    data object Live : Overlay()
    data class Summary(val workout: CompletedWorkout, val newBadges: Set<String>) : Overlay()
    data class HistoryDetail(val workout: CompletedWorkout) : Overlay()
    data object Custom : Overlay()
    data object Tips : Overlay()
    data class Flexible(val workout: WorkoutDefinition) : Overlay()
    data object EditProfile : Overlay()
}

@Composable
fun BiobeatRunApp() {
    val repo = remember { AppRepository() }
    val persisted by repo.state.collectAsState()
    BiobeatTheme(
        themeMode = persisted.themeMode,
        onThemeModeChange = { repo.setThemeMode(it) },
    ) {
        val scope = rememberCoroutineScope()
        val runtime = remember { WorkoutRuntime(scope) }
        var tab by remember { mutableStateOf(Tab.HOME) }
        var overlay by remember { mutableStateOf<Overlay>(Overlay.None) }
        var social by remember { mutableStateOf(persisted.cachedLeaderboard) }
        var teamPlan by remember { mutableStateOf(persisted.cachedTeamPlan) }
        var outdoorDefault by remember { mutableStateOf(true) }
        var confirmLeaveWorkout by remember { mutableStateOf(false) }
        var profileSavedMessage by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(profileSavedMessage) {
            if (profileSavedMessage != null) {
                delay(2800)
                profileSavedMessage = null
            }
        }

        LaunchedEffect(persisted.profile?.email, persisted.profile?.token) {
            if (persisted.profile?.hasVerifiedEmail == true && !persisted.awaitingProfileSetup) {
                repo.joinIfNeeded()
                repo.syncPending()
                social = repo.refreshSocial() ?: social
                teamPlan = repo.refreshTeamPlan()
            }
        }

        val profile = persisted.profile
        if (profile?.hasVerifiedEmail != true) {
            EmailAuthScreen(
                existingEmailHint = profile?.email,
                themeMode = persisted.themeMode,
                onThemeModeChange = { repo.setThemeMode(it) },
                onRequestCode = { email -> repo.requestAuthCode(email) },
                onVerifyCode = { email, code -> repo.verifyAuthCode(email, code) },
            )
            return@BiobeatTheme
        }
        if (persisted.awaitingProfileSetup || profile.name.isBlank()) {
            ProfileEditorScreen(
                profile = profile,
                editing = false,
                themeMode = persisted.themeMode,
                onThemeModeChange = { repo.setThemeMode(it) },
                onSave = { name, department, emoji, color ->
                    repo.updateRemoteProfile(name, department, emoji, color)
                },
            )
            return@BiobeatTheme
        }

        fun saveLiveAndShowSummary() {
            runtime.complete(null)?.let { workout ->
                val badges = repo.addWorkout(workout)
                overlay = Overlay.Summary(workout, badges)
                scope.launch {
                    repo.syncPending()
                    social = repo.refreshSocial() ?: social
                }
            }
        }

        val shareDarkTheme = biobeatColors().isDark

        fun goBack() {
            if (confirmLeaveWorkout) {
                confirmLeaveWorkout = false
                return
            }
            when (overlay) {
                Overlay.Live -> {
                    val live = runtime.state.value
                    if (live?.finished == true && (live.outdoor || live.totalDistanceMeters >= 5)) {
                        saveLiveAndShowSummary()
                    } else {
                        confirmLeaveWorkout = true
                    }
                }
                Overlay.None -> Unit
                else -> overlay = Overlay.None
            }
        }

        PlatformBackHandler(enabled = overlay != Overlay.None || confirmLeaveWorkout) { goBack() }

        if (confirmLeaveWorkout) {
            AlertDialog(
                onDismissRequest = { confirmLeaveWorkout = false },
                title = { Text("לצאת מהאימון?", color = biobeatColors().onBackground, fontWeight = FontWeight.Bold) },
                text = { Text("האימון ייעצר ולא יישמר.", color = TextMuted) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmLeaveWorkout = false
                        runtime.discard()
                        overlay = Overlay.None
                    }) { Text("יציאה", color = StopRed, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmLeaveWorkout = false }) { Text("המשך אימון", color = Cyan) }
                },
            )
        }

        when (val current = overlay) {
            Overlay.None -> Scaffold(
                containerColor = Ice,
                bottomBar = {
                    AthleticBottomBar(tab.ordinal) { tab = Tab.entries[it] }
                },
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize().background(Ice)) {
                    Column(Modifier.fillMaxSize()) {
                        profileSavedMessage?.let { message ->
                            Text(
                                message,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Green)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            when (tab) {
                                Tab.HOME -> HomeScreen(
                                    profile = profile,
                                    workouts = persisted.workouts,
                                    social = social,
                                    onStart = { overlay = Overlay.Start(it) },
                                    onFreeRun = { overlay = Overlay.Start(TrainingPlan.freeRun()) },
                                    onCustom = { overlay = Overlay.Custom },
                                    onTips = { overlay = Overlay.Tips },
                                    onPlan = { tab = Tab.PLAN },
                                    onEditProfile = { overlay = Overlay.EditProfile },
                                )
                                Tab.PLAN -> PlanScreen(
                                    profile = profile,
                                    completedIds = Gamification.completedPlanIds(persisted.workouts),
                                    custom = persisted.customWorkouts,
                                    teamPlan = teamPlan,
                                    onStart = { workout ->
                                        overlay = if (workout.isFlexible) Overlay.Flexible(workout) else Overlay.Start(workout)
                                    },
                                    onTips = { overlay = Overlay.Tips },
                                    onEditProfile = { overlay = Overlay.EditProfile },
                                )
                                Tab.HISTORY -> HistoryScreen(
                                    profile = profile,
                                    workouts = persisted.workouts,
                                    onOpen = { overlay = Overlay.HistoryDetail(it) },
                                    onEditProfile = { overlay = Overlay.EditProfile },
                                )
                                Tab.SOCIAL -> SocialScreen(
                                    profile = profile,
                                    data = social,
                                    onRefresh = {
                                        scope.launch {
                                            repo.syncPending()
                                            social = repo.refreshSocial() ?: social
                                        }
                                    },
                                    onKudos = { id ->
                                        scope.launch {
                                            repo.sendKudos(id)
                                            social = repo.refreshSocial() ?: social
                                        }
                                    },
                                    onEditProfile = { overlay = Overlay.EditProfile },
                                )
                            }
                        }
                    }
                }
            }
            is Overlay.Start -> StartWorkoutScreen(
                workout = current.workout,
                outdoor = outdoorDefault,
                onOutdoor = { outdoorDefault = it },
                onBack = { overlay = Overlay.None },
                onStart = { withWarmup ->
                    runtime.start(current.workout, outdoorDefault, withWarmup)
                    overlay = Overlay.Live
                },
            )
            Overlay.Live -> LiveWorkoutScreen(
                runtime = runtime,
                onBack = { goBack() },
                onFinished = { workout ->
                    val badges = repo.addWorkout(workout)
                    overlay = Overlay.Summary(workout, badges)
                    scope.launch {
                        repo.syncPending()
                        social = repo.refreshSocial() ?: social
                    }
                },
            )
            is Overlay.Summary -> SummaryScreen(
                workout = current.workout,
                newBadges = current.newBadges,
                onShare = { shareCompleted(current.workout, shareDarkTheme) },
                onDone = { overlay = Overlay.None },
            )
            is Overlay.HistoryDetail -> SummaryScreen(
                workout = current.workout,
                newBadges = emptySet(),
                onShare = { shareCompleted(current.workout, shareDarkTheme) },
                onDone = { overlay = Overlay.None },
            )
            Overlay.Custom -> CustomWorkoutScreen(
                onBack = { overlay = Overlay.None },
                onSave = { draft, publish ->
                    repo.saveCustomWorkout(draft)
                    if (publish) scope.launch { repo.publishTeamWorkout(draft); teamPlan = repo.refreshTeamPlan() }
                    overlay = Overlay.Start(draft.toDefinition())
                },
            )
            Overlay.Tips -> TipsScreen { overlay = Overlay.None }
            is Overlay.Flexible -> FlexiblePickerScreen(
                workout = current.workout,
                onBack = { overlay = Overlay.None },
                onPick = { overlay = Overlay.Start(it.copy(id = current.workout.id, week = 5, day = current.workout.day, titleHe = current.workout.titleHe)) },
            )
            Overlay.EditProfile -> ProfileEditorScreen(
                profile = profile,
                editing = true,
                themeMode = persisted.themeMode,
                onThemeModeChange = { repo.setThemeMode(it) },
                onBack = { overlay = Overlay.None },
                onSave = { name, department, emoji, color ->
                    val error = repo.updateRemoteProfile(name, department, emoji, color)
                    if (error == null) {
                        social = repo.refreshSocial() ?: social
                        overlay = Overlay.None
                        profileSavedMessage = "הפרופיל עודכן בהצלחה"
                    }
                    error
                },
            )
        }
    }
}

private fun metricKm(meters: Double): String {
    val km = (meters / 1000.0 * 100).toInt() / 100.0
    return km.toString()
}

private fun metricKmh(kmh: Double): String {
    if (kmh <= 0.0 || kmh.isNaN()) return "0.0"
    val rounded = (kmh * 10).toInt() / 10.0
    return rounded.toString()
}

private fun daysUntilMarathon(): Int {
    val raceMs = 1_803_513_600_000L // 2027-02-26T00:00:00Z
    val remaining = raceMs - currentTimeMillis()
    return (remaining / 86_400_000L).toInt().coerceAtLeast(0)
}

private fun shareCompleted(workout: CompletedWorkout, dark: Boolean) {
    val run = SpeedStats(workout.runDistanceMeters, workout.runDurationSec)
    val walk = SpeedStats(workout.walkDistanceMeters, workout.walkDurationSec)
    val text = buildString {
        appendLine("Biobeat Run · Walk the Talk")
        appendLine(workout.titleHe)
        appendLine("מרחק: ${formatDistanceKm(workout.totalDistanceMeters)}")
        appendLine("זמן: ${formatDuration(workout.durationSec)}")
        if (workout.kind == WorkoutKind.FREE_RUN) {
            val avg = overallAverageKmh(workout.totalDistanceMeters, workout.durationSec)
            appendLine("מהירות ממוצעת: ${formatKmh(avg)}")
            appendLine("קצב ממוצע: ${formatFreeRunPace(workout.totalDistanceMeters, workout.durationSec)} דק'/ק\"מ")
        } else {
            appendLine("ריצה: ${formatKmh(run.kmh)} · ${formatPace(run.paceMinPerKm)}")
            appendLine("הליכה: ${formatKmh(walk.kmh)} · ${formatPace(walk.paceMinPerKm)}")
        }
        appendLine("הבריאות מתחילה בנו")
        appendLine("הצטרפו ללוח המובילים ולהורדת האפליקציה: $LEADERBOARD_URL")
    }
    val imagePng = if (workout.route.isNotEmpty()) {
        renderRouteSharePng(workout.toRouteShareImageSpec(dark))
    } else {
        null
    }
    shareWorkout("Biobeat Run", text, imagePng, workout.toRouteShareImageSpec(dark).fileName)
}

@Composable
private fun HomeScreen(
    profile: UserProfile,
    workouts: List<CompletedWorkout>,
    social: LeaderboardResponse?,
    onStart: (WorkoutDefinition) -> Unit,
    onFreeRun: () -> Unit,
    onCustom: () -> Unit,
    onTips: () -> Unit,
    onPlan: () -> Unit,
    onEditProfile: () -> Unit,
) {
    val days = daysUntilMarathon()
    val completed = Gamification.completedPlanIds(workouts)
    val next = TrainingPlan.workouts.firstOrNull { it.id !in completed } ?: TrainingPlan.workouts.last()
    val team = social?.teamStats
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            "שלום ${profile.name}",
            TrainingPlan.PROGRAM_SUBTITLE,
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MarathonHeroCard(days, TrainingPlan.SLOGAN)
            WorkoutCard(
                icon = "🏃",
                title = next.titleHe,
                subtitle = next.subtitleHe.ifBlank { next.notesHe },
            ) {
                PrimaryButton("התחל אימון") { onStart(next) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatChip("רצף", "${Gamification.streak(workouts)}")
                StatChip("אימונים", "${workouts.size}")
                StatChip("תוכנית", "${PlanAdherence.planAdherencePct(workouts)}%")
            }
            WeeklyKmMeter(team?.weeklyKm ?: 0.0, team?.weeklyGoalKm ?: 80.0, team?.weeklyWorkouts ?: 0)
            SecondaryButton("ריצה חופשית", onClick = onFreeRun)
            SecondaryButton("יצירת אימון חדש", onClick = onCustom)
            TextButton(onClick = onTips) { Text("טיפים לאימון", color = Cyan) }
            TextButton(onClick = onPlan) { Text("לכל תוכנית 5 השבועות", color = Cyan) }
        }
    }
}

@Composable
private fun PlanScreen(
    profile: UserProfile,
    completedIds: Set<String>,
    custom: List<CustomWorkoutDraft>,
    teamPlan: List<TeamExtraWorkout>,
    onStart: (WorkoutDefinition) -> Unit,
    onTips: () -> Unit,
    onEditProfile: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            "תוכנית אימונים",
            TrainingPlan.PROGRAM_TITLE,
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("שלושה אימונים בשבוע · חימום ושחרור 5 דק'", color = TextMuted)
            TrainingPlan.weeks.forEach { week ->
                IceCard {
                    Text("שבוע ${week.number}", fontWeight = FontWeight.Bold, color = biobeatColors().onBackground, fontSize = 18.sp)
                    Text(week.datesHe, color = TextMuted, fontSize = 14.sp)
                    week.noteHe?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, color = biobeatColors().onBackground, fontWeight = FontWeight.Bold)
                    }
                    TrainingPlan.weekWorkouts(week.number).forEach { workout ->
                        val done = workout.id in completedIds
                        Spacer(Modifier.height(10.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onStart(workout) }
                                .padding(vertical = 4.dp),
                        ) {
                            Text((if (done) "✓ " else "") + workout.titleHe, fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                            Text(workout.subtitleHe.ifBlank { workout.notesHe }, color = TextMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (custom.isNotEmpty()) {
                SectionTitle("האימונים שלי")
                custom.forEach { draft ->
                    WorkoutCard("👟", draft.title, "${draft.runMin} דק' ריצה + ${draft.walkMin} דק' הליכה × ${draft.repeats}") {
                        PrimaryButton("התחלה") { onStart(draft.toDefinition()) }
                    }
                }
            }
            if (teamPlan.isNotEmpty()) {
                SectionTitle("אימוני צוות נוספים")
                teamPlan.forEach { extra ->
                    WorkoutCard("🏃", extra.title, "${extra.runMin}+${extra.walkMin} × ${extra.repeats}") {
                        PrimaryButton("התחלה") {
                            onStart(
                                CustomWorkoutDraft(extra.id, extra.title, extra.warmupMin, extra.runMin, extra.walkMin, extra.repeats, extra.cooldownMin)
                                    .toDefinition()
                                    .copy(kind = WorkoutKind.TEAM_EXTRA),
                            )
                        }
                    }
                }
            }
            TextButton(onClick = onTips) { Text("טיפים לאימון מהפוסטר", color = Cyan) }
        }
    }
}

@Composable
private fun StartWorkoutScreen(
    workout: WorkoutDefinition,
    outdoor: Boolean,
    onOutdoor: (Boolean) -> Unit,
    onBack: () -> Unit,
    onStart: (Boolean) -> Unit,
) {
    var warmup by remember { mutableStateOf(workout.kind != WorkoutKind.FREE_RUN) }
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(workout.titleHe, workout.subtitleHe, onBack = onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (workout.notesHe.isNotBlank()) {
                    IceCard { Text(workout.notesHe, color = TextMuted) }
                }
                if (workout.kind != WorkoutKind.FREE_RUN) {
                    IceCard {
                        Text("אינטרוולים", fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                        workout.buildIntervals(warmup).forEach { spec ->
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(phaseLabelHe(spec.phase), fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                                Text(formatDuration(spec.durationSec), color = TextMuted)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("חימום ושחרור 5 דק'", modifier = Modifier.weight(1f), color = biobeatColors().onBackground)
                        Switch(warmup, { warmup = it })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (outdoor) "מצב חוץ · GPS" else "מסילה / פנים", modifier = Modifier.weight(1f), color = biobeatColors().onBackground)
                    Switch(outdoor, onOutdoor)
                }
                PrimaryButton("התחל אימון") { onStart(warmup) }
            }
        }
    }
}

@Composable
private fun LiveWorkoutScreen(
    runtime: WorkoutRuntime,
    onBack: () -> Unit,
    onFinished: (CompletedWorkout) -> Unit,
) {
    val live by runtime.state.collectAsState()
    val state = live ?: return
    val phase = state.snapshot.phase
    var confirmDistance by remember { mutableStateOf("") }
    var askDistance by remember { mutableStateOf(false) }
    val currentSpec = state.snapshot.current
    val openEnded = state.snapshot.isOpenEnded || state.definition.kind == WorkoutKind.FREE_RUN
    val intervalProgress = if (currentSpec == null || currentSpec.durationSec <= 0 || openEnded) 1f
    else 1f - (state.snapshot.remainingSec.toFloat() / currentSpec.durationSec.toFloat())
    AthleticScreen {
        Column(Modifier.fillMaxSize()) {
            NavyHeader("אימון חי", phaseLabelHe(phase), onBack = onBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                state.snapshot.setLabel?.let { Text(it, color = TextMuted) }
                Spacer(Modifier.height(8.dp))
                LiveTimer(state.snapshot.displayTimerLabel, phase)
                Spacer(Modifier.height(8.dp))
                if (openEnded) {
                    Text("זמן ריצה", color = TextMuted)
                } else {
                    val next = state.snapshot.next
                    Text(
                        if (next != null) "הבא: ${next.durationSec / 60} דק' ${phaseLabelHe(next.phase)}" else "האינטרוול האחרון",
                        color = TextMuted,
                    )
                    Spacer(Modifier.height(14.dp))
                    IntervalTimeline(state.snapshot.intervals, state.snapshot.currentIndex, intervalProgress)
                }
                Spacer(Modifier.height(16.dp))
                val elapsedSec = state.snapshot.totalElapsedSec
                MetricGrid(
                    distance = metricKm(state.totalDistanceMeters),
                    currentSpeed = metricKmh(state.currentSpeedKmh),
                    avgRun = metricKmh(state.avgRunKmh),
                    avgWalk = metricKmh(state.avgWalkKmh),
                    freeRun = openEnded,
                    avgSpeed = metricKmh(overallAverageKmh(state.totalDistanceMeters, elapsedSec)),
                    avgPace = formatFreeRunPace(state.totalDistanceMeters, elapsedSec),
                )
                state.encouragement?.let {
                    Text(it, color = biobeatColors().onBackground, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                if (askDistance) {
                    OutlinedTextField(confirmDistance, { confirmDistance = it }, label = { Text("מרחק במטרים (מסילה)") })
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("סיום ושמירה") {
                        val meters = confirmDistance.toDoubleOrNull()
                        runtime.complete(meters)?.let(onFinished)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (state.snapshot.paused) {
                            GreenButton("המשך", Modifier.weight(1f)) { runtime.resume() }
                        } else {
                            SlateButton("השהיה", Modifier.weight(1f)) { runtime.pause() }
                        }
                        if (!openEnded) {
                            SecondaryButton("דלג", Modifier.weight(1f)) { runtime.skip() }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    StopButton("סיום אימון") {
                        if (!state.outdoor && state.totalDistanceMeters < 5) askDistance = true
                        else runtime.complete(null)?.let(onFinished)
                    }
                }
                if (state.finished && !askDistance) {
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("לסיכום") { runtime.complete(null)?.let(onFinished) }
                }
            }
        }
    }
}

@Composable
private fun SummaryScreen(
    workout: CompletedWorkout,
    newBadges: Set<String>,
    onShare: () -> Unit,
    onDone: () -> Unit,
) {
    val run = SpeedStats(workout.runDistanceMeters, workout.runDurationSec)
    val walk = SpeedStats(workout.walkDistanceMeters, workout.walkDurationSec)
    val freeRun = workout.kind == WorkoutKind.FREE_RUN
    val overallAvg = overallAverageKmh(workout.totalDistanceMeters, workout.durationSec)
    val overallPace = formatFreeRunPace(workout.totalDistanceMeters, workout.durationSec)
    val total = (workout.runDistanceMeters + workout.walkDistanceMeters).coerceAtLeast(1.0)
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader("סיכום אימון", workout.titleHe, onBack = onDone)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (newBadges.isNotEmpty()) {
                    IceCard {
                        Text("כל הכבוד! הישגים חדשים", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = biobeatColors().onBackground)
                        newBadges.mapNotNull { Badges.byId(it) }.forEach { Text("${it.emoji} ${it.titleHe}", color = biobeatColors().onBackground) }
                    }
                }
                var tiles by remember(workout.id) { mutableStateOf<List<OsmTile>>(emptyList()) }
                LaunchedEffect(workout.id, workout.route.size) {
                    tiles = loadOsmTiles(workout.route)
                }
                RouteMap(workout.route, Modifier.fillMaxWidth().height(220.dp), tiles)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatChip("מרחק", formatDistanceKm(workout.totalDistanceMeters))
                    StatChip("זמן", formatDuration(workout.durationSec))
                }
                IceCard {
                    if (freeRun) {
                        KeyValueRow("מהירות ממוצעת", formatKmh(overallAvg))
                        KeyValueRow("קצב ממוצע", if (overallPace == "--:--") "--:--" else "$overallPace דק'/ק\"מ")
                    } else {
                        KeyValueRow("מהירות ריצה ממוצעת", "${formatKmh(run.kmh)} · ${formatPace(run.paceMinPerKm)}")
                        KeyValueRow("מהירות הליכה ממוצעת", "${formatKmh(walk.kmh)} · ${formatPace(walk.paceMinPerKm)}")
                        Spacer(Modifier.height(8.dp))
                        Text("ריצה מול הליכה", color = biobeatColors().onBackground)
                        LinearProgressIndicator(
                            progress = { (workout.runDistanceMeters / total).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Cyan,
                            trackColor = BorderSubtle,
                        )
                    }
                }
                ShareWorkoutCard(
                    title = workout.titleHe,
                    distance = formatDistanceKm(workout.totalDistanceMeters),
                    duration = formatDuration(workout.durationSec),
                    runLine = if (freeRun) {
                        "ממוצע ${formatKmh(overallAvg)} · קצב ${if (overallPace == "--:--") "--:--" else "$overallPace דק'/ק\"מ"}"
                    } else {
                        "ריצה ${formatKmh(run.kmh)} · ${formatPace(run.paceMinPerKm)}"
                    },
                    walkLine = if (freeRun) null else "הליכה ${formatKmh(walk.kmh)} · ${formatPace(walk.paceMinPerKm)}",
                )
                PrimaryButton("שיתוף האימון", onClick = onShare)
                SecondaryButton("חזרה לבית", onClick = onDone)
            }
        }
    }
}

@Composable
private fun HistoryScreen(
    profile: UserProfile,
    workouts: List<CompletedWorkout>,
    onOpen: (CompletedWorkout) -> Unit,
    onEditProfile: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            "היסטוריית אימונים",
            "${workouts.size} אימונים שמורים",
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (workouts.isEmpty()) Text("עדיין אין אימונים. האימון הראשון מחכה לכם!", color = TextMuted)
            workouts.forEach { workout ->
                WorkoutCard(
                    icon = if (workout.outdoor) "📍" else "👟",
                    title = workout.titleHe,
                    subtitle = "${formatDistanceKm(workout.totalDistanceMeters)} · ${formatDuration(workout.durationSec)}",
                    onClick = { onOpen(workout) },
                )
            }
        }
    }
}

@Composable
private fun SocialScreen(
    profile: UserProfile,
    data: LeaderboardResponse?,
    onRefresh: () -> Unit,
    onKudos: (String) -> Unit,
    onEditProfile: () -> Unit,
) {
    var sub by remember { mutableIntStateOf(0) }
    var sort by remember { mutableStateOf("plan") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            "הצוות של ביוביט",
            "Walk the Talk",
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(sub == 0, { sub = 0 }, { Text("דירוג") })
                FilterChip(sub == 1, { sub = 1 }, { Text("חברים") })
                FilterChip(sub == 2, { sub = 2 }, { Text("פיד") })
            }
            WeeklyKmMeter(data?.teamStats?.weeklyKm ?: 0.0, data?.teamStats?.weeklyGoalKm ?: 80.0, data?.teamStats?.weeklyWorkouts ?: 0)
            SecondaryButton("עריכת פרופיל", onClick = onEditProfile)
            SecondaryButton("פתח אתר ולוח מובילים") { openUrl(LEADERBOARD_URL) }
            TextButton(onClick = onRefresh) { Text("רענון מהשרת", color = Cyan) }
            if (data == null) {
                Text("אין חיבור כרגע. הנתונים יסונכרנו כשהשרת יהיה זמין.", color = TextMuted)
            }
            when (sub) {
                0 -> LeaderboardPane(data?.members.orEmpty(), sort) { sort = it }
                1 -> MembersPane(data?.members.orEmpty())
                else -> FeedPane(data?.feed.orEmpty(), onKudos)
            }
        }
    }
}

@Composable
private fun LeaderboardPane(members: List<LeaderboardMember>, sort: String, onSort: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(sort == "plan", { onSort("plan") }, { Text("לפי התוכנית") })
        FilterChip(sort == "km", { onSort("km") }, { Text("מרחק כולל") })
        FilterChip(sort == "streak", { onSort("streak") }, { Text("רצף") })
    }
    val ranked = when (sort) {
        "km" -> members.sortedByDescending { it.totalKm }
        "streak" -> members.sortedByDescending { it.streak }
        else -> members.sortedByDescending { it.adherenceScore }
    }
    AthleticPodium(
        ranked.take(3).map { member ->
            PodiumMember(
                name = member.name,
                emoji = member.avatarEmoji,
                color = member.avatarColor,
                detail = "${member.planAdherencePct}% · ${member.totalKm} ק\"מ",
            )
        },
    )
    ranked.drop(3).forEachIndexed { index, member ->
        IceCard {
            Text("${index + 4}. ${member.name} · ${member.planAdherencePct}% תוכנית · רצף ${member.streak}", color = biobeatColors().onBackground)
        }
    }
}

@Composable
private fun MembersPane(members: List<LeaderboardMember>) {
    members.forEach { member ->
        IceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarBubble(member.avatarEmoji, member.avatarColor)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(member.name, fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                    Text("${member.department.ifBlank { "ביוביט" }} · ${member.totalWorkouts} אימונים · ${member.planAdherencePct}% · ${member.totalKm} ק\"מ", color = TextMuted, fontSize = 13.sp)
                    member.lastWorkoutTitle?.let { Text("אחרון: $it", color = Cyan, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun FeedPane(feed: List<FeedItem>, onKudos: (String) -> Unit) {
    feed.forEach { item ->
        IceCard {
            Text("${item.avatarEmoji} ${item.userName}", fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
            Text(item.titleHe, color = biobeatColors().onBackground)
            Text("${item.distanceKm} ק\"מ · ריצה ${item.avgRunKmh} קמ\"ש · הליכה ${item.avgWalkKmh} קמ\"ש", color = TextMuted, fontSize = 13.sp)
            TextButton(onClick = { onKudos(item.workoutId) }) { Text("עידוד · ${item.kudosCount}", color = Cyan) }
        }
    }
}

@Composable
private fun CustomWorkoutScreen(onBack: () -> Unit, onSave: (CustomWorkoutDraft, Boolean) -> Unit) {
    var title by remember { mutableStateOf("אימון שלי") }
    var warmup by remember { mutableIntStateOf(5) }
    var run by remember { mutableIntStateOf(5) }
    var walk by remember { mutableIntStateOf(2) }
    var repeats by remember { mutableIntStateOf(4) }
    var cooldown by remember { mutableIntStateOf(5) }
    var publish by remember { mutableStateOf(false) }
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader("אימון חדש", "כדי להמשיך גם אחרי סוף התוכנית", onBack = onBack)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("שם האימון") }, modifier = Modifier.fillMaxWidth())
                MinuteSlider("חימום", warmup) { warmup = it }
                MinuteSlider("ריצה", run) { run = it }
                MinuteSlider("הליכה", walk) { walk = it }
                MinuteSlider("חזרות", repeats, 1, 12) { repeats = it }
                MinuteSlider("שחרור", cooldown) { cooldown = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("שתף כאימון צוות", modifier = Modifier.weight(1f), color = biobeatColors().onBackground)
                    Switch(publish, { publish = it })
                }
                PrimaryButton("שמירה והתחלה") {
                    onSave(CustomWorkoutDraft(randomId(), title.ifBlank { "אימון שלי" }, warmup, run, walk, repeats, cooldown), publish)
                }
            }
        }
    }
}

@Composable
private fun MinuteSlider(label: String, value: Int, min: Int = 0, max: Int = 20, onChange: (Int) -> Unit) {
    Text("$label: $value", color = biobeatColors().onBackground)
    Slider(value.toFloat(), { onChange(it.toInt()) }, valueRange = min.toFloat()..max.toFloat(), steps = (max - min - 1).coerceAtLeast(0))
}

@Composable
private fun TipsScreen(onBack: () -> Unit) {
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader("טיפים לאימון", "מתוך תוכנית Walk the Talk", onBack = onBack)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TrainingPlan.tipsHe.forEach { tip ->
                    IceCard { Text(tip, color = biobeatColors().onBackground) }
                }
            }
        }
    }
}

@Composable
private fun FlexiblePickerScreen(
    workout: WorkoutDefinition,
    onBack: () -> Unit,
    onPick: (WorkoutDefinition) -> Unit,
) {
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(workout.titleHe, "בהתאם להערכת המצב", onBack = onBack)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TrainingPlan.assessmentFollowUpPresets().forEach { preset ->
                    WorkoutCard("🏃", preset.titleHe, preset.subtitleHe) {
                        PrimaryButton("בחירה") { onPick(preset) }
                    }
                }
            }
        }
    }
}
