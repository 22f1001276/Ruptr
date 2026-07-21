package com.ruptr.app.ui.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ruptr.app.SpaceType
import com.ruptr.app.ui.theme.RuptrColor
import kotlinx.coroutines.delay

@Composable
fun SpaceSelectorScreen(
    personalGoal: String = "",
    onSpaceSelected: (SpaceType) -> Unit,
) {
    var selected by remember { mutableStateOf<SpaceType?>(null) }
    LaunchedEffect(selected) {
        selected?.let {
            delay(180)
            onSpaceSelected(it)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        UrgeHitHeader()
        if (personalGoal.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            GoalReminder(personalGoal)
        }
        Spacer(Modifier.height(16.dp))
        ResetAnchor()
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Where are you\nright now?",
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = "Choose the reset that fits your space. One deliberate action is enough to begin.",
            modifier = Modifier.padding(top = 8.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(18.dp))
        SpaceOption(
            title = "OPEN SPACE",
            subtitle = "I can move my body",
            detail = "Physical reset · push-ups or movement",
            marker = "01",
            icon = Icons.Filled.DirectionsWalk,
            accent = RuptrColor.Focus,
            selected = selected == SpaceType.OPEN,
            onClick = { selected = SpaceType.OPEN },
        )
        Spacer(Modifier.height(12.dp))
        SpaceOption(
            title = "PRIVATE SPACE",
            subtitle = "I need a quiet reset",
            detail = "Breath reset · meditation and grounding",
            marker = "02",
            icon = Icons.Filled.SelfImprovement,
            accent = RuptrColor.Meditation,
            selected = selected == SpaceType.CLOSED,
            onClick = { selected = SpaceType.CLOSED },
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "THIS MOMENT DOES NOT DEFINE YOU.",
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun GoalReminder(goal: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = RuptrColor.Raised,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(
                text = "YOUR GOAL",
                color = RuptrColor.Fire,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = goal,
                modifier = Modifier.padding(top = 3.dp),
                color = RuptrColor.PrimaryText,
                maxLines = 2,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun UrgeHitHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = RuptrColor.Raised,
            shape = RoundedCornerShape(100.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(8.dp).background(RuptrColor.Win, CircleShape),
                )
                Text(
                    text = "RUPTR IS HERE",
                    modifier = Modifier.padding(start = 8.dp),
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        ProgressStep()
    }
}

@Composable
private fun ProgressStep() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepDot(active = true)
        Box(modifier = Modifier.width(16.dp).height(1.dp).background(RuptrColor.Dim))
        StepDot(active = false)
        Box(modifier = Modifier.width(16.dp).height(1.dp).background(RuptrColor.Dim))
        StepDot(active = false)
    }
}

@Composable
private fun StepDot(active: Boolean) {
    Box(
        modifier = Modifier
            .size(if (active) 10.dp else 7.dp)
            .background(if (active) RuptrColor.Fire else RuptrColor.Dim, CircleShape),
    )
}

@Composable
private fun ResetAnchor() {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .background(RuptrColor.Raised, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .background(RuptrColor.Fire, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "PAUSE",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SpaceOption(
    title: String,
    subtitle: String,
    detail: String,
    marker: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else RuptrColor.Dim,
        animationSpec = tween(160),
        label = "spaceBorder",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 0.98f else 1f,
        animationSpec = tween(160),
        label = "spaceScale",
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .scale(scale)
            .clickable(onClick = onClick),
        color = RuptrColor.Surface,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(RuptrColor.Raised, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = accent,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                Text(text = title, color = RuptrColor.PrimaryText, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    color = RuptrColor.PrimaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = detail,
                    modifier = Modifier.padding(top = 4.dp),
                    color = RuptrColor.MutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = marker,
                color = accent,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
