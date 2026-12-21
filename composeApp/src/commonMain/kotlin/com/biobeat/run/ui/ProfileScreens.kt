package com.biobeat.run.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.domain.AuthValidation
import com.biobeat.run.domain.Avatars
import com.biobeat.run.domain.ThemeMode
import com.biobeat.run.domain.TrainingPlan
import com.biobeat.run.domain.UserProfile
import com.biobeat.run.platform.PlatformBackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ltrFieldStyle = TextStyle(
    textDirection = TextDirection.Ltr,
    textAlign = TextAlign.Left,
    fontSize = 16.sp,
)

@Composable
fun EmailAuthScreen(
    existingEmailHint: String? = null,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onRequestCode: suspend (String) -> String?,
    onVerifyCode: suspend (String, String) -> String?,
) {
    var step by remember { mutableStateOf(if (existingEmailHint.isNullOrBlank()) 0 else 0) }
    var email by remember { mutableStateOf(existingEmailHint.orEmpty()) }
    var code by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var codeError by remember { mutableStateOf<String?>(null) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    PlatformBackHandler(enabled = step == 1) {
        step = 0
        code = ""
        codeError = null
        serverError = null
    }

    fun sendCode() {
        val error = AuthValidation.emailErrorHe(email)
        emailError = error
        serverError = null
        if (error != null) return
        sending = true
        scope.launch {
            val result = onRequestCode(AuthValidation.normalizeEmail(email))
            sending = false
            if (result == null) {
                email = AuthValidation.normalizeEmail(email)
                step = 1
                cooldown = AuthValidation.RESEND_COOLDOWN_SEC
                code = ""
                codeError = null
            } else {
                serverError = result
            }
        }
    }

    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(
                title = if (step == 0) "כניסה לביוביט ראן" else "אימות קוד",
                subtitle = TrainingPlan.SLOGAN,
                onBack = if (step == 1) {
                    {
                        step = 0
                        code = ""
                        codeError = null
                        serverError = null
                    }
                } else {
                    null
                },
            )
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BiobeatLogo(size = 72.dp)
                if (step == 0) {
                    Text("אימות אימייל ארגוני", color = biobeatColors().onBackground, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(
                        "הכניסה מותרת לעובדי ביוביט בלבד (@bio-beat.com)",
                        color = TextMuted,
                    )
                    Text(
                        "אם כבר השתמשתם באפליקציה, הפרופיל והאימונים ישוחזרו אחרי האימות.",
                        color = TextMuted,
                        fontSize = 14.sp,
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                emailError = null
                                serverError = null
                            },
                            placeholder = { Text("name@bio-beat.com") },
                            label = { Text("אימייל") },
                            singleLine = true,
                            isError = emailError != null,
                            textStyle = ltrFieldStyle,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    emailError?.let { Text(it, color = StopRed, fontWeight = FontWeight.Bold) }
                    serverError?.let { Text(it, color = StopRed, fontWeight = FontWeight.Bold) }
                    PrimaryButton("שלח קוד אימות", loading = sending, enabled = !sending) { sendCode() }
                    ThemeModeSelector(selected = themeMode, onSelect = onThemeModeChange)
                } else {
                    Text("הזינו את הקוד שנשלח", color = biobeatColors().onBackground, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text("הקוד נשלח אל", color = TextMuted)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(email, color = biobeatColors().onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    TextButton(onClick = {
                        step = 0
                        code = ""
                        codeError = null
                        serverError = null
                    }) { Text("שינוי אימייל", color = Cyan) }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = {
                                code = AuthValidation.normalizeOtp(it)
                                codeError = null
                                serverError = null
                            },
                            placeholder = { Text("123456") },
                            label = { Text("קוד בן 6 ספרות") },
                            singleLine = true,
                            isError = codeError != null,
                            textStyle = ltrFieldStyle,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    codeError?.let { Text(it, color = StopRed, fontWeight = FontWeight.Bold) }
                    serverError?.let { Text(it, color = StopRed, fontWeight = FontWeight.Bold) }
                    PrimaryButton("אמת והמשך", loading = verifying, enabled = !verifying) {
                        val error = AuthValidation.otpErrorHe(code)
                        codeError = error
                        if (error != null) return@PrimaryButton
                        verifying = true
                        scope.launch {
                            val result = onVerifyCode(email, code)
                            verifying = false
                            if (result != null) serverError = result
                        }
                    }
                    SecondaryButton(
                        text = if (cooldown > 0) "שלח קוד חדש ($cooldown)" else "שלח קוד חדש",
                        enabled = cooldown == 0 && !sending,
                    ) {
                        sending = true
                        serverError = null
                        scope.launch {
                            val result = onRequestCode(email)
                            sending = false
                            if (result == null) {
                                cooldown = AuthValidation.RESEND_COOLDOWN_SEC
                            } else {
                                serverError = result
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileEditorScreen(
    profile: UserProfile?,
    editing: Boolean,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onBack: (() -> Unit)? = null,
    onSave: suspend (String, String, String, String) -> String?,
) {
    var name by remember { mutableStateOf(profile?.name.orEmpty()) }
    var department by remember { mutableStateOf(profile?.department.orEmpty()) }
    var emoji by remember {
        mutableStateOf(profile?.avatarEmoji?.takeIf { it.isNotBlank() } ?: Avatars.DEFAULT)
    }
    var color by remember { mutableStateOf(profile?.avatarColor ?: "#0099BC") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val colors = listOf("#0099BC", "#D97706", "#16A34A", "#1E293B", "#6366F1")
    val scope = rememberCoroutineScope()

    if (onBack != null) {
        PlatformBackHandler(enabled = true, onBack = onBack)
    }

    AthleticScreen {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NavyHeader(
                title = if (editing) "עריכת פרופיל" else "הגדרת פרופיל",
                subtitle = TrainingPlan.SLOGAN,
                onBack = onBack,
            )
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BiobeatLogo(size = 72.dp)
                Text(
                    if (editing) "עדכנו את הפרטים שלכם" else "ברוכים הבאים לתוכנית 5 ק\"מ",
                    color = biobeatColors().onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
                if (!editing) Text(TrainingPlan.welcomeHe, color = TextMuted)
                profile?.email?.takeIf { it.isNotBlank() }?.let { verified ->
                    Text("אימייל מאומת", color = TextMuted, fontSize = 13.sp)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = verified,
                            onValueChange = {},
                            readOnly = true,
                            enabled = true,
                            singleLine = true,
                            textStyle = ltrFieldStyle,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                OutlinedTextField(name, { name = it; error = null }, label = { Text("השם שלכם") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    department,
                    { department = it },
                    label = { Text("מחלקה / צוות בביוביט (אופציונלי)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("בחרו אווטאר", fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AvatarBubble(emoji, color, size = 48.dp)
                    Text("האווטאר שנבחר", color = TextMuted, fontSize = 14.sp)
                }
                AvatarPicker(selected = emoji, onSelect = { emoji = it })
                Text("בחרו צבע", fontWeight = FontWeight.Bold, color = biobeatColors().onBackground)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colors.forEach { item ->
                        val selected = color == item
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(parseHex(item)), RoundedCornerShape(20.dp))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) Cyan else BorderSubtle,
                                    shape = RoundedCornerShape(20.dp),
                                )
                                .clickable { color = item },
                        )
                    }
                }
                ThemeModeSelector(selected = themeMode, onSelect = onThemeModeChange)
                error?.let { Text(it, color = StopRed, fontWeight = FontWeight.Bold) }
                PrimaryButton(
                    text = if (editing) "שמור שינויים" else "יאללה, מתחילים",
                    loading = saving,
                    enabled = !saving,
                ) {
                    if (name.isBlank()) {
                        error = "נא להזין שם"
                        return@PrimaryButton
                    }
                    saving = true
                    scope.launch {
                        val result = onSave(name.trim(), department.trim(), emoji, color)
                        saving = false
                        if (result != null) error = result
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarPicker(
    selected: String,
    onSelect: (String) -> Unit,
) {
    val choices = remember(selected) { Avatars.pickerChoices(selected) }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choices.forEach { item ->
            val isSelected = selected == item
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) RunCyanSoft else CardIce)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) Cyan else BorderSubtle,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(item) },
                contentAlignment = Alignment.Center,
            ) {
                Text(item, fontSize = 24.sp, textAlign = TextAlign.Center)
            }
        }
    }
    Spacer(Modifier.height(4.dp))
}
