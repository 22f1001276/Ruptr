package com.ruptr.app.ui.overlay

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruptr.app.services.MotionRepDetector
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import com.ruptr.app.ui.theme.RuptrMono
import kotlinx.coroutines.delay

@Composable
fun ChallengeScreen(task: ChallengeTask, onTimerComplete: () -> Unit) {
    var resetEndAtMillis by rememberSaveable { mutableStateOf(0L) }
    var completionDispatched by rememberSaveable { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    val started = resetEndAtMillis > 0L
    val timeLeft = if (started) {
        ChallengeTimer.remainingSeconds(resetEndAtMillis, nowMillis)
    } else {
        ChallengeTimer.DURATION_SECONDS
    }
    var flashWhite by remember { mutableStateOf(false) }

    LaunchedEffect(resetEndAtMillis, completionDispatched) {
        if (!started || completionDispatched) return@LaunchedEffect
        while (true) {
            nowMillis = System.currentTimeMillis()
            if (ChallengeTimer.remainingSeconds(resetEndAtMillis, nowMillis) == 0) {
                flashWhite = true
                delay(50)
                flashWhite = false
                if (!completionDispatched) {
                    completionDispatched = true
                    onTimerComplete()
                }
                return@LaunchedEffect
            }
            delay(1_000)
        }
    }

    val shouldPulse = started && timeLeft in 1..29
    val pulse by animateFloatAsState(
        targetValue = if (shouldPulse) 1.04f else 1f,
        animationSpec = if (shouldPulse) {
            infiniteRepeatable(
                animation = tween(500),
                repeatMode = RepeatMode.Reverse,
            )
        } else {
            tween(0)
        },
        label = "timerPulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 40.dp),
        ) {
            SectionLabel("${task.type} reset")
            Spacer(Modifier.height(8.dp))
            Text(
                text = task.name,
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = task.motivation,
                modifier = Modifier.padding(top = 8.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            GoalCard(task)
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CircularTimer(timeLeft = timeLeft, scale = pulse)
            }
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(RuptrColor.Dim),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = task.instruction,
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = task.cue,
                color = RuptrColor.Fire,
                style = MaterialTheme.typography.bodyMedium,
            )
            task.targetReps?.let { target ->
                Spacer(Modifier.height(14.dp))
                MovementRepGoal(targetReps = target, isRunning = started)
            }
            Spacer(Modifier.weight(1f))
            if (!started) {
                RuptrPrimaryButton(
                    text = "START RESET",
                    onClick = {
                        completionDispatched = false
                        nowMillis = System.currentTimeMillis()
                        resetEndAtMillis = ChallengeTimer.endAt(nowMillis)
                    },
                )
            } else {
                Text(
                    text = "STAY WITH THE NEXT HEALTHY ACTION.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        if (flashWhite) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.White),
            )
        }
    }
}

@Composable
private fun GoalCard(task: ChallengeTask) {
    RuptrCard {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            SectionLabel("Your next goal")
            Text(
                text = task.goal,
                modifier = Modifier.padding(top = 3.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun MovementRepGoal(targetReps: Int, isRunning: Boolean) {
    val context = LocalContext.current.applicationContext
    val sensorManager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val accelerometer = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val detector = remember { MotionRepDetector() }
    var reps by rememberSaveable { mutableIntStateOf(0) }

    DisposableEffect(isRunning, accelerometer) {
        if (!isRunning || sensorManager == null || accelerometer == null) {
            onDispose { detector.reset() }
        } else {
            detector.reset()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (detector.onAccelerometerSample(event.values, event.timestamp)) {
                        reps = (reps + 1).coerceAtMost(targetReps)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
            onDispose {
                sensorManager.unregisterListener(listener)
                detector.reset()
            }
        }
    }

    RuptrCard {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "MOVEMENT COUNTER",
                        color = RuptrColor.PrimaryText,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = when {
                            !isRunning -> "Starts with your reset"
                            accelerometer == null -> "Sensor unavailable - use Add one"
                            reps >= targetReps -> "Goal reached. Keep breathing."
                            else -> "Phone motion sensor is on"
                        },
                        modifier = Modifier.padding(top = 3.dp),
                        color = if (isRunning && accelerometer != null) RuptrColor.Win else RuptrColor.MutedText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    text = "$reps / $targetReps",
                    color = RuptrColor.Focus,
                    fontFamily = RuptrMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
            }
            Text(
                text = "Secure the phone against your upper body or in a stable pocket. Add a rep manually whenever the sensor misses one.",
                modifier = Modifier.padding(top = 10.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = { reps = (reps + 1).coerceAtMost(targetReps) },
                enabled = reps < targetReps,
                modifier = Modifier
                    .width(132.dp)
                    .height(42.dp)
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RuptrColor.Raised,
                    contentColor = RuptrColor.PrimaryText,
                    disabledContainerColor = RuptrColor.Raised,
                    disabledContentColor = RuptrColor.MutedText,
                ),
            ) {
                Text("ADD ONE", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun CircularTimer(timeLeft: Int, scale: Float) {
    val timerTrack = RuptrColor.Raised
    val timerProgress = RuptrColor.Focus
    Box(
        modifier = Modifier
            .size(172.dp)
            .graphicsLayer(scaleX = scale, scaleY = scale),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = timerTrack,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = timerProgress,
                startAngle = -90f,
                sweepAngle = (timeLeft / 120f) * 360f,
                useCenter = false,
                style = stroke,
            )
        }
        Text(
            text = "%d:%02d".format(timeLeft / 60, timeLeft % 60),
            color = RuptrColor.PrimaryText,
            fontFamily = RuptrMono,
            fontWeight = FontWeight.Bold,
            fontSize = 40.sp,
        )
    }
}
