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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.data.AppRepository
import com.biobeat.run.data.FeedItem
import com.biobeat.run.data.LeaderboardMember
import com.biobeat.run.data.LeaderboardResponse
import com.biobeat.run.data.TeamExtraWorkout
import com.biobeat.run.data.VersionResponse
import com.biobeat.run.domain.AppLocale
import com.biobeat.run.domain.Badges
import com.biobeat.run.domain.ResolvedLanguage
import com.biobeat.run.domain.CompletedWorkout
import com.biobeat.run.domain.CustomWorkoutDraft
import com.biobeat.run.domain.Gamification
import com.biobeat.run.domain.PlanAdherence
import com.biobeat.run.domain.SpeedStats
import com.biobeat.run.domain.TrainingPlan
import com.biobeat.run.domain.APP_VERSION_LABEL
import com.biobeat.run.domain.APP_VERSION_NAME
import com.biobeat.run.domain.WEBSITE_URL
import com.biobeat.run.domain.shouldShowUpdateDialog
import com.biobeat.run.domain.UserProfile
import com.biobeat.run.domain.WorkoutDefinition
import com.biobeat.run.domain.WorkoutKind
import com.biobeat.run.domain.displayNotes
import com.biobeat.run.domain.displaySubtitle
import com.biobeat.run.domain.displayTitle
import com.biobeat.run.domain.formatDistanceKm
import com.biobeat.run.domain.formatDuration
import com.biobeat.run.domain.formatFreeRunPace
import com.biobeat.run.domain.formatKmh
import com.biobeat.run.domain.formatPace
import com.biobeat.run.domain.isHebrew
import com.biobeat.run.domain.localizeStoredWorkoutTitle
import com.biobeat.run.domain.overallAverageKmh
import com.biobeat.run.domain.resolveAppLanguage
import com.biobeat.run.domain.toDefinition
import com.biobeat.run.domain.toRouteShareImageSpec
import com.biobeat.run.platform.PlatformBackHandler
import com.biobeat.run.platform.currentTimeMillis
import com.biobeat.run.platform.openUrl
import com.biobeat.run.platform.randomId
import com.biobeat.run.platform.renderRouteSharePng
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.biobeat.run.platform.shareWorkout
import com.biobeat.run.platform.systemLanguageCode
import com.biobeat.run.radio.RadioController
import com.biobeat.run.workout.AppWorkoutHolder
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
    data class Stretch(
        val workout: CompletedWorkout,
        val newBadges: Set<String>,
        val fromHistory: Boolean,
    ) : Overlay() {
        fun returnOverlay(): Overlay =
            if (fromHistory) HistoryDetail(workout) else Summary(workout, newBadges)
    }
    data object Custom : Overlay()
    data object Tips : Overlay()
    data class Flexible(val workout: WorkoutDefinition) : Overlay()
    data object EditProfile : Overlay()
}

@Composable
fun BiobeatRunApp() {
    val repo = remember { AppRepository() }
    val persisted by repo.state.collectAsState()
    val resolved = resolveAppLanguage(persisted.appLanguage, systemLanguageCode())
    val hebrew = resolved.isHebrew()
    val strings = appStringsFor(resolved)
    AppLocale.preference = persisted.appLanguage
    CompositionLocalProvider(
        LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalResolvedLanguage provides resolved,
        LocalAppStrings provides strings,
    ) {
        BiobeatTheme(
            themeMode = persisted.themeMode,
            onThemeModeChange = { repo.setThemeMode(it) },
        ) {
            val scope = rememberCoroutineScope()
            val runtime = AppWorkoutHolder.runtime
            val radio = remember { AppWorkoutHolder.radio }
            val liveState by runtime.state.collectAsState()
            var tab by remember { mutableStateOf(Tab.HOME) }
            var overlay by remember { mutableStateOf<Overlay>(Overlay.None) }
            var showRadioPicker by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                runtime.restoreIfNeeded()
            }

            LaunchedEffect(liveState != null, overlay) {
                if (liveState != null && overlay == Overlay.None) {
                    overlay = Overlay.Live
                }
            }
            var social by remember { mutableStateOf(persisted.cachedLeaderboard) }
            val socialLoadFailed by repo.socialLoadFailed.collectAsState()
            var teamPlan by remember { mutableStateOf(persisted.cachedTeamPlan) }
            var outdoorDefault by remember { mutableStateOf(true) }
            var confirmLeaveWorkout by remember { mutableStateOf(false) }
            var profileSavedMessage by remember { mutableStateOf<String?>(null) }
            var showReauth by remember { mutableStateOf(false) }
            var availableUpdate by remember { mutableStateOf<VersionResponse?>(null) }

            LaunchedEffect(Unit) {
                val update = repo.checkForUpdate() ?: return@LaunchedEffect
                if (shouldShowUpdateDialog(update.latestVersion, APP_VERSION_NAME, repo.state.value.dismissedUpdateVersion)) {
                    availableUpdate = update
                }
            }

            LaunchedEffect(profileSavedMessage) {
                if (profileSavedMessage != null) {
                    delay(2800)
                    profileSavedMessage = null
                }
            }

            LaunchedEffect(persisted.profile?.email, persisted.profile?.token, persisted.needsReauth, showReauth) {
                if (showReauth) return@LaunchedEffect
                if (persisted.profile?.hasVerifiedEmail == true && !persisted.awaitingProfileSetup) {
                    repo.joinIfNeeded()
                    repo.syncPending()
                    social = repo.refreshSocial() ?: social
                    teamPlan = repo.refreshTeamPlan()
                }
            }

            val profile = persisted.profile
            if (profile?.hasVerifiedEmail != true || showReauth) {
                EmailAuthScreen(
                    existingEmailHint = profile?.email,
                    themeMode = persisted.themeMode,
                    onThemeModeChange = { repo.setThemeMode(it) },
                    appLanguage = persisted.appLanguage,
                    onAppLanguageChange = { repo.setAppLanguage(it) },
                    onRequestCode = { email -> repo.requestAuthCode(email) },
                    onVerifyCode = { email, code ->
                        val err = repo.verifyAuthCode(email, code)
                        if (err == null) showReauth = false
                        err
                    },
                )
                UpdateAvailableDialog(availableUpdate, strings, onClose = { availableUpdate = null }, onDismissed = { repo.dismissUpdateVersion(it) })
                return@BiobeatTheme
            }
            if (persisted.awaitingProfileSetup || profile.name.isBlank()) {
                ProfileEditorScreen(
                    profile = profile,
                    editing = false,
                    themeMode = persisted.themeMode,
                    onThemeModeChange = { repo.setThemeMode(it) },
                    appLanguage = persisted.appLanguage,
                    onAppLanguageChange = { repo.setAppLanguage(it) },
                    onSave = { name, department, emoji, color ->
                        repo.updateRemoteProfile(name, department, emoji, color)
                    },
                )
                UpdateAvailableDialog(availableUpdate, strings, onClose = { availableUpdate = null }, onDismissed = { repo.dismissUpdateVersion(it) })
                return@BiobeatTheme
            }

            fun saveLiveAndShowSummary() {
                runtime.complete(null)?.let { workout ->
                    val badges = repo.addWorkout(workout)
                    runtime.clearFinishedSession()
                    overlay = Overlay.Summary(workout, badges)
                    scope.launch {
                        repo.syncPending()
                        social = repo.refreshSocial() ?: social
                    }
                }
            }

            val shareDarkTheme = biobeatColors().isDark

            fun goBack() {
                if (showRadioPicker) {
                    showRadioPicker = false
                    return
                }
                if (confirmLeaveWorkout) {
                    confirmLeaveWorkout = false
                    return
                }
                when (val current = overlay) {
                    Overlay.Live -> {
                        val live = runtime.state.value
                        if (live?.finished == true && (live.outdoor || live.totalDistanceMeters >= 5)) {
                            saveLiveAndShowSummary()
                        } else {
                            confirmLeaveWorkout = true
                        }
                    }
                    Overlay.None -> Unit
                    is Overlay.Stretch -> overlay = current.returnOverlay()
                    else -> overlay = Overlay.None
                }
            }

            PlatformBackHandler(enabled = overlay != Overlay.None || confirmLeaveWorkout || showRadioPicker) { goBack() }

            if (confirmLeaveWorkout) {
                AlertDialog(
                    onDismissRequest = { confirmLeaveWorkout = false },
                    title = { Text(strings.leaveWorkoutTitle, color = biobeatColors().onBackground, fontWeight = FontWeight.Bold) },
                    text = { Text(strings.leaveWorkoutBody, color = TextMuted) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmLeaveWorkout = false
                            runtime.discard()
                            overlay = Overlay.None
                        }) { Text(strings.leave, color = StopRed, fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmLeaveWorkout = false }) { Text(strings.continueWorkout, color = Cyan) }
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
                            if (persisted.needsReauth) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StopRed)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        strings.reauthBannerMessage,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { showReauth = true },
                                        colors = ButtonDefaults.textButtonColors(
                                            containerColor = Color.White,
                                            contentColor = StopRed,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            strings.reauthBannerAction,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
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
                                        radio = radio,
                                        onOpenRadio = { showRadioPicker = true },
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
                                        needsReauth = persisted.needsReauth,
                                        loadFailed = socialLoadFailed,
                                        onReverify = { showReauth = true },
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
                    radio = radio,
                    onOpenRadio = { showRadioPicker = true },
                    onBack = { goBack() },
                    onFinished = { workout ->
                        val badges = repo.addWorkout(workout)
                        runtime.clearFinishedSession()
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
                    onShare = { shareCompleted(current.workout, shareDarkTheme, hebrew) },
                    onStretch = {
                        overlay = Overlay.Stretch(current.workout, current.newBadges, fromHistory = false)
                    },
                    onDone = { overlay = Overlay.None },
                )
                is Overlay.HistoryDetail -> SummaryScreen(
                    workout = current.workout,
                    newBadges = emptySet(),
                    onShare = { shareCompleted(current.workout, shareDarkTheme, hebrew) },
                    onStretch = {
                        overlay = Overlay.Stretch(current.workout, emptySet(), fromHistory = true)
                    },
                    onDone = { overlay = Overlay.None },
                )
                is Overlay.Stretch -> StretchScreen(
                    onDone = { overlay = current.returnOverlay() },
                )
                Overlay.Custom -> CustomWorkoutScreen(
                    onBack = { overlay = Overlay.None },
                    onSave = { draft, publish ->
                        repo.saveCustomWorkout(draft, publishToTeam = publish)
                        if (publish) scope.launch { repo.publishTeamWorkout(draft); teamPlan = repo.refreshTeamPlan() }
                        overlay = Overlay.Start(draft.toDefinition())
                    },
                )
                Overlay.Tips -> TipsScreen { overlay = Overlay.None }
                is Overlay.Flexible -> FlexiblePickerScreen(
                    workout = current.workout,
                    onBack = { overlay = Overlay.None },
                    onPick = {
                        overlay = Overlay.Start(
                            it.copy(
                                id = current.workout.id,
                                week = 5,
                                day = current.workout.day,
                                titleHe = current.workout.titleHe,
                                titleEn = current.workout.titleEn,
                            ),
                        )
                    },
                )
                Overlay.EditProfile -> ProfileEditorScreen(
                    profile = profile,
                    editing = true,
                    themeMode = persisted.themeMode,
                    onThemeModeChange = { repo.setThemeMode(it) },
                    appLanguage = persisted.appLanguage,
                    onAppLanguageChange = { repo.setAppLanguage(it) },
                    onBack = { overlay = Overlay.None },
                    onReverify = {
                        overlay = Overlay.None
                        showReauth = true
                    },
                    appVersion = APP_VERSION_LABEL,
                    onSave = { name, department, emoji, color ->
                        val error = repo.updateRemoteProfile(name, department, emoji, color)
                        if (error == null) {
                            social = repo.refreshSocial() ?: social
                            overlay = Overlay.None
                            profileSavedMessage = strings.profileUpdated
                        }
                        error
                    },
                )
            }

            if (showRadioPicker) {
                RadioPickerSheet(
                    radio = radio,
                    onDismiss = { showRadioPicker = false },
                )
            }

            // Never interrupt an active workout with the update popup; it waits until the workout screen is closed.
            if (overlay != Overlay.Live && liveState == null) {
                UpdateAvailableDialog(
                    availableUpdate,
                    strings,
                    onClose = { availableUpdate = null },
                    onDismissed = { repo.dismissUpdateVersion(it) },
                )
            }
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

private suspend fun shareCompleted(workout: CompletedWorkout, dark: Boolean, hebrew: Boolean) {
    val strings = appStringsFor(if (hebrew) ResolvedLanguage.HEBREW else ResolvedLanguage.ENGLISH)
    val run = SpeedStats(workout.runDistanceMeters, workout.runDurationSec)
    val walk = SpeedStats(workout.walkDistanceMeters, workout.walkDurationSec)
    val title = localizeStoredWorkoutTitle(workout.titleHe, workout.definitionId, hebrew, workout.week)
    val text = buildString {
        appendLine("Biobeat Run · Walk the Talk")
        appendLine(title)
        appendLine(strings.shareTextDistance(formatDistanceKm(workout.totalDistanceMeters, hebrew)))
        appendLine(strings.shareTextDuration(formatDuration(workout.durationSec)))
        if (workout.kind == WorkoutKind.FREE_RUN) {
            val avg = overallAverageKmh(workout.totalDistanceMeters, workout.durationSec)
            appendLine(strings.shareTextAvgSpeed(formatKmh(avg, hebrew)))
            appendLine(strings.shareTextAvgPace(strings.paceWithUnit(formatFreeRunPace(workout.totalDistanceMeters, workout.durationSec))))
        } else {
            appendLine(strings.shareTextRun(formatKmh(run.kmh, hebrew), formatPace(run.paceMinPerKm, hebrew)))
            appendLine(strings.shareTextWalk(formatKmh(walk.kmh, hebrew), formatPace(walk.paceMinPerKm, hebrew)))
        }
        appendLine(strings.healthStartsWithUs)
        appendLine("${strings.joinLeaderboardAndDownload}: $LEADERBOARD_URL")
    }
    val spec = workout.toRouteShareImageSpec(dark, hebrew)
    val imagePng = if (workout.route.isNotEmpty()) {
        // Load the OSM street-map tiles first (cache hit = instant, otherwise <= ~4s, offline = fallback),
        // then render off the UI thread so the share button stays responsive.
        val mappedSpec = spec.withRouteShareMapTiles()
        withContext(Dispatchers.Default) { renderRouteSharePng(mappedSpec) }
    } else {
        null
    }
    shareWorkout("Biobeat Run", text, imagePng, spec.fileName)
}

@Composable
private fun HomeScreen(
    profile: UserProfile,
    workouts: List<CompletedWorkout>,
    social: LeaderboardResponse?,
    radio: RadioController,
    onOpenRadio: () -> Unit,
    onStart: (WorkoutDefinition) -> Unit,
    onFreeRun: () -> Unit,
    onCustom: () -> Unit,
    onTips: () -> Unit,
    onPlan: () -> Unit,
    onEditProfile: () -> Unit,
) {
    val strings = appStrings()
    val hebrew = strings.isHebrew
    val days = daysUntilMarathon()
    val completed = Gamification.completedPlanIds(workouts)
    val next = TrainingPlan.workouts.firstOrNull { it.id !in completed } ?: TrainingPlan.workouts.last()
    val team = social?.teamStats
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            strings.hello(profile.name),
            TrainingPlan.programSubtitle(hebrew),
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MarathonHeroCard(days, TrainingPlan.slogan(hebrew))
            WorkoutCard(
                icon = "🏃",
                title = next.displayTitle(hebrew),
                subtitle = next.displaySubtitle(hebrew).ifBlank { next.displayNotes(hebrew) },
            ) {
                PrimaryButton(strings.startWorkout) { onStart(next) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatChip(strings.streak, "${Gamification.streak(workouts)}")
                StatChip(strings.workouts, "${workouts.size}")
                StatChip(strings.plan, "${PlanAdherence.planAdherencePct(workouts)}%")
            }
            WeeklyKmMeter(team?.weeklyKm ?: 0.0, team?.weeklyGoalKm ?: 80.0, team?.weeklyWorkouts ?: 0)
            RadioMiniBar(radio = radio, onOpenPicker = onOpenRadio)
            SecondaryButton(strings.freeRun, onClick = onFreeRun)
            SecondaryButton(strings.createWorkout, onClick = onCustom)
            TextButton(onClick = onTips) { Text(strings.trainingTips, color = Cyan) }
            TextButton(onClick = onPlan) { Text(strings.fullFiveWeekPlan, color = Cyan) }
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
    val strings = appStrings()
    val hebrew = strings.isHebrew
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            strings.trainingPlan,
            TrainingPlan.programTitle(hebrew),
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(strings.threeWorkoutsPerWeek, color = TextMuted)
            TrainingPlan.weeks.forEach { week ->
                IceCard {
                    Text(strings.weekNumber(week.number), fontWeight = FontWeight.Bold, color = biobeatColors().onBackground, fontSize = 18.sp)
                    Text(week.datesHe, color = TextMuted, fontSize = 14.sp)
                    week.note(hebrew)?.let {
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
                            Text((if (done) "✓ " else "") + workout.displayTitle(hebrew), fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                            Text(workout.displaySubtitle(hebrew).ifBlank { workout.displayNotes(hebrew) }, color = TextMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (custom.isNotEmpty()) {
                SectionTitle(strings.myWorkouts)
                custom.forEach { draft ->
                    WorkoutCard("👟", draft.title, strings.customWorkoutLine(draft.runMin, draft.walkMin, draft.repeats)) {
                        PrimaryButton(strings.start) { onStart(draft.toDefinition()) }
                    }
                }
            }
            if (teamPlan.isNotEmpty()) {
                SectionTitle(strings.extraTeamWorkouts)
                teamPlan.forEach { extra ->
                    WorkoutCard("🏃", extra.title, strings.teamWorkoutLine(extra.runMin, extra.walkMin, extra.repeats)) {
                        PrimaryButton(strings.start) {
                            onStart(
                                CustomWorkoutDraft(extra.id, extra.title, extra.warmupMin, extra.runMin, extra.walkMin, extra.repeats, extra.cooldownMin)
                                    .toDefinition()
                                    .copy(kind = WorkoutKind.TEAM_EXTRA),
                            )
                        }
                    }
                }
            }
            TextButton(onClick = onTips) { Text(strings.trainingTips, color = Cyan) }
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
    val strings = appStrings()
    val hebrew = strings.isHebrew
    var warmup by remember { mutableStateOf(workout.kind != WorkoutKind.FREE_RUN) }
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(workout.displayTitle(hebrew), workout.displaySubtitle(hebrew), onBack = onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (workout.displayNotes(hebrew).isNotBlank()) {
                    IceCard { Text(workout.displayNotes(hebrew), color = TextMuted) }
                }
                if (workout.kind != WorkoutKind.FREE_RUN) {
                    IceCard {
                        Text(strings.intervals, fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                        workout.buildIntervals(warmup).forEach { spec ->
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(strings.phaseLabel(spec.phase), fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                                Text(formatDuration(spec.durationSec), color = TextMuted)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.warmupCooldownFiveMin, modifier = Modifier.weight(1f), color = biobeatColors().onBackground)
                        Switch(warmup, { warmup = it })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (outdoor) strings.outdoorGps else strings.treadmillIndoor, modifier = Modifier.weight(1f), color = biobeatColors().onBackground)
                    Switch(outdoor, onOutdoor)
                }
                PrimaryButton(strings.startWorkout) { onStart(warmup) }
            }
        }
    }
}

@Composable
private fun LiveWorkoutScreen(
    runtime: WorkoutRuntime,
    radio: RadioController,
    onOpenRadio: () -> Unit,
    onBack: () -> Unit,
    onFinished: (CompletedWorkout) -> Unit,
) {
    val strings = appStrings()
    val hebrew = strings.isHebrew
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
            NavyHeader(strings.liveWorkout, strings.phaseLabel(phase), onBack = onBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                state.snapshot.setLabel(hebrew)?.let { Text(it, color = TextMuted) }
                Spacer(Modifier.height(8.dp))
                LiveTimer(state.snapshot.displayTimerLabel, phase)
                Spacer(Modifier.height(8.dp))
                if (openEnded) {
                    Text(strings.runTime, color = TextMuted)
                } else {
                    val next = state.snapshot.next
                    Text(
                        if (next != null) strings.nextInterval(next.durationSec / 60, next.phase) else strings.lastInterval,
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
                val gpsDebugLine = state.gpsDebugLine
                if (state.outdoor && !gpsDebugLine.isNullOrBlank()) {
                    GpsDebugLine(gpsDebugLine)
                }
                state.encouragement?.let {
                    Text(it, color = biobeatColors().onBackground, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                RadioMiniBar(radio = radio, onOpenPicker = onOpenRadio)
                Spacer(Modifier.height(10.dp))
                if (askDistance) {
                    OutlinedTextField(confirmDistance, { confirmDistance = it }, label = { Text(strings.treadmillDistanceMeters) })
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(strings.finishAndSave) {
                        val meters = confirmDistance.toDoubleOrNull()
                        runtime.complete(meters)?.let(onFinished)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (state.snapshot.paused) {
                            GreenButton(strings.resume, Modifier.weight(1f)) { runtime.resume() }
                        } else {
                            SlateButton(strings.pause, Modifier.weight(1f)) { runtime.pause() }
                        }
                        if (!openEnded) {
                            SecondaryButton(strings.skip, Modifier.weight(1f)) { runtime.skip() }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    StopButton(strings.finishWorkout) {
                        if (!state.outdoor && state.totalDistanceMeters < 5) askDistance = true
                        else runtime.complete(null)?.let(onFinished)
                    }
                }
                if (state.finished && !askDistance) {
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(strings.toSummary) { runtime.complete(null)?.let(onFinished) }
                }
            }
        }
    }
}

@Composable
private fun SummaryScreen(
    workout: CompletedWorkout,
    newBadges: Set<String>,
    onShare: suspend () -> Unit,
    onStretch: () -> Unit,
    onDone: () -> Unit,
) {
    val shareScope = rememberCoroutineScope()
    var sharing by remember(workout.id) { mutableStateOf(false) }
    val strings = appStrings()
    val hebrew = strings.isHebrew
    val run = SpeedStats(workout.runDistanceMeters, workout.runDurationSec)
    val walk = SpeedStats(workout.walkDistanceMeters, workout.walkDurationSec)
    val freeRun = workout.kind == WorkoutKind.FREE_RUN
    val overallAvg = overallAverageKmh(workout.totalDistanceMeters, workout.durationSec)
    val overallPace = formatFreeRunPace(workout.totalDistanceMeters, workout.durationSec)
    val total = (workout.runDistanceMeters + workout.walkDistanceMeters).coerceAtLeast(1.0)
    val title = localizeStoredWorkoutTitle(workout.titleHe, workout.definitionId, hebrew, workout.week)
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(strings.workoutSummary, title, onBack = onDone)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (newBadges.isNotEmpty()) {
                    IceCard {
                        Text(strings.newBadgesTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = biobeatColors().onBackground)
                        newBadges.mapNotNull { Badges.byId(it) }.forEach { Text("${it.emoji} ${it.title(hebrew)}", color = biobeatColors().onBackground) }
                    }
                }
                RouteMap(workout.route, Modifier.fillMaxWidth().height(220.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatChip(strings.distance, formatDistanceKm(workout.totalDistanceMeters, hebrew))
                    StatChip(strings.duration, formatDuration(workout.durationSec))
                }
                IceCard {
                    if (freeRun) {
                        KeyValueRow(strings.avgSpeed, formatKmh(overallAvg, hebrew))
                        KeyValueRow(strings.avgPace, strings.paceWithUnit(overallPace))
                    } else {
                        KeyValueRow(strings.avgRunSpeed, "${formatKmh(run.kmh, hebrew)} · ${formatPace(run.paceMinPerKm, hebrew)}")
                        KeyValueRow(strings.avgWalkSpeed, "${formatKmh(walk.kmh, hebrew)} · ${formatPace(walk.paceMinPerKm, hebrew)}")
                        Spacer(Modifier.height(8.dp))
                        Text(strings.runVsWalk, color = biobeatColors().onBackground)
                        LinearProgressIndicator(
                            progress = { (workout.runDistanceMeters / total).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Cyan,
                            trackColor = BorderSubtle,
                        )
                    }
                }
                StretchNowCard(onClick = onStretch)
                ShareWorkoutCard(
                    title = title,
                    distance = formatDistanceKm(workout.totalDistanceMeters, hebrew),
                    duration = formatDuration(workout.durationSec),
                    runLine = if (freeRun) {
                        strings.shareAverageLine(formatKmh(overallAvg, hebrew), strings.paceWithUnit(overallPace))
                    } else {
                        strings.shareRunLine(formatKmh(run.kmh, hebrew), formatPace(run.paceMinPerKm, hebrew))
                    },
                    walkLine = if (freeRun) null else strings.shareWalkLine(formatKmh(walk.kmh, hebrew), formatPace(walk.paceMinPerKm, hebrew)),
                )
                PrimaryButton(
                    if (sharing) strings.sharePreparing else strings.shareWorkout,
                    loading = sharing,
                    onClick = {
                        if (!sharing) {
                            sharing = true
                            shareScope.launch {
                                try {
                                    onShare()
                                } finally {
                                    sharing = false
                                }
                            }
                        }
                    },
                )
                SecondaryButton(strings.backHome, onClick = onDone)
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
    val strings = appStrings()
    val hebrew = strings.isHebrew
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            strings.historyTitle,
            strings.savedWorkouts(workouts.size),
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (workouts.isEmpty()) Text(strings.emptyHistory, color = TextMuted)
            workouts.forEach { workout ->
                WorkoutCard(
                    icon = if (workout.outdoor) "📍" else "👟",
                    title = localizeStoredWorkoutTitle(workout.titleHe, workout.definitionId, hebrew, workout.week),
                    subtitle = "${formatDistanceKm(workout.totalDistanceMeters, hebrew)} · ${formatDuration(workout.durationSec)}",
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
    needsReauth: Boolean,
    loadFailed: Boolean,
    onReverify: () -> Unit,
    onRefresh: () -> Unit,
    onKudos: (String) -> Unit,
    onEditProfile: () -> Unit,
) {
    val strings = appStrings()
    var sub by remember { mutableIntStateOf(0) }
    var sort by remember { mutableStateOf("plan") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(Ice)) {
        NavyHeader(
            strings.teamTitle,
            "Walk the Talk",
            profile = profile,
            onProfile = onEditProfile,
            applyStatusBarInset = true,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(sub == 0, { sub = 0 }, { Text(strings.ranking) })
                FilterChip(sub == 1, { sub = 1 }, { Text(strings.members) })
                FilterChip(sub == 2, { sub = 2 }, { Text(strings.feed) })
            }
            WeeklyKmMeter(data?.teamStats?.weeklyKm ?: 0.0, data?.teamStats?.weeklyGoalKm ?: 80.0, data?.teamStats?.weeklyWorkouts ?: 0)
            SecondaryButton(strings.editProfile, onClick = onEditProfile)
            SecondaryButton(strings.openLeaderboard) { openUrl(LEADERBOARD_URL) }
            TextButton(onClick = onRefresh) { Text(strings.refreshFromServer, color = Cyan) }
            if (loadFailed) {
                Text(strings.leaderboardLoadFailed, color = StopRed, fontWeight = FontWeight.Bold)
            }
            // Always-visible manual re-verify, so the user is never stuck if the banner is missed.
            IceCard {
                if (needsReauth) {
                    Text(strings.reauthBannerMessage, color = StopRed, fontWeight = FontWeight.Bold)
                } else {
                    Text(strings.reauthManualHint, color = TextMuted, fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(strings.reauthBannerAction, onClick = onReverify)
            }
            if (data == null) {
                Text(strings.offlineSyncLater, color = TextMuted)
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
    val strings = appStrings()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(sort == "plan", { onSort("plan") }, { Text(strings.sortByPlan) })
        FilterChip(sort == "km", { onSort("km") }, { Text(strings.sortByDistance) })
        FilterChip(sort == "streak", { onSort("streak") }, { Text(strings.sortByStreak) })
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
                detail = strings.podiumDetail(member.planAdherencePct, member.totalKm),
            )
        },
    )
    ranked.drop(3).forEachIndexed { index, member ->
        IceCard {
            Text(strings.leaderboardRow(index + 4, member.name, member.planAdherencePct, member.streak), color = biobeatColors().onBackground)
        }
    }
}

@Composable
private fun MembersPane(members: List<LeaderboardMember>) {
    val strings = appStrings()
    members.forEach { member ->
        IceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarBubble(member.avatarEmoji, member.avatarColor)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(member.name, fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                    Text(strings.memberLine(member.department, member.totalWorkouts, member.planAdherencePct, member.totalKm), color = TextMuted, fontSize = 13.sp)
                    member.lastWorkoutTitle?.let {
                        Text(strings.lastWorkout(localizeStoredWorkoutTitle(it, null, strings.isHebrew)), color = Cyan, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedPane(feed: List<FeedItem>, onKudos: (String) -> Unit) {
    val strings = appStrings()
    feed.forEach { item ->
        IceCard {
            Text("${item.avatarEmoji} ${item.userName}", fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
            Text(localizeStoredWorkoutTitle(item.titleHe, null, strings.isHebrew), color = biobeatColors().onBackground)
            Text(strings.feedStats(item.distanceKm, item.avgRunKmh, item.avgWalkKmh), color = TextMuted, fontSize = 13.sp)
            TextButton(onClick = { onKudos(item.workoutId) }) { Text(strings.kudos(item.kudosCount), color = Cyan) }
        }
    }
}

@Composable
private fun CustomWorkoutScreen(onBack: () -> Unit, onSave: (CustomWorkoutDraft, Boolean) -> Unit) {
    val strings = appStrings()
    var title by remember { mutableStateOf(strings.defaultCustomTitle) }
    var warmup by remember { mutableIntStateOf(5) }
    var run by remember { mutableIntStateOf(5) }
    var walk by remember { mutableIntStateOf(2) }
    var repeats by remember { mutableIntStateOf(4) }
    var cooldown by remember { mutableIntStateOf(5) }
    var publish by remember { mutableStateOf(false) }
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(strings.newWorkout, strings.continueAfterPlan, onBack = onBack)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(strings.workoutName) }, modifier = Modifier.fillMaxWidth())
                MinuteSlider(strings.warmup, warmup) { warmup = it }
                MinuteSlider(strings.run, run) { run = it }
                MinuteSlider(strings.walk, walk) { walk = it }
                MinuteSlider(strings.repeats, repeats, 1, 12) { repeats = it }
                MinuteSlider(strings.cooldown, cooldown) { cooldown = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.shareAsTeamWorkout, modifier = Modifier.weight(1f), color = biobeatColors().onBackground)
                    Switch(publish, { publish = it })
                }
                PrimaryButton(strings.saveAndStart) {
                    onSave(CustomWorkoutDraft(randomId(), title.ifBlank { strings.defaultCustomTitle }, warmup, run, walk, repeats, cooldown), publish)
                }
            }
        }
    }
}

@Composable
private fun MinuteSlider(label: String, value: Int, min: Int = 0, max: Int = 20, onChange: (Int) -> Unit) {
    Text(appStrings().sliderLabel(label, value), color = biobeatColors().onBackground)
    Slider(value.toFloat(), { onChange(it.toInt()) }, valueRange = min.toFloat()..max.toFloat(), steps = (max - min - 1).coerceAtLeast(0))
}

@Composable
private fun TipsScreen(onBack: () -> Unit) {
    val strings = appStrings()
    val hebrew = strings.isHebrew
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(TrainingPlan.tipsTitle(hebrew), strings.tipsSubtitle, onBack = onBack)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TrainingPlan.tips(hebrew).forEach { tip ->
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
    val strings = appStrings()
    val hebrew = strings.isHebrew
    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(workout.displayTitle(hebrew), strings.basedOnAssessment, onBack = onBack)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TrainingPlan.assessmentFollowUpPresets().forEach { preset ->
                    WorkoutCard("🏃", preset.displayTitle(hebrew), preset.displaySubtitle(hebrew)) {
                        PrimaryButton(strings.choose) { onPick(preset) }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableDialog(
    update: VersionResponse?,
    strings: AppStrings,
    onClose: () -> Unit,
    onDismissed: (String) -> Unit,
) {
    if (update == null) return
    fun dismiss() {
        onDismissed(update.latestVersion)
        onClose()
    }
    val tag = update.tag?.trim()?.takeIf { it.isNotEmpty() }
        ?: ("v" + update.latestVersion.trim().removePrefix("v").removePrefix("V"))
    AlertDialog(
        onDismissRequest = { dismiss() },
        title = { Text(strings.updateAvailableTitle, color = biobeatColors().onBackground, fontWeight = FontWeight.Bold) },
        text = { Text(strings.updateAvailableBody(tag), color = TextMuted) },
        confirmButton = {
            TextButton(onClick = {
                dismiss()
                openUrl(update.url.trim().ifBlank { WEBSITE_URL })
            }) { Text(strings.updateOpenWebsite, color = Cyan, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = { dismiss() }) { Text(strings.updateLater, color = TextMuted) }
        },
    )
}
