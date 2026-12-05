package com.example.ui.mission

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AlarmChain
import com.example.service.AlarmScheduler
import com.example.service.AlarmService
import com.example.ui.math.MathPuzzleGenerator
import com.example.ui.theme.IZOnekAlarmTheme
import com.example.ui.theme.LavenderSuccessDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class AlarmMissionActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val chainId = intent.getLongExtra(AlarmScheduler.EXTRA_CHAIN_ID, -1L)
        val chainLabel = intent.getStringExtra(AlarmScheduler.EXTRA_CHAIN_LABEL) ?: "IZ Onek Alarm"
        val subIndex = intent.getIntExtra(AlarmScheduler.EXTRA_SUB_INDEX, 1)
        val totalCount = intent.getIntExtra(AlarmScheduler.EXTRA_TOTAL_COUNT, 1)
        val hour = intent.getIntExtra(AlarmScheduler.EXTRA_HOUR, 7)
        val minute = intent.getIntExtra(AlarmScheduler.EXTRA_MINUTE, 0)
        val mathEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_MATH_ENABLED, true)
        val mathCount = intent.getIntExtra(AlarmScheduler.EXTRA_MATH_COUNT, 3)
        val mathDifficulty = intent.getStringExtra(AlarmScheduler.EXTRA_MATH_DIFFICULTY) ?: "MEDIUM"
        val reminderNote = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_NOTE) ?: ""
        val nextAlarmTime = intent.getStringExtra(AlarmScheduler.EXTRA_NEXT_ALARM_TIME) ?: ""

        setContent {
            // Keep active alarm screen in soft dark plum mode for bedroom comfort
            IZOnekAlarmTheme(darkTheme = true) {
                AlarmMissionScreen(
                    chainLabel = chainLabel,
                    subIndex = subIndex,
                    totalCount = totalCount,
                    alarmHour = hour,
                    alarmMinute = minute,
                    reminderNote = reminderNote,
                    mathEnabled = mathEnabled,
                    requiredSolvedCount = mathCount,
                    mathDifficulty = mathDifficulty,
                    onDismissSuccess = {
                        AlarmService.stopAlarm(this)
                        if (chainId != -1L && subIndex < totalCount) {
                            AlarmService.showTurnOffEntireAlarmNotification(
                                context = this,
                                chainId = chainId,
                                subIndex = subIndex,
                                totalCount = totalCount,
                                nextAlarmTime = nextAlarmTime
                            )
                        } else {
                            AlarmService.dismissTurnOffNotification(this)
                        }
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }
}

@Composable
fun AlarmMissionScreen(
    chainLabel: String,
    subIndex: Int,
    totalCount: Int,
    alarmHour: Int,
    alarmMinute: Int,
    reminderNote: String = "",
    mathEnabled: Boolean,
    requiredSolvedCount: Int,
    mathDifficulty: String,
    onDismissSuccess: () -> Unit
) {
    BackHandler {
        // Keep user on puzzle screen until solved
    }

    var currentTimeString by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val format = SimpleDateFormat("hh:mm a", Locale.getDefault())
        while (true) {
            currentTimeString = format.format(Date())
            delay(1000)
        }
    }

    var solvedCount by remember { mutableIntStateOf(0) }
    var currentProblem by remember {
        mutableStateOf(MathPuzzleGenerator.generateProblem(mathDifficulty))
    }
    var userEnteredText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVictory by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val shakeOffset = remember { Animatable(0f) }

    fun verifyAnswer() {
        val parsed = userEnteredText.toIntOrNull()
        if (parsed != null && parsed == currentProblem.answer) {
            val newSolved = solvedCount + 1
            solvedCount = newSolved
            userEnteredText = ""
            errorMessage = null

            if (newSolved >= requiredSolvedCount) {
                isVictory = true
                coroutineScope.launch {
                    delay(1000)
                    onDismissSuccess()
                }
            } else {
                currentProblem = MathPuzzleGenerator.generateProblem(mathDifficulty)
            }
        } else {
            // Do not reshuffle puzzle on wrong answer
            errorMessage = "Incorrect! Try again."
            userEnteredText = ""
            coroutineScope.launch {
                shakeOffset.animateTo(20f, animationSpec = tween(55))
                shakeOffset.animateTo(-20f, animationSpec = tween(55))
                shakeOffset.animateTo(10f, animationSpec = tween(55))
                shakeOffset.animateTo(0f, animationSpec = tween(55))
                delay(1000)
                errorMessage = null
            }
        }
    }

    val skyAccentGlow = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("alarm_mission_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(skyAccentGlow, Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.14f),
                            radius = size.width * 0.9f
                        ),
                        radius = size.width * 0.9f,
                        center = Offset(size.width * 0.5f, size.height * 0.14f)
                    )
                }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Top Header: Reminder Note (above time) + Clean Clock + Alarm step
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    if (reminderNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .padding(bottom = 14.dp)
                                .testTag("alarm_reminder_note")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                                    contentDescription = "Reminder Note",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = reminderNote,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Text(
                        text = if (currentTimeString.isNotEmpty()) currentTimeString
                        else AlarmChain.formatTime(alarmHour, alarmMinute),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Alarm $subIndex of $totalCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (isVictory) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(36.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Alarm Dismissed",
                                tint = LavenderSuccessDark,
                                modifier = Modifier.size(76.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Mission Complete!",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Good morning! Your alarm is dismissed.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (!mathEnabled) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        shape = RoundedCornerShape(32.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Wake Up Call",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Tap below to silence this IZ Onek Alarm chime.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = onDismissSuccess,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .testTag("dismiss_alarm_simple_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    "I'm Awake! Turn Off",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Slim Progress Pill Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                for (i in 0 until requiredSolvedCount) {
                                    val isDone = i < solvedCount
                                    val isCurrent = i == solvedCount
                                    val barColor by animateColorAsState(
                                        targetValue = when {
                                            isDone -> LavenderSuccessDark
                                            isCurrent -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "progressPill"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(barColor)
                                    )
                                }
                            }
                            Text(
                                text = "$solvedCount/$requiredSolvedCount",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Spacious Equation Card
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (errorMessage != null) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ),
                            shape = RoundedCornerShape(32.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = currentProblem.expression,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 46.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.5.sp
                                    ),
                                    color = if (errorMessage != null) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                // Answer Preview Pill
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .height(54.dp),
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = userEnteredText.ifEmpty { "?" },
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = if (userEnteredText.isNotEmpty()) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                }
                                            ),
                                            modifier = Modifier.testTag("math_answer_display")
                                        )
                                    }
                                }

                                if (errorMessage != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = errorMessage!!,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Clean 4-row Numeric Keypad (below numbers: C, 0, Check icon)
                        NumericKeypad(
                            onDigit = { digit ->
                                if (userEnteredText.length < 5) {
                                    userEnteredText += digit
                                }
                            },
                            onClear = {
                                userEnteredText = ""
                            },
                            onSubmit = {
                                if (userEnteredText.isNotEmpty()) {
                                    verifyAnswer()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NumericKeypad(
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit
) {
    val keypadRows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("C", "0", "CHECK")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("numeric_keypad"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        keypadRows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { key ->
                    KeypadButton(
                        key = key,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            when (key) {
                                "C" -> onClear()
                                "CHECK" -> onSubmit()
                                else -> onDigit(key)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun KeypadButton(
    key: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isClear = key == "C"
    val isSubmit = key == "CHECK"
    val containerColor = when {
        isClear -> MaterialTheme.colorScheme.errorContainer
        isSubmit -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        isClear -> MaterialTheme.colorScheme.onErrorContainer
        isSubmit -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .testTag(if (isSubmit) "math_submit_button" else "keypad_button_$key"),
        contentAlignment = Alignment.Center
    ) {
        if (isSubmit) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Accept Answer",
                tint = contentColor,
                modifier = Modifier.size(28.dp)
            )
        } else {
            Text(
                text = key,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = contentColor
            )
        }
    }
}
