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
import com.biobeat.run.domain.formatKmh
import com.biobeat.run.domain.formatPace
import com.biobeat.run.domain.phaseLabelHe
import com.biobeat.run.domain.toDefinition
import com.biobeat.run.platform.currentTimeMillis
import com.biobeat.run.platform.openUrl
import com.biobeat.run.platform.randomId
import com.biobeat.run.platform.shareWorkout
import com.biobeat.run.workout.WorkoutRuntime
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
}

@Composable
fun BiobeatRunApp() {
    BiobeatTheme {
        val repo = remember { AppRepository() }
        val scope = rememberCoroutineScope()
        val runtime = remember { WorkoutRuntime(scope) }
        val persisted by repo.state.collectAsState()
        var tab by remember { mutableStateOf(Tab.HOME) }
        var overlay by remember { mutableStateOf<Overlay>(Overlay.None) }
        var social by remember { mutableStateOf(persisted.cachedLeaderboard) }
        var teamPlan by remember { mutableStateOf(persisted.cachedTeamPlan) }
        var outdoorDefault by remember { mutableStateOf(true) }

        LaunchedEffect(persisted.profile?.deviceId) {
            if (persisted.profile != null) {
                repo.joinIfNeeded()
                repo.syncPending()
                social = repo.refreshSocial() ?: social
                teamPlan = repo.refreshTeamPlan()
            }
        }

        val profile = persisted.profile
        if (profile == null) {
            OnboardingScreen { name, department, emoji, color ->
                repo.saveProfile(
                    UserProfile(
                        name = name,
                        department = department,
                        avatarEmoji = emoji,
                        avatarColor = color,
                        deviceId = randomId(),
                    ),
                )
            }
            return@BiobeatTheme
        }

        when (val current = overlay) {
            Overlay.None -> Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    AthleticBottomBar(tab.ordinal) { tab = Tab.entries[it] }
                },
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    AthleticBackdrop()
                    when (tab) {
                        Tab.HOME -> HomeScreen(
                            profile = profile,
                            workouts = persisted.workouts,
                            badges = persisted.unlockedBadges,
                            social = social,
                            onStart = { overlay = Overlay.Start(it) },
                            onFreeRun = { overlay = Overlay.Start(TrainingPlan.freeRun()) },
                            onCustom = { overlay = Overlay.Custom },
                            onTips = { overlay = Overlay.Tips },
                            onPlan = { tab = Tab.PLAN },
                        )
                        Tab.PLAN -> PlanScreen(
                            completedIds = Gamification.completedPlanIds(persisted.workouts),
                            custom = persisted.customWorkouts,
                            teamPlan = teamPlan,
                            onStart = { workout ->
                                overlay = if (workout.isFlexible) Overlay.Flexible(workout) else Overlay.Start(workout)
                            },
                            onTips = { overlay = Overlay.Tips },
                        )
                        Tab.HISTORY -> HistoryScreen(persisted.workouts) { overlay = Overlay.HistoryDetail(it) }
                        Tab.SOCIAL -> SocialScreen(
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
                        )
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
                onShare = { shareCompleted(current.workout) },
                onDone = { overlay = Overlay.None },
            )
            is Overlay.HistoryDetail -> SummaryScreen(
                workout = current.workout,
                newBadges = emptySet(),
                onShare = { shareCompleted(current.workout) },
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
        }
    }
}

private fun daysUntilMarathon(): Int {
    val raceMs = 1_803_513_600_000L // 2027-02-26T00:00:00Z
    val remaining = raceMs - currentTimeMillis()
    return (remaining / 86_400_000L).toInt().coerceAtLeast(0)
}

private fun shareCompleted(workout: CompletedWorkout) {
    val run = SpeedStats(workout.runDistanceMeters, workout.runDurationSec)
    val walk = SpeedStats(workout.walkDistanceMeters, workout.walkDurationSec)
    val text = buildString {
        appendLine("Biobeat Run · Walk the Talk")
        appendLine(workout.titleHe)
        appendLine("מרחק: ${formatDistanceKm(workout.totalDistanceMeters)}")
        appendLine("זמן: ${formatDuration(workout.durationSec)}")
        appendLine("ריצה: ${formatKmh(run.kmh)} · ${formatPace(run.paceMinPerKm)}")
        appendLine("הליכה: ${formatKmh(walk.kmh)} · ${formatPace(walk.paceMinPerKm)}")
        appendLine("הבריאות מתחילה בנו")
        appendLine("הצטרפו ללוח המובילים ולהורדת האפליקציה: $LEADERBOARD_URL")
    }
    shareWorkout("Biobeat Run", text, null)
}

@Composable
private fun OnboardingScreen(onJoin: (String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🏃") }
    var color by remember { mutableStateOf("#00B4D8") }
    val emojis = listOf("🏃", "🚶", "💪", "🔥", "⭐", "🌟", "🎯", "❤️")
    val colors = listOf("#00B4D8", "#F59E0B", "#52B734", "#1A1044", "#6366F1")
    AthleticScreen {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        NavyHeader("Walk the Talk", TrainingPlan.SLOGAN)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BiobeatLogo(size = 84.dp, pulse = true)
            Text("ברוכים הבאים לתוכנית 5 ק\"מ", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
            Text(TrainingPlan.welcomeHe, color = TextMuted)
            OutlinedTextField(name, { name = it }, label = { Text("השם שלכם") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(department, { department = it }, label = { Text("מחלקה / צוות בביוביט (אופציונלי)") }, modifier = Modifier.fillMaxWidth())
            Text("בחרו אווטאר", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                emojis.forEach { item ->
                    Text(item, fontSize = 26.sp, modifier = Modifier.clickable { emoji = item }.background(if (emoji == item) RunCyanSoft else Color.White, RoundedCornerShape(12.dp)).padding(8.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colors.forEach { item ->
                    Box(Modifier.width(36.dp).height(36.dp).background(Color(parseHex(item)), RoundedCornerShape(18.dp)).clickable { color = item })
                }
            }
            PrimaryButton("יאללה, מתחילים") {
                if (name.isNotBlank()) onJoin(name.trim(), department.trim(), emoji, color)
            }
        }
    }
    }
}

@Composable
private fun HomeScreen(
    profile: UserProfile,
    workouts: List<CompletedWorkout>,
    badges: Set<String>,
    social: LeaderboardResponse?,
    onStart: (WorkoutDefinition) -> Unit,
    onFreeRun: () -> Unit,
    onCustom: () -> Unit,
    onTips: () -> Unit,
    onPlan: () -> Unit,
) {
    val days = daysUntilMarathon()
    val completed = Gamification.completedPlanIds(workouts)
    val next = TrainingPlan.workouts.firstOrNull { it.id !in completed } ?: TrainingPlan.workouts.last()
    val team = social?.teamStats
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        NavyHeader("שלום ${profile.name}", TrainingPlan.PROGRAM_SUBTITLE)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MarathonHeroCard(days, TrainingPlan.SLOGAN)
            WorkoutCard(
                icon = "🏃",
                title = next.titleHe,
                subtitle = next.subtitleHe.ifBlank { next.notesHe },
                accent = Cyan,
            ) {
                PrimaryButton("התחל אימון 🏃") { onStart(next) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatChip("רצף", "${Gamification.streak(workouts)}", Amber, "🔥")
                StatChip("אימונים", "${workouts.size}", Cyan, "👟")
                StatChip("ק\"מ", formatDistanceKm(workouts.sumOf { it.totalDistanceMeters }), Green, "📍")
                StatChip("תוכנית", "${PlanAdherence.planAdherencePct(workouts)}%", Navy, "🏆")
            }
            WeeklyKmMeter(team?.weeklyKm ?: 0.0, team?.weeklyGoalKm ?: 80.0, team?.weeklyWorkouts ?: 0)
            IceCard {
                Text("הישגים", fontWeight = FontWeight.Bold)
                Badges.all.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { badge ->
                            val unlocked = badge.id in badges
                            Column(
                                Modifier.weight(1f).background(if (unlocked) Color(0xFFFFF4D6) else Color(0xFFF1F1F5), RoundedCornerShape(12.dp)).padding(10.dp),
                            ) {
                                Text("${badge.emoji} ${badge.titleHe}", fontWeight = FontWeight.Bold, color = if (unlocked) Navy else TextMuted)
                                Text(badge.descriptionHe, fontSize = 12.sp, color = TextMuted)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            AmberButton("ריצה חופשית 👟", onClick = onFreeRun)
            PrimaryButton("יצירת אימון חדש", onClick = onCustom)
            TextButton(onClick = onTips) { Text("טיפים לאימון") }
            TextButton(onClick = onPlan) { Text("לכל תוכנית 5 השבועות") }
        }
    }
}

@Composable
private fun PlanScreen(
    completedIds: Set<String>,
    custom: List<CustomWorkoutDraft>,
    teamPlan: List<TeamExtraWorkout>,
    onStart: (WorkoutDefinition) -> Unit,
    onTips: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        NavyHeader("תוכנית אימונים", TrainingPlan.PROGRAM_TITLE)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(TrainingPlan.welcomeHe, color = TextMuted)
            TrainingPlan.weeks.forEach { week ->
                IceCard {
                    Text("שבוע ${week.number} · ${week.datesHe}", fontWeight = FontWeight.Bold, color = Navy)
                    week.noteHe?.let { Text(it, color = Amber, fontWeight = FontWeight.Bold) }
                    TrainingPlan.weekWorkouts(week.number).forEach { workout ->
                        val done = workout.id in completedIds
                        Spacer(Modifier.height(8.dp))
                        WorkoutCard(
                            icon = if (done) "🏆" else "⏱️",
                            title = workout.titleHe,
                            subtitle = workout.subtitleHe.ifBlank { workout.notesHe },
                            accent = if (done) Green else Cyan,
                            done = done,
                            onClick = { onStart(workout) },
                        )
                        if (workout.notesHe.isNotBlank() && workout.subtitleHe.isNotBlank()) {
                            Text(workout.notesHe, color = Cyan, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, start = 8.dp))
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
                    WorkoutCard("🔥", extra.title, "${extra.runMin}+${extra.walkMin} × ${extra.repeats}") {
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
            TextButton(onClick = onTips) { Text("טיפים לאימון מהפוסטר") }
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
        NavyHeader(workout.titleHe, workout.subtitleHe)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            IceCard {
                Text(workout.notesHe, color = TextMuted)
            }
            if (workout.kind != WorkoutKind.FREE_RUN) {
                Text("אינטרוולים", fontWeight = FontWeight.Bold)
                workout.buildIntervals(warmup).forEach { spec ->
                    WorkoutCard(
                        icon = when (spec.phase) {
                            com.biobeat.run.domain.IntervalPhase.RUN -> "🏃"
                            com.biobeat.run.domain.IntervalPhase.WALK -> "🚶"
                            com.biobeat.run.domain.IntervalPhase.WARMUP -> "🔥"
                            com.biobeat.run.domain.IntervalPhase.COOLDOWN -> "❄️"
                            else -> "👟"
                        },
                        title = phaseLabelHe(spec.phase),
                        subtitle = formatDuration(spec.durationSec),
                        accent = phaseColor(spec.phase),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("חימום ושחרור 5 דק'", modifier = Modifier.weight(1f))
                    Switch(warmup, { warmup = it })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (outdoor) "מצב חוץ · GPS" else "מסילה / פנים", modifier = Modifier.weight(1f))
                Switch(outdoor, onOutdoor)
            }
            PrimaryButton("התחל אימון 🏃") { onStart(warmup) }
            TextButton(onClick = onBack) { Text("חזרה") }
        }
    }
    }
}

@Composable
private fun LiveWorkoutScreen(runtime: WorkoutRuntime, onFinished: (CompletedWorkout) -> Unit) {
    val live by runtime.state.collectAsState()
    val state = live ?: return
    val phase = state.snapshot.phase
    var confirmDistance by remember { mutableStateOf("") }
    var askDistance by remember { mutableStateOf(false) }
    val currentSpec = state.snapshot.current
    val intervalProgress = if (currentSpec == null || currentSpec.durationSec <= 0) 1f
    else 1f - (state.snapshot.remainingSec.toFloat() / currentSpec.durationSec.toFloat())
    AthleticScreen(dark = true) {
        Box(Modifier.fillMaxSize().background(phaseColor(phase).copy(alpha = 0.28f)))
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(phaseLabelHe(phase), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            state.snapshot.setLabel?.let { Text(it, color = Color.White) }
            Spacer(Modifier.height(8.dp))
            PulseTimer(
                remainingLabel = formatDuration(state.snapshot.remainingSec),
                running = phase == com.biobeat.run.domain.IntervalPhase.RUN || phase == com.biobeat.run.domain.IntervalPhase.FREE_RUN,
                phase = phase,
            )
            val next = state.snapshot.next
            Text(
                if (next != null) "הבא: ${next.durationSec / 60} דק' ${phaseLabelHe(next.phase)}" else "האינטרוול האחרון",
                color = Color.White,
            )
            Spacer(Modifier.height(12.dp))
            IntervalTimeline(state.snapshot.intervals, state.snapshot.currentIndex, intervalProgress)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip("מרחק", formatDistanceKm(state.totalDistanceMeters), icon = "📍")
                StatChip("מהירות", formatKmh(state.currentSpeedKmh), Cyan, "🏃")
                StatChip("ריצה", formatKmh(state.avgRunKmh), Amber, "🔥")
                StatChip("הליכה", formatKmh(state.avgWalkKmh), Green, "🚶")
            }
            state.encouragement?.let { Text(it, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.weight(1f))
            if (askDistance) {
                OutlinedTextField(confirmDistance, { confirmDistance = it }, label = { Text("מרחק במטרים (מסילה)") })
                PrimaryButton("סיום ושמירה") {
                    val meters = confirmDistance.toDoubleOrNull()
                    runtime.complete(meters)?.let(onFinished)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PhaseButton(if (state.snapshot.paused) "המשך" else "השהיה", phase, Modifier.weight(1f)) {
                        if (state.snapshot.paused) runtime.resume() else runtime.pause()
                    }
                    AmberButton("דלג", Modifier.weight(1f)) { runtime.skip() }
                }
                Spacer(Modifier.height(8.dp))
                PrimaryButton("סיום אימון") {
                    if (!state.outdoor && state.totalDistanceMeters < 5) askDistance = true
                    else runtime.complete(null)?.let(onFinished)
                }
            }
            if (state.finished && !askDistance) {
                PrimaryButton("לסיכום") { runtime.complete(null)?.let(onFinished) }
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
    val total = (workout.runDistanceMeters + workout.walkDistanceMeters).coerceAtLeast(1.0)
    AthleticScreen {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        NavyHeader("סיכום אימון", workout.titleHe)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (newBadges.isNotEmpty()) {
                IceCard(accent = Amber) {
                    Text("🎉 כל הכבוד! הישגים חדשים", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    newBadges.mapNotNull { Badges.byId(it) }.forEach { Text("${it.emoji} ${it.titleHe}") }
                    Text("הבריאות מתחילה בנו — ממשיכים יחד.", color = Cyan)
                }
            }
            var tiles by remember(workout.id) { mutableStateOf<List<OsmTile>>(emptyList()) }
            LaunchedEffect(workout.id, workout.route.size) {
                tiles = loadOsmTiles(workout.route)
            }
            RouteMap(workout.route, Modifier.fillMaxWidth().height(240.dp), tiles)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip("מרחק", formatDistanceKm(workout.totalDistanceMeters), icon = "📍")
                StatChip("זמן", formatDuration(workout.durationSec), Amber, "⏱️")
            }
            IceCard {
                KeyValueRow("מהירות ריצה ממוצעת", "${formatKmh(run.kmh)} · ${formatPace(run.paceMinPerKm)}")
                KeyValueRow("מהירות הליכה ממוצעת", "${formatKmh(walk.kmh)} · ${formatPace(walk.paceMinPerKm)}")
                Spacer(Modifier.height(8.dp))
                Text("ריצה מול הליכה")
                LinearProgressIndicator(progress = { (workout.runDistanceMeters / total).toFloat() }, modifier = Modifier.fillMaxWidth().height(10.dp), color = Cyan, trackColor = Green)
            }
            ShareWorkoutCard(
                title = workout.titleHe,
                distance = formatDistanceKm(workout.totalDistanceMeters),
                duration = formatDuration(workout.durationSec),
                runLine = "ריצה ${formatKmh(run.kmh)} · ${formatPace(run.paceMinPerKm)}",
                walkLine = "הליכה ${formatKmh(walk.kmh)} · ${formatPace(walk.paceMinPerKm)}",
            )
            PrimaryButton("שיתוף האימון", onClick = onShare)
            PrimaryButton("חזרה לבית", onClick = onDone)
        }
    }
    }
}

@Composable
private fun HistoryScreen(workouts: List<CompletedWorkout>, onOpen: (CompletedWorkout) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        NavyHeader("היסטוריית אימונים", "${workouts.size} אימונים שמורים")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (workouts.isEmpty()) Text("עדיין אין אימונים. האימון הראשון מחכה לכם!", color = TextMuted)
            workouts.forEach { workout ->
                WorkoutCard(
                    icon = if (workout.outdoor) "📍" else "👟",
                    title = workout.titleHe,
                    subtitle = "${formatDistanceKm(workout.totalDistanceMeters)} · ${formatDuration(workout.durationSec)}",
                    accent = if (workout.outdoor) Cyan else Amber,
                    onClick = { onOpen(workout) },
                )
            }
        }
    }
}

@Composable
private fun SocialScreen(
    data: LeaderboardResponse?,
    onRefresh: () -> Unit,
    onKudos: (String) -> Unit,
) {
    var sub by remember { mutableIntStateOf(0) }
    var sort by remember { mutableStateOf("plan") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        NavyHeader("הצוות של ביוביט", "Walk the Talk")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(sub == 0, { sub = 0 }, { Text("דירוג") })
                FilterChip(sub == 1, { sub = 1 }, { Text("חברים") })
                FilterChip(sub == 2, { sub = 2 }, { Text("פיד") })
            }
            WeeklyKmMeter(data?.teamStats?.weeklyKm ?: 0.0, data?.teamStats?.weeklyGoalKm ?: 80.0, data?.teamStats?.weeklyWorkouts ?: 0)
            PrimaryButton("פתח אתר ולוח מובילים") { openUrl(LEADERBOARD_URL) }
            TextButton(onClick = onRefresh) { Text("רענון מהשרת") }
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
            Text("${index + 4}. ${member.avatarEmoji} ${member.name} · ${member.planAdherencePct}% תוכנית · רצף ${member.streak}")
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
                    Text(member.name, fontWeight = FontWeight.Bold)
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
            Text("${item.avatarEmoji} ${item.userName}", fontWeight = FontWeight.Bold)
            Text(item.titleHe)
            Text("${item.distanceKm} ק\"מ · ריצה ${item.avgRunKmh} קמ\"ש · הליכה ${item.avgWalkKmh} קמ\"ש", color = TextMuted, fontSize = 13.sp)
            TextButton(onClick = { onKudos(item.workoutId) }) { Text("👏 עידוד · ${item.kudosCount}") }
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
        NavyHeader("אימון חדש", "כדי להמשיך גם אחרי סוף התוכנית")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("שם האימון") }, modifier = Modifier.fillMaxWidth())
            MinuteSlider("חימום", warmup) { warmup = it }
            MinuteSlider("ריצה", run) { run = it }
            MinuteSlider("הליכה", walk) { walk = it }
            MinuteSlider("חזרות", repeats, 1, 12) { repeats = it }
            MinuteSlider("שחרור", cooldown) { cooldown = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("שתף כאימון צוות", modifier = Modifier.weight(1f))
                Switch(publish, { publish = it })
            }
            PrimaryButton("שמירה והתחלה") {
                onSave(CustomWorkoutDraft(randomId(), title.ifBlank { "אימון שלי" }, warmup, run, walk, repeats, cooldown), publish)
            }
            TextButton(onClick = onBack) { Text("חזרה") }
        }
    }
    }
}

@Composable
private fun MinuteSlider(label: String, value: Int, min: Int = 0, max: Int = 20, onChange: (Int) -> Unit) {
    Text("$label: $value")
    Slider(value.toFloat(), { onChange(it.toInt()) }, valueRange = min.toFloat()..max.toFloat(), steps = (max - min - 1).coerceAtLeast(0))
}

@Composable
private fun TipsScreen(onBack: () -> Unit) {
    AthleticScreen {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        NavyHeader("טיפים לאימון", "מתוך תוכנית Walk the Talk")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TrainingPlan.tipsHe.forEach { tip ->
                IceCard { Text("• $tip") }
            }
            TextButton(onClick = onBack) { Text("חזרה") }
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
        NavyHeader(workout.titleHe, "בהתאם להערכת המצב")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TrainingPlan.assessmentFollowUpPresets().forEach { preset ->
                WorkoutCard("🏃", preset.titleHe, preset.subtitleHe) {
                    PrimaryButton("בחירה") { onPick(preset) }
                }
            }
            TextButton(onClick = onBack) { Text("חזרה") }
        }
    }
    }
}
