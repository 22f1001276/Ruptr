package com.ruptr.app.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ruptr.app.ui.components.FireRule
import com.ruptr.app.ui.components.RuptrPrimaryButton
import com.ruptr.app.ui.components.RuptrSecondaryButton
import com.ruptr.app.ui.components.SectionLabel
import com.ruptr.app.ui.theme.RuptrColor

private val quotes = listOf(
    "Discipline is choosing between what you want now and what you want most.",
    "You didn't give in. That's the whole game.",
    "Every urge you redirect builds the person you're becoming.",
    "The 2 minutes you just held are worth more than you know.",
    "Strength isn't the absence of urge. It's what you do when it hits.",
    "The brain that just redirected is not the same brain that opened the app.",
    "Each win makes the next one slightly easier. That's the science.",
    "You are not your urges. You are what you do when they arrive.",
)

@Composable
fun ResultScreen(onWin: () -> Unit, onFail: () -> Unit) {
    val quote = remember { quotes.random() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RuptrColor.Void)
            .padding(horizontal = 20.dp, vertical = 48.dp),
    ) {
        SectionLabel("Challenge\ncomplete")
        FireRule(Modifier.padding(top = 12.dp), width = 32.dp)
        Text(
            text = quote,
            modifier = Modifier.padding(top = 28.dp),
            color = RuptrColor.PrimaryText,
            style = MaterialTheme.typography.titleLarge,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .padding(top = 28.dp)
                .background(RuptrColor.Raised),
        )
        Text(
            text = "Did you complete the challenge?",
            modifier = Modifier.padding(top = 24.dp),
            color = RuptrColor.MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(24.dp))
        RuptrPrimaryButton(text = "✓  I won", onClick = onWin, height = 64.dp)
        Spacer(Modifier.height(12.dp))
        RuptrSecondaryButton(text = "×  I gave in", onClick = onFail)
    }
}
