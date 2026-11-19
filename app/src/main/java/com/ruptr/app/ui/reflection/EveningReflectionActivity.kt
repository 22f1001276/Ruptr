package com.ruptr.app.ui.reflection

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import com.ruptr.app.data.DailyQuotes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruptr.app.MainViewModel
import com.ruptr.app.data.DailyReflectionOutcome
import com.ruptr.app.data.DailyReflectionPreferences
import com.ruptr.app.ui.components.RuptrCard
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor
import kotlinx.coroutines.delay

/** A private nightly reflection opened by the dashboard or one local notification. */
class EveningReflectionActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            RuptrThemeBridge {
                EveningReflectionRoute(
                    viewModel = viewModel,
                    onFinish = ::finishAndRemoveTask,
                )
            }
        }
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, EveningReflectionActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

@Composable
private fun RuptrThemeBridge(content: @Composable () -> Unit) {
    com.ruptr.app.ui.theme.RuptrTheme(content)
}

@Composable
private fun EveningReflectionRoute(
    viewModel: MainViewModel,
    onFinish: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val signals = remember(state.stats, state.reflectionStats, state.todayReflectionOutcome) {
        DailyReflectionPreferences.todaySignals(context)
            .withRecordedEveningOutcome(state.todayReflectionOutcome)
    }
    if (signals.outcome != null) {
        ReflectionAlreadyLoggedScreen(outcome = signals.outcome, onFinish = onFinish)
        return
    }
    var selectedOutcome by remember { mutableStateOf<DailyReflectionOutcome?>(null) }

    LaunchedEffect(selectedOutcome) {
        val outcome = selectedOutcome ?: return@LaunchedEffect
        viewModel.saveEveningReflection(outcome)
        delay(420)
        onFinish()
    }

    EveningReflectionScreen(
        signals = signals,
        saving = selectedOutcome != null,
        onSelect = { selectedOutcome = it },
        onNotTonight = onFinish,
    )
}

@Composable
private fun ReflectionAlreadyLoggedScreen(
    outcome: DailyReflectionOutcome,
    onFinish: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 44.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Column {
            SectionLabel("Evening reflection")
            Text(
                text = "Reflection\nalready logged",
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = when (outcome) {
                    DailyReflectionOutcome.PEACEFUL -> "You marked today as peaceful. Your streak continues."
                    DailyReflectionOutcome.OVERCAME -> "You recorded that you overcame an urge. Your streak continues."
                    DailyReflectionOutcome.RELAPSE -> "You recorded an honest reset for today. Tomorrow is a fresh start."
                },
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(24.dp))
            QuoteOfTheDay()
        }
        RuptrSecondaryButton(text = "Close", onClick = onFinish)
    }
}

@Composable
private fun EveningReflectionScreen(
    signals: com.ruptr.app.data.DailyReflectionSignals,
    saving: Boolean,
    onSelect: (DailyReflectionOutcome) -> Unit,
    onNotTonight: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 44.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Column {
            SectionLabel("Evening reflection")
            Text(
                text = "How was\ntoday?",
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = "A private, honest answer helps RUPTR reflect your day without trying to monitor your life.",
                modifier = Modifier.padding(top = 12.dp),
                color = RuptrColor.MutedText,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(22.dp))
            QuoteOfTheDay()
            if (signals.explicitIntervention || signals.panicUsed) {
                Text(
                    text = if (signals.explicitIntervention) {
                        "RUPTR recorded an explicit-content interruption today, so “No urges” is unavailable."
                    } else {
                        "You used Panic Reset today, so choose the answer that best reflects the urge."
                    },
                    modifier = Modifier.padding(top = 18.dp),
                    color = RuptrColor.Warning,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(28.dp))
            ReflectionChoice(
                title = "No urges today",
                detail = "A peaceful day. Continue the streak.",
                color = RuptrColor.Win,
                enabled = signals.canReportPeaceful && !saving,
                onClick = { onSelect(DailyReflectionOutcome.PEACEFUL) },
            )
            Spacer(Modifier.height(12.dp))
            ReflectionChoice(
                title = "Had urges, but overcame them",
                detail = "You noticed the pull and made a healthier next choice.",
                color = RuptrColor.Warning,
                enabled = !signals.hasRelapseEvidence && !saving,
                onClick = { onSelect(DailyReflectionOutcome.OVERCAME) },
            )
            Spacer(Modifier.height(12.dp))
            ReflectionChoice(
                title = "I relapsed today",
                detail = "End the streak with honesty. Tomorrow remains a fresh start.",
                color = RuptrColor.Reset,
                enabled = !saving,
                onClick = { onSelect(DailyReflectionOutcome.RELAPSE) },
            )
        }
        RuptrSecondaryButton(
            text = if (saving) "Saving reflection" else "Not tonight",
            onClick = onNotTonight,
        )
    }
}

/** Tonight's quote: the same one the 8 PM notification showed. */
@Composable
private fun QuoteOfTheDay() {
    val quote = remember { DailyQuotes.today() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RuptrColor.Fire.copy(alpha = 0.08f))
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(RuptrColor.Fire),
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Tonight’s thought",
                color = RuptrColor.Fire,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = "“${quote.text}”",
                modifier = Modifier.padding(top = 6.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
            )
            quote.author?.let { author ->
                Text(
                    text = "— $author",
                    modifier = Modifier.padding(top = 6.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun ReflectionChoice(
    title: String,
    detail: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    RuptrCard(onClick = { if (enabled) onClick() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Text(
                text = title,
                color = if (enabled) color else RuptrColor.MutedText,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = detail,
                modifier = Modifier.padding(top = 5.dp),
                color = RuptrColor.PrimaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
